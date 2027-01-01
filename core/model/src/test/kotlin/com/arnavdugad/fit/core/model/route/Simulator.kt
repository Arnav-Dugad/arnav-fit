package com.arnavdugad.fit.core.model.route

import com.arnavdugad.fit.core.model.EARTH_RADIUS_M
import com.arnavdugad.fit.core.model.Fix
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random
import kotlin.random.asJavaRandom

/**
 * Makes GPS fixes from a path that is known exactly, so the true distance is known too. GPS errors
 * wander slowly rather than jump about, and that is what makes them hard: [wanderM] does that.
 * These are simulations. They cannot replace recordings from a real phone.
 */
class Simulator(seed: Int, private val wanderM: Double, private val jitterM: Double, private val accuracyM: Float) {
    private val random = Random(seed).asJavaRandom()
    private var ex = wanderM * random.nextGaussian()
    private var ey = wanderM * random.nextGaussian()

    /** [speed] is null for phones that do not report it. [lost] are seconds without any fix. */
    fun fixes(
        seconds: Int,
        lost: (Int) -> Boolean = { false },
        jump: (Int) -> Double = { 0.0 },
        speed: Boolean = true,
        path: (Double) -> Pair<Double, Double>,
    ): List<Fix> {
        val keep = exp(-1.0 / WANDER_S)
        val fresh = wanderM * sqrt(1 - keep * keep)
        return (0..seconds).mapNotNull { s ->
            ex = ex * keep + fresh * random.nextGaussian()
            ey = ey * keep + fresh * random.nextGaussian()
            if (lost(s)) return@mapNotNull null
            val (x, y) = path(s.toDouble())
            val (nextX, nextY) = path(s + 1.0)
            fix(
                s * 1_000L, x + ex + jitterM * random.nextGaussian() + jump(s), y + ey + jitterM * random.nextGaussian(),
                if (speed) (hypot(nextX - x, nextY - y) + (0.1 + 0.02 * accuracyM) * random.nextGaussian()).coerceAtLeast(0.0).toFloat() else null,
            )
        }
    }

    private fun fix(ms: Long, x: Double, y: Double, speed: Float?): Fix {
        val perDegree = Math.toRadians(1.0) * EARTH_RADIUS_M
        return Fix(ms, LATITUDE + y / perDegree, LONGITUDE + x / (perDegree * cos(Math.toRadians(LATITUDE))), accuracyM, speedMps = speed)
    }

    companion object {
        const val LATITUDE = 48.0
        const val LONGITUDE = 10.0
        private const val WANDER_S = 25.0

        /** The exact length of a path, measured in tenths of a second. */
        fun length(seconds: Int, path: (Double) -> Pair<Double, Double>): Double = (0 until seconds * 10).sumOf {
            val (ax, ay) = path(it / 10.0)
            val (bx, by) = path((it + 1) / 10.0)
            hypot(bx - ax, by - ay)
        }

        /** Once round a running track: two straights of 84.39 m and two bends with a radius of 36.8 m. */
        fun track(metres: Double): Pair<Double, Double> {
            val straight = 84.39
            val radius = 36.8
            val bend = Math.PI * radius
            val at = metres % (2 * straight + 2 * bend)
            return when {
                at < straight -> at to 0.0
                at < straight + bend -> ((at - straight) / radius).let { straight + radius * sin(it) to radius - radius * cos(it) }
                at < 2 * straight + bend -> straight - (at - straight - bend) to 2 * radius
                else -> ((at - 2 * straight - bend) / radius).let { -radius * sin(it) to radius + radius * cos(it) }
            }
        }

        /** City blocks: straight on, a right-angled corner every [block] metres, left and right in turn. */
        fun blocks(metres: Double, block: Double = 110.0): Pair<Double, Double> {
            val pairs = (metres / (2 * block)).toInt()
            val rest = metres - pairs * 2 * block
            return pairs * block + minOf(rest, block) to pairs * block + maxOf(0.0, rest - block)
        }
    }
}

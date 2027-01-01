package com.arnavdugad.fit.core.model.route

import com.arnavdugad.fit.core.model.EARTH_RADIUS_M
import com.arnavdugad.fit.core.model.Fix
import kotlin.math.cos

/** Flat metres around a start point. Good to about one percent over 50 km, and only used for smoothing. */
internal class Plane(private val latitude: Double, private val longitude: Double) {
    private val perLatitude = Math.toRadians(1.0) * EARTH_RADIUS_M
    private val perLongitude = perLatitude * cos(Math.toRadians(latitude))

    fun x(fix: Fix) = (fix.longitude - longitude) * perLongitude
    fun y(fix: Fix) = (fix.latitude - latitude) * perLatitude
    fun latitude(y: Double) = latitude + y / perLatitude
    fun longitude(x: Double) = longitude + x / perLongitude
}

/** What is known about one moment: place and speed along both axes, and how sure we are. */
@Suppress("LongParameterList")
internal class Estimate(
    val seconds: Double,
    val x: Double,
    val vx: Double,
    val y: Double,
    val vy: Double,
    /** Variance of place, of place with speed, and of speed. The same for both axes. */
    val pp: Double,
    val pv: Double,
    val vv: Double,
)

/**
 * A Kalman filter that expects steady movement. [push] is how hard the person may at least change
 * speed: too low cuts corners, too high follows the noise. Faster people brake and turn harder, so it
 * grows with the speed. A walker who runs for the bus is then followed like a runner.
 */
internal class Smoother(private val push: Double) {
    private fun push(from: Estimate) = (PUSH_FOR_SPEED * (from.vx * from.vx + from.vy * from.vy)).coerceIn(push, MOST_PUSH)

    fun start(seconds: Double, x: Double, y: Double, accuracyM: Double) =
        Estimate(seconds, x, 0.0, y, 0.0, variance(accuracyM), 0.0, START_SPEED_VARIANCE)

    fun predict(from: Estimate, seconds: Double): Estimate {
        val t = (seconds - from.seconds).coerceAtLeast(0.0)
        val push = push(from)
        return Estimate(
            seconds, from.x + from.vx * t, from.vx, from.y + from.vy * t, from.vy,
            pp = from.pp + 2 * t * from.pv + t * t * from.vv + push * t * t * t / 3,
            pv = from.pv + t * from.vv + push * t * t / 2,
            vv = from.vv + push * t,
        )
    }

    fun correct(guess: Estimate, x: Double, y: Double, accuracyM: Double): Estimate {
        val sum = guess.pp + variance(accuracyM)
        val place = guess.pp / sum
        val speed = guess.pv / sum
        return Estimate(
            guess.seconds,
            guess.x + place * (x - guess.x), guess.vx + speed * (x - guess.x),
            guess.y + place * (y - guess.y), guess.vy + speed * (y - guess.y),
            pp = (1 - place) * guess.pp,
            pv = (1 - place) * guess.pv,
            vv = guess.vv - speed * guess.pv,
        )
    }

    /** How surprising a measurement is, in standard deviations squared. */
    fun surprise(guess: Estimate, x: Double, y: Double, accuracyM: Double): Double {
        val dx = x - guess.x
        val dy = y - guess.y
        return (dx * dx + dy * dy) / (guess.pp + variance(accuracyM))
    }

    /**
     * Goes back over a finished run, so every point also knows what came after it. That takes away
     * the filter's delay, which would otherwise cut every corner.
     */
    fun backwards(forward: List<Estimate>): List<Estimate> {
        if (forward.size < 2) return forward
        val result = forward.toMutableList()
        for (i in forward.size - 2 downTo 0) {
            val here = forward[i]
            val after = result[i + 1]
            val guess = predict(here, after.seconds)
            val t = after.seconds - here.seconds
            val det = guess.pp * guess.vv - guess.pv * guess.pv
            if (det <= 0.0) continue
            // Gain = P Fᵀ (P predicted)⁻¹, written out for a two by two matrix.
            val a = here.pp + t * here.pv
            val b = here.pv
            val c = here.pv + t * here.vv
            val d = here.vv
            val g11 = (a * guess.vv - b * guess.pv) / det
            val g12 = (b * guess.pp - a * guess.pv) / det
            val g21 = (c * guess.vv - d * guess.pv) / det
            val g22 = (d * guess.pp - c * guess.pv) / det
            fun place(own: Double, p: Double, gp: Double, v: Double, gv: Double) = own + g11 * (p - gp) + g12 * (v - gv)
            fun speed(own: Double, p: Double, gp: Double, v: Double, gv: Double) = own + g21 * (p - gp) + g22 * (v - gv)
            result[i] = Estimate(
                here.seconds,
                place(here.x, after.x, guess.x, after.vx, guess.vx), speed(here.vx, after.x, guess.x, after.vx, guess.vx),
                place(here.y, after.y, guess.y, after.vy, guess.vy), speed(here.vy, after.y, guess.y, after.vy, guess.vy),
                here.pp, here.pv, here.vv,
            )
        }
        return result
    }

    private companion object {
        const val START_SPEED_VARIANCE = 9.0
        const val PUSH_FOR_SPEED = 0.055
        const val MOST_PUSH = 1.5

        /** Android's accuracy is the radius that holds 68% of fixes. Along one axis that is 1.5 deviations. */
        fun variance(accuracyM: Double): Double = (accuracyM.coerceAtLeast(1.0) / 1.515).let { it * it }
    }
}

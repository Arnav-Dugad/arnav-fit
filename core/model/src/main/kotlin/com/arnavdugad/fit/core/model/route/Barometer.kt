package com.arnavdugad.fit.core.model.route

import com.arnavdugad.fit.core.model.Fix
import kotlin.math.pow

data class Pressure(val elapsedMs: Long, val hectopascal: Double)

/** Fixes with the best height there is. [barometer] tells how fine a climb can be trusted. */
data class Heights(val fixes: List<Fix>, val barometer: Boolean)

private const val SEA_LEVEL_HPA = 1_013.25
private const val SCALE_M = 44_330.0
private const val POWER = 0.190_263
private const val NEAREST_MS = 20_000L
private const val COVERED_SHARE = 0.8

/** Below this or above it, no person on land. Such a reading is a fault. */
private val REAL = 300.0..1_100.0

/**
 * Air pressure shows every step of a staircase, but not how high the place itself is, because the
 * weather moves it too. GPS knows the place roughly. So the shape comes from the pressure, and one
 * shift for the whole route comes from GPS.
 *
 * It is all or nothing: a route that jumps between the two would climb at every jump.
 */
fun heights(fixes: List<Fix>, readings: List<Pressure>): Heights {
    val sorted = readings.filter { it.hectopascal in REAL }.sortedBy(Pressure::elapsedMs)
    val measured = fixes.map { fix -> sorted.at(fix.elapsedMs)?.let { SCALE_M * (1 - (it / SEA_LEVEL_HPA).pow(POWER)) } }
    if (fixes.isEmpty() || measured.count { it != null } < fixes.size * COVERED_SHARE) return Heights(fixes, barometer = false)
    val shifts = fixes.zip(measured) { fix, height -> if (height == null) null else fix.altitudeM?.minus(height) }.filterNotNull().sorted()
    val shift = shifts.getOrElse(shifts.size / 2) { 0.0 }
    return Heights(fixes.zip(measured) { fix, height -> fix.copy(altitudeM = height?.plus(shift)) }, barometer = true)
}

/** Pressure between the readings on either side, or null when none is close. */
private fun List<Pressure>.at(ms: Long): Double? {
    val i = binarySearchBy(ms) { it.elapsedMs }
    if (i >= 0) return this[i].hectopascal
    val before = getOrNull(-i - 2)?.takeIf { ms - it.elapsedMs <= NEAREST_MS }
    val after = getOrNull(-i - 1)?.takeIf { it.elapsedMs - ms <= NEAREST_MS }
    if (before == null || after == null) return (before ?: after)?.hectopascal
    val share = (ms - before.elapsedMs).toDouble() / (after.elapsedMs - before.elapsedMs)
    return before.hectopascal + (after.hectopascal - before.hectopascal) * share
}

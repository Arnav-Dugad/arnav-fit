package com.arnavdugad.fit.core.model

import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/** One location fix. [elapsedMs] is monotonic, so clock changes cannot create false gaps. */
data class Fix(
    val elapsedMs: Long,
    val latitude: Double,
    val longitude: Double,
    val accuracyM: Float,
    val screenOff: Boolean = false,
    val altitudeM: Double? = null,
    /** Speed as the GPS itself measured it, which is far better than positions divided by time. */
    val speedMps: Float? = null,
)

/** What a recording proves about reliability. Holds no coordinates, so it is safe to share. */
data class RecordingStats(
    val durationMs: Long,
    /** Waiting for the first fix. Apart from the gaps, because a cold GPS says nothing about reliability. */
    val warmUpMs: Long,
    val fixCount: Int,
    val expectedFixes: Int,
    val longestGapMs: Long,
    /** The longest gap that began or ended with the screen off. */
    val longestGapScreenOffMs: Long,
    val gapsOver3s: Int,
    val medianAccuracyM: Float,
    val rawDistanceM: Double,
    val screenOffMs: Long,
) {
    /** Share of the one-per-second fixes that arrived after the first one, 0..1. */
    val coverage: Float get() = if (expectedFixes == 0) 0f else (fixCount.toFloat() / expectedFixes).coerceAtMost(1f)
}

private const val FIX_INTERVAL_MS = 1_000L
private const val GAP_MS = 3_000L

private class Gap(val ms: Long, val screenOff: Boolean)

/**
 * Measures a recording from [startMs] to [endMs]. The silence after the last fix counts as a gap:
 * a recorder that dies early must not look perfect. With no fix at all, everything is a gap.
 */
fun recordingStats(startMs: Long, endMs: Long, fixes: List<Fix>): RecordingStats {
    require(endMs >= startMs) { "A recording cannot end before it starts" }
    val sorted = fixes.sortedBy(Fix::elapsedMs)
    fun at(fix: Fix) = fix.elapsedMs.coerceIn(startMs, endMs)
    val first = sorted.firstOrNull()?.let(::at)
    val end = if (sorted.isEmpty()) endMs - startMs else endMs - at(sorted.last())
    val gaps = sorted.zipWithNext { a, b -> Gap(at(b) - at(a), a.screenOff || b.screenOff) } + Gap(end, sorted.lastOrNull()?.screenOff == true)
    return RecordingStats(
        durationMs = endMs - startMs,
        warmUpMs = (first ?: endMs) - startMs,
        fixCount = sorted.size,
        expectedFixes = ((endMs - (first ?: startMs)) / FIX_INTERVAL_MS).toInt() + 1,
        longestGapMs = gaps.maxOf { it.ms },
        longestGapScreenOffMs = gaps.filter { it.screenOff }.maxOfOrNull { it.ms } ?: 0,
        gapsOver3s = gaps.count { it.ms > GAP_MS },
        medianAccuracyM = sorted.map(Fix::accuracyM).sorted().let { if (it.isEmpty()) 0f else it[it.size / 2] },
        rawDistanceM = sorted.zipWithNext(::distanceM).sum(),
        // Measured from saved points, so a killed app cannot lose it.
        screenOffMs = sorted.zipWithNext { a, b -> if (a.screenOff && b.screenOff) b.elapsedMs - a.elapsedMs else 0 }.sum(),
    )
}

internal const val EARTH_RADIUS_M = 6_371_008.8

/** Great-circle distance in metres. */
fun distanceM(a: Fix, b: Fix): Double = distanceM(a.latitude, a.longitude, b.latitude, b.longitude)

fun distanceM(fromLatitude: Double, fromLongitude: Double, toLatitude: Double, toLongitude: Double): Double {
    val lat1 = Math.toRadians(fromLatitude)
    val lat2 = Math.toRadians(toLatitude)
    val halfLat = (lat2 - lat1) / 2
    val halfLon = Math.toRadians(toLongitude - fromLongitude) / 2
    val h = sin(halfLat).pow(2) + cos(lat1) * cos(lat2) * sin(halfLon).pow(2)
    return 2 * EARTH_RADIUS_M * asin(sqrt(h.coerceIn(0.0, 1.0)))
}

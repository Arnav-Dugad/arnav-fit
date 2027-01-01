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
)

/** What a recording proves about reliability. Holds no coordinates, so it is safe to share. */
data class RecordingStats(
    val durationMs: Long,
    val fixCount: Int,
    val expectedFixes: Int,
    val longestGapMs: Long,
    val gapsOver3s: Int,
    val medianAccuracyM: Float,
    val rawDistanceM: Double,
    val screenOffMs: Long,
) {
    /** Share of the one-per-second fixes that arrived, 0..1. */
    val coverage: Float get() = if (expectedFixes == 0) 0f else (fixCount.toFloat() / expectedFixes).coerceAtMost(1f)
}

private const val FIX_INTERVAL_MS = 1_000L
private const val GAP_MS = 3_000L

/**
 * Measures a recording from [startMs] to [endMs]. The silence before the first fix and after the
 * last one counts as a gap too: a recorder that dies early must not look perfect.
 */
fun recordingStats(startMs: Long, endMs: Long, fixes: List<Fix>): RecordingStats {
    require(endMs >= startMs) { "A recording cannot end before it starts" }
    val sorted = fixes.sortedBy(Fix::elapsedMs)
    val marks = buildList {
        add(startMs)
        sorted.forEach { add(it.elapsedMs.coerceIn(startMs, endMs)) }
        add(endMs)
    }
    val gaps = marks.zipWithNext { a, b -> b - a }
    return RecordingStats(
        durationMs = endMs - startMs,
        fixCount = sorted.size,
        expectedFixes = ((endMs - startMs) / FIX_INTERVAL_MS).toInt(),
        longestGapMs = gaps.max(),
        gapsOver3s = gaps.count { it > GAP_MS },
        medianAccuracyM = sorted.map(Fix::accuracyM).sorted().let { if (it.isEmpty()) 0f else it[it.size / 2] },
        rawDistanceM = sorted.zipWithNext(::distanceM).sum(),
        // Measured from saved points, so a killed app cannot lose it.
        screenOffMs = sorted.zipWithNext { a, b -> if (a.screenOff && b.screenOff) b.elapsedMs - a.elapsedMs else 0 }.sum(),
    )
}

private const val EARTH_RADIUS_M = 6_371_008.8

/** Great-circle distance in metres. */
fun distanceM(a: Fix, b: Fix): Double {
    val lat1 = Math.toRadians(a.latitude)
    val lat2 = Math.toRadians(b.latitude)
    val halfLat = (lat2 - lat1) / 2
    val halfLon = Math.toRadians(b.longitude - a.longitude) / 2
    val h = sin(halfLat).pow(2) + cos(lat1) * cos(lat2) * sin(halfLon).pow(2)
    return 2 * EARTH_RADIUS_M * asin(sqrt(h.coerceIn(0.0, 1.0)))
}

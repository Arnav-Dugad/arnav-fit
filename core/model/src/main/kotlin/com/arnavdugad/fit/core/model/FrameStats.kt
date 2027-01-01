package com.arnavdugad.fit.core.model

import kotlin.math.ceil

/** Frame timing for one run. [deadlineMs] is the time the display allowed for each frame. */
data class FrameStats(
    val frames: Int,
    val missed: Int,
    val p50Ms: Double,
    val p95Ms: Double,
    val p99Ms: Double,
    val deadlineMs: Double,
) {
    val missedShare: Double get() = if (frames == 0) 0.0 else missed.toDouble() / frames
}

/** [durationsNs] and [deadlinesNs] are parallel: one entry per frame. */
fun frameStats(durationsNs: LongArray, deadlinesNs: LongArray): FrameStats? {
    require(durationsNs.size == deadlinesNs.size) { "Every frame needs a deadline" }
    if (durationsNs.isEmpty()) return null
    val sorted = durationsNs.sortedArray()
    return FrameStats(
        frames = durationsNs.size,
        missed = durationsNs.indices.count { durationsNs[it] > deadlinesNs[it] },
        p50Ms = sorted.percentileMs(0.50),
        p95Ms = sorted.percentileMs(0.95),
        p99Ms = sorted.percentileMs(0.99),
        deadlineMs = deadlinesNs.sortedArray().percentileMs(0.50),
    )
}

private const val NS_PER_MS = 1_000_000.0

/** Nearest-rank percentile of an already sorted array. */
private fun LongArray.percentileMs(p: Double): Double = this[(ceil(p * size).toInt() - 1).coerceIn(indices)] / NS_PER_MS

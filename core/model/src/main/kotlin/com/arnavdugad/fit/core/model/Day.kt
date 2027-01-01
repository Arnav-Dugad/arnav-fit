package com.arnavdugad.fit.core.model

import java.time.LocalDate

/** A day is kept in quarter hours of local time. That stays 96 when the clocks change. */
const val SLOTS = 96
const val MINUTES_PER_SLOT = 15
const val MINUTES_PER_DAY = SLOTS * MINUTES_PER_SLOT

/** What a number of the day means. A new metric is one more line here, not a new screen. */
enum class Metric(
    /** Stored and sent, so it never changes. */
    val id: String,
    val unit: MetricUnit,
    /** The smallest step worth showing as a goal. */
    val goalStep: Double,
    val smallestGoal: Double,
) {
    Steps("steps", MetricUnit.Count, goalStep = 500.0, smallestGoal = 3_000.0),
    Distance("distance", MetricUnit.Metres, goalStep = 500.0, smallestGoal = 2_000.0),
    Floors("floors", MetricUnit.Count, goalStep = 1.0, smallestGoal = 3.0),
    ;

    companion object {
        fun of(id: String): Metric? = entries.firstOrNull { it.id == id }
    }
}

enum class MetricUnit { Count, Metres }

/** One metric on one day. [reached] is the running total at the end of each quarter hour. */
data class Day(val date: LocalDate, val total: Double, val reached: List<Double>) {
    init {
        require(reached.size == SLOTS) { "A day has $SLOTS quarter hours" }
    }

    /**
     * How far along it was at [minute] of the day. For a day that is still running, [now] is the
     * current minute: the quarter hour in progress then ends there and not in the future.
     */
    fun at(minute: Double, now: Int = MINUTES_PER_DAY): Double {
        val time = minute.coerceIn(0.0, now.toDouble())
        val slot = (time / MINUTES_PER_SLOT).toInt().coerceAtMost(SLOTS - 1)
        val start = slot * MINUTES_PER_SLOT
        val end = minOf(start + MINUTES_PER_SLOT, now)
        val before = if (slot == 0) 0.0 else reached[slot - 1]
        if (end <= start) return before
        return before + (reached[slot] - before) * (time - start) / (end - start)
    }

    companion object {
        /**
         * [total] is the trusted number for the day. [shape] only says when it happened, and may
         * come from another source, so it is scaled until it ends at the total.
         */
        fun of(date: LocalDate, total: Double, shape: List<Double>): Day {
            require(shape.size == SLOTS) { "A day has $SLOTS quarter hours" }
            val sum = shape.sum()
            var running = 0.0
            val reached = shape.map { part ->
                running += part
                if (sum > 0) total * running / sum else 0.0
            }
            return Day(date, total, reached)
        }
    }
}

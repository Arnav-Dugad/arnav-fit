package com.arnavdugad.fit.core.model

import java.time.DayOfWeek
import java.time.LocalDate
import kotlin.math.ceil

/** [days] in a row, and whether today already counts. */
data class Streak(val days: Int, val todayDone: Boolean)

/**
 * Days in a row that reached [goal]. Planned [rest] days and days off sick never break a streak and
 * never add to it, so nobody has to train injured. Today cannot break it: the day is not over.
 */
fun streak(today: LocalDate, totals: Map<LocalDate, Double>, goal: Double, rest: Set<DayOfWeek>, off: Set<LocalDate> = emptySet()): Streak {
    fun done(date: LocalDate) = (totals[date] ?: 0.0) >= goal
    val todayDone = done(today)
    var count = if (todayDone) 1 else 0
    var date = today.minusDays(1)
    val oldest = totals.keys.minOrNull() ?: today
    while (date >= oldest) {
        when {
            done(date) -> count++
            date.dayOfWeek !in rest && date !in off -> break
        }
        date = date.minusDays(1)
    }
    return Streak(count, todayDone)
}

/** How one day went. [Open] is today while the goal is not reached yet. */
enum class DayMark { Done, Rest, Missed, Open }

/** The last seven days up to [today], oldest first. */
fun lastWeek(today: LocalDate, totals: Map<LocalDate, Double>, goal: Double, rest: Set<DayOfWeek>, off: Set<LocalDate> = emptySet()): List<DayMark> =
    (WEEK - 1 downTo 0).map { today.minusDays(it) }.map { date ->
        when {
            (totals[date] ?: 0.0) >= goal -> DayMark.Done
            date.dayOfWeek in rest || date in off -> DayMark.Rest
            date == today -> DayMark.Open
            else -> DayMark.Missed
        }
    }

private const val GOAL_DAYS = 28L
private const val STRETCH = 1.05
private const val WEEK = 7L

/** A little more than a usual day, in a round number. Null until there is a week to go by. */
fun suggestedGoal(metric: Metric, today: LocalDate, totals: Map<LocalDate, Double>): Double? {
    val recent = totals.filter { (date, total) -> date < today && date >= today.minusDays(GOAL_DAYS) && total > 0 }.values.toList()
    if (recent.size < WEEK) return null
    return (ceil(recent.median() * STRETCH / metric.goalStep) * metric.goalStep).coerceAtLeast(metric.smallestGoal)
}

/**
 * The last seven full days against the seven before, as a share: 0.1 is ten percent more. Both weeks
 * need at least four days with data, or the answer would mostly be about missing days.
 */
fun weekTrend(today: LocalDate, totals: Map<LocalDate, Double>): Double? {
    fun mean(from: Long): Double? = (from until from + WEEK).mapNotNull { totals[today.minusDays(it)]?.takeIf { total -> total > 0 } }
        .takeIf { it.size > WEEK / 2 }?.average()
    val last = mean(1) ?: return null
    val before = mean(1 + WEEK) ?: return null
    return last / before - 1
}

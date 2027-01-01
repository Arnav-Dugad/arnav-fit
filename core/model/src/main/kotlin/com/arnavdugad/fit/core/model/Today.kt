package com.arnavdugad.fit.core.model

import java.time.DayOfWeek
import java.time.LocalDate

/** One number of the day, ready to be shown. */
data class MetricNow(
    val metric: Metric,
    val total: Double,
    /** What a whole day usually brings. Null in the first week. */
    val usual: Double?,
    /** Last week against the week before: 0.1 is ten percent more. */
    val trend: Double?,
    /** The last days up to today, oldest first. Days without data are 0. */
    val recent: List<Double>,
) {
    /** Share of a usual day. Can be above 1. */
    val share: Double? get() = usual?.takeIf { it > 0 }?.let { total / it }
}

data class Goal(val amount: Double, val chosen: Boolean)

/** Everything Today shows, worked out in one place so that no two parts of the screen can disagree. */
class Today(
    val date: LocalDate,
    val minute: Int,
    /** The race against your past self, by steps. */
    val track: PastTrack,
    val goal: Goal,
    val streak: Streak,
    /** The last seven days up to today. */
    val week: List<DayMark>,
    /** Only metrics that had data in the last weeks. */
    val metrics: List<MetricNow>,
) {
    val chase: Chase = track.chase()
}

const val RECENT_DAYS = 14

/** Until there is a week of history, the goal is the smallest one that is worth having. */
fun today(
    date: LocalDate,
    minute: Int,
    days: Map<Metric, List<Day>>,
    goals: Map<Metric, Double>,
    rest: Set<DayOfWeek>,
    off: Set<LocalDate>,
): Today {
    fun of(metric: Metric) = days[metric].orEmpty().filter { it.date <= date }
    val steps = of(Metric.Steps)
    val totals = steps.associate { it.date to it.total }
    val track = pastTrack(steps.lastOrNull { it.date == date } ?: Day.of(date, 0.0, List(SLOTS) { 0.0 }), steps, minute, Metric.Steps)
    val chosen = goals[Metric.Steps]
    val goal = Goal(chosen ?: suggestedGoal(Metric.Steps, date, totals) ?: Metric.Steps.smallestGoal, chosen != null)
    return Today(
        date, minute, track, goal,
        streak(date, totals, goal.amount, rest, off),
        lastWeek(date, totals, goal.amount, rest, off),
        Metric.entries.mapNotNull { metric -> of(metric).takeIf { list -> list.any { it.total > 0 } }?.let { now(metric, date, it) } },
    )
}

private fun now(metric: Metric, date: LocalDate, days: List<Day>): MetricNow {
    val totals = days.associate { it.date to it.total }
    return MetricNow(
        metric,
        total = totals[date] ?: 0.0,
        usual = usualDay(date, days.filter { it.date < date && it.total > 0 })?.total,
        trend = weekTrend(date, totals),
        recent = (RECENT_DAYS - 1L downTo 0L).map { totals[date.minusDays(it)] ?: 0.0 },
    )
}

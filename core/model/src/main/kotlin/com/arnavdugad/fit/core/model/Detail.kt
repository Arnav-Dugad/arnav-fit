package com.arnavdugad.fit.core.model

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

enum class Span {
    Day, Week, Month, Year;

    /** The first day of the span that [date] is in. */
    fun start(date: LocalDate, weekStart: DayOfWeek): LocalDate = when (this) {
        Day -> date
        Week -> date.with(TemporalAdjusters.previousOrSame(weekStart))
        Month -> date.withDayOfMonth(1)
        Year -> date.withDayOfYear(1)
    }

    fun move(start: LocalDate, by: Long): LocalDate = when (this) {
        Day -> start.plusDays(by)
        Week -> start.plusWeeks(by)
        Month -> start.plusMonths(by)
        Year -> start.plusYears(by)
    }
}

/**
 * One point of a chart: an hour of a day, a day of a week or month, or a month of a year.
 * [value] is null when nothing is known, which is not the same as zero. In a year it is the mean of
 * a day, because months differ in length and the current one is not over.
 */
data class Bar(val date: LocalDate, val hour: Int?, val value: Double?)

data class Detail(
    val span: Span,
    val start: LocalDate,
    val bars: List<Bar>,
    /** Everything in the span so far. */
    val total: Double,
    /** Mean of the finished days with data. On the first day of a span it is today so far. */
    val mean: Double?,
    /** The best day of the span, or null for a single day. */
    val best: Day?,
    /** [mean] against the span before: 0.1 is ten percent more. A single day is compared with the same day last week. */
    val change: Double?,
    /** False when there is nothing older to go back to. */
    val hasEarlier: Boolean,
    val hasLater: Boolean,
)

private const val HOURS = 24
private const val SLOTS_PER_HOUR = SLOTS / HOURS
private const val LEAST_DAYS = 3

/** The span with [date] in it, seen from [today] at [minute]. [days] may hold more than is needed. */
fun detail(span: Span, date: LocalDate, today: LocalDate, minute: Int, weekStart: DayOfWeek, days: List<Day>): Detail {
    val known = days.filter { it.date <= today && it.total > 0 }.associateBy(Day::date)
    val start = span.start(date, weekStart)
    val end = span.move(start, 1)
    fun between(from: LocalDate, until: LocalDate) = known.values.filter { it.date >= from && it.date < until }
    val inside = between(start, end).sortedBy(Day::date)
    val bars = when (span) {
        Span.Day -> hours(start, known[start], if (start == today) minute else MINUTES_PER_DAY)
        Span.Year -> (0L..11L).map { start.plusMonths(it) }.map { Bar(it, null, mean(between(it, it.plusMonths(1)), today)) }
        else -> generateSequence(start) { it.plusDays(1) }.takeWhile { it < end }.map { Bar(it, null, known[it]?.total) }.toList()
    }
    return Detail(
        span, start, bars,
        total = inside.sumOf(Day::total),
        mean = mean(inside, today),
        best = if (span == Span.Day) null else inside.maxByOrNull(Day::total),
        change = if (span == Span.Day) dayChange(start, today, minute, known) else change(inside, between(span.move(start, -1), start), today),
        hasEarlier = known.keys.any { it < start },
        hasLater = end <= today,
    )
}

private fun hours(date: LocalDate, day: Day?, now: Int): List<Bar> = (0 until HOURS).map { hour ->
    // The hour in progress counts. Later ones are not known yet.
    if (day == null || hour * 60 > now) return@map Bar(date, hour, null)
    val before = if (hour == 0) 0.0 else day.reached[hour * SLOTS_PER_HOUR - 1]
    Bar(date, hour, day.reached[(hour + 1) * SLOTS_PER_HOUR - 1] - before)
}

/** Today is not over, so it would pull every mean down. It only counts when it is all there is. */
private fun mean(days: List<Day>, today: LocalDate): Double? =
    days.filter { it.date < today }.ifEmpty { days }.map(Day::total).takeIf { it.isNotEmpty() }?.average()

private fun change(now: List<Day>, before: List<Day>, today: LocalDate): Double? {
    val finished = now.filter { it.date < today }
    // One unusual day says nothing about a week.
    if (finished.size < LEAST_DAYS || before.size < LEAST_DAYS) return null
    return finished.map(Day::total).average() / before.map(Day::total).average() - 1
}

/** A day that is still running is compared with the same time a week ago, not with the whole day. */
private fun dayChange(date: LocalDate, today: LocalDate, minute: Int, known: Map<LocalDate, Day>): Double? {
    val day = known[date] ?: return null
    val before = known[date.minusWeeks(1)]?.at(if (date == today) minute.toDouble() else MINUTES_PER_DAY.toDouble()) ?: return null
    return if (before > 0) day.total / before - 1 else null
}

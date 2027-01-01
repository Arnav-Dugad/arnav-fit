package com.arnavdugad.fit.core.model

import java.time.LocalDate
import kotlin.math.ceil

/** Who you race when no friend is around: yourself on other days. */
enum class PastSelf { Yesterday, LastWeek, Usual, Best }

/** You are always person 0 on [day]. [rivals] are the people after that, in the same order. */
class PastTrack(val day: RaceDay, val rivals: List<PastSelf>, val today: Day, val finish: Double, val now: Int, private val others: List<Day>) {
    /** How much a person had at [time], which runs 0..1 from midnight until now. */
    fun amount(person: Int, time: Float): Double = of(person).at(time.toDouble() * now, if (person == 0) now else MINUTES_PER_DAY)

    private fun of(person: Int) = if (person == 0) today else others[person - 1]
}

/** What to tell someone about their place, before it becomes a sentence. */
sealed interface Chase {
    data class Behind(val rival: PastSelf, val gap: Double) : Chase
    data class Leading(val rival: PastSelf, val lead: Double) : Chase
    data object Alone : Chase
}

private const val MOMENTS = 97
private const val USUAL_DAYS = 28
private const val USUAL_NEEDS = 7
private const val WEEK = 7L

/** Room between the best result and the finish line, so that nobody is pinned to the end. */
private const val HEADROOM = 1.08

/** [history] may hold any days; today and days without data are ignored. */
fun pastTrack(today: Day, history: List<Day>, now: Int, metric: Metric): PastTrack {
    val past = history.filter { it.date < today.date && it.total > 0 }.associateBy { it.date }
    val recent = past.values.filter { it.date >= today.date.minusDays(USUAL_DAYS.toLong()) }
    val rivals = buildList {
        past[today.date.minusDays(1)]?.let { add(PastSelf.Yesterday to it) }
        past[today.date.minusDays(WEEK)]?.let { add(PastSelf.LastWeek to it) }
        usualDay(today.date, recent)?.let { add(PastSelf.Usual to it) }
        // The best day is not shown twice when it was yesterday or a week ago.
        recent.maxByOrNull { it.total }?.takeIf { best -> none { it.second === best } }?.let { add(PastSelf.Best to it) }
    }
    val most = (rivals.map { it.second.total } + today.total).max()
    val finish = ceil((most * HEADROOM).coerceAtLeast(metric.smallestGoal) / metric.goalStep) * metric.goalStep
    val minutes = now.coerceIn(1, MINUTES_PER_DAY)
    fun progress(day: Day, until: Int) = FloatArray(MOMENTS) { k -> (day.at(minutes * k / (MOMENTS - 1.0), until) / finish).toFloat() }
    val rows = listOf(progress(today, minutes)) + rivals.map { progress(it.second, MINUTES_PER_DAY) }
    return PastTrack(RaceDay(rows), rivals.map { it.first }, today, finish, minutes, rivals.map { it.second })
}

/** The middle value at every quarter hour. One very busy or very lazy day barely moves it. */
fun usualDay(date: LocalDate, days: List<Day>): Day? {
    if (days.size < USUAL_NEEDS) return null
    val reached = List(SLOTS) { slot -> days.map { it.reached[slot] }.median() }
    return Day(date, reached.last(), reached)
}

/** The next one ahead, or the closest one behind if nobody is. [time] runs 0..1 until now. */
fun PastTrack.chase(time: Float = 1f): Chase {
    val mine = amount(0, time)
    val theirs = rivals.indices.map { rivals[it] to amount(it + 1, time) }
    val ahead = theirs.filter { it.second > mine }.minByOrNull { it.second }
    val behind = theirs.maxByOrNull { it.second }
    return when {
        ahead != null -> Chase.Behind(ahead.first, ahead.second - mine)
        behind != null -> Chase.Leading(behind.first, mine - behind.second)
        else -> Chase.Alone
    }
}

internal fun List<Double>.median(): Double {
    val sorted = sorted()
    val middle = size / 2
    return if (size % 2 == 1) sorted[middle] else (sorted[middle - 1] + sorted[middle]) / 2
}

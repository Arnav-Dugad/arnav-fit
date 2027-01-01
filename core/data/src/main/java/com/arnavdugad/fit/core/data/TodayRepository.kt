package com.arnavdugad.fit.core.data

import com.arnavdugad.fit.core.model.Detail
import com.arnavdugad.fit.core.model.Metric
import com.arnavdugad.fit.core.model.Span
import com.arnavdugad.fit.core.model.Today
import com.arnavdugad.fit.core.model.detail
import com.arnavdugad.fit.core.model.today
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import java.time.Clock
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit
import javax.inject.Inject
import kotlin.coroutines.CoroutineContext

/** Today from what is stored on the phone. It moves on by itself every minute, and at midnight. */
class TodayRepository internal constructor(private val days: DayRepository, private val settings: Settings, private val work: CoroutineContext) {
    @Inject constructor(days: DayRepository, settings: Settings) : this(days, settings, Dispatchers.Default)

    /** [clock] brings the time zone along, so travelling needs a new flow and nothing else. */
    @OptIn(ExperimentalCoroutinesApi::class)
    fun today(clock: Clock = Clock.systemDefaultZone()): Flow<Today> = minutes(clock).flatMapLatest { now ->
        val from = now.toLocalDate().minusDays(HISTORY_DAYS)
        val all = combine(Metric.entries.map { days.days(it, from) }) { lists -> Metric.entries.zip(lists.toList()).toMap() }
        combine(all, settings.choices) { known, choices ->
            today(now.toLocalDate(), now.hour * 60 + now.minute, known, choices.goals, choices.restDays, choices.daysOff)
        }
    }.flowOn(work)

    /** Today as it was when steps were last read, for places that cannot keep reading. Null if that was not today. */
    suspend fun lastRead(clock: Clock = Clock.systemDefaultZone()): Today? {
        val at = days.readAt(Metric.Steps, LocalDate.now(clock)) ?: return null
        return today(Clock.fixed(minOf(at, clock.instant()), clock.zone)).first()
    }

    /** The numbers behind one chart. All stored days are read, to know if there is anything earlier to go back to. */
    @OptIn(ExperimentalCoroutinesApi::class)
    fun detail(metric: Metric, span: Span, date: LocalDate, weekStart: DayOfWeek, clock: Clock = Clock.systemDefaultZone()): Flow<Detail> =
        minutes(clock).flatMapLatest { now ->
            days.days(metric, LocalDate.EPOCH).map { detail(span, date, now.toLocalDate(), now.hour * 60 + now.minute, weekStart, it) }
        }.flowOn(work)

    private fun minutes(clock: Clock): Flow<ZonedDateTime> = flow {
        while (true) {
            val now = ZonedDateTime.now(clock)
            emit(now.truncatedTo(ChronoUnit.MINUTES))
            delay(ChronoUnit.MILLIS.between(now, now.truncatedTo(ChronoUnit.MINUTES).plusMinutes(1)).coerceAtLeast(1))
        }
    }.distinctUntilChanged()
}

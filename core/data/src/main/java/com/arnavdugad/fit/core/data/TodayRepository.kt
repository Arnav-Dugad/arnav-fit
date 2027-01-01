package com.arnavdugad.fit.core.data

import com.arnavdugad.fit.core.model.Metric
import com.arnavdugad.fit.core.model.Today
import com.arnavdugad.fit.core.model.today
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import java.time.Clock
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit
import javax.inject.Inject

/** Today from what is stored on the phone. It moves on by itself every minute, and at midnight. */
class TodayRepository @Inject constructor(private val days: DayRepository, private val settings: Settings) {
    /** [clock] brings the time zone along, so travelling needs a new flow and nothing else. */
    @OptIn(ExperimentalCoroutinesApi::class)
    fun today(clock: Clock = Clock.systemDefaultZone()): Flow<Today> = minutes(clock).flatMapLatest { now ->
        val from = now.toLocalDate().minusDays(HISTORY_DAYS)
        val all = combine(Metric.entries.map { days.days(it, from) }) { lists -> Metric.entries.zip(lists.toList()).toMap() }
        combine(all, settings.choices) { known, choices ->
            today(now.toLocalDate(), now.hour * 60 + now.minute, known, choices.goals, choices.restDays, choices.daysOff)
        }
    }

    private fun minutes(clock: Clock): Flow<ZonedDateTime> = flow {
        while (true) {
            val now = ZonedDateTime.now(clock)
            emit(now.truncatedTo(ChronoUnit.MINUTES))
            delay(ChronoUnit.MILLIS.between(now, now.truncatedTo(ChronoUnit.MINUTES).plusMinutes(1)).coerceAtLeast(1))
        }
    }.distinctUntilChanged()
}

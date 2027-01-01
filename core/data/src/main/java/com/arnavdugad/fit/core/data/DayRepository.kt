package com.arnavdugad.fit.core.data

import com.arnavdugad.fit.core.database.DayDao
import com.arnavdugad.fit.core.database.DayEntity
import com.arnavdugad.fit.core.health.DailySource
import com.arnavdugad.fit.core.model.Day
import com.arnavdugad.fit.core.model.Metric
import com.arnavdugad.fit.core.model.SLOTS
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

/** Health Connect shares the 30 days before permission was given, and never more. */
const val HISTORY_DAYS = 29L

/** A watch can hand in its steps days late, so a day is only final once it was read after this. */
private const val FINAL_AFTER_DAYS = 3L

enum class Refresh { Done, NotAllowed, Failed }

/** Days on this phone. Screens watch [days]; [refresh] is the only thing that talks to Health Connect. */
@Singleton
class DayRepository @Inject constructor(private val dao: DayDao, private val source: DailySource) {
    private val oneAtATime = Mutex()

    fun days(metric: Metric, from: LocalDate): Flow<List<Day>> =
        dao.since(metric.id, from.toEpochDay()).map { rows -> rows.mapNotNull(DayEntity::toDay) }

    /** Reads today and every earlier day that could still have changed. Each day is saved as it arrives. */
    suspend fun refresh(metric: Metric, now: Instant, zone: ZoneId): Refresh = oneAtATime.withLock {
        if (!source.isAllowed(metric)) return Refresh.NotAllowed
        val today = now.atZone(zone).toLocalDate()
        val from = today.minusDays(HISTORY_DAYS)
        val read = dao.readTimes(metric.id, from.toEpochDay()).associate { it.date to it.readAtMs }
        // Newest first: today appears at once, and history fills in behind it.
        for (ago in 0..HISTORY_DAYS) {
            val date = today.minusDays(ago)
            val finalFrom = date.plusDays(1 + FINAL_AFTER_DAYS).atStartOfDay(zone).toInstant()
            if (read[date.toEpochDay()]?.let { it >= finalFrom.toEpochMilli() } == true) continue
            val day = source.day(metric, date, now, zone) ?: return Refresh.Failed
            dao.save(listOf(day.toEntity(metric, now)))
        }
        Refresh.Done
    }

    /** Forgets everything read so far. Health Connect keeps its own copy. */
    suspend fun clear() = dao.clear()
}

private fun Day.toEntity(metric: Metric, now: Instant) = DayEntity(
    metric.id, date.toEpochDay(), total, reached.joinToString(",") { String.format(Locale.ROOT, "%.1f", it) }, now.toEpochMilli(),
)

/** A row that cannot be read is left out, and the next refresh replaces it. */
private fun DayEntity.toDay(): Day? = reached.split(",").mapNotNull(String::toDoubleOrNull)
    .takeIf { it.size == SLOTS }?.let { Day(LocalDate.ofEpochDay(date), total, it) }

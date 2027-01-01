package com.arnavdugad.fit.core.data

import com.arnavdugad.fit.core.database.DayDao
import com.arnavdugad.fit.core.database.DayEntity
import com.arnavdugad.fit.core.database.DayReadTime
import com.arnavdugad.fit.core.health.DailySource
import com.arnavdugad.fit.core.model.Day
import com.arnavdugad.fit.core.model.Metric
import com.arnavdugad.fit.core.model.SLOTS
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

internal class FakeDao : DayDao {
    val rows = MutableStateFlow(emptyMap<Pair<String, Long>, DayEntity>())

    override suspend fun save(days: List<DayEntity>) {
        rows.value += days.associateBy { it.metric to it.date }
    }

    override fun since(metric: String, from: Long): Flow<List<DayEntity>> =
        rows.map { all -> all.values.filter { it.metric == metric && it.date >= from }.sortedBy { it.date } }

    override suspend fun readTimes(metric: String, from: Long) = since(metric, from).first().map { DayReadTime(it.date, it.readAtMs) }

    override suspend fun clear() {
        rows.value = emptyMap()
    }
}

internal class FakeHealth : DailySource {
    override var isAvailable = true
    var allowed = true
    var failOn: LocalDate? = null
    val totals = mutableMapOf<LocalDate, Double>()
    val asked = mutableListOf<LocalDate>()

    override suspend fun isAllowed(metric: Metric) = allowed

    override suspend fun isAllowedInBackground() = allowed

    override suspend fun day(metric: Metric, date: LocalDate, now: Instant, zone: ZoneId): Day? {
        asked += date
        if (date == failOn) return null
        return Day.of(date, totals[date] ?: 0.0, List(SLOTS) { 1.0 })
    }
}

class DayRepositoryTest {
    private val zone = ZoneId.of("Europe/Berlin")
    private val today = LocalDate.of(2027, 3, 29) // The day after the clocks went forward.
    private val now = today.atTime(15, 0).atZone(zone).toInstant()
    private val dao = FakeDao()
    private val health = FakeHealth()
    private val days = DayRepository(dao, health)

    @Test
    fun `the first read fetches today first and then the whole history`() = runTest {
        health.totals[today] = 4_321.0
        assertEquals(Refresh.Done, days.refresh(Metric.Steps, now, zone))
        assertEquals(today, health.asked.first())
        assertEquals(HISTORY_DAYS.toInt() + 1, health.asked.size)
        val saved = days.days(Metric.Steps, today.minusDays(HISTORY_DAYS)).first()
        assertEquals(4_321.0, saved.last().total, 0.0)
        assertEquals(4_321.0, saved.last().reached.last(), 0.05)
    }

    @Test
    fun `later reads only ask for days that can still change`() = runTest {
        days.refresh(Metric.Steps, now, zone)
        health.asked.clear()
        days.refresh(Metric.Steps, now + Duration.ofMinutes(10), zone)
        assertEquals(listOf(today), health.asked)
        health.asked.clear()
        days.refresh(Metric.Steps, now + Duration.ofMinutes(20), zone, everything = true)
        assertEquals(4, health.asked.size)
        health.asked.clear()
        days.refresh(Metric.Steps, now + Duration.ofMinutes(60), zone)
        // Today and the three days before it. The older ones were read after they became final.
        assertEquals(listOf(0L, 1L, 2L, 3L).map(today::minusDays), health.asked)
    }

    @Test
    fun `steps that a watch hands in late replace the old number`() = runTest {
        val late = today.minusDays(2)
        health.totals[late] = 1_000.0
        days.refresh(Metric.Steps, now, zone)
        health.totals[late] = 9_000.0
        days.refresh(Metric.Steps, now + Duration.ofHours(3), zone)
        assertEquals(9_000.0, days.days(Metric.Steps, late).first().first().total, 0.0)
    }

    @Test
    fun `a day that was read early is read again once it is final`() = runTest {
        days.refresh(Metric.Steps, now, zone)
        health.asked.clear()
        days.refresh(Metric.Steps, now + Duration.ofDays(5), zone)
        // Today was read while it still ran, so five days later it is asked for once more.
        assertTrue(today in health.asked)
        assertTrue(today.minusDays(5) !in health.asked)
    }

    @Test
    fun `without permission nothing is read and nothing is lost`() = runTest {
        health.totals[today] = 500.0
        days.refresh(Metric.Steps, now, zone)
        health.allowed = false
        health.asked.clear()
        assertEquals(Refresh.NotAllowed, days.refresh(Metric.Steps, now, zone))
        health.isAvailable = false
        assertEquals(Refresh.Missing, days.refresh(Metric.Steps, now, zone))
        assertTrue(health.asked.isEmpty())
        assertEquals(500.0, days.days(Metric.Steps, today).first().single().total, 0.0)
    }

    @Test
    fun `a failure keeps what already arrived and the next read carries on`() = runTest {
        health.failOn = today.minusDays(6)
        assertEquals(Refresh.Failed, days.refresh(Metric.Steps, now, zone))
        assertEquals(6, dao.rows.value.size)
        health.failOn = null
        assertEquals(Refresh.Done, days.refresh(Metric.Steps, now, zone))
        assertEquals(HISTORY_DAYS.toInt() + 1, dao.rows.value.size)
    }

    @Test
    fun `metrics do not mix and a damaged row is left out`() = runTest {
        health.totals[today] = 70.0
        days.refresh(Metric.Floors, now, zone)
        assertTrue(days.days(Metric.Steps, today).first().isEmpty())
        dao.save(listOf(DayEntity("floors", today.toEpochDay(), 70.0, "1,2,oops", 0)))
        assertTrue(days.days(Metric.Floors, today).first().isEmpty())
    }
}

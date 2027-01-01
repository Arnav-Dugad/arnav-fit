package com.arnavdugad.fit.core.data

import com.arnavdugad.fit.core.model.Chase
import com.arnavdugad.fit.core.model.Goal
import com.arnavdugad.fit.core.model.Metric
import com.arnavdugad.fit.core.model.PastSelf
import com.arnavdugad.fit.core.model.Span
import com.arnavdugad.fit.core.model.Streak
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Clock
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.coroutines.EmptyCoroutineContext

class TodayRepositoryTest {
    private val zone = ZoneId.of("Asia/Kolkata")
    private val date = LocalDate.of(2027, 1, 12)
    private val noon = date.atTime(12, 0).atZone(zone).toInstant()
    private val health = FakeHealth()
    private val days = DayRepository(FakeDao(), health)
    private val settings = Settings(MemoryStore())
    private val today = TodayRepository(days, settings, EmptyCoroutineContext)

    @Test
    fun `a first day works with nothing at all`() = runTest {
        val state = today.today(Clock.fixed(noon, zone)).first()
        assertEquals(Chase.Alone, state.chase)
        assertEquals(Goal(3_000.0, chosen = false), state.goal)
        assertEquals(emptyList<Any>(), state.metrics)
        assertEquals(Streak(0, todayDone = false), state.streak)
    }

    @Test
    fun `history gives rivals, a goal, a streak and the numbers of the day`() = runTest {
        for (ago in 1L..29L) health.totals[date.minusDays(ago)] = 6_000.0
        health.totals[date] = 1_000.0
        days.refresh(Metric.Steps, noon, zone)
        val state = today.today(Clock.fixed(noon, zone)).first()
        // All days are alike here, so yesterday is the one to catch, with 3,000 steps by noon.
        assertEquals(PastSelf.Yesterday, (state.chase as Chase.Behind).rival)
        assertEquals(Goal(6_500.0, chosen = false), state.goal)
        val steps = state.metrics.single()
        assertEquals(1_000.0, steps.total, 0.0)
        assertEquals(6_000.0, steps.usual!!, 0.1)
        assertEquals(0.0, steps.trend!!, 0.001)
        assertEquals(14, steps.recent.size)
        settings.goal(Metric.Steps, 6_000.0)
        val chosen = today.today(Clock.fixed(noon, zone)).first()
        assertEquals(Goal(6_000.0, chosen = true), chosen.goal)
        assertEquals(29, chosen.streak.days)
    }

    @Test
    fun `a widget shows the moment steps were read, and nothing from yesterday`() = runTest {
        assertNull(today.lastRead(Clock.fixed(noon, zone)))
        health.totals[date] = 1_000.0
        days.refresh(Metric.Steps, noon, zone)
        val later = today.lastRead(Clock.fixed(noon.plusSeconds(3 * 3_600), zone))!!
        assertEquals(12 * 60, later.minute)
        assertEquals(1_000.0, later.metrics.single().total, 0.0)
        assertNull(today.lastRead(Clock.fixed(noon.plusSeconds(24 * 3_600), zone)))
    }

    @Test
    fun `a chart reads what is stored`() = runTest {
        for (ago in 0L..29L) health.totals[date.minusDays(ago)] = 6_000.0
        days.refresh(Metric.Steps, noon, zone)
        val week = today.detail(Metric.Steps, Span.Week, date, DayOfWeek.MONDAY, Clock.fixed(noon, zone)).first()
        assertEquals(2, week.bars.count { it.value != null }) // Monday and today, a Tuesday.
        assertEquals(6_000.0, week.mean!!, 0.1)
        assertTrue(week.hasEarlier)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `it moves on every minute and into the next day`() = runTest {
        val start = date.atTime(23, 58, 30).atZone(zone).toInstant()
        // A clock that follows the test's own time.
        val clock = object : Clock() {
            override fun getZone(): ZoneId = this@TodayRepositoryTest.zone
            override fun withZone(other: ZoneId): Clock = this
            override fun instant(): Instant = start.plusMillis(currentTime)
        }
        val states = today.today(clock).take(3).toList()
        assertEquals(listOf(1_438, 1_439, 0), states.map { it.minute })
        assertEquals(listOf(date, date, date.plusDays(1)), states.map { it.date })
        assertNull(states.last().metrics.firstOrNull())
    }
}

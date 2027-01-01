package com.arnavdugad.fit.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

class DayTest {
    private val today = LocalDate.of(2027, 3, 10)

    /** Everything happens in the quarter hour that starts at [hour]. */
    private fun burst(date: LocalDate, total: Double, hour: Int) = Day.of(date, total, List(SLOTS) { if (it == hour * 4) 1.0 else 0.0 })
    private fun even(date: LocalDate, total: Double) = Day.of(date, total, List(SLOTS) { 1.0 })

    @Test
    fun `the shape is scaled to the trusted total`() {
        // The phone counted 900 in two bursts, but the day's merged total is 1,200.
        val day = Day.of(today, 1_200.0, List(SLOTS) { if (it == 32) 300.0 else if (it == 60) 600.0 else 0.0 })
        assertEquals(0.0, day.at(8 * 60.0), 0.001)
        assertEquals(400.0, day.at(9 * 60.0), 0.001)
        assertEquals(1_200.0, day.at(24 * 60.0), 0.001)
    }

    @Test
    fun `no data is zero and not an error`() {
        assertEquals(0.0, Day.of(today, 0.0, List(SLOTS) { 0.0 }).at(900.0), 0.0)
    }

    @Test
    fun `the quarter hour in progress ends now`() {
        val day = burst(today, 800.0, hour = 9)
        // At 9:05 all 800 are already walked, although the quarter hour ends at 9:15.
        assertEquals(800.0, day.at(545.0, now = 545), 0.001)
        assertEquals(400.0, day.at(542.5, now = 545), 0.001)
        assertEquals(0.0, day.at(540.0, now = 540), 0.001)
    }

    @Test
    fun `you race yesterday, last week, your usual day and your best`() {
        val history = (1L..20L).map { even(today.minusDays(it), 6_000.0 + it) } + even(today.minusDays(21), 15_000.0)
        val track = pastTrack(burst(today, 5_000.0, hour = 7), history, now = 12 * 60, Metric.Steps)
        assertEquals(listOf(PastSelf.Yesterday, PastSelf.LastWeek, PastSelf.Usual, PastSelf.Best), track.rivals)
        // At noon an even day is half done, so only the best day is ahead of 5,000.
        assertEquals(7_500.0, track.amount(4, 1f), 1.0)
        val chase = track.chase() as Chase.Behind
        assertEquals(PastSelf.Best, chase.rival)
        assertEquals(2_500.0, chase.gap, 1.0)
        assertTrue("nobody is past the finish", (0..4).all { track.day.place(it, 1f) < 1f })
        assertEquals(0.0, track.finish % 500, 0.0)
    }

    @Test
    fun `the best day is not shown twice`() {
        val history = (1L..10L).map { even(today.minusDays(it), if (it == 1L) 20_000.0 else 5_000.0) }
        assertEquals(listOf(PastSelf.Yesterday, PastSelf.LastWeek, PastSelf.Usual), pastTrack(even(today, 10.0), history, 600, Metric.Steps).rivals)
    }

    @Test
    fun `a first day has nobody to race and still works`() {
        for (now in listOf(0, 1, 1_440)) {
            val track = pastTrack(even(today, 0.0), emptyList(), now, Metric.Steps)
            assertEquals(Chase.Alone, track.chase())
            assertEquals(0f, track.day.place(0, 1f), 0f)
            assertEquals(1, track.day.lanes(50).size)
        }
    }

    @Test
    fun `in front of everyone you hear how far you lead`() {
        val track = pastTrack(burst(today, 9_000.0, hour = 8), listOf(even(today.minusDays(1), 4_000.0)), 720, Metric.Steps)
        // Yesterday had 2,000 by noon.
        assertEquals(Chase.Leading(PastSelf.Yesterday, 7_000.0), track.chase())
    }

    @Test
    fun `one wild day does not change a usual day much`() {
        val calm = (1L..8L).map { even(today.minusDays(it), 5_000.0) }
        assertEquals(5_000.0, usualDay(today, calm + even(today.minusDays(9), 60_000.0))!!.total, 0.001)
        assertNull(usualDay(today, calm.take(6)))
    }

    @Test
    fun `the last week tells rest from missed, and today stays open`() {
        fun day(ago: Long, total: Double) = today.minusDays(ago) to total
        // Today is Wednesday, and Sunday is a rest day.
        val totals = mapOf(day(0, 100.0), day(1, 900.0), day(2, 900.0), day(4, 900.0), day(5, 10.0))
        val week = listOf(DayMark.Rest, DayMark.Missed, DayMark.Done, DayMark.Rest, DayMark.Done, DayMark.Done, DayMark.Open)
        assertEquals(week, lastWeek(today, totals, 500.0, setOf(DayOfWeek.SUNDAY), off = setOf(today.minusDays(6))))
        assertEquals(DayMark.Done, lastWeek(today, totals + day(0, 500.0), 500.0, emptySet()).last())
    }

    @Test
    fun `rest and sick days keep a streak without adding to it`() {
        fun day(ago: Long, total: Double) = today.minusDays(ago) to total
        // Today is Wednesday. Sunday (3 days ago) is a planned rest day.
        val totals = mapOf(day(0, 100.0), day(1, 900.0), day(2, 900.0), day(3, 0.0), day(4, 900.0), day(5, 10.0), day(6, 900.0))
        assertEquals(Streak(3, todayDone = false), streak(today, totals, 500.0, setOf(DayOfWeek.SUNDAY)))
        assertEquals(Streak(2, todayDone = false), streak(today, totals, 500.0, emptySet()))
        assertEquals(Streak(4, todayDone = false), streak(today, totals, 500.0, setOf(DayOfWeek.SUNDAY), off = setOf(today.minusDays(5))))
        assertEquals(Streak(3, todayDone = true), streak(today, totals + day(0, 500.0), 500.0, emptySet()))
        assertEquals(Streak(0, todayDone = false), streak(today, emptyMap(), 500.0, DayOfWeek.entries.toSet()))
    }

    @Test
    fun `a goal is a little above usual, round, and never tiny`() {
        val totals = (1L..10L).associate { today.minusDays(it) to 7_000.0 }
        assertEquals(7_500.0, suggestedGoal(Metric.Steps, today, totals)!!, 0.0)
        assertEquals(3_000.0, suggestedGoal(Metric.Steps, today, totals.mapValues { 200.0 })!!, 0.0)
        assertNull(suggestedGoal(Metric.Steps, today, totals.filterKeys { it > today.minusDays(5) }))
    }

    @Test
    fun `a trend needs enough days on both sides`() {
        val totals = (1L..7L).associate { today.minusDays(it) to 6_600.0 } + (8L..14L).associate { today.minusDays(it) to 6_000.0 }
        assertEquals(0.1, weekTrend(today, totals)!!, 0.0001)
        assertNull(weekTrend(today, totals.filterKeys { it >= today.minusDays(10) }))
    }
}

package com.arnavdugad.fit.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

class DetailTest {
    /** A Thursday. */
    private val today = LocalDate.of(2027, 1, 14)
    private val even = List(SLOTS) { 1.0 }
    private fun day(date: LocalDate, total: Double) = Day.of(date, total, even)
    private fun last(days: Long, total: (Long) -> Double) = (0..days).map { day(today.minusDays(it), total(it)) }
    private fun detail(span: Span, days: List<Day>, date: LocalDate = today, minute: Int = 720, start: DayOfWeek = DayOfWeek.MONDAY) =
        detail(span, date, today, minute, start, days)

    @Test
    fun `hours of a running day end now`() {
        // The running day has its steps before noon only.
        val running = Day.of(today, 1_200.0, List(SLOTS) { if (it < SLOTS / 2) 1.0 else 0.0 })
        val detail = detail(Span.Day, listOf(running, day(today.minusWeeks(1), 2_000.0)), minute = 725)
        assertEquals(24, detail.bars.size)
        assertEquals(100.0, detail.bars[11].value!!, 0.01)
        assertEquals(0.0, detail.bars[12].value!!, 0.01)
        assertNull(detail.bars[13].value)
        assertEquals(1_200.0, detail.bars.sumOf { it.value ?: 0.0 }, 0.01)
        // By five past twelve a week ago it was 1,007, not 2,000.
        assertEquals(1_200 / 1_006.94 - 1, detail.change!!, 0.001)
        assertNull(detail.best)
        assertTrue(detail.hasEarlier)
        assertFalse(detail.hasLater)
    }

    @Test
    fun `a week starts where the person's week starts`() {
        val days = last(20) { if (it == 0L) 500.0 else if (it <= 3) 6_600.0 else 6_000.0 }
        val monday = detail(Span.Week, days)
        assertEquals(LocalDate.of(2027, 1, 11), monday.start)
        assertEquals(listOf(6_600.0, 6_600.0, 6_600.0, 500.0, null, null, null), monday.bars.map { it.value })
        // Today is not over, so it does not pull the mean down.
        assertEquals(6_600.0, monday.mean!!, 0.01)
        assertEquals(0.1, monday.change!!, 0.001)
        assertEquals(20_300.0, monday.total, 0.01)
        assertEquals(LocalDate.of(2027, 1, 10), detail(Span.Week, days, start = DayOfWeek.SUNDAY).start)
        val before = detail(Span.Week, days, date = today.minusWeeks(1))
        assertTrue(before.hasLater)
        assertEquals(7, before.bars.count { it.value != null })
    }

    @Test
    fun `days without data are gaps and not zeros`() {
        val detail = detail(Span.Month, listOf(day(today.minusDays(2), 4_000.0), day(today.minusDays(5), 8_000.0), day(today.minusDays(6), 0.0)))
        assertEquals(31, detail.bars.size)
        assertEquals(2, detail.bars.count { it.value != null })
        assertEquals(6_000.0, detail.mean!!, 0.01)
        assertEquals(today.minusDays(5), detail.best!!.date)
        assertNull(detail.change)
        assertFalse(detail.hasEarlier)
    }

    @Test
    fun `a year shows the mean day of each month`() {
        val detail = detail(Span.Year, last(400) { if (it == 0L) 10.0 else 5_000.0 })
        assertEquals(12, detail.bars.size)
        assertEquals(5_000.0, detail.bars[0].value!!, 0.01)
        assertEquals(11, detail.bars.count { it.value == null })
        assertEquals(12, detail(Span.Year, last(400) { 5_000.0 }, date = today.minusYears(1)).bars.count { it.value != null })
    }

    @Test
    fun `the first day ever and no day at all`() {
        val first = detail(Span.Week, listOf(day(today, 900.0)))
        assertEquals(900.0, first.mean!!, 0.01)
        assertNull(first.change)
        for (span in Span.entries) {
            val empty = detail(span, emptyList())
            assertTrue(empty.bars.all { it.value == null })
            assertNull(empty.mean)
            assertEquals(0.0, empty.total, 0.0)
        }
    }
}

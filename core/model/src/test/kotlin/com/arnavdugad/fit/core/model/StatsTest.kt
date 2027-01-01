package com.arnavdugad.fit.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class StatsTest {
    private fun fix(ms: Long, lat: Double = 0.0, lon: Double = 0.0, acc: Float = 5f) = Fix(ms, lat, lon, acc)

    @Test
    fun `a perfect minute has full coverage and no gaps`() {
        val stats = recordingStats(0, 60_000, (1L..60L).map { fix(it * 1_000) })
        assertEquals(1f, stats.coverage)
        assertEquals(0, stats.gapsOver3s)
        assertEquals(1_000, stats.longestGapMs)
    }

    @Test
    fun `a recorder that dies early shows the silence at the end`() {
        val stats = recordingStats(0, 60_000, (1L..10L).map { fix(it * 1_000) })
        assertEquals(50_000, stats.longestGapMs)
        assertEquals(1, stats.gapsOver3s)
        assertEquals(10f / 60f, stats.coverage)
    }

    @Test
    fun `waiting for the first fix is not a gap`() {
        val stats = recordingStats(0, 60_000, (20L..60L).map { fix(it * 1_000) })
        assertEquals(20_000, stats.warmUpMs)
        assertEquals(1_000, stats.longestGapMs)
        assertEquals(1f, stats.coverage)
    }

    @Test
    fun `gaps with the screen off are told apart`() {
        val fixes = listOf(fix(1_000), fix(9_000), fix(10_000).copy(screenOff = true), fix(14_000).copy(screenOff = true), fix(15_000))
        val stats = recordingStats(0, 15_000, fixes)
        assertEquals(8_000, stats.longestGapMs)
        assertEquals(4_000, stats.longestGapScreenOffMs)
    }

    @Test
    fun `no fixes at all is one long gap`() {
        val stats = recordingStats(0, 30_000, emptyList())
        assertEquals(30_000, stats.longestGapMs)
        assertEquals(0f, stats.coverage)
        assertEquals(0.0, stats.rawDistanceM, 0.0)
    }

    @Test
    fun `fixes that arrive out of order are measured in time order`() {
        val stats = recordingStats(0, 3_000, listOf(fix(3_000, lat = 0.002), fix(1_000), fix(2_000, lat = 0.001)))
        assertEquals(222.4, stats.rawDistanceM, 0.2)
        assertEquals(1_000, stats.longestGapMs)
    }

    @Test
    fun `one degree of latitude is about 111 km`() {
        assertEquals(111_195.0, distanceM(fix(0), fix(1, lat = 1.0)), 1.0)
    }

    @Test
    fun `screen off time covers a gap in the middle but not the time the screen was on`() {
        val fixes = listOf(fix(1_000), fix(2_000).copy(screenOff = true), fix(8_000).copy(screenOff = true), fix(9_000))
        assertEquals(6_000, recordingStats(0, 9_000, fixes).screenOffMs)
    }

    @Test
    fun `an end before the start is rejected`() {
        assertThrows(IllegalArgumentException::class.java) { recordingStats(10, 0, emptyList()) }
    }

    @Test
    fun `frame percentiles use nearest rank and count missed deadlines`() {
        val durations = LongArray(100) { (it + 1) * 1_000_000L }
        val stats = frameStats(durations, LongArray(100) { 90_000_000L })!!
        assertEquals(50.0, stats.p50Ms, 0.0)
        assertEquals(99.0, stats.p99Ms, 0.0)
        assertEquals(10, stats.missed)
        assertEquals(0.10, stats.missedShare, 1e-9)
    }

    @Test
    fun `no frames gives no result instead of zeros`() = assertNull(frameStats(LongArray(0), LongArray(0)))
}

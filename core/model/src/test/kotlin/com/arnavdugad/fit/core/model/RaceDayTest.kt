package com.arnavdugad.fit.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RaceDayTest {
    // Ann leads early and then stops. Ben is steady and passes her.
    private val ann = floatArrayOf(0f, 0.3f, 0.4f, 0.4f, 0.4f)
    private val ben = floatArrayOf(0f, 0.1f, 0.3f, 0.5f, 0.7f)
    private val day = RaceDay(listOf(ann, ben))

    @Test
    fun `places are read between moments`() {
        assertEquals(0.15f, day.place(0, 0.125f), 1e-6f)
        assertEquals(0.7f, day.place(1, 2f), 1e-6f)
    }

    @Test
    fun `arrival undoes place`() {
        for (time in listOf(0.1f, 0.4f, 0.8f)) assertEquals(time, day.arrival(1, day.place(1, time)), 1e-5f)
    }

    @Test
    fun `a place not reached yet comes after the day, further ones later`() {
        assertTrue(day.arrival(0, 0.5f) > 1f)
        assertTrue(day.arrival(0, 0.9f) > day.arrival(0, 0.5f))
    }

    @Test
    fun `the order changes when someone is passed`() {
        assertEquals(listOf(0, 1), day.order(0.3f))
        assertEquals(listOf(1, 0), day.order(0.9f))
        assertEquals(0, day.rank(1, 0.9f))
    }

    @Test
    fun `one overtake is found, seen from both sides`() {
        val mine = day.overtakes(me = 1).single()
        assertEquals(0, mine.other)
        assertTrue(mine.gained)
        assertEquals(0.625f, mine.time, 0.01f)
        assertEquals(listOf(false), day.overtakes(me = 0).map { it.gained })
    }

    @Test
    fun `lanes follow who got there first and cross at the overtake`() {
        val (annLane, benLane) = day.lanes(200)
        assertEquals(0f, annLane[10], 0.01f)
        assertEquals(1f, benLane[10], 0.01f)
        assertEquals(0f, benLane[190], 0.01f)
        assertEquals(annLane[80], benLane[80], 0.3f) // 40% of the way, where she was caught.
    }

    @Test
    fun `lanes never jump and always share the track`() {
        val lanes = day.lanes(200)
        for (k in 1 until 200) {
            assertTrue(lanes.all { kotlin.math.abs(it[k] - it[k - 1]) < 0.1f })
            assertEquals(1f, lanes.sumOf { it[k].toDouble() }.toFloat(), 1e-3f)
        }
    }
}

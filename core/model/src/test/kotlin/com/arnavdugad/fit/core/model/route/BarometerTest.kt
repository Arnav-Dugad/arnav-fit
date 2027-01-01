package com.arnavdugad.fit.core.model.route

import com.arnavdugad.fit.core.model.Fix
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

class BarometerTest {
    private val random = Random(7)
    private fun hill(second: Int) = 920 + 40 * sin(second / 300.0)
    private fun pressure(height: Double, weather: Double = 8.0) = weather + 1_013.25 * (1 - height / 44_330).pow(1 / 0.190_263)
    private val fixes = (0..3_600).map {
        Fix(it * 1_000L, 48.0 + it * 2.5e-5, 10.0, 5f, altitudeM = hill(it) + random.nextDouble(-9.0, 9.0), speedMps = 2.8f)
    }
    private val readings = (0..3_600 step 5).map { Pressure(it * 1_000L + 300, pressure(hill(it)) + random.nextDouble(-0.06, 0.06)) }

    /** Up 40 m, later up 80 m, and a last rise that the end cuts short. */
    private val truth = (1..3_600).sumOf { (hill(it) - hill(it - 1)).coerceAtLeast(0.0) }

    private fun climbed(heights: Heights) = climb(buildRoute(heights.fixes, Movement.Run).points, heights.barometer)

    @Test
    fun `the shape comes from the pressure and the height from gps`() {
        val heights = heights(fixes, readings)
        assertTrue(heights.barometer)
        heights.fixes.forEachIndexed { i, fix -> assertEquals(hill(i), fix.altitudeM!!, 2.5) }
        assertEquals(truth, climbed(heights).upM, truth * 0.05)
    }

    @Test
    fun `stairs too small for gps are found`() {
        fun steps(second: Int) = 900.0 + if (second % 600 in 200..400) 4.0 else 0.0
        val flat = fixes.mapIndexed { i, fix -> fix.copy(altitudeM = steps(i) + random.nextDouble(-4.0, 4.0)) }
        val fine = heights(flat, (0..3_600 step 5).map { Pressure(it * 1_000L, pressure(steps(it))) })
        assertEquals(24.0, climbed(fine).upM, 2.0)
        assertEquals(0.0, climbed(Heights(flat, barometer = false)).upM, 0.1)
    }

    @Test
    fun `half a recording of pressure is not used at all`() {
        assertEquals(Heights(fixes, false), heights(fixes, readings.take(readings.size / 2)))
        assertEquals(Heights(fixes, false), heights(fixes, emptyList()))
        assertFalse(heights(fixes, readings.map { it.copy(hectopascal = 0.0) }).barometer)
        assertFalse(heights(emptyList(), readings).barometer)
    }

    @Test
    fun `without any gps height the climb still counts`() {
        val heights = heights(fixes.map { it.copy(altitudeM = null) }, readings)
        assertEquals(truth, climbed(heights).upM, truth * 0.05)
    }
}

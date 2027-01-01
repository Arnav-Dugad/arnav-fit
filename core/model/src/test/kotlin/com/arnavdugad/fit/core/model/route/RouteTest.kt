package com.arnavdugad.fit.core.model.route

import com.arnavdugad.fit.core.model.Fix
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.sin

class RouteTest {
    private val seeds = 1..20

    private fun worst(name: String, truth: Double, run: (Int) -> Route): Double {
        val errors = seeds.map { (run(it).distanceM - truth) / truth * 100 }
        println("%-28s worst %+.2f%%, mean %+.2f%%".format(name, errors.maxBy { abs(it) }, errors.average()))
        return errors.maxOf { abs(it) }
    }

    @Test
    fun `a winding run under open sky`() {
        val path = { t: Double -> 3.0 * t to 40 * sin(t / 30) }
        val truth = Simulator.length(1_800, path)
        assertTrue(worst("open sky run", truth) { buildRoute(Simulator(it, 3.0, 0.5, 5f).fixes(1_800, path = path), Movement.Run) } < 2.0)
    }

    @Test
    fun `a run round a track`() {
        val path = { t: Double -> Simulator.track(3.6 * t) }
        val truth = 3.6 * 1_400
        assertTrue(worst("track, 5 km", truth) { buildRoute(Simulator(it, 2.5, 0.5, 4f).fixes(1_400, path = path), Movement.Run) } < 2.0)
    }

    @Test
    fun `a city with tall buildings and wild jumps`() {
        val path = { t: Double -> Simulator.blocks(2.9 * t) }
        val truth = 2.9 * 1_800
        val jump = { s: Int -> if (s % 240 in 100..104) 140.0 else 0.0 }
        assertTrue(worst("city canyon", truth) { buildRoute(Simulator(it, 7.0, 2.0, 14f).fixes(1_800, jump = jump, path = path), Movement.Run) } < 2.0)
    }

    @Test
    fun `a tunnel with a bend in it, bridged by steps`() {
        // 90 seconds without GPS, in which the path turns a right-angled corner.
        val path = { t: Double -> Simulator.blocks(3.0 * t, block = 900.0) }
        val truth = 3.0 * 1_200
        val steps = (0..1_200).map { StepCount(it * 1_000L, (it * 2.7).toInt()) }
        fun fixes(seed: Int) = Simulator(seed, 3.0, 0.5, 5f).fixes(1_200, lost = { it in 255..345 }, path = path)
        assertTrue(worst("tunnel with steps", truth) { buildRoute(fixes(it), Movement.Run, steps) } < 2.0)
        val route = buildRoute(fixes(1), Movement.Run, steps)
        assertEquals(273.0, route.bridgedM, 12.0)
    }

    @Test
    fun `standing still for ten minutes`() {
        fun most(speed: Boolean) = seeds.maxOf { seed ->
            buildRoute(Simulator(seed, 4.0, 0.7, 8f).fixes(600, speed = speed) { 0.0 to 0.0 }, Movement.Walk).distanceM
        }
        val (known, unknown) = most(speed = true) to most(speed = false)
        println("standing still: at most %.1f m, without measured speed %.1f m".format(known, unknown))
        assertTrue(known < 15)
        // Phones without measured speed are rare. Ten minutes may then add a little.
        assertTrue(unknown < 40)
    }

    @Test
    fun `a long hike with rests`() {
        // Six hours: 50 minutes of walking, then 10 of rest.
        fun walked(t: Double) = 1.2 * ((t / 3_600).toInt() * 3_000 + minOf(t % 3_600, 3_000.0))
        val path = { t: Double -> walked(t).let { it to 60 * sin(it / 90) } }
        val truth = Simulator.length(21_600, path)
        assertTrue(worst("long hike", truth) { buildRoute(Simulator(it, 4.0, 0.7, 8f).fixes(21_600, path = path), Movement.Walk) } < 2.0)
        val route = buildRoute(Simulator(1, 4.0, 0.7, 8f).fixes(21_600, path = path), Movement.Walk)
        assertEquals(18_000.0, route.movingMs / 1000.0, 180.0)
    }

    private fun live(fixes: List<Fix>, movement: Movement): List<Live> = LiveRoute(movement).let { route -> fixes.map(route::add) }

    @Test
    fun `the live distance is close, never falls and survives a restart`() {
        val cases = mapOf<String, (Int) -> List<Fix>>(
            "open sky" to { seed -> Simulator(seed, 3.0, 0.5, 5f).fixes(1_800) { 3.0 * it to 40 * sin(it / 30) } },
            "city" to { seed -> Simulator(seed, 7.0, 2.0, 14f).fixes(1_800, jump = { if (it % 240 in 100..104) 140.0 else 0.0 }) { Simulator.blocks(2.9 * it) } },
            "stop and go" to { seed -> Simulator(seed, 3.0, 0.5, 6f).fixes(1_800) { t -> 3.0 * ((t / 120).toInt() * 90 + minOf(t % 120, 90.0)) to 0.0 } },
        )
        for ((name, make) in cases) {
            val off = seeds.map { seed ->
                val fixes = make(seed)
                val states = live(fixes, Movement.Run)
                assertTrue(states.zipWithNext().all { (a, b) -> b.distanceM >= a.distanceM && b.movingMs >= a.movingMs })
                assertEquals(states.last(), live(fixes, Movement.Run).last())
                (states.last().distanceM / buildRoute(fixes, Movement.Run).distanceM - 1) * 100
            }
            println("live against final, %-12s worst %+.2f%%".format(name, off.maxBy { abs(it) }))
            assertTrue(name, off.all { abs(it) < 3 })
        }
    }

    @Test
    fun `a stop is shown within seconds and ends at once`() {
        val fixes = Simulator(6, 2.0, 0.5, 5f).fixes(200) { t -> (if (t < 100) 3 * t else if (t < 150) 300.0 else 300 + 3 * (t - 150)) to 0.0 }
        val states = live(fixes, Movement.Run)
        assertTrue((0..99).none { states[it].paused })
        assertTrue((107..149).all { states[it].paused && states[it].speedMps == 0.0 })
        assertTrue((158..200).none { states[it].paused })
    }

    @Test
    fun `turning round is not a stop`() {
        val path = { t: Double -> (if (t < 300) 3 * t else 1_800 - 3 * t) to 0.0 }
        val route = buildRoute(Simulator(3, 2.0, 0.5, 5f).fixes(600, speed = false, path = path), Movement.Run)
        assertTrue(route.points.filter { it.elapsedMs in 280_000..320_000 }.all { it.moving })
    }

    @Test
    fun `a wrong start is given up when the real place becomes clear`() {
        // The first fixes come from Wi-Fi, two kilometres away.
        val good = Simulator(5, 2.0, 0.5, 5f).fixes(300) { 3 * it to 0.0 }
        val wrong = good.take(5).map { it.copy(latitude = it.latitude + 0.018, accuracyM = 20f) }
        val route = buildRoute(wrong + good.drop(5), Movement.Run)
        assertEquals(885.0, route.distanceM, 20.0)
    }

    @Test
    fun `empty, single and useless input`() {
        assertEquals(0.0, buildRoute(emptyList(), Movement.Run).distanceM, 0.0)
        val one = Fix(0, 48.0, 10.0, 5f)
        assertEquals(1, buildRoute(listOf(one, one), Movement.Run).points.size)
        assertEquals(Route(emptyList(), 1), buildRoute(listOf(one.copy(accuracyM = 900f)), Movement.Run))
        assertTrue(splits(buildRoute(emptyList(), Movement.Run)).isEmpty())
    }

    @Test
    fun `splits add up and the best kilometre is found`() {
        // 2 km at 3 m/s, then one fast kilometre at 4 m/s, then 1 km at 3 m/s.
        fun metres(t: Double) = when {
            t < 2_000 / 3.0 -> 3 * t
            t < 2_000 / 3.0 + 250 -> 2_000 + 4 * (t - 2_000 / 3.0)
            else -> 3_000 + 3 * (t - 2_000 / 3.0 - 250)
        }
        val route = buildRoute(Simulator(2, 2.0, 0.4, 4f).fixes(1_250) { metres(it) to 0.0 }, Movement.Run)
        val splits = splits(route)
        assertEquals(route.distanceM, splits.sumOf { it.distanceM }, 0.01)
        assertEquals(route.movingMs.toDouble(), splits.sumOf { it.movingMs }.toDouble(), 5.0)
        assertEquals(333.0, splits[0].secondsPerKm, 8.0)
        val best = bestEffort(route, 1_000.0)!!
        assertEquals(250.0, best.ms / 1000.0, 4.0)
        assertEquals(2_000.0, best.fromM, 40.0)
        assertNull(bestEffort(route, 5_000.0))
    }

    @Test
    fun `a record is never taken from a guessed stretch`() {
        val steps = (0..600).map { StepCount(it * 1_000L, (it * 2.7).toInt()) }
        val route = buildRoute(Simulator(2, 2.0, 0.4, 4f).fixes(600, lost = { it in 200..400 }) { 3 * it to 0.0 }, Movement.Run, steps)
        assertNull(bestEffort(route, 1_000.0))
        assertNotNull(bestEffort(route, 400.0))
    }

    @Test
    fun `waiting at the start line does not slow a record`() {
        val route = buildRoute(Simulator(4, 1.0, 0.3, 4f).fixes(500) { (if (it < 120) 0.0 else 4 * (it - 120)) to 0.0 }, Movement.Run)
        assertEquals(250.0, bestEffort(route, 1_000.0)!!.ms / 1000.0, 6.0)
    }

    @Test
    fun `noise is not climbing, hills are`() {
        fun points(altitude: (Int) -> Double) = (0..3_600).map { RoutePoint(it * 1_000L, 48.0, 10.0, altitude(it), it * 3.0, it * 1_000L, true, 0.0) }
        val random = java.util.Random(1)
        val flat = climb(points { 200 + 4 * random.nextGaussian() })
        assertEquals(0.0, flat.upM, 0.0)
        // Three hills of 50 m.
        val hills = climb(points { 200 + 25 * (1 - kotlin.math.cos(it / 3_600.0 * 6 * Math.PI)) + 3 * random.nextGaussian() })
        assertEquals(150.0, hills.upM, 15.0)
        assertEquals(150.0, hills.downM, 15.0)
    }
}

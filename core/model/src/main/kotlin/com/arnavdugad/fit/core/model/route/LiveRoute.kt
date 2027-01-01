package com.arnavdugad.fit.core.model.route

import com.arnavdugad.fit.core.model.Fix
import kotlin.math.hypot

/** What the live screen shows. [speedMps] is a calm value over the last seconds, and 0 while paused. */
data class Live(val distanceM: Double = 0.0, val movingMs: Long = 0, val speedMps: Double = 0.0, val paused: Boolean = false, val place: Place? = null)

private const val LOOK_BACK_MS = 8_000L
private const val QUICK_STOP = 2.0
private const val CLEARLY = 2.0

/**
 * Without knowing what comes next, the line still shakes and every shake adds length. So the speed
 * measured by the GPS counts for more than it does afterwards.
 */
private const val LIVE_SPEED_SHARE = 0.7

/**
 * Distance while it happens. It cannot know the future, so [buildRoute] gives the better number
 * afterwards. It never goes down: nobody likes to lose metres in the middle of a run.
 *
 * After the app was killed, feed it the saved fixes again and it ends up in the same state.
 */
class LiveRoute(private val movement: Movement) {
    var state = Live()
        private set

    private val smoother = Smoother(movement.push)
    private var plane: Plane? = null
    private var acceptor: Acceptor? = null
    private var counted: Pair<Fix, Estimate>? = null
    private var runs = 1

    fun add(fix: Fix): Live {
        val last = counted?.first
        if (fix.accuracyM > WORST_ACCURACY_M || (last != null && fix.elapsedMs <= last.elapsedMs)) return state
        val plane = plane ?: Plane(fix.latitude, fix.longitude).also { plane = it }
        val acceptor = acceptor ?: Acceptor(plane, smoother, movement).also { acceptor = it }
        if (acceptor.add(fix)) {
            val restarted = acceptor.runs.size > runs
            runs = acceptor.runs.size
            state = next(acceptor.runs.last(), plane, restarted)
        }
        return state
    }

    private fun next(run: Run, plane: Plane, restarted: Boolean): Live {
        val fix = run.fixes.last()
        val here = run.estimates.last()
        val place = Place(plane.latitude(here.y), plane.longitude(here.x))
        val from = counted
        counted = fix to here
        if (from == null) return state.copy(place = place)
        val ms = fix.elapsedMs - from.first.elapsedMs
        val line = hypot(here.x - from.second.x, here.y - from.second.y)
        // Another place that could not be reached in time: the old one was wrong, and nothing was walked.
        // Without a restart it is only a point that came a little early, and its metres are real.
        if (restarted && line > movement.fastest * ms / 1000) return state.copy(place = place)
        val recent = run.fixes.asReversed().takeWhile { it.elapsedMs >= fix.elapsedMs - LOOK_BACK_MS }
        val paused = if (ms > GAP_MS) line / (ms / 1000.0) < movement.still else isStill(run, recent)
        if (paused) return state.copy(paused = true, speedMps = 0.0, place = place)
        val metres = if (ms > GAP_MS) line else withSpeed(from.first, fix, line, LIVE_SPEED_SHARE)
        return Live(state.distanceM + metres, state.movingMs + ms, pace(run, recent), paused = false, place)
    }

    private fun isStill(run: Run, recent: List<Fix>): Boolean {
        val seconds = recent.first().seconds - recent.last().seconds
        if (recent.size < 3 || seconds < LOOK_BACK_MS / 2000.0 || setsOff(run, recent)) return false
        val speeds = recent.mapNotNull(Fix::speedMps).sorted()
        if (recent.all { it.accuracyM <= SHARP_M } && reach(run, recent.size) < movement.still * seconds) return true
        // Measured speed shows a stop within seconds. Without it, only staying in one place does.
        if (speeds.size > recent.size / 2) return speeds[speeds.size / 2] < movement.still
        return reach(run, recent.size) < movement.still * seconds * QUICK_STOP
    }

    /** Starting again shows at once in both the speed and the place. Waiting for more would lose metres at every traffic light. */
    private fun setsOff(run: Run, recent: List<Fix>): Boolean {
        val now = run.estimates.last()
        return recent.take(2).all { (it.speedMps ?: 0f) > movement.still * CLEARLY } && hypot(now.vx, now.vy) > movement.still
    }

    private fun pace(run: Run, recent: List<Fix>): Double {
        val speeds = recent.mapNotNull(Fix::speedMps)
        if (speeds.size > recent.size / 2) return speeds.average()
        return run.estimates.last().let { hypot(it.vx, it.vy) }
    }

    private fun reach(run: Run, count: Int): Double {
        val last = run.estimates.last()
        return run.estimates.takeLast(count).maxOf { hypot(it.x - last.x, it.y - last.y) }
    }
}

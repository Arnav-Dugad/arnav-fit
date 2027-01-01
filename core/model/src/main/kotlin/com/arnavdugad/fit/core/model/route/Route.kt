package com.arnavdugad.fit.core.model.route

import com.arnavdugad.fit.core.model.Fix
import com.arnavdugad.fit.core.model.distanceM
import kotlin.math.hypot

/** What the pipeline may assume about how someone moves. Speeds are in metres a second. */
enum class Movement(
    /** Faster than this is a GPS error. */
    internal val fastest: Double,
    /** Slower than this, for a while, is standing still. */
    internal val still: Double,
    internal val push: Double,
) {
    Walk(fastest = 4.5, still = 0.30, push = 0.08),
    Run(fastest = 12.0, still = 0.50, push = 0.5),
    Ride(fastest = 30.0, still = 0.80, push = 1.5),
}

/** The phone's running step count at a moment. */
data class StepCount(val elapsedMs: Long, val steps: Int)

data class RoutePoint(
    val elapsedMs: Long,
    val latitude: Double,
    val longitude: Double,
    val altitudeM: Double?,
    /** Distance from the start, along the route. */
    val distanceM: Double,
    /** Time spent moving until here. */
    val movingMs: Long,
    val moving: Boolean,
    /** Metres of the distance so far that were bridged without GPS. */
    val bridgedM: Double,
)

data class Route(val points: List<RoutePoint>, val rejected: Int) {
    val distanceM: Double get() = points.lastOrNull()?.distanceM ?: 0.0
    val movingMs: Long get() = points.lastOrNull()?.movingMs ?: 0
    val elapsedMs: Long get() = if (points.isEmpty()) 0 else points.last().elapsedMs - points.first().elapsedMs
    val bridgedM: Double get() = points.lastOrNull()?.bridgedM ?: 0.0
}

internal const val WORST_ACCURACY_M = 60f
internal const val GAP_MS = 10_000L

/** Up to this accuracy, a place that does not change means standing still, whatever the measured speed says. */
internal const val SHARP_M = 10f

private const val WINDOW_MS = 7_500L
private const val ACCURACY_SHARE = 0.6
private const val MOST_ROOM_M = 6.0

/** With a measured speed that says "still", the place may wander this much further. */
private const val SURE_STOP = 2.5

/** Up to this accuracy the line alone is trusted. Ten metres worse, measured speed has most of the say. */
private const val GOOD_ACCURACY_M = 4.0
private const val FADE_M = 10.0
private const val MOST_SPEED_SHARE = 0.85
private const val STEPS_TO_LEARN = 200

/**
 * Turns raw fixes into a route that can be trusted: bad fixes out, noise smoothed, stops found and
 * GPS gaps bridged. The raw fixes are never changed, so a better version can always start over.
 */
fun buildRoute(fixes: List<Fix>, movement: Movement, steps: List<StepCount> = emptyList()): Route {
    val sorted = fixes.sortedBy(Fix::elapsedMs).distinctBy(Fix::elapsedMs)
    val usable = sorted.filter { it.accuracyM <= WORST_ACCURACY_M }
    val first = usable.firstOrNull() ?: return Route(emptyList(), sorted.size)
    val plane = Plane(first.latitude, first.longitude)
    val smoother = Smoother(movement.push)
    val kept = Acceptor(plane, smoother, movement).apply { usable.forEach(::add) }
    val smooth = kept.runs.flatMap { smoother.backwards(it.estimates) }
    val used = kept.runs.flatMap { it.fixes }
    val restarts = kept.runs.runningFold(0) { sum, run -> sum + run.fixes.size }.toSet()
    return measure(used, smooth, restarts, plane, movement, steps).copy(rejected = sorted.size - used.size)
}

private fun measure(
    fixes: List<Fix>,
    smooth: List<Estimate>,
    restarts: Set<Int>,
    plane: Plane,
    movement: Movement,
    steps: List<StepCount>,
): Route {
    val still = stops(fixes, smooth, movement)
    val latitudes = smooth.map { plane.latitude(it.y) }
    val longitudes = smooth.map { plane.longitude(it.x) }
    fun straight(i: Int) = distanceM(latitudes[i - 1], longitudes[i - 1], latitudes[i], longitudes[i])
    fun isGap(i: Int) = fixes[i].elapsedMs - fixes[i - 1].elapsedMs > GAP_MS
    val stride = stride(fixes, still, steps, ::straight, ::isGap)
    var distance = 0.0
    var bridged = 0.0
    var movingMs = 0L
    val points = smooth.indices.map { i ->
        var moving = !still[i]
        if (i > 0) {
            val ms = fixes[i].elapsedMs - fixes[i - 1].elapsedMs
            val line = straight(i)
            var metres = withSpeed(fixes[i - 1], fixes[i], line)
            if (i in restarts && line > movement.fastest * ms / 1000) {
                // The place before was wrong, so the way from there to here was never walked.
                metres = 0.0
            } else if (isGap(i)) {
                val walked = if (stride == null) 0.0 else stride * (steps.at(fixes[i].elapsedMs) - steps.at(fixes[i - 1].elapsedMs))
                // Nobody walks shorter than a straight line, and nobody moves faster than they can.
                metres = maxOf(line, walked).coerceAtMost(movement.fastest * ms / 1000)
                moving = metres / (ms / 1000.0) > movement.still
                if (moving) bridged += metres
            }
            if (moving) {
                distance += metres
                movingMs += ms
            }
        }
        RoutePoint(fixes[i].elapsedMs, latitudes[i], longitudes[i], fixes[i].altitudeM, distance, movingMs, moving, bridged)
    }
    return Route(points, rejected = 0)
}

/**
 * Smoothing a poor signal rounds off corners. Speed measured by the GPS does not know about
 * corners at all, so the worse the place, the more the speed counts.
 */
internal fun withSpeed(from: Fix, to: Fix, line: Double, least: Double = 0.0): Double {
    val before = from.speedMps ?: return line
    val now = to.speedMps ?: return line
    val share = ((maxOf(from.accuracyM, to.accuracyM) - GOOD_ACCURACY_M) / FADE_M).coerceIn(least, MOST_SPEED_SHARE)
    val measured = (before + now) / 2.0 * (to.seconds - from.seconds)
    // A sharp place that hardly moves is right, and a speed that says otherwise is left over from before the stop.
    if (maxOf(from.accuracyM, to.accuracyM) <= SHARP_M && measured > 2 * line + (to.seconds - from.seconds)) return line
    return line * (1 - share) + measured * share
}

/**
 * Standing still means staying within a small circle for a while. A turnaround also ends where it
 * began, but it leaves the circle first. If the GPS measured speed, that has to agree, unless the
 * place is sharp and truly does not change: some phones repeat the last speed after a stop.
 */
private fun stops(fixes: List<Fix>, smooth: List<Estimate>, movement: Movement): BooleanArray {
    var from = 0
    var to = 0
    return BooleanArray(fixes.size) { i ->
        val now = fixes[i].elapsedMs
        while (fixes[from].elapsedMs < now - WINDOW_MS) from++
        while (to < fixes.lastIndex && fixes[to + 1].elapsedMs <= now + WINDOW_MS) to++
        if (to - from < 2) return@BooleanArray false
        val room = maxOf(movement.still * WINDOW_MS / 1000, minOf(fixes[i].accuracyM * ACCURACY_SHARE, MOST_ROOM_M))
        val reach = (from..to).maxOf { hypot(smooth[it].x - smooth[i].x, smooth[it].y - smooth[i].y) }
        if (fixes[i].accuracyM <= SHARP_M && reach < movement.still * WINDOW_MS / 1000) return@BooleanArray true
        val speeds = (from..to).mapNotNull { fixes[it].speedMps }.sorted()
        if (speeds.size > (to - from) / 2) speeds[speeds.size / 2] < movement.still && reach < room * SURE_STOP else reach < room
    }
}

/** Metres for each step, learned where the GPS was good. Null without enough steps to learn from. */
private fun stride(fixes: List<Fix>, still: BooleanArray, steps: List<StepCount>, straight: (Int) -> Double, isGap: (Int) -> Boolean): Double? {
    if (steps.size < 2) return null
    var metres = 0.0
    var counted = 0.0
    for (i in 1 until fixes.size) {
        if (still[i] || isGap(i)) continue
        metres += straight(i)
        counted += steps.at(fixes[i].elapsedMs) - steps.at(fixes[i - 1].elapsedMs)
    }
    return if (counted >= STEPS_TO_LEARN) metres / counted else null
}

/** Steps at a moment, in between two counts if need be. */
private fun List<StepCount>.at(ms: Long): Double {
    val i = binarySearchBy(ms) { it.elapsedMs }
    if (i >= 0) return this[i].steps.toDouble()
    val next = -i - 1
    if (next == 0) return first().steps.toDouble()
    if (next == size) return last().steps.toDouble()
    val a = this[next - 1]
    val b = this[next]
    return a.steps + (b.steps - a.steps) * (ms - a.elapsedMs).toDouble() / (b.elapsedMs - a.elapsedMs)
}

internal val Fix.seconds: Double get() = elapsedMs / 1000.0

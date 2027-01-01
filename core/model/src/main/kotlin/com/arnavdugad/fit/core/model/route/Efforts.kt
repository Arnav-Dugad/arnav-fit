package com.arnavdugad.fit.core.model.route

import kotlin.math.abs

/** One kilometre or mile. The last one of a route is usually shorter than the others. */
data class Split(val distanceM: Double, val movingMs: Long, val climbM: Double) {
    val secondsPerKm: Double get() = if (distanceM > 0) movingMs / distanceM else 0.0
}

data class Climb(val upM: Double, val downM: Double)

/** The fastest time over a distance, and where on the route it began. */
data class BestEffort(val distanceM: Double, val ms: Long, val fromM: Double)

private const val SHORTEST_SPLIT_M = 10.0
private const val BRIDGED_SHARE = 0.05

/** Above this a change counts as climbing. Below it, it may be noise. A barometer is far steadier than GPS. */
private const val GPS_NOISE_M = 6.0
private const val BAROMETER_NOISE_M = 1.5
private const val GPS_CALM_MS = 15_000L
private const val BAROMETER_CALM_MS = 5_000L

fun splits(route: Route, everyM: Double = 1_000.0, barometer: Boolean = false): List<Split> {
    require(everyM > 0) { "A split needs a length" }
    val result = mutableListOf<Split>()
    var from = 0.0
    while (from < route.distanceM) {
        val next = from + everyM
        // A few metres at the end belong to the last split instead of being one.
        val to = if (route.distanceM - next < SHORTEST_SPLIT_M) route.distanceM else next
        val inside = route.points.filter { it.distanceM in from..to }
        val moving = route.timeAt(to, RoutePoint::movingMs) - route.timeAt(from, RoutePoint::movingMs)
        result += Split(to - from, moving, climb(inside, barometer).upM)
        from = to
    }
    return result
}

/**
 * The fastest [targetM] anywhere in the route, by the clock and not by moving time. Null if the
 * route is too short, or if too much of it was bridged without GPS: a record must be measured.
 */
fun bestEffort(route: Route, targetM: Double): BestEffort? {
    val points = route.points
    if (route.distanceM < targetM) return null
    var best: BestEffort? = null
    fun offer(from: Double) {
        val to = from + targetM
        if (from < 0 || to > route.distanceM) return
        if (route.valueAt(to, RoutePoint::bridgedM) - route.valueAt(from, RoutePoint::bridgedM) > targetM * BRIDGED_SHARE) return
        // Standing at the start line does not count, so leave as late and arrive as early as possible.
        val ms = route.timeAt(to, RoutePoint::elapsedMs) - route.timeAt(from, RoutePoint::elapsedMs, leaving = true)
        if (best.let { it == null || ms < it.ms }) best = BestEffort(targetM, ms, from)
    }
    // The fastest stretch always begins or ends at one of the points.
    points.forEach {
        offer(it.distanceM)
        offer(it.distanceM - targetM)
    }
    return best
}

/**
 * Climbing from every valley to the next top. A turn only counts once the change is bigger than the
 * noise. Without that rule a flat run climbs a mountain, one wobble at a time.
 */
fun climb(points: List<RoutePoint>, barometer: Boolean = false): Climb {
    val known = points.filter { it.altitudeM != null }
    if (known.size < 2) return Climb(0.0, 0.0)
    val noise = if (barometer) BAROMETER_NOISE_M else GPS_NOISE_M
    val calm = calm(known, if (barometer) BAROMETER_CALM_MS else GPS_CALM_MS)
    var up = 0.0
    var down = 0.0
    var turn = calm.first() // The last top or valley.
    var farthest = turn // The highest or lowest point since then.
    var rising: Boolean? = null
    fun count() {
        if (farthest > turn) up += farthest - turn else down += turn - farthest
    }
    for (altitude in calm) {
        when (rising) {
            null -> if (abs(altitude - turn) >= noise) {
                rising = altitude > turn
                farthest = altitude
            }
            true -> if (altitude > farthest) farthest = altitude
            false -> if (altitude < farthest) farthest = altitude
        }
        if (rising != null && abs(altitude - farthest) >= noise) {
            count()
            turn = farthest
            farthest = altitude
            rising = !rising
        }
    }
    if (rising != null) count()
    return Climb(up, down)
}

/** The mean altitude over a few seconds around each point. */
private fun calm(points: List<RoutePoint>, ms: Long): List<Double> {
    var from = 0
    var to = 0
    var sum = 0.0
    return points.map { point ->
        while (to < points.size && points[to].elapsedMs <= point.elapsedMs + ms) sum += points[to++].altitudeM!!
        while (points[from].elapsedMs < point.elapsedMs - ms) sum -= points[from++].altitudeM!!
        sum / (to - from)
    }
}

private fun Route.timeAt(metres: Double, time: (RoutePoint) -> Long, leaving: Boolean = false): Long =
    valueAt(metres, { time(it).toDouble() }, leaving).toLong()

/** [value] where the route passed [metres]. While someone stands still that is many moments; [leaving] picks the last. */
private fun Route.valueAt(metres: Double, value: (RoutePoint) -> Double, leaving: Boolean = false): Double {
    var low = 0
    var high = points.size
    while (low < high) {
        val middle = (low + high) / 2
        val before = if (leaving) points[middle].distanceM <= metres else points[middle].distanceM < metres
        if (before) low = middle + 1 else high = middle
    }
    if (low == 0) return value(points.first())
    if (low == points.size) return value(points.last())
    val a = points[low - 1]
    val b = points[low]
    val share = if (b.distanceM > a.distanceM) (metres - a.distanceM) / (b.distanceM - a.distanceM) else 1.0
    return value(a) + (value(b) - value(a)) * share
}

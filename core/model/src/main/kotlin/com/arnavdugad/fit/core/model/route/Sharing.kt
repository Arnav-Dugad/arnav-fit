package com.arnavdugad.fit.core.model.route

import com.arnavdugad.fit.core.model.EARTH_RADIUS_M
import com.arnavdugad.fit.core.model.distanceM
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToLong
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

data class Place(val latitude: Double, val longitude: Double) {
    internal val isOnEarth: Boolean get() = latitude in -90.0..90.0 && longitude in -180.0..180.0
}

/**
 * A circle that is cut out of every route before it leaves the phone. Its centre is not the home
 * itself: many routes that all stop on one circle would give away the middle of it.
 */
data class PrivacyZone(val center: Place, val radiusM: Double) {
    operator fun contains(place: Place) = distanceM(center.latitude, center.longitude, place.latitude, place.longitude) < radiusM

    companion object {
        const val SMALLEST_M = 200.0

        /** Home stays inside by at least a third of the radius, somewhere unpredictable. */
        fun around(home: Place, radiusM: Double, random: Random): PrivacyZone {
            val radius = radiusM.coerceAtLeast(SMALLEST_M)
            // The square root spreads the centres evenly over the area, not towards the middle.
            val away = radius * 2 / 3 * sqrt(random.nextDouble())
            val direction = random.nextDouble() * 2 * PI
            val perDegree = Math.toRadians(1.0) * EARTH_RADIUS_M
            return PrivacyZone(
                Place(
                    home.latitude + away * cos(direction) / perDegree,
                    home.longitude + away * sin(direction) / (perDegree * cos(Math.toRadians(home.latitude))),
                ),
                radius,
            )
        }
    }
}

/**
 * The parts of a route that may be shared. A zone in the middle splits it in two. Parts of only one
 * point are dropped.
 */
fun trim(route: List<Place>, zones: List<PrivacyZone>): List<List<Place>> {
    val parts = mutableListOf(mutableListOf<Place>())
    var previous: Place? = null
    for (place in route) {
        // Checks along the way too, so a zone between two distant points is not jumped over.
        val crossed = previous?.let { from -> zones.any { it.touches(from, place) } } ?: zones.any { place in it }
        if (crossed && parts.last().isNotEmpty()) parts += mutableListOf<Place>()
        if (zones.none { place in it }) parts.last() += place
        previous = place
    }
    return parts.filter { it.size > 1 }
}

private fun PrivacyZone.touches(a: Place, b: Place): Boolean {
    val perLatitude = Math.toRadians(1.0) * EARTH_RADIUS_M
    val perLongitude = perLatitude * cos(Math.toRadians(center.latitude))
    fun x(place: Place) = (place.longitude - center.longitude) * perLongitude
    fun y(place: Place) = (place.latitude - center.latitude) * perLatitude
    return fromLine(0.0, 0.0, x(a), y(a), x(b), y(b)) < radiusM
}

/** Leaves out points that change the line by less than [toleranceM]. The ends always stay. */
fun simplify(route: List<Place>, toleranceM: Double): List<Place> {
    if (route.size < 3) return route
    val perLatitude = Math.toRadians(1.0) * EARTH_RADIUS_M
    val perLongitude = perLatitude * cos(Math.toRadians(route.first().latitude))
    val xs = DoubleArray(route.size) { route[it].longitude * perLongitude }
    val ys = DoubleArray(route.size) { route[it].latitude * perLatitude }
    val keep = BooleanArray(route.size)
    keep[0] = true
    keep[route.lastIndex] = true
    // A list of work instead of recursion: a long hike would otherwise run out of stack.
    val work = ArrayDeque(listOf(0 to route.lastIndex))
    while (work.isNotEmpty()) {
        val (from, to) = work.removeLast()
        var farthest = -1
        var most = toleranceM
        for (i in from + 1 until to) {
            val off = fromLine(xs[i], ys[i], xs[from], ys[from], xs[to], ys[to])
            if (off > most) {
                most = off
                farthest = i
            }
        }
        if (farthest > 0) {
            keep[farthest] = true
            work += from to farthest
            work += farthest to to
        }
    }
    return route.filterIndexed { i, _ -> keep[i] }
}

/** Distance from a point to a piece of line. */
private fun fromLine(x: Double, y: Double, ax: Double, ay: Double, bx: Double, by: Double): Double {
    val length = (bx - ax) * (bx - ax) + (by - ay) * (by - ay)
    val along = if (length == 0.0) 0.0 else (((x - ax) * (bx - ax) + (y - ay) * (by - ay)) / length).coerceIn(0.0, 1.0)
    return hypot(x - ax - along * (bx - ax), y - ay - along * (by - ay))
}

private const val PRECISION = 1e5
private const val CHUNK = 5
private const val MORE = 0x20
private const val FIRST_CHAR = 63

/** The widely used "encoded polyline" text: about six characters a point, good to one metre. */
fun encode(route: List<Place>): String = buildString {
    var latitude = 0L
    var longitude = 0L
    fun number(change: Long) {
        var left = if (change < 0) (change shl 1).inv() else change shl 1
        while (left >= MORE) {
            append(((MORE or (left and 0x1f).toInt()) + FIRST_CHAR).toChar())
            left = left shr CHUNK
        }
        append((left.toInt() + FIRST_CHAR).toChar())
    }
    for (place in route) {
        val newLatitude = (place.latitude * PRECISION).roundToLong()
        val newLongitude = (place.longitude * PRECISION).roundToLong()
        number(newLatitude - latitude)
        number(newLongitude - longitude)
        latitude = newLatitude
        longitude = newLongitude
    }
}

/** Null if the text is damaged. It comes from a server, so it is never trusted. */
fun decode(text: String): List<Place>? {
    var at = 0
    fun number(): Long? {
        var result = 0L
        var shift = 0
        while (at < text.length && shift <= 30) {
            val bits = text[at++].code - FIRST_CHAR
            if (bits !in 0..63) return null
            result = result or ((bits and 0x1f).toLong() shl shift)
            if (bits < MORE) return if (result and 1L == 1L) (result shr 1).inv() else result shr 1
            shift += CHUNK
        }
        return null
    }
    var latitude = 0L
    var longitude = 0L
    val route = mutableListOf<Place>()
    while (at < text.length) {
        latitude += number() ?: return null
        longitude += number() ?: return null
        val place = Place(latitude / PRECISION, longitude / PRECISION)
        if (!place.isOnEarth) return null
        route += place
    }
    return route
}

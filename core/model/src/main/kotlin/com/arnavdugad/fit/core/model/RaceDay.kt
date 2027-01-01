package com.arnavdugad.fit.core.model

/** You moved past [other], or [other] past you, at [time]. */
data class Overtake(val time: Float, val other: Int, val gained: Boolean)

/**
 * One day on the race track. [progress] has a row per person: how far along the course they were at
 * each equally spaced moment, never falling. Time runs 0..1 over the day, places run 0..1 along
 * the course.
 */
class RaceDay(private val progress: List<FloatArray>) {
    val people: Int get() = progress.size
    private val moments = progress.first().size

    init {
        require(moments >= 2 && progress.all { it.size == moments }) { "Everyone needs the same moments" }
    }

    fun place(person: Int, time: Float): Float {
        val row = progress[person]
        val at = time.coerceIn(0f, 1f) * (moments - 1)
        val i = at.toInt().coerceAtMost(moments - 2)
        return row[i] + (row[i + 1] - row[i]) * (at - i)
    }

    /**
     * When [person] first reached [place]. Someone who has not got there yet gets a time after the
     * end of the day, later the further they still have to go, so the order stays meaningful.
     */
    fun arrival(person: Int, place: Float): Float {
        val row = progress[person]
        if (place > row.last()) return 1f + (place - row.last())
        val i = row.indexOfFirst { it >= place }
        if (i <= 0) return 0f
        val step = row[i] - row[i - 1]
        val part = if (step > 0f) (place - row[i - 1]) / step else 1f
        return (i - 1 + part) / (moments - 1)
    }

    /** People from first to last. Equal places keep their order, so ties do not flicker. */
    fun order(time: Float): List<Int> = progress.indices.sortedByDescending { place(it, time) }

    fun rank(person: Int, time: Float): Int = order(time).indexOf(person)

    /**
     * The lane each person runs in at [samples] points along the course: the order in which people
     * got there. Lanes cross exactly where someone was overtaken, so the track shows the whole
     * story of the day. They ease across instead of jumping.
     */
    fun lanes(samples: Int): List<FloatArray> {
        val lanes = List(people) { FloatArray(samples) }
        for (k in 0 until samples) {
            val at = k / (samples - 1f)
            val times = FloatArray(people) { arrival(it, at) }
            progress.indices.sortedBy { times[it] }.forEachIndexed { lane, person -> lanes[person][k] = lane.toFloat() }
        }
        // At the very start everyone arrives together, so borrow the order from just after it.
        val settled = (samples / START_SHARE).coerceIn(1, samples - 1)
        lanes.forEach { row -> row.fill(row[settled], 0, settled) }
        return lanes.map { row -> (1..SMOOTHING).fold(row) { smoothed, _ -> smoothed.softened((samples / SOFT_SHARE).coerceAtLeast(1)) } }
    }

    /** Every change of place between [me] and someone else, in time order. */
    fun overtakes(me: Int, samples: Int = 480): List<Overtake> = buildList {
        for (other in progress.indices) {
            if (other == me) continue
            var ahead = place(me, 0f) > place(other, 0f)
            for (k in 1..samples) {
                val time = k / samples.toFloat()
                val gap = place(me, time) - place(other, time)
                if (gap != 0f && gap > 0f != ahead) {
                    // Everyone starts level, so the first step apart is not an overtake.
                    if (place(me, time) > START_LINE && place(other, time) > START_LINE) add(Overtake(time, other, gained = gap > 0f))
                    ahead = gap > 0f
                }
            }
        }
    }.sortedBy { it.time }

    private companion object {
        const val SMOOTHING = 3
        const val SOFT_SHARE = 26
        const val START_SHARE = 20
        const val START_LINE = 0.02f
    }
}

/** A moving average that keeps its ends. Three passes are close to a bell curve. */
private fun FloatArray.softened(reach: Int) = FloatArray(size) { i ->
    var sum = 0f
    for (k in i - reach..i + reach) sum += this[k.coerceIn(indices)]
    sum / (2 * reach + 1)
}

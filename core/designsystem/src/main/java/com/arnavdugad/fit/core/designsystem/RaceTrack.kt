package com.arnavdugad.fit.core.designsystem

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Spacer
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.arnavdugad.fit.core.model.RaceDay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlin.math.abs
import kotlin.math.hypot

/** How one person looks on the track. [mark] is what fits in their circle. */
data class Racer(val name: String, val ribbon: RibbonColors, val mark: String = initials(name))

private const val SAMPLES = 200
private const val LANE_POINTS = 60

/** Your Ribbon's width, as a part of a lane. */
private const val MINE = 0.74f
private const val THEIRS = 0.56f

/**
 * A winding course with one lane per person. Each Ribbon reaches as far as its owner has got, and
 * weaves into another lane where it overtook someone. Dragging along the course scrubs through the
 * day: [onScrub] gets a time, then null when the finger lifts.
 */
@Composable
fun RaceTrack(
    day: RaceDay,
    racers: List<Racer>,
    me: Int,
    time: () -> Float,
    summary: String,
    onScrub: (Float?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = rememberHaptics()
    val reveal = remember { Animatable(0f) }
    LaunchedEffect(Unit) { reveal.animateTo(1f, FitMotion.fluid()) }
    val now by rememberUpdatedState(time)
    LaunchedEffect(day, me) {
        snapshotFlow { day.rank(me, now()) }.distinctUntilChanged().drop(1).collect { haptics.overtake() }
    }
    val colors = MaterialTheme.colorScheme
    val dark = LocalDark.current
    val measurer = rememberTextMeasurer(cacheSize = 16)
    val light = remember(dark) { RibbonLight(dark) }
    val course = remember(day) { Course(day) }
    // New steps can arrive under a finger. The drag goes on, along the new course.
    val live by rememberUpdatedState(course to day)
    val scrub by rememberUpdatedState(onScrub)
    val opening = LocalOpening.current
    val spot = remember { mutableStateOf(Offset.Zero) }
    Spacer(
        modifier
            .then(if (opening == null) Modifier else Modifier.onGloballyPositioned { spot.value = it.positionInRoot() })
            .semantics { contentDescription = summary }
            .pointerInput(me) {
                detectHorizontalDragGestures(
                    onDragStart = { at -> scrub(live.first.timeAt(at, me, near = null)) },
                    onDragEnd = { scrub(null) },
                    onDragCancel = { scrub(null) },
                ) { change, _ ->
                    change.consume()
                    scrub(live.first.timeAt(change.position, me, near = live.second.place(me, now())))
                }
            }
            .drawWithCache {
                val lane = 13.dp.toPx()
                course.layout(size, lane, margin = 15.dp.toPx())
                val style = InitialStyle.copy(fontSize = (10.dp).toSp(), lineHeight = (10.dp).toSp(), color = onRibbon(dark))
                val marks = racers.map { measurer.measure(it.mark, style) }
                val along = racers.map { racer -> Brush.verticalGradient(listOf(racer.ribbon.end, racer.ribbon.start)) }
                // The lane as it will be, for the logo's line to lie down on.
                opening?.lane = Lane(List(LANE_POINTS) { course.point(me, day.place(me, 1f) * it / (LANE_POINTS - 1)) + spot.value }, lane * MINE)
                val look = Look(day, racers, me, lane, marks, along, colors)
                onDrawBehind {
                    val at = now()
                    // Tied to your own movement, so the light stands still when you do.
                    val mine = light.brush(racers[me].ribbon, size, day.place(me, at) * reveal.value * 1.6f, 0f, size.height, 0f, 0f)
                    track(course, look, mine, at, reveal.value, opening?.own() ?: 1f)
                }
            },
    )
}

internal class Look(
    val day: RaceDay,
    val racers: List<Racer>,
    val me: Int,
    val lane: Float,
    /** What stands in the circles, or null when they are too small for it. */
    val marks: List<TextLayoutResult>?,
    val along: List<Brush>,
    val colors: ColorScheme,
)

/** [own] fades your own Ribbon while the opening still draws it. */
internal fun DrawScope.track(course: Course, look: Look, mine: Brush, at: Float, reveal: Float, own: Float) {
    val (me, lane) = look.me to look.lane
    val road = look.colors.surfaceContainer
    fun place(person: Int) = (look.day.place(person, at) * reveal).coerceIn(0f, 1f)
    ground(course, lane, road, look.colors.outlineVariant)
    // Last place first, so leaders lie on top. You are always on top of everyone.
    val order = look.day.order(at).reversed().filter { it != me } + me
    for (person in order) {
        val (brush, width) = if (person == me) mine to MINE else look.along[person] to THEIRS
        ribbon(course, person, place(person), brush, road, lane * width, if (person == me) own else 1f)
    }
    for (person in order) {
        val radius = lane * if (person == me) 1.02f * own else 0.74f
        if (radius > 0f) head(course.point(person, place(person)), look.racers[person].ribbon, look.marks?.get(person), radius, person == me, road)
    }
}

private fun DrawScope.ground(course: Course, lane: Float, road: Color, line: Color) {
    drawPath(course.middle, road, style = Stroke(course.width + lane * 0.9f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    for (person in 0 until course.people) {
        drawPath(course.rails[person], line.copy(alpha = 0.55f), style = Stroke(1.dp.toPx(), cap = StrokeCap.Round))
    }
    course.gates.forEach { (a, b) -> drawLine(line, a, b, 2.dp.toPx(), StrokeCap.Round) }
}

/** A gap in the road's colour under each Ribbon keeps crossings crisp: one clearly passes over. */
private fun DrawScope.ribbon(course: Course, person: Int, place: Float, brush: Brush, road: Color, width: Float, alpha: Float) {
    val path = course.pathTo(person, place)
    drawPath(path, road, alpha, style = Stroke(width + 3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawPath(path, brush, alpha, style = Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round))
}

private fun DrawScope.head(at: Offset, ribbon: RibbonColors, mark: TextLayoutResult?, radius: Float, mine: Boolean, road: Color) {
    if (mine) {
        val glow = radius * 2.3f
        drawCircle(Brush.radialGradient(listOf(ribbon.end.copy(alpha = 0.5f), Color.Transparent), at, glow), glow, at)
    }
    drawCircle(road, radius + 2.dp.toPx(), at)
    drawCircle(Brush.linearGradient(listOf(ribbon.end, ribbon.start), at - Offset(radius, radius), at + Offset(radius, radius)), radius, at)
    if (mark != null) drawText(mark, topLeft = at - Offset(mark.size.width / 2f, mark.size.height / 2f))
}

/** The geometry of the course: three straights joined by two wide bends. */
internal class Course(private val day: RaceDay) {
    val people = day.people
    val middle = Path()
    val rails = List(people) { Path() }
    var gates: List<Pair<Offset, Offset>> = emptyList()
        private set
    var width = 0f
        private set

    private val order = day.lanes(SAMPLES)
    private val xs = List(people) { FloatArray(SAMPLES) }
    private val ys = List(people) { FloatArray(SAMPLES) }
    private val centre = Array(SAMPLES) { Offset.Zero }
    private val drawn = Path()
    private var laid = Size.Unspecified

    fun layout(size: Size, lane: Float, margin: Float) {
        if (size == laid) return
        laid = size
        width = lane * (people - 1)
        val inset = width / 2 + margin
        val bend = (size.height - inset * 2) / 4
        middle.rewind()
        middle.moveTo(inset, size.height - inset)
        middle.lineTo(size.width - inset - bend, size.height - inset)
        middle.arcTo(box(size.width - inset - bend, size.height - inset - bend, bend), 90f, -180f, false)
        middle.lineTo(inset + bend, size.height / 2)
        middle.arcTo(box(inset + bend, inset + bend, bend), 90f, 180f, false)
        middle.lineTo(size.width - inset, inset)
        val measure = PathMeasure().apply { setPath(middle, false) }
        for (k in 0 until SAMPLES) {
            val distance = measure.length * k / (SAMPLES - 1)
            val point = measure.getPosition(distance)
            val way = measure.getTangent(distance)
            centre[k] = point
            for (person in 0 until people) {
                val off = (order[person][k] - (people - 1) / 2f) * lane
                xs[person][k] = point.x - way.y * off
                ys[person][k] = point.y + way.x * off
            }
        }
        // Empty lanes are straight, so a Ribbon that changes lane is easy to see.
        rails.forEachIndexed { i, path ->
            path.rewind()
            val off = (i - (people - 1) / 2f) * lane
            for (k in 0 until SAMPLES step 2) {
                val way = measure.getTangent(measure.length * k / (SAMPLES - 1))
                val x = centre[k].x - way.y * off
                val y = centre[k].y + way.x * off
                if (k == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
        }
        gates = listOf(0, SAMPLES - 1).map { k -> centre[k].let { Offset(it.x, it.y - width / 2 - lane * 0.2f) to Offset(it.x, it.y + width / 2 + lane * 0.2f) } }
    }

    fun point(person: Int, place: Float): Offset {
        val at = place.coerceIn(0f, 1f) * (SAMPLES - 1)
        val k = at.toInt().coerceAtMost(SAMPLES - 2)
        val part = at - k
        return Offset(xs[person][k] + (xs[person][k + 1] - xs[person][k]) * part, ys[person][k] + (ys[person][k + 1] - ys[person][k]) * part)
    }

    /** Reused between calls: draw it before asking for the next one. */
    fun pathTo(person: Int, place: Float): Path {
        drawn.rewind()
        drawn.moveTo(xs[person][0], ys[person][0])
        for (k in 1..(place.coerceIn(0f, 1f) * (SAMPLES - 1)).toInt()) drawn.lineTo(xs[person][k], ys[person][k])
        point(person, place).let { drawn.lineTo(it.x, it.y) }
        return drawn
    }

    /** When [me] was at the spot under the finger. [near] keeps a drag from jumping to another straight. */
    fun timeAt(finger: Offset, me: Int, near: Float?): Float {
        val reach = if (near == null) 1f else 0.16f
        val spot = centre.indices
            .filter { near == null || abs(it / (SAMPLES - 1f) - near) < reach }
            .minByOrNull { hypot(centre[it].x - finger.x, centre[it].y - finger.y) } ?: 0
        return day.arrival(me, spot / (SAMPLES - 1f)).coerceIn(0f, 1f)
    }

    private fun box(x: Float, y: Float, r: Float) = Rect(Offset(x, y), r)
}

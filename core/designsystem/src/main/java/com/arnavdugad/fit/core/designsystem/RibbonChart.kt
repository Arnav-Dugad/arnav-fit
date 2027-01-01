package com.arnavdugad.fit.core.designsystem

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.layout.Spacer
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlin.math.ceil
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.roundToInt

/** At least this many pieces, and always a whole number between two values, so every gap has clean ends. */
private const val PIECES = 160

/**
 * Values as a Ribbon. Under the finger the line thickens and every step gives one tick.
 * [selected] is the chosen value, and [onSelect] gets null when the finger lifts. TalkBack moves
 * through the values like a slider and hears [describe]. Null means nothing is known there: the line
 * stops and goes on behind the gap. [mark] is something to reach, drawn as a dotted line.
 */
@Composable
fun RibbonChart(
    values: List<Float?>,
    selected: Int?,
    onSelect: (Int?) -> Unit,
    label: String,
    describe: (Int) -> String,
    modifier: Modifier = Modifier,
    mark: Float? = null,
) {
    val haptics = rememberHaptics()
    val scope = rememberCoroutineScope()
    val grow = remember { Animatable(0f) }
    val swell = remember { Animatable(0f) }
    var finger by remember { mutableFloatStateOf(0f) }
    val pick by rememberUpdatedState(onSelect)
    val mirrored = LocalLayoutDirection.current == LayoutDirection.Rtl
    val last by rememberUpdatedState(values.lastIndex)
    LaunchedEffect(values) {
        grow.snapTo(0f)
        grow.animateTo(1f, FitMotion.fluid())
    }
    LaunchedEffect(selected) { if (selected != null) haptics.tick() }
    val ribbon = LocalRibbon.current
    val line = MaterialTheme.colorScheme.outlineVariant
    val ink = MaterialTheme.colorScheme.onSurface
    Spacer(
        modifier
            .semantics {
                contentDescription = label
                val at = selected ?: values.indexOfLast { it != null }.coerceAtLeast(0)
                stateDescription = describe(at)
                progressBarRangeInfo = ProgressBarRangeInfo(at.toFloat(), 0f..values.lastIndex.toFloat(), values.size - 2)
                setProgress { pick(it.roundToInt().coerceIn(values.indices)); true }
            }
            .pointerInput(mirrored) {
                val inset = INSET.toPx()
                fun choose(x: Float) {
                    val along = ((x - inset) / (size.width - inset * 2)).coerceIn(0f, 1f)
                    finger = if (mirrored) 1f - along else along
                    pick((finger * last).roundToInt())
                }
                awaitEachGesture {
                    val down = awaitFirstDown()
                    // Only a sideways drag belongs to the chart. An upward one scrolls the page.
                    val drag = awaitHorizontalTouchSlopOrCancellation(down.id) { change, _ -> change.consume() } ?: return@awaitEachGesture
                    choose(drag.position.x)
                    scope.launch { swell.animateTo(1f, FitMotion.snappy()) }
                    horizontalDrag(drag.id) {
                        it.consume()
                        choose(it.position.x)
                    }
                    pick(null)
                    scope.launch { swell.animateTo(0f, FitMotion.fluid()) }
                }
            }
            .drawWithCache {
                val chart = Chart(values, mark, size, INSET.toPx(), mirrored)
                onDrawBehind {
                    marks(chart, line, ink)
                    line(chart, ribbon, grow.value, finger, swell.value)
                    if (swell.value > 0.01f && chart.isKnown(finger)) finger(chart.point(finger, grow.value), ribbon, ink, swell.value)
                }
            },
    )
}

/** Where every value lies. The scale starts at zero, so half the height is half as much. */
private class Chart(private val values: List<Float?>, mark: Float?, private val size: Size, val inset: Float, private val mirrored: Boolean) {
    val last = values.lastIndex
    private val width = size.width - inset * 2
    private val height = size.height - inset * 2
    private val top = maxOf(values.filterNotNull().maxOrNull() ?: 0f, mark ?: 0f, 1f)
    private val heights = FloatArray(values.size) { i -> values[i]?.let { it / top } ?: Float.NaN }

    /** How high the line to reach is drawn, or null without one. */
    val markY = mark?.let { size.height - inset - height * it / top }

    /** Time runs the way people read. */
    fun x(t: Float) = inset + width * if (mirrored) 1f - t else t

    fun point(t: Float, grown: Float) = Offset(x(t), size.height - inset - height * curve(heights, t) * grown)

    fun isKnown(t: Float): Boolean {
        val at = t * last
        return !gap(floor(at + HAIR).toInt().coerceAtMost(last)) && !gap(ceil(at - HAIR).toInt().coerceAtLeast(0))
    }

    /** A value with a gap on both sides has no line, so it gets a dot. */
    fun alone() = values.indices.filter { !gap(it) && gap(it - 1) && gap(it + 1) }

    private fun gap(k: Int) = heights.getOrElse(k) { Float.NaN }.isNaN()
}

private fun DrawScope.marks(chart: Chart, line: Color, ink: Color) {
    for (k in 0..chart.last) {
        val x = chart.x(k / chart.last.toFloat())
        drawLine(line.copy(alpha = 0.6f), Offset(x, size.height - 5.dp.toPx()), Offset(x, size.height), 2.dp.toPx(), StrokeCap.Round)
    }
    val y = chart.markY ?: return
    val dashes = PathEffect.dashPathEffect(floatArrayOf(2.dp.toPx(), 6.dp.toPx()))
    drawLine(ink.copy(alpha = 0.45f), Offset(chart.inset, y), Offset(size.width - chart.inset, y), 2.dp.toPx(), StrokeCap.Round, dashes)
}

private fun DrawScope.line(chart: Chart, ribbon: RibbonColors, grown: Float, finger: Float, swell: Float) {
    for (k in chart.alone()) (k / chart.last.toFloat()).let { drawCircle(lerp(ribbon.start, ribbon.end, it), 5.dp.toPx(), chart.point(it, grown)) }
    val pieces = chart.last * (PIECES / chart.last + 1)
    var from = chart.point(0f, grown)
    for (k in 1..pieces) {
        val t = k / pieces.toFloat()
        val to = chart.point(t, grown)
        if (chart.isKnown(t) && chart.isKnown((k - 1) / pieces.toFloat())) {
            val near = (t - finger) / 0.07f
            drawLine(lerp(ribbon.start, ribbon.end, t), from, to, 6.dp.toPx() + 7.dp.toPx() * swell * exp(-near * near), StrokeCap.Round)
        }
        from = to
    }
}

private fun DrawScope.finger(at: Offset, ribbon: RibbonColors, ink: Color, swell: Float) {
    drawLine(ink.copy(alpha = 0.25f * swell), at, Offset(at.x, size.height), 1.5.dp.toPx(), StrokeCap.Round)
    val glow = 26.dp.toPx() * swell
    drawCircle(Brush.radialGradient(listOf(ribbon.end.copy(alpha = 0.45f), Color.Transparent), at, glow), glow, at)
    drawCircle(Color.White, 4.dp.toPx() * swell, at)
}

private val INSET = 14.dp

/** Closer than this to a value is on it. */
private const val HAIR = 0.001f

/** A smooth line through every value that never rises above or dips below its neighbours. NaN is a gap. */
internal fun curve(values: FloatArray, t: Float): Float {
    val at = t.coerceIn(0f, 1f) * values.lastIndex
    val i = at.toInt().coerceAtMost(values.lastIndex - 1)
    val x = at - i
    val a = values[i]
    val b = values[i + 1]
    val rise = b - a
    // Exactly on a value, the other side does not matter, and it may be a gap.
    if (x < HAIR) return a
    if (x > 1f - HAIR) return b
    fun slope(k: Int): Float {
        if (k == 0 || k == values.lastIndex) return 0f
        val before = values[k] - values[k - 1]
        val after = values[k + 1] - values[k]
        // Beside a gap the product is NaN, which is not above zero either.
        return if (!(before * after > 0f)) 0f else 2 * before * after / (before + after)
    }
    val x2 = x * x
    val x3 = x2 * x
    return a + slope(i) * (x3 - 2 * x2 + x) + rise * (3 * x2 - 2 * x3) + slope(i + 1) * (x3 - x2)
}

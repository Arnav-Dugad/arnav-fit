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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlin.math.exp
import kotlin.math.roundToInt

private const val PIECES = 160

/**
 * Values as a Ribbon. Under the finger the line thickens and every step gives one tick.
 * [selected] is the chosen value, and [onSelect] gets null when the finger lifts. TalkBack moves
 * through the values like a slider and hears [describe].
 */
@Composable
fun RibbonChart(
    values: List<Float>,
    selected: Int?,
    onSelect: (Int?) -> Unit,
    label: String,
    describe: (Int) -> String,
    modifier: Modifier = Modifier,
) {
    val haptics = rememberHaptics()
    val scope = rememberCoroutineScope()
    val grow = remember { Animatable(0f) }
    val swell = remember { Animatable(0f) }
    var finger by remember { mutableFloatStateOf(0f) }
    val pick by rememberUpdatedState(onSelect)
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
                val at = selected ?: values.lastIndex
                stateDescription = describe(at)
                progressBarRangeInfo = ProgressBarRangeInfo(at.toFloat(), 0f..values.lastIndex.toFloat(), values.size - 2)
                setProgress { pick(it.roundToInt().coerceIn(values.indices)); true }
            }
            .pointerInput(values) {
                val inset = INSET.toPx()
                fun choose(x: Float) {
                    finger = ((x - inset) / (size.width - inset * 2)).coerceIn(0f, 1f)
                    pick((finger * values.lastIndex).roundToInt())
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
                val inset = INSET.toPx()
                val top = values.max()
                val low = minOf(values.min(), top * 0.6f)
                val span = (top - low).coerceAtLeast(1f)
                val heights = FloatArray(values.size) { (values[it] - low) / span }
                onDrawBehind {
                    val width = size.width - inset * 2
                    val height = size.height - inset * 2
                    fun point(t: Float) = Offset(inset + width * t, size.height - inset - height * curve(heights, t) * grow.value)
                    for (k in values.indices) {
                        val x = inset + width * k / values.lastIndex
                        drawLine(line.copy(alpha = 0.6f), Offset(x, size.height - 5.dp.toPx()), Offset(x, size.height), 2.dp.toPx(), StrokeCap.Round)
                    }
                    var from = point(0f)
                    for (k in 1..PIECES) {
                        val t = k / PIECES.toFloat()
                        val to = point(t)
                        val near = (t - finger) / 0.07f
                        val thick = 6.dp.toPx() + 7.dp.toPx() * swell.value * exp(-near * near)
                        drawLine(lerp(ribbon.start, ribbon.end, t), from, to, thick, StrokeCap.Round)
                        from = to
                    }
                    if (swell.value > 0.01f) {
                        val at = point(finger)
                        drawLine(ink.copy(alpha = 0.25f * swell.value), at, Offset(at.x, size.height), 1.5.dp.toPx(), StrokeCap.Round)
                        val glow = 26.dp.toPx() * swell.value
                        drawCircle(Brush.radialGradient(listOf(ribbon.end.copy(alpha = 0.45f), Color.Transparent), at, glow), glow, at)
                        drawCircle(Color.White, 4.dp.toPx() * swell.value, at)
                    }
                }
            },
    )
}

private val INSET = 14.dp

/** A smooth line through every value that never rises above or dips below its neighbours. */
internal fun curve(values: FloatArray, t: Float): Float {
    val at = t.coerceIn(0f, 1f) * values.lastIndex
    val i = at.toInt().coerceAtMost(values.lastIndex - 1)
    val x = at - i
    val a = values[i]
    val b = values[i + 1]
    val rise = b - a
    fun slope(k: Int): Float {
        if (k == 0 || k == values.lastIndex) return 0f
        val before = values[k] - values[k - 1]
        val after = values[k + 1] - values[k]
        return if (before * after <= 0f) 0f else 2 * before * after / (before + after)
    }
    val x2 = x * x
    val x3 = x2 * x
    return a + slope(i) * (x3 - 2 * x2 + x) + rise * (3 * x2 - 2 * x3) + slope(i + 1) * (x3 - x2)
}

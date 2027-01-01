package com.arnavdugad.fit.core.designsystem

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.statusBars
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

private const val FULL_TURN = (2 * PI).toFloat()

/** A plucked string: it swings back through rest several times before it is still. */
private val Pluck = spring<Float>(dampingRatio = 0.16f, stiffness = 1_100f)

/**
 * Pull to refresh with a Ribbon stretched like a string across the top. It bends towards the
 * finger, and lets go with a twang. While [refreshing], a wave runs along it.
 */
@Composable
fun StringRefresh(refreshing: Boolean, onRefresh: () -> Unit, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val scope = rememberCoroutineScope()
    val haptics = rememberHaptics()
    val limit = with(LocalDensity.current) { 84.dp.toPx() }
    val refresh by rememberUpdatedState(onRefresh)
    val busy by rememberUpdatedState(refreshing)
    val pull = remember(limit) { Pull(scope, limit, haptics) { if (!busy) refresh() } }
    var wave by remember { mutableFloatStateOf(0f) }
    val still = LocalReduceMotion.current
    val waving = remember { Animatable(0f) }
    LaunchedEffect(refreshing) {
        launch { waving.animateTo(if (refreshing) 1f else 0f, FitMotion.fluid()) }
        val start = withFrameNanos { it }
        while (refreshing && !still) withFrameNanos { wave = (it - start) / 1e9f }
    }
    val ribbon = LocalRibbon.current
    // Stretched just below the clock, never across it.
    val top = WindowInsets.statusBars.getTop(LocalDensity.current)
    val path = remember { Path() }
    Box(
        modifier
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) pull.finger = awaitPointerEvent(PointerEventPass.Initial).changes.first().position.x
                }
            }
            .nestedScroll(pull),
    ) {
        Box(Modifier.offset { IntOffset(0, (pull.shift.value.coerceAtLeast(0f) + waving.value * limit * 0.5f).roundToInt()) }) { content() }
        Canvas(Modifier.fillMaxWidth().height(1.dp)) {
            val strength = (pull.bend.value / limit).let { kotlin.math.abs(it) } + waving.value
            if (strength < 0.004f) return@Canvas
            val rest = top + 6.dp.toPx() + waving.value * limit * 0.12f
            path.rewind()
            path.moveTo(0f, rest)
            val steps = 48
            val peak = (pull.finger / size.width).coerceIn(0.12f, 0.88f)
            for (k in 1..steps) {
                val t = k / steps.toFloat()
                // Two straight-ish halves that meet softly under the finger, like a pulled string.
                val side = if (t < peak) t / peak else (1 - t) / (1 - peak)
                val stretch = side * side * (3 - 2 * side) * 0.45f + side * 0.55f
                val ripple = sin(t * FULL_TURN * 1.5f - wave * 9f) * sin(t * PI).toFloat() * 9.dp.toPx() * waving.value
                path.lineTo(size.width * t, rest + pull.bend.value * stretch + ripple)
            }
            val alpha = (strength * 5f).coerceIn(0f, 1f)
            val thin = 7.dp.toPx() * (1f - 0.45f * (pull.bend.value / (limit * 1.6f)).coerceIn(0f, 1f))
            drawPath(
                path, Brush.linearGradient(listOf(ribbon.start, ribbon.end), Offset.Zero, Offset(size.width, 0f)),
                alpha = alpha, style = Stroke(thin, cap = StrokeCap.Round),
            )
        }
    }
}

private class Pull(
    private val scope: CoroutineScope,
    private val limit: Float,
    private val haptics: Haptics,
    private val onRefresh: () -> Unit,
) : NestedScrollConnection {
    /** How far the content has moved, and how far the string is bent. They let go differently. */
    val shift = Animatable(0f)
    val bend = Animatable(0f)
    var finger by mutableFloatStateOf(0f)
    private var pulled = 0f
    private var armed = false

    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        if (source != NestedScrollSource.UserInput || available.y >= 0f || pulled <= 0f) return Offset.Zero
        val used = available.y.coerceAtLeast(-pulled)
        move(used)
        return Offset(0f, used)
    }

    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
        if (source != NestedScrollSource.UserInput || available.y <= 0f) return Offset.Zero
        move(available.y)
        return Offset(0f, available.y)
    }

    override suspend fun onPreFling(available: Velocity): Velocity {
        if (pulled <= 0f) return Velocity.Zero
        pulled = 0f
        if (armed) onRefresh()
        armed = false
        scope.launch { shift.animateTo(0f, FitMotion.fluid()) }
        haptics.settle()
        scope.launch { bend.animateTo(0f, Pluck) }
        return available
    }

    private fun move(by: Float) {
        pulled = (pulled + by).coerceAtLeast(0f)
        // The further it goes the harder it pulls back.
        val eased = limit * 1.7f * (1f - 1f / (pulled / (limit * 1.7f) + 1f))
        val ready = eased > limit * 0.75f
        if (ready != armed) haptics.tick()
        armed = ready
        scope.launch {
            shift.snapTo(eased)
            bend.snapTo(eased)
        }
    }
}

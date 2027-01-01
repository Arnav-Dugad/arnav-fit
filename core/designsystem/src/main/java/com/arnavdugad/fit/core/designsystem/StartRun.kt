package com.arnavdugad.fit.core.designsystem

import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private const val COUNT = 3
private const val BEAT_MS = 820L
private const val SETTLED_MS = 500L

/** By then the map has drawn its first picture, and it does not have to be drawn under the Ribbon any more. */
private const val LOADED_MS = 2_500L

/** Where the start button is in its one continuous shape. Can be turned back at any point. */
@Stable
class StartState {
    internal val swell = Animatable(0f)
    internal val open = Animatable(0f)
    internal val beat = Animatable(0f)
    internal val three = Animatable(0f)
    internal val two = Animatable(0f)
    internal val fade = Animatable(1f)
    internal var count by mutableIntStateOf(0)

    /** False only when the button is at rest. */
    var active by mutableStateOf(false)
        internal set

    /** True once the countdown is over. */
    var live by mutableStateOf(false)
        internal set

    suspend fun start(haptics: Haptics, still: Boolean) = coroutineScope {
        active = true
        if (still) launch { appear() }
        launch { swell.animateTo(1f, FitMotion.playful()) }
        for (number in COUNT downTo 1) {
            count = number
            haptics.tick()
            // Three bulges for 3, two for 2, and a clean circle for 1.
            launch { three.animateTo(if (number == 3) 0.09f else 0f, FitMotion.playful()) }
            launch { two.animateTo(if (number == 2) 0.10f else 0f, FitMotion.playful()) }
            launch {
                beat.snapTo(0.10f)
                beat.animateTo(0f, FitMotion.playful())
            }
            delay(BEAT_MS)
        }
        count = 0
        live = true
        haptics.overtake()
        if (still) launch { appear() }
        open.animateTo(1f, FitMotion.fluid())
    }

    /** Everything returns to the button together, from wherever it is. */
    suspend fun stop(still: Boolean) = coroutineScope {
        count = 0
        live = false
        if (still) launch { appear() }
        launch { three.animateTo(0f, FitMotion.snappy()) }
        launch { two.animateTo(0f, FitMotion.snappy()) }
        launch { open.animateTo(0f, FitMotion.fluid()) }
        swell.animateTo(0f, FitMotion.fluid())
        active = false
    }

    /** With animations removed the shape changes at once, and this fade carries the change. */
    private suspend fun appear() = fading {
        fade.snapTo(0f)
        fade.animateTo(1f, Fade)
    }
}

/**
 * The start button, which swells into a countdown and then opens into [map], all as one shape.
 * [map] is made shortly after the page opens, so it must not use location before the run begins.
 * Place it over the whole screen; [lift] is how far the resting button's centre is above the
 * bottom edge. [panel] floats over the map and gets a way to stop.
 */
@Composable
fun StartRun(
    label: String,
    lift: Dp,
    map: @Composable () -> Unit,
    panel: @Composable BoxScope.(stop: () -> Unit) -> Unit,
    modifier: Modifier = Modifier,
    state: StartState = remember { StartState() },
) {
    val scope = rememberCoroutineScope()
    val haptics = rememberHaptics()
    val still = LocalReduceMotion.current
    var job by remember { mutableStateOf<Job?>(null) }
    val stop: () -> Unit = {
        job?.cancel()
        job = scope.launch { state.stop(still) }
    }
    PredictiveBackHandler(state.active) { back ->
        try {
            back.collect { if (state.live) state.open.snapTo(1f - it.progress * 0.16f) }
            stop()
        } catch (e: CancellationException) {
            if (state.live) scope.launch { state.open.animateTo(1f, FitMotion.snappy()) }
            throw e
        }
    }
    val ribbon = LocalRibbon.current
    val dark = LocalDark.current
    val light = remember(dark) { RibbonLight(dark) }
    val ink = onRibbon(dark)
    var screen by remember { mutableStateOf(Size.Zero) }
    // Making a map holds up the app for a moment. That happens while nothing moves, and not on the tap.
    var ready by remember { mutableStateOf(false) }
    var loaded by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(SETTLED_MS)
        ready = true
        delay(LOADED_MS)
        loaded = true
    }
    val density = LocalDensity.current
    val rest = with(density) { Offset(screen.width / 2, screen.height - lift.toPx()) }
    val small = with(density) { BUTTON.toPx() / 2 }
    Box(modifier.fillMaxSize().onSizeChanged { screen = Size(it.width.toFloat(), it.height.toFloat()) }) {
        if (state.active) {
            // A tap outside calls the countdown off. Nothing underneath can be touched meanwhile.
            Box(
                Modifier
                    .fillMaxSize()
                    .drawBehind { drawRect(Color.Black, alpha = 0.5f * state.swell.value.coerceIn(0f, 1f)) }
                    .clickable(remember { MutableInteractionSource() }, null, !state.live, stringResource(R.string.cancel), onClick = stop),
            )
        }
        if (screen != Size.Zero) {
            Box(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        clip = true
                        alpha = state.fade.value
                        shape = if (state.open.value >= 1f) RectangleShape else Blob(state, rest, small)
                    },
            ) {
                if (ready || state.active) {
                    // The Ribbon covers it until the shape opens. Until it has loaded it is drawn all the same, or it would not load.
                    val seen = Modifier.graphicsLayer { alpha = if (state.live || state.open.value > 0f || !loaded) 1f else 0f }
                    Box(Modifier.fillMaxSize().then(seen).then(if (state.live) Modifier else Modifier.clearAndSetSemantics {})) { map() }
                }
                Box(
                    Modifier.fillMaxSize().graphicsLayer { alpha = (1f - state.open.value * 1.6f).coerceIn(0f, 1f) }.drawBehind {
                        val box = Blob.bounds(state, size, rest, small)
                        drawRect(light.brush(ribbon, size, state.swell.value * 0.8f + state.beat.value * 3f, box.left, box.bottom, box.right, box.top))
                    },
                )
                Count(state.count, ink)
            }
            AnimatedVisibility(
                state.live, Modifier.fillMaxSize(),
                enter = slideInVertically(FitMotion.fluid()) { it / 3 } + fadeIn(), exit = slideOutVertically(FitMotion.snappy()) { it / 3 } + fadeOut(),
            ) { Box(Modifier.fillMaxSize()) { panel(stop) } }
        }
        if (!state.active && screen != Size.Zero) {
            Box(
                Modifier
                    .offset { IntOffset((rest.x - small).roundToInt(), (rest.y - small).roundToInt()) }
                    .size(BUTTON)
                    .clip(CircleShape)
                    .background(Color.Transparent)
                    .clickable(remember { MutableInteractionSource() }, null, role = Role.Button) { job = scope.launch { state.start(haptics, still) } },
                Alignment.Center,
            ) { Icon(FitIcons.Go.filled, label, Modifier.size(34.dp), ink) }
        }
    }
}

@Composable
private fun BoxScope.Count(count: Int, ink: Color) = AnimatedContent(
    count, Modifier.align(Alignment.Center).semantics { liveRegion = LiveRegionMode.Assertive },
    transitionSpec = {
        (scaleIn(FitMotion.playful(), 0.4f) + fadeIn(FitMotion.snappy())) togetherWith (scaleOut(FitMotion.fluid(), 1.7f) + fadeOut(FitMotion.snappy()))
    },
    contentAlignment = Alignment.Center, label = "count",
) { if (it > 0) Text("$it", color = ink, style = CountStyle) }

private val BUTTON = 84.dp

/** From button, to a soft counting shape in the middle, to the whole screen. */
private class Blob(private val state: StartState, private val rest: Offset, private val small: Float) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val box = bounds(state, size, rest, small)
        val three = state.three.value * (1 - state.open.value)
        val two = state.two.value * (1 - state.open.value)
        val path = Path()
        if (kotlin.math.abs(three) + kotlin.math.abs(two) < 0.002f) {
            val corner = minOf(box.width, box.height) / 2 * (1 - state.open.value.coerceIn(0f, 1f)).let { kotlin.math.sqrt(it) }
            path.addRoundRect(androidx.compose.ui.geometry.RoundRect(box, androidx.compose.ui.geometry.CornerRadius(corner)))
        } else {
            val steps = 96
            for (k in 0..steps) {
                val turn = (k * 2 * PI / steps).toFloat()
                val reach = 1f + three * cos(3 * turn + QUARTER) + two * cos(2 * turn)
                val x = box.center.x + box.width / 2 * reach * cos(turn)
                val y = box.center.y + box.height / 2 * reach * sin(turn)
                if (k == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            path.close()
        }
        return Outline.Generic(path)
    }

    companion object {
        private const val QUARTER = (PI / 2).toFloat()

        fun bounds(state: StartState, size: Size, rest: Offset, small: Float): Rect {
            val middle = lerp(rest, size.center, state.swell.value)
            val big = size.minDimension * 0.36f
            val radius = (small + (big - small) * state.swell.value) * (1f + state.beat.value)
            val blob = Rect(middle, radius.coerceAtLeast(small * 0.6f))
            return lerp(blob, Rect(Offset.Zero, size), state.open.value.coerceAtMost(1f))
        }

        private val Size.center get() = Offset(width / 2, height / 2)
    }
}

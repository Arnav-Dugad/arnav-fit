package com.arnavdugad.fit.core.designsystem

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.util.lerp

private const val POINTS = 120

/** Your lane on the track, in window pixels. */
internal class Lane(val points: List<Offset>, val width: Float)

/**
 * The first moment of the app: the logo's line unfolds and lies down as your lane on the track.
 * [RaceTrack] says where it has to go; without a track there is nothing to unfold into.
 */
@Stable
class Opening {
    internal var lane by mutableStateOf<Lane?>(null)
    private var logo by mutableStateOf<Mark?>(null)
    private val unfolded = Animatable(1f)
    private var onDrawn: () -> Unit = {}

    val canUnfold: Boolean get() = lane != null

    /** [corner] and [unit] place the logo's grid in the window. [onDrawn] runs when the line is on screen here. */
    fun unfold(corner: Offset, unit: Float, onDrawn: () -> Unit) {
        this.onDrawn = onDrawn
        logo = Mark(corner, unit)
    }

    /** How much of the page around the line can be seen. */
    private fun page() = if (logo == null) 1f else (unfolded.value / 0.7f).coerceIn(0f, 1f)

    /** The track draws your Ribbon itself once the line lies in place. */
    internal fun own() = if (logo == null) 1f else ((unfolded.value - 0.72f) / 0.16f).coerceIn(0f, 1f)

    private fun line() = ((1f - unfolded.value) / 0.12f).coerceIn(0f, 1f)

    /** For everything that should appear around the line. */
    fun Modifier.appearing() = graphicsLayer { alpha = page() }

    /** Goes on top of the page. */
    @Composable
    fun Line() {
        val from = logo ?: return
        val to = lane
        LaunchedEffect(from) {
            unfolded.snapTo(0f)
            // Two frames: one to draw the line, one to be sure it is on the screen.
            repeat(2) { withFrameNanos {} }
            onDrawn()
            unfolded.animateTo(1f, spring(dampingRatio = 1f, stiffness = 90f))
            logo = null
        }
        if (to == null) return
        val dark = LocalDark.current
        val mint = remember(dark) { RibbonKind.Mint.colors(dark) }
        val mine = LocalRibbon.current
        val ground = MaterialTheme.colorScheme.background
        val path = remember { Path() }
        val start = remember { logoPoints(POINTS) }
        Canvas(Modifier.fillMaxSize()) {
            val at = unfolded.value
            val points = start.mapIndexed { i, point -> lerp(from.corner + point * from.unit, to.at(i / (POINTS - 1f)), at) }
            val colors = listOf(lerp(mint.start, mine.start, at), lerp(mint.end, mine.end, at))
            val brush = Brush.linearGradient(
                colors,
                lerp(from.corner + LogoLight.first * from.unit, points.first(), at),
                lerp(from.corner + LogoLight.second * from.unit, points.last(), at),
            )
            val width = lerp(WEIGHT * from.unit, to.width, at)
            val air = AIR * from.unit * (1f - at * 3f).coerceAtLeast(0f)
            fun piece(a: Float, b: Float, paint: Brush, size: Float) = piece(path, points, a, b, paint, size, line())
            piece(0f, OVER, brush, width)
            if (air > 0f) piece(GAP, 1f, SolidColor(ground), width + air)
            piece(OVER - 0.02f, 1f, brush, width)
        }
    }

    private class Mark(val corner: Offset, val unit: Float)
}

private fun Lane.at(part: Float): Offset {
    val spot = part * (points.size - 1)
    val k = spot.toInt().coerceAtMost(points.size - 2)
    return lerp(points[k], points[k + 1], spot - k)
}

private fun DrawScope.piece(path: Path, points: List<Offset>, from: Float, to: Float, paint: Brush, width: Float, alpha: Float) {
    path.rewind()
    for (k in (from * (points.size - 1)).toInt()..(to * (points.size - 1)).toInt()) {
        if (path.isEmpty) path.moveTo(points[k].x, points[k].y) else path.lineTo(points[k].x, points[k].y)
    }
    drawPath(path, paint, alpha, Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round))
}

/** Null outside the app, such as in the gallery. */
val LocalOpening = staticCompositionLocalOf<Opening?> { null }

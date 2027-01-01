package com.arnavdugad.fit.core.designsystem

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.sin

private const val TAU = (2 * PI).toFloat()
private const val STEPS = 72
private const val DRIFT_MS = 5_200

/** Kept between frames, so drawing allocates no paths. */
private class Line {
    val whole = Path()
    val lit = Path()
    val measure = PathMeasure()
}

/**
 * A Ribbon that draws itself up to [progress] along a faint track. [alive] makes the wave drift
 * while work is happening; at rest it holds still and costs nothing.
 */
@Composable
fun Ribbon(
    progress: () -> Float,
    modifier: Modifier = Modifier,
    alive: Boolean = false,
    thickness: Dp = 10.dp,
    waves: Float = 1.5f,
) {
    val colors = LocalRibbon.current
    val track = MaterialTheme.colorScheme.outlineVariant
    val line = remember { Line() }
    // Read inside drawing, so each frame redraws without recomposing.
    val drift = if (alive) {
        rememberInfiniteTransition(label = "ribbon")
            .animateFloat(0f, TAU, infiniteRepeatable(tween(DRIFT_MS, easing = LinearEasing)), label = "drift")
    } else {
        null
    }
    val mirrored = LocalLayoutDirection.current == LayoutDirection.Rtl
    Canvas(modifier.graphicsLayer { scaleX = if (mirrored) -1f else 1f }) {
        val stroke = thickness.toPx()
        wave(line.whole, drift?.value ?: 0f, stroke, waves)
        drawPath(line.whole, track, style = Stroke(stroke, cap = StrokeCap.Round))
        val amount = progress().coerceIn(0f, 1f)
        if (amount > 0f) drawLit(line, amount, stroke, colors)
    }
}

private fun DrawScope.wave(path: Path, phase: Float, inset: Float, waves: Float) {
    path.rewind()
    val width = size.width - inset * 2
    val height = size.height / 2 - inset
    for (i in 0..STEPS) {
        val t = i / STEPS.toFloat()
        // Calm at both ends, so the line always meets its edges at the same height.
        val envelope = sin(t * PI).toFloat()
        val y = size.height / 2 + sin(t * TAU * waves - phase) * height * envelope
        val x = inset + width * t
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
}

private fun DrawScope.drawLit(line: Line, amount: Float, stroke: Float, colors: RibbonColors) {
    line.measure.setPath(line.whole, false)
    val end = line.measure.length * amount
    line.lit.rewind()
    line.measure.getSegment(0f, end, line.lit)
    val brush = Brush.horizontalGradient(listOf(colors.start, colors.end), endX = size.width)
    drawPath(line.lit, brush, style = Stroke(stroke, cap = StrokeCap.Round))
    val head = line.measure.getPosition(end)
    val light = stroke * 2.2f
    drawCircle(Brush.radialGradient(listOf(colors.end.copy(alpha = 0.55f), Color.Transparent), head, light), light, head)
    drawCircle(Color.White, stroke * 0.28f, Offset(head.x, head.y))
}

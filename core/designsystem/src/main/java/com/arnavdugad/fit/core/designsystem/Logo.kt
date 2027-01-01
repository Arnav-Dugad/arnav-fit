package com.arnavdugad.fit.core.designsystem

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser

private const val GRID = 108f

/**
 * A Ribbon folded into an A, its tail crossing back as the bar. One unbroken line on a 108 grid, so
 * the same line makes the app icon and the opening: after a change here, run scripts/logo.py.
 */
private const val LINE = "M24,82 C33,62 40,44 47,31 C51,23 57,23 61,31 C68,45 74,60 81,76 C85,86 76,89 70,80 C62,68 50,62 33,63"
internal const val WEIGHT = 10.5f

/** Where the line starts to pass over itself, and where the cut beside it begins. */
internal const val OVER = 0.74f
internal const val GAP = 0.9f
internal const val AIR = 5f

/** The gradient runs from the first of these to the second. */
internal val LogoLight = Offset(24f, 84f) to Offset(84f, 26f)

internal fun logoPoints(count: Int): List<Offset> {
    val measure = PathMeasure().apply { setPath(PathParser().parsePathString(LINE).toPath(), false) }
    return List(count) { measure.getPosition(measure.length * it / (count - 1)) }
}

/** The logo drawn up to [progress]. [ground] must be the colour behind it: it makes the gap at the fold. */
@Composable
fun Logo(ground: Color, modifier: Modifier = Modifier, colors: RibbonColors = LocalRibbon.current, progress: () -> Float = { 1f }) {
    val measure = remember { PathMeasure().apply { setPath(PathParser().parsePathString(LINE).toPath(), false) } }
    val part = remember { Path() }
    Canvas(modifier) {
        val fit = size.minDimension / GRID
        withTransform({ scale(fit, fit, Offset.Zero) }) { mark(measure, part, progress().coerceIn(0f, 1f), colors, ground) }
    }
}

private fun DrawScope.mark(measure: PathMeasure, part: Path, progress: Float, colors: RibbonColors, ground: Color) {
    if (progress <= 0f) return
    val brush = Brush.linearGradient(listOf(colors.start, colors.end), LogoLight.first, LogoLight.second)
    fun piece(from: Float, to: Float, width: Float, paint: Brush, cap: StrokeCap) {
        part.rewind()
        measure.getSegment(measure.length * from, measure.length * to, part)
        drawPath(part, paint, style = Stroke(width, cap = cap, join = StrokeJoin.Round))
    }
    piece(0f, minOf(progress, OVER), WEIGHT, brush, StrokeCap.Round)
    if (progress > OVER) {
        if (progress > GAP) piece(GAP, progress, WEIGHT + AIR, Brush.linearGradient(listOf(ground, ground)), StrokeCap.Round)
        piece(OVER - 0.02f, progress, WEIGHT, brush, StrokeCap.Round)
    }
}

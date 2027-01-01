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
 * Three marks to choose from. Each is one unbroken line on a 108 grid, so the same path draws the
 * icon, the one-colour version and the start-up animation. [over] is where the line starts to pass
 * over itself, and [gap] where the cut beside it begins.
 */
enum class Mark(internal val line: String, internal val weight: Float, internal val over: Float, internal val gap: Float = over + 0.03f) {
    /** A Ribbon folded into an A, its tail crossing back as the bar. */
    Fold("M24,82 C33,62 40,44 47,31 C51,23 57,23 61,31 C68,45 74,60 81,76 C85,86 76,89 70,80 C62,68 50,62 33,63", 10.5f, 0.74f, 0.9f),

    /** The course from Today: two bends and a finish. */
    Course("M27,79 H65 A12.5,12.5 0 0 0 65,54 H43 A12.5,12.5 0 0 1 43,29 H81", 12f, 2f),

    /** A loop that passes itself: the moment of an overtake. */
    Pass("M22,68 C36,82 50,70 57,54 C64,38 78,30 84,42 C90,54 76,68 62,58 C50,49 40,34 24,42", 10.5f, 0.66f),
}

/** [mark] drawn up to [progress]. [ground] must be the colour behind it: it makes the gap at the fold. */
@Composable
fun Logo(mark: Mark, ground: Color, modifier: Modifier = Modifier, colors: RibbonColors = LocalRibbon.current, progress: () -> Float = { 1f }) {
    val whole = remember(mark) { PathParser().parsePathString(mark.line).toPath() }
    val measure = remember(mark) { PathMeasure().apply { setPath(whole, false) } }
    val part = remember { Path() }
    Canvas(modifier) {
        val fit = size.minDimension / GRID
        withTransform({ scale(fit, fit, Offset.Zero) }) { mark(mark, measure, part, progress().coerceIn(0f, 1f), colors, ground) }
    }
}

private fun DrawScope.mark(mark: Mark, measure: PathMeasure, part: Path, progress: Float, colors: RibbonColors, ground: Color) {
    if (progress <= 0f) return
    val brush = Brush.linearGradient(listOf(colors.start, colors.end), Offset(24f, 84f), Offset(84f, 26f))
    fun piece(from: Float, to: Float, width: Float, paint: Brush, cap: StrokeCap) {
        part.rewind()
        measure.getSegment(measure.length * from, measure.length * to, part)
        drawPath(part, paint, style = Stroke(width, cap = cap, join = StrokeJoin.Round))
    }
    piece(0f, minOf(progress, mark.over), mark.weight, brush, StrokeCap.Round)
    if (progress > mark.over) {
        if (progress > mark.gap) piece(mark.gap, progress, mark.weight + 5f, Brush.linearGradient(listOf(ground, ground)), StrokeCap.Butt)
        piece(mark.over - 0.02f, progress, mark.weight, brush, StrokeCap.Round)
    }
}

package com.arnavdugad.fit.core.designsystem

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

/** How far past the nominal radius the curve begins. Gives the edge a gradual start, not a snap. */
private const val REACH = 1.28f
private const val PULL = 0.16f

/** A corner whose curvature eases in, instead of the sudden start of a rounded rectangle. */
data class Squircle(private val radius: Dp) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val half = minOf(size.width, size.height) / 2
        val r = (with(density) { radius.toPx() } * REACH).coerceAtMost(half)
        val c = r * PULL
        val (w, h) = size
        return Outline.Generic(
            Path().apply {
                moveTo(r, 0f)
                lineTo(w - r, 0f)
                cubicTo(w - c, 0f, w, c, w, r)
                lineTo(w, h - r)
                cubicTo(w, h - c, w - c, h, w - r, h)
                lineTo(r, h)
                cubicTo(c, h, 0f, h - c, 0f, h - r)
                lineTo(0f, r)
                cubicTo(0f, c, c, 0f, r, 0f)
                close()
            },
        )
    }
}

val CardShape: Shape = Squircle(32.dp)

package com.arnavdugad.fit.core.designsystem

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.layout.LastBaseline
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.floor
import kotlin.math.roundToInt

private const val TEN = 10

/**
 * A number whose digits roll one by one, up when it grows and down when it falls. [text] is already
 * formatted, so it works for 8,412 as well as 5:07. Anything that is not a digit stands still.
 */
@Composable
fun RollingNumber(text: String, modifier: Modifier = Modifier, style: TextStyle = NumberStyle, color: Color = LocalContentColor.current) {
    val measurer = rememberTextMeasurer(cacheSize = 32)
    val value = remember(text) { text.filter(Char::isDigit).toLongOrNull() ?: 0L }
    // Digits that were there from the start stand still. Later ones grow in.
    val first = remember { booleanArrayOf(true) }
    val before = remember { longArrayOf(value) }
    // Every digit turns the way the whole number went, also a 9 that becomes a 0.
    val rising = remember(value) { (value >= before[0]).also { before[0] = value } }
    LaunchedEffect(Unit) { first[0] = false }
    // Punctuation keeps its own width. Only digits need to be equally wide.
    val between = remember(style) { style.copy(fontFeatureSettings = null) }
    val baseline = remember(measurer, style) { measurer.measure("0", style).firstBaseline.roundToInt() }
    // Numbers run left to right in every language, also in Arabic and Hebrew.
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Row(
            modifier
                .layout { measurable, limits ->
                    val row = measurable.measure(limits)
                    layout(row.width, row.height, mapOf(FirstBaseline to baseline, LastBaseline to baseline)) { row.place(0, 0) }
                }
                .clearAndSetSemantics { contentDescription = text },
        ) {
            text.forEachIndexed { i, char ->
                // Counted from the right, so 999 becoming 1,000 keeps its last digits in place.
                key(text.length - i) { Glyph(char, rising, entering = !first[0], measurer, if (char.isDigit()) style else between, color) }
            }
        }
    }
}

@Composable
private fun Glyph(char: Char, rising: Boolean, entering: Boolean, measurer: TextMeasurer, style: TextStyle, color: Color) {
    val digit = char.digitToIntOrNull()
    val measured = remember(measurer, style, if (digit == null) char else '0') { measurer.measure(if (digit == null) char.toString() else "0", style) }
    val density = LocalDensity.current
    val grow = remember { Animatable(if (entering) 0f else 1f) }
    LaunchedEffect(Unit) { grow.animateTo(1f, FitMotion.snappy()) }
    val at = remember { Animatable((digit ?: 0).toFloat()) }
    LaunchedEffect(digit) {
        if (digit == null) return@LaunchedEffect
        val now = Math.floorMod(Math.round(at.targetValue), TEN)
        val steps = if (rising) Math.floorMod(digit - now, TEN) else -Math.floorMod(now - digit, TEN)
        if (steps != 0) at.animateTo(Math.round(at.targetValue) + steps.toFloat(), FitMotion.fluid())
    }
    val (width, height) = with(density) { measured.size.width.toDp() to measured.size.height.toDp() }
    Canvas(
        Modifier
            .size(width * grow.value.coerceAtLeast(0f), height)
            // The fade at both ends needs its own layer, and only while something moves.
            .graphicsLayer { compositingStrategy = if (at.isRunning) CompositingStrategy.Offscreen else CompositingStrategy.Auto },
    ) {
        if (digit == null) {
            drawText(measured, color, alpha = grow.value.coerceIn(0f, 1f))
            return@Canvas
        }
        val low = floor(at.value).toInt()
        val part = at.value - low
        for (step in 0..1) {
            if (step == 1 && part == 0f) break
            val layout = measurer.measure(Math.floorMod(low + step, TEN).toString(), style)
            drawText(layout, color, Offset(0f, (step - part) * size.height), alpha = grow.value.coerceIn(0f, 1f))
        }
        if (at.isRunning) {
            drawRect(
                Brush.verticalGradient(0f to Color.Transparent, 0.2f to Color.Black, 0.8f to Color.Black, 1f to Color.Transparent),
                blendMode = BlendMode.DstIn,
            )
        }
    }
}

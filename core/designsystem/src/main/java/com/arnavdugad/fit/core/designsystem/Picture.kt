package com.arnavdugad.fit.core.designsystem

import android.content.Context
import android.graphics.Bitmap
import android.view.View
import androidx.compose.material3.ColorScheme
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.text.EmojiSupportMatch
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.createFontFamilyResolver
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.arnavdugad.fit.core.model.RaceDay
import kotlin.math.sqrt

/** More pixels than this in one picture is a waste: a home screen has to keep several of them. */
private const val MOST_PIXELS = 700_000f

private val Readable = 10.dp

/**
 * Pictures are drawn off the main thread. Compose's emoji check keeps one state for the whole app, and a screen
 * that starts while this thread creates it crashes. Without emoji there is no check.
 */
private val NoEmoji = TextStyle(platformStyle = PlatformTextStyle(emojiSupportMatch = EmojiSupportMatch.None))

/** Draws in the app's own look where Compose cannot run, such as in a widget. */
class Pictures(context: Context) {
    private val fonts = createFontFamilyResolver(context)
    private val metrics = context.resources.displayMetrics.density
    private val locales = LocaleList(context.resources.configuration.locales.toLanguageTags())
    private val fontScale = context.resources.configuration.fontScale
    private val direction = if (context.resources.configuration.layoutDirection == View.LAYOUT_DIRECTION_RTL) LayoutDirection.Rtl else LayoutDirection.Ltr

    fun draw(size: DpSize, dark: Boolean, block: PictureScope.() -> Unit): Bitmap {
        val wanted = size.width.value * size.height.value * metrics * metrics
        val density = Density(metrics * if (wanted > MOST_PIXELS) sqrt(MOST_PIXELS / wanted) else 1f, fontScale)
        val pixels = with(density) { Size(size.width.toPx(), size.height.toPx()) }
        val bitmap = Bitmap.createBitmap(pixels.width.toInt().coerceAtLeast(1), pixels.height.toInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        val measurer = TextMeasurer(fonts, locales, density, direction)
        CanvasDrawScope().draw(density, direction, Canvas(bitmap.asImageBitmap()), pixels) { PictureScope(this, measurer, dark).block() }
        return bitmap
    }
}

class PictureScope internal constructor(draw: DrawScope, private val measurer: TextMeasurer, val dark: Boolean) : DrawScope by draw {
    val colors: ColorScheme = if (dark) Dark else Light
    val type = FitTypography

    /** Text that gets smaller until it fits into [width] and one line. */
    fun fitted(text: String, style: TextStyle, width: Float): TextLayoutResult {
        var size = style.merge(NoEmoji)
        while (true) {
            val laid = measurer.measure(text, size, maxLines = 1, softWrap = false)
            if (laid.size.width <= width || size.fontSize.value < SMALLEST) return laid
            val factor = (width / laid.size.width).coerceIn(0.5f, 0.97f)
            size = size.copy(fontSize = size.fontSize * factor, lineHeight = size.lineHeight * factor)
        }
    }

    fun text(text: String, style: TextStyle, width: Float, lines: Int = 1): TextLayoutResult =
        measurer.measure(text, style.merge(NoEmoji), TextOverflow.Ellipsis, maxLines = lines, constraints = Constraints(maxWidth = width.toInt().coerceAtLeast(1)))

    /** Puts text at the side where reading starts, in a strip that begins at [left] and is [width] wide. */
    fun place(text: TextLayoutResult, color: Color, left: Float, width: Float, top: Float) {
        val x = if (layoutDirection == LayoutDirection.Rtl) left + width - text.size.width else left
        drawText(text, color, Offset(x, top))
    }

    /** The race as it stands at the end of [day]. */
    fun track(day: RaceDay, racers: List<Racer>, me: Int, topLeft: Offset, area: Size) {
        // The lanes share the height: three straights, and room between them.
        val lane = (area.height / (racers.size * 3 + 7)).coerceAtMost(13.dp.toPx())
        val style = InitialStyle.copy(fontSize = (lane * 0.77f).toSp(), lineHeight = (lane * 0.77f).toSp(), color = onRibbon(dark)).merge(NoEmoji)
        val marks = if (lane >= Readable.toPx()) racers.map { measurer.measure(it.mark, style) } else null
        inset(topLeft.x, topLeft.y, size.width - topLeft.x - area.width, size.height - topLeft.y - area.height) {
            val along = racers.map { Brush.verticalGradient(listOf(it.ribbon.end, it.ribbon.start)) }
            val course = Course(day).apply { layout(size, lane, margin = lane * 1.2f) }
            track(course, Look(day, racers, me, lane, marks, along, this@PictureScope.colors), along[me], 1f, 1f, 1f)
        }
    }

    private companion object {
        const val SMALLEST = 12f
    }
}

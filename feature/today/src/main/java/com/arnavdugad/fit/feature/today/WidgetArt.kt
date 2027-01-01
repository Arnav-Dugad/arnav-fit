package com.arnavdugad.fit.feature.today

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arnavdugad.fit.core.data.Choices
import com.arnavdugad.fit.core.designsystem.MetricText
import com.arnavdugad.fit.core.designsystem.NumberStyle
import com.arnavdugad.fit.core.designsystem.PictureScope
import com.arnavdugad.fit.core.designsystem.Pictures
import com.arnavdugad.fit.core.designsystem.RibbonKind
import com.arnavdugad.fit.core.designsystem.usesMiles
import com.arnavdugad.fit.core.model.DayMark
import com.arnavdugad.fit.core.model.Metric
import com.arnavdugad.fit.core.model.Today
import java.time.LocalTime
import java.time.format.TextStyle
import java.util.Locale

/** Draws the widgets. [now] is null when steps were not read today. */
internal class WidgetArt(private val context: Context, private val now: Today?, choices: Choices) {
    private val resources = context.resources
    private val pictures = Pictures(context)
    private val text = MetricText(resources, usesMiles(choices.miles))
    private val ribbon = RibbonKind.entries.firstOrNull { it.name == choices.ribbon } ?: RibbonKind.Mint
    private val hasSteps = now != null && now.metrics.isNotEmpty()

    /** "Today" while it is fresh, and a time once it is not. */
    private val age = when {
        now == null -> ""
        LocalTime.now().let { it.hour * 60 + it.minute } - now.minute <= FRESH_MINUTES -> resources.getString(R.string.today)
        else -> resources.getString(R.string.today_at, clock(context, now.minute))
    }

    fun picture(widget: Widget, size: DpSize, dark: Boolean): Bitmap = pictures.draw(size, dark) {
        when {
            now == null || !hasSteps -> empty()
            widget == Widget.Race -> race(now)
            else -> streak(now)
        }
    }

    /** The same in words, for TalkBack. */
    fun words(widget: Widget): String = when {
        now == null || !hasSteps -> resources.getString(R.string.widget_empty)
        widget == Widget.Race -> {
            val steps = text.amount(Metric.Steps, now.track.amount(0, 1f)).toString()
            val next = catching(resources, now.chase, text, now.date)
            resources.getString(R.string.widget_race_words, age, steps, next.title, next.hint)
        }
        else -> streakWords(now)
    }

    private fun streakWords(now: Today) = resources.getQuantityString(R.plurals.streak, now.streak.days, now.streak.days)

    private fun PictureScope.empty() {
        val edge = 18.dp.toPx()
        val words = text(resources.getString(R.string.widget_empty), type.titleMedium, size.width - edge * 2, lines = 3)
        place(words, colors.onSurface, edge, size.width - edge * 2, (size.height - words.size.height) / 2)
    }

    private fun PictureScope.race(now: Today) {
        val edge = 16.dp.toPx()
        val racers = racers(resources, now.track.rivals, now.date, ribbon.colors(dark), dark)
        val beside = size.width > size.height * 1.5f
        val words = if (beside) size.width * 0.4f - edge else size.width - edge * 2
        val left = if (beside && layoutDirection == LayoutDirection.Rtl) size.width - edge - words else edge
        val title = text(age, type.labelMedium, words)
        val number = fitted(text.amount(Metric.Steps, now.track.amount(0, 1f)).number, NumberStyle.copy(fontSize = 40.sp, lineHeight = 44.sp), words)
        val next = text(catching(resources, now.chase, text, now.date).title, type.labelLarge, words, lines = if (beside) 4 else 2)
        // In a small widget the track needs the room more than the words do.
        val withNext = beside || size.height - title.size.height - number.size.height - next.size.height - edge * 2 > 120.dp.toPx()
        val tall = title.size.height + number.size.height + if (withNext) next.size.height + 4.dp.toPx() else 0f
        var y = if (beside) ((size.height - tall) / 2).coerceAtLeast(edge / 2) else edge * 0.8f
        place(title, colors.onSurfaceVariant, left, words, y)
        y += title.size.height
        place(number, colors.onSurface, left, words, y)
        y += number.size.height + 4.dp.toPx()
        if (withNext) {
            place(next, colors.onSurface, left, words, y)
            y += next.size.height + 6.dp.toPx()
        }
        val gap = 8.dp.toPx()
        if (beside) {
            val width = size.width - words - edge * 2 - gap
            val x = if (layoutDirection == LayoutDirection.Rtl) edge / 2 else size.width - width - edge / 2
            track(now.track.day, racers, 0, Offset(x, edge / 2), Size(width, size.height - edge))
        } else {
            track(now.track.day, racers, 0, Offset(edge / 2, y), Size(size.width - edge, size.height - y - edge / 2))
        }
    }

    /** Seven days on a string. Your Ribbon ties together the ones that count. */
    private fun PictureScope.streak(now: Today) {
        val edge = 18.dp.toPx()
        val low = size.height < 130.dp.toPx()
        val wide = low && size.width > 220.dp.toPx()
        val words = if (wide) size.width * 0.3f else size.width - edge * 2
        val rtl = layoutDirection == LayoutDirection.Rtl
        val left = if (wide && rtl) size.width - edge - words else edge
        val number = fitted(now.streak.days.toString(), NumberStyle.copy(fontSize = 40.sp, lineHeight = 42.sp), words)
        val label = text(resources.getQuantityString(R.plurals.widget_days, now.streak.days), type.labelMedium, words)
        val block = number.size.height + label.size.height
        val weekTall = 52.dp.toPx()
        val y = if (wide || size.height < block + weekTall) (size.height - block) / 2 else (size.height - block - weekTall) / 3
        place(number, colors.onSurface, left, words, y)
        place(label, colors.onSurfaceVariant, left, words, y + number.size.height)
        when {
            wide -> week(now, if (rtl) edge else left + words, size.width - words - edge * 2, (size.height - weekTall) / 2)
            size.height >= block + weekTall -> week(now, edge, size.width - edge * 2, size.height - weekTall - y)
        }
    }

    private fun PictureScope.week(now: Today, left: Float, width: Float, top: Float) {
        val mine = ribbon.colors(dark)
        val cell = width / now.week.size
        val radius = minOf(11.dp.toPx(), cell * 0.36f)
        val y = top + radius + 2.dp.toPx()
        fun x(i: Int) = left + cell * if (layoutDirection == LayoutDirection.Rtl) now.week.size - i - 0.5f else i + 0.5f
        val brush = Brush.horizontalGradient(listOf(mine.start, mine.end), x(0), x(now.week.lastIndex))
        val kept = now.week.map { it == DayMark.Done || it == DayMark.Rest }
        for (i in 1..now.week.lastIndex) {
            if (kept[i] && kept[i - 1]) drawLine(brush, Offset(x(i - 1), y), Offset(x(i), y), radius * 0.9f, StrokeCap.Round)
        }
        now.week.forEachIndexed { i, mark ->
            val at = Offset(x(i), y)
            when (mark) {
                DayMark.Done -> drawCircle(brush, radius, at)
                DayMark.Rest -> drawCircle(brush, radius * 0.5f, at)
                DayMark.Missed -> drawCircle(colors.outlineVariant, radius * 0.5f, at)
                DayMark.Open -> drawCircle(colors.onSurfaceVariant, radius - 1.dp.toPx(), at, style = Stroke(2.dp.toPx()))
            }
            val day = now.date.minusDays((now.week.lastIndex - i).toLong()).dayOfWeek.getDisplayName(TextStyle.NARROW_STANDALONE, Locale.getDefault())
            val name = text(day, type.labelMedium, cell)
            val ink = if (i == now.week.lastIndex) colors.onSurface else colors.onSurfaceVariant
            place(name, ink, at.x - name.size.width / 2f, name.size.width.toFloat(), y + radius + 6.dp.toPx())
        }
    }

    private companion object {
        /** Android updates a widget every half hour. Later than this, something is in the way. */
        const val FRESH_MINUTES = 45
    }
}

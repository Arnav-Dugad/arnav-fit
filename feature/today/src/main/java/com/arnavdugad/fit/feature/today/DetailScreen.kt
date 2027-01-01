package com.arnavdugad.fit.feature.today

import android.text.format.DateFormat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arnavdugad.fit.core.data.Choices
import com.arnavdugad.fit.core.designsystem.Fact
import com.arnavdugad.fit.core.designsystem.FitIcons
import com.arnavdugad.fit.core.designsystem.MetricText
import com.arnavdugad.fit.core.designsystem.Page
import com.arnavdugad.fit.core.designsystem.Quiet
import com.arnavdugad.fit.core.designsystem.RibbonChart
import com.arnavdugad.fit.core.designsystem.RollingNumber
import com.arnavdugad.fit.core.designsystem.RoundButton
import com.arnavdugad.fit.core.designsystem.Segments
import com.arnavdugad.fit.core.designsystem.SolidCard
import com.arnavdugad.fit.core.designsystem.morph
import com.arnavdugad.fit.core.designsystem.usesMiles
import com.arnavdugad.fit.core.model.Bar
import com.arnavdugad.fit.core.model.Detail
import com.arnavdugad.fit.core.model.Metric
import com.arnavdugad.fit.core.model.Span
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.WeekFields
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun DetailScreen(metric: Metric, model: TodayModel, onBack: () -> Unit) {
    var span by rememberSaveable { mutableStateOf(Span.Week) }
    var day by rememberSaveable { mutableLongStateOf(LocalDate.now().toEpochDay()) }
    val choices by model.settings.choices.collectAsStateWithLifecycle(Choices())
    val state by model.state.collectAsStateWithLifecycle()
    val resources = LocalResources.current
    val text = remember(resources, choices.miles) { MetricText(resources, usesMiles(choices.miles)) }
    val weekStart = remember { WeekFields.of(Locale.getDefault()).firstDayOfWeek }
    val flow = remember(metric, span, day) {
        model.repository.detail(metric, span, LocalDate.ofEpochDay(day), weekStart)
    }
    // The last chart stays until the next one is there, so nothing blinks.
    var shown by remember { mutableStateOf<Detail?>(null) }
    flow.collectAsStateWithLifecycle(null).value?.let { shown = it }
    val behind = rememberHazeState()
    var goal by rememberSaveable { mutableStateOf(false) }
    Box(Modifier.fillMaxSize().morph("metric-${metric.id}", RectangleShape)) {
        Page(text.name(metric), Modifier.hazeSource(behind), onBack) {
            Segments(Span.entries.map { stringResource(it.title) }, span.ordinal, { span = Span.entries[it] })
            shown?.let { detail ->
                val reach = state?.today?.goal?.amount.takeIf { metric == Metric.Steps && detail.span != Span.Day }
                Chart(metric, detail, text, reach)
                Period(
                    detail,
                    earlier = { day = span.move(detail.start, -1).toEpochDay() },
                    later = { day = minOf(span.move(detail.start, 1), LocalDate.now()).toEpochDay() },
                )
                Facts(metric, detail, text)
            }
            if (metric == Metric.Steps) GoalCard(model, text) { goal = true }
        }
        if (metric == Metric.Steps) GoalSheet(goal, { goal = false }, model, text, behind)
    }
}

private val Span.title: Int
    get() = when (this) {
        Span.Day -> R.string.detail_day
        Span.Week -> R.string.detail_week
        Span.Month -> R.string.detail_month
        Span.Year -> R.string.detail_year
    }

private val Span.before: Int
    get() = when (this) {
        Span.Day -> R.string.detail_change_day
        Span.Week -> R.string.detail_change_week
        Span.Month -> R.string.detail_change_month
        Span.Year -> R.string.detail_change_year
    }

@Composable
private fun Chart(metric: Metric, detail: Detail, text: MetricText, goal: Double?) {
    var picked by remember(detail.span, detail.start) { mutableStateOf<Int?>(null) }
    val bar = picked?.let(detail.bars::getOrNull)
    // On the first day of a week there is no average yet, only today so far.
    val isToday = if (detail.span == Span.Day) detail.start == LocalDate.now() else detail.best?.date == LocalDate.now() && detail.total == detail.mean
    val value = if (bar != null) bar.value else if (detail.span == Span.Day) detail.total else detail.mean
    val amount = text.amount(metric, value ?: 0.0)
    val label = when {
        bar != null -> bar.title(detail.span)
        value == null || (detail.span == Span.Day && value == 0.0) -> stringResource(R.string.detail_none)
        isToday -> stringResource(R.string.detail_so_far)
        else -> stringResource(if (detail.span == Span.Day) R.string.detail_that_day else R.string.detail_mean)
    }
    Column(Modifier.padding(start = 4.dp).semantics(mergeDescendants = true) {}) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            RollingNumber(amount.number, Modifier.alignByBaseline(), color = MaterialTheme.colorScheme.onBackground)
            Quiet(amount.unit, Modifier.alignByBaseline())
        }
        Quiet(label)
    }
    val titles = detail.bars.map { it.title(detail.span) }
    val none = stringResource(R.string.detail_none)
    val point = stringResource(R.string.detail_point)
    Column {
        RibbonChart(
            detail.bars.map { it.value?.toFloat() }, picked, { picked = it },
            label = stringResource(R.string.detail_chart, text.name(metric), period(detail)),
            describe = { i -> point.format(titles[i], detail.bars[i].value?.let { text.amount(metric, it).toString() } ?: none) },
            modifier = Modifier.fillMaxWidth().height(200.dp),
            mark = goal?.toFloat(),
        )
        Below(detail)
    }
}

/** A few words under the chart, each centred below its own point. TalkBack hears them from the chart. */
@Composable
private fun Below(detail: Detail) {
    val marks = detail.bars.indices.filter { detail.span.marks(it) }
    val ink = MaterialTheme.colorScheme.onSurfaceVariant
    Layout(
        { marks.forEach { Text(detail.bars[it].short(detail.span), color = ink, style = MaterialTheme.typography.labelMedium, maxLines = 1) } },
        Modifier.fillMaxWidth().padding(top = 4.dp).clearAndSetSemantics {},
    ) { words, limits ->
        val placed = words.map { it.measure(Constraints()) }
        val inset = 14.dp.roundToPx()
        layout(limits.maxWidth, placed.maxOfOrNull { it.height } ?: 0) {
            var free = Int.MIN_VALUE
            placed.forEachIndexed { i, word ->
                val x = inset + (limits.maxWidth - inset * 2) * marks[i] / detail.bars.lastIndex - word.width / 2
                // With large text not every word fits. Leaving one out beats two on top of each other.
                if (x < free) return@forEachIndexed
                word.placeRelative(x.coerceIn(0, maxOf(0, limits.maxWidth - word.width)), 0)
                free = x + word.width + 6.dp.roundToPx()
            }
        }
    }
}

private fun Span.marks(i: Int) = when (this) {
    Span.Day -> i % 6 == 0
    Span.Week, Span.Year -> true
    Span.Month -> i % 7 == 0
}

private fun pattern(skeleton: String): DateTimeFormatter = DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(Locale.getDefault(), skeleton))

@Composable
private fun Bar.short(span: Span): String = when (span) {
    Span.Day -> clock((hour ?: 0) * 60)
    Span.Week -> date.dayOfWeek.getDisplayName(TextStyle.SHORT_STANDALONE, Locale.getDefault())
    Span.Month -> NumberFormat.getIntegerInstance().format(date.dayOfMonth)
    Span.Year -> date.month.getDisplayName(TextStyle.NARROW_STANDALONE, Locale.getDefault())
}

@Composable
private fun Bar.title(span: Span): String = when (span) {
    Span.Day -> (hour ?: 0).let { stringResource(R.string.detail_range, clock(it * 60), clock((it + 1) * 60 % (24 * 60))) }
    Span.Week, Span.Month -> pattern("EEEEdMMMM").format(date)
    Span.Year -> pattern("LLLLyyyy").format(date)
}

/** What part of the calendar is on screen, in the words people use for it. */
@Composable
private fun period(detail: Detail): String {
    val today = LocalDate.now()
    val start = detail.start
    return when (detail.span) {
        Span.Day -> when (start) {
            today -> stringResource(R.string.detail_today)
            today.minusDays(1) -> stringResource(R.string.detail_yesterday)
            else -> pattern("EEEdMMM").format(start)
        }
        Span.Week -> if (today < start.plusWeeks(1)) {
            stringResource(R.string.detail_this_week)
        } else {
            stringResource(R.string.detail_range, pattern("dMMM").format(start), pattern("dMMM").format(start.plusDays(6)))
        }
        Span.Month -> pattern("LLLLyyyy").format(start)
        Span.Year -> pattern("yyyy").format(start)
    }
}

@Composable
private fun Period(detail: Detail, earlier: () -> Unit, later: () -> Unit) = Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
    RoundButton(FitIcons.Earlier, stringResource(R.string.detail_earlier), earlier, enabled = detail.hasEarlier)
    Text(
        period(detail), Modifier.weight(1f), MaterialTheme.colorScheme.onBackground,
        style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center,
    )
    RoundButton(FitIcons.Later, stringResource(R.string.detail_later), later, enabled = detail.hasLater)
}

@Composable
private fun Facts(metric: Metric, detail: Detail, text: MetricText) {
    val best = detail.best
    val change = detail.change
    if (best == null && change == null) return
    SolidCard {
        if (detail.span != Span.Day) Fact(stringResource(R.string.detail_total), text.amount(metric, detail.total).toString())
        best?.let {
            val day = pattern("EEEdMMM").format(it.date)
            Fact(stringResource(R.string.detail_best), stringResource(R.string.detail_best_value, day, text.amount(metric, it.total).number))
        }
        change?.let { Fact(stringResource(detail.span.before), changeText(it)) }
    }
}

@Composable
private fun changeText(change: Double): String {
    val size = abs(change)
    if ((size * 100).roundToInt() == 0) return stringResource(R.string.detail_same)
    return stringResource(if (change > 0) R.string.detail_more else R.string.detail_less, NumberFormat.getPercentInstance().format(size))
}

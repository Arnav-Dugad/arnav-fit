package com.arnavdugad.fit.feature.today

import android.content.Context
import android.content.res.Resources
import android.text.format.DateFormat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.arnavdugad.fit.core.designsystem.MetricText
import com.arnavdugad.fit.core.designsystem.Racer
import com.arnavdugad.fit.core.designsystem.RibbonColors
import com.arnavdugad.fit.core.designsystem.RibbonKind
import com.arnavdugad.fit.core.model.Chase
import com.arnavdugad.fit.core.model.Metric
import com.arnavdugad.fit.core.model.PastSelf
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.ceil

/** Your other days each have their own Ribbon. If one of them is yours, [Spare] steps in. */
private val PastSelf.ribbon: RibbonKind
    get() = when (this) {
        PastSelf.Yesterday -> RibbonKind.Violet
        PastSelf.LastWeek -> RibbonKind.Sun
        PastSelf.Usual -> RibbonKind.Sky
        PastSelf.Best -> RibbonKind.Coral
    }
private val Spare = RibbonKind.Lagoon

/** You first, then [rivals]. */
internal fun racers(resources: Resources, rivals: List<PastSelf>, today: LocalDate, mine: RibbonColors, dark: Boolean): List<Racer> {
    val me = resources.getString(R.string.you)
    return listOf(Racer(me, mine, me)) + rivals.map { rival ->
        val colors = rival.ribbon.colors(dark).let { if (it == mine) Spare.colors(dark) else it }
        val name = when (rival) {
            PastSelf.Yesterday -> resources.getString(R.string.rival_yesterday)
            PastSelf.LastWeek -> resources.getString(R.string.rival_last_week, today.weekday())
            PastSelf.Usual -> resources.getString(R.string.rival_usual)
            PastSelf.Best -> resources.getString(R.string.rival_best)
        }
        Racer(name, colors)
    }
}

/** As it reads in the middle of a sentence. */
private fun rivalInText(resources: Resources, rival: PastSelf, today: LocalDate): String = when (rival) {
    PastSelf.Yesterday -> resources.getString(R.string.text_yesterday)
    PastSelf.LastWeek -> resources.getString(R.string.text_last_week, today.weekday())
    PastSelf.Usual -> resources.getString(R.string.text_usual)
    PastSelf.Best -> resources.getString(R.string.text_best)
}

/** The next one to catch, and what it takes. */
internal class Catching(val title: String, val hint: String)

internal fun catching(resources: Resources, chase: Chase, text: MetricText, today: LocalDate): Catching = when (chase) {
    is Chase.Behind -> {
        val gap = ceil(chase.gap).coerceAtLeast(1.0)
        val minutes = ceil(gap / STEPS_PER_MINUTE).toInt()
        Catching(
            resources.getString(R.string.catch_behind, text.amount(Metric.Steps, gap).toString(), rivalInText(resources, chase.rival, today)),
            resources.getQuantityString(R.plurals.catch_walk, minutes, minutes),
        )
    }
    is Chase.Leading -> Catching(
        resources.getString(R.string.catch_leading),
        resources.getString(R.string.catch_lead, text.amount(Metric.Steps, chase.lead).toString(), rivalInText(resources, chase.rival, today)),
    )
    Chase.Alone -> Catching(resources.getString(R.string.catch_alone), resources.getString(R.string.catch_alone_hint))
}

private const val STEPS_PER_MINUTE = 105

private fun LocalDate.weekday() = dayOfWeek.getDisplayName(TextStyle.FULL_STANDALONE, Locale.getDefault())

/** A minute of the day the way this phone writes times. */
@Composable
internal fun clock(minute: Int): String {
    val context = LocalContext.current
    return remember(context, minute) { clock(context, minute) }
}

internal fun clock(context: Context, minute: Int): String {
    val parts = if (DateFormat.is24HourFormat(context)) "Hm" else "hm"
    val format = DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(Locale.getDefault(), parts))
    return format.format(LocalTime.MIN.plusMinutes(minute.toLong().coerceIn(0, LAST_MINUTE)))
}

private const val LAST_MINUTE = 24 * 60 - 1L

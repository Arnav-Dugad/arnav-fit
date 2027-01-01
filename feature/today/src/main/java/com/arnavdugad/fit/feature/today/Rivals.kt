package com.arnavdugad.fit.feature.today

import android.text.format.DateFormat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.arnavdugad.fit.core.designsystem.LocalDark
import com.arnavdugad.fit.core.designsystem.LocalRibbon
import com.arnavdugad.fit.core.designsystem.Racer
import com.arnavdugad.fit.core.designsystem.RibbonKind
import com.arnavdugad.fit.core.model.PastSelf
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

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
@Composable
internal fun racers(rivals: List<PastSelf>, today: LocalDate): List<Racer> {
    val mine = LocalRibbon.current
    val dark = LocalDark.current
    val me = stringResource(R.string.you)
    return listOf(Racer(me, mine, me)) + rivals.map { rival ->
        val colors = rival.ribbon.colors(dark).let { if (it == mine) Spare.colors(dark) else it }
        val name = when (rival) {
            PastSelf.Yesterday -> stringResource(R.string.rival_yesterday)
            PastSelf.LastWeek -> stringResource(R.string.rival_last_week, today.weekday())
            PastSelf.Usual -> stringResource(R.string.rival_usual)
            PastSelf.Best -> stringResource(R.string.rival_best)
        }
        Racer(name, colors)
    }
}

/** As it reads in the middle of a sentence. */
@Composable
internal fun rivalInText(rival: PastSelf, today: LocalDate): String = when (rival) {
    PastSelf.Yesterday -> stringResource(R.string.text_yesterday)
    PastSelf.LastWeek -> stringResource(R.string.text_last_week, today.weekday())
    PastSelf.Usual -> stringResource(R.string.text_usual)
    PastSelf.Best -> stringResource(R.string.text_best)
}

private fun LocalDate.weekday() = dayOfWeek.getDisplayName(TextStyle.FULL_STANDALONE, Locale.getDefault())

/** A minute of the day the way this phone writes times. */
@Composable
internal fun clock(minute: Int): String {
    val context = LocalContext.current
    val format = remember(context) {
        val parts = if (DateFormat.is24HourFormat(context)) "Hm" else "hm"
        DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(Locale.getDefault(), parts))
    }
    return format.format(LocalTime.MIN.plusMinutes(minute.toLong().coerceIn(0, LAST_MINUTE)))
}

private const val LAST_MINUTE = 24 * 60 - 1L

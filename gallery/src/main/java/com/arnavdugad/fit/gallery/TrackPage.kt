package com.arnavdugad.fit.gallery

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.arnavdugad.fit.core.designsystem.LocalDark
import com.arnavdugad.fit.core.designsystem.LocalRibbon
import com.arnavdugad.fit.core.designsystem.Quiet
import com.arnavdugad.fit.core.designsystem.RaceTrack
import com.arnavdugad.fit.core.designsystem.Racer
import com.arnavdugad.fit.core.designsystem.RankList
import com.arnavdugad.fit.core.designsystem.RollingNumber
import com.arnavdugad.fit.core.designsystem.SoftButton
import com.arnavdugad.fit.core.designsystem.Standing
import com.arnavdugad.fit.core.designsystem.StringRefresh
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val STEPS_PER_MINUTE = 105
private const val REFRESH_MS = 1_600L

@Composable
fun TrackPage(demo: Demo, longNames: Boolean) {
    val scope = rememberCoroutineScope()
    val dark = LocalDark.current
    val mine = LocalRibbon.current
    val racers = remember(longNames, dark, mine) {
        List(demo.day.people) { Racer(demo.name(it, longNames), if (it == ME) mine else demo.ribbon(it).colors(dark)) }
    }
    val time by remember { derivedStateOf { demo.snap(demo.time.value) } }
    val order = demo.day.order(time)
    var refreshing by remember { mutableStateOf(false) }
    LaunchedEffect(refreshing) {
        if (refreshing) {
            delay(REFRESH_MS)
            refreshing = false
        }
    }
    StringRefresh(refreshing, { refreshing = true }) {
        GalleryPage("Today", "Six made-up people. Drag along the track, or pull the page down.", rememberScrollState()) {
            Row(Modifier.padding(start = 4.dp), Arrangement.spacedBy(10.dp)) {
                RollingNumber(demo.steps(ME, time).grouped(), Modifier.alignByBaseline())
                Quiet("steps at ${demo.clock(time)}", Modifier.alignByBaseline())
            }
            RaceTrack(
                demo.day, racers, ME, { demo.time.value },
                summary = "You are number ${order.indexOf(ME) + 1} of ${racers.size} at ${demo.clock(time)}.",
                onScrub = { to -> scope.launch { if (to == null) demo.toNow() else demo.time.snapTo(to) } },
                modifier = Modifier.fillMaxWidth().height(340.dp),
            )
            Text(catchLine(demo, order, time, longNames), Modifier.padding(horizontal = 4.dp), style = MaterialTheme.typography.titleMedium)
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp)) {
                SoftButton("Play the day", { scope.launch { demo.playDay() } }, Modifier.weight(1f))
                SoftButton("Next overtake", { scope.launch { demo.nextOvertake() } }, Modifier.weight(1f))
            }
            Column { RankList(order.map { Standing(it, racers[it], demo.steps(it, time).grouped(), it == ME) }) }
        }
    }
}

/** One line: who is next, and what it takes. */
private fun catchLine(demo: Demo, order: List<Int>, time: Float, longNames: Boolean): String {
    val at = order.indexOf(ME)
    val mine = demo.steps(ME, time)
    if (at == 0) return "You lead by ${(mine - demo.steps(order[1], time)).grouped()} steps."
    val gap = demo.steps(order[at - 1], time) - mine + 1
    val minutes = (gap + STEPS_PER_MINUTE - 1) / STEPS_PER_MINUTE
    return "${gap.grouped()} steps to pass ${demo.name(order[at - 1], longNames)}. That is a walk of about $minutes min."
}

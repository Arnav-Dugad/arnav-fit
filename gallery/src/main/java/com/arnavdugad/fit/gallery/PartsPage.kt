package com.arnavdugad.fit.gallery

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.arnavdugad.fit.core.designsystem.Avatar
import com.arnavdugad.fit.core.designsystem.Chip
import com.arnavdugad.fit.core.designsystem.EmptyState
import com.arnavdugad.fit.core.designsystem.Fact
import com.arnavdugad.fit.core.designsystem.FitIcons
import com.arnavdugad.fit.core.designsystem.LocalDark
import com.arnavdugad.fit.core.designsystem.MainButton
import com.arnavdugad.fit.core.designsystem.MetricCard
import com.arnavdugad.fit.core.designsystem.Notice
import com.arnavdugad.fit.core.designsystem.Quiet
import com.arnavdugad.fit.core.designsystem.RibbonKind
import com.arnavdugad.fit.core.designsystem.RoundButton
import com.arnavdugad.fit.core.designsystem.Segments
import com.arnavdugad.fit.core.designsystem.SoftButton
import com.arnavdugad.fit.core.designsystem.SolidCard
import com.arnavdugad.fit.core.designsystem.ToggleRow

@Composable
fun PartsPage(scroll: ScrollState, openSheet: () -> Unit) {
    GalleryPage("Parts", "What every screen is built from.", scroll) {
        Metrics()
        Buttons(openSheet)
        Choices()
        States(openSheet)
        People()
        Icons()
    }
}

@Composable
private fun Metrics() {
    var late by rememberSaveable { mutableStateOf(true) }
    Heading("Metrics")
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp)) {
        MetricCard("Distance", if (late) "6.4" else "2.1", "km", if (late) 0.78f else 0.26f, Modifier.weight(1f))
        MetricCard("Active", if (late) "47" else "12", "min", if (late) 0.62f else 0.16f, Modifier.weight(1f))
    }
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp)) {
        MetricCard("Sleep", "7:12", "", 0.9f, Modifier.weight(1f))
        MetricCard("Resting pulse", "55", "bpm", 0.5f, Modifier.weight(1f))
    }
    SoftButton(if (late) "Show this morning" else "Show this evening", { late = !late })
}

@Composable
private fun Buttons(openSheet: () -> Unit) {
    var liked by rememberSaveable { mutableStateOf(false) }
    Heading("Buttons")
    MainButton("Open the glass sheet", openSheet)
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp)) {
        SoftButton(if (liked) "Cheered" else "Cheer", { liked = !liked }, Modifier.weight(1f), FitIcons.Cheer)
        RoundButton(FitIcons.Heart, if (liked) "Remove cheer" else "Cheer", { liked = !liked }, filled = liked)
    }
}

@Composable
private fun Choices() {
    var span by rememberSaveable { mutableIntStateOf(1) }
    var alerts by rememberSaveable { mutableStateOf(true) }
    var quiet by rememberSaveable { mutableStateOf(false) }
    val sports = remember { listOf("Run" to FitIcons.Run, "Walk" to FitIcons.Steps, "Strength" to FitIcons.Strength, "Floors" to FitIcons.Floors) }
    var picked by rememberSaveable { mutableStateOf(listOf("Run")) }
    Heading("Choices")
    Segments(listOf("Day", "Week", "Month"), span, { span = it })
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        sports.forEach { (name, icon) -> Chip(name, name in picked, { picked = if (name in picked) picked - name else picked + name }, icon = icon) }
    }
    SolidCard {
        ToggleRow("Tell me when I am passed", alerts, { alerts = it })
        ToggleRow("Quiet at night", quiet, { quiet = it }, hint = "No messages from 22:00 to 7:00")
    }
}

@Composable
private fun States(openSheet: () -> Unit) {
    var waiting by rememberSaveable { mutableStateOf(true) }
    Heading("States")
    Notice(if (waiting) "You are offline. This is from 14:05." else "Up to date.", action = if (waiting) "Try again" else null, onAction = { waiting = false })
    if (!waiting) SoftButton("Go offline again", { waiting = true })
    SolidCard { EmptyState("No duels yet. The first one takes a friend and ten seconds.", "Find a friend", openSheet) }
}

@Composable
private fun People() {
    val dark = LocalDark.current
    Heading("People")
    SolidCard {
        listOf("Mia Berg" to RibbonKind.Sun, "Ōyama Keiko" to RibbonKind.Rose, "محمد علي" to RibbonKind.Lagoon, "Ana" to RibbonKind.Orchid).forEach { (name, ribbon) ->
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
                Avatar(name, ribbon.colors(dark))
                Text(name, color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.labelLarge)
            }
        }
        Fact("Friends since", "March")
    }
}

@Composable
private fun Icons() {
    val ink = MaterialTheme.colorScheme.onSurface
    Heading("Icons")
    Quiet("Plain, and filled for what is selected", Modifier.padding(start = 4.dp))
    SolidCard {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(18.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
            FitIcons.byName.forEach { (name, icon) ->
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(icon.line, name, tint = ink)
                    Icon(icon.filled, null, tint = ink)
                }
            }
        }
    }
}

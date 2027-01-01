package com.arnavdugad.fit.gallery

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.arnavdugad.fit.core.designsystem.FitIcons
import com.arnavdugad.fit.core.designsystem.FitMotion
import com.arnavdugad.fit.core.designsystem.Quiet
import com.arnavdugad.fit.core.designsystem.Ribbon
import com.arnavdugad.fit.core.designsystem.RibbonChart
import com.arnavdugad.fit.core.designsystem.RollingNumber
import com.arnavdugad.fit.core.designsystem.RoundButton
import com.arnavdugad.fit.core.designsystem.Segments
import com.arnavdugad.fit.core.designsystem.SoftButton
import com.arnavdugad.fit.core.designsystem.SolidCard
import com.arnavdugad.fit.core.designsystem.rememberHaptics
import kotlin.random.Random

private val StepDays = listOf(6_240f, 8_110f, 7_420f, 11_860f, 9_030f, 4_310f, 5_870f, 8_640f, 9_910f, 7_750f, 12_480f, 10_220f, 6_930f, 8_412f)
private val PulseDays = listOf(58f, 57f, 57f, 59f, 61f, 60f, 58f, 56f, 55f, 56f, 57f, 55f, 54f, 55f)

@Composable
fun MotionPage() {
    GalleryPage("Motion", "Everything here can be caught halfway.", rememberScrollState()) {
        Digits()
        Chart()
        Drawing()
        Touch()
        Springs()
    }
}

@Composable
private fun Digits() {
    var number by rememberSaveable { mutableIntStateOf(8_412) }
    Heading("Numbers")
    SolidCard {
        Quiet("Each digit rolls the way the number went")
        RollingNumber(number.grouped())
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), Arrangement.spacedBy(10.dp)) {
            RoundButton(FitIcons.Minus, "Less", { number = (number - 137).coerceAtLeast(0) })
            RoundButton(FitIcons.Plus, "More", { number += 137 })
            SoftButton("Any number", { number = Random.nextInt(20, 99_999) }, Modifier.weight(1f))
        }
    }
}

@Composable
private fun Chart() {
    var shown by rememberSaveable { mutableIntStateOf(0) }
    var day by remember(shown) { mutableStateOf<Int?>(null) }
    val values = if (shown == 0) StepDays else PulseDays
    val at = day ?: values.lastIndex
    val unit = if (shown == 0) "steps" else "beats a minute"
    fun name(index: Int) = when (val ago = values.lastIndex - index) {
        0 -> "today"
        1 -> "yesterday"
        else -> "$ago days ago"
    }
    Heading("Charts")
    SolidCard {
        Segments(listOf("Steps", "Resting pulse"), shown, { shown = it })
        Row(Modifier.padding(top = 10.dp), Arrangement.spacedBy(8.dp)) {
            RollingNumber(values[at].toInt().grouped(), Modifier.alignByBaseline())
            Quiet("$unit, ${name(at)}", Modifier.weight(1f).alignByBaseline())
        }
        RibbonChart(
            values, day, { day = it }, label = "The last 14 days",
            describe = { "${values[it].toInt().grouped()} $unit, ${name(it)}" }, modifier = Modifier.fillMaxWidth().height(190.dp),
        )
        Quiet("Drag sideways. You feel one tick for each day.")
    }
}

@Composable
private fun Drawing() {
    var run by remember { mutableIntStateOf(0) }
    val drawn = remember { Animatable(0f) }
    LaunchedEffect(run) {
        drawn.snapTo(0f)
        drawn.animateTo(1f, spring(dampingRatio = 1f, stiffness = 9f))
    }
    Heading("Loading")
    SolidCard {
        Quiet("Waiting is a Ribbon drawing itself")
        Ribbon({ drawn.value }, Modifier.fillMaxWidth().height(72.dp), alive = drawn.isRunning)
        SoftButton("Draw again", { run++ })
    }
}

@Composable
private fun Touch() {
    val haptics = rememberHaptics()
    Heading("Touch")
    SolidCard {
        Quiet("Four feelings, and each has one meaning")
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), Arrangement.spacedBy(10.dp)) {
            SoftButton("Tick", haptics::tick, Modifier.weight(1f))
            SoftButton("Settle", haptics::settle, Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp)) {
            SoftButton("Overtake", haptics::overtake, Modifier.weight(1f))
            SoftButton("Win", haptics::win, Modifier.weight(1f))
        }
    }
}

@Composable
private fun Springs() {
    var out by remember { mutableStateOf(false) }
    Heading("Springs")
    SolidCard {
        Spring("Snappy, for controls", out, FitMotion.snappy())
        Spring("Fluid, for screens", out, FitMotion.fluid())
        Spring("Playful, for wins", out, FitMotion.playful())
        SoftButton("Let go", { out = !out })
    }
}

@Composable
private fun Spring(name: String, out: Boolean, spec: FiniteAnimationSpec<Float>) {
    val at = remember { Animatable(0.12f) }
    LaunchedEffect(out) { at.animateTo(if (out) 0.86f else 0.12f, spec) }
    Text(name, color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.labelLarge)
    Ribbon({ at.value }, Modifier.fillMaxWidth().height(28.dp), thickness = 8.dp, waves = 1f)
}

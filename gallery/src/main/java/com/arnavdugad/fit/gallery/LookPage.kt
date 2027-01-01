package com.arnavdugad.fit.gallery

import androidx.activity.compose.LocalActivity
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.arnavdugad.fit.core.designsystem.LocalDark
import com.arnavdugad.fit.core.designsystem.LocalReduceMotion
import com.arnavdugad.fit.core.designsystem.LocalRibbon
import com.arnavdugad.fit.core.designsystem.Logo
import com.arnavdugad.fit.core.designsystem.MainButton
import com.arnavdugad.fit.core.designsystem.Mark
import com.arnavdugad.fit.core.designsystem.NumberStyle
import com.arnavdugad.fit.core.designsystem.Quiet
import com.arnavdugad.fit.core.designsystem.Ribbon
import com.arnavdugad.fit.core.designsystem.RibbonColors
import com.arnavdugad.fit.core.designsystem.RibbonKind
import com.arnavdugad.fit.core.designsystem.Segments
import com.arnavdugad.fit.core.designsystem.SoftButton
import com.arnavdugad.fit.core.designsystem.SolidCard
import com.arnavdugad.fit.core.designsystem.Squircle
import com.arnavdugad.fit.core.designsystem.ToggleRow

private val Ink = Color(0xFF0A0F16)
private val Mist = Color(0xFFF3F6FA)

@Composable
fun LookPage(look: Look, onLook: (Look) -> Unit, stage: Stage) {
    GalleryPage("Look", "Change these, then walk through the other pages.", rememberScrollState()) {
        Segments(listOf("Phone", "Dark", "Light"), look.theme, { onLook(look.copy(theme = it)) })
        Heading("Logo")
        Text("Three to choose from. Tap one to see it draw itself.", Modifier.padding(horizontal = 4.dp), style = MaterialTheme.typography.bodyLarge)
        Mark.entries.forEachIndexed { i, mark -> MarkCard(i + 1, mark, look.mark == mark) { onLook(look.copy(mark = mark)) } }
        MainButton("Play the opening with logo ${look.mark.ordinal + 1}", { stage.launching = true })
        Heading("Your Ribbon")
        Ribbons(look.ribbon) { onLook(look.copy(ribbon = it)) }
        SolidCard {
            ToggleRow("Wider colours", look.wide, { onLook(look.copy(wide = it)) }, hint = "Stronger Ribbons on screens that can show them")
            ToggleRow("Very long names", look.longNames, { onLook(look.copy(longNames = it)) }, hint = "To see whether lists hold together")
        }
        Quiet(
            if (LocalReduceMotion.current) "Android’s animations are off, so things fade and do not move."
            else "Turn on “Remove animations” in Android’s accessibility settings to see the calm version.",
            Modifier.padding(horizontal = 4.dp),
        )
        Heading("Type")
        Letters()
        Heading("Smoothness")
        Smoothness(stage)
    }
}

@Composable
private fun MarkCard(number: Int, mark: Mark, picked: Boolean, onPick: () -> Unit) {
    val (name, idea) = when (mark) {
        Mark.Fold -> "Fold" to "One Ribbon folded into an A."
        Mark.Course -> "Course" to "The track from Today, start to finish."
        Mark.Pass -> "Pass" to "A line that overtakes itself."
    }
    val colors = MaterialTheme.colorScheme
    val drawn = remember { Animatable(0f) }
    var run by remember { mutableIntStateOf(0) }
    LaunchedEffect(run) {
        drawn.snapTo(0f)
        drawn.animateTo(1f, spring(dampingRatio = 1f, stiffness = 28f))
    }
    Column(
        Modifier
            .fillMaxWidth()
            .clip(Squircle(32.dp))
            .background(colors.surfaceContainer)
            .then(if (picked) Modifier.border(2.dp, colors.onSurface, Squircle(32.dp)) else Modifier)
            .selectable(picked, role = Role.RadioButton) {
                run++
                onPick()
            }
            .padding(20.dp),
        Arrangement.spacedBy(14.dp),
    ) {
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(16.dp), Alignment.CenterVertically) {
            Logo(mark, colors.surfaceContainer, Modifier.size(132.dp)) { drawn.value }
            Column(Modifier.weight(1f), Arrangement.spacedBy(4.dp)) {
                Text("$number. $name", color = colors.onSurface, style = MaterialTheme.typography.titleLarge)
                Quiet(idea)
            }
        }
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
            AppIcon(mark, Ink, RibbonKind.Mint.colors(isDark = true), 60.dp)
            AppIcon(mark, Mist, RibbonKind.Mint.colors(isDark = false), 60.dp)
            // What Android draws when the person asked for themed icons: one colour only.
            AppIcon(mark, colors.surfaceContainerHigh, RibbonColors(colors.onSurface, colors.onSurface), 60.dp)
            AppIcon(mark, Ink, RibbonKind.Mint.colors(isDark = true), 28.dp)
        }
    }
}

/** As a launcher shows it: only the middle two thirds of an icon are sure to be visible. */
@Composable
private fun AppIcon(mark: Mark, ground: Color, colors: RibbonColors, size: Dp) {
    Box(Modifier.size(size).clip(Squircle(size * 0.32f)).background(ground), Alignment.Center) { Logo(mark, ground, Modifier.size(size * 0.98f), colors) }
}

@Composable
private fun Ribbons(picked: RibbonKind, onPick: (RibbonKind) -> Unit) {
    val dark = LocalDark.current
    val colors = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        RibbonKind.entries.chunked(3).forEach { row ->
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp)) {
                row.forEach { kind ->
                    Column(
                        Modifier
                            .weight(1f)
                            .clip(Squircle(22.dp))
                            .background(if (kind == picked) colors.surfaceContainerHigh else colors.surfaceContainer)
                            .selectable(kind == picked, role = Role.RadioButton) { onPick(kind) }
                            .padding(12.dp),
                        Arrangement.spacedBy(4.dp),
                    ) {
                        CompositionLocalProvider(LocalRibbon provides kind.colors(dark)) {
                            Ribbon({ 1f }, Modifier.fillMaxWidth().height(40.dp), waves = 1f)
                        }
                        Text(
                            kind.name, Modifier.fillMaxWidth(), if (kind == picked) colors.onSurface else colors.onSurfaceVariant,
                            style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Letters() {
    val ink = MaterialTheme.colorScheme.onSurface
    val type = MaterialTheme.typography
    SolidCard {
        Text("10,482", color = ink, style = NumberStyle)
        Text("You passed Mia", color = ink, style = type.headlineLarge)
        Text("Third place, 788 steps behind", color = ink, style = type.titleLarge)
        Text("Numbers are wide and heavy, so you can read them while you move. Labels stay quiet.", color = ink, style = type.bodyLarge)
        Quiet("Google Sans Flex, free for everyone to use")
    }
}

@Composable
private fun Smoothness(stage: Stage) {
    val activity = LocalActivity.current ?: return
    SolidCard {
        val result = stage.frames
        if (result.isEmpty()) {
            Text(
                "The gallery drives itself for about 20 seconds and counts every frame.",
                color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.bodyLarge,
            )
        } else {
            FrameFacts(result)
            CopyButton(result.report(activity))
        }
        SoftButton(if (result.isEmpty()) "Check smoothness" else "Check again", { stage.checking = true })
    }
}

/** The opening: the mark draws itself, then makes way. */
@Composable
fun Launch(mark: Mark, onEnd: () -> Unit) {
    val drawn = remember { Animatable(0f) }
    val leave = remember { Animatable(0f) }
    val ground = MaterialTheme.colorScheme.background
    LaunchedEffect(Unit) {
        drawn.animateTo(1f, spring(dampingRatio = 1f, stiffness = 42f))
        leave.animateTo(1f, spring(dampingRatio = 1f, stiffness = 260f))
        onEnd()
    }
    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = 1f - leave.value.coerceIn(0f, 1f) }
            .background(ground)
            .clickable(onClickLabel = "Skip", onClick = onEnd)
            .semantics { contentDescription = "Opening" },
        Alignment.Center,
    ) {
        Logo(
            mark, ground,
            Modifier.size(200.dp).aspectRatio(1f).graphicsLayer {
                scaleX = 1f + leave.value * 0.5f
                scaleY = scaleX
            },
        ) { drawn.value }
    }
}

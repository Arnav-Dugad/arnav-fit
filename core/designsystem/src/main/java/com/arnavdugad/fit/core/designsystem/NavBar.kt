package com.arnavdugad.fit.core.designsystem

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeState

data class Destination(val icon: FitIcon, val label: String)

/**
 * The floating glass bar. A small Ribbon sits under the chosen tab; on a change its front edge
 * leaves first and its tail catches up. [raised] is the one tab drawn as a button until you are on it.
 */
@Composable
fun GlassBar(
    destinations: List<Destination>,
    selected: Int,
    onSelect: (Int) -> Unit,
    behind: HazeState,
    modifier: Modifier = Modifier,
    raised: Int? = null,
) {
    val ribbon = LocalRibbon.current
    val before = remember { intArrayOf(selected, selected) }
    if (before[1] != selected) {
        before[0] = before[1]
        before[1] = selected
    }
    val right = before[1] >= before[0]
    val fast = spring<Float>(dampingRatio = 0.8f, stiffness = 620f)
    val late = spring<Float>(dampingRatio = 0.74f, stiffness = 230f)
    val start by animateFloatAsState(selected.toFloat(), if (right) late else fast, label = "start")
    val end by animateFloatAsState(selected + 1f, if (right) fast else late, label = "end")
    val path = remember { Path() }
    Row(
        modifier
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .widthIn(max = 460.dp)
            .fillMaxWidth()
            .height(72.dp)
            .glass(behind, CircleShape)
            .drawBehind {
                val cell = (size.width - 16.dp.toPx()) / destinations.size
                fun x(at: Float) = (8.dp.toPx() + cell * at).let { if (layoutDirection == LayoutDirection.Rtl) size.width - it else it }
                val inset = cell * 0.34f * if (layoutDirection == LayoutDirection.Rtl) -1 else 1
                val (a, b) = x(start) + inset to x(end) - inset
                val y = size.height - 13.dp.toPx()
                val rise = 3.dp.toPx()
                path.rewind()
                path.moveTo(a, y)
                path.cubicTo(a + (b - a) * 0.35f, y - rise * 2, a + (b - a) * 0.65f, y + rise * 2, b, y)
                val brush = Brush.linearGradient(listOf(ribbon.start, ribbon.end), Offset(a, y), Offset(b, y))
                drawPath(path, brush, style = Stroke(4.dp.toPx(), cap = StrokeCap.Round))
            }
            .padding(horizontal = 8.dp)
            .selectableGroup(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        destinations.forEachIndexed { i, destination ->
            Tab(destination, i == selected, i == raised, Modifier.weight(1f).fillMaxHeight()) { onSelect(i) }
        }
    }
}

@Composable
private fun Tab(destination: Destination, selected: Boolean, raised: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val ribbon = LocalRibbon.current
    val haptics = rememberHaptics()
    val pop by animateFloatAsState(if (selected) 1.08f else 1f, FitMotion.playful(), label = "pop")
    Box(
        modifier.clip(CircleShape).selectable(selected, remember { MutableInteractionSource() }, null, role = Role.Tab) {
            haptics.tick()
            onClick()
        },
        Alignment.Center,
    ) {
        // Once you are there, the screen has its own main button and this one steps back.
        if (raised && !selected) {
            Box(Modifier.size(52.dp).scale(pop).clip(CircleShape).background(Brush.linearGradient(listOf(ribbon.start, ribbon.end))), Alignment.Center) {
                Icon(destination.icon.filled, destination.label, Modifier.size(26.dp), onRibbon(LocalDark.current))
            }
        } else {
            Icon(
                if (selected) destination.icon.filled else destination.icon.line, destination.label,
                Modifier.padding(bottom = 8.dp).size(26.dp).scale(pop), if (selected) colors.onSurface else colors.onSurfaceVariant,
            )
        }
    }
}

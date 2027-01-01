package com.arnavdugad.fit.core.designsystem

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/** Gives under the finger and springs back. Shared by everything that can be pressed. */
@Composable
internal fun pressScale(touch: MutableInteractionSource): Float {
    val pressed by touch.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.95f else 1f, FitMotion.snappy(), label = "press")
    return scale
}

/** A second choice next to a [MainButton]. */
@Composable
fun SoftButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: FitIcon? = null) {
    val touch = remember { MutableInteractionSource() }
    val colors = MaterialTheme.colorScheme
    Row(
        modifier
            .scale(pressScale(touch))
            .clip(CircleShape)
            .background(colors.surfaceContainerHigh)
            .clickable(touch, null, role = Role.Button, onClick = onClick)
            .heightIn(min = 52.dp)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        Alignment.CenterVertically,
    ) {
        if (icon != null) Icon(icon.line, null, Modifier.size(20.dp), colors.onSurface)
        Text(text, color = colors.onSurface, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
    }
}

@Composable
fun RoundButton(icon: FitIcon, label: String, onClick: () -> Unit, modifier: Modifier = Modifier, filled: Boolean = false, enabled: Boolean = true) {
    val touch = remember { MutableInteractionSource() }
    val colors = MaterialTheme.colorScheme
    Box(
        modifier
            .size(52.dp)
            .scale(pressScale(touch))
            .clip(CircleShape)
            .background(colors.surfaceContainerHigh)
            .clickable(touch, null, enabled, role = Role.Button, onClick = onClick),
        Alignment.Center,
    ) { Icon(if (filled) icon.filled else icon.line, label, tint = if (enabled) colors.onSurface else colors.onSurfaceVariant.copy(alpha = 0.45f)) }
}

/** One choice out of a few. The thumb slides, and can be seen moving between options. */
@Composable
fun Segments(options: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val haptics = rememberHaptics()
    BoxWithConstraints(modifier.fillMaxWidth().clip(CircleShape).background(colors.surfaceContainerHigh).padding(4.dp)) {
        val cell = maxWidth / options.size
        val x by animateDpAsState(cell * selected, FitMotion.snappy(), label = "thumb")
        Box(Modifier.offset(x = x).width(cell).height(SEGMENT).clip(CircleShape).background(if (LocalDark.current) colors.outlineVariant else colors.surfaceContainer))
        Row(Modifier.selectableGroup()) {
            options.forEachIndexed { i, option ->
                Box(
                    Modifier
                        .width(cell)
                        .height(SEGMENT)
                        .clip(CircleShape)
                        .selectable(i == selected, remember { MutableInteractionSource() }, null, role = Role.RadioButton) {
                            haptics.tick()
                            onSelect(i)
                        },
                    Alignment.Center,
                ) {
                    Text(
                        option, color = if (i == selected) colors.onSurface else colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

private val SEGMENT = 48.dp

/** A setting that is on or off. The whole row can be tapped. */
@Composable
fun ToggleRow(title: String, on: Boolean, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier, hint: String? = null) {
    val colors = MaterialTheme.colorScheme
    val ribbon = LocalRibbon.current
    val haptics = rememberHaptics()
    val at by animateFloatAsState(if (on) 1f else 0f, FitMotion.snappy(), label = "toggle")
    Row(
        modifier
            .fillMaxWidth()
            .toggleable(on, remember { MutableInteractionSource() }, null, role = Role.Switch) {
                haptics.tick()
                onChange(it)
            }
            .heightIn(min = 56.dp)
            .padding(vertical = 4.dp),
        Arrangement.spacedBy(16.dp),
        Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = colors.onSurface, style = MaterialTheme.typography.labelLarge)
            if (hint != null) Quiet(hint)
        }
        Box(Modifier.size(56.dp, 32.dp).clip(CircleShape).background(colors.outlineVariant)) {
            Box(Modifier.fillMaxWidth().fillMaxHeight().alpha(at.coerceIn(0f, 1f)).background(Brush.horizontalGradient(listOf(ribbon.start, ribbon.end))))
            // Stretches while it travels, like the Ribbon in the bar.
            val stretch = (1f - kotlin.math.abs(at * 2f - 1f)).coerceIn(0f, 1f) * 8
            Box(
                Modifier
                    .offset(x = 4.dp + (24.dp * at) - (stretch / 2).dp)
                    .padding(vertical = 4.dp)
                    .size(24.dp + stretch.dp, 24.dp)
                    .clip(CircleShape)
                    .background(Color.White),
            )
        }
    }
}

@Composable
fun Chip(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, icon: FitIcon? = null) {
    val colors = MaterialTheme.colorScheme
    val touch = remember { MutableInteractionSource() }
    val haptics = rememberHaptics()
    val ink = if (selected) colors.onPrimary else colors.onSurface
    Row(
        modifier
            .heightIn(min = 48.dp)
            .scale(pressScale(touch))
            .padding(vertical = 4.dp)
            .clip(CircleShape)
            .background(if (selected) colors.primary else colors.surfaceContainerHigh)
            .selectable(selected, touch, null, role = Role.Checkbox) {
                haptics.tick()
                onClick()
            }
            .padding(horizontal = 16.dp, vertical = 9.dp),
        Arrangement.spacedBy(8.dp),
        Alignment.CenterVertically,
    ) {
        if (icon != null) Icon(if (selected) icon.filled else icon.line, null, Modifier.size(18.dp), ink)
        Text(text, color = ink, style = MaterialTheme.typography.labelLarge)
    }
}

/** A number of the day. [progress] is the share of the usual day, drawn as a thin Ribbon. */
@Composable
fun MetricCard(title: String, value: String, unit: String, progress: Float, modifier: Modifier = Modifier, note: String? = null, onClick: (() -> Unit)? = null) {
    val colors = MaterialTheme.colorScheme
    val shown by animateFloatAsState(progress, FitMotion.fluid(), label = "progress")
    SolidCard(modifier.semantics(mergeDescendants = true) {}, onClick) {
        Quiet(title)
        Row(verticalAlignment = Alignment.Bottom) {
            RollingNumber(value, Modifier.alignByBaseline(), MetricStyle, colors.onSurface)
            if (unit.isNotEmpty()) Text(unit, Modifier.alignByBaseline().padding(start = 4.dp), colors.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
        }
        Ribbon({ shown }, Modifier.padding(top = 6.dp).fillMaxWidth().height(22.dp), thickness = 6.dp, waves = 1f)
        if (note != null) Quiet(note)
    }
}

/** Nothing here yet: a small Ribbon scene, one sentence and one action. */
@Composable
fun EmptyState(text: String, action: String, onAction: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().padding(vertical = 12.dp), Arrangement.spacedBy(16.dp)) {
        Ribbon({ 1f }, Modifier.fillMaxWidth().height(88.dp), alive = true)
        Text(text, color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.titleMedium)
        SoftButton(action, onAction)
    }
}

/** A quiet line for offline, syncing and recoverable problems. */
@Composable
fun Notice(text: String, modifier: Modifier = Modifier, action: String? = null, onAction: () -> Unit = {}) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier.fillMaxWidth().clip(Squircle(20.dp)).background(colors.surfaceContainerHigh).heightIn(min = 52.dp).padding(start = 18.dp, end = 6.dp),
        Arrangement.spacedBy(12.dp),
        Alignment.CenterVertically,
    ) {
        Text(text, Modifier.weight(1f).padding(vertical = 12.dp), colors.onSurface, style = MaterialTheme.typography.bodyMedium)
        if (action != null) {
            Box(Modifier.clip(CircleShape).clickable(role = Role.Button, onClick = onAction).heightIn(min = 48.dp).padding(horizontal = 14.dp), Alignment.Center) {
                Text(action, color = colors.onSurface, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

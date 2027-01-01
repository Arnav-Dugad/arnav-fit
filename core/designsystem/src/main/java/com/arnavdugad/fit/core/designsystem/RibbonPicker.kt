package com.arnavdugad.fit.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

private const val PER_ROW = 3

/** The twelve Ribbons to choose from. */
@Composable
fun RibbonPicker(picked: RibbonKind, onPick: (RibbonKind) -> Unit, modifier: Modifier = Modifier) {
    val dark = LocalDark.current
    val colors = MaterialTheme.colorScheme
    val haptics = rememberHaptics()
    val names = stringArrayResource(R.array.ribbons)
    Column(modifier.selectableGroup(), Arrangement.spacedBy(10.dp)) {
        RibbonKind.entries.chunked(PER_ROW).forEach { row ->
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp)) {
                row.forEach { kind ->
                    Column(
                        Modifier
                            .weight(1f)
                            .clip(Squircle(22.dp))
                            .background(if (kind == picked) colors.surfaceContainerHigh else colors.surfaceContainer)
                            .selectable(kind == picked, role = Role.RadioButton) {
                                haptics.tick()
                                onPick(kind)
                            }
                            .padding(12.dp),
                        Arrangement.spacedBy(4.dp),
                    ) {
                        CompositionLocalProvider(LocalRibbon provides kind.colors(dark)) {
                            Ribbon({ 1f }, Modifier.fillMaxWidth().height(40.dp), waves = 1f)
                        }
                        Text(
                            names[kind.ordinal], Modifier.fillMaxWidth(), if (kind == picked) colors.onSurface else colors.onSurfaceVariant,
                            style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
    }
}

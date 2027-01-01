package com.arnavdugad.fit.feature.you

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.health.connect.client.HealthConnectClient
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.arnavdugad.fit.core.designsystem.BarSpace
import com.arnavdugad.fit.core.designsystem.CardShape
import com.arnavdugad.fit.core.designsystem.FitIcons
import com.arnavdugad.fit.core.designsystem.Page
import com.arnavdugad.fit.core.designsystem.Quiet
import com.arnavdugad.fit.core.designsystem.Ribbon
import com.arnavdugad.fit.core.designsystem.RibbonKind
import com.arnavdugad.fit.core.designsystem.RibbonPicker
import com.arnavdugad.fit.core.designsystem.Segments
import com.arnavdugad.fit.core.designsystem.SolidCard
import com.arnavdugad.fit.core.designsystem.Squircle
import com.arnavdugad.fit.core.designsystem.ToggleRow
import com.arnavdugad.fit.core.designsystem.morph
import com.arnavdugad.fit.core.designsystem.rememberHaptics
import com.arnavdugad.fit.core.designsystem.usesMiles
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import java.time.temporal.WeekFields
import java.util.Locale

/** [more] is what only the app knows about: its version, its privacy page. */
@Composable
fun YouScreen(model: YouModel, scroll: ScrollState, allow: () -> Unit, onRibbon: () -> Unit, more: @Composable ColumnScope.() -> Unit) {
    val choices = model.choices.collectAsStateWithLifecycle().value ?: return
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(owner) { owner.repeatOnLifecycle(Lifecycle.State.RESUMED) { model.look() } }
    val today = LocalDate.now()
    Page(stringResource(R.string.you), scroll = scroll, below = BarSpace) {
        SolidCard(Modifier.morph("ribbon", CardShape), onRibbon) {
            Ribbon({ 1f }, Modifier.fillMaxWidth().height(96.dp), alive = true)
            Text(stringResource(R.string.ribbon), color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.titleMedium)
            Quiet(stringResource(R.string.ribbon_hint))
        }
        SolidCard {
            Text(stringResource(R.string.rest), color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.titleMedium)
            Quiet(stringResource(if (choices.restDays.size == MOST_REST) R.string.rest_all else R.string.rest_hint))
            Week(choices.restDays, model::rest)
            ToggleRow(stringResource(R.string.off), today in choices.daysOff, model::dayOff, hint = stringResource(R.string.off_hint))
        }
        SolidCard {
            Text(stringResource(R.string.units), Modifier.padding(bottom = 6.dp), MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.titleMedium)
            val options = listOf(stringResource(R.string.units_km), stringResource(R.string.units_miles))
            Segments(options, if (usesMiles(choices.miles)) 1 else 0, { model.miles(it == 1) })
        }
        SolidCard {
            Health(model.access, allow)
            more()
        }
    }
}

@Composable
private fun Health(access: Access?, allow: () -> Unit) {
    val context = LocalContext.current
    val hint = when (access) {
        null -> ""
        Access.Allowed -> stringResource(R.string.health_on)
        Access.NotAllowed -> stringResource(R.string.health_off)
        Access.Missing -> stringResource(R.string.health_missing)
    }
    val open = {
        if (access == Access.Allowed) context.startActivity(HealthConnectClient.getHealthConnectManageDataIntent(context)) else allow()
    }
    LinkRow(stringResource(R.string.health), hint, if (access == null || access == Access.Missing) null else open)
}

/** One line of a card that leads somewhere. Without [onClick] it only says something. */
@Composable
fun LinkRow(title: String, hint: String? = null, onClick: (() -> Unit)?) {
    val press = if (onClick == null) Modifier else Modifier.clip(Squircle(14.dp)).clickable(role = Role.Button, onClick = onClick)
    Row(press.fillMaxWidth().heightIn(min = 56.dp).padding(vertical = 4.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.titleMedium)
            if (hint != null) Quiet(hint)
        }
        if (onClick != null) Icon(FitIcons.Forward, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private const val MOST_REST = 6

@Composable
private fun Week(rest: Set<DayOfWeek>, onChange: (Set<DayOfWeek>) -> Unit) {
    val locale = Locale.getDefault()
    val first = remember(locale) { WeekFields.of(locale).firstDayOfWeek }
    val colors = MaterialTheme.colorScheme
    val haptics = rememberHaptics()
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), Arrangement.spacedBy(4.dp)) {
        for (i in 0L..MOST_REST) {
            val day = first.plus(i)
            val on = day in rest
            val name = day.getDisplayName(TextStyle.FULL_STANDALONE, locale)
            Box(
                Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .clip(CircleShape)
                    .background(if (on) colors.onSurface else colors.surfaceContainerHigh)
                    .toggleable(on, enabled = on || rest.size < MOST_REST, role = Role.Checkbox) {
                        haptics.tick()
                        onChange(if (on) rest - day else rest + day)
                    }
                    .semantics { contentDescription = name },
                Alignment.Center,
            ) {
                val ink = if (on) colors.surfaceContainer else colors.onSurface
                Text(day.getDisplayName(TextStyle.NARROW_STANDALONE, locale), color = ink, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
fun RibbonScreen(model: YouModel, ribbon: RibbonKind, onBack: () -> Unit) {
    Box(Modifier.morph("ribbon", RectangleShape)) {
        Page(stringResource(R.string.ribbon), onBack = onBack) {
            Ribbon({ 1f }, Modifier.fillMaxWidth().height(170.dp), alive = true)
            RibbonPicker(ribbon, { model.ribbon(it.name) })
        }
    }
}

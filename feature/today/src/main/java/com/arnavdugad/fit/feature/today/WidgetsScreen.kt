package com.arnavdugad.fit.feature.today

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.PermissionController
import com.arnavdugad.fit.core.designsystem.LocalDark
import com.arnavdugad.fit.core.designsystem.Page
import com.arnavdugad.fit.core.designsystem.Quiet
import com.arnavdugad.fit.core.designsystem.SoftButton
import com.arnavdugad.fit.core.designsystem.SolidCard
import com.arnavdugad.fit.core.designsystem.Squircle
import com.arnavdugad.fit.core.health.DailyReader
import kotlinx.coroutines.launch

/** Shows each widget as it looks right now, and puts it on the home screen. */
@Composable
fun WidgetsScreen(model: TodayModel, onBack: () -> Unit) {
    val widgets = model.widgets
    LaunchedEffect(Unit) { widgets.offer() }
    Page(stringResource(R.string.widgets), onBack = onBack) {
        Widget.entries.forEach { Offer(widgets, it) }
        if (!widgets.canPin) Quiet(stringResource(R.string.widget_by_hand), Modifier.padding(horizontal = 4.dp))
        Background(model)
    }
}

@Composable
private fun Offer(widgets: Widgets, widget: Widget) = Column(Modifier.padding(top = 8.dp), Arrangement.spacedBy(12.dp)) {
    val dark = LocalDark.current
    val picture by produceState<ImageBitmap?>(null, widget, dark) { value = widgets.preview(widget, dark).asImageBitmap() }
    val ground = Modifier.fillMaxWidth().clip(Squircle(28.dp)).background(MaterialTheme.colorScheme.surfaceContainer)
    Box(ground.aspectRatio(widget.preview.width / widget.preview.height)) { picture?.let { Image(it, null, Modifier.fillMaxWidth()) } }
    Row(Modifier.padding(start = 4.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(widget.title), color = MaterialTheme.colorScheme.onBackground, style = MaterialTheme.typography.titleMedium)
            Quiet(stringResource(widget.hint))
        }
        if (widgets.canPin) SoftButton(stringResource(R.string.widget_add), { widgets.pin(widget) })
    }
}

/** Reading steps while the app is closed is its own permission, and only widgets need it. */
@Composable
private fun Background(model: TodayModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var allowed by remember { mutableStateOf<Boolean?>(null) }
    var refused by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { allowed = model.isAllowedInBackground() }
    val ask = rememberLauncherForActivityResult(PermissionController.createRequestPermissionResultContract()) { granted ->
        refused = DailyReader.BACKGROUND !in granted
        scope.launch { allowed = model.isAllowedInBackground() }
    }
    val now = allowed ?: return
    SolidCard(Modifier.padding(top = 8.dp)) {
        Text(stringResource(R.string.widget_fresh), color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.titleMedium)
        Quiet(stringResource(if (now) R.string.widget_fresh_on else R.string.widget_fresh_off))
        if (!now) {
            SoftButton(stringResource(R.string.today_allow), {
                if (refused) context.startActivity(HealthConnectClient.getHealthConnectManageDataIntent(context)) else ask.launch(setOf(DailyReader.BACKGROUND))
            }, Modifier.padding(top = 8.dp))
        }
    }
}

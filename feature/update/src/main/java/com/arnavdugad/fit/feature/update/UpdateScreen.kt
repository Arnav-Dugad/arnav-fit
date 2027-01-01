package com.arnavdugad.fit.feature.update

import android.Manifest
import android.content.Intent
import android.provider.Settings
import android.text.format.DateUtils
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.RequestPermission
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arnavdugad.fit.core.designsystem.FitIcons
import com.arnavdugad.fit.core.designsystem.MainButton
import com.arnavdugad.fit.core.designsystem.NumberStyle
import com.arnavdugad.fit.core.designsystem.Page
import com.arnavdugad.fit.core.designsystem.Quiet
import com.arnavdugad.fit.core.designsystem.Ribbon
import com.arnavdugad.fit.core.designsystem.SolidCard
import com.arnavdugad.fit.core.designsystem.Squircle

@Composable
fun UpdateScreen(updater: Updater, onBack: () -> Unit) {
    val state by updater.state.collectAsStateWithLifecycle()
    val mode by updater.mode.collectAsStateWithLifecycle(null)
    val checkedAt by updater.checkedAt.collectAsStateWithLifecycle(null)
    LifecycleResumeEffect(updater) {
        updater.onReturned()
        onPauseOrDispose {}
    }
    Page(stringResource(R.string.update_title), onBack = onBack) {
        Hero(state, updater.config.versionName, updater.isBusy, checkedAt)
        Action(state, updater)
        state.offer?.let { Notes(it) }
        mode?.let { ModePicker(it, updater::setMode) }
        Quiet(stringResource(R.string.update_safety), Modifier.padding(horizontal = 4.dp))
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Hero(state: UpdateState, installed: String, busy: Boolean, checkedAt: Long?) {
    val target = when (state) {
        is UpdateState.Downloading -> state.progress
        is UpdateState.Available, UpdateState.Idle, UpdateState.Checking -> 0f
        is UpdateState.Failed -> 0f
        else -> 1f
    }
    val progress = animateFloatAsState(target, MaterialTheme.motionScheme.slowSpatialSpec(), label = "ribbon")
    val haptics = LocalHapticFeedback.current
    LaunchedEffect(state is UpdateState.Ready) {
        if (state is UpdateState.Ready) haptics.performHapticFeedback(HapticFeedbackType.Confirm)
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = 4.dp), Arrangement.spacedBy(10.dp)) {
        val spatial = MaterialTheme.motionScheme.defaultSpatialSpec<androidx.compose.ui.unit.IntOffset>()
        AnimatedContent(
            state.offer?.versionName ?: installed,
            transitionSpec = {
                (slideInVertically(spatial) { it } + fadeIn() togetherWith slideOutVertically(spatial) { -it } + fadeOut())
                    .using(SizeTransform(clip = false))
            },
            label = "version",
        ) { Text(it, style = NumberStyle) }
        Ribbon({ progress.value }, Modifier.fillMaxWidth().height(72.dp), alive = state is UpdateState.Downloading || state == UpdateState.Checking)
        Text(
            statusText(state, busy),
            Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            color = if (state is UpdateState.Failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onBackground,
            // Equal-width digits only while they count up. They also widen spaces, which looks loose in a sentence.
            style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = if (state is UpdateState.Downloading) "tnum" else null),
        )
        if (checkedAt != null && state.offer == null) {
            val ago = DateUtils.getRelativeTimeSpanString(checkedAt, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS)
            Quiet(stringResource(R.string.update_last_checked, ago))
        }
    }
}

@Composable
private fun statusText(state: UpdateState, busy: Boolean): String = when (state) {
    UpdateState.Idle -> stringResource(R.string.update_status_idle)
    UpdateState.Checking -> stringResource(R.string.update_status_checking)
    UpdateState.Current -> stringResource(R.string.update_status_current)
    is UpdateState.Available -> stringResource(R.string.update_status_available, size(state.offer))
    is UpdateState.Downloading -> stringResource(R.string.update_status_downloading, (state.progress * 100).toInt())
    is UpdateState.Ready -> stringResource(
        when {
            busy -> R.string.update_status_recording
            state.installsItself -> R.string.update_status_waiting
            else -> R.string.update_status_ready
        },
    )
    is UpdateState.NeedsPermission -> stringResource(R.string.update_status_permission)
    is UpdateState.Installing -> stringResource(R.string.update_status_installing)
    is UpdateState.Failed -> stringResource(state.reason.message)
}

@Composable
private fun size(offer: UpdateManifest) = android.text.format.Formatter.formatShortFileSize(LocalContext.current, offer.apk.sizeBytes)

@Composable
private fun Action(state: UpdateState, updater: Updater) {
    val context = LocalContext.current
    // Asked here because this is when a notification helps: it is how you get back after the update.
    val install = rememberLauncherForActivityResult(RequestPermission()) { updater.install() }
    val busy = updater.isBusy
    when (state) {
        UpdateState.Idle, UpdateState.Current -> MainButton(stringResource(R.string.update_action_check), updater::check)
        is UpdateState.Available -> MainButton(stringResource(R.string.update_action_download), updater::download)
        is UpdateState.Ready -> MainButton(
            stringResource(R.string.update_action_install),
            { install.launch(Manifest.permission.POST_NOTIFICATIONS) },
            enabled = !busy,
        )
        is UpdateState.NeedsPermission -> MainButton(
            stringResource(R.string.update_action_allow),
            { context.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, "package:${context.packageName}".toUri())) },
        )
        is UpdateState.Failed -> MainButton(
            stringResource(if (state.reason == UpdateError.Cancelled) R.string.update_action_install else R.string.update_action_retry),
            when {
                state.reason == UpdateError.Cancelled -> updater::install
                state.offer != null -> updater::download
                else -> updater::check
            },
        )
        UpdateState.Checking, is UpdateState.Downloading, is UpdateState.Installing ->
            MainButton(stringResource(R.string.update_action_wait), {}, enabled = false)
    }
}

@Composable
private fun Notes(offer: UpdateManifest) {
    if (offer.notes.isEmpty()) return
    SolidCard {
        Text(
            stringResource(R.string.update_whats_new, offer.versionName),
            Modifier.padding(bottom = 4.dp).semantics { heading() },
            style = MaterialTheme.typography.titleMedium,
        )
        NoteLines(offer.notes)
    }
}

@Composable
private fun NoteLines(notes: List<String>) {
    // Follows the text size, so the dot stays level with the first line.
    val dotTop = with(LocalDensity.current) { MaterialTheme.typography.bodyLarge.lineHeight.toDp() / 2 } - 3.dp
    notes.forEach { note ->
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.padding(top = dotTop).size(6.dp).background(MaterialTheme.colorScheme.onSurfaceVariant, CircleShape))
            Text(note, style = MaterialTheme.typography.bodyLarge)
        }
    }
}

@Composable
private fun ModePicker(mode: UpdateMode, onPick: (UpdateMode) -> Unit) {
    Column(Modifier.selectableGroup(), Arrangement.spacedBy(4.dp)) {
        Text(
            stringResource(R.string.update_mode_title),
            Modifier.padding(start = 4.dp, top = 8.dp, bottom = 4.dp).semantics { heading() },
            style = MaterialTheme.typography.titleMedium,
        )
        ModeRow(R.string.update_mode_auto, R.string.update_mode_auto_text, mode == UpdateMode.Automatic) { onPick(UpdateMode.Automatic) }
        ModeRow(R.string.update_mode_ask, R.string.update_mode_ask_text, mode == UpdateMode.Ask) { onPick(UpdateMode.Ask) }
        ModeRow(R.string.update_mode_manual, R.string.update_mode_manual_text, mode == UpdateMode.Manual) { onPick(UpdateMode.Manual) }
        AnimatedVisibility(mode == UpdateMode.Automatic, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
            Quiet(stringResource(R.string.update_mode_first_note), Modifier.padding(start = 4.dp, top = 6.dp))
        }
    }
}

@Composable
private fun ModeRow(title: Int, text: Int, selected: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val shape = Squircle(24.dp)
    val haptics = LocalHapticFeedback.current
    Row(
        Modifier
            .fillMaxWidth()
            .background(colors.surfaceContainer, shape)
            .then(if (selected) Modifier.border(2.dp, colors.primary, shape) else Modifier)
            .selectable(selected, role = Role.RadioButton) {
                haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                onClick()
            }
            .heightIn(min = 72.dp)
            .padding(horizontal = 20.dp, vertical = 14.dp),
        Arrangement.spacedBy(12.dp),
        Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(title), color = colors.onSurface, style = MaterialTheme.typography.labelLarge)
            Quiet(stringResource(text))
        }
        Box(Modifier.size(24.dp)) { if (selected) Icon(FitIcons.Check.line, null, tint = colors.onSurface) }
    }
}

/** A slim card for the home screen. It takes no space at all when there is nothing to say. */
@Composable
fun UpdateBanner(updater: Updater, onOpen: () -> Unit) {
    val state by updater.state.collectAsStateWithLifecycle()
    val offer = state.offer
    AnimatedVisibility(offer != null, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
        if (offer != null) {
            SolidCard(onClick = onOpen) {
                val title = if (state is UpdateState.Ready) R.string.update_banner_ready else R.string.update_banner_available
                Text(stringResource(title, offer.versionName), style = MaterialTheme.typography.titleMedium)
                Quiet(stringResource(R.string.update_banner_hint))
            }
        }
    }
}

/** Shown once, the first time a new version opens. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WhatsNewSheet(updater: Updater) {
    val news by updater.whatsNew.collectAsStateWithLifecycle()
    val offer = news ?: return
    ModalBottomSheet(updater::dismissWhatsNew, shape = Squircle(40.dp), containerColor = MaterialTheme.colorScheme.surfaceContainer) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 24.dp).navigationBarsPadding().padding(bottom = 16.dp),
            Arrangement.spacedBy(14.dp),
        ) {
            Ribbon({ 1f }, Modifier.fillMaxWidth().height(64.dp), alive = true)
            Text(
                stringResource(R.string.update_whats_new, offer.versionName),
                Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleLarge,
            )
            NoteLines(offer.notes)
            MainButton(stringResource(R.string.update_done), updater::dismissWhatsNew, Modifier.padding(top = 8.dp))
        }
    }
}

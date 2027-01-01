package com.arnavdugad.fit

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import com.arnavdugad.fit.core.account.Account
import com.arnavdugad.fit.core.data.RouteRepository
import com.arnavdugad.fit.core.designsystem.FitIcons
import com.arnavdugad.fit.core.designsystem.Page
import com.arnavdugad.fit.core.designsystem.Quiet
import com.arnavdugad.fit.core.designsystem.SolidCard
import com.arnavdugad.fit.core.health.StepsReader
import com.arnavdugad.fit.core.location.Recorder
import com.arnavdugad.fit.feature.lab.GlassLab
import com.arnavdugad.fit.feature.lab.PushLab
import com.arnavdugad.fit.feature.lab.RecordingLab
import com.arnavdugad.fit.feature.lab.StepsLab
import kotlinx.serialization.Serializable
import com.arnavdugad.fit.feature.lab.R as LabR

@Serializable private data object Home : NavKey

@Serializable private data object Glass : NavKey

@Serializable private data object Steps : NavKey

@Serializable private data object Recording : NavKey

@Serializable private data object Push : NavKey

@Serializable private data object Update : NavKey

@Serializable private data object Privacy : NavKey

@Composable
fun FitNavigation(
    steps: StepsReader,
    recorder: Recorder,
    routes: RouteRepository,
    account: Account,
    updates: Updates,
    showPrivacy: Boolean,
    onPrivacyShown: () -> Unit,
) {
    val stack = rememberNavBackStack(Home)
    val back: () -> Unit = { if (stack.size > 1) stack.removeLastOrNull() }
    // Two quick taps must not open the same screen twice.
    val open: (NavKey) -> Unit = { if (stack.lastOrNull() != it) stack.add(it) }
    LaunchedEffect(showPrivacy) {
        if (showPrivacy) {
            open(Privacy)
            onPrivacyShown()
        }
    }
    NavDisplay(
        backStack = stack,
        onBack = back,
        entryProvider = entryProvider {
            entry<Home> { HomeScreen(updates, account.isAvailable, open) }
            entry<Glass> { GlassLab(back) }
            entry<Steps> { StepsLab(steps, back) }
            entry<Recording> { RecordingLab(recorder, routes, back) }
            entry<Push> { PushLab(account, back) }
            entry<Update> { updates.Screen(back) }
            entry<Privacy> { PrivacyScreen(updates.isSupported, account.isAvailable, back) }
        },
    )
    updates.WhatsNew()
}

@Composable
private fun HomeScreen(updates: Updates, canSignIn: Boolean, open: (NavKey) -> Unit) {
    Page(stringResource(R.string.app_name)) {
        Quiet(stringResource(R.string.home_intro), Modifier.padding(horizontal = 4.dp))
        updates.Banner { open(Update) }
        LabRow(LabR.string.lab_glass, LabR.string.lab_glass_hint) { open(Glass) }
        LabRow(LabR.string.lab_steps, LabR.string.lab_steps_hint) { open(Steps) }
        LabRow(LabR.string.lab_recording, LabR.string.lab_recording_hint) { open(Recording) }
        if (canSignIn) LabRow(LabR.string.lab_push, LabR.string.lab_push_hint) { open(Push) }
        Row(verticalAlignment = Alignment.CenterVertically) {
            val version = stringResource(R.string.home_version, BuildConfig.VERSION_NAME)
            if (updates.isSupported) QuietButton(version) { open(Update) } else Quiet(version, Modifier.padding(12.dp))
            QuietButton(stringResource(R.string.home_privacy)) { open(Privacy) }
        }
    }
}

@Composable
private fun QuietButton(text: String, onClick: () -> Unit) {
    TextButton(onClick) { Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelLarge) }
}

@Composable
private fun LabRow(title: Int, hint: Int, onClick: () -> Unit) {
    SolidCard(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(title), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            Icon(FitIcons.Forward, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Quiet(stringResource(hint))
    }
}

@Composable
private fun PrivacyScreen(updatesFromGithub: Boolean, canSignIn: Boolean, onBack: () -> Unit) {
    Page(stringResource(R.string.privacy_title), onBack = onBack) {
        val network = if (updatesFromGithub) R.string.privacy_network else R.string.privacy_network_play
        listOfNotNull(
            R.string.privacy_steps,
            R.string.privacy_location,
            network,
            R.string.privacy_account.takeIf { canSignIn },
            R.string.privacy_delete,
            R.string.privacy_delete_account.takeIf { canSignIn },
        ).forEach {
            Text(stringResource(it), Modifier.padding(horizontal = 4.dp), style = MaterialTheme.typography.bodyLarge)
        }
    }
}

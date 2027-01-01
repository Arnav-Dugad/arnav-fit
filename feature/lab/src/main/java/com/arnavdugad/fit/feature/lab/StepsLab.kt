package com.arnavdugad.fit.feature.lab

import android.os.RemoteException
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.PermissionController
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.arnavdugad.fit.core.designsystem.Fact
import com.arnavdugad.fit.core.designsystem.MainButton
import com.arnavdugad.fit.core.designsystem.NumberStyle
import com.arnavdugad.fit.core.designsystem.Page
import com.arnavdugad.fit.core.designsystem.Quiet
import com.arnavdugad.fit.core.designsystem.Ribbon
import com.arnavdugad.fit.core.designsystem.SolidCard
import com.arnavdugad.fit.core.health.StepsReader
import com.arnavdugad.fit.core.health.StepsToday
import java.io.IOException
import java.text.NumberFormat

private sealed interface StepsState {
    data object Loading : StepsState
    data object Missing : StepsState
    data object NotAllowed : StepsState
    data object Error : StepsState
    data class Loaded(val steps: StepsToday) : StepsState
}

@Composable
fun StepsLab(reader: StepsReader, onBack: () -> Unit) {
    var state by remember { mutableStateOf<StepsState>(StepsState.Loading) }
    var turn by remember { mutableIntStateOf(0) }
    var denied by rememberSaveable { mutableStateOf(false) }
    val ask = rememberLauncherForActivityResult(PermissionController.createRequestPermissionResultContract()) {
        denied = reader.permission !in it
        turn++
    }
    LifecycleResumeEffect(Unit) {
        turn++
        onPauseOrDispose {}
    }
    LaunchedEffect(turn) { state = load(reader) }
    Page(stringResource(R.string.lab_steps), onBack = onBack) {
        when (val now = state) {
            StepsState.Loading -> Ribbon({ 0f }, Modifier.fillMaxWidth().height(72.dp), alive = true)
            StepsState.Missing -> Quiet(stringResource(R.string.steps_missing))
            StepsState.Error -> {
                Quiet(stringResource(R.string.steps_error))
                MainButton(stringResource(R.string.steps_refresh), { turn++ })
            }
            StepsState.NotAllowed -> NotAllowed(denied) { ask.launch(setOf(reader.permission)) }
            is StepsState.Loaded -> Loaded(now.steps) { turn++ }
        }
    }
}

private suspend fun load(reader: StepsReader): StepsState = try {
    when {
        !reader.isAvailable -> StepsState.Missing
        !reader.isAllowed() -> StepsState.NotAllowed
        else -> StepsState.Loaded(reader.today())
    }
} catch (_: IOException) {
    StepsState.Error
} catch (_: RemoteException) {
    StepsState.Error
} catch (_: IllegalStateException) {
    StepsState.Error
} catch (_: SecurityException) {
    // Access was taken away between the check and the read.
    StepsState.NotAllowed
}

@Composable
private fun NotAllowed(denied: Boolean, onAllow: () -> Unit) {
    val context = LocalContext.current
    Text(stringResource(if (denied) R.string.steps_denied else R.string.steps_why), style = MaterialTheme.typography.bodyLarge)
    if (denied) {
        MainButton(stringResource(R.string.steps_open_settings), {
            context.startActivity(HealthConnectClient.getHealthConnectManageDataIntent(context))
        })
    } else {
        MainButton(stringResource(R.string.steps_allow), onAllow)
    }
}

@Composable
private fun Loaded(steps: StepsToday, onRefresh: () -> Unit) {
    val number = NumberFormat.getIntegerInstance()
    Column(Modifier.padding(horizontal = 4.dp).semantics(mergeDescendants = true) {}) {
        Text(number.format(steps.total), style = NumberStyle)
        Quiet(stringResource(R.string.steps_today))
    }
    SolidCard {
        steps.parts.forEach { Fact(it.app ?: stringResource(R.string.steps_phone), number.format(it.steps)) }
        Fact(stringResource(R.string.steps_read), stringResource(R.string.steps_ms, steps.readMs))
    }
    if (steps.parts.size > 1) Quiet(stringResource(R.string.steps_overlap))
    MainButton(stringResource(R.string.steps_refresh), onRefresh)
    CopyResult(
        buildString {
            append("steps total=${steps.total} read=${steps.readMs}ms")
            steps.parts.forEach { part ->
                append("\n${part.app ?: "phone"}=${part.steps} by hour: ")
                append(part.byHour.entries.joinToString(" ") { (hour, count) -> "$hour:$count" })
            }
        },
    )
}

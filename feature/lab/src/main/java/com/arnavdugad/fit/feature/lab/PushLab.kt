package com.arnavdugad.fit.feature.lab

import android.Manifest
import android.os.SystemClock
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.RequestPermission
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arnavdugad.fit.core.account.Account
import com.arnavdugad.fit.core.account.AccountError
import com.arnavdugad.fit.core.account.AccountException
import com.arnavdugad.fit.core.account.Person
import com.arnavdugad.fit.core.designsystem.Fact
import com.arnavdugad.fit.core.designsystem.MainButton
import com.arnavdugad.fit.core.designsystem.Page
import com.arnavdugad.fit.core.designsystem.Quiet
import com.arnavdugad.fit.core.designsystem.Ribbon
import com.arnavdugad.fit.core.designsystem.SolidCard
import kotlinx.coroutines.launch

@Composable
fun PushLab(account: Account, onBack: () -> Unit) {
    val person by account.person.collectAsStateWithLifecycle()
    val activity = LocalActivity.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var problem by rememberSaveable { mutableStateOf<AccountError?>(null) }
    fun run(block: suspend () -> Unit) {
        if (busy) return
        busy = true
        problem = null
        scope.launch {
            try {
                block()
            } catch (e: AccountException) {
                problem = e.error
            } finally {
                busy = false
            }
        }
    }
    Page(stringResource(R.string.lab_push), onBack = onBack) {
        val now = person
        if (now == null) {
            Text(stringResource(R.string.push_why), style = MaterialTheme.typography.bodyLarge)
            MainButton(stringResource(R.string.push_sign_in), { activity?.let { run { account.signIn(it) } } }, enabled = !busy)
        } else {
            SignedIn(account, now, busy, ::run)
        }
        if (busy) Ribbon({ 0f }, Modifier.fillMaxWidth().height(72.dp), alive = true)
        problem?.let { Quiet(stringResource(it.text), Modifier.semantics { liveRegion = LiveRegionMode.Polite }) }
    }
}

@Composable
private fun SignedIn(account: Account, person: Person, busy: Boolean, run: (suspend () -> Unit) -> Unit) {
    val lastPush by account.lastPush.collectAsStateWithLifecycle()
    var connected by remember { mutableStateOf(false) }
    var asked by remember { mutableStateOf<Long?>(null) }
    var accepted by remember { mutableStateOf<Int?>(null) }
    var sure by remember { mutableStateOf(false) }
    val connect: suspend () -> Unit = {
        account.connectPhone()
        connected = true
    }
    val send = {
        run {
            if (!connected) connect()
            accepted = null
            asked = SystemClock.elapsedRealtime()
            accepted = account.sendTestPush().sent
        }
    }
    val allow = rememberLauncherForActivityResult(RequestPermission()) { send() }
    LaunchedEffect(Unit) { run(connect) }

    val start = asked
    val arrived = lastPush?.takeIf { start != null && it >= start }?.let { it - (start ?: it) }
    SolidCard {
        Fact(stringResource(R.string.push_person), person.name ?: person.email ?: stringResource(R.string.push_no_name))
        Fact(stringResource(R.string.push_phone), stringResource(if (connected) R.string.push_connected else R.string.push_not_connected))
        accepted?.let { Fact(stringResource(R.string.push_accepted), it.toString()) }
        arrived?.let { Fact(stringResource(R.string.push_arrived), stringResource(R.string.push_ms, it)) }
    }
    MainButton(stringResource(R.string.push_send), { allow.launch(Manifest.permission.POST_NOTIFICATIONS) }, enabled = !busy)
    if (arrived != null) CopyResult("push accepted=$accepted arrived=${arrived}ms")
    Row {
        QuietAction(R.string.push_sign_out, busy) { run { account.signOut() } }
        // Deleting can't be undone, so it takes a second tap.
        QuietAction(if (sure) R.string.push_delete_sure else R.string.push_delete, busy) {
            if (sure) run { account.delete() }
            sure = !sure
        }
    }
}

@Composable
private fun QuietAction(text: Int, busy: Boolean, onClick: () -> Unit) = TextButton(onClick, enabled = !busy) {
    Text(stringResource(text), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelLarge)
}

private val AccountError.text
    get() = when (this) {
        AccountError.Offline -> R.string.push_offline
        AccountError.Server -> R.string.push_server
        AccountError.SlowDown -> R.string.push_slow_down
        AccountError.PushNotReady -> R.string.push_not_ready
        AccountError.NoGoogle -> R.string.push_no_google
        AccountError.SignInAgain -> R.string.push_again
    }

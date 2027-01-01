package com.arnavdugad.fit.feature.today

import android.os.SystemClock
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import androidx.health.connect.client.PermissionController
import com.arnavdugad.fit.core.health.DailyReader
import com.arnavdugad.fit.core.health.openHealthAccess

/** Nobody reads the question and answers it faster than this. */
private const val NOT_SHOWN_MS = 500L

/**
 * Asks for [permissions], by default every metric at once. After the second no, Android answers by
 * itself without showing anything. Then this opens the page where it can still be switched on.
 */
@Composable
fun rememberAllow(permissions: Set<String> = DailyReader.permissions, onDone: () -> Unit): () -> Unit {
    val context = LocalContext.current
    val askedAt = rememberSaveable { mutableLongStateOf(0L) }
    val ask = rememberLauncherForActivityResult(PermissionController.createRequestPermissionResultContract()) { granted ->
        val wasShown = SystemClock.elapsedRealtime() - askedAt.longValue > NOT_SHOWN_MS
        if (!wasShown && granted.none(permissions::contains)) context.openHealthAccess()
        onDone()
    }
    return {
        askedAt.longValue = SystemClock.elapsedRealtime()
        ask.launch(permissions)
    }
}

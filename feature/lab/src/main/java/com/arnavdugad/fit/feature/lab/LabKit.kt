package com.arnavdugad.fit.feature.lab

import android.content.ClipData
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.res.stringResource
import android.os.Build
import kotlinx.coroutines.launch

/** Results go into docs/SPIKES.md. They name the phone model and never a place. */
@Composable
internal fun CopyResult(text: String) {
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    var copied by remember(text) { mutableStateOf(false) }
    TextButton({
        val device = "${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE}"
        scope.launch {
            clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("result", "$device\n$text")))
            copied = true
        }
    }) {
        Text(
            stringResource(if (copied) R.string.lab_copied else R.string.lab_copy),
            color = MaterialTheme.colorScheme.onSurface,
            style = MaterialTheme.typography.labelLarge,
        )
    }
}

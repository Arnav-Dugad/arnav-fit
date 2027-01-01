package com.arnavdugad.fit

import androidx.compose.runtime.Composable
import javax.inject.Inject

/** Play updates the app, and its policy forbids apps that update themselves. Nothing happens here. */
@Suppress("UNUSED_PARAMETER")
class Updates @Inject constructor() {
    val isSupported = false

    fun onAppOpened() = Unit

    @Composable
    fun Banner(onOpen: () -> Unit) = Unit

    @Composable
    fun Screen(onBack: () -> Unit) = Unit

    @Composable
    fun WhatsNew() = Unit
}

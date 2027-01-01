package com.arnavdugad.fit

import androidx.compose.runtime.Composable
import com.arnavdugad.fit.core.location.Recorder
import com.arnavdugad.fit.feature.update.InstallGate
import com.arnavdugad.fit.feature.update.UpdateBanner
import com.arnavdugad.fit.feature.update.UpdateConfig
import com.arnavdugad.fit.feature.update.UpdateScreen
import com.arnavdugad.fit.feature.update.Updater
import com.arnavdugad.fit.feature.update.WhatsNewSheet
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Inject

/** GitHub builds update themselves. The play source set has a version that does nothing. */
class Updates @Inject constructor(private val updater: Updater) {
    val isSupported = true

    fun onAppOpened() = updater.onAppOpened()

    @Composable
    fun Banner(onOpen: () -> Unit) = UpdateBanner(updater, onOpen)

    @Composable
    fun Screen(onBack: () -> Unit) = UpdateScreen(updater, onBack)

    @Composable
    fun WhatsNew() = WhatsNewSheet(updater)
}

@Module
@InstallIn(SingletonComponent::class)
internal object UpdatesModule {
    @Provides
    fun config() = UpdateConfig(
        manifestUrl = BuildConfig.UPDATE_URL,
        versionCode = BuildConfig.VERSION_CODE.toLong(),
        versionName = BuildConfig.VERSION_NAME,
        allowPlainHttp = BuildConfig.DEBUG,
    )

    /** Installing closes the app, which would cut a recording in two. */
    @Provides
    fun gate(recorder: Recorder) = InstallGate { recorder.isRunning.value }
}

package com.arnavdugad.fit

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.arnavdugad.fit.core.account.Account
import com.arnavdugad.fit.core.data.RouteRepository
import com.arnavdugad.fit.core.designsystem.FitTheme
import com.arnavdugad.fit.core.health.StepsReader
import com.arnavdugad.fit.core.location.Recorder
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject lateinit var steps: StepsReader

    @Inject lateinit var recorder: Recorder

    @Inject lateinit var routes: RouteRepository

    @Inject lateinit var account: Account

    @Inject lateinit var updates: Updates

    private var showPrivacy by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        showPrivacy = savedInstanceState == null && intent.asksForPrivacy()
        if (savedInstanceState == null) updates.onAppOpened()
        setContent {
            FitTheme { FitNavigation(steps, recorder, routes, account, updates, showPrivacy) { showPrivacy = false } }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.asksForPrivacy()) showPrivacy = true
    }

    private fun Intent.asksForPrivacy() = action == Intent.ACTION_VIEW_PERMISSION_USAGE
}

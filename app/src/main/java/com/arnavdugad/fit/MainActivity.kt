package com.arnavdugad.fit

import android.animation.ValueAnimator
import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.splashscreen.SplashScreenViewProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.arnavdugad.fit.core.account.Account
import com.arnavdugad.fit.core.data.RouteRepository
import com.arnavdugad.fit.core.designsystem.FitTheme
import com.arnavdugad.fit.core.designsystem.LocalOpening
import com.arnavdugad.fit.core.designsystem.Opening
import com.arnavdugad.fit.core.designsystem.RibbonKind
import com.arnavdugad.fit.core.health.StepsReader
import com.arnavdugad.fit.core.location.Recorder
import com.arnavdugad.fit.feature.today.TodayModel
import com.arnavdugad.fit.feature.today.Widgets
import com.arnavdugad.fit.feature.you.YouModel
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject lateinit var steps: StepsReader

    @Inject lateinit var recorder: Recorder

    @Inject lateinit var routes: RouteRepository

    @Inject lateinit var account: Account

    @Inject lateinit var updates: Updates

    @Inject lateinit var widgets: Widgets

    private val today by viewModels<TodayModel>()
    private val you by viewModels<YouModel>()
    private val opening = Opening()
    private var showPrivacy by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        splash.setKeepOnScreenCondition { you.choices.value == null || !today.isLoaded }
        splash.setOnExitAnimationListener(::leave)
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        showPrivacy = savedInstanceState == null && intent.asksForPrivacy()
        if (savedInstanceState == null) updates.onAppOpened()
        lifecycleScope.launch { repeatOnLifecycle(Lifecycle.State.STARTED) { widgets.follow() } }
        setContent {
            val parts = remember { Parts(today, you, steps, recorder, routes, account, updates) }
            val choices by you.choices.collectAsStateWithLifecycle()
            val ribbon = RibbonKind.entries.firstOrNull { it.name == choices?.ribbon } ?: RibbonKind.Mint
            FitTheme(ribbon = ribbon) {
                CompositionLocalProvider(LocalOpening provides opening) {
                    choices?.let { FitShell(parts, it.welcomed, ribbon, showPrivacy) { showPrivacy = false } }
                    opening.Line()
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.asksForPrivacy()) showPrivacy = true
    }

    /** The app is drawn already. The logo finishes its line, at most half a second, and lies down on the track. */
    private fun leave(splash: SplashScreenViewProvider) {
        val moves = ValueAnimator.areAnimatorsEnabled()
        val left = splash.iconAnimationStartMillis + splash.iconAnimationDurationMillis - System.currentTimeMillis()
        val wait = if (splash.iconAnimationStartMillis > 0 && moves) left.coerceIn(0, splash.iconAnimationDurationMillis) else 0
        splash.view.postDelayed({
            // Android shows no logo when something other than the home screen opened the app.
            val isShown = splash.iconAnimationStartMillis > 0 && splash.iconView.width > 0
            if (moves && isShown && opening.canUnfold) unfold(splash) else splash.view.animate().alpha(0f).setDuration(FADE_MS).withEndAction(splash::remove).start()
        }, wait)
    }

    private fun unfold(splash: SplashScreenViewProvider) {
        val icon = splash.iconView
        val content = findViewById<View>(android.R.id.content)
        val (at, page) = IntArray(2) to IntArray(2)
        icon.getLocationOnScreen(at)
        content.getLocationOnScreen(page)
        // Android draws the logo bigger than the view that holds it, around the same middle.
        val cell = LOGO_DP * resources.displayMetrics.density / GRID
        val corner = Offset(
            at[0] - page[0] + icon.width / 2f + (resources.getFloat(R.dimen.opening_x) - GRID / 2) * cell,
            at[1] - page[1] + icon.height / 2f + (resources.getFloat(R.dimen.opening_y) - GRID / 2) * cell,
        )
        opening.unfold(corner, resources.getFloat(R.dimen.opening_scale) * cell, splash::remove)
    }

    private fun Intent.asksForPrivacy() = action == Intent.ACTION_VIEW_PERMISSION_USAGE

    private companion object {
        const val FADE_MS = 180L

        /** The size Android gives every opening logo without a background. */
        const val LOGO_DP = 288f

        /** The opening's drawing is 108 wide, like every Android icon. */
        const val GRID = 108f
    }
}

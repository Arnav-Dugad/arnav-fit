package com.arnavdugad.fit.feature.today

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.arnavdugad.fit.core.designsystem.Logo
import com.arnavdugad.fit.core.designsystem.MainButton
import com.arnavdugad.fit.core.designsystem.Quiet
import com.arnavdugad.fit.core.designsystem.Ribbon
import com.arnavdugad.fit.core.designsystem.RibbonKind
import com.arnavdugad.fit.core.designsystem.RibbonPicker
import com.arnavdugad.fit.core.designsystem.ScreenFade
import com.arnavdugad.fit.core.designsystem.SoftButton
import com.arnavdugad.fit.core.designsystem.StatusVeil

/** Two screens: pick a Ribbon, then decide about steps. Both answers lead to an app that works. */
@Composable
fun Welcome(model: TodayModel, ribbon: RibbonKind, onRibbon: (RibbonKind) -> Unit, onDone: () -> Unit) {
    var second by rememberSaveable { mutableStateOf(false) }
    BackHandler(second) { second = false }
    ScreenFade(second, Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) { steps ->
        if (steps) Steps(model, onDone) else Pick(ribbon, onRibbon) { second = true }
    }
}

@Composable
private fun Pick(ribbon: RibbonKind, onRibbon: (RibbonKind) -> Unit, onNext: () -> Unit) = Frame(
    { MainButton(stringResource(R.string.welcome_next), onNext) },
) {
    val drawn = remember { Animatable(0f) }
    LaunchedEffect(Unit) { drawn.animateTo(1f, spring(dampingRatio = 1f, stiffness = 40f)) }
    Logo(MaterialTheme.colorScheme.background, Modifier.offset(x = (-20).dp).size(112.dp)) { drawn.value }
    Title(stringResource(R.string.welcome_title))
    Quiet(stringResource(R.string.welcome_text))
    Spacer(Modifier.height(4.dp))
    RibbonPicker(ribbon, onRibbon)
}

@Composable
private fun Steps(model: TodayModel, onDone: () -> Unit) {
    val canCount = remember { model.hasHealthConnect }
    // Whatever the answer is, the welcome is over. Today explains the rest.
    val allow = rememberAllow {
        model.refresh()
        onDone()
    }
    Frame({
        if (canCount) {
            MainButton(stringResource(R.string.welcome_allow), allow)
            SoftButton(stringResource(R.string.welcome_later), onDone, Modifier.fillMaxWidth())
        } else {
            MainButton(stringResource(R.string.welcome_start), onDone)
        }
    }) {
        Ribbon({ 1f }, Modifier.padding(top = 64.dp).fillMaxWidth().height(150.dp), alive = true)
        Title(stringResource(R.string.welcome_steps))
        Quiet(stringResource(if (canCount) R.string.welcome_steps_text else R.string.welcome_missing))
    }
}

@Composable
private fun Title(text: String) =
    Text(text, Modifier.semantics { heading() }, MaterialTheme.colorScheme.onBackground, style = MaterialTheme.typography.headlineLarge)

/** The buttons stay in reach below, however long the text gets. */
@Composable
private fun Frame(buttons: @Composable ColumnScope.() -> Unit, content: @Composable ColumnScope.() -> Unit) = Box(Modifier.fillMaxSize(), Alignment.TopCenter) {
    Column(Modifier.widthIn(max = 560.dp).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))) {
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top))
                .padding(24.dp),
            Arrangement.spacedBy(12.dp, Alignment.Bottom),
            content = content,
        )
        Column(Modifier.padding(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 16.dp), Arrangement.spacedBy(8.dp), content = buttons)
    }
    StatusVeil()
}

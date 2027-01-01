package com.arnavdugad.fit.gallery

import android.content.pm.ActivityInfo
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.arnavdugad.fit.core.designsystem.Destination
import com.arnavdugad.fit.core.designsystem.FitIcons
import com.arnavdugad.fit.core.designsystem.FitTheme
import com.arnavdugad.fit.core.designsystem.GlassBar
import com.arnavdugad.fit.core.designsystem.GlassSheet
import com.arnavdugad.fit.core.designsystem.MainButton
import com.arnavdugad.fit.core.designsystem.Mark
import com.arnavdugad.fit.core.designsystem.Quiet
import com.arnavdugad.fit.core.designsystem.RibbonKind
import com.arnavdugad.fit.core.designsystem.ScreenFade
import com.arnavdugad.fit.core.designsystem.StartState
import com.arnavdugad.fit.core.designsystem.StatusVeil
import com.arnavdugad.fit.core.designsystem.rememberHaptics
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState

/** What the switches on the Look page change. */
data class Look(
    val theme: Int = 0,
    val ribbon: RibbonKind = RibbonKind.Mint,
    val wide: Boolean = false,
    val longNames: Boolean = false,
    val mark: Mark = Mark.Fold,
)

/** Things more than one page, or the frame check, needs to reach. */
@Stable
class Stage {
    val demo = Demo()
    val run = StartState()
    val parts = ScrollState(0)
    var tab by mutableIntStateOf(0)
    var sheet by mutableStateOf(false)
    var launching by mutableStateOf(false)
    var checking by mutableStateOf(false)
    var frames by mutableStateOf(emptyList<Measured>())
}

const val TRACK = 0
const val MOTION = 1
const val START = 2
const val PARTS = 3
const val LOOK = 4

private val Tabs = listOf(
    Destination(FitIcons.Today, "Track"), Destination(FitIcons.Bolt, "Motion"), Destination(FitIcons.Go, "Start"),
    Destination(FitIcons.Layers, "Parts"), Destination(FitIcons.Settings, "Look"),
)

class GalleryActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { Gallery() }
    }
}

@Composable
private fun Gallery() {
    var theme by rememberSaveable { mutableIntStateOf(0) }
    var ribbon by rememberSaveable { mutableStateOf(RibbonKind.Mint) }
    var wide by rememberSaveable { mutableStateOf(false) }
    var long by rememberSaveable { mutableStateOf(false) }
    var mark by rememberSaveable { mutableStateOf(Mark.Fold) }
    val look = Look(theme, ribbon, wide, long, mark)
    val dark = when (theme) {
        1 -> true
        2 -> false
        else -> isSystemInDarkTheme()
    }
    Window(dark, wide)
    FitTheme(dark, ribbon, wide) {
        Stage(look) {
            theme = it.theme
            ribbon = it.ribbon
            wide = it.wide
            long = it.longNames
            mark = it.mark
        }
    }
}

/** Bar icons that fit the chosen theme, and the wider colours if asked for. */
@Composable
private fun Window(dark: Boolean, wide: Boolean) {
    val activity = LocalActivity.current as? ComponentActivity ?: return
    LaunchedEffect(dark) {
        val style = if (dark) SystemBarStyle.dark(0) else SystemBarStyle.light(0, 0)
        activity.enableEdgeToEdge(style, style)
    }
    LaunchedEffect(wide) {
        activity.window.colorMode = if (wide) ActivityInfo.COLOR_MODE_WIDE_COLOR_GAMUT else ActivityInfo.COLOR_MODE_DEFAULT
    }
    DisposableEffect(activity) {
        val window = activity.window
        val modes = activity.display?.let { screen -> screen.supportedModes.filter { it.physicalWidth == screen.mode.physicalWidth } }
        window.attributes = window.attributes.apply { preferredDisplayModeId = modes?.maxByOrNull { it.refreshRate }?.modeId ?: 0 }
        onDispose { }
    }
}

@Composable
private fun Stage(look: Look, onLook: (Look) -> Unit) {
    val stage = remember { Stage() }
    val behind = rememberHazeState()
    // The Ribbons ease to their live places when the screen opens.
    LaunchedEffect(Unit) { stage.demo.toNow() }
    // Runs here because it walks through the pages, and a page's own work stops when it closes.
    val activity = LocalActivity.current
    val haptics = rememberHaptics()
    LaunchedEffect(stage.checking) {
        if (stage.checking && activity != null) stage.check(activity, haptics)
        stage.checking = false
    }
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onBackground) {
            ScreenFade(stage.tab, Modifier.fillMaxSize().hazeSource(behind)) { tab ->
                when (tab) {
                    TRACK -> TrackPage(stage.demo, look.longNames)
                    MOTION -> MotionPage()
                    START -> StartPage(stage.run)
                    PARTS -> PartsPage(stage.parts) { stage.sheet = true }
                    LOOK -> LookPage(look, onLook, stage)
                }
            }
            AnimatedVisibility(
                !stage.run.active, Modifier.align(Alignment.BottomCenter),
                enter = slideInVertically { it } + fadeIn(), exit = slideOutVertically { it } + fadeOut(),
            ) { GlassBar(Tabs, stage.tab, { stage.tab = it }, behind, raised = START) }
            GlassSheet(stage.sheet, { stage.sheet = false }, "Invite a friend", behind) {
                Text("Race someone this week", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
                Text(
                    "Throw this sheet down, catch it halfway, or use the back gesture. It keeps the speed of your finger.",
                    style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface,
                )
                MainButton("Done", { stage.sheet = false })
            }
            if (stage.launching) Launch(look.mark) { stage.launching = false }
        }
    }
}

/** A page with room for the floating bar under its last item. */
@Composable
fun GalleryPage(title: String, note: String, scroll: ScrollState, content: @Composable ColumnScope.() -> Unit) {
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background), Alignment.TopCenter) {
        Column(
            Modifier
                .verticalScroll(scroll)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .widthIn(max = 640.dp)
                .fillMaxWidth()
                .padding(start = 20.dp, end = 20.dp, top = 28.dp, bottom = 116.dp),
            Arrangement.spacedBy(16.dp),
        ) {
            Column(Modifier.padding(start = 4.dp), Arrangement.spacedBy(4.dp)) {
                Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineLarge)
                Quiet(note)
            }
            content()
        }
        StatusVeil()
    }
}

@Composable
fun Heading(text: String) = Text(
    text, Modifier.padding(start = 4.dp, top = 12.dp).semantics { heading() },
    MaterialTheme.colorScheme.onBackground, style = MaterialTheme.typography.titleLarge,
)

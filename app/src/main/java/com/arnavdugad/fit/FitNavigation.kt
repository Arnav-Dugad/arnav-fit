package com.arnavdugad.fit

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedContentTransitionScope.SlideDirection
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.LocalNavAnimatedContentScope
import androidx.navigation3.ui.NavDisplay
import com.arnavdugad.fit.core.account.Account
import com.arnavdugad.fit.core.data.RouteRepository
import com.arnavdugad.fit.core.designsystem.Destination
import com.arnavdugad.fit.core.designsystem.FitIcons
import com.arnavdugad.fit.core.designsystem.FitMotion
import com.arnavdugad.fit.core.designsystem.GlassBar
import com.arnavdugad.fit.core.designsystem.LocalMorph
import com.arnavdugad.fit.core.designsystem.LocalOpening
import com.arnavdugad.fit.core.designsystem.MorphScope
import com.arnavdugad.fit.core.designsystem.Page
import com.arnavdugad.fit.core.designsystem.Quiet
import com.arnavdugad.fit.core.designsystem.RibbonKind
import com.arnavdugad.fit.core.designsystem.ScreenFade
import com.arnavdugad.fit.core.designsystem.SolidCard
import com.arnavdugad.fit.core.health.StepsReader
import com.arnavdugad.fit.core.location.Recorder
import com.arnavdugad.fit.core.model.Metric
import com.arnavdugad.fit.feature.lab.GlassLab
import com.arnavdugad.fit.feature.lab.PushLab
import com.arnavdugad.fit.feature.lab.RecordingLab
import com.arnavdugad.fit.feature.lab.StepsLab
import com.arnavdugad.fit.feature.today.DetailScreen
import com.arnavdugad.fit.feature.today.TodayModel
import com.arnavdugad.fit.feature.today.TodayScreen
import com.arnavdugad.fit.feature.today.Welcome
import com.arnavdugad.fit.feature.today.WidgetsScreen
import com.arnavdugad.fit.feature.today.rememberAllow
import com.arnavdugad.fit.feature.you.LinkRow
import com.arnavdugad.fit.feature.you.RibbonScreen
import com.arnavdugad.fit.feature.you.YouModel
import com.arnavdugad.fit.feature.you.YouScreen
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import com.arnavdugad.fit.feature.lab.R as LabR

@Serializable private data object Today : NavKey

@Serializable private data class MetricDetail(val metric: String) : NavKey

@Serializable private data object You : NavKey

@Serializable private data object YourRibbon : NavKey

@Serializable private data object WidgetList : NavKey

@Serializable private data object Privacy : NavKey

@Serializable private data object Update : NavKey

@Serializable private data object Tests : NavKey

@Serializable private data object Glass : NavKey

@Serializable private data object Steps : NavKey

@Serializable private data object Recording : NavKey

@Serializable private data object Push : NavKey

/** What the screens are made of. */
class Parts(
    val today: TodayModel,
    val you: YouModel,
    val steps: StepsReader,
    val recorder: Recorder,
    val routes: RouteRepository,
    val account: Account,
    val updates: Updates,
)

@Composable
fun FitShell(parts: Parts, welcomed: Boolean, ribbon: RibbonKind, showPrivacy: Boolean, onPrivacyShown: () -> Unit) {
    val ground = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
    // Health Connect can ask for the privacy page before the welcome is done.
    ScreenFade(welcomed || showPrivacy, ground) { inside ->
        if (inside) {
            FitNavigation(parts, ribbon, showPrivacy, onPrivacyShown)
        } else {
            Welcome(parts.today, ribbon, { parts.you.ribbon(it.name) }, parts.you::welcomed)
        }
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun FitNavigation(parts: Parts, ribbon: RibbonKind, showPrivacy: Boolean, onPrivacyShown: () -> Unit) {
    val stack = rememberNavBackStack(Today)
    val back: () -> Unit = { if (stack.size > 1) stack.removeLastOrNull() }
    // Two quick taps must not open the same screen twice.
    val open: (NavKey) -> Unit = { if (stack.lastOrNull() != it) stack.add(it) }
    LaunchedEffect(showPrivacy) {
        if (showPrivacy) {
            open(Privacy)
            onPrivacyShown()
        }
    }
    val scope = rememberCoroutineScope()
    val (todayScroll, youScroll) = rememberScrollState() to rememberScrollState()
    val behind = rememberHazeState()
    val opening = LocalOpening.current
    val appearing = if (opening == null) Modifier else with(opening) { Modifier.appearing() }
    SharedTransitionLayout(Modifier.fillMaxSize().then(appearing)) {
        Box(Modifier.fillMaxSize()) {
            NavDisplay(
                backStack = stack,
                modifier = Modifier.fillMaxSize().hazeSource(behind),
                onBack = back,
                sharedTransitionScope = this@SharedTransitionLayout,
                transitionSpec = { forward() },
                popTransitionSpec = { backward() },
                predictivePopTransitionSpec = { backward() },
                entryProvider = entryProvider {
                    entry<Today>(metadata = calm) {
                        Morphing { TodayScreen(parts.today, todayScroll, { open(MetricDetail(it.id)) }) { parts.updates.Banner { open(Update) } } }
                    }
                    entry<MetricDetail>(metadata = calm) { Morphing { DetailScreen(Metric.of(it.metric) ?: Metric.Steps, parts.today, back) } }
                    entry<You>(metadata = calm) {
                        Morphing { YouScreen(parts.you, youScroll, rememberAllow(onDone = parts.today::refresh), { open(YourRibbon) }) { Links(parts, open) } }
                    }
                    entry<YourRibbon>(metadata = calm) { Morphing { RibbonScreen(parts.you, ribbon, back) } }
                    entry<WidgetList> { WidgetsScreen(parts.today, back) }
                    entry<Privacy> { PrivacyScreen(parts.updates.isSupported, parts.account.isAvailable, back) }
                    entry<Update> { parts.updates.Screen(back) }
                    entry<Tests> { TestsScreen(parts.account.isAvailable, open, back) }
                    entry<Glass> { GlassLab(back) }
                    entry<Steps> { StepsLab(parts.steps, back) }
                    entry<Recording> { RecordingLab(parts.recorder, parts.routes, back) }
                    entry<Push> { PushLab(parts.account, back) }
                },
            )
            val here = stack.lastOrNull()
            AnimatedVisibility(
                here == Today || here == You, Modifier.align(Alignment.BottomCenter),
                enter = slideInVertically(FitMotion.fluid()) { it } + fadeIn(), exit = slideOutVertically(FitMotion.fluid()) { it } + fadeOut(),
            ) {
                val tabs = listOf(Destination(FitIcons.Today, stringResource(R.string.tab_today)), Destination(FitIcons.You, stringResource(R.string.tab_you)))
                GlassBar(tabs, if (You in stack) 1 else 0, { tab ->
                    val on = if (tab == 0) Today else You
                    // A second tap on the tab you are on goes back to its top.
                    if (here == on) scope.launch { (if (tab == 0) todayScroll else youScroll).animateScrollTo(0) } else if (tab == 0) back() else open(You)
                }, behind)
            }
        }
    }
    parts.updates.WhatsNew()
}

/** Between the tabs, and where a card grows into its own screen: nothing may slide as well. */
private val calm = NavDisplay.transitionSpec { fades() } + NavDisplay.popTransitionSpec { fades() } + NavDisplay.predictivePopTransitionSpec { fades() }

private fun fades(): ContentTransform = fadeIn(FitMotion.slowEffectsSpec()) togetherWith fadeOut(FitMotion.slowEffectsSpec())

private fun AnimatedContentTransitionScope<*>.forward(): ContentTransform =
    (slideIntoContainer(SlideDirection.Start, FitMotion.fluid()) { it / 6 } + fadeIn(FitMotion.defaultEffectsSpec())) togetherWith
        (slideOutOfContainer(SlideDirection.Start, FitMotion.fluid()) { it / 10 } + fadeOut(FitMotion.defaultEffectsSpec()))

private fun AnimatedContentTransitionScope<*>.backward(): ContentTransform =
    (slideIntoContainer(SlideDirection.End, FitMotion.fluid()) { it / 10 } + fadeIn(FitMotion.defaultEffectsSpec())) togetherWith
        (slideOutOfContainer(SlideDirection.End, FitMotion.fluid()) { it / 6 } + fadeOut(FitMotion.defaultEffectsSpec()))

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun SharedTransitionScope.Morphing(content: @Composable () -> Unit) {
    val visible = LocalNavAnimatedContentScope.current
    CompositionLocalProvider(LocalMorph provides remember(this, visible) { MorphScope(this, visible) }, content)
}

@Composable
private fun Links(parts: Parts, open: (NavKey) -> Unit) {
    val updates = parts.updates
    LinkRow(stringResource(R.string.widgets), stringResource(R.string.widgets_hint)) { open(WidgetList) }
    LinkRow(stringResource(R.string.privacy), stringResource(R.string.privacy_hint)) { open(Privacy) }
    LinkRow(stringResource(R.string.tests), stringResource(R.string.tests_hint)) { open(Tests) }
    val version = stringResource(R.string.version, BuildConfig.VERSION_NAME)
    if (updates.isSupported) LinkRow(version) { open(Update) } else Quiet(version)
}

@Composable
private fun TestsScreen(canSignIn: Boolean, open: (NavKey) -> Unit, onBack: () -> Unit) {
    Page(stringResource(R.string.tests), onBack = onBack) {
        Quiet(stringResource(R.string.tests_intro), Modifier.padding(horizontal = 4.dp))
        SolidCard {
            LinkRow(stringResource(LabR.string.lab_glass), stringResource(LabR.string.lab_glass_hint)) { open(Glass) }
            LinkRow(stringResource(LabR.string.lab_steps), stringResource(LabR.string.lab_steps_hint)) { open(Steps) }
            LinkRow(stringResource(LabR.string.lab_recording), stringResource(LabR.string.lab_recording_hint)) { open(Recording) }
            if (canSignIn) LinkRow(stringResource(LabR.string.lab_push), stringResource(LabR.string.lab_push_hint)) { open(Push) }
        }
    }
}

@Composable
private fun PrivacyScreen(updatesFromGithub: Boolean, canSignIn: Boolean, onBack: () -> Unit) {
    Page(stringResource(R.string.privacy_title), onBack = onBack) {
        val network = if (updatesFromGithub) R.string.privacy_network else R.string.privacy_network_play
        listOfNotNull(
            R.string.privacy_steps,
            R.string.privacy_location,
            network,
            R.string.privacy_account.takeIf { canSignIn },
            R.string.privacy_delete,
            R.string.privacy_delete_account.takeIf { canSignIn },
        ).forEach {
            Text(stringResource(it), Modifier.padding(horizontal = 4.dp), style = MaterialTheme.typography.bodyLarge)
        }
    }
}

package com.arnavdugad.fit.feature.lab

import android.app.Activity
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.view.FrameMetrics
import android.view.Window
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.arnavdugad.fit.core.designsystem.BackButton
import com.arnavdugad.fit.core.designsystem.LocalRibbon
import com.arnavdugad.fit.core.designsystem.MainButton
import com.arnavdugad.fit.core.designsystem.Quiet
import com.arnavdugad.fit.core.designsystem.Squircle
import com.arnavdugad.fit.core.map.MapPoint
import com.arnavdugad.fit.core.map.RouteMap
import com.arnavdugad.fit.core.map.rememberRouteMapState
import com.arnavdugad.fit.core.model.FrameStats
import com.arnavdugad.fit.core.model.frameStats
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.HazeColorEffect
import dev.chrisbanes.haze.blur.hazeBlur
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.launch
import org.maplibre.compose.camera.CameraAnimation
import org.maplibre.compose.camera.CameraUpdate
import org.maplibre.compose.camera.CubicBezier
import org.maplibre.compose.map.MapState
import org.maplibre.spatialk.geojson.Position
import java.util.Locale
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.seconds

// A public landmark with dense streets, water and parks: a demanding map, and nobody's home.
private val Centre = MapPoint(51.5033, -0.1196)
private val Route = listOf(
    Centre, MapPoint(51.5010, -0.1188), MapPoint(51.5007, -0.1246), MapPoint(51.5052, -0.1228),
    MapPoint(51.5079, -0.1215), MapPoint(51.5104, -0.1170), MapPoint(51.5111, -0.1085), MapPoint(51.5080, -0.1072), MapPoint(51.5066, -0.1160),
)
private const val LEGS = 5
private val LegAnimation = CameraAnimation.Ease {
    duration = 2.seconds
    easing = CubicBezier.Linear
}

/** Below this the screen was held at 60 Hz, so the run says nothing about 120. */
private const val FAST_HZ = 90

private data class GlassResult(val stats: FrameStats, val fps: Double, val screenHz: Int, val topHz: Int, val powerSaving: Boolean)

/** Android keeps the screen at 60 Hz while nobody touches it, unless an app asks for more. */
@Composable
private fun FastestScreen(activity: Activity?) = DisposableEffect(activity) {
    val window = activity?.window
    val modes = activity?.display?.let { screen -> screen.supportedModes.filter { it.physicalWidth == screen.mode.physicalWidth } }
    val fastest = modes?.maxByOrNull { it.refreshRate }
    window?.attributes = window.attributes.apply { preferredDisplayModeId = fastest?.modeId ?: 0 }
    onDispose { window?.attributes = window.attributes.apply { preferredDisplayModeId = 0 } }
}

@Composable
fun GlassLab(onBack: () -> Unit) {
    var blur by rememberSaveable { mutableStateOf(true) }
    var result by remember(blur) { mutableStateOf<GlassResult?>(null) }
    var measuring by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val activity = LocalActivity.current
    FastestScreen(activity)
    val haze = rememberHazeState()
    val ribbon = LocalRibbon.current
    val map = rememberRouteMapState(Centre, Route, listOf(ribbon.start, ribbon.end), isSystemInDarkTheme())
    Box(Modifier.fillMaxSize()) {
        // The two modes use different Android views, so switching needs a fresh one.
        key(blur) { RouteMap(map, sampleable = blur, Modifier.fillMaxSize().hazeSource(haze), PaddingValues(bottom = 300.dp)) }
        BackButton(onBack, Modifier.statusBarsPadding().padding(start = 20.dp))
        val surface = MaterialTheme.colorScheme.surfaceContainer
        val glass = remember(surface) {
            HazeBlurStyle {
                blurRadius(28.dp)
                backgroundColor(surface)
                colorEffects(listOf(HazeColorEffect.tint(surface.copy(alpha = 0.62f))))
            }
        }
        val shape = Squircle(40.dp)
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(12.dp)
                .widthIn(max = 560.dp)
                .fillMaxWidth()
                .clip(shape)
                .then(if (blur) Modifier.hazeBlur(HazeInput.Sources(haze), glass) else Modifier.background(surface.copy(alpha = 0.9f)))
                .border(1.dp, Color.White.copy(alpha = 0.12f), shape)
                .padding(20.dp),
            Arrangement.spacedBy(14.dp),
        ) {
            GlassResultText(result, blur)
            ModeSwitch(blur, enabled = !measuring) { blur = it }
            MainButton(
                stringResource(if (measuring) R.string.glass_running else R.string.glass_run),
                {
                    if (activity != null) {
                        measuring = true
                        scope.launch {
                            try {
                                result = measure(activity, map)
                            } finally {
                                measuring = false
                            }
                        }
                    }
                },
                enabled = !measuring,
            )
        }
    }
}

@Composable
private fun GlassResultText(result: GlassResult?, blur: Boolean) {
    val color = MaterialTheme.colorScheme.onSurface
    if (result == null) {
        Text(stringResource(R.string.glass_intro), color = color, style = MaterialTheme.typography.bodyLarge)
        return
    }
    val stats = result.stats
    val fps = result.fps
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            stringResource(R.string.glass_result, fps, stats.missedShare * 100),
            color = color,
            style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
        )
        Quiet(stringResource(R.string.glass_detail, stats.p50Ms, stats.p95Ms, stats.p99Ms, stats.deadlineMs))
        if (result.screenHz < FAST_HZ) Quiet(stringResource(R.string.glass_slow_screen, result.screenHz))
        if (!blur) Quiet(stringResource(R.string.glass_tint_note))
        CopyResult(
            String.format(
                Locale.ROOT,
                "glass mode=%s fps=%.1f frames=%d late=%.2f%% p50=%.2f p95=%.2f p99=%.2f deadline=%.2f screen=%d/%dHz saver=%s",
                if (blur) "blur" else "tint", fps, stats.frames, stats.missedShare * 100, stats.p50Ms, stats.p95Ms, stats.p99Ms, stats.deadlineMs,
                result.screenHz, result.topHz, if (result.powerSaving) "on" else "off",
            ),
        )
    }
}

@Composable
private fun ModeSwitch(blur: Boolean, enabled: Boolean, onPick: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().selectableGroup(), Arrangement.spacedBy(8.dp)) {
        listOf(true to R.string.glass_blur, false to R.string.glass_tint).forEach { (value, label) ->
            val picked = value == blur
            val colors = MaterialTheme.colorScheme
            Box(
                Modifier
                    .weight(1f)
                    .clip(CircleShape)
                    .background(if (picked) colors.onSurface.copy(alpha = 0.14f) else Color.Transparent)
                    .selectable(picked, enabled, Role.RadioButton) { onPick(value) }
                    .heightIn(min = 48.dp)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                Alignment.Center,
            ) { Text(stringResource(label), color = colors.onSurface, style = MaterialTheme.typography.labelLarge) }
        }
    }
}

private suspend fun measure(activity: Activity, map: MapState): GlassResult? {
    val durations = ArrayList<Long>(4096)
    val deadlines = ArrayList<Long>(4096)
    val listener = Window.OnFrameMetricsAvailableListener { _, frame, _ ->
        durations += frame.getMetric(FrameMetrics.TOTAL_DURATION)
        deadlines += frame.getMetric(FrameMetrics.DEADLINE)
    }
    val screen = activity.display
    var screenHz = 0f
    val started = System.nanoTime()
    activity.window.addOnFrameMetricsAvailableListener(listener, Handler(Looper.getMainLooper()))
    try {
        for (leg in 1..LEGS) {
            val to = Route[leg % Route.size]
            map.animateCamera(
                CameraUpdate(Position(to.longitude, to.latitude), bearing = leg * 24.0),
                LegAnimation,
            )
            screenHz = maxOf(screenHz, screen.refreshRate)
        }
    } finally {
        activity.window.removeOnFrameMetricsAvailableListener(listener)
    }
    val seconds = (System.nanoTime() - started) / 1e9
    return frameStats(durations.toLongArray(), deadlines.toLongArray())?.let {
        GlassResult(
            it, it.frames / seconds, screenHz.roundToInt(), screen.supportedModes.maxOf { mode -> mode.refreshRate }.roundToInt(),
            activity.getSystemService(PowerManager::class.java).isPowerSaveMode,
        )
    }
}

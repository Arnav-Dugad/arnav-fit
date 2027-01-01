package com.arnavdugad.fit.gallery

import android.app.Activity
import android.content.ClipData
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.view.FrameMetrics
import android.view.Window
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import com.arnavdugad.fit.core.designsystem.Fact
import com.arnavdugad.fit.core.designsystem.Haptics
import com.arnavdugad.fit.core.designsystem.Quiet
import com.arnavdugad.fit.core.designsystem.SoftButton
import com.arnavdugad.fit.core.model.FrameStats
import com.arnavdugad.fit.core.model.frameStats
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.roundToInt

/** One part of the check. [fps] is null where the picture rests now and then, because resting draws no frames. */
class Measured(val name: String, val stats: FrameStats, val fps: Double?, val screenHz: Int)

@Composable
fun FrameFacts(result: List<Measured>) {
    result.forEach {
        val late = "%.1f%% late".format(it.stats.missedShare * 100)
        Fact(it.name, if (it.fps == null) late else "%.0f fps, %s".format(it.fps, late))
    }
    Quiet("The screen ran at ${result.maxOf { it.screenHz }} Hz.")
}

@Composable
fun CopyButton(text: String) {
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    var copied by remember(text) { mutableStateOf(false) }
    SoftButton(if (copied) "Copied" else "Copy result", {
        scope.launch {
            clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("result", text)))
            copied = true
        }
    })
}

fun List<Measured>.report(activity: Activity): String {
    val saver = if (activity.getSystemService(PowerManager::class.java).isPowerSaveMode) "on" else "off"
    val lines = map {
        String.format(
            Locale.ROOT, "look part=%s fps=%s frames=%d late=%.2f%% p50=%.2f p95=%.2f p99=%.2f deadline=%.2f screen=%dHz",
            it.name.lowercase(Locale.ROOT).replace(' ', '-'),
            it.fps?.let { fps -> "%.1f".format(Locale.ROOT, fps) } ?: "none", it.stats.frames, it.stats.missedShare * 100,
            it.stats.p50Ms, it.stats.p95Ms, it.stats.p99Ms, it.stats.deadlineMs, it.screenHz,
        )
    }
    return (listOf("${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE}, saver $saver") + lines).joinToString("\n")
}

/** Walks through the busiest moments and ends where it began, with the numbers. */
suspend fun Stage.check(activity: Activity, haptics: Haptics) {
    val result = mutableListOf<Measured>()
    suspend fun part(name: String, rests: Boolean = false, block: suspend () -> Unit) {
        delay(SETTLE_MS)
        measure(activity, name, rests, block)?.let(result::add)
    }
    try {
        tab = TRACK
        part("Race track") { demo.playDay() }
        tab = PARTS
        part("Scrolling") {
            repeat(2) {
                parts.animateScrollBy(SCROLL, tween(SCROLL_MS, easing = LinearEasing))
                parts.animateScrollBy(-SCROLL, tween(SCROLL_MS, easing = LinearEasing))
            }
        }
        tab = START
        delay(SETTLE_MS)
        part("Start", rests = true) { run.start(haptics, still = false) }
        part("Fold up", rests = true) { run.stop(still = false) }
    } finally {
        tab = LOOK
        frames = result
    }
}

private const val SETTLE_MS = 700L
private const val SCROLL = 2_600f
private const val SCROLL_MS = 1_400

private suspend fun measure(activity: Activity, name: String, rests: Boolean, block: suspend () -> Unit): Measured? {
    val durations = ArrayList<Long>(2048)
    val deadlines = ArrayList<Long>(2048)
    val listener = Window.OnFrameMetricsAvailableListener { _, frame, _ ->
        durations += frame.getMetric(FrameMetrics.TOTAL_DURATION)
        deadlines += frame.getMetric(FrameMetrics.DEADLINE)
    }
    activity.window.addOnFrameMetricsAvailableListener(listener, Handler(Looper.getMainLooper()))
    val started = System.nanoTime()
    try {
        block()
    } finally {
        activity.window.removeOnFrameMetricsAvailableListener(listener)
    }
    val seconds = (System.nanoTime() - started) / 1e9
    return frameStats(durations.toLongArray(), deadlines.toLongArray())
        ?.let { Measured(name, it, if (rests) null else it.frames / seconds, activity.display.refreshRate.roundToInt()) }
}

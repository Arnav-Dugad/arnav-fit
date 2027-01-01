package com.arnavdugad.fit.feature.lab

import android.Manifest.permission.ACCESS_COARSE_LOCATION
import android.Manifest.permission.ACCESS_FINE_LOCATION
import android.Manifest.permission.ACTIVITY_RECOGNITION
import android.Manifest.permission.POST_NOTIFICATIONS
import android.content.Intent
import android.provider.Settings
import android.text.format.DateUtils
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions
import androidx.activity.result.contract.ActivityResultContracts.StartIntentSenderForResult
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arnavdugad.fit.core.data.Recorded
import com.arnavdugad.fit.core.data.RouteRepository
import com.arnavdugad.fit.core.designsystem.Fact
import com.arnavdugad.fit.core.designsystem.MainButton
import com.arnavdugad.fit.core.designsystem.Page
import com.arnavdugad.fit.core.designsystem.Quiet
import com.arnavdugad.fit.core.designsystem.SolidCard
import com.arnavdugad.fit.core.location.Recorder
import com.arnavdugad.fit.core.location.RecordingSummary
import com.arnavdugad.fit.core.model.RecordingStats
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.util.Locale

@Composable
fun RecordingLab(recorder: Recorder, routes: RouteRepository, onBack: () -> Unit) {
    val context = LocalContext.current
    val running by recorder.isRunning.collectAsStateWithLifecycle()
    val latest by recorder.latest.collectAsStateWithLifecycle(null)
    var denied by remember { mutableStateOf(false) }
    val canResume by produceState(false, running, latest?.finished) { value = recorder.canResume() }
    val stats by produceState<RecordingStats?>(null, latest) { value = recorder.stats() }
    val scope = rememberCoroutineScope()
    var locationOff by remember { mutableStateOf(false) }
    val turnOn = rememberLauncherForActivityResult(StartIntentSenderForResult()) {
        // The sheet also offers better accuracy. Saying no to that is fine; saying no to location is not.
        locationOff = !recorder.isLocationOn
        if (!locationOff) recorder.start()
    }
    val ask = rememberLauncherForActivityResult(RequestMultiplePermissions()) {
        denied = it[ACCESS_FINE_LOCATION] != true
        if (!denied) {
            scope.launch {
                val sheet = recorder.missingSettings()
                if (sheet == null) recorder.start() else turnOn.launch(IntentSenderRequest.Builder(sheet).build())
            }
        }
    }
    LaunchedEffect(running) { if (running) denied = false }
    Page(stringResource(R.string.lab_recording), onBack = onBack) {
        Text(stringResource(if (denied) R.string.rec_denied else R.string.rec_why), style = MaterialTheme.typography.bodyLarge)
        when {
            denied -> MainButton(stringResource(R.string.rec_settings), {
                context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:${context.packageName}".toUri()))
                denied = false
            })
            running -> MainButton(stringResource(R.string.rec_stop), recorder::stop)
            else -> MainButton(
                stringResource(if (canResume) R.string.rec_resume else R.string.rec_start),
                { ask.launch(arrayOf(ACCESS_FINE_LOCATION, ACCESS_COARSE_LOCATION, ACTIVITY_RECOGNITION, POST_NOTIFICATIONS)) },
            )
        }
        if (locationOff && !running) Quiet(stringResource(R.string.rec_location_off))
        if (running && latest?.fixes == 0) Waiting(recorder)
        val summary = latest
        val measured = stats
        if (summary != null && measured != null) {
            val route by produceState<Recorded?>(null, summary.id, summary.finished) { value = if (summary.finished) routes.recorded(summary.id) else null }
            if (running) Live(routes)
            Result(summary, measured, route, recorder)
        }
    }
}

/** Says why no points are arriving, instead of leaving a silent zero. */
@Composable
private fun Waiting(recorder: Recorder) {
    val refusal by recorder.refusal.collectAsStateWithLifecycle()
    val on by produceState(true) {
        while (true) {
            value = recorder.isLocationOn
            delay(1_000)
        }
    }
    val code = refusal
    Quiet(
        when {
            !on -> stringResource(R.string.rec_location_off)
            code != null -> stringResource(R.string.rec_refused, code)
            else -> stringResource(R.string.rec_searching)
        },
    )
}

@Composable
private fun Live(routes: RouteRepository) {
    val live by remember { routes.live() }.collectAsStateWithLifecycle(null)
    live?.let { SolidCard { Fact(stringResource(R.string.rec_live), stringResource(R.string.rec_metres, it.now.distanceM)) } }
}

@Composable
private fun Result(summary: RecordingSummary, stats: RecordingStats, measured: Recorded?, recorder: Recorder) {
    val number = NumberFormat.getIntegerInstance()
    SolidCard {
        Fact(stringResource(R.string.rec_time), DateUtils.formatElapsedTime(stats.durationMs / 1000))
        Fact(stringResource(R.string.rec_warm_up), stringResource(R.string.rec_seconds, stats.warmUpMs / 1000.0))
        Fact(stringResource(R.string.rec_fixes), number.format(stats.fixCount))
        Fact(stringResource(R.string.rec_coverage), stringResource(R.string.rec_percent, stats.coverage * 100))
        Fact(stringResource(R.string.rec_gap), stringResource(R.string.rec_seconds, stats.longestGapMs / 1000.0))
        Fact(stringResource(R.string.rec_gap_off), stringResource(R.string.rec_seconds, stats.longestGapScreenOffMs / 1000.0))
        Fact(stringResource(R.string.rec_gaps), number.format(stats.gapsOver3s))
        Fact(stringResource(R.string.rec_accuracy), stringResource(R.string.rec_metres, stats.medianAccuracyM))
        recorder.satellites()?.let { Fact(stringResource(R.string.rec_satellites), number.format(it)) }
        Fact(stringResource(R.string.rec_distance), stringResource(R.string.rec_metres, stats.rawDistanceM))
        measured?.let {
            Fact(stringResource(R.string.rec_measured), stringResource(R.string.rec_metres, it.route.distanceM))
            Fact(stringResource(R.string.rec_climb), stringResource(R.string.rec_metres, it.climb.upM))
            it.steps?.let { steps -> Fact(stringResource(R.string.rec_steps), number.format(steps)) }
        }
        Fact(stringResource(R.string.rec_screen_off), DateUtils.formatElapsedTime(stats.screenOffMs / 1000))
        Fact(stringResource(R.string.rec_restarts), number.format(summary.restarts))
        summary.batteryUsedPercent?.let { Fact(stringResource(R.string.rec_battery), stringResource(R.string.rec_percent_whole, it)) }
    }
    if (summary.finished && measured != null) {
        CopyResult(
            String.format(
                Locale.ROOT,
                "recording seconds=%d warmUp=%.1fs fixes=%d coverage=%.1f%% longestGap=%.1fs screenOffGap=%.1fs gapsOver3s=%d " +
                    "accuracy=%.0fm screenOff=%ds restarts=%d battery=%d%% satellites=%s location=%s request=%s " +
                    "raw=%.0fm measured=%.0fm moving=%ds climb=%.0fm barometer=%s steps=%s",
                stats.durationMs / 1000, stats.warmUpMs / 1000.0, stats.fixCount, stats.coverage * 100, stats.longestGapMs / 1000.0,
                stats.longestGapScreenOffMs / 1000.0, stats.gapsOver3s,
                stats.medianAccuracyM, stats.screenOffMs / 1000, summary.restarts, summary.batteryUsedPercent ?: 0, recorder.satellites() ?: "none",
                if (recorder.isLocationOn) "on" else "off", recorder.refusal.value ?: "ok",
                stats.rawDistanceM, measured.route.distanceM, measured.route.movingMs / 1000, measured.climb.upM,
                if (measured.barometer) "yes" else "no", measured.steps ?: "none",
            ),
        )
    }
}

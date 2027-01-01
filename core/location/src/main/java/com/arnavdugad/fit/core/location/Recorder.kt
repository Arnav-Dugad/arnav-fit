package com.arnavdugad.fit.core.location

import android.content.Context
import android.content.Intent
import android.content.IntentSender
import android.location.LocationManager
import android.os.BatteryManager
import android.os.SystemClock
import android.provider.Settings
import com.arnavdugad.fit.core.database.RecordingDao
import com.arnavdugad.fit.core.database.RecordingEntity
import com.arnavdugad.fit.core.model.Fix
import com.arnavdugad.fit.core.model.RecordingStats
import com.arnavdugad.fit.core.model.recordingStats
import com.arnavdugad.fit.core.model.route.Sport
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.ResolvableApiException
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.LocationSettingsRequest
import com.google.android.gms.location.Priority
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

/** The newest recording, live while it runs. */
data class RecordingSummary(
    val id: Long,
    val finished: Boolean,
    val startedElapsedMs: Long,
    val fixes: Int,
    val restarts: Int,
    val batteryUsedPercent: Int?,
)

@Singleton
class Recorder @Inject constructor(
    @ApplicationContext private val context: Context,
    private val dao: RecordingDao,
) {
    internal val running = MutableStateFlow(false)

    /** True while the service is alive. An update must never install while this is true. */
    val isRunning: StateFlow<Boolean> = running

    internal val refused = MutableStateFlow<Int?>(null)

    /** Google's error code if it would not send locations to the current recording. */
    val refusal: StateFlow<Int?> = refused

    private val satelliteCounts = mutableListOf<Int>()

    /** Called about once a second while recording, on the recording thread. */
    @Synchronized
    internal fun saw(used: Int) {
        satelliteCounts += used
    }

    @Synchronized
    internal fun forgetSatellites() = satelliteCounts.clear()

    /**
     * The middle number of satellites used since recording started, or null if none was reported.
     * Below about four, the phone was indoors or guessing from Wi-Fi.
     */
    @Synchronized
    fun satellites(): Int? = satelliteCounts.sorted().getOrNull(satelliteCounts.size / 2)

    /** With this off, Android accepts a location request and then stays silent. */
    val isLocationOn: Boolean get() = context.getSystemService(LocationManager::class.java).isLocationEnabled

    /** Null when everything is on. Otherwise Android's own sheet that turns on what is missing. */
    suspend fun missingSettings(): IntentSender? = try {
        val needs = LocationSettingsRequest.Builder().addLocationRequest(locationRequest()).setAlwaysShow(true).build()
        LocationServices.getSettingsClient(context).checkLocationSettings(needs).await()
        null
    } catch (e: ResolvableApiException) {
        e.resolution.intentSender
    } catch (_: ApiException) {
        // Android has no sheet for this. Recording may still work, and the screen says so if it does not.
        null
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    val latest: Flow<RecordingSummary?> = dao.latest().flatMapLatest { recording ->
        if (recording == null) flowOf(null) else dao.fixCount(recording.id).map { recording.summary(it) }
    }

    /** Call only while the app is visible and location is allowed. Also resumes an open recording, which keeps its own [sport]. */
    fun start(sport: Sport = Sport.Walk) {
        context.startForegroundService(Intent(context, RecordingService::class.java).putExtra(RecordingService.SPORT, sport.id))
    }

    fun stop() {
        context.startService(Intent(context, RecordingService::class.java).setAction(RecordingService.STOP))
    }

    /** True when a recording was cut off and can carry on. */
    suspend fun canResume(): Boolean = !running.value && dao.open()?.bootCount == bootCount()

    suspend fun stats(): RecordingStats? {
        val recording = dao.newest() ?: return null
        val fixes = dao.fixes(recording.id)
        val end = recording.endedElapsedMs
            ?: if (recording.bootCount == bootCount()) SystemClock.elapsedRealtime() else fixes.lastOrNull()?.elapsedMs
            ?: recording.startedElapsedMs
        return recordingStats(
            recording.startedElapsedMs,
            end,
            fixes.map { Fix(it.elapsedMs, it.latitude, it.longitude, it.accuracyM, it.screenOff) },
        )
    }

    internal fun bootCount() = Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, 0)

    internal fun battery() =
        context.getSystemService(BatteryManager::class.java).getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
}

private const val FIX_INTERVAL_MS = 1_000L

internal fun locationRequest() = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, FIX_INTERVAL_MS)
    .setMinUpdateIntervalMillis(FIX_INTERVAL_MS)
    .setMaxUpdateDelayMillis(0)
    .setWaitForAccurateLocation(false)
    .build()

private fun RecordingEntity.summary(fixes: Int) = RecordingSummary(
    id = id,
    finished = endedElapsedMs != null,
    startedElapsedMs = startedElapsedMs,
    fixes = fixes,
    restarts = restarts,
    batteryUsedPercent = endBatteryPercent?.let { startBatteryPercent - it },
)

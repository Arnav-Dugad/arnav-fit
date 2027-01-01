package com.arnavdugad.fit.core.location

import android.content.Context
import android.content.Intent
import android.os.BatteryManager
import android.os.SystemClock
import android.provider.Settings
import com.arnavdugad.fit.core.database.RecordingDao
import com.arnavdugad.fit.core.database.RecordingEntity
import com.arnavdugad.fit.core.model.Fix
import com.arnavdugad.fit.core.model.RecordingStats
import com.arnavdugad.fit.core.model.recordingStats
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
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

    @OptIn(ExperimentalCoroutinesApi::class)
    val latest: Flow<RecordingSummary?> = dao.latest().flatMapLatest { recording ->
        if (recording == null) flowOf(null) else dao.fixCount(recording.id).map { recording.summary(it) }
    }

    /** Call only while the app is visible and location is allowed. Also resumes an open recording. */
    fun start() {
        context.startForegroundService(Intent(context, RecordingService::class.java))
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

private fun RecordingEntity.summary(fixes: Int) = RecordingSummary(
    id = id,
    finished = endedElapsedMs != null,
    startedElapsedMs = startedElapsedMs,
    fixes = fixes,
    restarts = restarts,
    batteryUsedPercent = endBatteryPercent?.let { startBatteryPercent - it },
)

package com.arnavdugad.fit.core.location

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.location.GnssStatus
import android.location.LocationManager
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.os.PowerManager
import android.os.SystemClock
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.arnavdugad.fit.core.database.FixEntity
import com.arnavdugad.fit.core.database.RecordingDao
import com.arnavdugad.fit.core.database.RecordingEntity
import com.arnavdugad.fit.core.database.SampleEntity
import com.arnavdugad.fit.core.model.route.Sport
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.CommonStatusCodes
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject

/**
 * Writes every location fix to the database the moment it arrives. Nothing is held in memory, so
 * the most a crash can lose is the second in which it happens.
 */
@AndroidEntryPoint
class RecordingService : Service() {
    @Inject internal lateinit var dao: RecordingDao

    @Inject internal lateinit var recorder: Recorder

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val order = Mutex()
    private val thread = HandlerThread("fixes").apply { start() }
    private val location by lazy { LocationServices.getFusedLocationProviderClient(this) }

    @Volatile private var recordingId = 0L
    private val power by lazy { getSystemService(PowerManager::class.java) }

    // Without this the S23+ let the processor sleep for seconds at a time once the screen was off.
    private val awake by lazy { power.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "ArnavFit:recording").apply { setReferenceCounted(false) } }
    private var awakeSince = 0L

    /** False once recording ends, so a last point still on its way cannot take the lock again. */
    @Volatile private var listening = false

    private val sensors by lazy {
        Sensors(this) { kind, elapsedMs, value ->
            val sample = SampleEntity(recordingId, kind, elapsedMs, value)
            scope.launch { dao.add(sample) }
        }
    }

    private val onSatellites = object : GnssStatus.Callback() {
        override fun onSatelliteStatusChanged(status: GnssStatus) {
            recorder.saw((0 until status.satelliteCount).count(status::usedInFix))
        }
    }

    /** Renewed while recording. If the service ever hangs, the lock lets go by itself. */
    private fun stayAwake() {
        if (!listening) return
        val now = SystemClock.elapsedRealtime()
        if (awake.isHeld && now - awakeSince < AWAKE_RENEW_MS) return
        awakeSince = now
        awake.acquire(AWAKE_MS)
    }

    private val onFixes = object : LocationCallback() {
        override fun onLocationResult(result: LocationResult) {
            stayAwake()
            val id = recordingId
            val screenOff = !power.isInteractive
            val fixes = result.locations.map {
                FixEntity(
                    recordingId = id,
                    elapsedMs = it.elapsedRealtimeNanos / 1_000_000,
                    latitude = it.latitude,
                    longitude = it.longitude,
                    accuracyM = it.accuracy,
                    altitudeM = if (it.hasAltitude()) it.altitude else null,
                    speedMps = if (it.hasSpeed()) it.speed else null,
                    mock = it.isMock,
                    screenOff = screenOff,
                )
            }
            scope.launch { dao.add(fixes) }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == STOP) {
            finish()
            return START_NOT_STICKY
        }
        // A null intent means the system brought us back after killing the process.
        if (!goForeground()) {
            stopSelf()
            return START_NOT_STICKY
        }
        recorder.running.value = true
        val sport = Sport.of(intent?.getStringExtra(SPORT))
        scope.launch { order.withLock { begin(sport) } }
        return START_STICKY
    }

    private fun goForeground(): Boolean = try {
        ServiceCompat.startForeground(this, NOTIFICATION, ongoing(), ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION)
        true
    } catch (e: SecurityException) {
        // Android does not let a location service restart itself from the background.
        Log.w(TAG, "Could not resume in the background", e)
        notifyInterrupted()
        false
    } catch (e: IllegalStateException) {
        Log.w(TAG, "Could not resume in the background", e)
        notifyInterrupted()
        false
    }

    private suspend fun begin(sport: Sport) {
        if (recordingId != 0L) return
        val open = dao.open()
        recordingId = if (open != null && open.bootCount == recorder.bootCount()) {
            dao.countRestart(open.id)
            open.id
        } else {
            // Left open by an earlier boot. Close it at its last fix, which is all we know for sure.
            recorder.forgetSatellites()
            open?.let { dao.finish(it.id, dao.lastFixAt(it.id) ?: it.startedElapsedMs, it.startBatteryPercent) }
            dao.start(
                RecordingEntity(
                    startedAtMs = System.currentTimeMillis(),
                    startedElapsedMs = SystemClock.elapsedRealtime(),
                    bootCount = recorder.bootCount(),
                    startBatteryPercent = recorder.battery(),
                    sport = sport.id,
                ),
            )
        }
        listen()
    }

    @SuppressLint("MissingPermission") // Checked on the line above the request.
    private fun listen() {
        if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) return finish()
        recorder.refused.value = null
        listening = true
        stayAwake()
        getSystemService(LocationManager::class.java).registerGnssStatusCallback(onSatellites, Handler(thread.looper))
        sensors.start(Handler(thread.looper))
        location.requestLocationUpdates(locationRequest(), onFixes, thread.looper).addOnFailureListener {
            Log.w(TAG, "No locations will arrive", it)
            recorder.refused.value = (it as? ApiException)?.statusCode ?: CommonStatusCodes.ERROR
        }
    }

    private fun finish() {
        quiet()
        val end = SystemClock.elapsedRealtime()
        scope.launch {
            order.withLock { dao.open()?.let { dao.finish(it.id, end, recorder.battery()) } }
            stopSelf()
        }
    }

    private fun quiet() {
        listening = false
        location.removeLocationUpdates(onFixes)
        sensors.stop()
        getSystemService(LocationManager::class.java).unregisterGnssStatusCallback(onSatellites)
        if (awake.isHeld) awake.release()
    }

    override fun onDestroy() {
        quiet()
        recorder.running.value = false
        thread.quitSafely()
        scope.cancel()
        super.onDestroy()
    }

    private fun openApp(): PendingIntent? = packageManager.getLaunchIntentForPackage(packageName)?.let {
        PendingIntent.getActivity(this, 0, it, PendingIntent.FLAG_IMMUTABLE)
    }

    private fun builder(): NotificationCompat.Builder {
        getSystemService(NotificationManager::class.java)
            .createNotificationChannel(NotificationChannel(CHANNEL, getString(R.string.recording_channel), NotificationManager.IMPORTANCE_LOW))
        return NotificationCompat.Builder(this, CHANNEL).setSmallIcon(R.drawable.ic_recording).setContentIntent(openApp())
    }

    private fun ongoing(): Notification {
        val stop = PendingIntent.getService(
            this, 0, Intent(this, RecordingService::class.java).setAction(STOP), PendingIntent.FLAG_IMMUTABLE,
        )
        return builder()
            .setContentTitle(getString(R.string.recording_title))
            .setContentText(getString(R.string.recording_text))
            .setOngoing(true)
            .setUsesChronometer(true)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .addAction(0, getString(R.string.recording_stop), stop)
            .build()
    }

    private fun notifyInterrupted() {
        val notification = builder()
            .setContentTitle(getString(R.string.recording_interrupted_title))
            .setContentText(getString(R.string.recording_interrupted_text))
            .setAutoCancel(true)
            .build()
        getSystemService(NotificationManager::class.java).notify(INTERRUPTED, notification)
    }

    internal companion object {
        const val STOP = "com.arnavdugad.fit.STOP_RECORDING"
        const val SPORT = "sport"
        private const val TAG = "Recording"
        private const val AWAKE_MS = 10 * 60_000L
        private const val AWAKE_RENEW_MS = 60_000L
        private const val CHANNEL = "recording"
        private const val NOTIFICATION = 1
        private const val INTERRUPTED = 2
    }
}

package com.arnavdugad.fit.core.location

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Handler
import com.arnavdugad.fit.core.database.SampleEntity

/**
 * Steps and air pressure while recording. Both are extras: a phone without them, or a person who
 * says no to counting steps, still gets a full recording.
 */
internal class Sensors(private val context: Context, private val save: (kind: String, elapsedMs: Long, value: Double) -> Unit) {
    private val manager = context.getSystemService(SensorManager::class.java)
    private var listeners = emptyList<Listener>()

    @Synchronized
    fun start(handler: Handler) {
        stop()
        listeners = buildList {
            if (context.checkSelfPermission(Manifest.permission.ACTIVITY_RECOGNITION) == PackageManager.PERMISSION_GRANTED) {
                add(Listener(Sensor.TYPE_STEP_COUNTER, SampleEntity.STEPS, STEPS_EVERY_MS))
            }
            add(Listener(Sensor.TYPE_PRESSURE, SampleEntity.PRESSURE, PRESSURE_EVERY_MS))
        }.filter { listener ->
            manager.getDefaultSensor(listener.type)?.let { manager.registerListener(listener, it, RATE_US, handler) } == true
        }
    }

    @Synchronized
    fun stop() {
        listeners.forEach(manager::unregisterListener)
        listeners = emptyList()
    }

    /** Sensors speak more often than a route needs, so most of what they say is let go. */
    private inner class Listener(val type: Int, private val kind: String, private val everyMs: Long) : SensorEventListener {
        private var last = Long.MIN_VALUE / 2

        override fun onSensorChanged(event: SensorEvent) {
            val now = event.timestamp / 1_000_000
            if (now - last < everyMs) return
            last = now
            save(kind, now, event.values[0].toDouble())
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
    }

    private companion object {
        const val RATE_US = 1_000_000
        const val STEPS_EVERY_MS = 2_000L
        const val PRESSURE_EVERY_MS = 5_000L
    }
}

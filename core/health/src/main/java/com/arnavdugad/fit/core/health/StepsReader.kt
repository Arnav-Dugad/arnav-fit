package com.arnavdugad.fit.core.health

import android.content.Context
import android.health.connect.DeviceDataSource
import android.health.connect.HealthConnectException
import android.health.connect.HealthConnectManager
import android.os.Build
import android.os.OutcomeReceiver
import android.os.ext.SdkExtensions
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.metadata.DataOrigin
import androidx.health.connect.client.request.AggregateGroupByDurationRequest
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.time.TimeRangeFilter
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.suspendCancellableCoroutine
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import kotlin.coroutines.resume

/** Today's steps. [total] is already free of double counting; the parts are for checking it. */
data class StepsToday(
    val total: Long,
    /** What each source counted alone. Sources overlap, so these can add up to more than [total]. */
    val parts: List<StepsPart>,
    val readMs: Long,
)

/** [app] is a package name, or null for this phone's own counter. */
data class StepsPart(val app: String?, val byHour: Map<Int, Long>) {
    val steps: Long get() = byHour.values.sum()
}

/** The phone's own counter before June 2026. It still holds the older days. */
private const val OLD_PHONE_SOURCE = "android"
private const val DEVICE_SOURCE_EXTENSION = 22

class StepsReader @Inject constructor(@ApplicationContext private val context: Context) {
    val permission: String = HealthPermission.getReadPermission(StepsRecord::class)

    val isAvailable: Boolean get() = HealthConnectClient.getSdkStatus(context) == HealthConnectClient.SDK_AVAILABLE

    private val client by lazy { HealthConnectClient.getOrCreate(context) }

    suspend fun isAllowed(): Boolean = permission in client.permissionController.getGrantedPermissions()

    suspend fun today(): StepsToday {
        val started = System.nanoTime()
        val range = TimeRangeFilter.between(LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant(), Instant.now())
        val all = client.aggregate(AggregateRequest(setOf(StepsRecord.COUNT_TOTAL), range))
        // Newer phone steps are filed under a name that is different for every app and device. Ask
        // for the name; never store or hard-code it.
        val phone = setOfNotNull(phoneSource(), OLD_PHONE_SOURCE)
        // Where sources overlap, Health Connect keeps only the one the person ranked highest, so one
        // source alone can be higher than the total. Each is read alone to make that visible.
        val parts = (all.dataOrigins.map { it.packageName } + phone).distinct().map { source ->
            StepsPart(source.takeIf { it !in phone }, byHour(source, range))
        }
        return StepsToday(
            total = all[StepsRecord.COUNT_TOTAL] ?: 0L,
            parts = parts.filter { it.steps > 0 },
            readMs = (System.nanoTime() - started) / 1_000_000,
        )
    }

    /** Hours show when two sources started to disagree. */
    private suspend fun byHour(source: String, range: TimeRangeFilter): Map<Int, Long> =
        client.aggregateGroupByDuration(
            AggregateGroupByDurationRequest(setOf(StepsRecord.COUNT_TOTAL), range, Duration.ofHours(1), setOf(DataOrigin(source))),
        ).groupingBy { it.startTime.atZone(ZoneId.systemDefault()).hour }
            .fold(0L) { sum, slice -> sum + (slice.result[StepsRecord.COUNT_TOTAL] ?: 0L) }
            .filterValues { it > 0 }

    private suspend fun phoneSource(): String? {
        if (SdkExtensions.getExtensionVersion(Build.VERSION_CODES.UPSIDE_DOWN_CAKE) < DEVICE_SOURCE_EXTENSION) return null
        val manager = context.getSystemService(HealthConnectManager::class.java) ?: return null
        return suspendCancellableCoroutine { waiting ->
            manager.getCurrentDeviceDataSource(
                context.mainExecutor,
                object : OutcomeReceiver<DeviceDataSource, HealthConnectException> {
                    override fun onResult(result: DeviceDataSource) = waiting.resume(result.deviceDataOrigin.packageName)
                    override fun onError(error: HealthConnectException) = waiting.resume(null)
                },
            )
        }
    }
}

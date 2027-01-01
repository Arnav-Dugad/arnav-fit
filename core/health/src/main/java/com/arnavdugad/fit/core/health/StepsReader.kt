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
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.time.TimeRangeFilter
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.suspendCancellableCoroutine
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import kotlin.coroutines.resume

/** Today's steps. [total] is already free of double counting; the parts are for checking it. */
data class StepsToday(
    val total: Long,
    /** Counted by this phone, or null when the system cannot tell us which source that is. */
    val fromThisPhone: Long?,
    val sources: Int,
    val readMs: Long,
)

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
        // Steps from before June 2026 are filed under "android", newer ones under a name that is
        // different for every app and device. Ask for the name; never store or hard-code it.
        val phone = phoneSource()?.let { source ->
            client.aggregate(
                AggregateRequest(setOf(StepsRecord.COUNT_TOTAL), range, setOf(DataOrigin("android"), DataOrigin(source))),
            )[StepsRecord.COUNT_TOTAL] ?: 0L
        }
        return StepsToday(
            total = all[StepsRecord.COUNT_TOTAL] ?: 0L,
            fromThisPhone = phone,
            sources = all.dataOrigins.size,
            readMs = (System.nanoTime() - started) / 1_000_000,
        )
    }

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

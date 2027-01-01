package com.arnavdugad.fit.core.health

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.metadata.DataOrigin
import androidx.health.connect.client.request.AggregateGroupByDurationRequest
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.time.TimeRangeFilter
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject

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

class StepsReader @Inject constructor(@ApplicationContext private val context: Context, private val thisPhone: PhoneSource) {
    val permission: String = HealthPermission.getReadPermission(StepsRecord::class)

    val isAvailable: Boolean get() = HealthConnectClient.getSdkStatus(context) == HealthConnectClient.SDK_AVAILABLE

    private val client by lazy { HealthConnectClient.getOrCreate(context) }

    suspend fun isAllowed(): Boolean = permission in client.permissionController.getGrantedPermissions()

    suspend fun today(): StepsToday {
        val started = System.nanoTime()
        val range = TimeRangeFilter.between(LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant(), Instant.now())
        val all = client.aggregate(AggregateRequest(setOf(StepsRecord.COUNT_TOTAL), range))
        val phone = thisPhone.names()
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
}

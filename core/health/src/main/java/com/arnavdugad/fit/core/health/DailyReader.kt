package com.arnavdugad.fit.core.health

import android.content.Context
import android.os.RemoteException
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.aggregate.AggregateMetric
import androidx.health.connect.client.aggregate.AggregationResult
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.DistanceRecord
import androidx.health.connect.client.records.FloorsClimbedRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.metadata.DataOrigin
import androidx.health.connect.client.request.AggregateGroupByDurationRequest
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.time.TimeRangeFilter
import com.arnavdugad.fit.core.model.Day
import com.arnavdugad.fit.core.model.MINUTES_PER_SLOT
import com.arnavdugad.fit.core.model.Metric
import com.arnavdugad.fit.core.model.SLOTS
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.IOException
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject

/** Where whole days come from. An interface, so everything above it is tested without a phone. */
interface DailySource {
    /** False on a phone without Health Connect. */
    val isAvailable: Boolean

    suspend fun isAllowed(metric: Metric): Boolean

    /** Whether steps may be read while the app is closed. */
    suspend fun isAllowedInBackground(): Boolean

    /** Null when Health Connect could not answer. A day without data is a [Day] with a total of 0. */
    suspend fun day(metric: Metric, date: LocalDate, now: Instant, zone: ZoneId): Day?
}

class DailyReader @Inject constructor(@ApplicationContext private val context: Context, private val thisPhone: PhoneSource) : DailySource {
    private val client by lazy { HealthConnectClient.getOrCreate(context) }

    override val isAvailable: Boolean get() = HealthConnectClient.getSdkStatus(context) == HealthConnectClient.SDK_AVAILABLE

    override suspend fun isAllowed(metric: Metric): Boolean =
        isAvailable && permission(metric) in client.permissionController.getGrantedPermissions()

    override suspend fun isAllowedInBackground(): Boolean = isAvailable && BACKGROUND in client.permissionController.getGrantedPermissions()

    override suspend fun day(metric: Metric, date: LocalDate, now: Instant, zone: ZoneId): Day? {
        val start = date.atStartOfDay(zone).toInstant()
        val end = minOf(date.plusDays(1).atStartOfDay(zone).toInstant(), now)
        if (end <= start) return Day.of(date, 0.0, List(SLOTS) { 0.0 })
        return try {
            read(metric, date, TimeRangeFilter.between(start, end), zone)
        } catch (_: IOException) {
            null
        } catch (_: RemoteException) {
            null
        } catch (_: IllegalStateException) {
            // Health Connect is updating, or was switched off.
            null
        } catch (_: SecurityException) {
            // Access was taken back a moment ago.
            null
        }
    }

    private suspend fun read(metric: Metric, date: LocalDate, range: TimeRangeFilter, zone: ZoneId): Day {
        val measure = metric.measure
        val total = client.aggregate(AggregateRequest(setOf(measure.metric), range)).let(measure::amount)
        if (total == 0.0) return Day.of(date, 0.0, List(SLOTS) { 0.0 })
        // Samsung Health files one record for the whole day, which comes back spread evenly. The
        // phone's own counter knows the real hours. It only tells when, never how many: if it saw
        // less than half of the day, a watch did most of the counting and the merged hours are better.
        val phone = if (metric == Metric.Steps) slots(measure, range, zone, thisPhone.names().map(::DataOrigin).toSet()) else null
        val shape = phone?.takeIf { it.sum() >= total / 2 } ?: slots(measure, range, zone, emptySet())
        return Day.of(date, total, shape)
    }

    /** By local time of day, so the same quarter hour means the same thing when the clocks change. */
    private suspend fun slots(measure: Measure<*>, range: TimeRangeFilter, zone: ZoneId, sources: Set<DataOrigin>): List<Double> {
        val slots = DoubleArray(SLOTS)
        val length = Duration.ofMinutes(MINUTES_PER_SLOT.toLong())
        client.aggregateGroupByDuration(AggregateGroupByDurationRequest(setOf(measure.metric), range, length, sources)).forEach {
            val time = it.startTime.atZone(zone).toLocalTime()
            slots[(time.hour * 60 + time.minute) / MINUTES_PER_SLOT] += measure.amount(it.result)
        }
        return slots.toList()
    }

    companion object {
        const val BACKGROUND = HealthPermission.PERMISSION_READ_HEALTH_DATA_IN_BACKGROUND

        val permissions: Set<String> get() = Metric.entries.map(::permission).toSet()

        fun permission(metric: Metric): String = when (metric) {
            Metric.Steps -> HealthPermission.getReadPermission(StepsRecord::class)
            Metric.Distance -> HealthPermission.getReadPermission(DistanceRecord::class)
            Metric.Floors -> HealthPermission.getReadPermission(FloorsClimbedRecord::class)
        }
    }
}

/** How Health Connect adds up one metric. */
private class Measure<T : Any>(val metric: AggregateMetric<T>, private val number: (T) -> Double) {
    fun amount(result: AggregationResult): Double = result[metric]?.let(number) ?: 0.0
}

private val Metric.measure: Measure<*>
    get() = when (this) {
        Metric.Steps -> Measure(StepsRecord.COUNT_TOTAL) { it.toDouble() }
        Metric.Distance -> Measure(DistanceRecord.DISTANCE_TOTAL) { it.inMeters }
        Metric.Floors -> Measure(FloorsClimbedRecord.FLOORS_CLIMBED_TOTAL) { it }
    }

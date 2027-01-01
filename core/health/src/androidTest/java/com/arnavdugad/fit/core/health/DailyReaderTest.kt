package com.arnavdugad.fit.core.health

import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.records.DistanceRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.metadata.Metadata
import androidx.health.connect.client.time.TimeRangeFilter
import androidx.health.connect.client.units.Length
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.arnavdugad.fit.core.model.Metric
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/**
 * Against the real Health Connect on the device. It adds its own records to a past day and removes
 * them again, so run it on an emulator. Access has to be given by hand: totals only count apps on
 * Health Connect's source list, and a permission granted with adb does not put an app there.
 *
 * `adb shell am start -a android.health.connect.action.MANAGE_HEALTH_PERMISSIONS --es
 * android.intent.extra.PACKAGE_NAME com.arnavdugad.fit.core.health.test`
 */
@RunWith(AndroidJUnit4::class)
class DailyReaderTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val client = HealthConnectClient.getOrCreate(context)
    private val reader = DailyReader(context, PhoneSource(context))
    private val zone = ZoneId.systemDefault()
    private val date = LocalDate.now().minusDays(5)
    private val whole = TimeRangeFilter.between(moment("00:00"), date.plusDays(1).atStartOfDay(zone).toInstant())

    private fun moment(time: String): Instant = date.atTime(LocalTime.parse(time)).atZone(zone).toInstant()

    @Before
    fun prepare() {
        assumeTrue("Give the test app access on Health Connect's own screen first", runBlocking { reader.isAllowed(Metric.Steps) })
        clean()
    }

    @After
    fun clean() = runBlocking {
        client.deleteRecords(StepsRecord::class, whole)
        client.deleteRecords(DistanceRecord::class, whole)
    }

    private fun steps(from: String, to: String, count: Long) =
        StepsRecord(moment(from), null, moment(to), null, count, Metadata.manualEntry())

    @Test
    fun aDayIsReadByQuarterHour() = runBlocking {
        client.insertRecords(listOf(steps("08:00", "08:10", 1_000), steps("17:30", "18:00", 3_000)))
        val day = reader.day(Metric.Steps, date, Instant.now(), zone)!!
        assertEquals(4_000.0, day.total, 0.0)
        assertEquals(0.0, day.at(8 * 60.0), 1.0)
        assertEquals(1_000.0, day.at(8 * 60.0 + 15), 1.0)
        assertEquals(1_000.0, day.at(17 * 60.0 + 30), 1.0)
        assertEquals(2_500.0, day.at(17 * 60.0 + 45), 5.0)
        assertEquals(4_000.0, day.at(18 * 60.0), 1.0)
    }

    @Test
    fun distanceAndAnEmptyDay() = runBlocking {
        client.insertRecords(listOf(DistanceRecord(moment("09:00"), null, moment("09:30"), null, Length.meters(2_500.0), Metadata.manualEntry())))
        assertEquals(2_500.0, reader.day(Metric.Distance, date, Instant.now(), zone)!!.total, 0.5)
        assertEquals(0.0, reader.day(Metric.Steps, date, Instant.now(), zone)!!.total, 0.0)
    }
}

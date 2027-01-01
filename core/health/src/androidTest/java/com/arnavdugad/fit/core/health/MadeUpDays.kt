package com.arnavdugad.fit.core.health

import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.records.DistanceRecord
import androidx.health.connect.client.records.FloorsClimbedRecord
import androidx.health.connect.client.records.Record
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.metadata.Metadata
import androidx.health.connect.client.time.TimeRangeFilter
import androidx.health.connect.client.units.Length
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.random.Random

/**
 * Not a test: fills an emulator with thirty made-up days, so that Today has something to show. `-e seed 2` makes others.
 * `adb shell am instrument -w -e class com.arnavdugad.fit.core.health.MadeUpDays -e days yes
 * com.arnavdugad.fit.core.health.test/androidx.test.runner.AndroidJUnitRunner`
 */
@RunWith(AndroidJUnit4::class)
class MadeUpDays {
    @Test
    fun fill() = runBlocking {
        assumeTrue(InstrumentationRegistry.getArguments().getString("days") == "yes")
        val client = HealthConnectClient.getOrCreate(InstrumentationRegistry.getInstrumentation().targetContext)
        val zone = ZoneId.systemDefault()
        val now = Instant.now()
        val random = Random(InstrumentationRegistry.getArguments().getString("seed")?.toInt() ?: SEED)
        val everything = TimeRangeFilter.between(LocalDate.now().minusDays(DAYS).atStartOfDay(zone).toInstant(), now)
        listOf(StepsRecord::class, DistanceRecord::class, FloorsClimbedRecord::class).forEach { client.deleteRecords(it, everything) }
        for (ago in 0 until DAYS) {
            val size = random.nextDouble(0.55, 1.5)
            val records = mutableListOf<Record>()
            for ((hour, share) in HOURS) {
                val start = LocalDate.now().minusDays(ago).atTime(hour, random.nextInt(0, 30)).atZone(zone).toInstant()
                val end = start.plusSeconds(random.nextLong(600, 1_700))
                val steps = (share * size * random.nextDouble(0.5, 1.5)).toLong()
                if (end > now || steps < 1) continue
                records += StepsRecord(start, null, end, null, steps, Metadata.manualEntry())
                records += DistanceRecord(start, null, end, null, Length.meters(steps * 0.74), Metadata.manualEntry())
                if (random.nextInt(3) == 0) records += FloorsClimbedRecord(start, null, end, null, 1.0 + random.nextInt(3), Metadata.manualEntry())
            }
            if (records.isNotEmpty()) client.insertRecords(records)
        }
    }

    private companion object {
        const val SEED = 7
        const val DAYS = 30L
        val HOURS = mapOf(0 to 40, 7 to 500, 8 to 1_300, 10 to 350, 12 to 900, 13 to 300, 15 to 400, 17 to 1_500, 18 to 900, 20 to 600, 22 to 150)
    }
}

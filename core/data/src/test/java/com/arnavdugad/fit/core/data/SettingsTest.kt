package com.arnavdugad.fit.core.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import com.arnavdugad.fit.core.model.Metric
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

/** In memory, because DataStore's file storage cannot replace a file on a Windows computer. */
internal class MemoryStore : DataStore<Preferences> {
    override val data = MutableStateFlow(emptyPreferences())
    override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences) = transform(data.value).also { data.value = it }
}

class SettingsTest {
    @Test
    fun `cards keep their order, and new metrics go to the end`() = runTest {
        val settings = Settings(MemoryStore())
        assertEquals(Metric.entries, settings.choices.first().order)
        settings.order(listOf(Metric.Floors, Metric.Steps))
        assertEquals(listOf(Metric.Floors, Metric.Steps, Metric.Distance), settings.choices.first().order)
    }

    @Test
    fun `choices are kept and start empty`() = runTest {
        val settings = Settings(MemoryStore())
        assertEquals(Choices(), settings.choices.first())
        val sick = LocalDate.of(2027, 1, 5)
        settings.welcomed()
        settings.goal(Metric.Steps, 8_000.0)
        settings.restDays(setOf(DayOfWeek.SUNDAY))
        settings.dayOff(sick, true)
        settings.dayOff(sick.plusDays(1), true)
        settings.dayOff(sick, false)
        assertEquals(
            Choices(welcomed = true, goals = mapOf(Metric.Steps to 8_000.0), restDays = setOf(DayOfWeek.SUNDAY), daysOff = setOf(sick.plusDays(1))),
            settings.choices.first(),
        )
        assertThrows(IllegalArgumentException::class.java) { kotlinx.coroutines.runBlocking { settings.restDays(DayOfWeek.entries.toSet()) } }
    }
}

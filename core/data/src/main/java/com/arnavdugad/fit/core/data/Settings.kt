package com.arnavdugad.fit.core.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.arnavdugad.fit.core.model.Metric
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.DayOfWeek
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

/** What the person chose. Null means they have not chosen, and the app may suggest something. */
data class Choices(
    val welcomed: Boolean = false,
    val ribbon: String? = null,
    val miles: Boolean? = null,
    val goals: Map<Metric, Double> = emptyMap(),
    val restDays: Set<DayOfWeek> = emptySet(),
    val daysOff: Set<LocalDate> = emptySet(),
    /** Every metric, in the order of the cards on Today. */
    val order: List<Metric> = Metric.entries,
)

@Singleton
class Settings @Inject constructor(private val store: DataStore<Preferences>) {
    val choices: Flow<Choices> = store.data.map { saved ->
        Choices(
            welcomed = saved[WELCOMED] ?: false,
            ribbon = saved[RIBBON],
            miles = saved[MILES],
            goals = Metric.entries.mapNotNull { metric -> saved[goal(metric)]?.let { metric to it } }.toMap(),
            restDays = saved[REST].orEmpty().mapNotNull { name -> DayOfWeek.entries.firstOrNull { it.name == name } }.toSet(),
            daysOff = saved[OFF].orEmpty().mapNotNull { it.toLongOrNull()?.let(LocalDate::ofEpochDay) }.toSet(),
            order = saved[ORDER].orEmpty().split(",").mapNotNull(Metric::of).let { known -> (known + Metric.entries).distinct() },
        )
    }

    suspend fun welcomed() = put { it[WELCOMED] = true }

    suspend fun ribbon(name: String) = put { it[RIBBON] = name }

    suspend fun miles(on: Boolean) = put { it[MILES] = on }

    suspend fun goal(metric: Metric, amount: Double) = put { it[goal(metric)] = amount.coerceAtLeast(metric.goalStep) }

    /** At least one day a week stays a training day, or a streak would mean nothing. */
    suspend fun restDays(days: Set<DayOfWeek>) {
        require(days.size < DayOfWeek.entries.size) { "Every day cannot be a rest day" }
        put { it[REST] = days.map(DayOfWeek::name).toSet() }
    }

    suspend fun dayOff(date: LocalDate, off: Boolean) = put {
        val day = date.toEpochDay().toString()
        it[OFF] = it[OFF].orEmpty().let { days -> if (off) days + day else days - day }
    }

    suspend fun order(metrics: List<Metric>) = put { it[ORDER] = metrics.joinToString(",", transform = Metric::id) }

    private suspend fun put(change: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        store.edit(change)
    }

    private companion object {
        val WELCOMED = booleanPreferencesKey("welcomed")
        val RIBBON = stringPreferencesKey("ribbon")
        val MILES = booleanPreferencesKey("miles")
        val REST = stringSetPreferencesKey("rest_days")
        val ORDER = stringPreferencesKey("order")
        val OFF = stringSetPreferencesKey("days_off")
        fun goal(metric: Metric) = doublePreferencesKey("goal_${metric.id}")
    }
}

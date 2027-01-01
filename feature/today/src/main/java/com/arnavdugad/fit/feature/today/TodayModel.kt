package com.arnavdugad.fit.feature.today

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.arnavdugad.fit.core.data.Choices
import com.arnavdugad.fit.core.data.DayRepository
import com.arnavdugad.fit.core.data.Refresh
import com.arnavdugad.fit.core.data.Settings
import com.arnavdugad.fit.core.data.TodayRepository
import com.arnavdugad.fit.core.model.Metric
import com.arnavdugad.fit.core.model.Today
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject

internal class TodayState(val today: Today, val choices: Choices)

@HiltViewModel
class TodayModel @Inject constructor(
    internal val repository: TodayRepository,
    private val days: DayRepository,
    internal val settings: Settings,
    internal val widgets: Widgets,
) : ViewModel() {
    /** Null for the moment until the first rows are read from the phone. */
    internal val state: StateFlow<TodayState?> = combine(repository.today(), settings.choices, ::TodayState)
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** How the last read of steps went. Null before the first one. */
    internal var access by mutableStateOf<Refresh?>(null)
        private set

    /** True only while the person waits for it. Reading in the background stays silent. */
    internal var refreshing by mutableStateOf(false)
        private set

    internal val hasHealthConnect: Boolean get() = days.isAvailable

    internal suspend fun isAllowedInBackground() = days.isAllowedInBackground()

    /** Nothing is drawn before this, so the first picture is the right one. */
    val isLoaded: Boolean get() = state.value != null

    /** Keeps the numbers fresh for as long as it runs. */
    internal suspend fun watch() {
        while (true) {
            read(everything = false)
            delay(EVERY_MS)
        }
    }

    fun refresh() {
        if (refreshing) return
        refreshing = true
        viewModelScope.launch {
            read(everything = true)
            refreshing = false
        }
    }

    private suspend fun read(everything: Boolean) {
        val (now, zone) = Instant.now() to ZoneId.systemDefault()
        access = days.refresh(Metric.Steps, now, zone, everything)
        // The others are extras. Without them their cards are simply not there.
        for (metric in Metric.entries - Metric.Steps) days.refresh(metric, now, zone, everything)
    }

    internal fun order(metrics: List<Metric>) {
        viewModelScope.launch { settings.order(metrics) }
    }

    private companion object {
        const val EVERY_MS = 3 * 60_000L
    }
}

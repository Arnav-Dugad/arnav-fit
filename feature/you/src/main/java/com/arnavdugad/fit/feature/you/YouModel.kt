package com.arnavdugad.fit.feature.you

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.arnavdugad.fit.core.data.Choices
import com.arnavdugad.fit.core.data.DayRepository
import com.arnavdugad.fit.core.data.Settings
import com.arnavdugad.fit.core.model.Metric
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import javax.inject.Inject

/** Whether steps can be read. */
internal enum class Access { Allowed, NotAllowed, Missing }

@HiltViewModel
class YouModel @Inject constructor(private val settings: Settings, private val days: DayRepository) : ViewModel() {
    /** Null until it is read from the phone. Also decides the app's colour, so it starts at once. */
    val choices: StateFlow<Choices?> = settings.choices.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    internal var access by mutableStateOf<Access?>(null)
        private set

    internal suspend fun look() {
        access = when {
            !days.isAvailable -> Access.Missing
            days.isAllowed(Metric.Steps) -> Access.Allowed
            else -> Access.NotAllowed
        }
    }

    fun ribbon(name: String) = save { ribbon(name) }

    fun welcomed() = save { welcomed() }

    internal fun miles(on: Boolean) = save { miles(on) }

    internal fun rest(days: Set<DayOfWeek>) = save { restDays(days) }

    internal fun dayOff(off: Boolean) = save { dayOff(LocalDate.now(), off) }

    private fun save(change: suspend Settings.() -> Unit) {
        viewModelScope.launch { settings.change() }
    }
}

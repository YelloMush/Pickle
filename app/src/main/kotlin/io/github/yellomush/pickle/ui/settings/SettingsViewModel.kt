package io.github.yellomush.pickle.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import io.github.yellomush.pickle.TunerApp
import io.github.yellomush.pickle.data.Settings
import io.github.yellomush.pickle.data.SettingsRepository
import io.github.yellomush.pickle.data.ThemeMode
import io.github.yellomush.pickle.data.TuningRepository
import io.github.yellomush.pickle.dsp.Tuning
import io.github.yellomush.pickle.dsp.Tunings
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

data class SettingsUiState(val settings: Settings, val tunings: List<Tuning>)

/** Shared by the Settings and Tuning editor screens (each gets its own instance). */
class SettingsViewModel(
    private val settingsRepository: SettingsRepository,
    private val tuningRepository: TuningRepository,
    private val writeScope: CoroutineScope,
) : ViewModel() {

    val state: StateFlow<SettingsUiState?> = combine(
        settingsRepository.settings,
        tuningRepository.tunings,
        ::SettingsUiState,
    ).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun setA4(a4: Double) = launch { settingsRepository.setA4(a4) }

    fun setThemeMode(mode: ThemeMode) = launch { settingsRepository.setThemeMode(mode) }

    fun selectTuning(id: String) = launch { settingsRepository.setTuning(id) }

    /** The alarm itself is (re)booked by the app when the saved window changes (see TunerApp). */
    fun setReminder(on: Boolean) = launch { settingsRepository.setReminder(on) }

    fun setReminderWindow(start: Int, end: Int) = launch { settingsRepository.setReminderWindow(start, end) }

    fun deleteTuning(id: String) = launch {
        tuningRepository.deleteCustom(id)
        if (state.value?.settings?.tuningId == id) settingsRepository.setTuning(Tunings.STANDARD.id)
    }

    /** Saves the tuning and makes it the active one. */
    fun saveCustomTuning(name: String, strings: List<Int>) = launch {
        val tuning = tuningRepository.addCustom(name, strings)
        settingsRepository.setTuning(tuning.id)
    }

    /** Writes run in the app scope: leaving the screen right after a tap must not cancel the save. */
    private fun launch(block: suspend () -> Unit) {
        writeScope.launch { block() }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val container = (this[APPLICATION_KEY] as TunerApp).container
                SettingsViewModel(container.settingsRepository, container.tuningRepository, container.appScope)
            }
        }
    }
}

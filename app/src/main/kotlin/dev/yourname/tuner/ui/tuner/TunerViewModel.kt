package dev.yourname.tuner.ui.tuner

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import dev.yourname.tuner.TunerApp
import dev.yourname.tuner.audio.MicrophoneException
import dev.yourname.tuner.data.SettingsRepository
import dev.yourname.tuner.data.TuningRepository
import dev.yourname.tuner.domain.TunerEngine
import dev.yourname.tuner.dsp.NoteMath
import dev.yourname.tuner.dsp.TargetMode
import dev.yourname.tuner.dsp.TunerSession
import dev.yourname.tuner.dsp.TunerSnapshot
import dev.yourname.tuner.dsp.Tuning
import dev.yourname.tuner.dsp.Tunings
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Settings that shape the display. Available even before the mic is granted. */
data class TunerConfig(
    val tuning: Tuning,
    val mode: TargetMode,
    val a4: Double,
    val tunings: List<Tuning>,
)

sealed interface AudioState {
    data object Starting : AudioState
    data class Running(val snapshot: TunerSnapshot) : AudioState
    data class Failed(val reason: MicrophoneException.Reason) : AudioState
}

class TunerViewModel(
    private val engine: TunerEngine,
    private val settingsRepository: SettingsRepository,
    tuningRepository: TuningRepository,
) : ViewModel() {

    private val selectedMode = MutableStateFlow<TargetMode>(TargetMode.Auto)
    private val restarts = MutableStateFlow(0)

    val config: StateFlow<TunerConfig> = combine(
        settingsRepository.settings,
        tuningRepository.tunings,
        selectedMode,
    ) { settings, tunings, mode ->
        // A deleted custom tuning falls back to Standard instead of crashing.
        val tuning = tunings.firstOrNull { it.id == settings.tuningId } ?: Tunings.STANDARD
        val safeMode = if (mode is TargetMode.Manual && mode.stringIndex !in tuning.strings.indices) {
            TargetMode.Auto
        } else {
            mode
        }
        TunerConfig(tuning, safeMode, settings.a4, tunings)
    }.stateIn(
        viewModelScope,
        SharingStarted.Eagerly,
        TunerConfig(Tunings.STANDARD, TargetMode.Auto, NoteMath.DEFAULT_A4, Tunings.PRESETS),
    )

    /**
     * Live audio state. The microphone is open only while the UI collects this flow:
     * WhileSubscribed stops upstream 1 s after the last collector leaves (app backgrounded,
     * screen left). The 1 s grace period keeps a rotation from restarting the mic.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    val audio: StateFlow<AudioState> = restarts
        .flatMapLatest {
            flow<AudioState> {
                emit(AudioState.Starting)
                val session = TunerSession()
                engine.results().collect { result ->
                    val c = config.value // latest settings, read per frame
                    emit(AudioState.Running(session.update(result, c.tuning, c.mode, c.a4)))
                }
            }.catch { e ->
                val reason = (e as? MicrophoneException)?.reason ?: MicrophoneException.Reason.InitFailed
                emit(AudioState.Failed(reason))
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(stopTimeoutMillis = 1_000), AudioState.Starting)

    /** Tap a string: tune that string manually. Tap the selected string again to go back to auto. */
    fun onStringTapped(index: Int) {
        selectedMode.value = if (selectedMode.value == TargetMode.Manual(index)) TargetMode.Auto else TargetMode.Manual(index)
    }

    fun onAutoSelected() {
        selectedMode.value = TargetMode.Auto
    }

    fun onTuningSelected(id: String) {
        selectedMode.value = TargetMode.Auto
        viewModelScope.launch { settingsRepository.setTuning(id) }
    }

    fun onRetry() {
        restarts.value++
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val container = (this[APPLICATION_KEY] as TunerApp).container
                TunerViewModel(container.tunerEngine, container.settingsRepository, container.tuningRepository)
            }
        }
    }
}

/** Convenience for the UI. */
val AudioState.snapshotOrNull: TunerSnapshot? get() = (this as? AudioState.Running)?.snapshot

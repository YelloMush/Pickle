package io.github.yellomush.pickle.ui.tuner

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import io.github.yellomush.pickle.TunerApp
import io.github.yellomush.pickle.audio.MicrophoneException
import io.github.yellomush.pickle.coach.Song
import io.github.yellomush.pickle.coach.SongCatalog
import io.github.yellomush.pickle.data.CoachRepository
import io.github.yellomush.pickle.data.SettingsRepository
import io.github.yellomush.pickle.data.TuningRepository
import io.github.yellomush.pickle.domain.TunerEngine
import io.github.yellomush.pickle.dsp.NoteMath
import io.github.yellomush.pickle.dsp.TargetMode
import io.github.yellomush.pickle.dsp.TunerSession
import io.github.yellomush.pickle.dsp.TunerSnapshot
import io.github.yellomush.pickle.dsp.Tuning
import io.github.yellomush.pickle.dsp.Tunings
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.CoroutineScope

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
    private val coachRepository: CoachRepository,
    private val writeScope: CoroutineScope,
) : ViewModel() {

    private val selectedMode = MutableStateFlow<TargetMode>(TargetMode.Auto)
    private val restarts = MutableStateFlow(0)

    /** Strings that have locked in tune since the tuning was chosen, keyed by tuning id. */
    private data class Tuned(val tuningId: String, val strings: Set<Int>)
    private val tunedState = MutableStateFlow(Tuned("", emptySet()))
    private val songDismissed = MutableStateFlow(false)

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
                    val snapshot = session.update(result, c.tuning, c.mode, c.a4)
                    val reading = snapshot.reading
                    if (snapshot.inTune && reading != null) markTuned(c.tuning.id, reading.stringIndex)
                    emit(AudioState.Running(snapshot))
                }
            }.catch { e ->
                val reason = (e as? MicrophoneException)?.reason ?: MicrophoneException.Reason.InitFailed
                emit(AudioState.Failed(reason))
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(stopTimeoutMillis = 1_000), AudioState.Starting)

    val tunedStrings: StateFlow<Set<Int>> = combine(tunedState, config) { t, c ->
        if (t.tuningId == c.tuning.id) t.strings else emptySet()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    /** Once every string has locked in tune: a song to learn in this tuning, matched to the coach's level. */
    val songSuggestion: StateFlow<Song?> = combine(tunedStrings, config, coachRepository.state, songDismissed) { tuned, c, state, dismissed ->
        if (dismissed || tuned.size < c.tuning.strings.size) return@combine null
        val time = coachRepository.now()
        val level = coachRepository.coach.profile(state, time).level
        SongCatalog.suggest(state, c.tuning.id, level, time.epochDay)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private fun markTuned(tuningId: String, index: Int) {
        val before = tunedState.value
        tunedState.update { t ->
            val base = if (t.tuningId == tuningId) t.strings else emptySet()
            if (index in base) t else Tuned(tuningId, base + index)
        }
        val after = tunedState.value
        val all = config.value.tuning.strings.size
        // Every string heard in tune: the day's tune-up points (the repository keeps it to once a day).
        if (after != before && after.strings.size == all && after.tuningId == config.value.tuning.id) {
            writeScope.launch { coachRepository.awardTune() }
        }
    }

    fun onSongDismissed() {
        songDismissed.value = true
    }

    /** Tap a string: tune that string manually. Tap the selected string again to go back to auto. */
    fun onStringTapped(index: Int) {
        selectedMode.value = if (selectedMode.value == TargetMode.Manual(index)) TargetMode.Auto else TargetMode.Manual(index)
    }

    fun onAutoSelected() {
        selectedMode.value = TargetMode.Auto
    }

    fun onTuningSelected(id: String) {
        selectedMode.value = TargetMode.Auto
        songDismissed.value = false
        viewModelScope.launch { settingsRepository.setTuning(id) }
    }

    fun onRetry() {
        restarts.value++
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val container = (this[APPLICATION_KEY] as TunerApp).container
                TunerViewModel(
                    container.tunerEngine,
                    container.settingsRepository,
                    container.tuningRepository,
                    container.coachRepository,
                    container.appScope,
                )
            }
        }
    }
}

/** Convenience for the UI. */
val AudioState.snapshotOrNull: TunerSnapshot? get() = (this as? AudioState.Running)?.snapshot

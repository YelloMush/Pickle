package io.github.yellomush.pickle.ui.practice

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import io.github.yellomush.pickle.TunerApp
import io.github.yellomush.pickle.audio.ClickPlayer
import io.github.yellomush.pickle.coach.CoachUpdate
import io.github.yellomush.pickle.coach.Exercise
import io.github.yellomush.pickle.coach.ExerciseCatalog
import io.github.yellomush.pickle.coach.ExerciseSpec
import io.github.yellomush.pickle.coach.Rating
import io.github.yellomush.pickle.coach.SessionOutcome
import io.github.yellomush.pickle.data.CoachRepository
import io.github.yellomush.pickle.theory.Chord
import io.github.yellomush.pickle.theory.NoteName
import io.github.yellomush.pickle.theory.Progressions
import io.github.yellomush.pickle.ui.navigation.ChordDrillDestination
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface DrillMode {
    /** One-minute changes: switch A ↔ B for 60 s, then report the number of clean changes. */
    data class Changes(val a: Chord, val b: Chord, val target: Int) : DrillMode

    /** Play along with a clicked beat; chords change every [beatsPerChord] beats. Self-rated. */
    data class Progression(val name: String, val chords: List<Chord>, val beatsPerChord: Int, val loops: Int) : DrillMode

    /** Strum a rhythm for [bars] bars; [pattern] has 8 eighth-note slots per bar. Self-rated. */
    data class Strum(val pattern: String, val chord: Chord?, val bars: Int) : DrillMode
}

enum class DrillPhase { Loading, Ready, Running, Report, Done }

data class DrillUi(
    val phase: DrillPhase = DrillPhase.Loading,
    val exercise: Exercise? = null,
    val title: String = "",
    val mode: DrillMode? = null,
    val tempo: Int = 70,
    /** Changes: seconds left. Progression: beat index; Strum: eighth-note index. Negative during the count-in. */
    val secondsLeft: Int = 60,
    val beat: Int = -4,
    val count: Int = 0,
    val update: CoachUpdate? = null,
)

class ChordDrillViewModel(
    private val args: ChordDrillDestination,
    private val coach: CoachRepository,
) : ViewModel() {
    private val _ui = MutableStateFlow(DrillUi())
    val ui: StateFlow<DrillUi> = _ui
    private var job: Job? = null
    private val clicks by lazy { ClickPlayer() }
    private var clicksCreated = false

    init {
        viewModelScope.launch {
            val exercise = args.exerciseId?.let(ExerciseCatalog::byId)
            val mode = when (val spec = exercise?.spec) {
                is ExerciseSpec.ChordChanges -> DrillMode.Changes(Chord.parse(spec.chordA), Chord.parse(spec.chordB), spec.targetPerMinute)
                is ExerciseSpec.ProgressionPlay -> progression(spec.progressionId, NoteName.parse(spec.key))
                is ExerciseSpec.ChordLoop -> DrillMode.Progression(
                    spec.chords.joinToString(" – "), spec.chords.map(Chord::parse), spec.beatsPerChord, spec.loops,
                )
                is ExerciseSpec.Strum -> DrillMode.Strum(spec.pattern, spec.chord?.let(Chord::parse), spec.bars)
                else -> progression(args.progressionId ?: "I-IV-V-I", NoteName.KEYS[args.keyPc.takeIf { it in 0..11 } ?: 7])
            }
            val tempo = when {
                args.tempo > 0 -> args.tempo
                exercise != null -> coach.state.first().skills[exercise.id]?.tempo ?: exercise.startTempo
                else -> 70
            }
            val title = exercise?.title ?: (mode as? DrillMode.Progression)?.name.orEmpty()
            _ui.value = DrillUi(phase = DrillPhase.Ready, exercise = exercise, title = title, mode = mode, tempo = tempo)
        }
    }

    private fun progression(id: String, key: NoteName): DrillMode.Progression {
        val template = Progressions.byId(id)
        val chords = template.realize(key)
        return DrillMode.Progression("${template.name} in $key", chords, template.beatsPerChord, if (chords.size >= 8) 1 else 2)
    }

    fun setTempo(bpm: Int) = _ui.update { it.copy(tempo = bpm.coerceIn(40, 200)) }

    fun start() {
        val mode = _ui.value.mode ?: return
        job?.cancel()
        job = viewModelScope.launch {
            when (mode) {
                is DrillMode.Changes -> {
                    _ui.update { it.copy(phase = DrillPhase.Running, secondsLeft = 60, count = mode.target / 2) }
                    for (s in 60 downTo 1) {
                        _ui.update { it.copy(secondsLeft = s) }
                        delay(1_000)
                    }
                    clicksCreated = true
                    clicks.click(accent = true)
                    _ui.update { it.copy(phase = DrillPhase.Report, secondsLeft = 0) }
                }
                is DrillMode.Progression -> {
                    val total = mode.chords.size * mode.beatsPerChord * mode.loops
                    clicksCreated = true
                    _ui.update { it.copy(phase = DrillPhase.Running, beat = -4) }
                    for (b in -4 until total) {
                        _ui.update { it.copy(beat = b) }
                        clicks.click(accent = b < 0 || b % mode.beatsPerChord == 0)
                        delay(60_000L / _ui.value.tempo)
                    }
                    _ui.update { it.copy(phase = DrillPhase.Report) }
                }
                is DrillMode.Strum -> {
                    // Ticks on every eighth note; clicks only on the beats, louder on beat 1.
                    clicksCreated = true
                    _ui.update { it.copy(phase = DrillPhase.Running, beat = -COUNT_IN_EIGHTHS) }
                    for (e in -COUNT_IN_EIGHTHS until mode.bars * 8) {
                        _ui.update { it.copy(beat = e) }
                        if (Math.floorMod(e, 2) == 0) clicks.click(accent = Math.floorMod(e, 8) == 0)
                        delay(30_000L / _ui.value.tempo)
                    }
                    _ui.update { it.copy(phase = DrillPhase.Report) }
                }
            }
        }
    }

    fun stop() {
        job?.cancel()
        _ui.update { it.copy(phase = DrillPhase.Ready, beat = -4, secondsLeft = 60) }
    }


    fun setCount(n: Int) = _ui.update { it.copy(count = n.coerceIn(0, 120)) }

    fun submitChanges() = submit(SessionOutcome.ChordChanges(_ui.value.count))

    fun submitRating(rating: Rating) = submit(SessionOutcome.SelfRated(rating))

    private fun submit(outcome: SessionOutcome) {
        val exercise = _ui.value.exercise
        if (exercise == null) {
            _ui.update { it.copy(phase = DrillPhase.Done) }
            return
        }
        viewModelScope.launch {
            val update = coach.record(exercise, outcome)
            _ui.update { it.copy(phase = DrillPhase.Done, update = update, tempo = update.tempoAfter) }
        }
    }

    fun again() = _ui.update { it.copy(phase = DrillPhase.Ready, update = null, beat = -4, secondsLeft = 60) }

    override fun onCleared() {
        if (clicksCreated) clicks.release()
    }

    companion object {
        const val COUNT_IN_EIGHTHS = 8

        fun factory(args: ChordDrillDestination): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                ChordDrillViewModel(args, (this[APPLICATION_KEY] as TunerApp).container.coachRepository)
            }
        }
    }
}

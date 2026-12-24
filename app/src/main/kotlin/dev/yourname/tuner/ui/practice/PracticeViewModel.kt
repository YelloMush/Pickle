package dev.yourname.tuner.ui.practice

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import dev.yourname.tuner.TunerApp
import dev.yourname.tuner.audio.MicrophoneException
import dev.yourname.tuner.coach.CoachUpdate
import dev.yourname.tuner.coach.Exercise
import dev.yourname.tuner.coach.ExerciseCatalog
import dev.yourname.tuner.coach.ExerciseNotes
import dev.yourname.tuner.coach.ExerciseSpec
import dev.yourname.tuner.coach.NoteEventDetector
import dev.yourname.tuner.coach.Outcome
import dev.yourname.tuner.coach.PracticeResult
import dev.yourname.tuner.coach.PracticeTracker
import dev.yourname.tuner.coach.SessionOutcome
import dev.yourname.tuner.data.CoachRepository
import dev.yourname.tuner.data.SettingsRepository
import dev.yourname.tuner.data.TuningRepository
import dev.yourname.tuner.data.selectedTuning
import dev.yourname.tuner.domain.TunerEngine
import dev.yourname.tuner.theory.Chord
import dev.yourname.tuner.theory.FretNote
import dev.yourname.tuner.theory.NoteName
import dev.yourname.tuner.theory.ScaleType
import dev.yourname.tuner.theory.ScaleTypes
import dev.yourname.tuner.ui.components.ExerciseText
import dev.yourname.tuner.ui.navigation.PracticeDestination
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class Phase { Loading, Ready, Listening, Done }

/** What's being practised. [exercise] null = free practice from Explore: nothing is recorded. */
data class PracticePlan(
    val exercise: Exercise?,
    val title: String,
    val subtitle: String,
    val whatToDo: String,
    val tip: String,
    val sequence: List<FretNote>,
    val stringCount: Int,
    val type: ScaleType?,
    val root: NoteName?,
    val notesPerBeat: Int,
) {
    /** Chord checks are untimed: no speed control. */
    val timed: Boolean get() = exercise?.spec !is ExerciseSpec.ChordCheck
}

data class PracticeUi(
    val phase: Phase = Phase.Loading,
    val plan: PracticePlan? = null,
    val tempo: Int = 60,
    val index: Int = 0,
    val beat: Long = 0,
    val lastOutcome: Outcome? = null,
    val lastHeardMidi: Int? = null,
    val octaveLenient: Boolean = true,
    val result: PracticeResult? = null,
    val update: CoachUpdate? = null,
    val error: MicrophoneException.Reason? = null,
)

/**
 * mic → PitchResult → [NoteEventDetector] → NoteEvent → [PracticeTracker] → next target / result
 *                                                                          ↓ (coach exercises)
 *                                                               CoachRepository.record → CoachUpdate
 */
class PracticeViewModel(
    private val args: PracticeDestination,
    private val engine: TunerEngine,
    private val settings: SettingsRepository,
    private val tunings: TuningRepository,
    private val coach: CoachRepository,
) : ViewModel() {

    private val _ui = MutableStateFlow(PracticeUi())
    val ui: StateFlow<PracticeUi> = _ui

    private var tracker: PracticeTracker? = null
    private var session: Job? = null

    init {
        viewModelScope.launch {
            val tuning = selectedTuning(settings.settings, tunings.tunings).first()
            val state = coach.state.first()
            val plan = buildPlan(tuning.strings)
            val tempo = when {
                args.tempo > 0 -> args.tempo
                plan.exercise != null -> state.skills[plan.exercise.id]?.tempo ?: plan.exercise.startTempo
                else -> 60
            }
            _ui.update { it.copy(phase = Phase.Ready, plan = plan, tempo = tempo) }
        }
    }

    private fun buildPlan(tuning: List<Int>): PracticePlan {
        val exercise = args.exerciseId?.let(ExerciseCatalog::byId)
        val spec: ExerciseSpec = exercise?.spec
            ?: ExerciseSpec.Pattern(args.scaleTypeId ?: "minor_pentatonic", args.position, "A")
        val root = when {
            args.rootPc in 0..11 -> NoteName.KEYS[args.rootPc]
            spec is ExerciseSpec.Pattern -> NoteName.parse(spec.defaultRoot)
            spec is ExerciseSpec.ChordCheck -> Chord.parse(spec.chord).root
            else -> null
        }
        val type = (spec as? ExerciseSpec.Pattern)?.let { ScaleTypes.byId(it.scaleTypeId) }
        val sequence = ExerciseNotes.sequence(spec, tuning, root)
        val title = exercise?.title ?: "$root ${type?.name} · shape ${args.position}"
        val subtitle = when (spec) {
            is ExerciseSpec.Pattern -> "Key of $root · ${sequence.size} notes"
            is ExerciseSpec.Spider -> "${sequence.size} notes"
            is ExerciseSpec.ChordCheck -> "${sequence.size} strings, one at a time · no rush, timing doesn't matter"
            else -> ""
        }
        val tip = exercise?.tip?.takeIf { it.isNotBlank() } ?: "One finger per fret. Let each note ring until the next."
        return PracticePlan(exercise, title, subtitle, ExerciseText.whatToDo(spec, root), tip, sequence, tuning.size, type, root, exercise?.notesPerBeat ?: 2)
    }

    fun setTempo(bpm: Int) = _ui.update { it.copy(tempo = bpm.coerceIn(40, 200)) }

    fun setOctaveLenient(on: Boolean) = _ui.update { it.copy(octaveLenient = on) }

    fun start() {
        val plan = _ui.value.plan ?: return
        val expected = plan.sequence.map { it.midi }
        val t = PracticeTracker(expected, octaveLenient = _ui.value.octaveLenient).also { tracker = it }
        _ui.update { it.copy(phase = Phase.Listening, index = 0, beat = 0, lastOutcome = null, lastHeardMidi = null, result = null, update = null, error = null) }

        session = viewModelScope.launch {
            val a4 = settings.settings.first().a4
            val detector = NoteEventDetector(a4)
            val metronome = launch {
                while (true) {
                    delay(60_000L / _ui.value.tempo)
                    _ui.update { it.copy(beat = it.beat + 1) }
                }
            }
            try {
                engine.results().first { result ->
                    val event = detector.process(result)
                    val feedback = event?.let(t::onEvent)
                    if (feedback != null) {
                        _ui.update { it.copy(index = t.index, lastOutcome = feedback.outcome, lastHeardMidi = feedback.event.midi) }
                    }
                    t.isComplete
                }
                metronome.cancel()
                finish()
            } catch (e: MicrophoneException) {
                metronome.cancel()
                _ui.update { it.copy(phase = Phase.Ready, error = e.reason) }
            }
        }
    }

    /** Stop early: the partial run still counts (score is scaled by progress). */
    fun stop() {
        session?.cancel()
        viewModelScope.launch { finish() }
    }

    private suspend fun finish() {
        val t = tracker ?: return
        tracker = null
        val plan = _ui.value.plan ?: return
        val result = t.result(HOP_SECONDS, plan.notesPerBeat)
        // Nothing played at all (e.g. opened by mistake): don't punish the learner model.
        val update = if (plan.exercise != null && result.correct > 0) {
            coach.record(plan.exercise, SessionOutcome.Listened(result))
        } else {
            null
        }
        _ui.update { it.copy(phase = Phase.Done, result = result, update = update, tempo = update?.tempoAfter ?: it.tempo) }
    }

    fun again() = _ui.update { it.copy(phase = Phase.Ready, result = null, update = null, index = 0, lastOutcome = null) }

    companion object {
        const val HOP_SECONDS = TunerEngine.HOP_SIZE / 44_100.0

        fun factory(args: PracticeDestination): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val c = (this[APPLICATION_KEY] as TunerApp).container
                PracticeViewModel(args, c.tunerEngine, c.settingsRepository, c.tuningRepository, c.coachRepository)
            }
        }
    }
}

package dev.yourname.tuner.ui.coach

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import dev.yourname.tuner.TunerApp
import dev.yourname.tuner.coach.CoachState
import dev.yourname.tuner.coach.DailyRoutine
import dev.yourname.tuner.coach.LearningPath
import dev.yourname.tuner.coach.PathProgress
import dev.yourname.tuner.coach.Placement
import dev.yourname.tuner.coach.RoutineAction
import dev.yourname.tuner.coach.RoutineItem
import java.time.Instant
import java.time.ZoneId
import dev.yourname.tuner.coach.Exercise
import dev.yourname.tuner.coach.ExerciseCatalog
import dev.yourname.tuner.coach.Recommendation
import dev.yourname.tuner.coach.SkillProfile
import dev.yourname.tuner.coach.Song
import dev.yourname.tuner.coach.SongCatalog
import dev.yourname.tuner.data.CoachRepository
import dev.yourname.tuner.dsp.Tuning
import dev.yourname.tuner.dsp.Tunings
import dev.yourname.tuner.data.selectedTuning
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** One row of the exercise list. */
data class ExerciseRow(val exercise: Exercise, val unlocked: Boolean, val mastery: Double?, val tempo: Int, val needs: List<String>)

data class CoachUi(
    val loading: Boolean = true,
    val profile: SkillProfile? = null,
    val plan: List<Recommendation> = emptyList(),
    val song: Song? = null,
    val tuning: Tuning = Tunings.STANDARD,
    val exercises: List<ExerciseRow> = emptyList(),
    /** Today's session, sized to the learner's daily time. */
    val routine: List<RoutineItem> = emptyList(),
    val path: PathProgress? = null,
    /** False until the level check was answered (it may have been skipped). */
    val hasLevelCheck: Boolean = true,
    val tips: List<String> = emptyList(),
    /** Keys of routine items already practised today (for the progress ring and ✓ marks). */
    val doneToday: Set<String> = emptySet(),
)

class CoachViewModel(
    private val repository: CoachRepository,
    tuning: Flow<Tuning>,
    private val writeScope: CoroutineScope,
) : ViewModel() {

    val ui: StateFlow<CoachUi> = combine(repository.state, tuning) { state, t -> build(state, t) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CoachUi())

    private fun build(state: CoachState, tuning: Tuning): CoachUi {
        val coach = repository.coach
        val time = repository.now()
        val profile = coach.profile(state, time)
        val standard = tuning.strings == Tunings.STANDARD.strings
        val routine = DailyRoutine.build(state, time, coach, standardTuning = standard)
        fun today(ms: Long?) = ms != null &&
            Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).toLocalDate().toEpochDay() == time.epochDay
        val doneToday = routine.filter { item ->
            when (val a = item.action) {
                RoutineAction.Tune -> false
                is RoutineAction.OpenLesson -> today(state.lessonsDone[a.lesson.id]) ||
                    a.lesson.exerciseId?.let { id -> state.skills[id]?.takeIf { it.sessions > 0 }?.lastPracticedMs }.let(::today)
                is RoutineAction.Start -> state.skills[a.exercise.id]?.takeIf { it.sessions > 0 }?.lastPracticedMs.let(::today)
            }
        }.map { it.key }.toSet()
        return CoachUi(
            loading = false,
            profile = profile,
            plan = coach.plan(state, time, standardTuning = standard),
            song = SongCatalog.suggest(state, tuning.id, profile.level, time.epochDay),
            tuning = tuning,
            routine = routine,
            doneToday = doneToday,
            path = LearningPath.progress(state),
            hasLevelCheck = state.learner != null,
            tips = state.learner?.let(Placement::tips).orEmpty(),
            exercises = ExerciseCatalog.ALL.map { e ->
                val record = state.skills[e.id]
                ExerciseRow(
                    exercise = e,
                    unlocked = coach.isUnlocked(state, e),
                    mastery = record?.mastery,
                    tempo = record?.tempo ?: e.startTempo,
                    needs = e.prerequisites
                        .filter { (state.skills[it]?.mastery ?: 0.0) < dev.yourname.tuner.coach.Coach.UNLOCK_MASTERY }
                        .mapNotNull { ExerciseCatalog.byId(it)?.title },
                )
            },
        )
    }

    fun skip(recommendation: Recommendation) {
        writeScope.launch { repository.skip(recommendation.exercise) }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val c = (this[APPLICATION_KEY] as TunerApp).container
                CoachViewModel(c.coachRepository, selectedTuning(c.settingsRepository.settings, c.tuningRepository.tunings), c.appScope)
            }
        }
    }
}

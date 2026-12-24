package io.github.yellomush.pickle.ui.coach

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import io.github.yellomush.pickle.TunerApp
import io.github.yellomush.pickle.coach.CoachState
import io.github.yellomush.pickle.coach.DailyRoutine
import io.github.yellomush.pickle.coach.LearningPath
import io.github.yellomush.pickle.coach.PathProgress
import io.github.yellomush.pickle.coach.Placement
import io.github.yellomush.pickle.coach.RoutineItem
import io.github.yellomush.pickle.coach.Exercise
import io.github.yellomush.pickle.coach.ExerciseCatalog
import io.github.yellomush.pickle.coach.Recommendation
import io.github.yellomush.pickle.coach.SkillProfile
import io.github.yellomush.pickle.coach.Song
import io.github.yellomush.pickle.coach.SongCatalog
import io.github.yellomush.pickle.data.CoachRepository
import io.github.yellomush.pickle.dsp.Tuning
import io.github.yellomush.pickle.dsp.Tunings
import io.github.yellomush.pickle.data.selectedTuning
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
    /** Keys of routine items already practised today (for the ✓ marks). */
    val doneToday: Set<String> = emptySet(),
    /** Points, goal, streak and week. */
    val today: TodayProgress? = null,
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
        val today = TodayProgress.of(state, routine, time)
        return CoachUi(
            loading = false,
            profile = profile,
            plan = coach.plan(state, time, standardTuning = standard),
            song = SongCatalog.suggest(state, tuning.id, profile.level, time.epochDay),
            tuning = tuning,
            routine = routine,
            doneToday = today.doneKeys,
            today = today,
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
                        .filter { (state.skills[it]?.mastery ?: 0.0) < io.github.yellomush.pickle.coach.Coach.UNLOCK_MASTERY }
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

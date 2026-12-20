package dev.yourname.tuner.ui.coach

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import dev.yourname.tuner.TunerApp
import dev.yourname.tuner.coach.CoachState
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
)

class CoachViewModel(private val repository: CoachRepository, tuning: Flow<Tuning>) : ViewModel() {

    val ui: StateFlow<CoachUi> = combine(repository.state, tuning) { state, t -> build(state, t) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CoachUi())

    private fun build(state: CoachState, tuning: Tuning): CoachUi {
        val coach = repository.coach
        val time = repository.now()
        val profile = coach.profile(state, time)
        val standard = tuning.strings == Tunings.STANDARD.strings
        return CoachUi(
            loading = false,
            profile = profile,
            plan = coach.plan(state, time, standardTuning = standard),
            song = SongCatalog.suggest(state, tuning.id, profile.level, time.epochDay),
            tuning = tuning,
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
        viewModelScope.launch { repository.skip(recommendation.exercise) }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val c = (this[APPLICATION_KEY] as TunerApp).container
                CoachViewModel(c.coachRepository, selectedTuning(c.settingsRepository.settings, c.tuningRepository.tunings))
            }
        }
    }
}

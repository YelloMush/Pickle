package io.github.yellomush.pickle.ui.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import io.github.yellomush.pickle.TunerApp
import io.github.yellomush.pickle.coach.ChangeSkill
import io.github.yellomush.pickle.coach.CoachState
import io.github.yellomush.pickle.coach.Experience
import io.github.yellomush.pickle.coach.LearnerProfile
import io.github.yellomush.pickle.coach.LearningPath
import io.github.yellomush.pickle.coach.PathProgress
import io.github.yellomush.pickle.coach.Placement
import io.github.yellomush.pickle.data.CoachRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class Question { Experience, Chords, Changes, Chart, Guitar, Goal, Time, Result }

data class OnboardingUi(
    val question: Question = Question.Experience,
    val answers: LearnerProfile = LearnerProfile(),
    /** Questions answered so far (to enable Next only once something is picked). */
    val answered: Set<Question> = emptySet(),
    /** Where these answers would start you (shown on the result page). */
    val preview: PathProgress? = null,
    val saving: Boolean = false,
)

/**
 * Seven short questions → [LearnerProfile] → [Placement]. Brand-new players skip the three
 * questions about chords, changes and charts: the answers are known.
 */
class OnboardingViewModel(private val repository: CoachRepository) : ViewModel() {
    private val _ui = MutableStateFlow(OnboardingUi())
    val ui: StateFlow<OnboardingUi> = _ui
    private var current: CoachState? = null

    init {
        viewModelScope.launch { current = repository.state.first() }
    }

    val steps: List<Question> get() = flow(_ui.value)

    /** All questions until "Never" is actually picked; then the chord questions drop out. */
    private fun flow(ui: OnboardingUi) = Question.entries.filter {
        val brandNew = Question.Experience in ui.answered && ui.answers.experience == Experience.Never
        !(brandNew && it in SKIPPED_FOR_NEW_PLAYERS)
    }

    fun answer(question: Question, transform: (LearnerProfile) -> LearnerProfile) =
        _ui.update { it.copy(answers = transform(it.answers), answered = it.answered + question) }

    fun next() {
        val ui = _ui.value
        val steps = flow(ui)
        val i = steps.indexOf(ui.question)
        val nextQuestion = steps.getOrNull(i + 1) ?: return
        val answers = if (ui.answers.experience == Experience.Never) {
            ui.answers.copy(knownChords = emptyList(), changes = ChangeSkill.NotYet, readsCharts = false)
        } else {
            ui.answers
        }
        val preview = if (nextQuestion == Question.Result) {
            LearningPath.progress(Placement.apply(current ?: CoachState(), answers, repository.now()))
        } else {
            null
        }
        _ui.update { it.copy(question = nextQuestion, answers = answers, preview = preview) }
    }

    /** False when already on the first question (the screen then leaves). */
    fun back(): Boolean {
        val steps = flow(_ui.value)
        val i = steps.indexOf(_ui.value.question)
        if (i <= 0) return false
        _ui.update { it.copy(question = steps[i - 1]) }
        return true
    }

    fun finish(onDone: () -> Unit) {
        _ui.update { it.copy(saving = true) }
        viewModelScope.launch {
            repository.saveLevelCheck(_ui.value.answers)
            onDone()
        }
    }

    fun skip(onDone: () -> Unit) {
        viewModelScope.launch {
            repository.skipLevelCheck()
            onDone()
        }
    }

    companion object {
        val SKIPPED_FOR_NEW_PLAYERS = setOf(Question.Chords, Question.Changes, Question.Chart)

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer { OnboardingViewModel((this[APPLICATION_KEY] as TunerApp).container.coachRepository) }
        }
    }
}

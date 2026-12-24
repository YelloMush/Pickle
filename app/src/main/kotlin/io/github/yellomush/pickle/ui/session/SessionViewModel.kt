package io.github.yellomush.pickle.ui.session

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import io.github.yellomush.pickle.TunerApp
import io.github.yellomush.pickle.coach.CoachState
import io.github.yellomush.pickle.coach.DailyRoutine
import io.github.yellomush.pickle.coach.Feed
import io.github.yellomush.pickle.coach.FeedCard
import io.github.yellomush.pickle.coach.LearningPath
import io.github.yellomush.pickle.coach.Lesson
import io.github.yellomush.pickle.coach.Momentum
import io.github.yellomush.pickle.coach.ReminderWindow
import io.github.yellomush.pickle.coach.RoutineItem
import io.github.yellomush.pickle.coach.XpEvent
import io.github.yellomush.pickle.data.CoachRepository
import io.github.yellomush.pickle.data.Settings
import io.github.yellomush.pickle.data.selectedTuning
import io.github.yellomush.pickle.dsp.Tuning
import io.github.yellomush.pickle.dsp.Tunings
import io.github.yellomush.pickle.ui.coach.TodayProgress
import io.github.yellomush.pickle.ui.coach.estimateXp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SessionStep(val item: RoutineItem, val number: Int, val done: Boolean, val earned: Int, val estimate: Int)

data class SessionUi(
    val loading: Boolean = true,
    val today: TodayProgress? = null,
    val steps: List<SessionStep> = emptyList(),
    /** Index into [steps] of the step to do next, or −1 when all are done. */
    val current: Int = -1,
    /** "Keep going" cards: shown once the goal is reached or all steps are done. */
    val feed: List<FeedCard> = emptyList(),
    val feedOpen: Boolean = false,
    /** Twice the goal reached: time to stop for today. */
    val capReached: Boolean = false,
    /** Points from the last couple of minutes, for the "+XP" banner after an exercise. */
    val recent: List<XpEvent> = emptyList(),
    /** Today's guitar moment (minute of day), when the reminder is on. */
    val momentMinute: Int? = null,
    val onTimeNow: Boolean = false,
    /** Today's lesson is done and the next one is open: offered at the top of "keep going". */
    val nextLesson: Lesson? = null,
)

/**
 * Today's guided session: the routine as a checklist with points, then a ranked "keep going"
 * feed that stops at twice the goal. Opening it checks in (streak freezes, on-time bonus).
 */
class SessionViewModel(
    private val repository: CoachRepository,
    settings: Flow<Settings>,
    tuning: Flow<Tuning>,
    writeScope: CoroutineScope,
) : ViewModel() {

    val ui: StateFlow<SessionUi> = combine(repository.state, tuning, settings) { state, t, s -> build(state, t, s.reminderWindow) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SessionUi())

    init {
        writeScope.launch { repository.checkIn(settings.first().reminderWindow) }
    }

    private fun build(state: CoachState, tuning: Tuning, window: ReminderWindow?): SessionUi {
        val time = repository.now()
        val standard = tuning.strings == Tunings.STANDARD.strings
        val routine = DailyRoutine.build(state, time, repository.coach, standardTuning = standard)
        val today = TodayProgress.of(state, routine, time)
        val steps = routine.mapIndexed { i, item ->
            SessionStep(item, i + 1, item.key in today.doneKeys, today.earned[item.key] ?: 0, item.estimateXp())
        }
        val allDone = steps.all { it.done }
        val path = LearningPath.progress(state)
        val todays = DailyRoutine.todaysLesson(state, time, path)
        val nextLesson = path.next?.takeIf { todays != null && todays.id in path.doneIds && it.id != todays.id }
        val feedOpen = today.goalReached || allDone
        return SessionUi(
            loading = false,
            today = today,
            steps = steps,
            current = steps.indexOfFirst { !it.done },
            feedOpen = feedOpen,
            feed = if (feedOpen) Feed.build(state, time, repository.coach, standard, exclude = routine.map { it.key }.toSet()) else emptyList(),
            capReached = Feed.capReached(state, time.epochDay),
            recent = state.xpLog.filter { it.day == time.epochDay && time.nowMs - it.atMs in 0..RECENT_MS },
            momentMinute = window?.let { Momentum.momentMinute(time.epochDay, it) },
            onTimeNow = window != null && Momentum.isOnTime(time, window),
            nextLesson = nextLesson,
        )
    }

    companion object {
        const val RECENT_MS = 3 * 60_000L

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val c = (this[APPLICATION_KEY] as TunerApp).container
                SessionViewModel(
                    c.coachRepository,
                    c.settingsRepository.settings,
                    selectedTuning(c.settingsRepository.settings, c.tuningRepository.tunings),
                    c.appScope,
                )
            }
        }
    }
}

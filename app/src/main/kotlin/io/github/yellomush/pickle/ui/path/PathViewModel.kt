package io.github.yellomush.pickle.ui.path

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import io.github.yellomush.pickle.TunerApp
import io.github.yellomush.pickle.coach.LearningPath
import io.github.yellomush.pickle.coach.Lesson
import io.github.yellomush.pickle.coach.PathProgress
import io.github.yellomush.pickle.coach.Stage
import io.github.yellomush.pickle.data.CoachRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class LessonUi(
    val lesson: Lesson? = null,
    val stage: Stage? = null,
    val done: Boolean = false,
    /** The lesson to suggest once this one is done. */
    val next: Lesson? = null,
    val progress: PathProgress? = null,
)

/** Shared by the lesson screen ([lessonId] set) and the whole-path screen ([lessonId] null). */
class PathViewModel(
    private val lessonId: String?,
    private val repository: CoachRepository,
    private val writeScope: CoroutineScope,
) : ViewModel() {

    val ui: StateFlow<LessonUi> = repository.state.map { state ->
        val progress = LearningPath.progress(state)
        val lesson = lessonId?.let(LearningPath::lesson)
        LessonUi(
            lesson = lesson,
            stage = lesson?.let { LearningPath.stageOf(it.id) },
            done = lesson != null && LearningPath.isDone(state, lesson),
            next = progress.next?.takeIf { it.id != lessonId },
            progress = progress,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LessonUi())

    fun markDone() {
        val id = lessonId ?: return
        writeScope.launch { repository.completeLesson(id) }
    }

    companion object {
        fun factory(lessonId: String?): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val c = (this[APPLICATION_KEY] as TunerApp).container
                PathViewModel(lessonId, c.coachRepository, c.appScope)
            }
        }
    }
}

package dev.yourname.tuner.ui.navigation

import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import dev.yourname.tuner.ui.theme.LocalTunerColors
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import dev.yourname.tuner.R
import dev.yourname.tuner.TunerApp
import dev.yourname.tuner.coach.Exercise
import dev.yourname.tuner.coach.Lesson
import dev.yourname.tuner.coach.LessonKind
import dev.yourname.tuner.coach.RoutineAction
import dev.yourname.tuner.ui.onboarding.OnboardingRoute
import dev.yourname.tuner.ui.path.LessonRoute
import dev.yourname.tuner.ui.path.PathRoute
import kotlinx.coroutines.flow.first
import dev.yourname.tuner.theory.NoteName
import dev.yourname.tuner.ui.coach.CoachRoute
import dev.yourname.tuner.ui.coach.ExercisesRoute
import dev.yourname.tuner.ui.explore.ExploreRoute
import dev.yourname.tuner.ui.practice.ChordDrillRoute
import dev.yourname.tuner.ui.practice.PracticeRoute
import dev.yourname.tuner.ui.settings.SettingsRoute
import dev.yourname.tuner.ui.settings.TuningEditorRoute
import dev.yourname.tuner.ui.theme.GradientBackground
import dev.yourname.tuner.ui.tuner.TunerRoute
import kotlinx.serialization.Serializable
import kotlin.reflect.KClass

// Type-safe destinations: the compiler checks every navigate() call.
@Serializable data object TunerDestination
@Serializable data object CoachDestination
@Serializable data object ExploreDestination
@Serializable data object ExercisesDestination
@Serializable data object SettingsDestination
@Serializable data object TuningEditorDestination
@Serializable data object PathDestination
@Serializable data class LessonDestination(val lessonId: String)

/** The level check. [redo] = opened from Settings, not on first launch. */
@Serializable data class OnboardingDestination(val redo: Boolean = false)

/** A listened session: a coach exercise ([exerciseId]) or free practice of a scale position. */
@Serializable
data class PracticeDestination(
    val exerciseId: String? = null,
    val scaleTypeId: String? = null,
    /** Pitch class of the key, −1 = the exercise's default. */
    val rootPc: Int = -1,
    val position: Int = 1,
    /** 0 = the coach's current tempo for this exercise. */
    val tempo: Int = 0,
)

/** Chord changes or progression play-along: a coach exercise or a free progression from Explore. */
@Serializable
data class ChordDrillDestination(
    val exerciseId: String? = null,
    val progressionId: String? = null,
    val keyPc: Int = -1,
    val tempo: Int = 0,
)

private data class Tab(val route: Any, val type: KClass<*>, val label: String, @DrawableRes val icon: Int)

// Tune sits in the middle of the bar: it's the first thing to do every session.
private val TABS = listOf(
    Tab(CoachDestination, CoachDestination::class, "Practice", R.drawable.ic_tab_coach),
    Tab(TunerDestination, TunerDestination::class, "Tune", R.drawable.ic_tab_tune),
    Tab(ExploreDestination, ExploreDestination::class, "Learn", R.drawable.ic_tab_explore),
)

/** Floating dark pill with three tabs; the selected one sits on its own pastel disc. */
@Composable
private fun FloatingTabBar(isSelected: (Tab) -> Boolean, onSelect: (Tab) -> Unit) {
    val c = LocalTunerColors.current
    val bar = if (c.isDark) Color(0xFF1C1C1C) else c.ink
    val accents = listOf(c.pastel.lilac, c.pastel.yellow, c.pastel.mint)
    Box(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 24.dp, vertical = 10.dp)) {
        Row(
            Modifier.fillMaxWidth().height(72.dp).clip(CircleShape).background(bar).selectableGroup().padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TABS.forEachIndexed { i, tab ->
                val selected = isSelected(tab)
                val disc by animateColorAsState(if (selected) accents[i] else Color.Transparent, label = "tab")
                Column(
                    Modifier.weight(1f).clip(CircleShape).selectable(selected = selected, role = Role.Tab) { onSelect(tab) }.padding(vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(Modifier.size(width = 52.dp, height = 34.dp).clip(CircleShape).background(disc), contentAlignment = Alignment.Center) {
                        Icon(
                            painterResource(tab.icon),
                            contentDescription = null,
                            tint = if (selected) c.ink else Color.White.copy(alpha = 0.75f),
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    Text(
                        tab.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (selected) accents[i] else Color.White.copy(alpha = 0.75f),
                    )
                }
            }
        }
    }
}

fun NavHostController.startExercise(exercise: Exercise, tempo: Int, root: NoteName?) {
    val route: Any = if (exercise.isListened) {
        PracticeDestination(exerciseId = exercise.id, rootPc = root?.pitchClass ?: -1, tempo = tempo)
    } else {
        ChordDrillDestination(exerciseId = exercise.id, tempo = tempo)
    }
    navigate(route) { launchSingleTop = true }
}

/** Practice lessons go straight to their exercise; the others open the lesson screen. */
fun NavHostController.openLesson(lesson: Lesson) {
    val exercise = lesson.exercise
    if (lesson.kind == LessonKind.Practice && exercise != null) {
        startExercise(exercise, tempo = 0, root = null)
    } else {
        navigate(LessonDestination(lesson.id)) { launchSingleTop = true }
    }
}

fun NavHostController.openTab(route: Any) {
    // The Tune tab is the root: going back to it is just popping everything above it.
    if (route == TunerDestination) {
        popBackStack(graph.findStartDestination().id, inclusive = false)
        return
    }
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

fun NavHostController.run(action: RoutineAction) = when (action) {
    RoutineAction.Tune -> openTab(TunerDestination)
    is RoutineAction.OpenLesson -> openLesson(action.lesson)
    is RoutineAction.Start -> startExercise(action.exercise, action.tempo, action.root)
}

@Composable
fun TunerNavHost() {
    val coach = (LocalContext.current.applicationContext as TunerApp).container.coachRepository
    // The first read decides whether to show the level check; null while DataStore loads (a few ms).
    val onboarded by produceState<Boolean?>(null) { value = coach.state.first().onboarded }
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val destination = entry?.destination
    val showBar = destination != null && TABS.any { destination.hasRoute(it.type) }

    // Shown once per process at most; after that the stored flag decides on the next launch.
    var levelCheckShown by rememberSaveable { mutableStateOf(false) }
    fun afterLevelCheck() = nav.navigate(CoachDestination) {
        popUpTo(nav.graph.findStartDestination().id)
        launchSingleTop = true
    }

    GradientBackground {
        if (onboarded == null) return@GradientBackground
        Scaffold(
            containerColor = Color.Transparent,
            // Each screen handles its own top inset; this Scaffold only reserves room for the bar.
            contentWindowInsets = WindowInsets(0),
            bottomBar = {
                if (showBar) {
                    FloatingTabBar(isSelected = { destination?.hasRoute(it.type) == true }, onSelect = { nav.openTab(it.route) })
                }
            },
        ) { padding ->
            NavHost(
                navController = nav,
                startDestination = TunerDestination,
                modifier = Modifier.padding(padding).consumeWindowInsets(padding),
            ) {
                composable<TunerDestination> {
                    // Runs once the graph exists (inside the NavHost), so navigate() is safe here.
                    if (onboarded == false && !levelCheckShown) {
                        LaunchedEffect(Unit) {
                            levelCheckShown = true
                            nav.navigate(OnboardingDestination()) { launchSingleTop = true }
                        }
                    }
                    TunerRoute(onOpenSettings = { nav.navigate(SettingsDestination) { launchSingleTop = true } })
                }
                composable<CoachDestination> {
                    CoachRoute(
                        onRoutine = nav::run,
                        onOpenLesson = nav::openLesson,
                        onOpenPath = { nav.navigate(PathDestination) { launchSingleTop = true } },
                        onLevelCheck = { nav.navigate(OnboardingDestination(redo = true)) { launchSingleTop = true } },
                        onAllExercises = { nav.navigate(ExercisesDestination) { launchSingleTop = true } },
                        onOpenSettings = { nav.navigate(SettingsDestination) { launchSingleTop = true } },
                    )
                }
                composable<PathDestination> {
                    PathRoute(onBack = { nav.navigateUp() }, onOpenLesson = nav::openLesson)
                }
                composable<LessonDestination> { backStackEntry ->
                    val args: LessonDestination = backStackEntry.toRoute()
                    LessonRoute(
                        lessonId = args.lessonId,
                        onBack = { nav.navigateUp() },
                        onOpenLesson = { next ->
                            nav.popBackStack()
                            nav.openLesson(next)
                        },
                        onStartExercise = { nav.startExercise(it, tempo = 0, root = null) },
                        onOpenTuner = { nav.openTab(TunerDestination) },
                    )
                }
                composable<OnboardingDestination> { backStackEntry ->
                    val args: OnboardingDestination = backStackEntry.toRoute()
                    OnboardingRoute(
                        redo = args.redo,
                        onFinished = ::afterLevelCheck,
                        onCancel = { nav.navigateUp() },
                    )
                }
                composable<ExploreDestination> {
                    ExploreRoute(
                        onPractice = { scaleId, rootPc, position ->
                            nav.navigate(PracticeDestination(scaleTypeId = scaleId, rootPc = rootPc, position = position))
                        },
                        onPlayProgression = { progressionId, keyPc ->
                            nav.navigate(ChordDrillDestination(progressionId = progressionId, keyPc = keyPc))
                        },
                        onOpenSettings = { nav.navigate(SettingsDestination) { launchSingleTop = true } },
                    )
                }
                composable<ExercisesDestination> {
                    ExercisesRoute(
                        onBack = { nav.navigateUp() },
                        onStart = { exercise, tempo, root -> nav.startExercise(exercise, tempo, root) },
                    )
                }
                composable<PracticeDestination> { backStackEntry ->
                    PracticeRoute(args = backStackEntry.toRoute(), onBack = { nav.navigateUp() })
                }
                composable<ChordDrillDestination> { backStackEntry ->
                    ChordDrillRoute(args = backStackEntry.toRoute(), onBack = { nav.navigateUp() })
                }
                composable<SettingsDestination> {
                    SettingsRoute(
                        onBack = { nav.navigateUp() },
                        onAddTuning = { nav.navigate(TuningEditorDestination) { launchSingleTop = true } },
                        onLevelCheck = { nav.navigate(OnboardingDestination(redo = true)) { launchSingleTop = true } },
                    )
                }
                composable<TuningEditorDestination> {
                    TuningEditorRoute(onDone = { nav.navigateUp() })
                }
            }
        }
    }
}

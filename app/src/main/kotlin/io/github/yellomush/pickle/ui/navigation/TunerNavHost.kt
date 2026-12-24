package io.github.yellomush.pickle.ui.navigation

import androidx.compose.ui.unit.IntOffset
import io.github.yellomush.pickle.ui.session.SessionRoute
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import io.github.yellomush.pickle.ui.components.GlassState
import io.github.yellomush.pickle.ui.components.LocalBottomBarInset
import io.github.yellomush.pickle.ui.components.glassBackdrop
import io.github.yellomush.pickle.ui.components.glassSource
import io.github.yellomush.pickle.ui.components.rememberGlassState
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
import io.github.yellomush.pickle.ui.theme.LocalTunerColors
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
import io.github.yellomush.pickle.R
import io.github.yellomush.pickle.TunerApp
import io.github.yellomush.pickle.coach.Exercise
import io.github.yellomush.pickle.coach.Lesson
import io.github.yellomush.pickle.coach.LessonKind
import io.github.yellomush.pickle.coach.RoutineAction
import io.github.yellomush.pickle.ui.onboarding.OnboardingRoute
import io.github.yellomush.pickle.ui.path.LessonRoute
import io.github.yellomush.pickle.ui.path.PathRoute
import kotlinx.coroutines.flow.first
import io.github.yellomush.pickle.theory.NoteName
import io.github.yellomush.pickle.ui.coach.CoachRoute
import io.github.yellomush.pickle.ui.coach.ExercisesRoute
import io.github.yellomush.pickle.ui.explore.ExploreRoute
import io.github.yellomush.pickle.ui.practice.ChordDrillRoute
import io.github.yellomush.pickle.ui.practice.PracticeRoute
import io.github.yellomush.pickle.ui.settings.SettingsRoute
import io.github.yellomush.pickle.ui.settings.TuningEditorRoute
import io.github.yellomush.pickle.ui.theme.GradientBackground
import io.github.yellomush.pickle.ui.tuner.TunerRoute
import kotlinx.serialization.Serializable
import kotlin.reflect.KClass

// Type-safe destinations: the compiler checks every navigate() call.
@Serializable data object TunerDestination
@Serializable data object CoachDestination
@Serializable data object ExploreDestination
@Serializable data object ExercisesDestination
@Serializable data object SettingsDestination

/** Today's guided session: checklist, points, then the "keep going" feed. */
@Serializable data object SessionDestination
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

private val BarHeight = 64.dp
private val BarMargin = 12.dp

/**
 * Floating glass capsule: the screen shows through, blurred ([glassBackdrop]), under a light tint.
 * A lighter "lens" pill slides to the selected tab with a soft spring.
 */
@Composable
private fun GlassTabBar(glass: GlassState, selectedIndex: Int, onSelect: (Tab) -> Unit, modifier: Modifier = Modifier) {
    val c = LocalTunerColors.current
    val onSurface = MaterialTheme.colorScheme.onSurface
    val shape = CircleShape
    // Without blur (Android 11 and older) the tint has to do all the work, so it's more opaque.
    val tintAlpha = if (GlassState.blurSupported) 0.55f else 0.9f
    val tint = if (c.isDark) Color(0xFF1E1E1E).copy(alpha = tintAlpha) else Color.White.copy(alpha = tintAlpha)
    val rim = if (c.isDark) {
        Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.22f), Color.White.copy(alpha = 0.04f)))
    } else {
        Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.95f), Color.White.copy(alpha = 0.35f)))
    }
    val lens = if (c.isDark) Color.White.copy(alpha = 0.14f) else onSurface.copy(alpha = 0.07f)
    val lensPosition by animateFloatAsState(
        selectedIndex.coerceAtLeast(0).toFloat(),
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 380f),
        label = "lens",
    )

    Box(modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 28.dp, vertical = BarMargin)) {
        BoxWithConstraints(
            Modifier.fillMaxWidth().height(BarHeight)
                .shadow(18.dp, shape, ambientColor = Color.Black.copy(alpha = 0.18f), spotColor = Color.Black.copy(alpha = 0.18f))
                .clip(shape)
                .glassBackdrop(glass, base = c.backgroundGradient.first())
                .background(tint)
                .border(1.dp, rim, shape)
                .padding(5.dp),
        ) {
            val slot = maxWidth / TABS.size
            if (selectedIndex >= 0) {
                Box(
                    Modifier.offset { IntOffset((slot * lensPosition).roundToPx(), 0) }.width(slot).fillMaxHeight().clip(shape).background(lens),
                )
            }
            Row(Modifier.fillMaxSize().selectableGroup(), verticalAlignment = Alignment.CenterVertically) {
                TABS.forEachIndexed { i, tab ->
                    val selected = i == selectedIndex
                    val color by animateColorAsState(if (selected) onSurface else onSurface.copy(alpha = 0.55f), label = "tab")
                    Column(
                        Modifier.weight(1f).fillMaxHeight().clip(shape)
                            .selectable(selected = selected, role = Role.Tab) { onSelect(tab) },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(painterResource(tab.icon), contentDescription = null, tint = color, modifier = Modifier.size(22.dp))
                        Text(tab.label, style = MaterialTheme.typography.labelSmall, color = color)
                    }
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
fun TunerNavHost(openSession: Boolean = false, onSessionOpened: () -> Unit = {}) {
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

    val glass = rememberGlassState()
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val barInset = if (showBar) BarHeight + BarMargin * 2 + navBarBottom else 0.dp
    val selectedIndex = TABS.indexOfFirst { destination?.hasRoute(it.type) == true }

    GradientBackground {
        if (onboarded == null) return@GradientBackground
        // No Scaffold bottom bar: the content runs under the floating glass bar, and tab screens
        // add [LocalBottomBarInset] to their own bottom padding.
        Box(Modifier.fillMaxSize()) {
            CompositionLocalProvider(LocalBottomBarInset provides barInset) {
            NavHost(
                navController = nav,
                startDestination = TunerDestination,
                modifier = Modifier.fillMaxSize().glassSource(glass),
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
                        onOpenSession = { nav.navigate(SessionDestination) { launchSingleTop = true } },
                    )
                }
                composable<SessionDestination> {
                    SessionRoute(
                        onBack = { nav.navigateUp() },
                        onRun = nav::run,
                        onStartFeed = { card -> nav.startExercise(card.exercise, card.tempo, root = null) },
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
            // From the guitar-moment notification: open today's session once the graph is ready
            // (not over the first-launch level check).
            LaunchedEffect(openSession, onboarded) {
                if (openSession && onboarded == true) {
                    nav.currentBackStackEntryFlow.first()
                    nav.openTab(CoachDestination)
                    nav.navigate(SessionDestination) { launchSingleTop = true }
                    onSessionOpened()
                }
            }
            if (showBar) {
                GlassTabBar(glass, selectedIndex, onSelect = { nav.openTab(it.route) }, Modifier.align(Alignment.BottomCenter))
            }
        }
    }
}

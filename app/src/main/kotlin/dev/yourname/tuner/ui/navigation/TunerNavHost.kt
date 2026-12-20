package dev.yourname.tuner.ui.navigation

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import dev.yourname.tuner.coach.Exercise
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

private val TABS = listOf(
    Tab(TunerDestination, TunerDestination::class, "Tune", R.drawable.ic_tab_tune),
    Tab(CoachDestination, CoachDestination::class, "Practice", R.drawable.ic_tab_coach),
    Tab(ExploreDestination, ExploreDestination::class, "Learn", R.drawable.ic_tab_explore),
)

fun NavHostController.startExercise(exercise: Exercise, tempo: Int, root: NoteName?) {
    val route: Any = if (exercise.isListened) {
        PracticeDestination(exerciseId = exercise.id, rootPc = root?.pitchClass ?: -1, tempo = tempo)
    } else {
        ChordDrillDestination(exerciseId = exercise.id, tempo = tempo)
    }
    navigate(route) { launchSingleTop = true }
}

@Composable
fun TunerNavHost() {
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val destination = entry?.destination
    val showBar = destination == null || TABS.any { destination.hasRoute(it.type) }

    GradientBackground {
        Scaffold(
            containerColor = Color.Transparent,
            // Each screen handles its own top inset; this Scaffold only reserves room for the bar.
            contentWindowInsets = WindowInsets(0),
            bottomBar = {
                if (showBar) {
                    NavigationBar(containerColor = Color.Transparent) {
                        TABS.forEach { tab ->
                            NavigationBarItem(
                                selected = destination?.hasRoute(tab.type) == true,
                                onClick = {
                                    nav.navigate(tab.route) {
                                        popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = { Icon(painterResource(tab.icon), contentDescription = null) },
                                label = { Text(tab.label) },
                            )
                        }
                    }
                }
            },
        ) { padding ->
            NavHost(
                navController = nav,
                startDestination = TunerDestination,
                modifier = Modifier.padding(padding).consumeWindowInsets(padding),
            ) {
                composable<TunerDestination> {
                    TunerRoute(onOpenSettings = { nav.navigate(SettingsDestination) { launchSingleTop = true } })
                }
                composable<CoachDestination> {
                    CoachRoute(
                        onStart = { rec -> nav.startExercise(rec.exercise, rec.tempo, rec.root) },
                        onAllExercises = { nav.navigate(ExercisesDestination) { launchSingleTop = true } },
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
                    )
                }
                composable<TuningEditorDestination> {
                    TuningEditorRoute(onDone = { nav.navigateUp() })
                }
            }
        }
    }
}

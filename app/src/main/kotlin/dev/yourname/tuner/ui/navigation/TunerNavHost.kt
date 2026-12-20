package dev.yourname.tuner.ui.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import dev.yourname.tuner.ui.settings.SettingsRoute
import dev.yourname.tuner.ui.settings.TuningEditorRoute
import dev.yourname.tuner.ui.tuner.TunerRoute
import kotlinx.serialization.Serializable

// Type-safe destinations: the compiler checks every navigate() call.
@Serializable data object TunerDestination
@Serializable data object SettingsDestination
@Serializable data object TuningEditorDestination

@Composable
fun TunerNavHost() {
    val nav = rememberNavController()
    NavHost(navController = nav, startDestination = TunerDestination) {
        composable<TunerDestination> {
            TunerRoute(onOpenSettings = { nav.navigate(SettingsDestination) { launchSingleTop = true } })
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

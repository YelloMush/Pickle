package io.github.yellomush.pickle

import android.content.Intent
import android.os.Bundle
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.yellomush.pickle.reminder.GuitarMoment
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.yellomush.pickle.data.Settings
import io.github.yellomush.pickle.ui.navigation.TunerNavHost
import io.github.yellomush.pickle.ui.theme.TunerTheme

class MainActivity : ComponentActivity() {
    /** Set when opened from the guitar-moment notification; consumed once the session screen is shown. */
    private var openSession by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) openSession = intent.getBooleanExtra(GuitarMoment.EXTRA_OPEN_SESSION, false)
        val settingsFlow = (application as TunerApp).container.settingsRepository.settings
        setContent {
            val settings by settingsFlow.collectAsStateWithLifecycle(initialValue = Settings())
            TunerTheme(themeMode = settings.themeMode) {
                TunerNavHost(openSession = openSession, onSessionOpened = { openSession = false })
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.getBooleanExtra(GuitarMoment.EXTRA_OPEN_SESSION, false)) openSession = true
    }
}

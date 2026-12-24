package io.github.yellomush.pickle

import android.app.Application
import io.github.yellomush.pickle.di.AppContainer
import io.github.yellomush.pickle.reminder.GuitarMoment
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class TunerApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        // Book (or cancel) the daily guitar moment now and whenever its settings change.
        container.appScope.launch {
            container.settingsRepository.settings.map { it.reminderWindow }.distinctUntilChanged().collect { window ->
                GuitarMoment.schedule(this@TunerApp, window)
            }
        }
    }
}

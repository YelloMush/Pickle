package io.github.yellomush.pickle.di

import android.content.Context
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.dataStoreFile
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStoreFile
import io.github.yellomush.pickle.audio.AudioCapture
import io.github.yellomush.pickle.audio.AudioRecordCapture
import io.github.yellomush.pickle.coach.CoachState
import io.github.yellomush.pickle.data.CoachRepository
import io.github.yellomush.pickle.data.CoachStateSerializer
import io.github.yellomush.pickle.data.SettingsRepository
import io.github.yellomush.pickle.data.TuningRepository
import io.github.yellomush.pickle.domain.TunerEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/**
 * Manual dependency injection: every app-wide object is created here, once.
 * Hilt would generate the same wiring; writing it out keeps it readable.
 */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    /**
     * For writes the user has already committed to (e.g. "save tuning", then the screen closes):
     * they must outlive the ViewModel that started them, so they don't run in viewModelScope.
     */
    val appScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    // Exactly one DataStore per file in the process: two instances on one file would corrupt it.
    private val dataStore = PreferenceDataStoreFactory.create(
        corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
        produceFile = { appContext.preferencesDataStoreFile("settings") },
    )

    private val coachStore = DataStoreFactory.create(
        serializer = CoachStateSerializer,
        corruptionHandler = ReplaceFileCorruptionHandler { CoachState() },
        produceFile = { appContext.dataStoreFile("coach.json") },
    )

    val settingsRepository = SettingsRepository(dataStore)
    val tuningRepository = TuningRepository(dataStore)
    val coachRepository = CoachRepository(coachStore)

    private val audioCapture: AudioCapture = AudioRecordCapture(appContext)
    val tunerEngine = TunerEngine(audioCapture)
}

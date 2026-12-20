package dev.yourname.tuner.di

import android.content.Context
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.dataStoreFile
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStoreFile
import dev.yourname.tuner.audio.AudioCapture
import dev.yourname.tuner.audio.AudioRecordCapture
import dev.yourname.tuner.coach.CoachState
import dev.yourname.tuner.data.CoachRepository
import dev.yourname.tuner.data.CoachStateSerializer
import dev.yourname.tuner.data.SettingsRepository
import dev.yourname.tuner.data.TuningRepository
import dev.yourname.tuner.domain.TunerEngine

/**
 * Manual dependency injection: every app-wide object is created here, once.
 * Hilt would generate the same wiring; writing it out keeps it readable.
 */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext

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

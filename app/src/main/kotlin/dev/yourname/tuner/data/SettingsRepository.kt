package dev.yourname.tuner.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import dev.yourname.tuner.dsp.NoteMath
import dev.yourname.tuner.dsp.Tunings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.io.IOException

enum class ThemeMode { System, Light, Dark }

data class Settings(
    val a4: Double = NoteMath.DEFAULT_A4,
    val themeMode: ThemeMode = ThemeMode.System,
    val tuningId: String = Tunings.STANDARD.id,
)

class SettingsRepository(private val dataStore: DataStore<Preferences>) {

    /** Never fails: an unreadable file falls back to defaults instead of crashing the UI. */
    val settings: Flow<Settings> = dataStore.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .map { prefs ->
            Settings(
                a4 = (prefs[A4] ?: NoteMath.DEFAULT_A4).coerceIn(NoteMath.A4_RANGE),
                themeMode = prefs[THEME]?.let { name -> ThemeMode.entries.firstOrNull { it.name == name } }
                    ?: ThemeMode.System,
                tuningId = prefs[TUNING_ID] ?: Tunings.STANDARD.id,
            )
        }
        .distinctUntilChanged()

    suspend fun setA4(a4: Double) {
        dataStore.edit { it[A4] = a4.coerceIn(NoteMath.A4_RANGE) }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        dataStore.edit { it[THEME] = mode.name }
    }

    suspend fun setTuning(id: String) {
        dataStore.edit { it[TUNING_ID] = id }
    }

    private companion object {
        val A4 = doublePreferencesKey("a4_hz")
        val THEME = stringPreferencesKey("theme_mode")
        val TUNING_ID = stringPreferencesKey("tuning_id")
    }
}

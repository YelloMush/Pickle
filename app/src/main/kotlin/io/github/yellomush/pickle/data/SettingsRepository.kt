package io.github.yellomush.pickle.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import io.github.yellomush.pickle.coach.ReminderWindow
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import io.github.yellomush.pickle.dsp.NoteMath
import io.github.yellomush.pickle.dsp.Tunings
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
    /** Daily "guitar moment": one reminder at a random minute inside [reminderStart, reminderEnd). */
    val reminderOn: Boolean = false,
    val reminderStart: Int = 18 * 60,
    val reminderEnd: Int = 21 * 60,
) {
    val reminderWindow: ReminderWindow?
        get() = if (reminderOn) ReminderWindow(reminderStart, reminderEnd) else null
}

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
                reminderOn = prefs[REMINDER_ON] ?: false,
                reminderStart = (prefs[REMINDER_START] ?: 18 * 60).coerceIn(0, 24 * 60 - MIN_WINDOW),
                reminderEnd = (prefs[REMINDER_END] ?: 21 * 60).coerceIn((prefs[REMINDER_START] ?: 18 * 60) + MIN_WINDOW, 24 * 60),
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

    suspend fun setReminder(on: Boolean) {
        dataStore.edit { it[REMINDER_ON] = on }
    }

    /** Window of at least [MIN_WINDOW] minutes; the end is pushed later if needed. */
    suspend fun setReminderWindow(start: Int, end: Int) {
        val s = start.coerceIn(0, 24 * 60 - MIN_WINDOW)
        dataStore.edit {
            it[REMINDER_START] = s
            it[REMINDER_END] = end.coerceIn(s + MIN_WINDOW, 24 * 60)
        }
    }

    companion object {
        const val MIN_WINDOW = 30
        private val REMINDER_ON = booleanPreferencesKey("reminder_on")
        private val REMINDER_START = intPreferencesKey("reminder_start_min")
        private val REMINDER_END = intPreferencesKey("reminder_end_min")
        private val A4 = doublePreferencesKey("a4_hz")
        private val THEME = stringPreferencesKey("theme_mode")
        private val TUNING_ID = stringPreferencesKey("tuning_id")
    }
}

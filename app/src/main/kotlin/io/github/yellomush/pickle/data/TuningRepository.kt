package io.github.yellomush.pickle.data

import android.util.Log
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import io.github.yellomush.pickle.dsp.Tuning
import io.github.yellomush.pickle.dsp.Tunings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.io.IOException
import java.util.UUID

/**
 * Built-in presets plus user tunings. Custom tunings are a small list with no queries,
 * so they are stored as one JSON string in DataStore. Room would be overkill.
 */
class TuningRepository(private val dataStore: DataStore<Preferences>) {

    private val json = Json { ignoreUnknownKeys = true }

    val tunings: Flow<List<Tuning>> = dataStore.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .map { Tunings.PRESETS + decode(it[CUSTOM_TUNINGS]) }
        .distinctUntilChanged()

    suspend fun addCustom(name: String, strings: List<Int>): Tuning {
        val tuning = Tuning(
            id = "custom_${UUID.randomUUID()}",
            name = name.trim(),
            strings = strings,
            isCustom = true,
        )
        dataStore.edit { prefs -> prefs[CUSTOM_TUNINGS] = encode(decode(prefs[CUSTOM_TUNINGS]) + tuning) }
        return tuning
    }

    suspend fun deleteCustom(id: String) {
        dataStore.edit { prefs ->
            prefs[CUSTOM_TUNINGS] = encode(decode(prefs[CUSTOM_TUNINGS]).filterNot { it.id == id })
        }
    }

    private fun decode(raw: String?): List<Tuning> {
        if (raw.isNullOrEmpty()) return emptyList()
        return try {
            json.decodeFromString<List<TuningDto>>(raw).mapNotNull { dto ->
                // Skip individual invalid entries rather than losing the whole list.
                runCatching { Tuning(dto.id, dto.name, dto.strings, isCustom = true) }.getOrNull()
            }
        } catch (e: SerializationException) {
            Log.w(TAG, "Discarding unreadable custom tunings", e)
            emptyList()
        } catch (e: IllegalArgumentException) {
            Log.w(TAG, "Discarding unreadable custom tunings", e)
            emptyList()
        }
    }

    private fun encode(tunings: List<Tuning>): String =
        json.encodeToString(tunings.map { TuningDto(it.id, it.name, it.strings) })

    /** Storage format, kept separate from the domain model so :core:dsp needs no serialization. */
    @Serializable
    private data class TuningDto(val id: String, val name: String, val strings: List<Int>)

    private companion object {
        const val TAG = "TuningRepository"
        val CUSTOM_TUNINGS = stringPreferencesKey("custom_tunings_json")
    }
}

/** The tuning selected in settings; a deleted custom tuning falls back to Standard. */
fun selectedTuning(settings: Flow<Settings>, tunings: Flow<List<Tuning>>): Flow<Tuning> =
    combine(settings, tunings) { s, all -> all.firstOrNull { it.id == s.tuningId } ?: Tunings.STANDARD }

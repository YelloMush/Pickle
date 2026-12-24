package io.github.yellomush.pickle.dsp

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.math.abs

/**
 * A tuning is stored as MIDI note numbers, from the lowest string to the highest, not as Hz.
 * Frequencies are derived on demand, so they always follow the current A4 calibration.
 */
data class Tuning(
    val id: String,
    val name: String,
    val strings: List<Int>,
    val isCustom: Boolean = false,
) {
    init {
        require(id.isNotBlank()) { "id must not be blank" }
        require(strings.isNotEmpty()) { "a tuning needs at least one string" }
        require(strings.all { it in 0..127 }) { "MIDI notes must be in 0..127: $strings" }
    }

    fun frequencies(a4: Double = NoteMath.DEFAULT_A4): List<Double> =
        strings.map { NoteMath.frequencyOf(it, a4) }

    /** Index of the string whose target pitch is closest to [frequency], measured in cents. */
    fun closestStringIndex(frequency: Double, a4: Double = NoteMath.DEFAULT_A4): Int =
        strings.indices.minBy { abs(NoteMath.cents(frequency, NoteMath.frequencyOf(strings[it], a4))) }
}

/**
 * The preset tunings, read from content/tunings.json. Each entry lists its notes from the
 * thickest string to the thinnest, e.g. ["E2", "A2", "D3", "G3", "B3", "E4"].
 */
object Tunings {
    @Serializable
    private class File(val tunings: List<Entry>)

    @Serializable
    private class Entry(val id: String, val name: String, val notes: List<String>)

    val PRESETS: List<Tuning> = load()

    val STANDARD: Tuning = byId("standard")
    val DROP_D: Tuning = byId("drop_d")
    val DADGAD: Tuning = byId("dadgad")
    val OPEN_G: Tuning = byId("open_g")
    val HALF_STEP_DOWN: Tuning = byId("half_step_down")

    fun byId(id: String): Tuning = PRESETS.firstOrNull { it.id == id } ?: error("content/tunings.json has no tuning \"$id\"")

    private fun load(): List<Tuning> {
        val path = "/content/tunings.json"
        val text = Tunings::class.java.getResourceAsStream(path)?.bufferedReader()?.use { it.readText() }
            ?: error("$path is missing from the build")
        val file = try {
            Json.decodeFromString<File>(text)
        } catch (e: Exception) {
            throw IllegalStateException("content/tunings.json: ${e.message}", e)
        }
        val tunings = file.tunings.mapIndexed { i, t ->
            try {
                Tuning(t.id, t.name, t.notes.map(NoteMath::parseNote))
            } catch (e: IllegalArgumentException) {
                throw IllegalStateException("content/tunings.json, tuning #${i + 1} (\"${t.id}\"): ${e.message}", e)
            }
        }
        val dupes = tunings.groupBy { it.id }.filterValues { it.size > 1 }.keys
        check(dupes.isEmpty()) { "content/tunings.json: duplicate ids $dupes" }
        return tunings
    }
}

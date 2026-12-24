package io.github.yellomush.pickle.coach

import io.github.yellomush.pickle.theory.Chord
import kotlin.math.abs

/**
 * A song to learn: information only. No tabs or lyrics are bundled (copyright).
 * [chords] are display strings; [coreChords] are the parseable ones used for skill matching.
 *
 * The list lives in content/songs.json. It was written from general knowledge, so corrections
 * to tunings and chord sets of well-known recordings are welcome.
 */
data class Song(
    val title: String,
    val artist: String,
    val tuningId: String,
    val difficulty: Int,
    val chords: String,
    val coreChords: List<String>,
    val techniques: String,
    val capo: Int = 0,
)

object SongCatalog {
    /** From content/songs.json. */
    val ALL: List<Song> = ContentFiles.read<SongsFile>("songs.json").songs.mapIndexed { i, d ->
        ContentFiles.at("content/songs.json, song #${i + 1} (\"${d.title}\")") { d.toSong() }
    }

    /**
     * Picks a song for the tuning you just tuned to, matched to your level and to the chords
     * you've practised. Rotates daily among the best few so the suggestion stays fresh.
     */
    fun suggest(state: CoachState, tuningId: String, level: Int, epochDay: Long): Song? {
        val known = (ExerciseCatalog.ALL + ExerciseCatalog.PATH)
            .filter { (state.skills[it.id]?.mastery ?: 0.0) >= 0.5 }
            .flatMap { ExerciseCatalog.chordsOf(it) }
            .map { it.name }
            .toSet()
        val ranked = ALL.filter { it.tuningId == tuningId }.sortedByDescending { song ->
            val chordsKnown = song.coreChords.count { Chord.parse(it).name in known }
            val chordFit = if (song.coreChords.isEmpty()) 0.5 else chordsKnown.toDouble() / song.coreChords.size
            chordFit - abs(song.difficulty - (level + 1)) * 0.3
        }
        if (ranked.isEmpty()) return null
        val top = ranked.take(3)
        return top[Math.floorMod(epochDay, top.size.toLong()).toInt()]
    }
}

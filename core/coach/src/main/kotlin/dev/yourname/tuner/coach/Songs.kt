package dev.yourname.tuner.coach

import dev.yourname.tuner.theory.Chord
import kotlin.math.abs

/**
 * A song to learn: information only. No tabs or lyrics are bundled (copyright).
 * [chords] are display strings; [coreChords] are the parseable ones used for skill matching.
 *
 * The catalogue was written from general knowledge and should be double-checked
 * (tunings and chord sets of well-known recordings).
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
    val ALL: List<Song> = listOf(
        // Standard tuning
        Song("Knockin' on Heaven's Door", "Bob Dylan", "standard", 1, "G D Am C", listOf("G", "D", "Am", "C"), "Simple strumming"),
        Song("Horse with No Name", "America", "standard", 1, "Em, D6/9", listOf("Em"), "Two-chord strumming"),
        Song("Brown Eyed Girl", "Van Morrison", "standard", 2, "G C D Em", listOf("G", "C", "D", "Em"), "Strumming, intro riff"),
        Song("Heart of Gold", "Neil Young", "standard", 2, "Em C D G", listOf("Em", "C", "D", "G"), "Strumming"),
        Song("Stand by Me", "Ben E. King", "standard", 2, "A F♯m D E", listOf("A", "D", "E"), "Strumming, one barre chord"),
        Song("Wonderwall", "Oasis", "standard", 2, "Em7 G Dsus4 A7sus4", listOf("Em7", "G"), "Strumming with a capo", capo = 2),
        Song("Free Fallin'", "Tom Petty", "standard", 2, "D Dsus4 Asus4", listOf("D"), "Strumming with a capo", capo = 3),
        Song("Smoke on the Water", "Deep Purple", "standard", 2, "Riff in G minor", emptyList(), "Single-note / double-stop riff"),
        Song("Sweet Home Alabama", "Lynyrd Skynyrd", "standard", 3, "D C G", listOf("D", "C", "G"), "Picked chord riff"),
        Song("Let It Be", "The Beatles", "standard", 3, "C G Am F", listOf("C", "G", "Am"), "Strumming, F barre"),
        Song("Hallelujah", "Leonard Cohen", "standard", 3, "C Am F G E7", listOf("C", "Am", "G", "E7"), "Arpeggiated 6/8"),
        Song("House of the Rising Sun", "The Animals", "standard", 3, "Am C D F E", listOf("Am", "C", "D", "E"), "Arpeggio picking in 6/8"),
        Song("Wish You Were Here", "Pink Floyd", "standard", 3, "G C D Am Em", listOf("G", "C", "D", "Am", "Em"), "Intro riff, strumming"),
        Song("Nothing Else Matters", "Metallica", "standard", 4, "Em Am C D", listOf("Em", "Am", "C", "D"), "Fingerpicking with open strings"),
        Song("Hotel California", "Eagles", "standard", 6, "Am E7 G D F C Dm E7", listOf("Am", "E7", "G", "D", "C"), "Barre chords, solo", capo = 7),
        Song("Blackbird", "The Beatles", "standard", 6, "Fingerstyle in G", listOf("G"), "Fingerstyle, moving tenths"),
        // Drop D
        Song("Harvest Moon", "Neil Young", "drop_d", 4, "D Em7 Dmaj7", listOf("Em7", "Dmaj7"), "Fingerpicking"),
        Song("Killing in the Name", "Rage Against the Machine", "drop_d", 4, "Drop D riff", emptyList(), "One-finger power chords"),
        Song("Everlong", "Foo Fighters", "drop_d", 5, "Drop D chord shapes", emptyList(), "Fast strumming"),
        Song("Dear Prudence", "The Beatles", "drop_d", 5, "D-based arpeggios", emptyList(), "Fingerpicking"),
        // DADGAD
        Song("Kashmir", "Led Zeppelin", "dadgad", 5, "D riff", emptyList(), "Riff with open strings"),
        Song("Black Mountain Side", "Led Zeppelin", "dadgad", 6, "Modal, D", emptyList(), "Fingerstyle"),
        // Open G
        Song("Brown Sugar", "The Rolling Stones", "open_g", 3, "Open-G barre shapes", emptyList(), "One-finger barre riffs"),
        Song("Start Me Up", "The Rolling Stones", "open_g", 3, "Open-G riff", emptyList(), "Rhythm riff"),
        Song("Honky Tonk Women", "The Rolling Stones", "open_g", 3, "Open-G riff", emptyList(), "Rhythm riff"),
        // Half-step down
        Song("Sweet Child O' Mine", "Guns N' Roses", "half_step_down", 6, "D C G", listOf("D", "C", "G"), "Arpeggiated intro riff"),
        Song("Pride and Joy", "Stevie Ray Vaughan", "half_step_down", 7, "Shuffle in E", listOf("E7", "A7", "B7"), "Texas shuffle"),
        Song("Little Wing", "Jimi Hendrix", "half_step_down", 7, "Em G Am Em Bm Bbm Am C G F C D", listOf("Em", "G", "Am"), "Chord embellishments"),
    )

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

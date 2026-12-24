package io.github.yellomush.pickle.theory

/** The seven note letters with their natural pitch class (C = 0). */
enum class Letter(val natural: Int) {
    C(0), D(2), E(4), F(5), G(7), A(9), B(11);

    /** Letter [steps] positions further in C D E F G A B order (wraps). */
    fun shift(steps: Int): Letter = entries[Math.floorMod(ordinal + steps, 7)]
}

/**
 * A spelled note name such as B♭ or F♯. Spelling matters: in F major the 4th degree is B♭,
 * not A♯, even though both are pitch class 10.
 */
data class NoteName(val letter: Letter, val accidental: Int = 0) {
    init {
        require(accidental in -2..2) { "accidental must be in -2..2, was $accidental" }
    }

    val pitchClass: Int get() = Math.floorMod(letter.natural + accidental, 12)

    override fun toString(): String = letter.name + when (accidental) {
        -2 -> "𝄫"
        -1 -> "♭"
        1 -> "♯"
        2 -> "𝄪"
        else -> ""
    }

    companion object {
        /**
         * Spells [pitchClass] using [letter]: accidental a = ((pc − natural(letter) + 6) mod 12) − 6.
         * Falls back to the simplest name when that would need more than a double accidental.
         */
        fun spell(letter: Letter, pitchClass: Int): NoteName {
            val accidental = Math.floorMod(pitchClass - letter.natural + 6, 12) - 6
            return if (accidental in -2..2) NoteName(letter, accidental) else simplest(pitchClass)
        }

        /** Natural if possible, otherwise sharp for C♯ F♯ G♯, flat for E♭ B♭ (common guitar spellings). */
        fun simplest(pitchClass: Int): NoteName = SIMPLE[Math.floorMod(pitchClass, 12)]

        /** Parses "C", "F#", "F♯", "Bb", "B♭". */
        fun parse(text: String): NoteName {
            val letter = Letter.valueOf(text.substring(0, 1).uppercase())
            val accidental = text.substring(1).sumOf { ch ->
                when (ch) {
                    '#', '♯' -> 1
                    'b', '♭' -> -1
                    else -> throw IllegalArgumentException("bad accidental '$ch' in $text")
                }
            }
            return NoteName(letter, accidental)
        }

        private val SIMPLE = listOf(
            NoteName(Letter.C), NoteName(Letter.C, 1), NoteName(Letter.D), NoteName(Letter.E, -1),
            NoteName(Letter.E), NoteName(Letter.F), NoteName(Letter.F, 1), NoteName(Letter.G),
            NoteName(Letter.G, 1), NoteName(Letter.A), NoteName(Letter.B, -1), NoteName(Letter.B),
        )

        /** The 12 keys offered in the UI, with conventional spellings. */
        val KEYS: List<NoteName> = listOf("C", "D♭", "D", "E♭", "E", "F", "F♯", "G", "A♭", "A", "B♭", "B").map(::parse)
    }
}

/**
 * A scale degree: its number (1–7, the letter distance from the root) plus semitones above the root.
 * Label examples: (3, 3) → "♭3", (4, 6) → "♯4", (5, 6) → "♭5".
 */
data class Degree(val number: Int, val semitones: Int) {
    init {
        require(number in 1..7) { "degree number must be 1..7" }
    }

    val label: String
        get() {
            val alteration = Math.floorMod(semitones - MAJOR_SEMITONES[number - 1] + 6, 12) - 6
            val prefix = when (alteration) {
                -2 -> "𝄫"
                -1 -> "♭"
                1 -> "♯"
                2 -> "𝄪"
                else -> ""
            }
            return prefix + number
        }

    companion object {
        /** Semitones of degrees 1–7 in the major scale: the reference for every label. */
        val MAJOR_SEMITONES = intArrayOf(0, 2, 4, 5, 7, 9, 11)

        /** Parses "1", "b3", "♭3", "#4", "♯4". */
        fun parse(text: String): Degree {
            val number = text.last().digitToInt()
            val alteration = text.dropLast(1).sumOf { ch ->
                when (ch) {
                    '#', '♯' -> 1
                    'b', '♭' -> -1
                    else -> throw IllegalArgumentException("bad degree $text")
                }
            }
            return Degree(number, MAJOR_SEMITONES[number - 1] + alteration)
        }
    }
}

package io.github.yellomush.pickle.ui.components

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.yellomush.pickle.R
import io.github.yellomush.pickle.coach.Exercise
import io.github.yellomush.pickle.coach.ExerciseSpec
import io.github.yellomush.pickle.coach.SkillCategory
import io.github.yellomush.pickle.theory.NoteName
import io.github.yellomush.pickle.theory.PatternFamily
import io.github.yellomush.pickle.theory.Progressions
import io.github.yellomush.pickle.theory.ScaleTypes
import io.github.yellomush.pickle.ui.theme.GlassCard

/** Plain-language wording for exercises, shared by Coach, the exercise list and Practice. */
object ExerciseText {
    fun level(difficulty: Int) = when {
        difficulty <= 3 -> "Beginner"
        difficulty <= 6 -> "Intermediate"
        else -> "Advanced"
    }

    fun speed(bpm: Int) = "$bpm beats/min (" + when {
        bpm < 70 -> "slow"
        bpm <= 100 -> "medium"
        else -> "fast"
    } + ")"

    fun progress(mastery: Double?) = when {
        mastery == null -> "Not started"
        mastery < 0.3 -> "Just started"
        mastery < 0.6 -> "Getting there"
        mastery < 0.8 -> "Nearly learned"
        else -> "Learned ✓"
    }

    fun category(cat: SkillCategory) = when (cat) {
        SkillCategory.Technique -> "Finger control"
        SkillCategory.Scales -> "Notes for solos and melodies"
        SkillCategory.Arpeggios -> "Chords played one note at a time"
        SkillCategory.Chords -> "Strumming songs"
    }

    /** One or two sentences: what your hands actually do. */
    fun whatToDo(e: Exercise, root: NoteName?): String = whatToDo(e.spec, root)

    fun whatToDo(spec: ExerciseSpec, root: NoteName?): String = when (spec) {
        is ExerciseSpec.Spider ->
            "Put one finger on each fret from ${spec.startFret} to ${spec.startFret + 3}. On every string, thickest to thinnest, " +
                "play fingers ${spec.permutation.joinToString("-")}, then come back down."
        is ExerciseSpec.Pattern -> {
            val type = ScaleTypes.byId(spec.scaleTypeId)
            val key = root ?: NoteName.parse(spec.defaultRoot)
            if (type.family == PatternFamily.Arpeggio) {
                "Play the notes of a $key chord one at a time, from the thickest string up and back down."
            } else {
                "Play shape ${spec.position} of the scale in the key of $key: every note from the thickest string to the thinnest, then back down."
            }
        }
        is ExerciseSpec.ChordChanges ->
            "Switch between ${spec.chordA} and ${spec.chordB} for one minute. Count each switch where every string rings clearly."
        is ExerciseSpec.ProgressionPlay -> {
            val chords = Progressions.byId(spec.progressionId).realize(NoteName.parse(spec.key))
            "Strum along with the click: ${chords.joinToString(" → ") { it.name }}, changing chord every 4 clicks."
        }
        is ExerciseSpec.ChordCheck ->
            "Hold the ${spec.chord} chord. Pluck each string on its own, from the thickest down. The app checks every note rings."
        is ExerciseSpec.Strum ->
            "Strum along with the click: ${strumArrows(spec.pattern)} (↓ down, ↑ up, · miss the strings). " +
                (spec.chord?.let { "Hold $it the whole time." } ?: "No fingers needed: strum the open strings.")
        is ExerciseSpec.ChordLoop ->
            "Strum along with the click: ${spec.chords.joinToString(" → ")}, changing chord every ${spec.beatsPerChord} clicks."
    }

    /** "D-DU-UDU" → "↓ · ↓ ↑ · ↑ ↓ ↑". */
    fun strumArrows(pattern: String) = pattern.map {
        when (it) {
            'D' -> "↓"
            'U' -> "↑"
            else -> "·"
        }
    }.joinToString(" ")
}

private val GLOSSARY = listOf(
    "String numbers" to "Strings are numbered 1 to 6. String 1 is the thinnest (closest to the floor), string 6 the thickest.",
    "Fret" to "The metal bars across the neck. \"Fret 5\" means press just behind the 5th bar, counting from the tuning pegs.",
    "Finger numbers" to "1 = index, 2 = middle, 3 = ring, 4 = pinky. The thumb stays behind the neck.",
    "Open string" to "A string played without pressing any fret. Shown as O on chord charts; × means don't play that string.",
    "Note names" to "Music uses seven letters, A to G. ♯ (sharp) means one fret higher, ♭ (flat) one fret lower.",
    "Root / key" to "The \"home\" note a scale, chord or song is built on. Shown in pink. Key of A = A is home.",
    "Chord" to "Several notes played together, usually strummed. Songs are a few chords in a row.",
    "Scale" to "A set of notes that sound good together: the raw material for solos and melodies.",
    "Arpeggio" to "A chord played one note at a time instead of strummed.",
    "Shape" to "One area of the neck where a scale fits under your hand, about 4 frets wide. Learn one shape at a time.",
    "Beats per minute" to "Metronome speed. 60 beats/min = one click per second. The coach raises it as you improve.",
    "Intervals" to "Numbers like 3, 5 or ♭7 that say how far a note is from the root. Useful later, not needed to start.",
    "Cents" to "Tiny steps of pitch the tuner measures. 100 cents = one fret. Within 5 cents counts as in tune.",
)

/** "?" button that opens the glossary. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HelpButton(round: Boolean = true) {
    var open by rememberSaveable { mutableStateOf(false) }
    if (round) {
        RoundIconButton(R.drawable.ic_help, "Guitar terms explained", onClick = { open = true }, modifier = Modifier.padding(end = 8.dp))
    } else {
        IconButton(onClick = { open = true }) {
            Icon(painterResource(R.drawable.ic_help), contentDescription = "Guitar terms explained")
        }
    }
    if (open) {
        ModalBottomSheet(onDismissRequest = { open = false }) {
            LazyColumn(
                Modifier.fillMaxWidth().navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                item {
                    Text(
                        "Guitar terms",
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.padding(horizontal = 24.dp).semantics { heading() },
                    )
                }
                items(GLOSSARY) { (term, meaning) ->
                    Column(Modifier.padding(horizontal = 24.dp)) {
                        Text(term, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                        Text(meaning, style = MaterialTheme.typography.bodyMedium)
                    }
                }
                item { Spacer(Modifier.padding(8.dp)) }
            }
        }
    }
}

/** Collapsible "How to read this" card. */
@Composable
fun HowToRead(title: String, lines: List<String>, modifier: Modifier = Modifier, initiallyOpen: Boolean = false) {
    var open by rememberSaveable(title) { mutableStateOf(initiallyOpen) }
    GlassCard(modifier.fillMaxWidth().animateContentSize()) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Row(
                Modifier.fillMaxWidth().clickable(role = Role.Button, onClickLabel = if (open) "Hide" else "Show") { open = !open },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(painterResource(R.drawable.ic_help), contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text(title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                Icon(
                    painterResource(R.drawable.ic_expand),
                    contentDescription = null,
                    modifier = Modifier.rotate(if (open) 180f else 0f),
                )
            }
            if (open) {
                Spacer(Modifier.padding(4.dp))
                lines.forEach { Text("•  $it", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = 2.dp)) }
            }
        }
    }
}

val FRETBOARD_HELP = listOf(
    "This is the guitar neck seen from the front, tuning pegs on the left.",
    "Horizontal lines are strings: thinnest (1) at the top, thickest (6) at the bottom.",
    "Numbers underneath are frets. Each dot is a note: press there.",
    "The number in a dot is the finger to use (1 = index … 4 = pinky).",
    "Pink dots are the root, the \"home\" note. Start and end there.",
)

val CHORD_CHART_HELP = listOf(
    "The chart is the neck standing upright: thickest string on the left, thinnest on the right.",
    "The thick bar at the top is the nut (where the neck ends near the pegs).",
    "Dots show where to press; the number is which finger (1 = index … 4 = pinky).",
    "O above a string = play it open. × = don't play that string.",
    "A long bar = one finger presses several strings at once (a barre).",
    "\"5fr\" on the left means the chart starts at fret 5.",
)

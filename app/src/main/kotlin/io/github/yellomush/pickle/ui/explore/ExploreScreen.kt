package io.github.yellomush.pickle.ui.explore

import io.github.yellomush.pickle.ui.components.LocalBottomBarInset
import androidx.compose.ui.res.stringResource
import io.github.yellomush.pickle.ui.components.RoundIconButton
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import io.github.yellomush.pickle.ui.components.DisplayTitle
import io.github.yellomush.pickle.ui.theme.LocalTunerColors
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import io.github.yellomush.pickle.R
import io.github.yellomush.pickle.TunerApp
import io.github.yellomush.pickle.data.selectedTuning
import io.github.yellomush.pickle.dsp.Tuning
import io.github.yellomush.pickle.dsp.Tunings
import io.github.yellomush.pickle.theory.ChordShapes
import io.github.yellomush.pickle.theory.Fretboard
import io.github.yellomush.pickle.theory.NoteName
import io.github.yellomush.pickle.theory.Progressions
import io.github.yellomush.pickle.theory.ScaleType
import io.github.yellomush.pickle.theory.ScaleTypes
import io.github.yellomush.pickle.ui.components.CHORD_CHART_HELP
import io.github.yellomush.pickle.ui.components.ChipRow
import io.github.yellomush.pickle.ui.components.ChordDiagram
import io.github.yellomush.pickle.ui.components.DegreeLegend
import io.github.yellomush.pickle.ui.components.FRETBOARD_HELP
import io.github.yellomush.pickle.ui.components.Fretboard
import io.github.yellomush.pickle.ui.components.HelpButton
import io.github.yellomush.pickle.ui.components.HowToRead
import io.github.yellomush.pickle.ui.components.KeySelector
import io.github.yellomush.pickle.ui.components.LabelMode
import io.github.yellomush.pickle.ui.components.LabelModeSelector
import io.github.yellomush.pickle.ui.components.patternLabel
import io.github.yellomush.pickle.ui.theme.GlassCard
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

class ExploreViewModel(tuning: Flow<Tuning>) : ViewModel() {
    val tuning: StateFlow<Tuning> = tuning.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), Tunings.STANDARD)

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val c = (this[APPLICATION_KEY] as TunerApp).container
                ExploreViewModel(selectedTuning(c.settingsRepository.settings, c.tuningRepository.tunings))
            }
        }
    }
}

private val TABS = listOf("Chords", "Scales", "Arpeggios")

/** Open chords grouped the way beginners meet them. */
private val CHORD_GROUPS = listOf(
    "Start with these" to listOf("Em", "Am", "E", "A", "D", "G", "C", "Dm"),
    "7th chords: bluesy" to listOf("E7", "A7", "D7", "G7", "C7", "B7"),
    "Soft and jazzy" to listOf("Am7", "Em7", "Dm7", "Cmaj7", "Fmaj7", "Gmaj7", "Amaj7", "Dmaj7"),
)

private fun levelOf(type: ScaleType) = when (type.id) {
    "minor_pentatonic", "major_pentatonic", "blues", "arp_major", "arp_minor" -> "Beginner"
    "major", "natural_minor", "arp_dim", "arp_dom7", "arp_min7" -> "Intermediate"
    else -> "Advanced"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExploreRoute(
    onPractice: (scaleTypeId: String, rootPc: Int, position: Int) -> Unit,
    onPlayProgression: (progressionId: String, keyPc: Int) -> Unit,
    onOpenSettings: () -> Unit = {},
    viewModel: ExploreViewModel = viewModel(factory = ExploreViewModel.Factory),
) {
    val tuning by viewModel.tuning.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var rootPc by rememberSaveable { mutableIntStateOf(9) } // A

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            Row(
                Modifier.fillMaxWidth().statusBarsPadding().padding(start = 20.dp, top = 12.dp, bottom = 8.dp),
                verticalAlignment = Alignment.Top,
            ) {
                DisplayTitle("Learn", "chords & scales", Modifier.weight(1f))
                HelpButton()
                RoundIconButton(R.drawable.ic_settings, stringResource(R.string.settings), onOpenSettings, Modifier.padding(end = 16.dp))
            }
        },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            SegmentedPills(TABS, tab) { tab = it }
            when (tab) {
                0 -> ChordsTab(rootPc, { rootPc = it }, onPlayProgression)
                else -> PatternTab(arpeggios = tab == 2, tuning = tuning, rootPc = rootPc, onRoot = { rootPc = it }, onPractice = onPractice)
            }
        }
    }
}

/** Section switcher as pills: the chosen one is filled (ink in light mode), the rest are paper. */
@Composable
private fun SegmentedPills(labels: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    val colors = LocalTunerColors.current
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp).selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        labels.forEachIndexed { i, label ->
            val on = i == selected
            Box(
                Modifier.weight(1f).height(44.dp).clip(CircleShape)
                    .background(if (on) MaterialTheme.colorScheme.primary else colors.glass)
                    .selectable(selected = on, role = Role.Tab) { onSelect(i) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

@Composable
private fun Intro(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 20.dp),
    )
}

@Composable
private fun Heading(text: String, sub: String? = null) {
    Column(Modifier.padding(horizontal = 20.dp).semantics { heading() }) {
        Text(text, style = MaterialTheme.typography.titleLarge)
        sub?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

@Composable
private fun KeyPicker(rootPc: Int, onRoot: (Int) -> Unit, label: String) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(horizontal = 20.dp))
        KeySelector(rootPc, onRoot)
    }
}

// --- Chords -------------------------------------------------------------------------------

@Composable
private fun ChordsTab(keyPc: Int, onKey: (Int) -> Unit, onPlay: (String, Int) -> Unit) {
    LazyColumn(contentPadding = PaddingValues(top = 12.dp, bottom = 12.dp + LocalBottomBarInset.current), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Intro("A chord is a few notes strummed together. Most songs use just 3–4 chords, so learning a handful gets you playing real music.")
        }
        item { HowToRead("How to read a chord chart", CHORD_CHART_HELP, Modifier.padding(horizontal = 16.dp)) }
        CHORD_GROUPS.forEach { (title, names) -> chordGrid(title, names) }

        item {
            Spacer(Modifier.height(8.dp))
            Heading(
                "Chord progressions",
                "A progression is the order of chords in a song. These patterns are used in thousands of songs.",
            )
        }
        item { KeyPicker(keyPc, onKey, "Key (moves every chord higher or lower)") }
        items(Progressions.ALL, key = { it.id }) { progression ->
            ProgressionCard(progression.id, keyPc, onPlay, Modifier.padding(horizontal = 16.dp))
        }
    }
}

private fun LazyListScope.chordGrid(title: String, names: List<String>) {
    item(key = "h_$title") { Heading(title) }
    items(names.chunked(4), key = { "row_" + it.joinToString() }) { row ->
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
            row.forEach { name ->
                val shape = ChordShapes.OPEN.getValue(name)
                Column(
                    Modifier.clip(RoundedCornerShape(20.dp)).background(LocalTunerColors.current.glass).padding(horizontal = 6.dp, vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(name, style = MaterialTheme.typography.titleMedium)
                    ChordDiagram(shape, Modifier.size(width = 70.dp, height = 90.dp), description = "$name chord chart")
                }
            }
            repeat(4 - row.size) { Spacer(Modifier.width(82.dp)) }
        }
    }
}

@Composable
private fun ProgressionCard(id: String, keyPc: Int, onPlay: (String, Int) -> Unit, modifier: Modifier = Modifier) {
    val progression = Progressions.byId(id)
    val key = NoteName.KEYS[keyPc]
    val chords = remember(id, keyPc) { progression.realize(key) }
    GlassCard(modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(chords.joinToString(" → ") { it.name }, style = MaterialTheme.typography.titleLarge)
            Text(progression.description, style = MaterialTheme.typography.bodyMedium)
            Text(
                "Pattern: ${progression.name} (works in any key)",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                items(chords.distinctBy { it.name }) { chord ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(chord.name, style = MaterialTheme.typography.titleSmall)
                        ChordDiagram(ChordShapes.forChord(chord), Modifier.size(width = 76.dp, height = 96.dp), description = "${chord.name} chord chart")
                    }
                }
            }
            Button(onClick = { onPlay(id, keyPc) }) {
                Icon(painterResource(R.drawable.ic_play), contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Play along")
            }
        }
    }
}

// --- Scales & arpeggios ---------------------------------------------------------------------

@Composable
private fun PatternTab(arpeggios: Boolean, tuning: Tuning, rootPc: Int, onRoot: (Int) -> Unit, onPractice: (String, Int, Int) -> Unit) {
    val types = if (arpeggios) ScaleTypes.ARPEGGIOS else ScaleTypes.SCALES
    var typeId by rememberSaveable(arpeggios) { mutableStateOf(types.first().id) }
    var positionNumber by rememberSaveable(arpeggios, typeId, rootPc) { mutableIntStateOf(1) } // 0 = whole neck
    var labelMode by rememberSaveable { mutableStateOf(LabelMode.Fingers) }

    val type = ScaleTypes.byId(typeId)
    val root = NoteName.KEYS[rootPc]
    val positions = remember(tuning, rootPc, typeId) { Fretboard.positions(tuning.strings, rootPc, type) }
    val position = positions.firstOrNull { it.number == positionNumber }

    LazyColumn(contentPadding = PaddingValues(top = 12.dp, bottom = 24.dp + LocalBottomBarInset.current), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Intro(
                if (arpeggios) {
                    "An arpeggio is a chord played one note at a time. Great for melodies and solos that fit the chords underneath."
                } else {
                    "A scale is a set of notes that sound good together: the notes you use for solos and melodies. Learn one shape at a time."
                },
            )
        }
        item { KeyPicker(rootPc, onRoot, "Key (the home note)") }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(if (arpeggios) "Chord type" else "Scale", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(horizontal = 20.dp))
                ChipRow(types, type, { it.name }, { typeId = it.id })
            }
        }
        item {
            GlassCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("$root ${type.name}", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                        Text(levelOf(type), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(type.summary, style = MaterialTheme.typography.bodyMedium)
                    Text("Notes: " + type.spell(root).joinToString("  "), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                    Text(
                        "Intervals from the root: ${type.formula}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Where on the neck", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(horizontal = 20.dp))
                val choices = positions.map { it.number } + 0
                ChipRow(choices, positionNumber, { n ->
                    if (n == 0) "Whole neck" else positions.first { it.number == n }.let { "Shape $n · frets ${it.minFret}–${it.maxFret}" }
                }, { positionNumber = it })
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Show in the dots", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(horizontal = 20.dp))
                LabelModeSelector(labelMode, { labelMode = it }, Modifier.fillMaxWidth().padding(horizontal = 16.dp))
            }
        }
        item {
            val label = patternLabel(labelMode, type, root)
            val description = "$root ${type.name} on the fretboard"
            if (position == null) {
                val notes = remember(tuning, rootPc, typeId) { Fretboard.allNotes(tuning.strings, rootPc, type, 0, 15) }
                Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp)) {
                    Fretboard(tuning.strings.size, notes, label, 0, 15, Modifier.width(780.dp).height(230.dp), description = description)
                }
            } else {
                val from = (position.minFret - 1).coerceAtLeast(0)
                val to = maxOf(position.maxFret + 1, from + 5)
                Fretboard(
                    tuning.strings.size, position.notes, label, from, to,
                    Modifier.fillMaxWidth().height(230.dp).padding(horizontal = 8.dp), description = description,
                )
            }
        }
        item { DegreeLegend(Modifier.padding(horizontal = 20.dp)) }
        item { HowToRead("How to read the neck diagram", FRETBOARD_HELP, Modifier.padding(horizontal = 16.dp)) }
        item {
            Button(
                onClick = { onPractice(typeId, rootPc, positionNumber) },
                enabled = position != null,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(52.dp),
            ) {
                Icon(painterResource(R.drawable.ic_play), contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(if (position == null) "Pick a shape to practise" else "Practise this shape (the app listens)")
            }
        }
    }
}

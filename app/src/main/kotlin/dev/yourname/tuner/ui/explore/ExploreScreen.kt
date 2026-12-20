package dev.yourname.tuner.ui.explore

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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import dev.yourname.tuner.R
import dev.yourname.tuner.TunerApp
import dev.yourname.tuner.data.selectedTuning
import dev.yourname.tuner.dsp.Tuning
import dev.yourname.tuner.dsp.Tunings
import dev.yourname.tuner.theory.ChordShapes
import dev.yourname.tuner.theory.Fretboard
import dev.yourname.tuner.theory.NoteName
import dev.yourname.tuner.theory.Progressions
import dev.yourname.tuner.theory.ScaleTypes
import dev.yourname.tuner.ui.components.ChipRow
import dev.yourname.tuner.ui.components.ChordDiagram
import dev.yourname.tuner.ui.components.DegreeLegend
import dev.yourname.tuner.ui.components.Fretboard
import dev.yourname.tuner.ui.components.KeySelector
import dev.yourname.tuner.ui.components.LabelMode
import dev.yourname.tuner.ui.components.LabelModeSelector
import dev.yourname.tuner.ui.components.patternLabel
import dev.yourname.tuner.ui.theme.GlassCard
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

private val TABS = listOf("Scales", "Arpeggios", "Chords")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExploreRoute(
    onPractice: (scaleTypeId: String, rootPc: Int, position: Int) -> Unit,
    onPlayProgression: (progressionId: String, keyPc: Int) -> Unit,
    viewModel: ExploreViewModel = viewModel(factory = ExploreViewModel.Factory),
) {
    val tuning by viewModel.tuning.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var rootPc by rememberSaveable { mutableIntStateOf(9) } // A

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = { Text("Explore") },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
            )
        },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            PrimaryTabRow(selectedTabIndex = tab, containerColor = Color.Transparent) {
                TABS.forEachIndexed { i, title ->
                    Tab(selected = tab == i, onClick = { tab = i }, text = { Text(title) })
                }
            }
            Spacer(Modifier.height(8.dp))
            KeySelector(rootPc, { rootPc = it })
            when (tab) {
                0, 1 -> PatternExplorer(arpeggios = tab == 1, tuning = tuning, rootPc = rootPc, onPractice = onPractice)
                else -> ProgressionExplorer(rootPc, onPlayProgression)
            }
        }
    }
}

@Composable
private fun PatternExplorer(arpeggios: Boolean, tuning: Tuning, rootPc: Int, onPractice: (String, Int, Int) -> Unit) {
    val types = if (arpeggios) ScaleTypes.ARPEGGIOS else ScaleTypes.SCALES
    var typeId by rememberSaveable(arpeggios) { mutableStateOf(types.first().id) }
    var positionNumber by rememberSaveable(arpeggios, typeId, rootPc) { mutableIntStateOf(1) } // 0 = whole neck
    var labelMode by rememberSaveable { mutableStateOf(LabelMode.Intervals) }

    val type = ScaleTypes.byId(typeId)
    val root = NoteName.KEYS[rootPc]
    val positions = remember(tuning, rootPc, typeId) { Fretboard.positions(tuning.strings, rootPc, type) }
    val position = positions.firstOrNull { it.number == positionNumber }

    LazyColumn(contentPadding = PaddingValues(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Spacer(Modifier.height(4.dp))
            ChipRow(types, type, { it.name }, { typeId = it.id })
        }
        item {
            GlassCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("$root ${type.name}", style = MaterialTheme.typography.titleLarge)
                    Text(type.formula, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                    Text(type.spell(root).joinToString("  "), style = MaterialTheme.typography.bodyLarge)
                    Text(type.summary, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        item {
            val choices = listOf(0) + positions.map { it.number }
            ChipRow(choices, positionNumber, { n ->
                if (n == 0) "Whole neck" else positions.first { it.number == n }.let { "Pos $n · fr ${it.minFret}–${it.maxFret}" }
            }, { positionNumber = it })
        }
        item {
            LabelModeSelector(labelMode, { labelMode = it }, Modifier.fillMaxWidth().padding(horizontal = 16.dp))
        }
        item {
            val label = patternLabel(labelMode, type, root)
            val description = "$root ${type.name} on the fretboard"
            if (position == null) {
                val notes = remember(tuning, rootPc, typeId) { Fretboard.allNotes(tuning.strings, rootPc, type, 0, 15) }
                Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp)) {
                    Fretboard(tuning.strings.size, notes, label, 0, 15, Modifier.width(760.dp).height(220.dp), description = description)
                }
            } else {
                val from = (position.minFret - 1).coerceAtLeast(0)
                val to = maxOf(position.maxFret + 1, from + 5)
                Fretboard(
                    tuning.strings.size, position.notes, label, from, to,
                    Modifier.fillMaxWidth().height(220.dp).padding(horizontal = 8.dp), description = description,
                )
            }
        }
        item { DegreeLegend(Modifier.padding(horizontal = 20.dp)) }
        item {
            Button(
                onClick = { onPractice(typeId, rootPc, positionNumber) },
                enabled = position != null,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(52.dp),
            ) {
                Icon(painterResource(R.drawable.ic_play), contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(if (position == null) "Pick a position to practise" else "Practise this position")
            }
        }
    }
}

@Composable
private fun ProgressionExplorer(keyPc: Int, onPlay: (String, Int) -> Unit) {
    val key = NoteName.KEYS[keyPc]
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        items(Progressions.ALL, key = { it.id }) { progression ->
            val chords = remember(progression, keyPc) { progression.realize(key) }
            GlassCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(progression.name, style = MaterialTheme.typography.titleLarge)
                    Text(
                        chords.joinToString("  ") { it.name },
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(progression.description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(chords.distinctBy { it.name }) { chord ->
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(chord.name, style = MaterialTheme.typography.titleSmall)
                                ChordDiagram(ChordShapes.forChord(chord), Modifier.size(width = 76.dp, height = 96.dp), description = "${chord.name} chord")
                            }
                        }
                    }
                    Button(onClick = { onPlay(progression.id, keyPc) }) {
                        Icon(painterResource(R.drawable.ic_play), contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Play along")
                    }
                }
            }
        }
    }
}

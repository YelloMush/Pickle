package dev.yourname.tuner.ui.practice

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.yourname.tuner.R
import dev.yourname.tuner.coach.Rating
import dev.yourname.tuner.theory.Chord
import dev.yourname.tuner.theory.ChordShapes
import dev.yourname.tuner.ui.components.ChordDiagram
import dev.yourname.tuner.ui.components.CoachUpdateCard
import dev.yourname.tuner.ui.navigation.ChordDrillDestination
import dev.yourname.tuner.ui.theme.GlassCard
import dev.yourname.tuner.ui.theme.LocalTunerColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChordDrillRoute(
    args: ChordDrillDestination,
    onBack: () -> Unit,
    viewModel: ChordDrillViewModel = viewModel(key = args.toString(), factory = ChordDrillViewModel.factory(args)),
) {
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = { Text(ui.title.ifEmpty { "Chords" }, maxLines = 1) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(painterResource(R.drawable.ic_arrow_back), contentDescription = "Back") }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
            )
        },
    ) { padding ->
        val mode = ui.mode
        if (mode == null) {
            Box(Modifier.padding(padding).fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            return@Scaffold
        }
        if (ui.phase == DrillPhase.Running) KeepScreenOn()
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            when (mode) {
                is DrillMode.Changes -> ChangesBody(ui, mode, viewModel)
                is DrillMode.Progression -> ProgressionBody(ui, mode, viewModel)
            }
            if (ui.phase == DrillPhase.Done) {
                ui.update?.let { CoachUpdateCard(it) }
                    ?: Text("Free play-along: not recorded by the coach.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedButton(onClick = viewModel::again, modifier = Modifier.weight(1f)) { Text("Again") }
                    Button(onClick = onBack, modifier = Modifier.weight(1f)) { Text("Done") }
                }
            }
        }
    }
}

@Composable
private fun BigChord(chord: Chord, active: Boolean, modifier: Modifier = Modifier) {
    val scale by animateFloatAsState(if (active) 1.08f else 0.92f, label = "chord")
    Column(modifier.scale(scale), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            chord.name,
            fontSize = 32.sp,
            style = MaterialTheme.typography.headlineMedium,
            color = if (active) LocalTunerColors.current.root else MaterialTheme.colorScheme.onSurface,
        )
        ChordDiagram(ChordShapes.forChord(chord), Modifier.size(width = 120.dp, height = 150.dp), highlight = active, description = "${chord.name} chord")
    }
}

@Composable
private fun ChangesBody(ui: DrillUi, mode: DrillMode.Changes, vm: ChordDrillViewModel) {
    Row(horizontalArrangement = Arrangement.SpaceEvenly, modifier = Modifier.fillMaxWidth()) {
        BigChord(mode.a, active = true)
        BigChord(mode.b, active = true)
    }
    Text(
        "Switch between ${mode.a.name} and ${mode.b.name} as many times as you can in one minute. " +
            "Count only changes where every note rings. Goal: ${mode.target}.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    when (ui.phase) {
        DrillPhase.Ready -> StartButton("Start 60-second timer", vm::start)
        DrillPhase.Running -> {
            Text("${ui.secondsLeft}", fontSize = 96.sp, style = MaterialTheme.typography.displayLarge)
            OutlinedButton(onClick = vm::stop) { Text("Cancel") }
        }
        DrillPhase.Report -> GlassCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("How many clean changes?", style = MaterialTheme.typography.titleMedium)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    FilledTonalIconButton(onClick = { vm.setCount(ui.count - 1) }) { Icon(painterResource(R.drawable.ic_remove), contentDescription = "Fewer") }
                    Text("${ui.count}", style = MaterialTheme.typography.displaySmall)
                    FilledTonalIconButton(onClick = { vm.setCount(ui.count + 1) }) { Icon(painterResource(R.drawable.ic_add), contentDescription = "More") }
                }
                Button(onClick = vm::submitChanges) { Text("Save") }
            }
        }
        else -> Unit
    }
}

@Composable
private fun ProgressionBody(ui: DrillUi, mode: DrillMode.Progression, vm: ChordDrillViewModel) {
    val running = ui.phase == DrillPhase.Running
    val chordIndex = if (ui.beat < 0) 0 else (ui.beat / mode.beatsPerChord) % mode.chords.size
    val current = mode.chords[chordIndex]
    val next = mode.chords[(chordIndex + 1) % mode.chords.size]
    Text(mode.chords.joinToString("  ") { it.name }, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
    Row(horizontalArrangement = Arrangement.SpaceEvenly, modifier = Modifier.fillMaxWidth()) {
        BigChord(current, active = true)
        BigChord(next, active = false)
    }
    if (running) {
        Text(if (ui.beat < 0) "Count-in ${ui.beat + 5}" else "Bar ${ui.beat / mode.beatsPerChord + 1}", style = MaterialTheme.typography.titleMedium)
        MetronomeDots(((ui.beat + 4) % 4).toLong())
    }
    when (ui.phase) {
        DrillPhase.Ready -> {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                FilledTonalIconButton(onClick = { vm.setTempo(ui.tempo - 5) }) { Icon(painterResource(R.drawable.ic_remove), contentDescription = "Slower") }
                Text("${ui.tempo} BPM", style = MaterialTheme.typography.headlineSmall)
                FilledTonalIconButton(onClick = { vm.setTempo(ui.tempo + 5) }) { Icon(painterResource(R.drawable.ic_add), contentDescription = "Faster") }
            }
            Text(
                "Strum on each click; change chord on the accented one. ${mode.loops}× through.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            StartButton("Start play-along", vm::start)
        }
        DrillPhase.Running -> OutlinedButton(onClick = vm::stop) { Text("Stop") }
        DrillPhase.Report -> GlassCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("How did it go?", style = MaterialTheme.typography.titleMedium)
                Rating.entries.forEach { rating ->
                    OutlinedButton(onClick = { vm.submitRating(rating) }, modifier = Modifier.fillMaxWidth()) { Text(rating.label) }
                }
            }
        }
        else -> Unit
    }
}

@Composable
private fun StartButton(text: String, onClick: () -> Unit) {
    Button(onClick = onClick, modifier = Modifier.fillMaxWidth().height(56.dp)) {
        Icon(painterResource(R.drawable.ic_play), contentDescription = null)
        Spacer(Modifier.width(8.dp))
        Text(text)
    }
}

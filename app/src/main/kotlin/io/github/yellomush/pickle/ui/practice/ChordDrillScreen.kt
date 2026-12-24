package io.github.yellomush.pickle.ui.practice

import androidx.compose.animation.animateColorAsState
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
import io.github.yellomush.pickle.ui.components.BackButton
import io.github.yellomush.pickle.R
import io.github.yellomush.pickle.coach.Rating
import io.github.yellomush.pickle.theory.Chord
import io.github.yellomush.pickle.theory.ChordShapes
import io.github.yellomush.pickle.ui.components.ChordDiagram
import io.github.yellomush.pickle.ui.components.CHORD_CHART_HELP
import io.github.yellomush.pickle.ui.components.CoachUpdateCard
import io.github.yellomush.pickle.ui.components.ExerciseText
import io.github.yellomush.pickle.ui.components.HelpButton
import io.github.yellomush.pickle.ui.components.HowToRead
import io.github.yellomush.pickle.ui.navigation.ChordDrillDestination
import io.github.yellomush.pickle.ui.theme.GlassCard
import io.github.yellomush.pickle.ui.theme.LocalTunerColors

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
                title = { Text(if (ui.mode is DrillMode.Strum) "Strumming" else "Chord practice") },
                navigationIcon = {
                    BackButton(onBack)
                },
                actions = { HelpButton() },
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
            Text(ui.title, style = MaterialTheme.typography.titleLarge)
            when (mode) {
                is DrillMode.Changes -> ChangesBody(ui, mode, viewModel)
                is DrillMode.Progression -> ProgressionBody(ui, mode, viewModel)
                is DrillMode.Strum -> StrumBody(ui, mode, viewModel)
            }
            if (ui.phase == DrillPhase.Ready && (mode !is DrillMode.Strum || mode.chord != null)) {
                HowToRead("How to read a chord chart", CHORD_CHART_HELP)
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
private fun BigChord(chord: Chord, active: Boolean, modifier: Modifier = Modifier, caption: String? = null) {
    val scale by animateFloatAsState(if (active) 1.08f else 0.92f, label = "chord")
    Column(modifier.scale(scale), horizontalAlignment = Alignment.CenterHorizontally) {
        caption?.let { Text(it, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant) }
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
        BigChord(current, active = true, caption = if (running) "Play now" else "First")
        BigChord(next, active = false, caption = "Next")
    }
    if (running) {
        Text(if (ui.beat < 0) "Get ready… ${-ui.beat}" else "Chord ${ui.beat / mode.beatsPerChord + 1} of ${mode.chords.size * mode.loops}", style = MaterialTheme.typography.titleMedium)
        MetronomeDots(((ui.beat + 4) % 4).toLong())
    }
    when (ui.phase) {
        DrillPhase.Ready -> {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                FilledTonalIconButton(onClick = { vm.setTempo(ui.tempo - 5) }) { Icon(painterResource(R.drawable.ic_remove), contentDescription = "Slower") }
                Text(ExerciseText.speed(ui.tempo), style = MaterialTheme.typography.titleLarge)
                FilledTonalIconButton(onClick = { vm.setTempo(ui.tempo + 5) }) { Icon(painterResource(R.drawable.ic_add), contentDescription = "Faster") }
            }
            Text(
                "Strum once on every click. Switch to the next chord on the louder click (every ${mode.beatsPerChord} clicks). " +
                    "You'll go through ${if (mode.loops == 1) "once" else "${mode.loops} times"}, after 4 count-in clicks.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            StartButton("Start play-along", vm::start)
        }
        DrillPhase.Running -> OutlinedButton(onClick = vm::stop) { Text("Stop") }
        DrillPhase.Report -> RatingCard(vm::submitRating)
        else -> Unit
    }
}

@Composable
private fun RatingCard(onRate: (Rating) -> Unit) {
    GlassCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("How did it go?", style = MaterialTheme.typography.titleMedium)
            Text("Be honest: the coach uses this to pick your next speed.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Rating.entries.forEach { rating ->
                OutlinedButton(onClick = { onRate(rating) }, modifier = Modifier.fillMaxWidth()) { Text(rating.label) }
            }
        }
    }
}

@Composable
private fun StrumBody(ui: DrillUi, mode: DrillMode.Strum, vm: ChordDrillViewModel) {
    val running = ui.phase == DrillPhase.Running
    mode.chord?.let { BigChord(it, active = true, caption = "Hold") }
        ?: Text("Open strings: no fingers needed", style = MaterialTheme.typography.titleMedium)
    StrumPattern(mode.pattern, current = if (running && ui.beat >= 0) ui.beat % 8 else null)
    if (running) {
        Text(
            if (ui.beat < 0) "Get ready… ${(-ui.beat + 1) / 2}" else "Bar ${ui.beat / 8 + 1} of ${mode.bars}",
            style = MaterialTheme.typography.titleMedium,
        )
    }
    when (ui.phase) {
        DrillPhase.Ready -> {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                FilledTonalIconButton(onClick = { vm.setTempo(ui.tempo - 5) }) { Icon(painterResource(R.drawable.ic_remove), contentDescription = "Slower") }
                Text(ExerciseText.speed(ui.tempo), style = MaterialTheme.typography.titleLarge)
                FilledTonalIconButton(onClick = { vm.setTempo(ui.tempo + 5) }) { Icon(painterResource(R.drawable.ic_add), contentDescription = "Faster") }
            }
            Text(
                "Count \"1 and 2 and 3 and 4 and\" with the clicks: the numbers land on the clicks, the \"and\"s fall between. " +
                    "Your hand moves down on numbers and up on \"and\"s, all the time. A · means the hand still moves but misses the strings. " +
                    "${mode.bars} bars, after 4 count-in clicks.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            StartButton("Start strumming", vm::start)
        }
        DrillPhase.Running -> OutlinedButton(onClick = vm::stop) { Text("Stop") }
        DrillPhase.Report -> RatingCard(vm::submitRating)
        else -> Unit
    }
}

/** Eight slots, "1 & 2 & 3 & 4 &", each with ↓, ↑ or ·; [current] is highlighted while playing. */
@Composable
private fun StrumPattern(pattern: String, current: Int?) {
    val colors = LocalTunerColors.current
    GlassCard(Modifier.fillMaxWidth()) {
        Row(Modifier.padding(vertical = 12.dp, horizontal = 8.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
            pattern.forEachIndexed { i, c ->
                val on = current == i
                val tint by animateColorAsState(
                    when {
                        on -> colors.root
                        c == '-' -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f)
                        else -> MaterialTheme.colorScheme.onSurface
                    },
                    label = "slot",
                )
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                    Text(
                        when (c) {
                            'D' -> "↓"
                            'U' -> "↑"
                            else -> "·"
                        },
                        fontSize = if (on) 34.sp else 28.sp,
                        color = tint,
                    )
                    Text(
                        if (i % 2 == 0) "${i / 2 + 1}" else "&",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (on) colors.root else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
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

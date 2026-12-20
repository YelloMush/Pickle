package dev.yourname.tuner.ui.practice

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.yourname.tuner.R
import dev.yourname.tuner.audio.MicrophoneException
import dev.yourname.tuner.coach.Outcome
import dev.yourname.tuner.coach.PracticeResult
import dev.yourname.tuner.dsp.NoteMath
import dev.yourname.tuner.ui.components.CoachUpdateCard
import dev.yourname.tuner.ui.components.DegreeLegend
import dev.yourname.tuner.ui.components.Fretboard
import dev.yourname.tuner.ui.components.LabelMode
import dev.yourname.tuner.ui.components.LabelModeSelector
import dev.yourname.tuner.ui.components.patternLabel
import dev.yourname.tuner.ui.components.pct
import dev.yourname.tuner.ui.navigation.PracticeDestination
import dev.yourname.tuner.ui.permission.PermissionGate
import dev.yourname.tuner.ui.theme.GlassCard
import dev.yourname.tuner.ui.theme.LocalTunerColors
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PracticeRoute(
    args: PracticeDestination,
    onBack: () -> Unit,
    viewModel: PracticeViewModel = viewModel(key = args.toString(), factory = PracticeViewModel.factory(args)),
) {
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = { Text(ui.plan?.title ?: "Practice", maxLines = 1) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(painterResource(R.drawable.ic_arrow_back), contentDescription = "Back") }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
            )
        },
    ) { padding ->
        PermissionGate(Modifier.padding(padding)) {
            PracticeContent(
                ui = ui,
                onStart = viewModel::start,
                onStop = viewModel::stop,
                onAgain = viewModel::again,
                onDone = onBack,
                onTempo = viewModel::setTempo,
                onOctaveLenient = viewModel::setOctaveLenient,
                modifier = Modifier.padding(padding),
            )
        }
    }
}

@Composable
private fun PracticeContent(
    ui: PracticeUi,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onAgain: () -> Unit,
    onDone: () -> Unit,
    onTempo: (Int) -> Unit,
    onOctaveLenient: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val plan = ui.plan
    if (plan == null) {
        Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }
    if (ui.phase == Phase.Listening) KeepScreenOn()
    var labelMode by rememberSaveable { mutableStateOf(LabelMode.Fingers) }
    val colors = LocalTunerColors.current
    val target = plan.sequence.getOrNull(ui.index)?.takeIf { ui.phase == Phase.Listening }
    val shape = remember(plan) { plan.sequence.distinctBy { it.string to it.fret } }
    val from = remember(plan) { (shape.minOf { it.fret } - 1).coerceAtLeast(0) }
    val to = remember(plan) { maxOf(shape.maxOf { it.fret } + 1, from + 5) }

    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        GlassCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(plan.subtitle, style = MaterialTheme.typography.titleMedium)
                Text(plan.tip, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (plan.exercise == null) {
                    Text("Free practice: not recorded by the coach.", style = MaterialTheme.typography.bodySmall, color = colors.fifth)
                }
            }
        }

        Fretboard(
            stringCount = plan.stringCount,
            notes = shape,
            label = patternLabel(labelMode, plan.type, plan.root),
            fromFret = from,
            toFret = to,
            target = target,
            modifier = Modifier.fillMaxWidth().height(210.dp),
            description = "Pattern on the fretboard",
        )
        if (plan.type != null) {
            LabelModeSelector(labelMode, { labelMode = it }, Modifier.fillMaxWidth())
            DegreeLegend()
        }

        when (ui.phase) {
            Phase.Loading -> Unit
            Phase.Ready -> ReadyPanel(ui, onStart, onTempo, onOctaveLenient)
            Phase.Listening -> ListeningPanel(ui, onStop)
            Phase.Done -> DonePanel(ui, onAgain, onDone)
        }
    }
}

@Composable
private fun ReadyPanel(ui: PracticeUi, onStart: () -> Unit, onTempo: (Int) -> Unit, onOctaveLenient: (Boolean) -> Unit) {
    ui.error?.let {
        Text(
            if (it == MicrophoneException.Reason.InUse) "Another app is using the microphone." else "The microphone could not be started.",
            color = LocalTunerColors.current.off,
        )
    }
    TempoControl(ui.tempo, onTempo)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("Any octave", style = MaterialTheme.typography.titleSmall)
            Text("Accept the right note in another octave", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = ui.octaveLenient, onCheckedChange = onOctaveLenient)
    }
    Button(onClick = onStart, modifier = Modifier.fillMaxWidth().height(56.dp)) {
        Icon(painterResource(R.drawable.ic_play), contentDescription = null)
        Spacer(Modifier.width(8.dp))
        Text("Start listening")
    }
    Text(
        "Play the notes in order at the metronome's pace. The ring shows the next note.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun TempoControl(tempo: Int, onTempo: (Int) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        FilledTonalIconButton(onClick = { onTempo(tempo - 5) }) { Icon(painterResource(R.drawable.ic_remove), contentDescription = "Slower") }
        Text("$tempo BPM", style = MaterialTheme.typography.headlineSmall)
        FilledTonalIconButton(onClick = { onTempo(tempo + 5) }) { Icon(painterResource(R.drawable.ic_add), contentDescription = "Faster") }
    }
}

@Composable
private fun ListeningPanel(ui: PracticeUi, onStop: () -> Unit) {
    val plan = ui.plan ?: return
    val colors = LocalTunerColors.current
    val next = plan.sequence.getOrNull(ui.index)
    MetronomeDots(ui.beat)
    LinearProgressIndicator(progress = { ui.index.toFloat() / plan.sequence.size }, modifier = Modifier.fillMaxWidth())
    Text("${ui.index} / ${plan.sequence.size} · ${ui.tempo} BPM", style = MaterialTheme.typography.labelLarge)
    next?.let {
        val stringNumber = plan.stringCount - it.string
        Text(
            "Next: ${NoteMath.noteName(it.midi)} · string $stringNumber, fret ${it.fret}, finger ${it.finger}",
            style = MaterialTheme.typography.titleLarge,
        )
    }
    val heard = ui.lastHeardMidi
    if (heard != null && ui.lastOutcome != null) {
        val (text, color) = when (ui.lastOutcome) {
            Outcome.Correct -> "✓ ${NoteMath.noteName(heard)}" to colors.inTune
            Outcome.SkippedOne -> "Skipped one · ${NoteMath.noteName(heard)}" to colors.close
            Outcome.Wrong -> "Heard ${NoteMath.noteName(heard)}, try again" to colors.off
        }
        val animated by animateColorAsState(color, label = "feedback")
        Text(text, color = animated, style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
    }
    OutlinedButton(onClick = onStop, modifier = Modifier.fillMaxWidth().height(52.dp)) {
        Icon(painterResource(R.drawable.ic_stop), contentDescription = null)
        Spacer(Modifier.width(8.dp))
        Text("Stop and score")
    }
}

/** Four-beat visual metronome. Visual only: an audible click would be picked up by the mic. */
@Composable
fun MetronomeDots(beat: Long) {
    val colors = LocalTunerColors.current
    Row(horizontalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Spacer(Modifier.weight(1f))
        repeat(4) { i ->
            val on = (beat % 4).toInt() == i
            val color by animateColorAsState(
                if (on) (if (i == 0) colors.root else colors.seventh) else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.15f),
                label = "beat",
            )
            Box(Modifier.size(if (on) 22.dp else 16.dp).clip(CircleShape).background(color))
        }
        Spacer(Modifier.weight(1f))
    }
}

@Composable
private fun DonePanel(ui: PracticeUi, onAgain: () -> Unit, onDone: () -> Unit) {
    ui.result?.let { ResultSummary(it) }
    ui.update?.let { CoachUpdateCard(it) }
    if (ui.update == null && ui.plan?.exercise != null) {
        Text("No notes heard, so nothing was recorded.", color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedButton(onClick = onAgain, modifier = Modifier.weight(1f)) { Text("Again") }
        Button(onClick = onDone, modifier = Modifier.weight(1f)) { Text("Done") }
    }
}

@Composable
private fun ResultSummary(r: PracticeResult) {
    GlassCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("${r.correct} / ${r.notesExpected} notes · accuracy ${pct(r.accuracy)}", style = MaterialTheme.typography.titleMedium)
            Text("Wrong ${r.wrong} · missed ${r.missed}", style = MaterialTheme.typography.bodyMedium)
            r.achievedBpm?.let { Text("Your pace ≈ ${it.roundToInt()} BPM", style = MaterialTheme.typography.bodyMedium) }
            r.evenness?.let { Text("Evenness ${pct(it)}", style = MaterialTheme.typography.bodyMedium) }
            r.meanAbsCents?.let { Text("Intonation ±${it.roundToInt()}¢", style = MaterialTheme.typography.bodyMedium) }
        }
    }
}

@Composable
fun KeepScreenOn() {
    val view = LocalView.current
    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }
}

package io.github.yellomush.pickle.ui.practice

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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.yellomush.pickle.ui.components.BackButton
import io.github.yellomush.pickle.R
import io.github.yellomush.pickle.audio.MicrophoneException
import io.github.yellomush.pickle.coach.Outcome
import io.github.yellomush.pickle.coach.PracticeResult
import io.github.yellomush.pickle.dsp.NoteMath
import io.github.yellomush.pickle.ui.components.CoachUpdateCard
import io.github.yellomush.pickle.ui.components.ExerciseText
import io.github.yellomush.pickle.ui.components.FRETBOARD_HELP
import io.github.yellomush.pickle.ui.components.HelpButton
import io.github.yellomush.pickle.ui.components.HowToRead
import io.github.yellomush.pickle.ui.components.DegreeLegend
import io.github.yellomush.pickle.ui.components.Fretboard
import io.github.yellomush.pickle.ui.components.LabelMode
import io.github.yellomush.pickle.ui.components.LabelModeSelector
import io.github.yellomush.pickle.ui.components.patternLabel
import io.github.yellomush.pickle.ui.components.pct
import io.github.yellomush.pickle.ui.navigation.PracticeDestination
import io.github.yellomush.pickle.ui.permission.PermissionGate
import io.github.yellomush.pickle.ui.theme.GlassCard
import io.github.yellomush.pickle.ui.theme.LocalTunerColors
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PracticeRoute(
    args: PracticeDestination,
    onBack: () -> Unit,
    viewModel: PracticeViewModel = viewModel(key = args.toString(), factory = PracticeViewModel.factory(args)),
) {
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    // Leaving the app mid-exercise frees the mic right away, so the "mic in use" indicator goes off.
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { viewModel.pause() }
    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = { Text(if (ui.plan?.exercise == null) "Free practice" else "Practice") },
                navigationIcon = {
                    BackButton(onBack)
                },
                actions = { HelpButton() },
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
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(plan.title, style = MaterialTheme.typography.titleLarge)
                Text("What to do", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                Text(plan.whatToDo, style = MaterialTheme.typography.bodyLarge)
                Text(plan.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("Tip: ${plan.tip}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
        when (ui.phase) {
            Phase.Loading -> Unit
            Phase.Ready -> ReadyPanel(ui, onStart, onTempo, onOctaveLenient)
            Phase.Listening -> ListeningPanel(ui, onStop)
            Phase.Done -> DonePanel(ui, onAgain, onDone)
        }
        Spacer(Modifier.height(8.dp))
        if (plan.type != null) {
            Text("Show in the dots", style = MaterialTheme.typography.labelLarge)
            LabelModeSelector(labelMode, { labelMode = it }, Modifier.fillMaxWidth())
            DegreeLegend()
        }
        HowToRead("How to read the neck diagram", FRETBOARD_HELP)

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
    if (ui.plan?.timed != false) TempoControl(ui.tempo, onTempo)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("Easy scoring", style = MaterialTheme.typography.titleSmall)
            Text(
                "Count a note as right if it has the right name, even played higher or lower. Turn off for exact positions.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked = ui.octaveLenient, onCheckedChange = onOctaveLenient)
    }
    Button(onClick = onStart, modifier = Modifier.fillMaxWidth().height(56.dp)) {
        Icon(painterResource(R.drawable.ic_play), contentDescription = null)
        Spacer(Modifier.width(8.dp))
        Text("Start listening")
    }
    Text(
        if (ui.plan?.timed == false) {
            "1. Press the chord shape.  2. Tap Start listening.  3. Pluck the ringed string, let it ring, then the next one.  " +
                "4. If a note is wrong, adjust that finger and pluck again. It finishes by itself at the last string."
        } else {
            "1. Tap Start listening.  2. Play each note in order; the pink ring shows the next one.  " +
                "3. Keep time with the flashing dots. Slow is fine.  4. It finishes by itself at the last note."
        },
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun TempoControl(tempo: Int, onTempo: (Int) -> Unit) {
    Text("Speed (metronome)", style = MaterialTheme.typography.labelLarge)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        FilledTonalIconButton(onClick = { onTempo(tempo - 5) }) { Icon(painterResource(R.drawable.ic_remove), contentDescription = "Slower") }
        Text(ExerciseText.speed(tempo), style = MaterialTheme.typography.titleLarge)
        FilledTonalIconButton(onClick = { onTempo(tempo + 5) }) { Icon(painterResource(R.drawable.ic_add), contentDescription = "Faster") }
    }
}

@Composable
private fun ListeningPanel(ui: PracticeUi, onStop: () -> Unit) {
    val plan = ui.plan ?: return
    val colors = LocalTunerColors.current
    val next = plan.sequence.getOrNull(ui.index)
    if (plan.timed) MetronomeDots(ui.beat)
    LinearProgressIndicator(progress = { ui.index.toFloat() / plan.sequence.size }, modifier = Modifier.fillMaxWidth())
    Text(
        if (plan.timed) "${ui.index} of ${plan.sequence.size} notes · ${ExerciseText.speed(ui.tempo)}" else "${ui.index} of ${plan.sequence.size} strings",
        style = MaterialTheme.typography.labelLarge,
    )
    next?.let {
        val stringNumber = plan.stringCount - it.string
        val where = if (it.fret == 0) "open (no finger)" else "fret ${it.fret} · finger ${it.finger}"
        Text("Next: string $stringNumber · $where", style = MaterialTheme.typography.titleLarge)
        Text("(the note ${NoteMath.pitchClass(it.midi)})", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    val heard = ui.lastHeardMidi
    if (heard != null && ui.lastOutcome != null) {
        val (text, color) = when (ui.lastOutcome) {
            Outcome.Correct -> "✓ Right note" to colors.inTune
            Outcome.SkippedOne -> "You skipped a note. That's OK, keep going" to colors.close
            Outcome.Wrong -> "Not quite: that was ${NoteMath.pitchClass(heard)}. Try the ringed note again" to colors.off
        }
        val animated by animateColorAsState(color, label = "feedback")
        Text(text, color = animated, style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
    }
    OutlinedButton(onClick = onStop, modifier = Modifier.fillMaxWidth().height(52.dp)) {
        Icon(painterResource(R.drawable.ic_stop), contentDescription = null)
        Spacer(Modifier.width(8.dp))
        Text("Finish and see my score")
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
                if (on) (if (i == 0) colors.root else MaterialTheme.colorScheme.primary) else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.15f),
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
        Text(
            "No right notes were heard, so this didn't count. Check nothing covers the mic and try again.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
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
            Text("You played ${r.correct} of ${r.notesExpected} notes right", style = MaterialTheme.typography.titleMedium)
            Text("Wrong notes: ${r.wrong} · skipped: ${r.missed}", style = MaterialTheme.typography.bodyMedium)
            r.achievedBpm?.let { Text("Your speed: about ${it.roundToInt()} beats/min", style = MaterialTheme.typography.bodyMedium) }
            r.evenness?.let {
                val word = if (it >= 0.85) "very steady" else if (it >= 0.65) "fairly steady" else "uneven: try slower"
                Text("Timing: $word (${pct(it)})", style = MaterialTheme.typography.bodyMedium)
            }
            r.meanAbsCents?.let {
                val word = if (it <= 10) "clean" else if (it <= 25) "OK" else "pressing too hard or bending?"
                Text("Pitch: $word (±${it.roundToInt()} cents)", style = MaterialTheme.typography.bodyMedium)
            }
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

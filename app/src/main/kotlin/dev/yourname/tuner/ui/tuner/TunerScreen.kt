package dev.yourname.tuner.ui.tuner

import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.yourname.tuner.R
import dev.yourname.tuner.audio.MicrophoneException
import dev.yourname.tuner.dsp.NoteMath
import dev.yourname.tuner.dsp.TunerSnapshot
import dev.yourname.tuner.ui.permission.PermissionGate
import dev.yourname.tuner.ui.theme.LocalTunerColors
import kotlin.math.abs

/** Stateful entry point: wires the ViewModel to the stateless UI below. */
@Composable
fun TunerRoute(onOpenSettings: () -> Unit, viewModel: TunerViewModel = viewModel(factory = TunerViewModel.Factory)) {
    val config by viewModel.config.collectAsStateWithLifecycle()
    Scaffold(
        topBar = {
            TunerTopBar(
                config = config,
                onTuningSelected = viewModel::onTuningSelected,
                onOpenSettings = onOpenSettings,
            )
        },
    ) { padding ->
        PermissionGate(Modifier.padding(padding)) {
            // Collected only inside the gate: the mic never starts without permission.
            val audio by viewModel.audio.collectAsStateWithLifecycle()
            TunerContent(
                config = config,
                audio = audio,
                onStringTapped = viewModel::onStringTapped,
                onAutoSelected = viewModel::onAutoSelected,
                onRetry = viewModel::onRetry,
                modifier = Modifier.padding(padding),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TunerTopBar(config: TunerConfig, onTuningSelected: (String) -> Unit, onOpenSettings: () -> Unit) {
    var menuOpen by remember { mutableStateOf(false) }
    TopAppBar(
        title = {
            Box {
                TextButton(onClick = { menuOpen = true }) {
                    Text(config.tuning.name, style = MaterialTheme.typography.titleLarge)
                    Icon(painterResource(R.drawable.ic_expand), contentDescription = stringResource(R.string.choose_tuning))
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    config.tunings.forEach { tuning ->
                        DropdownMenuItem(
                            text = { Text("${tuning.name}  ·  ${tuning.strings.joinToString(" ") { NoteMath.pitchClass(it) }}") },
                            onClick = {
                                menuOpen = false
                                onTuningSelected(tuning.id)
                            },
                        )
                    }
                }
            }
        },
        actions = {
            IconButton(onClick = onOpenSettings) {
                Icon(painterResource(R.drawable.ic_settings), contentDescription = stringResource(R.string.settings))
            }
        },
    )
}

@Composable
fun TunerContent(
    config: TunerConfig,
    audio: AudioState,
    onStringTapped: (Int) -> Unit,
    onAutoSelected: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    KeepScreenOn()
    when (audio) {
        is AudioState.Failed -> MicError(audio.reason, onRetry, modifier)
        AudioState.Starting -> Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        is AudioState.Running -> {
            InTuneHaptics(audio.snapshot.lockCount)
            Column(
                modifier = modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Spacer(Modifier.weight(1f))
                NoteReadout(audio.snapshot)
                Spacer(Modifier.height(32.dp))
                CentsMeter(
                    cents = audio.snapshot.reading?.cents,
                    active = audio.snapshot.isLive,
                    inTune = audio.snapshot.inTune,
                    modifier = Modifier.fillMaxWidth().height(56.dp),
                )
                Spacer(Modifier.weight(1f))
                StringChips(
                    tuning = config.tuning,
                    mode = config.mode,
                    detectedIndex = audio.snapshot.reading?.stringIndex?.takeIf { audio.snapshot.isLive },
                    onStringTapped = onStringTapped,
                    onAutoSelected = onAutoSelected,
                )
                Spacer(Modifier.height(16.dp))
                InputLevel(audio.snapshot.levelDb)
            }
        }
    }
}

@Composable
private fun NoteReadout(snapshot: TunerSnapshot) {
    val reading = snapshot.reading
    val colors = LocalTunerColors.current
    if (reading == null) {
        Text(
            stringResource(R.string.play_a_string),
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        return
    }
    val statusColor = centsColor(reading.cents, snapshot.inTune)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        // Dim the last note once the string stops ringing.
        modifier = Modifier.alpha(if (snapshot.isLive) 1f else 0.45f),
    ) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                NoteMath.pitchClass(reading.targetMidi),
                fontSize = 112.sp,
                fontWeight = FontWeight.Bold,
                color = if (snapshot.inTune) colors.inTune else MaterialTheme.colorScheme.onSurface,
            )
            Text(
                NoteMath.octave(reading.targetMidi).toString(),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 20.dp),
            )
        }
        val status = when {
            snapshot.inTune -> stringResource(R.string.in_tune)
            reading.cents < 0 -> stringResource(R.string.tune_up)
            else -> stringResource(R.string.tune_down)
        }
        Text(status, style = MaterialTheme.typography.titleLarge, color = statusColor)
        Spacer(Modifier.height(8.dp))
        Text(
            stringResource(R.string.cents_format, reading.cents),
            style = MaterialTheme.typography.headlineSmall,
            color = statusColor,
        )
        Spacer(Modifier.height(4.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(R.string.frequency_format, reading.frequency), style = MaterialTheme.typography.bodyLarge)
            Text(
                stringResource(R.string.target_format, reading.targetFrequency),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (reading.detectedMidi != reading.targetMidi) {
            Text(
                stringResource(R.string.detected_format, NoteMath.noteName(reading.detectedMidi)),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Red → amber → green by |cents|. Step 4 replaces this with a continuous gradient. */
@Composable
fun centsColor(cents: Double, inTune: Boolean) = with(LocalTunerColors.current) {
    when {
        inTune || abs(cents) <= NoteMath.IN_TUNE_CENTS -> this.inTune
        abs(cents) <= 20 -> close
        else -> off
    }
}

@Composable
private fun InputLevel(levelDb: Double) {
    // Maps −70…−10 dBFS onto the bar; helps check the mic is hearing the guitar at all.
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Text(
            stringResource(R.string.input_level),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.width(8.dp))
        LinearProgressIndicator(
            progress = { ((levelDb + 70.0) / 60.0).toFloat().coerceIn(0f, 1f) },
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun MicError(reason: MicrophoneException.Reason, onRetry: () -> Unit, modifier: Modifier) {
    Column(
        modifier = modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(stringResource(R.string.error_mic_title), style = MaterialTheme.typography.headlineSmall)
        Text(
            stringResource(
                if (reason == MicrophoneException.Reason.InUse) R.string.error_mic_in_use else R.string.error_mic_generic,
            ),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Button(onClick = onRetry) { Text(stringResource(R.string.retry)) }
    }
}

/** A short confirm tap each time a string locks in tune. Uses the view's haptics: no VIBRATE permission needed. */
@Composable
private fun InTuneHaptics(lockCount: Int) {
    val view = LocalView.current
    var lastSeen by remember { mutableIntStateOf(lockCount) }
    LaunchedEffect(lockCount) {
        if (lockCount > lastSeen) {
            val effect = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                HapticFeedbackConstants.CONFIRM
            } else {
                HapticFeedbackConstants.VIRTUAL_KEY
            }
            view.performHapticFeedback(effect)
        }
        lastSeen = lockCount
    }
}

/** Tuning takes both hands: don't let the screen dim mid-string. */
@Composable
private fun KeepScreenOn() {
    val view = LocalView.current
    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }
}

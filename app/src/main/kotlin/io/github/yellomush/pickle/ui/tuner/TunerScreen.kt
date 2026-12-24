package io.github.yellomush.pickle.ui.tuner

import io.github.yellomush.pickle.ui.components.LocalBottomBarInset
import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import io.github.yellomush.pickle.ui.components.RoundIconButton
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.yellomush.pickle.R
import io.github.yellomush.pickle.audio.MicrophoneException
import io.github.yellomush.pickle.coach.Song
import io.github.yellomush.pickle.dsp.NoteMath
import io.github.yellomush.pickle.dsp.TunerSnapshot
import io.github.yellomush.pickle.ui.coach.SongCard
import io.github.yellomush.pickle.ui.permission.PermissionGate
import io.github.yellomush.pickle.ui.theme.LocalTunerColors
import io.github.yellomush.pickle.ui.theme.forCents
import kotlin.math.abs

/** Stateful entry point: wires the ViewModel to the stateless UI below. */
@Composable
fun TunerRoute(onOpenSettings: () -> Unit, viewModel: TunerViewModel = viewModel(factory = TunerViewModel.Factory)) {
    val config by viewModel.config.collectAsStateWithLifecycle()
    Scaffold(
        containerColor = Color.Transparent,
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
            val tuned by viewModel.tunedStrings.collectAsStateWithLifecycle()
            val song by viewModel.songSuggestion.collectAsStateWithLifecycle()
            TunerContent(
                config = config,
                audio = audio,
                tuned = tuned,
                song = song,
                onSongDismissed = viewModel::onSongDismissed,
                onStringTapped = viewModel::onStringTapped,
                onAutoSelected = viewModel::onAutoSelected,
                onRetry = viewModel::onRetry,
                modifier = Modifier.padding(padding),
            )
        }
    }
}

@Composable
private fun TunerTopBar(config: TunerConfig, onTuningSelected: (String) -> Unit, onOpenSettings: () -> Unit) {
    var menuOpen by remember { mutableStateOf(false) }
    val colors = LocalTunerColors.current
    Row(
        Modifier.fillMaxWidth().statusBarsPadding().padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.weight(1f)) {
            // Tuning picker as a yellow pill: tap to open the list.
            Row(
                Modifier.clip(CircleShape)
                    .background(colors.pastel.yellow)
                    .clickable(role = Role.Button, onClickLabel = stringResource(R.string.choose_tuning)) { menuOpen = true }
                    .padding(start = 18.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(stringResource(R.string.tuning_label), style = MaterialTheme.typography.labelSmall, color = colors.ink.copy(alpha = 0.68f))
                    Text(config.tuning.name, style = MaterialTheme.typography.titleMedium, color = colors.ink)
                }
                Spacer(Modifier.width(6.dp))
                Icon(painterResource(R.drawable.ic_expand), contentDescription = stringResource(R.string.choose_tuning), tint = colors.ink)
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
        RoundIconButton(R.drawable.ic_settings, stringResource(R.string.settings), onOpenSettings, Modifier.padding(end = 8.dp))
    }
}

@Composable
fun TunerContent(
    config: TunerConfig,
    audio: AudioState,
    tuned: Set<Int>,
    song: Song?,
    onSongDismissed: () -> Unit,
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
            val snapshot = audio.snapshot
            // Top group (gauge + instruction) and bottom group (song, strings, mic) are pushed apart on
            // tall screens and scroll on short ones; the gauge scales with the available height.
            BoxWithConstraints(modifier.fillMaxSize()) {
                val gaugeWidth = minOf(maxWidth - 72.dp, maxHeight * 0.5f)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .heightIn(min = maxHeight)
                        .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 12.dp + LocalBottomBarInset.current),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    // Gauge + reading sit on one paper card; the gauge keeps its red → amber → green meaning.
                    Column(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(32.dp)).background(LocalTunerColors.current.glass).padding(vertical = 18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        ArcGauge(
                            cents = snapshot.reading?.cents,
                            active = snapshot.isLive,
                            inTune = snapshot.inTune,
                            modifier = Modifier.width(gaugeWidth),
                        )
                        Row(Modifier.width(gaugeWidth)) {
                            Text(stringResource(R.string.gauge_low), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.weight(1f))
                            Text(stringResource(R.string.gauge_high), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        NoteReadout(snapshot, config.tuning.strings.size)
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Spacer(Modifier.height(16.dp))
                        AnimatedVisibility(visible = song != null, enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) {
                            // Keep the last song while animating out.
                            var shown by remember { mutableStateOf(song) }
                            if (song != null) shown = song
                            shown?.let {
                                Column {
                                    Text(
                                        stringResource(R.string.all_strings_in_tune),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = LocalTunerColors.current.inTune,
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    SongCard(it, onDismiss = onSongDismissed)
                                    Spacer(Modifier.height(12.dp))
                                }
                            }
                        }
                        StringChips(
                            tuning = config.tuning,
                            mode = config.mode,
                            detectedIndex = snapshot.reading?.stringIndex?.takeIf { snapshot.isLive },
                            tuned = tuned,
                            onStringTapped = onStringTapped,
                            onAutoSelected = onAutoSelected,
                        )
                        Spacer(Modifier.height(12.dp))
                        InputLevel(snapshot.levelDb)
                    }
                }
            }
        }
    }
}

/** Ordinal string name as guitarists say it: string 1 is the thinnest. */
@Composable
fun stringName(number: Int, count: Int): String = when (number) {
    1 -> stringResource(R.string.string_thinnest, number.ordinal())
    count -> stringResource(R.string.string_thickest, number.ordinal())
    else -> stringResource(R.string.string_plain, number.ordinal())
}

fun Int.ordinal(): String = this.toString() + when {
    this % 100 in 11..13 -> "th"
    this % 10 == 1 -> "st"
    this % 10 == 2 -> "nd"
    this % 10 == 3 -> "rd"
    else -> "th"
}

@Composable
private fun NoteReadout(snapshot: TunerSnapshot, stringCount: Int) {
    val reading = snapshot.reading
    val colors = LocalTunerColors.current
    if (reading == null) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                stringResource(R.string.play_a_string),
                style = MaterialTheme.typography.headlineMedium,
            )
            Text(
                stringResource(R.string.play_a_string_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
        return
    }
    val statusColor by animateColorAsState(colors.forCents(reading.cents, snapshot.inTune), label = "status")
    // In-tune pulse: the note pops (spring overshoot) each time a string locks.
    val pop = remember { Animatable(1f) }
    LaunchedEffect(snapshot.lockCount) {
        if (snapshot.lockCount > 0) {
            pop.snapTo(1.18f)
            pop.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow))
        }
    }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        // Dim the last note once the string stops ringing.
        modifier = Modifier.alpha(if (snapshot.isLive) 1f else 0.45f).scale(pop.value),
    ) {
        Text(
            NoteMath.pitchClass(reading.targetMidi),
            fontSize = 88.sp,
            fontWeight = FontWeight.Black,
            color = if (snapshot.inTune) colors.inTune else MaterialTheme.colorScheme.onSurface,
        )
        Text(
            stringName(stringCount - reading.stringIndex, stringCount),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(12.dp))
        // What to do, in words: tighten raises the pitch, loosen lowers it.
        val far = abs(reading.cents) > 20
        val (action, reason) = when {
            snapshot.inTune -> stringResource(R.string.in_tune) to stringResource(R.string.in_tune_hint)
            reading.cents < 0 -> stringResource(if (far) R.string.tighten else R.string.tighten_little) to stringResource(R.string.too_low)
            else -> stringResource(if (far) R.string.loosen else R.string.loosen_little) to stringResource(R.string.too_high)
        }
        Text(action, style = MaterialTheme.typography.headlineMedium, color = statusColor)
        Text(reason, style = MaterialTheme.typography.bodyLarge, color = statusColor)
        Spacer(Modifier.height(6.dp))
        Text(
            stringResource(R.string.reading_details, reading.cents, reading.frequency, reading.targetFrequency),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (reading.detectedMidi != reading.targetMidi) {
            Text(
                stringResource(R.string.detected_format, NoteMath.pitchClass(reading.detectedMidi)),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.close,
                textAlign = TextAlign.Center,
            )
        }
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
        modifier = modifier.fillMaxSize().padding(bottom = LocalBottomBarInset.current).padding(32.dp),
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

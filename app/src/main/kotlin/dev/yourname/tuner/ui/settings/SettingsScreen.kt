package dev.yourname.tuner.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.yourname.tuner.R
import dev.yourname.tuner.data.ThemeMode
import dev.yourname.tuner.dsp.NoteMath
import dev.yourname.tuner.dsp.Tuning
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsRoute(
    onBack: () -> Unit,
    onAddTuning: () -> Unit,
    onLevelCheck: () -> Unit = {},
    viewModel: SettingsViewModel = viewModel(factory = SettingsViewModel.Factory),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(painterResource(R.drawable.ic_arrow_back), contentDescription = stringResource(R.string.back))
                    }
                },
            )
        },
    ) { padding ->
        val current = state ?: return@Scaffold // first DataStore read takes a few ms
        LazyColumn(Modifier.padding(padding), contentPadding = PaddingValues(16.dp)) {
            item { SectionTitle(R.string.your_level) }
            item {
                Text(
                    stringResource(R.string.your_level_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            item {
                OutlinedButton(onClick = onLevelCheck, modifier = Modifier.padding(top = 8.dp)) { Text(stringResource(R.string.redo_level_check)) }
            }
            item { HorizontalDivider(Modifier.padding(vertical = 16.dp)) }

            item { SectionTitle(R.string.calibration) }
            item { A4Slider(current.settings.a4, viewModel::setA4) }
            item { HorizontalDivider(Modifier.padding(vertical = 16.dp)) }

            item { SectionTitle(R.string.theme) }
            item { ThemeSelector(current.settings.themeMode, viewModel::setThemeMode) }
            item { HorizontalDivider(Modifier.padding(vertical = 16.dp)) }

            item { SectionTitle(R.string.tunings) }
            items(current.tunings, key = { it.id }) { tuning ->
                TuningRow(
                    tuning = tuning,
                    selected = tuning.id == current.settings.tuningId,
                    onSelect = { viewModel.selectTuning(tuning.id) },
                    onDelete = { viewModel.deleteTuning(tuning.id) },
                )
            }
            item {
                OutlinedButton(onClick = onAddTuning, modifier = Modifier.padding(top = 8.dp)) {
                    Icon(painterResource(R.drawable.ic_add), contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.add_custom_tuning))
                }
            }
        }
    }
}

@Composable
private fun SectionTitle(titleRes: Int) {
    Text(
        stringResource(titleRes),
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(bottom = 8.dp),
    )
}

/** Local state while dragging; persisted once on release, so we don't write to disk per pixel. */
@Composable
private fun A4Slider(a4: Double, onCommit: (Double) -> Unit) {
    var dragging by remember { mutableStateOf<Float?>(null) }
    val shown = dragging ?: a4.toFloat()
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(R.string.a4_format, shown), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        TextButton(onClick = { onCommit(NoteMath.DEFAULT_A4) }, enabled = a4 != NoteMath.DEFAULT_A4) {
            Text(stringResource(R.string.reset))
        }
    }
    Slider(
        value = shown,
        onValueChange = { dragging = it.roundToInt().toFloat() },
        onValueChangeFinished = {
            dragging?.let { onCommit(it.toDouble()) }
            dragging = null
        },
        valueRange = NoteMath.A4_RANGE.start.toFloat()..NoteMath.A4_RANGE.endInclusive.toFloat(),
        steps = 19, // 430, 431, …, 450: 21 positions = 19 between the ends
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ThemeSelector(mode: ThemeMode, onSelect: (ThemeMode) -> Unit) {
    val labels = mapOf(
        ThemeMode.System to R.string.theme_system,
        ThemeMode.Light to R.string.theme_light,
        ThemeMode.Dark to R.string.theme_dark,
    )
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        ThemeMode.entries.forEachIndexed { index, entry ->
            SegmentedButton(
                selected = entry == mode,
                onClick = { onSelect(entry) },
                shape = SegmentedButtonDefaults.itemShape(index, ThemeMode.entries.size),
            ) { Text(stringResource(labels.getValue(entry))) }
        }
    }
}

@Composable
private fun TuningRow(tuning: Tuning, selected: Boolean, onSelect: () -> Unit, onDelete: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .selectable(selected = selected, onClick = onSelect, role = Role.RadioButton)
            .padding(vertical = 4.dp),
    ) {
        RadioButton(selected = selected, onClick = null) // row handles the click
        Column(Modifier.weight(1f).padding(start = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(tuning.name, style = MaterialTheme.typography.bodyLarge)
            Text(
                tuning.strings.joinToString(" ") { NoteMath.noteName(it) },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (tuning.isCustom) {
            IconButton(onClick = onDelete) {
                Icon(
                    painterResource(R.drawable.ic_delete),
                    contentDescription = stringResource(R.string.delete_tuning, tuning.name),
                )
            }
        }
    }
}

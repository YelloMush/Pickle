package dev.yourname.tuner.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.yourname.tuner.R
import dev.yourname.tuner.dsp.NoteMath
import dev.yourname.tuner.dsp.Tunings

/** B1 (61.7 Hz, just above the detector's 60 Hz floor) up to E5. */
private val EDITABLE_RANGE = 35..76

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TuningEditorRoute(onDone: () -> Unit, viewModel: SettingsViewModel = viewModel(factory = SettingsViewModel.Factory)) {
    var name by rememberSaveable { mutableStateOf("") }
    // Start from Standard; edits survive rotation.
    var strings by rememberSaveable { mutableStateOf(Tunings.STANDARD.strings) }
    val canSave = name.isNotBlank()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.new_tuning)) },
                navigationIcon = {
                    IconButton(onClick = onDone) {
                        Icon(painterResource(R.drawable.ic_arrow_back), contentDescription = stringResource(R.string.back))
                    }
                },
                actions = {
                    TextButton(
                        enabled = canSave,
                        onClick = {
                            viewModel.saveCustomTuning(name, strings)
                            onDone()
                        },
                    ) { Text(stringResource(R.string.save)) }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(40) },
                label = { Text(stringResource(R.string.tuning_name)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            // Show high string first, matching string numbering 1 (high) … 6 (low).
            strings.indices.reversed().forEach { index ->
                StringEditor(
                    label = stringResource(R.string.string_label, strings.size - index),
                    midi = strings[index],
                    onChange = { newMidi -> strings = strings.toMutableList().also { it[index] = newMidi } },
                )
            }
        }
    }
}

@Composable
private fun StringEditor(label: String, midi: Int, onChange: (Int) -> Unit) {
    val noteName = NoteMath.noteName(midi)
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        FilledTonalIconButton(onClick = { onChange(midi - 1) }, enabled = midi > EDITABLE_RANGE.first) {
            Icon(painterResource(R.drawable.ic_remove), contentDescription = stringResource(R.string.note_down, noteName))
        }
        Text(
            noteName,
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(min = 64.dp),
        )
        FilledTonalIconButton(onClick = { onChange(midi + 1) }, enabled = midi < EDITABLE_RANGE.last) {
            Icon(painterResource(R.drawable.ic_add), contentDescription = stringResource(R.string.note_up, noteName))
        }
    }
}

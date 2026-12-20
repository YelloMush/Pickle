package dev.yourname.tuner.ui.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.yourname.tuner.coach.ChangeSkill
import dev.yourname.tuner.coach.Experience
import dev.yourname.tuner.coach.Goal
import dev.yourname.tuner.coach.GuitarType
import dev.yourname.tuner.coach.Placement
import dev.yourname.tuner.theory.Chord
import dev.yourname.tuner.theory.ChordShapes
import dev.yourname.tuner.ui.components.ChordDiagram
import dev.yourname.tuner.ui.theme.GlassCard
import dev.yourname.tuner.ui.theme.LocalTunerColors

/**
 * First-launch level check. [redo] = opened again from Settings: "Skip" becomes "Cancel"
 * and nothing changes unless the answers are saved.
 */
@Composable
fun OnboardingRoute(
    redo: Boolean,
    onFinished: () -> Unit,
    onCancel: () -> Unit,
    viewModel: OnboardingViewModel = viewModel(factory = OnboardingViewModel.Factory),
) {
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    val steps = viewModel.steps
    val index = steps.indexOf(ui.question)
    BackHandler(enabled = index > 0) { viewModel.back() }

    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
            Text(
                if (ui.question == Question.Result) "Your starting point" else "Question ${index + 1} of ${steps.size - 1}",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            if (redo) {
                TextButton(onClick = onCancel) { Text("Cancel") }
            } else if (ui.question != Question.Result) {
                TextButton(onClick = { viewModel.skip(onFinished) }) { Text("Skip for now") }
            }
        }
        LinearProgressIndicator(progress = { (index + 1f) / steps.size }, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(20.dp))

        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val a = ui.answers
            when (ui.question) {
                Question.Experience -> {
                    Heading("Have you played guitar before?", "So the app can skip what you already know. There are no wrong answers.")
                    Experience.entries.forEach { e ->
                        Choice(e.label, a.experience == e && Question.Experience in ui.answered) {
                            viewModel.answer(Question.Experience) { it.copy(experience = e) }
                        }
                    }
                }
                Question.Chords -> {
                    Heading("Which chords can you already play cleanly?", "Tap every chord where all the strings ring without buzzing. Skip any you're unsure of.")
                    ChordPicker(a.knownChords) { chord ->
                        viewModel.answer(Question.Chords) {
                            it.copy(knownChords = if (chord in it.knownChords) it.knownChords - chord else it.knownChords + chord)
                        }
                    }
                    Text(
                        if (a.knownChords.isEmpty()) "None yet? That's fine: just tap Next." else "Selected: ${a.knownChords.joinToString()}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Question.Changes -> {
                    Heading("Can you switch between chords while strumming?", "Like going from one chord to the next without the rhythm stopping.")
                    ChangeSkill.entries.forEach { c ->
                        Choice(c.label, a.changes == c && Question.Changes in ui.answered) { viewModel.answer(Question.Changes) { it.copy(changes = c) } }
                    }
                }
                Question.Chart -> {
                    Heading("Can you read a chord chart like this one?", "This one shows the Em chord.")
                    GlassCard(Modifier.fillMaxWidth()) {
                        Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                            ChordDiagram(ChordShapes.forChord(Chord.parse("Em")), Modifier.size(width = 120.dp, height = 150.dp), description = "Em chord chart")
                        }
                    }
                    Choice("Yes, I know where my fingers go", a.readsCharts && Question.Chart in ui.answered) {
                        viewModel.answer(Question.Chart) { it.copy(readsCharts = true) }
                    }
                    Choice("Not really", !a.readsCharts && Question.Chart in ui.answered) {
                        viewModel.answer(Question.Chart) { it.copy(readsCharts = false) }
                    }
                }
                Question.Guitar -> {
                    Heading("What kind of guitar do you have?", "It changes a few tips, like how close to hold the phone.")
                    GuitarType.entries.forEach { g ->
                        Choice(g.label, a.guitar == g && Question.Guitar in ui.answered) { viewModel.answer(Question.Guitar) { it.copy(guitar = g) } }
                    }
                }
                Question.Goal -> {
                    Heading("What do you want to play?", "Your daily practice leans this way. You'll learn chords either way: they're the foundation.")
                    Goal.entries.forEach { g ->
                        Choice(g.label, a.goal == g && Question.Goal in ui.answered) { viewModel.answer(Question.Goal) { it.copy(goal = g) } }
                    }
                }
                Question.Time -> {
                    Heading("How long can you practise on most days?", "A little every day works better than a lot once a week. You can go longer whenever you like.")
                    listOf(5, 10, 15, 20, 30).forEach { m ->
                        Choice("$m minutes", a.minutesPerDay == m && Question.Time in ui.answered) {
                            viewModel.answer(Question.Time) { it.copy(minutesPerDay = m) }
                        }
                    }
                }
                Question.Result -> ResultPage(ui)
            }
        }

        Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (index > 0) {
                OutlinedButton(onClick = { viewModel.back() }, modifier = Modifier.weight(1f).height(52.dp)) { Text("Back") }
            }
            if (ui.question == Question.Result) {
                Button(onClick = { viewModel.finish(onFinished) }, enabled = !ui.saving, modifier = Modifier.weight(1f).height(52.dp)) {
                    Text("Let's go")
                }
            } else {
                Button(
                    onClick = viewModel::next,
                    enabled = ui.question in ui.answered || ui.question == Question.Chords,
                    modifier = Modifier.weight(1f).height(52.dp),
                ) { Text("Next") }
            }
        }
    }
}

@Composable
private fun Heading(title: String, subtitle: String) {
    Text(title, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
    Text(subtitle, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Spacer(Modifier.height(4.dp))
}

@Composable
private fun Choice(text: String, selected: Boolean, onClick: () -> Unit) {
    val colors = LocalTunerColors.current
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = if (selected) colors.root.copy(alpha = 0.16f) else colors.glass,
        border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) colors.root else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)),
        modifier = Modifier.fillMaxWidth().selectable(selected = selected, role = Role.RadioButton, onClick = onClick),
    ) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            RadioButton(selected = selected, onClick = null)
            Spacer(Modifier.width(8.dp))
            Text(text, style = MaterialTheme.typography.bodyLarge)
        }
    }
}

@Composable
private fun ChordPicker(selected: List<String>, onToggle: (String) -> Unit) {
    val colors = LocalTunerColors.current
    Placement.BEGINNER_CHORDS.chunked(4).forEach { row ->
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            row.forEach { name ->
                val on = name in selected
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (on) colors.root.copy(alpha = 0.16f) else colors.glass,
                    border = BorderStroke(if (on) 2.dp else 1.dp, if (on) colors.root else Color.Transparent),
                    modifier = Modifier.weight(1f).toggleable(value = on, role = Role.Checkbox) { onToggle(name) },
                ) {
                    Column(Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            if (on) "$name ✓" else name,
                            style = MaterialTheme.typography.titleMedium,
                            color = if (on) colors.root else MaterialTheme.colorScheme.onSurface,
                        )
                        ChordDiagram(
                            ChordShapes.forChord(Chord.parse(name)),
                            Modifier.size(width = 56.dp, height = 70.dp),
                            highlight = on,
                            description = "$name chord",
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ResultPage(ui: OnboardingUi) {
    val preview = ui.preview
    val colors = LocalTunerColors.current
    if (preview == null) return
    if (preview.complete) {
        Heading("You're past the beginner path", "Your daily plan will come from the coach: scales, finger work and chords at your level.")
    } else {
        val stage = preview.stage!!
        Heading("You'll start at stage ${stage.number}", stage.title)
        GlassCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Goal of this stage", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                Text(stage.goal, style = MaterialTheme.typography.bodyLarge)
                preview.next?.let {
                    Text("First lesson", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    Text(it.title, style = MaterialTheme.typography.titleMedium, color = colors.root)
                }
                if (preview.lessonsDone > 0) {
                    Text(
                        "${preview.lessonsDone} lessons marked as done from your answers. You can still open them any time.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
    Text(
        "Each day you'll get a short practice of about ${ui.answers.minutesPerDay} minutes: tune up, one new thing, " +
            "then chord switching, strumming and playing along. You can redo this check any time in Settings.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Placement.tips(ui.answers).forEach {
        Text("• $it", style = MaterialTheme.typography.bodyMedium)
    }
}

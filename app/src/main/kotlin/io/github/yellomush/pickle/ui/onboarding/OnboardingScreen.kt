package io.github.yellomush.pickle.ui.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.text.style.TextAlign
import io.github.yellomush.pickle.ui.coach.InkButton
import io.github.yellomush.pickle.ui.components.FlowerBadge
import io.github.yellomush.pickle.ui.components.PastelCard
import io.github.yellomush.pickle.ui.components.inkMuted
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import io.github.yellomush.pickle.coach.ChangeSkill
import io.github.yellomush.pickle.coach.Experience
import io.github.yellomush.pickle.coach.Goal
import io.github.yellomush.pickle.coach.GuitarType
import io.github.yellomush.pickle.coach.Placement
import io.github.yellomush.pickle.theory.Chord
import io.github.yellomush.pickle.theory.ChordShapes
import io.github.yellomush.pickle.ui.components.ChordDiagram
import io.github.yellomush.pickle.ui.theme.GlassCard
import io.github.yellomush.pickle.ui.theme.LocalTunerColors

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
                TextButton(onClick = onCancel) { Text("Cancel", color = MaterialTheme.colorScheme.onSurface) }
            } else if (ui.question != Question.Result) {
                TextButton(onClick = { viewModel.skip(onFinished) }) { Text("Skip for now", color = MaterialTheme.colorScheme.onSurface) }
            }
        }
        StepDots(current = index, total = steps.size)

        // Content sits in the vertical centre of the free space; it scrolls when it's taller than that.
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).heightIn(min = maxHeight).padding(vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                val a = ui.answers
                when (ui.question) {
                    Question.Experience -> {
                        Heading("Have you played guitar before?", "So the app can skip what you already know. There are no wrong answers.")
                        Experience.entries.forEachIndexed { i, e ->
                            Choice(i, e.label, a.experience == e && Question.Experience in ui.answered) {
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
                            textAlign = TextAlign.Center,
                        )
                    }
                    Question.Changes -> {
                        Heading("Can you switch between chords while strumming?", "Like going from one chord to the next without the rhythm stopping.")
                        ChangeSkill.entries.forEachIndexed { i, c ->
                            Choice(i, c.label, a.changes == c && Question.Changes in ui.answered) { viewModel.answer(Question.Changes) { it.copy(changes = c) } }
                        }
                    }
                    Question.Chart -> {
                        Heading("Can you read a chord chart like this one?", "This one shows the Em chord.")
                        Box(
                            Modifier.clip(RoundedCornerShape(28.dp)).background(LocalTunerColors.current.pastel.mint).padding(horizontal = 28.dp, vertical = 14.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            CompositionLocalProvider(LocalContentColor provides LocalTunerColors.current.ink) {
                                ChordDiagram(ChordShapes.forChord(Chord.parse("Em")), Modifier.size(width = 110.dp, height = 140.dp), description = "Em chord chart")
                            }
                        }
                        Choice(0, "Yes, I know where my fingers go", a.readsCharts && Question.Chart in ui.answered) {
                            viewModel.answer(Question.Chart) { it.copy(readsCharts = true) }
                        }
                        Choice(1, "Not really", !a.readsCharts && Question.Chart in ui.answered) {
                            viewModel.answer(Question.Chart) { it.copy(readsCharts = false) }
                        }
                    }
                    Question.Guitar -> {
                        Heading("What kind of guitar do you have?", "It changes a few tips, like how close to hold the phone.")
                        GuitarType.entries.forEachIndexed { i, g ->
                            Choice(i, g.label, a.guitar == g && Question.Guitar in ui.answered) { viewModel.answer(Question.Guitar) { it.copy(guitar = g) } }
                        }
                    }
                    Question.Goal -> {
                        Heading("What do you want to play?", "Your daily practice leans this way. You'll learn chords either way: they're the foundation.")
                        Goal.entries.forEachIndexed { i, g ->
                            Choice(i, g.label, a.goal == g && Question.Goal in ui.answered) { viewModel.answer(Question.Goal) { it.copy(goal = g) } }
                        }
                    }
                    Question.Time -> {
                        Heading("How long can you practise on most days?", "A little every day works better than a lot once a week. You can go longer whenever you like.")
                        listOf(5, 10, 15, 20, 30).forEachIndexed { i, m ->
                            Choice(i, "$m minutes", a.minutesPerDay == m && Question.Time in ui.answered) {
                                viewModel.answer(Question.Time) { it.copy(minutesPerDay = m) }
                            }
                        }
                    }
                    Question.Result -> ResultPage(ui)
                }
            }
        }

        Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (index > 0) {
                OutlinedButton(onClick = { viewModel.back() }, modifier = Modifier.weight(1f).height(56.dp)) {
                    Text("Back", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                }
            }
            if (ui.question == Question.Result) {
                InkButton("Let's go", { viewModel.finish(onFinished) }, Modifier.weight(1f).height(56.dp), enabled = !ui.saving)
            } else {
                InkButton(
                    "Next",
                    viewModel::next,
                    Modifier.weight(1f).height(56.dp),
                    enabled = ui.question in ui.answered || ui.question == Question.Chords,
                )
            }
        }
    }
}

/** One short bar per question: done = ink, current = pink, still to come = faint. */
@Composable
private fun StepDots(current: Int, total: Int) {
    val colors = LocalTunerColors.current
    val onSurface = MaterialTheme.colorScheme.onSurface
    Row(
        Modifier.fillMaxWidth().padding(top = 6.dp).semantics(mergeDescendants = true) {
            progressBarRangeInfo = ProgressBarRangeInfo((current + 1f) / total, 0f..1f)
        },
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        repeat(total) { i ->
            Box(
                Modifier.weight(if (i == current) 2f else 1f).height(6.dp).clip(CircleShape).background(
                    when {
                        i < current -> onSurface
                        i == current -> colors.root
                        else -> onSurface.copy(alpha = 0.12f)
                    },
                ),
            )
        }
    }
}

@Composable
private fun Heading(title: String, subtitle: String) {
    Text(
        title,
        style = MaterialTheme.typography.headlineLarge,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().semantics { heading() },
    )
    Text(
        subtitle,
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth(),
    )
    Spacer(Modifier.height(8.dp))
}

/**
 * Answer chip. Unselected: paper with a pastel letter disc. Selected: the whole chip takes the
 * pastel, gets an ink outline and the disc turns into an ink ✓.
 */
@Composable
private fun Choice(index: Int, text: String, selected: Boolean, onClick: () -> Unit) {
    val colors = LocalTunerColors.current
    val pastel = colors.pastel.cycle(index)
    val shape = RoundedCornerShape(22.dp)
    Row(
        Modifier.fillMaxWidth()
            .clip(shape)
            .background(if (selected) pastel else colors.glass)
            .border(2.dp, if (selected) colors.ink else Color.Transparent, shape)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(34.dp).clip(CircleShape).background(if (selected) colors.ink else pastel),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                if (selected) "✓" else ('A' + index).toString(),
                style = MaterialTheme.typography.titleSmall,
                color = if (selected) Color.White else colors.ink,
            )
        }
        Spacer(Modifier.width(14.dp))
        Text(
            text,
            style = MaterialTheme.typography.titleMedium,
            color = if (selected) colors.ink else MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun ChordPicker(selected: List<String>, onToggle: (String) -> Unit) {
    val colors = LocalTunerColors.current
    Placement.BEGINNER_CHORDS.chunked(4).forEachIndexed { r, row ->
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            row.forEachIndexed { c, name ->
                val on = name in selected
                val pastel = colors.pastel.cycle(r * 4 + c)
                val shape = RoundedCornerShape(20.dp)
                Column(
                    Modifier.weight(1f)
                        .clip(shape)
                        .background(if (on) pastel else colors.glass)
                        .border(2.dp, if (on) colors.ink else Color.Transparent, shape)
                        .toggleable(value = on, role = Role.Checkbox) { onToggle(name) }
                        .padding(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        if (on) "$name ✓" else name,
                        style = MaterialTheme.typography.titleMedium,
                        color = if (on) colors.ink else MaterialTheme.colorScheme.onSurface,
                    )
                    CompositionLocalProvider(LocalContentColor provides if (on) colors.ink else MaterialTheme.colorScheme.onSurface) {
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
        FlowerBadge("★", colors.pastel.yellow, size = 112.dp, points = 12)
        Heading("You're past the beginner path", "Your daily plan will come from the coach: scales, finger work and chords at your level.")
    } else {
        val stage = preview.stage!!
        FlowerBadge("${stage.number}", colors.pastel.cycle(stage.number), size = 112.dp, points = 12)
        Heading("You'll start at stage ${stage.number}", stage.title)
        PastelCard(colors.pastel.cycle(stage.number), Modifier.fillMaxWidth()) {
            Text("Goal of this stage", style = MaterialTheme.typography.labelLarge, color = inkMuted())
            Text(stage.goal, style = MaterialTheme.typography.bodyLarge)
            preview.next?.let {
                Spacer(Modifier.height(8.dp))
                Text("First lesson", style = MaterialTheme.typography.labelLarge, color = inkMuted())
                Text(it.title, style = MaterialTheme.typography.titleLarge)
            }
            if (preview.lessonsDone > 0) {
                Spacer(Modifier.height(8.dp))
                Text(
                    "${preview.lessonsDone} lessons marked as done from your answers. You can still open them any time.",
                    style = MaterialTheme.typography.bodySmall,
                    color = inkMuted(),
                )
            }
        }
    }
    GlassCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                "Each day: about ${ui.answers.minutesPerDay} minutes",
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                "Tune up, one new thing, then chord switching, strumming and playing along. You can redo this check any time in Settings.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Placement.tips(ui.answers).forEach {
                Text("• $it", style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

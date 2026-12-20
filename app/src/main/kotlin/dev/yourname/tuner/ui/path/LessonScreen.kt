package dev.yourname.tuner.ui.path

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.yourname.tuner.R
import dev.yourname.tuner.coach.Exercise
import dev.yourname.tuner.coach.LearningPath
import dev.yourname.tuner.coach.Lesson
import dev.yourname.tuner.coach.LessonKind
import dev.yourname.tuner.coach.LessonStatus
import dev.yourname.tuner.coach.PathProgress
import dev.yourname.tuner.coach.Stage
import dev.yourname.tuner.theory.Chord
import dev.yourname.tuner.theory.ChordShape
import dev.yourname.tuner.theory.ChordShapes
import dev.yourname.tuner.ui.components.ChordDiagram
import dev.yourname.tuner.ui.components.GradientBar
import dev.yourname.tuner.ui.components.HelpButton
import dev.yourname.tuner.ui.components.Pill
import dev.yourname.tuner.ui.theme.GlassCard
import dev.yourname.tuner.ui.theme.LocalTunerColors

private val FINGER_NAMES = mapOf(1 to "index", 2 to "middle", 3 to "ring", 4 to "pinky")

/** "Finger 2 (middle): string 5, fret 2" lines for a chord, thickest string first. */
fun fingerSteps(shape: ChordShape): List<String> {
    val n = shape.frets.size
    return shape.frets.mapIndexed { s, fret ->
        val string = n - s
        when (fret) {
            null -> "String $string: don't play it (×)"
            0 -> "String $string: open, no finger (O)"
            else -> "String $string: finger ${shape.fingers[s]} (${FINGER_NAMES[shape.fingers[s]]}) on fret $fret"
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LessonRoute(
    lessonId: String,
    onBack: () -> Unit,
    onOpenLesson: (Lesson) -> Unit,
    onStartExercise: (Exercise) -> Unit,
    onOpenTuner: () -> Unit,
    viewModel: PathViewModel = viewModel(key = "lesson_$lessonId", factory = PathViewModel.factory(lessonId)),
) {
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    val lesson = ui.lesson
    val stage = ui.stage
    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        if (stage != null && lesson != null) {
                            "Stage ${stage.number} · lesson ${stage.lessons.indexOf(lesson) + 1} of ${stage.lessons.size}"
                        } else {
                            "Lesson"
                        },
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(painterResource(R.drawable.ic_arrow_back), contentDescription = "Back") }
                },
                actions = { HelpButton() },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
            )
        },
    ) { padding ->
        if (lesson == null || ui.progress == null) {
            Box(Modifier.padding(padding).fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            return@Scaffold
        }
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(lesson.title, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
            Text(lesson.summary, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)

            val chord = lesson.chord?.let(Chord::parse)
            if (chord != null) {
                val shape = ChordShapes.forChord(chord)
                GlassCard(Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        ChordDiagram(shape, Modifier.size(width = 130.dp, height = 165.dp), highlight = true, description = "${chord.name} chord chart")
                        Spacer(Modifier.width(16.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(chord.name, style = MaterialTheme.typography.displaySmall, color = LocalTunerColors.current.root)
                            if (lesson.kind == LessonKind.ChordLearn) {
                                Text("Where your fingers go", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                                fingerSteps(shape).forEach { Text(it, style = MaterialTheme.typography.bodySmall) }
                            }
                        }
                    }
                }
            }

            if (lesson.kind == LessonKind.ChordLearn) {
                StepCard(
                    "How to practise it",
                    listOf(
                        "Put your fingers on one at a time, thickest string first.",
                        "Press with the very tips of your fingers, just behind the metal fret.",
                    ) + lesson.steps + "Take your hand off, shake it loose, and place the chord again. Repeat 5 times.",
                )
            } else {
                StepCard(if (lesson.kind == LessonKind.Tune) "Steps" else "In short", lesson.steps)
            }

            if (ui.done) {
                if (lesson.kind == LessonKind.ChordLearn) {
                    OutlinedButton(onClick = { lesson.exercise?.let(onStartExercise) }, modifier = Modifier.fillMaxWidth()) {
                        Text("Check it with the mic again")
                    }
                }
                DonePanel(ui.next, onOpenLesson, onBack)
            } else {
                when (lesson.kind) {
                    LessonKind.Tune -> {
                        Button(onClick = onOpenTuner, modifier = Modifier.fillMaxWidth().height(52.dp)) { Text("Open the tuner") }
                        OutlinedButton(onClick = viewModel::markDone, modifier = Modifier.fillMaxWidth()) { Text("Done: all six strings are green") }
                    }
                    LessonKind.ChordLearn -> {
                        Button(
                            onClick = { lesson.exercise?.let(onStartExercise) },
                            modifier = Modifier.fillMaxWidth().height(52.dp),
                        ) { Text("Check it with the mic") }
                        Text(
                            "The app listens while you pluck each string. A clean check completes this lesson.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        OutlinedButton(onClick = viewModel::markDone, modifier = Modifier.fillMaxWidth()) { Text("Skip the check: every string rings clearly") }
                    }
                    else -> Button(onClick = viewModel::markDone, modifier = Modifier.fillMaxWidth().height(52.dp)) { Text("Got it") }
                }
            }
        }
    }
}

@Composable
private fun StepCard(title: String, steps: List<String>) {
    GlassCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            steps.forEachIndexed { i, step ->
                Row(verticalAlignment = Alignment.Top) {
                    Box(
                        Modifier.size(26.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)),
                        contentAlignment = Alignment.Center,
                    ) { Text("${i + 1}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary) }
                    Spacer(Modifier.width(12.dp))
                    Text(step, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun DonePanel(next: Lesson?, onOpenLesson: (Lesson) -> Unit, onBack: () -> Unit) {
    val colors = LocalTunerColors.current
    GlassCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("Lesson complete ✓", style = MaterialTheme.typography.titleLarge, color = colors.inTune)
            if (next != null) {
                Text("Next up: ${next.title}", style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
                Button(onClick = { onOpenLesson(next) }, modifier = Modifier.fillMaxWidth()) { Text("Next lesson") }
            }
            OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("Back") }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// The whole path
// ---------------------------------------------------------------------------------------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PathRoute(
    onBack: () -> Unit,
    onOpenLesson: (Lesson) -> Unit,
    viewModel: PathViewModel = viewModel(key = "path", factory = PathViewModel.factory(null)),
) {
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = { Text("Your path") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(painterResource(R.drawable.ic_arrow_back), contentDescription = "Back") }
                },
                actions = { HelpButton() },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
            )
        },
    ) { padding ->
        val progress = ui.progress
        if (progress == null) {
            Box(Modifier.padding(padding).fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            return@Scaffold
        }
        LazyColumn(
            Modifier.padding(padding).fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Text(
                    "Six stages, from your first strum to your first blues. Each stage opens when the one before is done. " +
                        "You can always go back to an earlier lesson.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            items(LearningPath.STAGES, key = { it.number }) { stage ->
                StageCard(stage, progress, onOpenLesson)
            }
        }
    }
}

/** One stage with its lessons and their status; tapping an open lesson opens it. */
@Composable
fun StageCard(stage: Stage, progress: PathProgress, onOpenLesson: (Lesson) -> Unit, modifier: Modifier = Modifier) {
    val colors = LocalTunerColors.current
    val done = progress.stageDone(stage)
    val locked = stage.lessons.all { progress.status(it) == LessonStatus.Locked }
    GlassCard(modifier.fillMaxWidth().alpha(if (locked) 0.55f else 1f)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Pill("Stage ${stage.number}", if (done == stage.lessons.size) colors.inTune else colors.root)
                Spacer(Modifier.weight(1f))
                Text(
                    if (locked) "Locked" else "$done of ${stage.lessons.size} done",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(stage.title, style = MaterialTheme.typography.titleLarge)
            Text(stage.goal, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            GradientBar(done.toFloat() / stage.lessons.size, height = 6)
            stage.lessons.forEach { lesson -> LessonRow(lesson, progress.status(lesson), onOpenLesson) }
        }
    }
}

@Composable
private fun LessonRow(lesson: Lesson, status: LessonStatus, onOpen: (Lesson) -> Unit) {
    val colors = LocalTunerColors.current
    val (mark, tint) = when (status) {
        LessonStatus.Done -> "✓" to colors.inTune
        LessonStatus.Next -> "▶" to colors.root
        LessonStatus.Open -> "○" to MaterialTheme.colorScheme.onSurfaceVariant
        LessonStatus.Locked -> "🔒" to MaterialTheme.colorScheme.onSurfaceVariant
    }
    Row(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium)
            .clickable(enabled = status != LessonStatus.Locked) { onOpen(lesson) }
            .padding(vertical = 8.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(mark, color = tint, style = MaterialTheme.typography.titleMedium, modifier = Modifier.width(28.dp))
        Column(Modifier.weight(1f)) {
            Text(
                lesson.title,
                style = MaterialTheme.typography.bodyLarge,
                color = if (status == LessonStatus.Next) colors.root else MaterialTheme.colorScheme.onSurface,
            )
            if (status == LessonStatus.Next) {
                Text(lesson.summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Text("${lesson.minutes} min", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

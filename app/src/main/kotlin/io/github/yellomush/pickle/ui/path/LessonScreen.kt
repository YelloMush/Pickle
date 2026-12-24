package io.github.yellomush.pickle.ui.path

import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.TextButton
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.Role
import io.github.yellomush.pickle.ui.components.BackButton
import io.github.yellomush.pickle.ui.coach.InkButton
import io.github.yellomush.pickle.ui.components.DisplayTitle
import io.github.yellomush.pickle.ui.components.FlowerBadge
import io.github.yellomush.pickle.ui.components.PastelCard
import io.github.yellomush.pickle.ui.components.inkMuted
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
import io.github.yellomush.pickle.R
import io.github.yellomush.pickle.coach.Exercise
import io.github.yellomush.pickle.coach.LearningPath
import io.github.yellomush.pickle.coach.Lesson
import io.github.yellomush.pickle.coach.LessonKind
import io.github.yellomush.pickle.coach.LessonStatus
import io.github.yellomush.pickle.coach.PathProgress
import io.github.yellomush.pickle.coach.Stage
import io.github.yellomush.pickle.theory.Chord
import io.github.yellomush.pickle.theory.ChordShape
import io.github.yellomush.pickle.theory.ChordShapes
import io.github.yellomush.pickle.ui.components.ChordDiagram
import io.github.yellomush.pickle.ui.components.GradientBar
import io.github.yellomush.pickle.ui.components.HelpButton
import io.github.yellomush.pickle.ui.components.Pill
import io.github.yellomush.pickle.ui.theme.GlassCard
import io.github.yellomush.pickle.ui.theme.LocalTunerColors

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
                    BackButton(onBack)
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
            Text(lesson.title, style = MaterialTheme.typography.headlineMedium, modifier = Modifier.semantics { heading() })
            Text(lesson.summary, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)

            val chord = lesson.chord?.let(Chord::parse)
            if (chord != null) {
                val shape = ChordShapes.forChord(chord)
                PastelCard(LocalTunerColors.current.pastel.mint, Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier.clip(RoundedCornerShape(22.dp)).background(Color.White).padding(10.dp),
                        ) {
                            CompositionLocalProvider(LocalContentColor provides LocalTunerColors.current.ink) {
                                ChordDiagram(shape, Modifier.size(width = 112.dp, height = 144.dp), highlight = true, description = "${chord.name} chord chart")
                            }
                        }
                        Spacer(Modifier.width(16.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(chord.name, style = MaterialTheme.typography.displayMedium)
                            Text(
                                if (lesson.kind == LessonKind.ChordLearn) "Chord to learn" else "Example chart",
                                style = MaterialTheme.typography.labelLarge,
                                color = inkMuted(),
                            )
                        }
                    }
                    if (lesson.kind == LessonKind.ChordLearn) {
                        Spacer(Modifier.height(12.dp))
                        Text("Where your fingers go", style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(4.dp))
                        fingerSteps(shape).forEach { Text(it, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = 1.dp)) }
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
    val colors = LocalTunerColors.current
    GlassCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge)
            steps.forEachIndexed { i, step ->
                Row(verticalAlignment = Alignment.Top) {
                    Box(
                        Modifier.size(28.dp).clip(CircleShape).background(colors.pastel.cycle(i)),
                        contentAlignment = Alignment.Center,
                    ) { Text("${i + 1}", style = MaterialTheme.typography.labelLarge, color = colors.ink) }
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
    PastelCard(colors.pastel.sage, Modifier.fillMaxWidth(), padding = 20.dp) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            FlowerBadge("✓", Color.White.copy(alpha = 0.75f), size = 64.dp)
            Text("Lesson complete", style = MaterialTheme.typography.headlineSmall)
            if (next != null) {
                Text("Next up: ${next.title}", style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
                InkButton("Next lesson", { onOpenLesson(next) }, Modifier.fillMaxWidth().height(52.dp), onPastel = true)
            }
            TextButton(onClick = onBack) { Text("Back", color = colors.ink) }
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
                    BackButton(onBack)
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
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    DisplayTitle("Six stages", "first strum to first blues")
                    Text(
                        "Each stage opens when the one before is done. You can always go back to an earlier lesson.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            items(LearningPath.STAGES, key = { it.number }) { stage ->
                StageCard(stage, progress, onOpenLesson)
            }
        }
    }
}

/** Stage colour: each stage keeps the same pastel everywhere. */
@Composable
fun stageColor(number: Int): Color = LocalTunerColors.current.pastel.cycle(number)

/** One stage with its lessons and their status; tapping an open lesson opens it. */
@Composable
fun StageCard(stage: Stage, progress: PathProgress, onOpenLesson: (Lesson) -> Unit, modifier: Modifier = Modifier) {
    val done = progress.stageDone(stage)
    val locked = stage.lessons.all { progress.status(it) == LessonStatus.Locked }
    PastelCard(stageColor(stage.number), modifier.fillMaxWidth().alpha(if (locked) 0.6f else 1f), padding = 18.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            FlowerBadge("${stage.number}", Color.White.copy(alpha = 0.7f), size = 56.dp)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    if (locked) "Stage ${stage.number} · locked" else "Stage ${stage.number} · $done of ${stage.lessons.size} done",
                    style = MaterialTheme.typography.labelLarge,
                    color = inkMuted(),
                )
                Text(stage.title, style = MaterialTheme.typography.titleLarge)
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(stage.goal, style = MaterialTheme.typography.bodyMedium, color = inkMuted())
        Spacer(Modifier.height(10.dp))
        Box(Modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.55f))) {
            Box(Modifier.fillMaxWidth(done.toFloat() / stage.lessons.size).height(8.dp).clip(CircleShape).background(LocalTunerColors.current.ink))
        }
        Spacer(Modifier.height(10.dp))
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Color.White.copy(alpha = 0.5f)).padding(vertical = 4.dp),
        ) {
            stage.lessons.forEach { lesson -> LessonRow(lesson, progress.status(lesson), onOpenLesson) }
        }
    }
}

@Composable
private fun LessonRow(lesson: Lesson, status: LessonStatus, onOpen: (Lesson) -> Unit) {
    val ink = LocalTunerColors.current.ink
    Row(
        Modifier.fillMaxWidth()
            .clickable(enabled = status != LessonStatus.Locked, role = Role.Button) { onOpen(lesson) }
            .padding(vertical = 9.dp, horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(26.dp).clip(CircleShape).background(
                when (status) {
                    LessonStatus.Done -> ink
                    LessonStatus.Next -> LocalTunerColors.current.root
                    else -> Color.White.copy(alpha = 0.8f)
                },
            ),
            contentAlignment = Alignment.Center,
        ) {
            when (status) {
                LessonStatus.Done -> Text("✓", color = Color.White, style = MaterialTheme.typography.labelLarge)
                LessonStatus.Next -> Text("▶", color = Color.White, style = MaterialTheme.typography.labelSmall)
                LessonStatus.Locked -> Icon(painterResource(R.drawable.ic_lock), contentDescription = "Locked", tint = ink.copy(alpha = 0.5f), modifier = Modifier.size(14.dp))
                LessonStatus.Open -> Unit
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                lesson.title,
                style = if (status == LessonStatus.Next) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyLarge,
                color = if (status == LessonStatus.Locked) ink.copy(alpha = 0.55f) else ink,
            )
            if (status == LessonStatus.Next) {
                Text(lesson.summary, style = MaterialTheme.typography.bodySmall, color = inkMuted())
            }
        }
        Text("${lesson.minutes} min", style = MaterialTheme.typography.labelMedium, color = inkMuted())
    }
}

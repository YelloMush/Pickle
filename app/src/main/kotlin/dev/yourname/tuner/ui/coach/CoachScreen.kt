package dev.yourname.tuner.ui.coach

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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.yourname.tuner.R
import dev.yourname.tuner.coach.Exercise
import dev.yourname.tuner.coach.LearningPath
import dev.yourname.tuner.coach.Lesson
import dev.yourname.tuner.coach.PathProgress
import dev.yourname.tuner.coach.RoutineAction
import dev.yourname.tuner.coach.RoutineItem
import dev.yourname.tuner.coach.ExerciseSpec
import dev.yourname.tuner.coach.Recommendation
import dev.yourname.tuner.coach.SkillCategory
import dev.yourname.tuner.coach.SkillProfile
import dev.yourname.tuner.coach.Song
import dev.yourname.tuner.theory.NoteName
import dev.yourname.tuner.ui.components.ExerciseText
import dev.yourname.tuner.ui.components.GradientBar
import dev.yourname.tuner.ui.components.HelpButton
import dev.yourname.tuner.ui.components.HowToRead
import dev.yourname.tuner.ui.components.Pill
import dev.yourname.tuner.ui.components.SectionTitle
import dev.yourname.tuner.ui.components.pct
import dev.yourname.tuner.ui.path.StageCard
import dev.yourname.tuner.ui.theme.GlassCard
import dev.yourname.tuner.ui.theme.LocalTunerColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CoachRoute(
    onRoutine: (RoutineAction) -> Unit,
    onOpenLesson: (Lesson) -> Unit,
    onOpenPath: () -> Unit,
    onLevelCheck: () -> Unit,
    onAllExercises: () -> Unit,
    viewModel: CoachViewModel = viewModel(factory = CoachViewModel.Factory),
) {
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = { Text("Your practice") },
                actions = {
                    HelpButton()
                    IconButton(onClick = onAllExercises) {
                        Icon(painterResource(R.drawable.ic_list), contentDescription = "All exercises")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
            )
        },
    ) { padding ->
        val profile = ui.profile
        val path = ui.path
        if (ui.loading || profile == null || path == null) {
            Box(Modifier.padding(padding).fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            return@Scaffold
        }
        LazyColumn(
            Modifier.padding(padding).fillMaxSize(),
            contentPadding = PaddingValues(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (!ui.hasLevelCheck && path.lessonsDone < 3) {
                item { LevelCheckCard(onLevelCheck, Modifier.padding(horizontal = 16.dp)) }
            }
            item {
                if (path.complete) ProfileHero(profile, Modifier.padding(horizontal = 16.dp))
                else PathHero(path, profile.streakDays, Modifier.padding(horizontal = 16.dp))
            }
            item {
                val minutes = ui.routine.sumOf { it.minutes }
                Column(Modifier.padding(horizontal = 20.dp).semantics { heading() }) {
                    Text("Today · about $minutes min", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "Go top to bottom, like a lesson with a teacher. Each step says why it's there.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (ui.tuning.strings != dev.yourname.tuner.dsp.Tunings.STANDARD.strings) {
                item {
                    Text(
                        "Chord exercises are paused while your guitar is in ${ui.tuning.name} tuning.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 20.dp),
                    )
                }
            }
            itemsIndexed(ui.routine, key = { _, item -> "routine_" + item.key }) { i, item ->
                RoutineCard(
                    item,
                    step = i + 1,
                    onStart = { onRoutine(item.action) },
                    onSkip = item.recommendation?.let { rec -> { viewModel.skip(rec) } },
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }
            val stage = path.stage
            if (stage != null) {
                item { SectionTitle("Your path") }
                item { StageCard(stage, path, onOpenLesson, Modifier.padding(horizontal = 16.dp)) }
                item {
                    TextButton(onClick = onOpenPath, modifier = Modifier.padding(horizontal = 8.dp)) {
                        Text("See the whole path (${path.lessonsDone} of ${path.lessonsTotal} lessons done)")
                    }
                }
            }
            if (ui.tips.isNotEmpty()) {
                item { SectionTitle("Tips for you") }
                item {
                    GlassCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            ui.tips.forEach { Text("• $it", style = MaterialTheme.typography.bodyMedium) }
                        }
                    }
                }
            }
            if (path.complete || (stage?.number ?: 0) >= 5) {
                item { SectionTitle("Your skills") }
                item { SkillBars(profile, Modifier.padding(horizontal = 16.dp)) }
            }
            ui.song?.let { song ->
                item { SectionTitle("Song to learn") }
                item { SongCard(song, Modifier.padding(horizontal = 16.dp)) }
            }
            item {
                TextButton(onClick = onAllExercises, modifier = Modifier.padding(horizontal = 8.dp)) {
                    Text("See all ${ui.exercises.size} exercises")
                }
            }
        }
    }
}

@Composable
private fun LevelCheckCard(onClick: () -> Unit, modifier: Modifier = Modifier) {
    GlassCard(modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Find your starting point", style = MaterialTheme.typography.titleMedium)
            Text(
                "Seven quick questions so the app skips what you already know.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(onClick = onClick) { Text("Take the level check") }
        }
    }
}

@Composable
private fun PathHero(path: PathProgress, streakDays: Int, modifier: Modifier = Modifier) {
    val colors = LocalTunerColors.current
    val stage = path.stage ?: return
    val done = path.stageDone(stage)
    Box(
        modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(Brush.linearGradient(colors.heroGradient)).padding(20.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Stage ${stage.number} of ${LearningPath.STAGES.last().number}",
                    style = MaterialTheme.typography.titleSmall,
                    color = Color.White.copy(alpha = 0.85f),
                )
                Spacer(Modifier.weight(1f))
                Icon(painterResource(R.drawable.ic_flame), contentDescription = null, tint = Color(0xFFFFC145))
                Spacer(Modifier.width(4.dp))
                Text(
                    if (streakDays == 1) "1 day in a row" else "$streakDays days in a row",
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                )
            }
            Text(stage.title, style = MaterialTheme.typography.headlineSmall, color = Color.White)
            Box(Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.25f))) {
                Box(
                    Modifier.fillMaxWidth(done.toFloat() / stage.lessons.size).height(10.dp)
                        .clip(RoundedCornerShape(50)).background(Color.White),
                )
            }
            Text("$done of ${stage.lessons.size} lessons in this stage", style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.9f))
        }
    }
}

@Composable
private fun RoutineCard(item: RoutineItem, step: Int, onStart: () -> Unit, onSkip: (() -> Unit)?, modifier: Modifier = Modifier) {
    val colors = LocalTunerColors.current
    val accent = when (item.label) {
        "Warm up" -> colors.fifth
        "New today" -> colors.root
        "Chord switching", "Chords" -> colors.inTune
        "Strumming", "Play along" -> colors.seventh
        "Review", "Refresh" -> colors.third
        "Keep going" -> colors.seventh
        "New for you" -> colors.root
        else -> MaterialTheme.colorScheme.primary
    }
    GlassCard(modifier.fillMaxWidth()) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.Top) {
            Box(
                Modifier.size(32.dp).clip(RoundedCornerShape(50)).background(accent.copy(alpha = 0.2f)),
                contentAlignment = Alignment.Center,
            ) { Text("$step", style = MaterialTheme.typography.titleMedium, color = accent) }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Pill(item.label, accent)
                    Spacer(Modifier.weight(1f))
                    Text("${item.minutes} min", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(item.title, style = MaterialTheme.typography.titleMedium)
                Text(item.why, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = onStart) {
                        Icon(painterResource(R.drawable.ic_play), contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (item.action == RoutineAction.Tune) "Tune" else "Start")
                    }
                    if (onSkip != null) OutlinedButton(onClick = onSkip) { Text("Skip today") }
                }
            }
        }
    }
}

@Composable
private fun ProfileHero(profile: SkillProfile, modifier: Modifier = Modifier) {
    val colors = LocalTunerColors.current
    Box(
        modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(Brush.linearGradient(colors.heroGradient)).padding(20.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column {
                    Text("Level ${profile.level}", style = MaterialTheme.typography.headlineLarge, color = Color.White)
                    Text(ExerciseText.level(profile.level), style = MaterialTheme.typography.titleSmall, color = Color.White.copy(alpha = 0.85f))
                }
                Spacer(Modifier.weight(1f))
                Icon(painterResource(R.drawable.ic_flame), contentDescription = null, tint = Color(0xFFFFC145))
                Spacer(Modifier.width(4.dp))
                Text(
                    if (profile.streakDays == 1) "1 day in a row" else "${profile.streakDays} days in a row",
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                )
            }
            Box(Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.25f))) {
                Box(Modifier.fillMaxWidth(profile.levelProgress.toFloat()).height(10.dp).clip(RoundedCornerShape(50)).background(Color.White))
            }
            Text(
                if (profile.level >= 10) "Top level reached" else "${(profile.levelProgress * 100).toInt()} % of the way to level ${profile.level + 1}",
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.9f),
            )
            Text(
                "${profile.totalSessions} session${if (profile.totalSessions == 1) "" else "s"} played · " +
                    "${profile.mastered} exercise${if (profile.mastered == 1) "" else "s"} learned",
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.85f),
            )
        }
    }
}

@Composable
private fun SkillBars(profile: SkillProfile, modifier: Modifier = Modifier) {
    GlassCard(modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SkillCategory.entries.forEach { cat ->
                val value = profile.categories[cat] ?: 0.0
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(cat.title, style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            ExerciseText.category(cat),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                        )
                        Text(pct(value), style = MaterialTheme.typography.labelMedium)
                    }
                    GradientBar(value.toFloat())
                }
            }
        }
    }
}

/** "Key of A · 60 beats/min (slow)" style subtitle for an exercise. */
fun exerciseSubtitle(exercise: Exercise, tempo: Int, root: NoteName?): String = when (val spec = exercise.spec) {
    is ExerciseSpec.Pattern -> "Key of ${root ?: spec.defaultRoot} · ${ExerciseText.speed(tempo)}"
    is ExerciseSpec.Spider -> ExerciseText.speed(tempo)
    is ExerciseSpec.ChordChanges -> "Goal: ${spec.targetPerMinute} clean switches in a minute"
    is ExerciseSpec.ProgressionPlay -> ExerciseText.speed(tempo)
    is ExerciseSpec.ChordCheck -> "The app listens to each string"
    is ExerciseSpec.Strum -> "${ExerciseText.strumArrows(spec.pattern)} · ${ExerciseText.speed(tempo)}"
    is ExerciseSpec.ChordLoop -> ExerciseText.speed(tempo)
}

@Composable
fun SongCard(song: Song, modifier: Modifier = Modifier, onDismiss: (() -> Unit)? = null) {
    val colors = LocalTunerColors.current
    GlassCard(modifier.fillMaxWidth()) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.Top) {
            Box(
                Modifier.size(48.dp).clip(RoundedCornerShape(14.dp)).background(Brush.linearGradient(colors.heroGradient)),
                contentAlignment = Alignment.Center,
            ) { Icon(painterResource(R.drawable.ic_song), contentDescription = null, tint = Color.White) }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(song.title, style = MaterialTheme.typography.titleMedium)
                Text(song.artist, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    "Chords: ${song.chords}" + if (song.capo > 0) " · capo ${song.capo}" else "",
                    style = MaterialTheme.typography.bodySmall,
                )
                Text("${song.techniques} · ${ExerciseText.level(song.difficulty)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (onDismiss != null) {
                IconButton(onClick = onDismiss) { Icon(painterResource(R.drawable.ic_close), contentDescription = "Dismiss song") }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExercisesRoute(
    onBack: () -> Unit,
    onStart: (Exercise, Int, NoteName?) -> Unit,
    viewModel: CoachViewModel = viewModel(factory = CoachViewModel.Factory),
) {
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    val colors = LocalTunerColors.current
    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = { Text("All exercises") },
                actions = { HelpButton() },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(painterResource(R.drawable.ic_arrow_back), contentDescription = "Back") }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
            )
        },
    ) { padding ->
        LazyColumn(Modifier.padding(padding).fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SkillCategory.entries.forEach { cat ->
                item(key = cat.name) {
                    Column(Modifier.padding(top = 8.dp)) {
                        Text(cat.title, style = MaterialTheme.typography.titleLarge)
                        Text(ExerciseText.category(cat), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                items(ui.exercises.filter { it.exercise.category == cat }, key = { it.exercise.id }) { row ->
                    GlassCard(
                        Modifier.fillMaxWidth().clickable(enabled = row.unlocked) {
                            val root = (row.exercise.spec as? ExerciseSpec.Pattern)?.let { NoteName.parse(it.defaultRoot) }
                            onStart(row.exercise, row.tempo, root)
                        },
                    ) {
                        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(row.exercise.title, style = MaterialTheme.typography.titleMedium)
                                Text(ExerciseText.level(row.exercise.difficulty), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                if (row.unlocked) {
                                    val m = row.mastery
                                    if (m == null) {
                                        Text("Ready to try", style = MaterialTheme.typography.bodySmall, color = colors.root)
                                    } else {
                                        GradientBar(m.toFloat(), height = 6)
                                        Text("${ExerciseText.progress(m)} · ${ExerciseText.speed(row.tempo)}", style = MaterialTheme.typography.bodySmall)
                                    }
                                } else {
                                    Text(
                                        "Unlocks after: " + row.needs.joinToString(),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            Spacer(Modifier.width(12.dp))
                            Icon(
                                painterResource(if (row.unlocked) R.drawable.ic_play else R.drawable.ic_lock),
                                contentDescription = if (row.unlocked) "Start" else "Locked",
                                tint = if (row.unlocked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

package io.github.yellomush.pickle.ui.coach

import io.github.yellomush.pickle.ui.components.LocalBottomBarInset
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import io.github.yellomush.pickle.ui.components.BackButton
import io.github.yellomush.pickle.ui.components.DisplayTitle
import io.github.yellomush.pickle.ui.components.PastelCard
import io.github.yellomush.pickle.ui.components.ProgressRing
import io.github.yellomush.pickle.ui.components.RoundIconButton
import io.github.yellomush.pickle.ui.components.TileAction
import io.github.yellomush.pickle.ui.components.TileIcon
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
import io.github.yellomush.pickle.R
import io.github.yellomush.pickle.coach.Exercise
import io.github.yellomush.pickle.coach.LearningPath
import io.github.yellomush.pickle.coach.Lesson
import io.github.yellomush.pickle.coach.PathProgress
import io.github.yellomush.pickle.coach.RoutineAction
import io.github.yellomush.pickle.coach.RoutineItem
import io.github.yellomush.pickle.coach.ExerciseSpec
import io.github.yellomush.pickle.coach.Recommendation
import io.github.yellomush.pickle.coach.SkillCategory
import io.github.yellomush.pickle.coach.SkillProfile
import io.github.yellomush.pickle.coach.Song
import io.github.yellomush.pickle.theory.NoteName
import io.github.yellomush.pickle.ui.components.ExerciseText
import io.github.yellomush.pickle.ui.components.GradientBar
import io.github.yellomush.pickle.ui.components.HelpButton
import io.github.yellomush.pickle.ui.components.HowToRead
import io.github.yellomush.pickle.ui.components.Pill
import io.github.yellomush.pickle.ui.components.SectionTitle
import io.github.yellomush.pickle.ui.components.pct
import io.github.yellomush.pickle.ui.path.StageCard
import io.github.yellomush.pickle.ui.theme.GlassCard
import io.github.yellomush.pickle.ui.theme.LocalTunerColors

@Composable
fun CoachRoute(
    onRoutine: (RoutineAction) -> Unit,
    onOpenLesson: (Lesson) -> Unit,
    onOpenPath: () -> Unit,
    onLevelCheck: () -> Unit,
    onAllExercises: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenSession: () -> Unit = {},
    viewModel: CoachViewModel = viewModel(factory = CoachViewModel.Factory),
) {
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    val profile = ui.profile
    val path = ui.path
    if (ui.loading || profile == null || path == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }
    val colors = LocalTunerColors.current
    LazyColumn(
        Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp + LocalBottomBarInset.current),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f)) {
                    Text(
                        ui.today?.streak?.takeIf { it > 0 }?.let { "Hi there 👋  🔥 $it-day streak" } ?: "Hi there 👋",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    DisplayTitle("Ready", "to play?")
                }
                HelpButton(round = true)
                RoundIconButton(R.drawable.ic_list, "All exercises", onAllExercises, Modifier.padding(end = 8.dp))
                RoundIconButton(R.drawable.ic_settings, stringResource(R.string.settings), onOpenSettings)
            }
        }
        if (!ui.hasLevelCheck && path.lessonsDone < 3) {
            item { LevelCheckCard(onLevelCheck) }
        }
        item { TodayHero(ui, profile, path, onOpenSession) }
        if (ui.tuning.strings != io.github.yellomush.pickle.dsp.Tunings.STANDARD.strings) {
            item {
                Text(
                    "Chord exercises are paused while your guitar is in ${ui.tuning.name} tuning.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        item {
            Column(Modifier.padding(top = 4.dp).semantics { heading() }) {
                Text("Today's steps", style = MaterialTheme.typography.titleLarge)
                Text(
                    "Go in order, like a lesson with a teacher. Tap a card to start.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        val rows = ui.routine.withIndex().chunked(2)
        items(rows, key = { row -> "routine_" + row.joinToString { it.value.key } }) { row ->
            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEach { (i, item) ->
                    RoutineTile(
                        item,
                        step = i + 1,
                        done = item.key in ui.doneToday,
                        onStart = { onRoutine(item.action) },
                        onSkip = item.recommendation?.let { rec -> { viewModel.skip(rec) } },
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                    )
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
        val stage = path.stage
        if (stage != null) {
            item { SectionHeading("Your path", "One small lesson at a time") }
            item { StageCard(stage, path, onOpenLesson) }
            item {
                OutlinedButton(onClick = onOpenPath, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                    Text("See the whole path · ${path.lessonsDone} of ${path.lessonsTotal} done")
                }
            }
        }
        if (ui.tips.isNotEmpty()) {
            item {
                PastelCard(colors.pastel.peach, Modifier.fillMaxWidth()) {
                    Text("Tips for you", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    ui.tips.forEach { Text("• $it", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = 2.dp)) }
                }
            }
        }
        if (path.complete || (stage?.number ?: 0) >= 5) {
            item { SectionHeading("Your skills", null) }
            item { SkillBars(profile) }
        }
        ui.song?.let { song ->
            item { SectionHeading("Song to learn", "Picked for the chords you know") }
            item { SongCard(song) }
        }
        item {
            TextButton(onClick = onAllExercises) { Text("See all ${ui.exercises.size} exercises") }
        }
    }
}

@Composable
private fun SectionHeading(title: String, subtitle: String?) {
    Column(Modifier.padding(top = 6.dp).semantics(mergeDescendants = true) { heading() }) {
        Text(title, style = MaterialTheme.typography.titleLarge)
        subtitle?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

@Composable
private fun LevelCheckCard(onClick: () -> Unit) {
    PastelCard(LocalTunerColors.current.pastel.yellow, Modifier.fillMaxWidth()) {
        Text("Find your starting point", style = MaterialTheme.typography.titleLarge)
        Text("Seven quick questions so the app skips what you already know.", style = MaterialTheme.typography.bodyMedium, color = inkMuted())
        Spacer(Modifier.height(10.dp))
        InkButton("Take the level check", onClick, onPastel = true)
    }
}

/** Black pill on pastel blocks (Material's primary is ink in light mode but cream in dark mode). */
@Composable
fun InkButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, onPastel: Boolean = false) {
    // On pastel blocks the pill is always ink; on the page it follows the theme (ink in light, cream in dark).
    val ink = if (onPastel) LocalTunerColors.current.ink else MaterialTheme.colorScheme.primary
    val onInk = if (onPastel) Color.White else MaterialTheme.colorScheme.onPrimary
    Button(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        colors = ButtonDefaults.buttonColors(
            containerColor = ink,
            contentColor = onInk,
            disabledContainerColor = ink.copy(alpha = 0.18f),
            disabledContentColor = ink.copy(alpha = 0.45f),
        ),
    ) { Text(text, style = MaterialTheme.typography.titleMedium) }
}

/** Today at a glance: where you are (stage or level) and a ring for today's steps. */
/** Today at a glance: points ring toward the daily goal, the week, and a tap into the guided session. */
@Composable
private fun TodayHero(ui: CoachUi, profile: SkillProfile, path: PathProgress, onOpen: () -> Unit) {
    val colors = LocalTunerColors.current
    val today = ui.today ?: return
    val minutes = ui.routine.sumOf { it.minutes }
    val done = ui.routine.count { it.key in ui.doneToday }
    PastelCard(colors.pastel.lilac, Modifier.fillMaxWidth(), onClick = onOpen, onClickLabel = "Open today's session", padding = 20.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                val stage = path.stage
                Text(
                    if (stage != null) "Stage ${stage.number} · ${stage.title}" else "Level ${profile.level} · ${ExerciseText.level(profile.level)}",
                    style = MaterialTheme.typography.labelLarge,
                    color = inkMuted(),
                )
                Text("Today's practice", style = MaterialTheme.typography.headlineMedium)
                Text("About $minutes min · $done of ${ui.routine.size} steps", style = MaterialTheme.typography.bodyLarge)
                Text(
                    if (today.goalReached) "Daily goal reached 🎉" else "${today.goal - today.xp} XP to today's goal",
                    style = MaterialTheme.typography.bodySmall,
                    color = inkMuted(),
                )
            }
            Spacer(Modifier.width(12.dp))
            ProgressRing(today.fraction, size = 96.dp, track = Color.White.copy(alpha = 0.6f)) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("${today.xp}", style = MaterialTheme.typography.titleLarge, color = colors.ink)
                    Text("/ ${today.goal} XP", style = MaterialTheme.typography.labelSmall, color = colors.ink.copy(alpha = 0.7f))
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        WeekStrip(today.week, onPastel = true)
        Spacer(Modifier.height(14.dp))
        TileAction(if (done == 0) "Start today's session" else if (today.goalReached) "Open today's session" else "Continue today's session")
    }
}

@Composable
private fun RoutineTile(
    item: RoutineItem,
    step: Int,
    done: Boolean,
    onStart: () -> Unit,
    onSkip: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val (color, icon) = routineStyle(item.label)
    PastelCard(color, modifier.heightIn(min = 184.dp), onClick = onStart, onClickLabel = "Start ${item.title}", padding = 16.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(28.dp).clip(CircleShape).background(if (done) LocalTunerColors.current.ink else Color.White.copy(alpha = 0.6f)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    if (done) "✓" else "$step",
                    style = MaterialTheme.typography.labelLarge,
                    color = if (done) Color.White else LocalTunerColors.current.ink,
                )
            }
            Spacer(Modifier.weight(1f))
            TileIcon(icon)
        }
        Spacer(Modifier.height(10.dp))
        Text(item.label, style = MaterialTheme.typography.labelMedium, color = inkMuted())
        Text(item.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(2.dp))
        Text(item.why, style = MaterialTheme.typography.bodySmall, color = inkMuted(), maxLines = 3, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.weight(1f).heightIn(min = 8.dp))
        TileAction(
            when {
                done -> "Done today · again"
                item.action == RoutineAction.Tune -> "Tune · ${item.minutes} min"
                else -> "Start · ${item.minutes} min"
            },
        )
        if (onSkip != null) {
            Text(
                "Skip today",
                style = MaterialTheme.typography.labelMedium,
                color = inkMuted(),
                modifier = Modifier.padding(top = 6.dp).clip(RoundedCornerShape(50)).clickable(role = Role.Button, onClick = onSkip),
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
    PastelCard(LocalTunerColors.current.pastel.pink, modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.Top) {
            TileIcon(R.drawable.ic_song)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(song.title, style = MaterialTheme.typography.titleLarge)
                Text(song.artist, style = MaterialTheme.typography.bodyMedium, color = inkMuted())
                Spacer(Modifier.height(4.dp))
                Text("Chords: ${song.chords}" + if (song.capo > 0) " · capo ${song.capo}" else "", style = MaterialTheme.typography.bodyMedium)
                Text("${song.techniques} · ${ExerciseText.level(song.difficulty)}", style = MaterialTheme.typography.bodySmall, color = inkMuted())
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
                    BackButton(onBack)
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

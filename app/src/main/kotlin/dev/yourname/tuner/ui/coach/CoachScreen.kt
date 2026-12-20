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
import dev.yourname.tuner.coach.ExerciseSpec
import dev.yourname.tuner.coach.Reason
import dev.yourname.tuner.coach.Recommendation
import dev.yourname.tuner.coach.SkillCategory
import dev.yourname.tuner.coach.SkillProfile
import dev.yourname.tuner.coach.Song
import dev.yourname.tuner.theory.NoteName
import dev.yourname.tuner.ui.components.GradientBar
import dev.yourname.tuner.ui.components.Pill
import dev.yourname.tuner.ui.components.SectionTitle
import dev.yourname.tuner.ui.components.pct
import dev.yourname.tuner.ui.theme.GlassCard
import dev.yourname.tuner.ui.theme.LocalTunerColors
import dev.yourname.tuner.ui.theme.TunerColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CoachRoute(
    onStart: (Recommendation) -> Unit,
    onAllExercises: () -> Unit,
    viewModel: CoachViewModel = viewModel(factory = CoachViewModel.Factory),
) {
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = { Text("Coach") },
                actions = {
                    IconButton(onClick = onAllExercises) {
                        Icon(painterResource(R.drawable.ic_list), contentDescription = "All exercises")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
            )
        },
    ) { padding ->
        val profile = ui.profile
        if (ui.loading || profile == null) {
            Box(Modifier.padding(padding).fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            return@Scaffold
        }
        LazyColumn(
            Modifier.padding(padding).fillMaxSize(),
            contentPadding = PaddingValues(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item { ProfileHero(profile, Modifier.padding(horizontal = 16.dp)) }
            item { SkillBars(profile, Modifier.padding(horizontal = 16.dp)) }
            item { SectionTitle("Today's plan", Modifier.semantics { heading() }) }
            if (ui.tuning.strings != dev.yourname.tuner.dsp.Tunings.STANDARD.strings) {
                item {
                    Text(
                        "Chord drills are paused while you're in ${ui.tuning.name}.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 20.dp),
                    )
                }
            }
            items(ui.plan, key = { it.exercise.id }) { rec ->
                PlanCard(rec, onStart = { onStart(rec) }, onSkip = { viewModel.skip(rec) }, Modifier.padding(horizontal = 16.dp))
            }
            ui.song?.let { song ->
                item { SectionTitle("Song to learn") }
                item { SongCard(song, Modifier.padding(horizontal = 16.dp)) }
            }
            item {
                TextButton(onClick = onAllExercises, modifier = Modifier.padding(horizontal = 8.dp)) {
                    Text("Browse all ${ui.exercises.size} exercises")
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
                Text("Level ${profile.level}", style = MaterialTheme.typography.headlineLarge, color = Color.White)
                Spacer(Modifier.weight(1f))
                Icon(painterResource(R.drawable.ic_flame), contentDescription = null, tint = Color(0xFFFFC145))
                Spacer(Modifier.width(4.dp))
                Text(
                    "${profile.streakDays}-day streak",
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                )
            }
            Box(Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.25f))) {
                Box(Modifier.fillMaxWidth(profile.levelProgress.toFloat()).height(10.dp).clip(RoundedCornerShape(50)).background(Color.White))
            }
            Text(
                "${profile.totalSessions} sessions · ${profile.mastered} mastered",
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.85f),
            )
        }
    }
}

@Composable
private fun SkillBars(profile: SkillProfile, modifier: Modifier = Modifier) {
    GlassCard(modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SkillCategory.entries.forEach { cat ->
                val value = profile.categories[cat] ?: 0.0
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(cat.title, style = MaterialTheme.typography.labelLarge, modifier = Modifier.width(88.dp))
                    GradientBar(value.toFloat(), Modifier.weight(1f))
                    Text(pct(value), style = MaterialTheme.typography.labelMedium, modifier = Modifier.width(48.dp).padding(start = 8.dp))
                }
            }
        }
    }
}

fun TunerColors.forReason(reason: Reason): Color = when (reason) {
    Reason.WarmUp -> fifth
    Reason.Improve -> seventh
    Reason.Review -> third
    Reason.New -> root
    Reason.Chords -> inTune
}

/** "Key of A · 70 BPM" style subtitle for an exercise. */
fun exerciseSubtitle(exercise: Exercise, tempo: Int, root: NoteName?): String = when (val spec = exercise.spec) {
    is ExerciseSpec.Pattern -> "Key of ${root ?: spec.defaultRoot} · $tempo BPM"
    is ExerciseSpec.Spider -> "Frets ${spec.startFret}–${spec.startFret + 3} · $tempo BPM"
    is ExerciseSpec.ChordChanges -> "${spec.chordA} ↔ ${spec.chordB} · goal ${spec.targetPerMinute}/min"
    is ExerciseSpec.ProgressionPlay -> "Key of ${spec.key} · $tempo BPM"
}

@Composable
private fun PlanCard(rec: Recommendation, onStart: () -> Unit, onSkip: () -> Unit, modifier: Modifier = Modifier) {
    val colors = LocalTunerColors.current
    GlassCard(modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Pill(rec.reason.label, colors.forReason(rec.reason))
                Spacer(Modifier.width(8.dp))
                Text(rec.exercise.category.title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.weight(1f))
                Text("Lv ${rec.exercise.difficulty}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(rec.exercise.title, style = MaterialTheme.typography.titleLarge)
            Text(exerciseSubtitle(rec.exercise, rec.tempo, rec.root), style = MaterialTheme.typography.bodyMedium)
            Text(rec.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onStart) {
                    Icon(painterResource(R.drawable.ic_play), contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Start")
                }
                OutlinedButton(onClick = onSkip) { Text("Not now") }
            }
        }
    }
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
                Text("${song.techniques} · difficulty ${song.difficulty}/10", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(painterResource(R.drawable.ic_arrow_back), contentDescription = "Back") }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
            )
        },
    ) { padding ->
        LazyColumn(Modifier.padding(padding).fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SkillCategory.entries.forEach { cat ->
                item(key = cat.name) { Text(cat.title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(top = 8.dp)) }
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
                                if (row.unlocked) {
                                    val m = row.mastery
                                    if (m == null) {
                                        Text("New · Lv ${row.exercise.difficulty}", style = MaterialTheme.typography.bodySmall, color = colors.root)
                                    } else {
                                        GradientBar(m.toFloat(), height = 6)
                                        Text("${pct(m)} · ${row.tempo} BPM", style = MaterialTheme.typography.bodySmall)
                                    }
                                } else {
                                    Text(
                                        "Needs: " + row.needs.joinToString(),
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

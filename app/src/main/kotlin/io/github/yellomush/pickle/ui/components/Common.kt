package io.github.yellomush.pickle.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import io.github.yellomush.pickle.R
import io.github.yellomush.pickle.coach.CoachUpdate
import io.github.yellomush.pickle.theory.FretNote
import io.github.yellomush.pickle.theory.NoteName
import io.github.yellomush.pickle.theory.ScaleType
import io.github.yellomush.pickle.ui.theme.GlassCard
import io.github.yellomush.pickle.ui.theme.LocalTunerColors
import kotlin.math.roundToInt

enum class LabelMode(val title: String) { Fingers("Fingers"), Notes("Note names"), Intervals("Intervals") }

/** Dot label for a pattern note: its spelled name, its degree (R, ♭3, 5…) or its finger. */
fun patternLabel(mode: LabelMode, type: ScaleType?, root: NoteName?): (FretNote) -> String = { note ->
    when (mode) {
        LabelMode.Fingers -> if (note.fret == 0) "O" else note.finger.toString()
        LabelMode.Intervals -> note.degree?.let { if (it.semitones == 0) "R" else it.label } ?: ""
        LabelMode.Notes -> {
            val index = note.degree?.let { type?.degrees?.indexOf(it) } ?: -1
            if (type != null && root != null && index >= 0) type.spell(root)[index].toString()
            else NoteName.simplest(note.midi % 12).toString()
        }
    }
}

@Composable
fun LabelModeSelector(mode: LabelMode, onChange: (LabelMode) -> Unit, modifier: Modifier = Modifier) {
    SingleChoiceSegmentedButtonRow(modifier) {
        LabelMode.entries.forEachIndexed { i, m ->
            SegmentedButton(
                selected = m == mode,
                onClick = { onChange(m) },
                shape = SegmentedButtonDefaults.itemShape(i, LabelMode.entries.size),
            ) { Text(m.title) }
        }
    }
}

/** Horizontal row of 12 key chips. */
@Composable
fun KeySelector(selectedPc: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    // KEYS is ordered by pitch class, so the selected key is item selectedPc: start with it in view.
    val state = rememberLazyListState(initialFirstVisibleItemIndex = (selectedPc - 2).coerceAtLeast(0))
    LazyRow(modifier, state = state, horizontalArrangement = Arrangement.spacedBy(6.dp), contentPadding = PaddingValues(horizontal = 16.dp)) {
        items(NoteName.KEYS) { key ->
            FilterChip(selected = key.pitchClass == selectedPc, onClick = { onSelect(key.pitchClass) }, label = { Text(key.toString()) })
        }
    }
}

@Composable
fun <T> ChipRow(items: List<T>, selected: T, label: (T) -> String, onSelect: (T) -> Unit, modifier: Modifier = Modifier) {
    LazyRow(modifier, horizontalArrangement = Arrangement.spacedBy(6.dp), contentPadding = PaddingValues(horizontal = 16.dp)) {
        items(items) { item ->
            FilterChip(selected = item == selected, onClick = { onSelect(item) }, label = { Text(label(item)) })
        }
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(text, style = MaterialTheme.typography.titleMedium, modifier = modifier.padding(horizontal = 20.dp, vertical = 8.dp))
}

/** Small rounded label, e.g. "Warm-up": a soft tint of [color] behind the current text colour. */
@Composable
fun Pill(text: String, color: Color, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.labelMedium,
        modifier = modifier.clip(RoundedCornerShape(50)).background(color.copy(alpha = 0.28f)).padding(horizontal = 10.dp, vertical = 4.dp),
    )
}

@Composable
fun GradientBar(progress: Float, modifier: Modifier = Modifier, height: Int = 8) {
    Box(modifier.fillMaxWidth().height(height.dp).clip(RoundedCornerShape(50)).background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f))) {
        Box(
            Modifier.fillMaxWidth(progress.coerceIn(0f, 1f)).height(height.dp).clip(RoundedCornerShape(50))
                .background(MaterialTheme.colorScheme.primary),
        )
    }
}

@Composable
fun DegreeLegend(modifier: Modifier = Modifier) {
    val c = LocalTunerColors.current
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
        listOf("Root (home)" to c.root, "3rd" to c.third, "5th" to c.fifth, "7th" to c.seventh, "Other" to c.other).forEach { (name, color) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(10.dp).clip(CircleShape).background(color))
                Spacer(Modifier.width(4.dp))
                Text(name, style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

/** What the coach learned from a session: score, mastery change, tempo change, review date, unlocks. */
@Composable
fun CoachUpdateCard(update: CoachUpdate, modifier: Modifier = Modifier) {
    val colors = LocalTunerColors.current
    GlassCard(modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (update.xp.isNotEmpty()) XpLine(update)
            val score = (update.score * 100).roundToInt()
            Text(
                when {
                    update.score >= 0.9 -> "Excellent! $score %"
                    update.score >= 0.7 -> "Good job: $score %"
                    else -> "Keep at it: $score %"
                },
                style = MaterialTheme.typography.headlineMedium,
            )
            Text(
                "How well you know it: ${pct(update.masteryBefore)} → ${pct(update.masteryAfter)} (${ExerciseText.progress(update.masteryAfter)})",
                style = MaterialTheme.typography.titleMedium,
            )
            LinearProgressIndicator(progress = { update.masteryAfter.toFloat() }, modifier = Modifier.fillMaxWidth())
            val tempoText = when {
                update.tempoAfter > update.tempoBefore -> "Ready for faster: next time ${ExerciseText.speed(update.tempoAfter)}"
                update.tempoAfter < update.tempoBefore -> "Next time a bit slower: ${ExerciseText.speed(update.tempoAfter)}. Slow and clean beats fast and messy."
                else -> "Next time same speed: ${ExerciseText.speed(update.tempoAfter)}"
            }
            Text(tempoText, style = MaterialTheme.typography.bodyLarge)
            val days = update.nextReviewInDays
            Text(
                if (days < 1) "The coach will bring this back later today" else "The coach will bring this back in ${days.roundToInt()} day${if (days.roundToInt() == 1) "" else "s"}, before you forget it",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (update.unlocked.isNotEmpty()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(painterResource(R.drawable.ic_check), contentDescription = null, tint = colors.inTune)
                    Spacer(Modifier.width(6.dp))
                    Text("New exercise unlocked: " + update.unlocked.joinToString { it.title }, color = colors.inTune, style = MaterialTheme.typography.titleSmall)
                }
            }
        }
    }
}

fun pct(x: Double) = "${(x * 100).roundToInt()} %"

/** "+28 XP" pill with what earned it, and a note when this pushed today over the goal. */
@Composable
private fun XpLine(update: CoachUpdate) {
    val colors = LocalTunerColors.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.clip(RoundedCornerShape(50)).background(colors.pastel.yellow).padding(horizontal = 14.dp, vertical = 6.dp)) {
            Text("+${update.xp.sumOf { it.points }} XP", style = MaterialTheme.typography.titleMedium, color = colors.ink)
        }
        Spacer(Modifier.width(10.dp))
        Text(
            update.xp.filter { it.kind != io.github.yellomush.pickle.coach.XpKind.Practice }.groupBy { it.kind }.entries
                .joinToString(" · ") { (kind, list) -> "${kind.label} +${list.sumOf { it.points }}" },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    if (update.goalReachedNow) {
        Text("🎉 Daily goal reached! Your streak is safe for today.", style = MaterialTheme.typography.titleSmall, color = colors.inTune)
    }
}

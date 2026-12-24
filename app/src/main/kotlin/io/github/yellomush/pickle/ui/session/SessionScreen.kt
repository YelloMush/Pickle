package io.github.yellomush.pickle.ui.session

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.yellomush.pickle.coach.FeedCard
import io.github.yellomush.pickle.coach.Momentum
import io.github.yellomush.pickle.coach.RoutineAction
import io.github.yellomush.pickle.coach.XpEvent
import io.github.yellomush.pickle.ui.coach.InkButton
import io.github.yellomush.pickle.ui.coach.TodayProgress
import io.github.yellomush.pickle.ui.coach.WeekStrip
import io.github.yellomush.pickle.ui.coach.routineStyle
import io.github.yellomush.pickle.ui.components.BackButton
import io.github.yellomush.pickle.ui.components.FlowerBadge
import io.github.yellomush.pickle.ui.components.PastelCard
import io.github.yellomush.pickle.ui.components.ProgressRing
import io.github.yellomush.pickle.ui.components.TileIcon
import io.github.yellomush.pickle.ui.components.inkMuted
import io.github.yellomush.pickle.ui.theme.LocalTunerColors
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@Composable
fun SessionRoute(
    onBack: () -> Unit,
    onRun: (RoutineAction) -> Unit,
    onStartFeed: (FeedCard) -> Unit,
    onOpenSettings: () -> Unit,
    viewModel: SessionViewModel = viewModel(factory = SessionViewModel.Factory),
) {
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    val today = ui.today
    if (ui.loading || today == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }
    val colors = LocalTunerColors.current
    val bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    LazyColumn(
        Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp + bottom),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.padding(end = 8.dp)) { BackButton(onBack) }
                Text("Today's session", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f).semantics { heading() })
                if (today.streak > 0) Chip("🔥 ${today.streak}", colors.pastel.peach)
            }
        }
        item { GoalCard(today) }
        if (ui.recent.isNotEmpty()) item { RecentAward(ui.recent) }
        item { MomentRow(ui.momentMinute, ui.onTimeNow, onOpenSettings) }
        item {
            val done = ui.steps.count { it.done }
            Column(Modifier.padding(top = 6.dp).semantics(mergeDescendants = true) { heading() }) {
                Text("Your steps · $done of ${ui.steps.size} done", style = MaterialTheme.typography.titleLarge)
                Text(
                    "Go in order, like a lesson. You come back here after each one.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        itemsIndexed(ui.steps, key = { _, s -> "step_" + s.item.key }) { i, step ->
            if (i == ui.current) CurrentStep(step) { onRun(step.item.action) } else StepRow(step) { onRun(step.item.action) }
        }
        when {
            ui.capReached -> item { StopCard(onBack) }
            ui.feedOpen -> {
                item { if (today.goalReached) GoalReachedCard(today) else StepsDoneCard(today) }
                item {
                    Column(Modifier.padding(top = 6.dp).semantics(mergeDescendants = true) { heading() }) {
                        Text("Keep going", style = MaterialTheme.typography.titleLarge)
                        Text(
                            "Picked for what will help you most right now. Bonus practice stops at ${2 * today.goal} XP.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                ui.nextLesson?.let { lesson ->
                    item(key = "next_lesson") {
                        PastelCard(colors.pastel.pink, Modifier.fillMaxWidth(), onClick = { onRun(RoutineAction.OpenLesson(lesson)) }, onClickLabel = "Open ${lesson.title}") {
                            Text("Next lesson ready", style = MaterialTheme.typography.labelLarge, color = inkMuted())
                            Text(lesson.title, style = MaterialTheme.typography.titleMedium)
                            Text(lesson.summary, style = MaterialTheme.typography.bodySmall, color = inkMuted())
                        }
                    }
                }
                itemsIndexed(ui.feed, key = { _, c -> "feed_" + c.exercise.id }) { i, card ->
                    FeedItem(card, colors.pastel.cycle(i + 2)) { onStartFeed(card) }
                }
            }
            else -> item {
                Text(
                    "Finish the steps or reach your goal to unlock bonus practice.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun Chip(text: String, color: Color) {
    Box(Modifier.clip(CircleShape).background(color).padding(horizontal = 12.dp, vertical = 6.dp)) {
        Text(text, style = MaterialTheme.typography.labelLarge, color = LocalTunerColors.current.ink)
    }
}

/** Points ring toward the goal, the streak, freezes and the week. */
@Composable
private fun GoalCard(today: TodayProgress) {
    val colors = LocalTunerColors.current
    val progress by animateFloatAsState(today.fraction, spring(stiffness = Spring.StiffnessLow), label = "goal")
    PastelCard(colors.pastel.yellow, Modifier.fillMaxWidth(), padding = 20.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ProgressRing(progress, size = 112.dp, stroke = 12.dp, track = Color.White.copy(alpha = 0.6f)) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("${today.xp}", style = MaterialTheme.typography.headlineMedium, color = colors.ink)
                    Text("/ ${today.goal} XP", style = MaterialTheme.typography.labelSmall, color = colors.ink.copy(alpha = 0.7f))
                }
            }
            Spacer(Modifier.width(16.dp))
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Daily goal", style = MaterialTheme.typography.labelLarge, color = inkMuted())
                Text(
                    if (today.goalReached) "Reached! 🎉" else "${today.goal - today.xp} XP to go",
                    style = MaterialTheme.typography.headlineSmall,
                )
                Text(
                    when (today.streak) {
                        0 -> "Reach it to start a streak"
                        1 -> "🔥 1-day streak"
                        else -> "🔥 ${today.streak}-day streak"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                )
                if (today.freezes > 0) {
                    Text(
                        "❄ ${today.freezes} streak freeze${if (today.freezes > 1) "s" else ""} saved",
                        style = MaterialTheme.typography.bodySmall,
                        color = inkMuted(),
                    )
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        WeekStrip(today.week, onPastel = true)
    }
}

/** "+28 XP" right after an exercise, with what earned it. */
@Composable
private fun RecentAward(events: List<XpEvent>) {
    val colors = LocalTunerColors.current
    PastelCard(colors.pastel.mint, Modifier.fillMaxWidth()) {
        Text("+${events.sumOf { it.points }} XP", style = MaterialTheme.typography.headlineSmall)
        Text(
            events.groupBy { it.kind }.entries.joinToString(" · ") { (kind, list) -> "${kind.label} +${list.sumOf { it.points }}" },
            style = MaterialTheme.typography.bodyMedium,
            color = inkMuted(),
        )
    }
}

@Composable
private fun MomentRow(moment: Int?, onTimeNow: Boolean, onOpenSettings: () -> Unit) {
    if (moment == null) {
        TextButton(onClick = onOpenSettings) { Text("⚡ Get a daily guitar moment reminder", color = MaterialTheme.colorScheme.onSurface) }
        return
    }
    val time = LocalTime.of(moment / 60, moment % 60).format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT))
    val colors = LocalTunerColors.current
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(colors.glass).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("⚡", style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.width(10.dp))
        Column {
            Text(
                if (onTimeNow) "You're on time! +${Momentum.ON_TIME_BONUS} XP" else "Today's guitar moment: $time",
                style = MaterialTheme.typography.titleSmall,
            )
            Text(
                "A different time every day. Show up within ${Momentum.ON_TIME_MINUTES} min for a bonus.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** The step to do now: big, coloured, with one obvious button. */
@Composable
private fun CurrentStep(step: SessionStep, onStart: () -> Unit) {
    val colors = LocalTunerColors.current
    val (color, icon) = routineStyle(step.item.label)
    PastelCard(color, Modifier.fillMaxWidth(), padding = 20.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(32.dp).clip(CircleShape).background(colors.ink), contentAlignment = Alignment.Center) {
                Text("${step.number}", style = MaterialTheme.typography.labelLarge, color = Color.White)
            }
            Spacer(Modifier.width(10.dp))
            Text("Up next · ${step.item.label}", style = MaterialTheme.typography.labelLarge, color = inkMuted(), modifier = Modifier.weight(1f))
            TileIcon(icon)
        }
        Spacer(Modifier.height(10.dp))
        Text(step.item.title, style = MaterialTheme.typography.headlineSmall)
        Text(step.item.why, style = MaterialTheme.typography.bodyMedium, color = inkMuted())
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("+~${step.estimate} XP · ${step.item.minutes} min", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            InkButton(
                when (step.item.action) {
                    RoutineAction.Tune -> "Tune up"
                    is RoutineAction.OpenLesson -> "Open lesson"
                    is RoutineAction.Start -> "Start"
                },
                onStart,
                Modifier.height(48.dp),
                onPastel = true,
            )
        }
    }
}

/** A done or later step: one compact row, still tappable (do it again, or out of order). */
@Composable
private fun StepRow(step: SessionStep, onOpen: () -> Unit) {
    val colors = LocalTunerColors.current
    val onSurface = MaterialTheme.colorScheme.onSurface
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(colors.glass)
            .clickable(role = Role.Button, onClickLabel = if (step.done) "Do ${step.item.title} again" else "Start ${step.item.title}", onClick = onOpen)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(28.dp).clip(CircleShape).background(if (step.done) onSurface else onSurface.copy(alpha = 0.08f)),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                if (step.done) "✓" else "${step.number}",
                style = MaterialTheme.typography.labelLarge,
                color = if (step.done) MaterialTheme.colorScheme.surface else onSurface,
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(step.item.label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                step.item.title,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = if (step.done) onSurface.copy(alpha = 0.6f) else onSurface,
            )
        }
        Text(
            if (step.done) "+${step.earned} XP" else "+~${step.estimate}",
            style = MaterialTheme.typography.labelLarge,
            color = if (step.done) colors.inTune else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun GoalReachedCard(today: TodayProgress) {
    val colors = LocalTunerColors.current
    // Pops in once when the card first appears.
    val pop = remember { Animatable(0.5f) }
    LaunchedEffect(Unit) { pop.animateTo(1f, spring(dampingRatio = Spring.DampingRatioHighBouncy, stiffness = Spring.StiffnessLow)) }
    PastelCard(colors.pastel.sage, Modifier.fillMaxWidth(), padding = 20.dp) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            FlowerBadge("🎉", Color.White.copy(alpha = 0.75f), Modifier.scale(pop.value), size = 72.dp, points = 12)
            Text("Daily goal reached", style = MaterialTheme.typography.headlineSmall)
            Text(
                if (today.streak > 1) "That's ${today.streak} days in a row. Anything more today is bonus." else "Day one of your streak. Anything more today is bonus.",
                style = MaterialTheme.typography.bodyMedium,
                color = inkMuted(),
            )
        }
    }
}

@Composable
private fun StepsDoneCard(today: TodayProgress) {
    PastelCard(LocalTunerColors.current.pastel.sky, Modifier.fillMaxWidth()) {
        Text("All steps done ✓", style = MaterialTheme.typography.titleLarge)
        Text(
            "${today.goal - today.xp} XP to your goal. Cleaner, faster playing earns more: pick one below.",
            style = MaterialTheme.typography.bodyMedium,
            color = inkMuted(),
        )
    }
}

/** Natural stopping point at twice the goal: practice sticks better spread over days. */
@Composable
private fun StopCard(onDone: () -> Unit) {
    PastelCard(LocalTunerColors.current.pastel.sage, Modifier.fillMaxWidth(), padding = 20.dp) {
        Text("That's a great session 🙌", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(4.dp))
        Text(
            "You've earned twice your daily goal. Skills settle in while you rest, so short sessions on many days beat one long one. See you tomorrow!",
            style = MaterialTheme.typography.bodyMedium,
            color = inkMuted(),
        )
        Spacer(Modifier.height(12.dp))
        InkButton("Done for today", onDone, Modifier.fillMaxWidth().height(48.dp), onPastel = true)
    }
}

@Composable
private fun FeedItem(card: FeedCard, color: Color, onStart: () -> Unit) {
    PastelCard(color, Modifier.fillMaxWidth(), onClick = onStart, onClickLabel = "Start ${card.exercise.title}") {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(card.tag, style = MaterialTheme.typography.labelLarge, color = inkMuted())
                Text(card.exercise.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(card.why, style = MaterialTheme.typography.bodySmall, color = inkMuted())
            }
            Spacer(Modifier.width(12.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text("+~${card.xp}", style = MaterialTheme.typography.titleMedium)
                Text("XP", style = MaterialTheme.typography.labelSmall, color = inkMuted())
            }
        }
    }
}

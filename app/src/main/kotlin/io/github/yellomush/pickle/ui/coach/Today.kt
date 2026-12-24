package io.github.yellomush.pickle.ui.coach

import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.yellomush.pickle.R
import io.github.yellomush.pickle.coach.CoachState
import io.github.yellomush.pickle.coach.DayMark
import io.github.yellomush.pickle.coach.DayStatus
import io.github.yellomush.pickle.coach.Momentum
import io.github.yellomush.pickle.coach.PracticeTime
import io.github.yellomush.pickle.coach.RoutineAction
import io.github.yellomush.pickle.coach.RoutineItem
import io.github.yellomush.pickle.coach.XpKind
import io.github.yellomush.pickle.ui.theme.LocalTunerColors
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.TextStyle

/** Today's points, goal and streak, plus which routine steps are done: shared by Practice and the session. */
data class TodayProgress(
    val goal: Int,
    val xp: Int,
    val streak: Int,
    val freezes: Int,
    val week: List<DayStatus>,
    /** [RoutineItem.key]s practised today. */
    val doneKeys: Set<String>,
    /** Points earned today per [RoutineItem.key]. */
    val earned: Map<String, Int>,
) {
    val goalReached: Boolean get() = xp >= goal
    val fraction: Float get() = (xp.toFloat() / goal.coerceAtLeast(1)).coerceIn(0f, 1f)

    companion object {
        fun of(state: CoachState, routine: List<RoutineItem>, time: PracticeTime): TodayProgress {
            val s = Momentum.rollover(state, time.epochDay) // show the streak as it will be after a freeze
            val today = s.xpLog.filter { it.day == time.epochDay }
            val earned = today.filter { it.kind != XpKind.Unlock && it.kind != XpKind.OnTime }
                .groupBy { it.ref }.mapValues { (_, e) -> e.sumOf { it.points } }
            fun isToday(ms: Long?) = ms != null &&
                Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).toLocalDate().toEpochDay() == time.epochDay
            val done = routine.filter { item ->
                item.key in earned || when (val a = item.action) {
                    RoutineAction.Tune -> false
                    is RoutineAction.OpenLesson -> isToday(s.lessonsDone[a.lesson.id]) ||
                        a.lesson.exerciseId?.let { id -> s.skills[id]?.takeIf { it.sessions > 0 }?.lastPracticedMs }.let(::isToday)
                    is RoutineAction.Start -> s.skills[a.exercise.id]?.takeIf { it.sessions > 0 }?.lastPracticedMs.let(::isToday)
                }
            }.map { it.key }.toSet()
            return TodayProgress(
                goal = Momentum.goal(s),
                xp = Momentum.xpOn(s, time.epochDay),
                streak = Momentum.streak(s, time.epochDay),
                freezes = s.freezes,
                week = Momentum.week(s, time.epochDay),
                doneKeys = done,
                earned = earned,
            )
        }
    }
}

/** Points a routine step usually earns, shown before you start it. */
fun RoutineItem.estimateXp(): Int = when (val a = action) {
    RoutineAction.Tune -> Momentum.TUNE_XP
    is RoutineAction.OpenLesson -> a.lesson.exercise?.let(Momentum::estimate) ?: Momentum.LESSON_XP
    is RoutineAction.Start -> Momentum.estimate(a.exercise)
}

/** Colour block and icon per kind of step, the same everywhere. */
@Composable
fun routineStyle(label: String): Pair<Color, Int> {
    val p = LocalTunerColors.current.pastel
    return when (label) {
        "Warm up" -> p.yellow to R.drawable.ic_tab_tune
        "New today" -> p.pink to R.drawable.ic_book
        "Chord switching", "Chords" -> p.mint to R.drawable.ic_swap
        "Strumming" -> p.peach to R.drawable.ic_rhythm
        "Play along" -> p.sky to R.drawable.ic_song
        "Review", "Refresh" -> p.coral to R.drawable.ic_refresh
        "Riff skills", "Finger warm-up" -> p.sage to R.drawable.ic_tab_explore
        else -> p.lilac to R.drawable.ic_play
    }
}

/**
 * Last seven days as small circles: goal reached = filled ✓, freeze = ❄, some practice = ring,
 * nothing = faint. Today has a ring around it. [onPastel]: drawn on a pastel block (ink colours).
 */
@Composable
fun WeekStrip(week: List<DayStatus>, modifier: Modifier = Modifier, onPastel: Boolean = false) {
    val c = LocalTunerColors.current
    val fg = if (onPastel) c.ink else MaterialTheme.colorScheme.onSurface
    val onFg = if (onPastel) Color.White else MaterialTheme.colorScheme.surface
    val locale = LocalConfiguration.current.locales[0]
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        week.forEach { d ->
            val date = LocalDate.ofEpochDay(d.day)
            val name = date.dayOfWeek.getDisplayName(TextStyle.SHORT, locale)
            val state = when (d.mark) {
                DayMark.Goal -> "goal reached"
                DayMark.Frozen -> "kept by a streak freeze"
                DayMark.Some -> "${d.xp} XP"
                DayMark.None -> "no practice"
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.semantics(mergeDescendants = true) { contentDescription = "$name: $state" },
            ) {
                Text(
                    name.take(if (date.dayOfWeek == DayOfWeek.THURSDAY || date.dayOfWeek == DayOfWeek.SATURDAY || date.dayOfWeek == DayOfWeek.SUNDAY) 2 else 1),
                    style = MaterialTheme.typography.labelSmall,
                    color = fg.copy(alpha = if (d.isToday) 1f else 0.6f),
                )
                val ring = if (d.isToday) Modifier.border(2.dp, fg, CircleShape) else Modifier
                Box(
                    Modifier.size(32.dp).then(ring).clip(CircleShape).background(
                        when (d.mark) {
                            DayMark.Goal -> fg
                            DayMark.Frozen -> c.pastel.sky
                            DayMark.Some -> fg.copy(alpha = 0.18f)
                            DayMark.None -> fg.copy(alpha = if (onPastel) 0.08f else 0.06f)
                        },
                    ),
                    contentAlignment = Alignment.Center,
                ) {
                    when (d.mark) {
                        DayMark.Goal -> Text("✓", color = onFg, style = MaterialTheme.typography.labelLarge)
                        DayMark.Frozen -> Text("❄", color = c.ink, style = MaterialTheme.typography.labelMedium)
                        else -> Text("${date.dayOfMonth}", color = fg.copy(alpha = 0.7f), style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}

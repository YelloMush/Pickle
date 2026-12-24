package io.github.yellomush.pickle.coach

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class MomentumTest {
    private val coach = Coach()
    private val day0 = 20_000L
    private fun time(day: Long, minute: Int = 18 * 60) =
        PracticeTime((day0 + day) * 86_400_000L + minute * 60_000L, day0 + day, minute)
    private fun ex(id: String) = ExerciseCatalog.byId(id)!!
    private fun listened(score: Double) = SessionOutcome.Listened(
        PracticeResult(20, (20 * score).toInt(), 20 - (20 * score).toInt(), 0, true, null, 1.0, 3.0),
    )
    private val learner15 = CoachState(learner = LearnerProfile(minutesPerDay = 15))

    private fun practise(state: CoachState, id: String, outcome: SessionOutcome, t: PracticeTime): Award {
        val update = coach.record(state, ex(id), outcome, t)
        return Momentum.awardPractice(state, update, outcome, t)
    }

    /** Gives [state] exactly the daily goal on [day] with one big tune-like award per call. */
    private fun reachGoal(state: CoachState, day: Long): CoachState {
        val goal = Momentum.goal(state)
        val t = time(day)
        val ev = XpEvent(t.nowMs, t.epochDay, goal, XpKind.Practice, "x$day")
        // Use the public path: a lesson award, then top up through the log so the goal logic runs.
        val before = state.copy(xpLog = state.xpLog + ev.copy(points = goal - Momentum.LESSON_XP))
        return Momentum.awardLesson(before, "lesson_$day", t).state
    }

    @Test
    fun `practice points follow 10 min (half + half q) and repeats halve`() {
        val spider = ex("spider_1234_f5") // 3 minutes
        val first = practise(learner15, spider.id, listened(1.0), time(0))
        val base = first.events.first { it.kind == XpKind.Practice }.points
        assertEquals(30, base) // 10 · 3 · (0.5 + 0.5 · 1)
        val second = practise(first.state, spider.id, listened(1.0), time(0, 18 * 60 + 5))
        assertEquals(15, second.events.first { it.kind == XpKind.Practice }.points)
    }

    @Test
    fun `self rating cannot earn the top score or bonuses`() {
        val strum = ExerciseCatalog.byId("strum_downs")!!
        val update = coach.record(learner15, strum, SessionOutcome.SelfRated(Rating.Clean), time(0))
        val award = Momentum.awardPractice(learner15, update, SessionOutcome.SelfRated(Rating.Clean), time(0))
        val pts = award.events.first { it.kind == XpKind.Practice }.points
        assertEquals(Momentum.minutes(strum) * 10 * 0.85, pts.toDouble(), 0.5) // q capped at 0.7
        assertTrue(award.events.none { it.kind == XpKind.PersonalBest || it.kind == XpKind.TempoUp })
    }

    @Test
    fun `personal best bonus only beats a previous session`() {
        val id = "spider_1234_f5"
        val a = practise(learner15, id, listened(0.6), time(0))
        assertTrue(a.events.none { it.kind == XpKind.PersonalBest }) // first ever: nothing to beat
        val b = practise(a.state, id, listened(0.9), time(1))
        assertTrue(b.events.any { it.kind == XpKind.PersonalBest && it.points == Momentum.PB_BONUS })
        val c = practise(b.state, id, listened(0.8), time(2))
        assertTrue(c.events.none { it.kind == XpKind.PersonalBest })
    }

    @Test
    fun `goal is 8 xp per planned minute and crossing it is reported once`() {
        assertEquals(120, Momentum.goal(learner15))
        val s = learner15.copy(xpLog = listOf(XpEvent(0, day0, 115, XpKind.Practice, "a")))
        val award = Momentum.awardLesson(s, "lesson", time(0))
        assertTrue(award.goalReachedNow)
        assertTrue(day0 in award.state.goalDays)
        assertFalse(Momentum.awardTune(award.state, time(0)).goalReachedNow)
    }

    @Test
    fun `tune and lesson awards are not repeatable`() {
        val t = Momentum.awardTune(learner15, time(0))
        assertEquals(Momentum.TUNE_XP, t.events.single().points)
        assertTrue(Momentum.awardTune(t.state, time(0, 20 * 60)).events.isEmpty())
        assertEquals(1, Momentum.awardTune(t.state, time(1)).events.size) // next day again
        val l = Momentum.awardLesson(learner15, "basics_parts", time(0))
        assertTrue(Momentum.awardLesson(l.state, "basics_parts", time(3)).events.isEmpty())
    }

    @Test
    fun `streak counts goal days and survives an unfinished today`() {
        var s = learner15
        for (d in 0L..2L) s = reachGoal(s, d)
        assertEquals(3, Momentum.streak(s, day0 + 2))
        assertEquals(3, Momentum.streak(s, day0 + 3)) // today not done yet
        assertEquals(0, Momentum.streak(s, day0 + 5)) // two days missed, no freezes
    }

    @Test
    fun `a 7-day run earns a freeze that covers one missed day`() {
        var s = learner15
        for (d in 0L..6L) s = reachGoal(s, d)
        assertEquals(1, s.freezes)
        // Day 7 missed; on day 8 the freeze is spent and the streak continues.
        val rolled = Momentum.rollover(s, day0 + 8)
        assertEquals(0, rolled.freezes)
        assertTrue(day0 + 7 in rolled.frozenDays)
        assertEquals(8, Momentum.streak(rolled, day0 + 8))
        assertEquals(rolled, Momentum.rollover(rolled, day0 + 8)) // idempotent
    }

    @Test
    fun `not enough freezes leaves them in reserve`() {
        var s = learner15
        for (d in 0L..6L) s = reachGoal(s, d)
        val rolled = Momentum.rollover(s, day0 + 10) // 3 days missed, 1 freeze
        assertEquals(1, rolled.freezes)
        assertEquals(0, Momentum.streak(rolled, day0 + 10))
    }

    @Test
    fun `freezes are capped`() {
        var s = learner15
        for (d in 0L..27L) s = reachGoal(s, d)
        assertEquals(Momentum.MAX_FREEZES, s.freezes)
    }

    @Test
    fun `week shows the last seven days ending today`() {
        val s = reachGoal(learner15, 5).copy(xpLog = reachGoal(learner15, 5).xpLog + XpEvent(0, day0 + 6, 20, XpKind.Tune, "tune"))
        val week = Momentum.week(s, day0 + 6)
        assertEquals(7, week.size)
        assertEquals(DayMark.Goal, week[5].mark)
        assertEquals(DayMark.Some, week[6].mark)
        assertTrue(week[6].isToday)
        assertEquals(DayMark.None, week[0].mark)
    }

    @Test
    fun `guitar moment stays in the window, is fixed per day and moves between days`() {
        val w = ReminderWindow(18 * 60, 21 * 60)
        val minutes = (0L..60L).map { Momentum.momentMinute(day0 + it, w) }
        assertTrue(minutes.all { it in w.startMinute until w.endMinute })
        assertEquals(Momentum.momentMinute(day0, w), Momentum.momentMinute(day0, w))
        assertTrue(minutes.toSet().size > 30) // spread out, not the same time every day
        assertNotEquals(minutes[0], minutes[1])
    }

    @Test
    fun `check-in within ten minutes of the moment earns the on-time bonus once`() {
        val w = ReminderWindow(18 * 60, 21 * 60)
        val m = Momentum.momentMinute(day0, w)
        val onTime = Momentum.checkIn(learner15, time(0, m + 4), w)
        assertEquals(Momentum.ON_TIME_BONUS, onTime.events.single().points)
        assertTrue(Momentum.checkIn(onTime.state, time(0, m + 6), w).events.isEmpty())
        assertTrue(Momentum.checkIn(learner15, time(0, m + 30), w).events.isEmpty())
        assertTrue(Momentum.checkIn(learner15, time(0, m + 4), null).events.isEmpty())
    }

    @Test
    fun `feed favours due reviews and near-mastery over finished work`() {
        val t = time(30)
        val due = SkillRecord("spider_1234_f5", mastery = 0.9, tempo = 60, stabilityDays = 1.0, lastPracticedMs = time(0).nowMs, sessions = 5)
        val mastered = SkillRecord("minpent_1", mastery = 0.95, tempo = 80, stabilityDays = 90.0, lastPracticedMs = time(29).nowMs, sessions = 9)
        val s = learner15.copy(skills = mapOf(due.exerciseId to due, mastered.exerciseId to mastered))
        val feed = Feed.build(s, t, coach, standardTuning = true, limit = 5)
        assertTrue(feed.isNotEmpty())
        val ids = feed.map { it.exercise.id }
        if ("minpent_1" in ids) assertTrue(ids.indexOf("spider_1234_f5") < ids.indexOf("minpent_1"))
        assertTrue(feed.any { it.exercise.id == "spider_1234_f5" && (it.tag == "Refresh" || it.explore) })
        assertEquals(ids.size, ids.toSet().size)
    }

    @Test
    fun `feed explores about one slot in ten and stops at twice the goal`() {
        val s = learner15
        val slots = (0L until 400L).flatMap { d -> Feed.build(s, time(d), coach, standardTuning = true, limit = 3) }
        val rate = slots.count { it.explore }.toDouble() / slots.size
        assertTrue(rate in 0.03..0.2, "explore rate $rate")
        val capped = s.copy(xpLog = listOf(XpEvent(0, day0, 2 * Momentum.goal(s), XpKind.Practice, "a")))
        assertTrue(Feed.build(capped, time(0), coach, standardTuning = true).isEmpty())
        assertTrue(Feed.capReached(capped, day0))
    }

    @Test
    fun `feed respects non-standard tunings and exclusions`() {
        val feed = Feed.build(learner15, time(0), coach, standardTuning = false, limit = 10)
        assertTrue(feed.none { it.exercise.category == SkillCategory.Chords || it.exercise.spec is ExerciseSpec.ChordCheck })
        val first = Feed.build(learner15, time(0), coach, standardTuning = true, limit = 1).single().exercise.id
        val next = Feed.build(learner15, time(0), coach, standardTuning = true, exclude = setOf(first), limit = 3)
        assertTrue(next.none { it.exercise.id == first })
    }

    @Test
    fun `today's new lesson stays in the routine after it is done`() {
        val t = time(0)
        val first = LearningPath.progress(learner15).next!!
        val before = DailyRoutine.build(learner15, t, coach, standardTuning = true)
        assertTrue(before.any { it.label == "New today" && it.title == first.title })
        val done = Momentum.awardLesson(learner15.copy(lessonsDone = mapOf(first.id to t.nowMs)), first.id, t).state
        val after = DailyRoutine.build(done, t, coach, standardTuning = true)
        assertTrue(after.any { it.label == "New today" && it.title == first.title })
        // Next day the next lesson takes its place.
        val tomorrow = DailyRoutine.build(done, time(1), coach, standardTuning = true)
        assertTrue(tomorrow.none { it.label == "New today" && it.title == first.title })
    }
}

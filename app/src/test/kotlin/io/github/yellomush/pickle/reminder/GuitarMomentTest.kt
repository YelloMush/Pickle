package io.github.yellomush.pickle.reminder

import io.github.yellomush.pickle.coach.Momentum
import io.github.yellomush.pickle.coach.ReminderWindow
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

class GuitarMomentTest {
    private val zone = ZoneId.of("Europe/Berlin")
    private val window = ReminderWindow(18 * 60, 21 * 60)
    private val day = LocalDate.of(2026, 12, 23)

    private fun at(hour: Int, minute: Int = 0) = ZonedDateTime.of(day.atTime(hour, minute), zone).toInstant().toEpochMilli()
    private fun local(ms: Long) = java.time.Instant.ofEpochMilli(ms).atZone(zone)

    @Test
    fun `before the window it books today's moment`() {
        val next = local(GuitarMoment.nextTriggerMs(at(9), zone, window))
        assertEquals(day, next.toLocalDate())
        assertEquals(Momentum.momentMinute(day.toEpochDay(), window), next.hour * 60 + next.minute)
    }

    @Test
    fun `after today's moment it books tomorrow's`() {
        val next = local(GuitarMoment.nextTriggerMs(at(22), zone, window))
        val tomorrow = day.plusDays(1)
        assertEquals(tomorrow, next.toLocalDate())
        assertEquals(Momentum.momentMinute(tomorrow.toEpochDay(), window), next.hour * 60 + next.minute)
    }

    @Test
    fun `always strictly in the future and inside the window`() {
        for (h in 0..23) {
            val now = at(h, 17)
            val next = GuitarMoment.nextTriggerMs(now, zone, window)
            assertTrue(next > now)
            val m = local(next).let { it.hour * 60 + it.minute }
            assertTrue(m in window.startMinute until window.endMinute)
        }
    }
}

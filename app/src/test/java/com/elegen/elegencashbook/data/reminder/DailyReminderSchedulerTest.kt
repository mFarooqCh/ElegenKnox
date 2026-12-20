package com.elegen.elegencashbook.data.reminder

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZonedDateTime

class DailyReminderSchedulerTest {

    private val zone = ZoneId.of("Asia/Karachi")
    private fun at(y: Int, mo: Int, d: Int, h: Int, mi: Int): ZonedDateTime =
        LocalDateTime.of(y, mo, d, h, mi).atZone(zone)
    private val tenPm = 22 * 60

    @Test
    fun `before the time - fires later today`() {
        assertEquals(at(2026, 12, 20, 22, 0).toInstant().toEpochMilli(),
            DailyReminderScheduler.nextTriggerAt(at(2026, 12, 20, 9, 0), tenPm))
    }

    @Test
    fun `at or after the time - fires tomorrow`() {
        assertEquals(at(2026, 12, 21, 22, 0).toInstant().toEpochMilli(),
            DailyReminderScheduler.nextTriggerAt(at(2026, 12, 20, 22, 0), tenPm))
        assertEquals(at(2026, 12, 21, 22, 0).toInstant().toEpochMilli(),
            DailyReminderScheduler.nextTriggerAt(at(2026, 12, 20, 22, 5), tenPm))
    }

    @Test
    fun `keeps local wall-clock time across a DST change`() {
        val ny = ZoneId.of("America/New_York")
        val beforeSwitch = LocalDateTime.of(2026, 3, 7, 23, 0).atZone(ny)
        assertEquals(LocalDateTime.of(2026, 3, 8, 22, 0).atZone(ny).toInstant().toEpochMilli(),
            DailyReminderScheduler.nextTriggerAt(beforeSwitch, tenPm))
    }
}

package com.joinqueue.notifier

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZonedDateTime

class ScheduleClockTest {
    private val zone: ZoneId = ZoneId.of("America/New_York")

    private fun epoch(year: Int, month: Int, day: Int, hour: Int, minute: Int, second: Int = 0): Long =
        ZonedDateTime.of(LocalDateTime.of(year, month, day, hour, minute, second), zone)
            .toInstant()
            .toEpochMilli()

    @Test
    fun nextTrigger_sameDayWhenStillAhead() {
        val now = epoch(2027, 1, 1, 4, 30)
        val next = ScheduleClock.nextTriggerEpochMs(5, 0, now, zone)
        assertEquals(epoch(2027, 1, 1, 5, 0), next)
    }

    @Test
    fun nextTrigger_rollsToTomorrowWhenPastTodaysTime() {
        val now = epoch(2027, 1, 1, 5, 0, 1)
        val next = ScheduleClock.nextTriggerEpochMs(5, 0, now, zone)
        assertEquals(epoch(2027, 1, 2, 5, 0), next)
    }

    @Test
    fun nextTrigger_atExactTime_rollsToTomorrow() {
        // "not strictly after now" → tomorrow
        val now = epoch(2027, 1, 1, 5, 0, 0)
        val next = ScheduleClock.nextTriggerEpochMs(5, 0, now, zone)
        assertEquals(epoch(2027, 1, 2, 5, 0), next)
    }

    @Test
    fun nextTrigger_afternoonSchedule() {
        val now = epoch(2027, 6, 15, 9, 0)
        val next = ScheduleClock.nextTriggerEpochMs(17, 30, now, zone)
        assertEquals(epoch(2027, 6, 15, 17, 30), next)
    }

    @Test
    fun nextTrigger_crossesMonthBoundary() {
        val now = epoch(2027, 1, 31, 6, 0)
        val next = ScheduleClock.nextTriggerEpochMs(5, 0, now, zone)
        assertEquals(epoch(2027, 2, 1, 5, 0), next)
    }

    @Test
    fun formatHm_zeroPads() {
        assertEquals("05:00", ScheduleClock.formatHm(5, 0))
        assertEquals("17:05", ScheduleClock.formatHm(17, 5))
    }

    @Test
    fun formatLocal_includesDateAndTime() {
        val ms = epoch(2027, 1, 1, 5, 0)
        val text = ScheduleClock.formatLocal(ms, zone)
        assertTrue(text.contains("2027-01-01"))
        assertTrue(text.contains("05:00"))
    }
}

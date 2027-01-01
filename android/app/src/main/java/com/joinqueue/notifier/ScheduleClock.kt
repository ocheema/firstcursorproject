package com.joinqueue.notifier

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * Pure next-trigger calculation for the daily auto-start alarm (local time).
 */
object ScheduleClock {
    const val DEFAULT_HOUR = 5
    const val DEFAULT_MINUTE = 0

    /**
     * Next trigger at [hour]:[minute] in [zone] at or after [nowEpochMs].
     * If that clock time today is not strictly after now, returns tomorrow.
     */
    fun nextTriggerEpochMs(
        hour: Int,
        minute: Int,
        nowEpochMs: Long,
        zone: ZoneId = ZoneId.systemDefault()
    ): Long {
        require(hour in 0..23) { "hour out of range: $hour" }
        require(minute in 0..59) { "minute out of range: $minute" }

        val now = Instant.ofEpochMilli(nowEpochMs).atZone(zone)
        val targetTime = LocalTime.of(hour, minute)
        var next = ZonedDateTime.of(LocalDate.from(now), targetTime, zone)
        if (!next.isAfter(now)) {
            next = next.plusDays(1)
        }
        return next.toInstant().toEpochMilli()
    }

    fun formatLocal(epochMs: Long, zone: ZoneId = ZoneId.systemDefault()): String {
        val zdt = Instant.ofEpochMilli(epochMs).atZone(zone)
        return "%04d-%02d-%02d %02d:%02d".format(
            zdt.year,
            zdt.monthValue,
            zdt.dayOfMonth,
            zdt.hour,
            zdt.minute
        )
    }

    fun formatHm(hour: Int, minute: Int): String =
        "%02d:%02d".format(hour, minute)
}

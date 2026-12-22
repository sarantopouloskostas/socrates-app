package com.socrates.focus.domain

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.temporal.TemporalAdjusters

/** Pure calculation for scheduling the Sunday evening weekly recap notification. */
object SundayRecapSchedule {
    private val targetTime = LocalTime.of(19, 0)

    fun nextSundayMillis(nowMillis: Long, zone: ZoneId = ZoneId.systemDefault()): Long {
        val now = Instant.ofEpochMilli(nowMillis).atZone(zone)
        var next = now.with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY))
            .with(targetTime)
            .withSecond(0)
            .withNano(0)
        if (!next.isAfter(now)) {
            next = next.plusWeeks(1)
        }
        return next.toInstant().toEpochMilli()
    }

    fun delayMillis(nowMillis: Long, zone: ZoneId = ZoneId.systemDefault()): Long =
        (nextSundayMillis(nowMillis, zone) - nowMillis).coerceAtLeast(60_000L)
}

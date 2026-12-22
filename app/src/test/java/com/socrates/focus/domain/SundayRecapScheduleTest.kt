package com.socrates.focus.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime

class SundayRecapScheduleTest {
    private val athens = ZoneId.of("Europe/Athens")

    @Test fun schedulesForUpcomingSundayEvening() {
        val wednesday = ZonedDateTime.of(2026, 12, 23, 14, 30, 0, 0, athens)
        val scheduled = Instant.ofEpochMilli(
            SundayRecapSchedule.nextSundayMillis(wednesday.toInstant().toEpochMilli(), athens)
        ).atZone(athens)

        assertEquals(DayOfWeek.SUNDAY, scheduled.dayOfWeek)
        assertEquals(27, scheduled.dayOfMonth)
        assertEquals(19, scheduled.hour)
        assertEquals(0, scheduled.minute)
    }

    @Test fun movesToNextWeekIfSundayEveningAlreadyPassed() {
        val sundayLate = ZonedDateTime.of(2026, 12, 27, 19, 5, 0, 0, athens)
        val scheduled = Instant.ofEpochMilli(
            SundayRecapSchedule.nextSundayMillis(sundayLate.toInstant().toEpochMilli(), athens)
        ).atZone(athens)

        assertEquals(DayOfWeek.SUNDAY, scheduled.dayOfWeek)
        assertEquals(2027, scheduled.year)
        assertEquals(1, scheduled.monthValue)
        assertEquals(3, scheduled.dayOfMonth)
        assertTrue(SundayRecapSchedule.delayMillis(sundayLate.toInstant().toEpochMilli(), athens) >= 60_000L)
    }
}

package com.example.shared

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class SharedTimeFormattingTest {

    @Test
    fun respects12HourVs24HourFormattingAndAnytimeDayOnlyFormatting() {
        val cal = Calendar.getInstance().apply {
            set(2026, Calendar.NOVEMBER, 30, 15, 30, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val millis = cal.timeInMillis
        val now = Calendar.getInstance().apply {
            set(2026, Calendar.NOVEMBER, 30, 9, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val t24 = SharedTimeFormatting.formatTimeOnly(millis, is24Hour = true)
        val t12 = SharedTimeFormatting.formatTimeOnly(millis, is24Hour = false)
        assertTrue("Expected 15:30 in 24h format but got $t24", t24.contains("15:30"))
        assertFalse("24h format should not include PM: $t24", t24.contains("PM", ignoreCase = true))
        assertTrue("Expected 3:30 PM in 12h format but got $t12", t12.contains("3:30"))

        val dayOnlyWindow = SharedTimeFormatting.formatScheduleWindow(
            startMillis = SharedTimeFormatting.endOfDayForMillis(millis),
            durationMinutes = 50L,
            nowMillis = now,
            scheduleHasTime = false,
            is24Hour = true
        )
        assertTrue("Expected Anytime label for day-only schedule, got $dayOnlyWindow", dayOnlyWindow.contains("Anytime"))
    }

    @Test
    fun formatDateTimeIncludesTheYear() {
        // Regression: without the year, a deadline set for next year was indistinguishable
        // from one set this year (reported on watch as "custom due date didn't work").
        val cal = Calendar.getInstance().apply {
            set(2027, Calendar.MARCH, 14, 9, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val millis = cal.timeInMillis

        listOf(
            SharedTimeFormatting.formatDateTime(millis, hasTime = false),
            SharedTimeFormatting.formatDateTime(millis, hasTime = true, is24Hour = true),
            SharedTimeFormatting.formatDateTime(millis, hasTime = true, is24Hour = false)
        ).forEach { label ->
            assertTrue("Expected the year 2027 in \"$label\"", label.contains("2027"))
        }
    }

    @Test
    fun formatDateTimeReturnsNotSetForZero() {
        assertEquals("Not set", SharedTimeFormatting.formatDateTime(0L, hasTime = false))
    }

    @Test
    fun dateOnlyDeadlineCountdownFormatsWithoutClockTime() {
        val now = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 10, 9, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val todayEnd = SharedTimeFormatting.endOfDayOffsetMillis(0, now)
        val tomorrowEnd = SharedTimeFormatting.endOfDayOffsetMillis(1, now)
        val threeDaysEnd = SharedTimeFormatting.endOfDayOffsetMillis(3, now)
        val timedTomorrow = Calendar.getInstance().apply {
            timeInMillis = tomorrowEnd
            set(Calendar.HOUR_OF_DAY, 14)
            set(Calendar.MINUTE, 30)
            set(Calendar.SECOND, 0)
        }.timeInMillis

        assertTrue(SharedTimeFormatting.isEndOfDayAnchor(todayEnd))
        assertFalse(SharedTimeFormatting.isEndOfDayAnchor(timedTomorrow))

        val todayDisplay = SharedTimeFormatting.formatDeadlineCountdown(todayEnd, now, isDone = false, is24Hour = true)
        val tomorrowDisplay = SharedTimeFormatting.formatDeadlineCountdown(tomorrowEnd, now, isDone = false, is24Hour = true)
        val futureDisplay = SharedTimeFormatting.formatDeadlineCountdown(threeDaysEnd, now, isDone = false, is24Hour = true)
        val timedDisplay = SharedTimeFormatting.formatDeadlineCountdown(timedTomorrow, now, isDone = false, is24Hour = true)

        assertEquals("Due Today", todayDisplay.label)
        assertEquals("Due Tomorrow", tomorrowDisplay.label)
        assertFalse(futureDisplay.label.contains("23:59"))
        assertTrue(timedDisplay.label.contains("14:30"))
    }
}

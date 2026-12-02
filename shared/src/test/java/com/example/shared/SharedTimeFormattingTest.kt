package com.example.shared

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
}

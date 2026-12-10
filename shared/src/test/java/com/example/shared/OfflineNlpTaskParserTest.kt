package com.example.shared

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class OfflineNlpTaskParserTest {

    private fun mondayMorning(): Long = Calendar.getInstance().apply {
        set(2026, Calendar.NOVEMBER, 30, 9, 0, 0) // Monday Nov 30, 2026
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    @Test
    fun parsesExactStudentPromptWithDayOnlyScheduleDeadlineDurationAndProjectTag() {
        val now = mondayMorning()
        val mathProj = SharedProject(id = "p_math", name = "Math Class")

        val parsed = OfflineNlpTaskParser.parse(
            input = "Create project presentation tomorrow, due Friday, for 2 hours #mathclass",
            projects = listOf(mathProj),
            nowMillis = now
        )

        assertEquals("Create project presentation", parsed.title)
        assertEquals("p_math", parsed.matchedProjectId)
        assertEquals(null, parsed.suggestedProjectName)

        // Tomorrow = Tuesday Dec 1, 2026, day-only -> 23:59:59, scheduleHasTime = false
        assertFalse(parsed.scheduleHasTime)
        val schedCal = Calendar.getInstance().apply { timeInMillis = parsed.scheduledStartMillis }
        assertEquals(Calendar.TUESDAY, schedCal.get(Calendar.DAY_OF_WEEK))
        assertEquals(23, schedCal.get(Calendar.HOUR_OF_DAY))
        assertEquals(59, schedCal.get(Calendar.MINUTE))

        // Due Friday = Friday Dec 4, 2026, 23:59:59
        val dueCal = Calendar.getInstance().apply { timeInMillis = parsed.deadlineMillis }
        assertEquals(Calendar.FRIDAY, dueCal.get(Calendar.DAY_OF_WEEK))
        assertEquals(23, dueCal.get(Calendar.HOUR_OF_DAY))
        assertEquals(59, dueCal.get(Calendar.MINUTE))

        // 2 hours = 120 minutes -> e.g., 4x30m
        assertTrue(parsed.durationExplicit)
        assertEquals(120L, parsed.pomodoroWorkPeriods * parsed.pomodoroWorkMinutes)
    }

    @Test
    fun parsesExplicit24HourAndAmPmClockTimesAndPomodoroMultiplier() {
        val now = mondayMorning()
        val parsed = OfflineNlpTaskParser.parse(
            input = "Fix bugs in #mygameproject tomorrow 14:30 3x25m !high",
            projects = emptyList(),
            nowMillis = now
        )

        assertEquals("Fix bugs", parsed.title)
        assertEquals("mygameproject", parsed.suggestedProjectName)
        assertTrue(parsed.scheduleHasTime)
        val cal = Calendar.getInstance().apply { timeInMillis = parsed.scheduledStartMillis }
        assertEquals(14, cal.get(Calendar.HOUR_OF_DAY))
        assertEquals(30, cal.get(Calendar.MINUTE))
        assertEquals(3L, parsed.pomodoroWorkPeriods)
        assertEquals(25L, parsed.pomodoroWorkMinutes)
        assertEquals("HIGH", parsed.priority)
        assertTrue(parsed.priorityExplicit)
    }

    @Test
    fun parsesInboxTagAndWeeklyOrIntervalRecurrence() {
        val now = mondayMorning()
        val sampleProj = SharedProject(id = "p1", name = "Work")

        val inboxWeekly = OfflineNlpTaskParser.parse(
            input = "Standup sync #inbox every Monday and Wednesday 9:30am",
            projects = listOf(sampleProj),
            nowMillis = now
        )
        assertEquals(SharedRecurrenceEngine.INBOX_PROJECT_ID, inboxWeekly.matchedProjectId)
        assertEquals("Standup sync", inboxWeekly.title)
        assertEquals(SharedRecurrenceEngine.RECURRENCE_WEEKLY_DAYS, inboxWeekly.recurrenceType)
        assertEquals(SharedRecurrenceEngine.BIT_MON or SharedRecurrenceEngine.BIT_WED, inboxWeekly.recurrenceDaysMask)
        assertTrue(inboxWeekly.scheduledStartMillis > 0L)

        val intervalTask = OfflineNlpTaskParser.parse(
            input = "Water plants every 3 days",
            projects = listOf(sampleProj),
            nowMillis = now
        )
        assertEquals("Water plants", intervalTask.title)
        assertEquals(SharedRecurrenceEngine.RECURRENCE_INTERVAL_DAYS, intervalTask.recurrenceType)
        assertEquals(3L, intervalTask.recurrenceIntervalDays)
        assertTrue(intervalTask.scheduledStartMillis > 0L)
    }

    @Test
    fun parsesOrdinalDayOfThisMonth() {
        val now = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 9, 9, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val parsed = OfflineNlpTaskParser.parse(
            input = "Cancel gym membership on the 18th of this month",
            projects = emptyList(),
            nowMillis = now
        )

        assertTrue(parsed.scheduledStartMillis > now)
        val cal = Calendar.getInstance().apply { timeInMillis = parsed.scheduledStartMillis }
        assertEquals(Calendar.DECEMBER, cal.get(Calendar.MONTH))
        assertEquals(18, cal.get(Calendar.DAY_OF_MONTH))
    }
}

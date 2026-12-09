package com.example.shared

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class SharedRecurrenceEngineTest {

    private fun calAt(year: Int, month: Int, day: Int, hour: Int = 9, minute: Int = 0): Long =
        Calendar.getInstance().apply {
            set(year, month, day, hour, minute, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

    @Test
    fun summaryLabelsAndDayBitTogglesAreAccurate() {
        assertEquals(
            "One time",
            SharedRecurrenceEngine.formatSummaryLabel(SharedRecurrenceEngine.RECURRENCE_NONE, 0L, 1L)
        )
        assertEquals(
            "Weekdays",
            SharedRecurrenceEngine.formatSummaryLabel(
                SharedRecurrenceEngine.RECURRENCE_WEEKLY_DAYS,
                SharedRecurrenceEngine.WEEKDAYS_MASK,
                1L
            )
        )
        assertEquals(
            "Mon, Wed",
            SharedRecurrenceEngine.formatSummaryLabel(
                SharedRecurrenceEngine.RECURRENCE_WEEKLY_DAYS,
                SharedRecurrenceEngine.BIT_MON or SharedRecurrenceEngine.BIT_WED,
                1L
            )
        )
        assertEquals(
            "Daily",
            SharedRecurrenceEngine.formatSummaryLabel(SharedRecurrenceEngine.RECURRENCE_INTERVAL_DAYS, 0L, 1L)
        )
        assertEquals(
            "Every 4 days",
            SharedRecurrenceEngine.formatSummaryLabel(SharedRecurrenceEngine.RECURRENCE_INTERVAL_DAYS, 0L, 4L)
        )

        val mask = SharedRecurrenceEngine.toggleDayBit(0L, 0)
        assertTrue(SharedRecurrenceEngine.isDaySelected(mask, 0))
        assertEquals(0L, SharedRecurrenceEngine.toggleDayBit(mask, 0))
    }

    @Test
    fun weeklyAndIntervalRolloverAdvanceDatesAndResetWorkItemProgress() {
        // Monday Dec 7, 2026 09:00
        val monMorning = calAt(2026, Calendar.DECEMBER, 7, 9, 0)
        val recurringWeekly = SharedWorkItem(
            id = "w_rec",
            projectId = "",
            title = "Team review",
            status = "IN_PROGRESS",
            progressPercent = 75L,
            elapsedSeconds = 1200L,
            scheduledStartMillis = monMorning,
            scheduleHasTime = true,
            deadlineMillis = calAt(2026, Calendar.DECEMBER, 7, 17, 0),
            deadlineHasTime = true,
            recurrenceType = SharedRecurrenceEngine.RECURRENCE_WEEKLY_DAYS,
            recurrenceDaysMask = SharedRecurrenceEngine.BIT_MON or SharedRecurrenceEngine.BIT_WED,
            recurrenceIntervalDays = 1L
        )

        val (update, rolledOver) = recurringWeekly.rolledOverOrCompletedAt(monMorning + 1800_000L)
        assertTrue(rolledOver)
        assertEquals("TODO", update.status)
        assertEquals(0L, update.progressPercent)
        assertEquals("WORK", update.pomodoroPhase)
        assertEquals(1L, update.currentPeriodIndex)

        val nextCal = Calendar.getInstance().apply { timeInMillis = update.scheduledStartMillis!! }
        assertEquals(Calendar.WEDNESDAY, nextCal.get(Calendar.DAY_OF_WEEK))
        assertEquals(9, nextCal.get(Calendar.HOUR_OF_DAY))
        assertEquals(0, nextCal.get(Calendar.MINUTE))

        val nextDueCal = Calendar.getInstance().apply { timeInMillis = update.deadlineMillis!! }
        assertEquals(Calendar.WEDNESDAY, nextDueCal.get(Calendar.DAY_OF_WEEK))
        assertEquals(17, nextDueCal.get(Calendar.HOUR_OF_DAY))

        // Interval task (every 3 days)
        val intervalItem = SharedWorkItem(
            id = "w_int",
            title = "Water plants",
            scheduledStartMillis = monMorning,
            scheduleHasTime = false,
            recurrenceType = SharedRecurrenceEngine.RECURRENCE_INTERVAL_DAYS,
            recurrenceIntervalDays = 3L
        )
        val (intUpdate, intRolled) = intervalItem.rolledOverOrCompletedAt(monMorning)
        assertTrue(intRolled)
        val intCal = Calendar.getInstance().apply { timeInMillis = intUpdate.scheduledStartMillis!! }
        assertEquals(Calendar.THURSDAY, intCal.get(Calendar.DAY_OF_WEEK))

        // One-time task finishes to DONE instead of rolling over
        val oneTime = SharedWorkItem(id = "w_once", title = "One off")
        val (doneUpdate, doneRolled) = oneTime.rolledOverOrCompletedAt(monMorning)
        assertFalse(doneRolled)
        assertEquals("DONE", doneUpdate.status)
        assertEquals(100L, doneUpdate.progressPercent)
    }
}

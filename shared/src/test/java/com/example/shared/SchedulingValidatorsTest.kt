package com.example.shared

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class SchedulingValidatorsTest {

    private fun at(dayOffset: Int, hour: Int, minute: Int = 0): Long = Calendar.getInstance().apply {
        set(2026, Calendar.NOVEMBER, 30, hour, minute, 0)
        set(Calendar.MILLISECOND, 0)
        add(Calendar.DAY_OF_YEAR, dayOffset)
    }.timeInMillis

    @Test
    fun warnsWhenPlannedWorkFinishesAfterItemOrProjectDeadline() {
        val itemDeadline = at(dayOffset = 1, hour = 17, minute = 0)
        val projectDeadline = at(dayOffset = 2, hour = 17, minute = 0)

        // Safe: day 1 14:00 + 60m = 15:00 <= 17:00
        assertNull(
            SchedulingValidators.validateDeadlineConflict(
                scheduledStartMillis = at(1, 14, 0),
                scheduleHasTime = true,
                totalDurationMinutes = 60L,
                itemDeadlineMillis = itemDeadline,
                itemDeadlineHasTime = true,
                projectDeadlineMillis = projectDeadline
            )
        )

        // Exceeds timed item deadline (16:30 + 60m = 17:30 > 17:00)
        val itemWarn = SchedulingValidators.validateDeadlineConflict(
            scheduledStartMillis = at(1, 16, 30),
            scheduleHasTime = true,
            totalDurationMinutes = 60L,
            itemDeadlineMillis = itemDeadline,
            itemDeadlineHasTime = true,
            projectDeadlineMillis = projectDeadline
        )
        assertNotNull(itemWarn)
        assertTrue(itemWarn!!.exceedsItemDeadline)
        assertTrue(!itemWarn.exceedsProjectDeadline)

        // Anytime deadline on day 1 (e.g. anchored at 23:59:59): same-day schedule at 23:59 or day-only is allowed
        val anytimeDay1 = at(dayOffset = 1, hour = 23, minute = 59)
        assertNull(
            SchedulingValidators.validateDeadlineConflict(
                scheduledStartMillis = at(1, 23, 50),
                scheduleHasTime = true,
                totalDurationMinutes = 60L,
                itemDeadlineMillis = anytimeDay1,
                itemDeadlineHasTime = false,
                projectDeadlineMillis = projectDeadline
            )
        )
        assertNull(
            SchedulingValidators.validateDeadlineConflict(
                scheduledStartMillis = at(1, 9, 0),
                scheduleHasTime = false,
                totalDurationMinutes = 60L,
                itemDeadlineMillis = anytimeDay1,
                itemDeadlineHasTime = false,
                projectDeadlineMillis = projectDeadline
            )
        )

        // Anytime deadline on day 1, scheduled on day 2 -> warns cleanly
        val nextDayWarn = SchedulingValidators.validateDeadlineConflict(
            scheduledStartMillis = at(2, 9, 0),
            scheduleHasTime = true,
            totalDurationMinutes = 30L,
            itemDeadlineMillis = anytimeDay1,
            itemDeadlineHasTime = false,
            projectDeadlineMillis = at(5, 23, 59)
        )
        assertNotNull(nextDayWarn)
        assertTrue(nextDayWarn!!.exceedsItemDeadline)

        // Day-only on day 3 exceeds both item and project deadlines
        val bothWarn = SchedulingValidators.validateDeadlineConflict(
            scheduledStartMillis = at(3, 10, 0),
            scheduleHasTime = false,
            totalDurationMinutes = 50L,
            itemDeadlineMillis = itemDeadline,
            itemDeadlineHasTime = true,
            projectDeadlineMillis = projectDeadline
        )
        assertNotNull(bothWarn)
        assertTrue(bothWarn!!.exceedsItemDeadline)
        assertTrue(bothWarn.exceedsProjectDeadline)
    }

    @Test
    fun detectsTimedSlotOverlapsAndIgnoresDayOnlyOrDoneItems() {
        val existingTimed = SharedWorkItem(
            id = "e1",
            title = "Deep Work Block",
            status = "TODO",
            scheduledStartMillis = at(0, 14, 0),
            scheduleHasTime = true,
            pomodoroWorkPeriods = 2L,
            pomodoroWorkMinutes = 55L, // total 115m with 1x5m break -> ~15:55
            pomodoroBreakCount = 1L,
            pomodoroBreakMinutes = 5L
        )
        val existingDayOnly = SharedWorkItem(
            id = "e2",
            title = "Read Syllabus",
            status = "TODO",
            scheduledStartMillis = at(0, 23, 59),
            scheduleHasTime = false
        )
        val existingDone = SharedWorkItem(
            id = "e3",
            title = "Completed Block",
            status = "DONE",
            scheduledStartMillis = at(0, 15, 0),
            scheduleHasTime = true,
            pomodoroWorkPeriods = 1L,
            pomodoroWorkMinutes = 60L
        )

        // Overlap at 15:00..15:55 with e1
        val overlap = SchedulingValidators.findSlotOverlaps(
            candidateId = "new_1",
            scheduledStartMillis = at(0, 15, 0),
            scheduleHasTime = true,
            totalDurationMinutes = 55L,
            existingItems = listOf(existingTimed, existingDayOnly, existingDone),
            is24Hour = true
        )
        assertNotNull(overlap)
        assertEquals(listOf("Deep Work Block"), overlap!!.overlappingTitles)
        assertTrue(overlap.message.contains("14:00"))

        // Candidate is day-only -> no overlap warning
        assertNull(
            SchedulingValidators.findSlotOverlaps(
                candidateId = "new_2",
                scheduledStartMillis = at(0, 23, 59),
                scheduleHasTime = false,
                totalDurationMinutes = 55L,
                existingItems = listOf(existingTimed)
            )
        )

        // Candidate starts after e1 ends (17:00) -> no overlap
        assertNull(
            SchedulingValidators.findSlotOverlaps(
                candidateId = "new_3",
                scheduledStartMillis = at(0, 17, 0),
                scheduleHasTime = true,
                totalDurationMinutes = 55L,
                existingItems = listOf(existingTimed)
            )
        )
    }
}

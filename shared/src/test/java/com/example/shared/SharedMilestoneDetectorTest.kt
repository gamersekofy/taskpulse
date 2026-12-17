package com.example.shared

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Calendar

class SharedMilestoneDetectorTest {

    private fun calAt(year: Int, month: Int, day: Int, hour: Int, minute: Int = 0): Long =
        Calendar.getInstance().apply {
            set(year, month, day, hour, minute, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

    @Test
    fun detectsTodayAllDoneWhenLastTodayTaskCompletes() {
        val now = calAt(2026, Calendar.DECEMBER, 17, 14, 0)
        val todayItem = SharedWorkItem(
            id = "t1",
            title = "Ship release",
            status = "TODO",
            scheduledStartMillis = calAt(2026, Calendar.DECEMBER, 17, 16, 0)
        )
        val futureItem = SharedWorkItem(
            id = "f1",
            title = "Next week plan",
            status = "TODO",
            scheduledStartMillis = calAt(2026, Calendar.DECEMBER, 24, 10, 0)
        )
        val alreadyDone = SharedWorkItem(
            id = "d1",
            title = "Morning standup",
            status = "DONE",
            scheduledStartMillis = calAt(2026, Calendar.DECEMBER, 17, 9, 0),
            updatedAtMillis = calAt(2026, Calendar.DECEMBER, 17, 9, 30)
        )

        val result = SharedMilestoneDetector.detect(
            completedItem = todayItem,
            allItemsBefore = listOf(todayItem, futureItem, alreadyDone),
            rolledOver = false,
            nowMillis = now
        )
        assertEquals(CompletionMilestone.TODAY_ALL_DONE, result)
    }

    @Test
    fun detectsSeriesFinishedWhenRecurringCompletesWithoutRollover() {
        val now = calAt(2026, Calendar.DECEMBER, 17, 14, 0)
        val recurring = SharedWorkItem(
            id = "r1",
            title = "Daily journal",
            status = "TODO",
            scheduledStartMillis = calAt(2026, Calendar.DECEMBER, 20, 9, 0),
            recurrenceType = SharedRecurrenceEngine.RECURRENCE_INTERVAL_DAYS,
            recurrenceIntervalDays = 1L,
            recurrenceMaxCount = 7L,
            recurrenceCompletedCount = 6L
        )
        val remainingToday = SharedWorkItem(
            id = "t_open",
            title = "Still due today",
            status = "TODO",
            scheduledStartMillis = calAt(2026, Calendar.DECEMBER, 17, 18, 0)
        )

        val finished = SharedMilestoneDetector.detect(
            completedItem = recurring,
            allItemsBefore = listOf(recurring, remainingToday),
            rolledOver = false,
            nowMillis = now
        )
        assertEquals(CompletionMilestone.SERIES_FINISHED, finished)

        val rolled = SharedMilestoneDetector.detect(
            completedItem = recurring.copy(recurrenceMaxCount = 10L),
            allItemsBefore = listOf(recurring.copy(recurrenceMaxCount = 10L), remainingToday),
            rolledOver = true,
            nowMillis = now
        )
        assertNull(rolled)
    }

    @Test
    fun detectsProjectAllDoneForNonInboxAndIgnoresInboxAndAlreadyDone() {
        val now = calAt(2026, Calendar.DECEMBER, 17, 14, 0)
        val futureStart = calAt(2026, Calendar.DECEMBER, 22, 10, 0)
        val remainingToday = SharedWorkItem(
            id = "t_open",
            projectId = "other",
            title = "Open today task",
            status = "TODO",
            scheduledStartMillis = calAt(2026, Calendar.DECEMBER, 17, 18, 0)
        )
        val projectTask = SharedWorkItem(
            id = "p_last",
            projectId = "proj_alpha",
            title = "Final milestone task",
            status = "TODO",
            scheduledStartMillis = futureStart
        )
        val projectDone = SharedWorkItem(
            id = "p_prev",
            projectId = "proj_alpha",
            title = "Earlier task",
            status = "DONE",
            scheduledStartMillis = futureStart
        )

        assertEquals(
            CompletionMilestone.PROJECT_ALL_DONE,
            SharedMilestoneDetector.detect(
                completedItem = projectTask,
                allItemsBefore = listOf(remainingToday, projectTask, projectDone),
                rolledOver = false,
                nowMillis = now
            )
        )

        // Remaining open item in same project prevents milestone.
        val projectExtra = projectTask.copy(id = "p_extra", title = "Still left")
        assertNull(
            SharedMilestoneDetector.detect(
                completedItem = projectTask,
                allItemsBefore = listOf(remainingToday, projectTask, projectExtra),
                rolledOver = false,
                nowMillis = now
            )
        )

        // Already DONE item never fires a milestone.
        assertNull(
            SharedMilestoneDetector.detect(
                completedItem = projectDone,
                allItemsBefore = listOf(projectDone),
                rolledOver = false,
                nowMillis = now
            )
        )

        // Inbox project (blank and route sentinel) never fires PROJECT_ALL_DONE.
        val inboxBlank = projectTask.copy(id = "in1", projectId = SharedRecurrenceEngine.INBOX_PROJECT_ID)
        assertNull(
            SharedMilestoneDetector.detect(
                completedItem = inboxBlank,
                allItemsBefore = listOf(remainingToday, inboxBlank),
                rolledOver = false,
                nowMillis = now
            )
        )
        val inboxRoute = projectTask.copy(id = "in2", projectId = SharedRecurrenceEngine.INBOX_ROUTE_ID)
        assertNull(
            SharedMilestoneDetector.detect(
                completedItem = inboxRoute,
                allItemsBefore = listOf(remainingToday, inboxRoute),
                rolledOver = false,
                nowMillis = now
            )
        )
    }
}

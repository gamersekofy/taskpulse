package com.example.shared

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Calendar

class TodayProgressCalculatorTest {

    private fun calAt(year: Int, month: Int, day: Int, hour: Int, minute: Int = 0): Long =
        Calendar.getInstance().apply {
            set(year, month, day, hour, minute, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

    @Test
    fun excludesHistoricalCompletedAndFutureItemsFromTodayRing() {
        val now = calAt(2026, Calendar.NOVEMBER, 30, 14, 0)
        val yesterday = calAt(2026, Calendar.NOVEMBER, 29, 16, 0)
        val lastWeek = calAt(2026, Calendar.NOVEMBER, 20, 10, 0)
        val nextMonth = calAt(2026, Calendar.DECEMBER, 18, 10, 0)
        val todayItemStart = calAt(2026, Calendar.NOVEMBER, 30, 16, 0)

        // Exact scenario from user bug report:
        // 3 historical completed items + 1 item scheduled for today + 6 items scheduled next month
        val items = mutableListOf<SharedWorkItem>()
        repeat(3) { idx ->
            items += SharedWorkItem(
                id = "hist_$idx",
                title = "Old Task $idx",
                status = "DONE",
                scheduledStartMillis = lastWeek,
                deadlineMillis = yesterday,
                updatedAtMillis = yesterday
            )
        }
        items += SharedWorkItem(
            id = "today_1",
            title = "Presentation Prep",
            status = "TODO",
            scheduledStartMillis = todayItemStart,
            pomodoroWorkPeriods = 2L,
            pomodoroWorkMinutes = 25L
        )
        repeat(6) { idx ->
            items += SharedWorkItem(
                id = "future_$idx",
                title = "Future Task $idx",
                status = "TODO",
                scheduledStartMillis = nextMonth + idx * 3_600_000L
            )
        }

        val beforeDone = TodayProgressCalculator.compute(items, now)
        assertEquals(1, beforeDone.totalCount)
        assertEquals(0, beforeDone.doneCount)
        assertEquals(0f, beforeDone.completionRatio, 0.001f)
        assertEquals(50L, beforeDone.plannedMinutesLeft)

        val updated = items.map {
            if (it.id == "today_1") it.copy(status = "DONE", updatedAtMillis = now) else it
        }
        val afterDone = TodayProgressCalculator.compute(updated, now)
        assertEquals(1, afterDone.totalCount)
        assertEquals(1, afterDone.doneCount)
        assertEquals(1f, afterDone.completionRatio, 0.001f)
        assertEquals(0L, afterDone.plannedMinutesLeft)
    }

    @Test
    fun includesDayOnlyTodayItemsAndDueTodayItems() {
        val now = calAt(2026, Calendar.NOVEMBER, 30, 10, 0)
        val endOfToday = SharedTimeFormatting.endOfDayForMillis(now)

        val dayOnlyToday = SharedWorkItem(
            id = "d1",
            title = "Anytime task today",
            status = "TODO",
            scheduledStartMillis = endOfToday,
            scheduleHasTime = false
        )
        val dueTodayDone = SharedWorkItem(
            id = "d2",
            title = "Due today done",
            status = "DONE",
            deadlineMillis = endOfToday,
            updatedAtMillis = now - 86_400_000L
        )
        val summary = TodayProgressCalculator.compute(listOf(dayOnlyToday, dueTodayDone), now)
        assertEquals(2, summary.totalCount)
        assertEquals(1, summary.doneCount)
        assertEquals(0.5f, summary.completionRatio, 0.001f)
    }

    @Test
    fun subtractsElapsedSecondsFromPlannedMinutesLeft() {
        val now = calAt(2026, Calendar.NOVEMBER, 30, 14, 0)
        val paused = SharedWorkItem(
            id = "p1",
            title = "Write report",
            status = "PAUSED",
            scheduledStartMillis = now - 600_000L,
            pomodoroWorkPeriods = 2L,
            pomodoroWorkMinutes = 25L,
            elapsedSeconds = 20L * 60L
        )
        val summary = TodayProgressCalculator.compute(listOf(paused), now)
        assertEquals(30L, summary.plannedMinutesLeft)
    }
}

package com.example.shared

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class SharedAgendaAndSortingTest {

    private fun calAt(year: Int, month: Int, day: Int, hour: Int, minute: Int = 0): Long =
        Calendar.getInstance().apply {
            set(year, month, day, hour, minute, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

    @Test
    fun partitionExcludesArchivedProjectItemsAndPreservesInboxAndActiveItems() {
        val projects = listOf(
            SharedProject(id = "active", name = "Active", archived = false),
            SharedProject(id = "arch", name = "Old Launch", archived = true)
        )
        val items = listOf(
            SharedWorkItem(id = "i1", projectId = "active", title = "Active Task"),
            SharedWorkItem(id = "i2", projectId = "arch", title = "Archived Task"),
            SharedWorkItem(id = "i3", projectId = "", title = "Inbox Task")
        )

        val partition = SharedWorkspaceFilter.partition(projects, items)
        assertEquals(listOf("active"), partition.activeProjects.map { it.id })
        assertEquals(listOf("arch"), partition.archivedProjects.map { it.id })
        assertEquals(listOf("i1", "i3"), partition.activeWorkItems.map { it.id })
        assertEquals(listOf("i2"), partition.archivedWorkItems.map { it.id })
    }

    @Test
    fun sortWorkItemsSupportsNewestOldestRecentlyCompletedDueSoonestAndPriority() {
        val items = listOf(
            SharedWorkItem(
                id = "a",
                title = "Alpha",
                priority = "LOW",
                deadlineMillis = 3_000L,
                createdAtMillis = 100L,
                updatedAtMillis = 500L
            ),
            SharedWorkItem(
                id = "b",
                title = "Beta",
                priority = "HIGH",
                deadlineMillis = 2_000L,
                createdAtMillis = 300L,
                updatedAtMillis = 200L
            ),
            SharedWorkItem(
                id = "c",
                title = "Gamma",
                priority = "MEDIUM",
                deadlineMillis = 1_000L,
                createdAtMillis = 200L,
                updatedAtMillis = 900L
            )
        )

        assertEquals(
            listOf("b", "c", "a"),
            SharedWorkspaceFilter.sortWorkItems(items, ProjectItemSortOrder.NEWEST_ADDED).map { it.id }
        )
        assertEquals(
            listOf("a", "c", "b"),
            SharedWorkspaceFilter.sortWorkItems(items, ProjectItemSortOrder.OLDEST_ADDED).map { it.id }
        )
        assertEquals(
            listOf("c", "a", "b"),
            SharedWorkspaceFilter.sortWorkItems(items, ProjectItemSortOrder.RECENTLY_COMPLETED).map { it.id }
        )
        assertEquals(
            listOf("c", "b", "a"),
            SharedWorkspaceFilter.sortWorkItems(items, ProjectItemSortOrder.DEADLINE_SOONEST).map { it.id }
        )
        assertEquals(
            listOf("b", "c", "a"),
            SharedWorkspaceFilter.sortWorkItems(items, ProjectItemSortOrder.PRIORITY_HIGHEST).map { it.id }
        )
    }

    @Test
    fun sortOptionsAdjustForDoneFilter() {
        val doneOptions = ProjectItemSortOrder.optionsForFilter("DONE")
        assertTrue(ProjectItemSortOrder.RECENTLY_COMPLETED in doneOptions)
        assertEquals(ProjectItemSortOrder.RECENTLY_COMPLETED, ProjectItemSortOrder.defaultForFilter("DONE"))
        assertEquals(ProjectItemSortOrder.NEWEST_ADDED, ProjectItemSortOrder.defaultForFilter("ACTIVE"))
    }

    @Test
    fun todayAgendaAndUpcomingScheduleSeparateOverdueTodayAndFutureCleanly() {
        val now = calAt(2026, Calendar.DECEMBER, 9, 14, 0)
        val yesterdayAfternoon = calAt(2026, Calendar.DECEMBER, 8, 16, 0)
        val todayEarlier = calAt(2026, Calendar.DECEMBER, 9, 10, 0)
        val todayLater = calAt(2026, Calendar.DECEMBER, 9, 17, 0)
        val tomorrowMorning = calAt(2026, Calendar.DECEMBER, 10, 9, 0)
        val nextWeek = calAt(2026, Calendar.DECEMBER, 16, 11, 0)

        val items = listOf(
            SharedWorkItem(id = "overdue_deadline", title = "Overdue", deadlineMillis = todayEarlier),
            SharedWorkItem(id = "overdue_sched", title = "Missed yesterday", scheduledStartMillis = yesterdayAfternoon),
            SharedWorkItem(id = "today_task", title = "Today afternoon", scheduledStartMillis = todayLater),
            SharedWorkItem(id = "done_today", title = "Done", status = "DONE", scheduledStartMillis = todayLater),
            SharedWorkItem(id = "future_sched", title = "Tomorrow", scheduledStartMillis = tomorrowMorning),
            SharedWorkItem(id = "future_deadline_only", title = "Next week", deadlineMillis = nextWeek),
            SharedWorkItem(id = "backlog", title = "Someday")
        )

        val todayAgenda = SharedWorkspaceFilter.buildTodayAgenda(items, now)
        assertEquals(setOf("overdue_deadline", "overdue_sched"), todayAgenda.overdueItems.map { it.id }.toSet())
        assertEquals(listOf("today_task"), todayAgenda.todayItems.map { it.id })

        val schedule = SharedWorkspaceFilter.buildUpcomingSchedule(items, now)
        assertEquals(1, schedule.futureDayBuckets.size)
        assertEquals(listOf("future_sched"), schedule.futureDayBuckets.first().items.map { it.id })
        assertEquals(listOf("future_deadline_only"), schedule.futureDeadlineUnscheduled.map { it.id })
        assertEquals(listOf("backlog"), schedule.unscheduledBacklog.map { it.id })
    }

    @Test
    fun buildContinuousScheduleTimeline_generatesExactHorizonDotsBacklogAndBeyondHorizon() {
        val now = calAt(2026, Calendar.DECEMBER, 9, 10, 0)
        val todayItem = SharedWorkItem(id = "today", title = "Today sprint", scheduledStartMillis = calAt(2026, Calendar.DECEMBER, 9, 15, 0))
        val day3Item = SharedWorkItem(id = "day3", title = "Day 3 deadline only", deadlineMillis = calAt(2026, Calendar.DECEMBER, 12, 23, 59))
        val beyondItem = SharedWorkItem(id = "beyond", title = "Far future", scheduledStartMillis = calAt(2027, Calendar.JUNE, 1, 9, 0))
        val backlogItem = SharedWorkItem(id = "backlog", title = "Backlog idea")

        val timeline = SharedWorkspaceFilter.buildContinuousScheduleTimeline(
            activeWorkItems = listOf(todayItem, day3Item, beyondItem, backlogItem),
            nowMillis = now,
            horizonDays = 60
        )

        assertEquals(60, timeline.days.size)
        assertEquals(0, timeline.days.first().dayOffset)
        assertEquals(listOf("today"), timeline.days[0].items.map { it.id })
        assertTrue(timeline.days[1].items.isEmpty())
        assertEquals(listOf("day3"), timeline.days[3].items.map { it.id })
        assertTrue(timeline.days[0].dayStartMillis in timeline.dottedDayStarts)
        assertTrue(timeline.days[3].dayStartMillis in timeline.dottedDayStarts)
        assertEquals(listOf("beyond"), timeline.beyondHorizonItems.map { it.id })
        assertEquals(listOf("backlog"), timeline.unscheduledBacklog.map { it.id })
        assertEquals(4, timeline.totalPlannedItems)
    }

    @Test
    fun isWorkItemOverdue_flagsMissedDeadlinesAndPastSchedulesOnlyWhileOpen() {
        val now = calAt(2026, Calendar.DECEMBER, 10, 14, 0)
        val yesterday = calAt(2026, Calendar.DECEMBER, 9, 12, 0)
        val todayEarlier = calAt(2026, Calendar.DECEMBER, 10, 9, 0)
        val tomorrow = calAt(2026, Calendar.DECEMBER, 11, 18, 0)

        assertTrue(
            SharedWorkspaceFilter.isWorkItemOverdue(
                status = "TODO",
                scheduledStartMillis = yesterday,
                deadlineMillis = 0L,
                nowMillis = now
            )
        )
        assertTrue(
            SharedWorkspaceFilter.isWorkItemOverdue(
                status = "TODO",
                scheduledStartMillis = 0L,
                deadlineMillis = todayEarlier,
                nowMillis = now
            )
        )
        assertFalse(
            SharedWorkspaceFilter.isWorkItemOverdue(
                status = "DONE",
                scheduledStartMillis = yesterday,
                deadlineMillis = todayEarlier,
                nowMillis = now
            )
        )
        assertFalse(
            SharedWorkspaceFilter.isWorkItemOverdue(
                status = "TODO",
                scheduledStartMillis = yesterday,
                deadlineMillis = tomorrow,
                nowMillis = now
            )
        )
        assertFalse(
            SharedWorkspaceFilter.isWorkItemOverdue(
                status = "TODO",
                scheduledStartMillis = todayEarlier,
                deadlineMillis = 0L,
                nowMillis = now
            )
        )
    }

    @Test
    fun buildContinuousScheduleTimeline_keepOverdueOnOriginalDatePlacesHistoryAndSetsTodayIndex() {
        val now = calAt(2026, Calendar.DECEMBER, 10, 14, 0)
        val threeDaysAgo = calAt(2026, Calendar.DECEMBER, 7, 10, 0)
        val todayEvening = calAt(2026, Calendar.DECEMBER, 10, 18, 0)

        val overdue = SharedWorkItem(id = "old", title = "Missed", scheduledStartMillis = threeDaysAgo)
        val today = SharedWorkItem(id = "today", title = "Today", scheduledStartMillis = todayEvening)

        val defaultTimeline = SharedWorkspaceFilter.buildContinuousScheduleTimeline(
            activeWorkItems = listOf(overdue, today),
            nowMillis = now,
            horizonDays = 30,
            keepOverdueOnOriginalDate = false
        )
        assertEquals(0, defaultTimeline.todayIndex)
        assertEquals(setOf("today", "old"), defaultTimeline.days[0].items.map { it.id }.toSet())

        val trueDateTimeline = SharedWorkspaceFilter.buildContinuousScheduleTimeline(
            activeWorkItems = listOf(overdue, today),
            nowMillis = now,
            horizonDays = 30,
            keepOverdueOnOriginalDate = true
        )
        assertEquals(3, trueDateTimeline.todayIndex)
        assertEquals(-3, trueDateTimeline.days[0].dayOffset)
        assertEquals(listOf("old"), trueDateTimeline.days[0].items.map { it.id })
        assertEquals(0, trueDateTimeline.days[trueDateTimeline.todayIndex].dayOffset)
        assertEquals(listOf("today"), trueDateTimeline.days[trueDateTimeline.todayIndex].items.map { it.id })
    }
}

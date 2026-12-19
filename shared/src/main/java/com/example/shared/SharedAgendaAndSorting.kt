package com.example.shared

import java.util.Locale

enum class ProjectItemSortOrder(
    val label: String,
    val shortLabel: String
) {
    NEWEST_ADDED("Newest added", "Newest"),
    OLDEST_ADDED("Oldest added", "Oldest"),
    RECENTLY_COMPLETED("Recently completed", "Recent done"),
    DEADLINE_SOONEST("Due soonest", "Due soon"),
    PRIORITY_HIGHEST("Priority", "Priority");

    companion object {
        fun optionsForFilter(filterName: String): List<ProjectItemSortOrder> =
            when (filterName.uppercase(Locale.US)) {
                "DONE", "COMPLETED" -> listOf(RECENTLY_COMPLETED, NEWEST_ADDED, OLDEST_ADDED)
                else -> listOf(NEWEST_ADDED, OLDEST_ADDED, DEADLINE_SOONEST, PRIORITY_HIGHEST)
            }

        fun defaultForFilter(filterName: String): ProjectItemSortOrder =
            when (filterName.uppercase(Locale.US)) {
                "DONE", "COMPLETED" -> RECENTLY_COMPLETED
                else -> NEWEST_ADDED
            }
    }
}

data class ArchivedWorkspacePartition(
    val activeProjects: List<SharedProject>,
    val archivedProjects: List<SharedProject>,
    val activeWorkItems: List<SharedWorkItem>,
    val archivedWorkItems: List<SharedWorkItem>
)

data class TodayAgendaBreakdown(
    val overdueItems: List<SharedWorkItem>,
    val todayItems: List<SharedWorkItem>
)

data class UpcomingDayBucket(
    val dayStartMillis: Long,
    val items: List<SharedWorkItem>
)

data class UpcomingScheduleBreakdown(
    val futureDayBuckets: List<UpcomingDayBucket>,
    val futureDeadlineUnscheduled: List<SharedWorkItem>,
    val unscheduledBacklog: List<SharedWorkItem>
)

data class ContinuousScheduleDay(
    val dayOffset: Int,
    val dayStartMillis: Long,
    val items: List<SharedWorkItem>
)

data class ContinuousScheduleTimeline(
    val days: List<ContinuousScheduleDay>,
    val dottedDayStarts: Set<Long>,
    val beyondHorizonItems: List<SharedWorkItem>,
    val unscheduledBacklog: List<SharedWorkItem>,
    val totalPlannedItems: Int,
    val totalPlannedMinutes: Long,
    val todayIndex: Int = 0
)

object SharedWorkspaceFilter {

    fun partition(
        projects: List<SharedProject>,
        workItems: List<SharedWorkItem>
    ): ArchivedWorkspacePartition {
        val activeProjects = ArrayList<SharedProject>(projects.size)
        val archivedProjects = ArrayList<SharedProject>()
        val archivedProjectIds = HashSet<String>()

        for (project in projects) {
            if (project.archived) {
                archivedProjects += project
                if (project.id.isNotBlank()) archivedProjectIds += project.id
            } else {
                activeProjects += project
            }
        }

        val activeWorkItems = ArrayList<SharedWorkItem>(workItems.size)
        val archivedWorkItems = ArrayList<SharedWorkItem>()
        for (item in workItems) {
            if (item.projectId.isNotBlank() && item.projectId in archivedProjectIds) {
                archivedWorkItems += item
            } else {
                activeWorkItems += item
            }
        }

        return ArchivedWorkspacePartition(
            activeProjects = activeProjects,
            archivedProjects = archivedProjects,
            activeWorkItems = activeWorkItems,
            archivedWorkItems = archivedWorkItems
        )
    }

    fun sortWorkItems(
        items: List<SharedWorkItem>,
        sortOrder: ProjectItemSortOrder
    ): List<SharedWorkItem> {
        val comparator: Comparator<SharedWorkItem> = when (sortOrder) {
            ProjectItemSortOrder.NEWEST_ADDED ->
                compareByDescending<SharedWorkItem> { it.createdAtMillis }
                    .thenByDescending { it.updatedAtMillis }
                    .thenBy { it.title.lowercase(Locale.US) }

            ProjectItemSortOrder.OLDEST_ADDED ->
                compareBy<SharedWorkItem> {
                    if (it.createdAtMillis > 0L) it.createdAtMillis else Long.MAX_VALUE
                }
                    .thenBy { it.updatedAtMillis }
                    .thenBy { it.title.lowercase(Locale.US) }

            ProjectItemSortOrder.RECENTLY_COMPLETED ->
                compareByDescending<SharedWorkItem> { it.updatedAtMillis }
                    .thenByDescending { it.createdAtMillis }
                    .thenBy { it.title.lowercase(Locale.US) }

            ProjectItemSortOrder.DEADLINE_SOONEST ->
                compareBy<SharedWorkItem> { it.status == "DONE" }
                    .thenBy { if (it.deadlineMillis > 0L) it.deadlineMillis else Long.MAX_VALUE }
                    .thenByDescending { priorityRank(it.priority) }
                    .thenByDescending { it.createdAtMillis }

            ProjectItemSortOrder.PRIORITY_HIGHEST ->
                compareBy<SharedWorkItem> { it.status == "DONE" }
                    .thenByDescending { priorityRank(it.priority) }
                    .thenBy { if (it.deadlineMillis > 0L) it.deadlineMillis else Long.MAX_VALUE }
                    .thenByDescending { it.createdAtMillis }
        }
        return items.sortedWith(comparator)
    }

    fun isWorkItemOverdue(
        item: SharedWorkItem,
        nowMillis: Long = System.currentTimeMillis()
    ): Boolean = isWorkItemOverdue(
        status = item.status,
        scheduledStartMillis = item.scheduledStartMillis,
        deadlineMillis = item.deadlineMillis,
        nowMillis = nowMillis
    )

    fun isWorkItemOverdue(
        status: String,
        scheduledStartMillis: Long,
        deadlineMillis: Long,
        nowMillis: Long = System.currentTimeMillis()
    ): Boolean {
        if (status == "DONE") return false
        val startOfToday = SharedTimeFormatting.startOfDayOffsetMillis(0, nowMillis)
        val isDeadlineOverdue = deadlineMillis in 1L until nowMillis
        val isPastScheduledWithoutFutureDeadline =
            deadlineMillis == 0L && scheduledStartMillis in 1L until startOfToday
        return isDeadlineOverdue || isPastScheduledWithoutFutureDeadline
    }

    fun buildTodayAgenda(
        activeWorkItems: List<SharedWorkItem>,
        nowMillis: Long = System.currentTimeMillis()
    ): TodayAgendaBreakdown {
        val openItems = activeWorkItems.filter { it.status != "DONE" }

        val overdue = ArrayList<SharedWorkItem>()
        val today = ArrayList<SharedWorkItem>()

        for (item in openItems) {
            if (isWorkItemOverdue(item, nowMillis)) {
                overdue += item
            } else {
                val scheduledToday = item.scheduledStartMillis > 0L &&
                    SharedTimeFormatting.isSameDay(item.scheduledStartMillis, nowMillis)
                val dueToday = item.deadlineMillis > 0L &&
                    SharedTimeFormatting.isSameDay(item.deadlineMillis, nowMillis)
                if (scheduledToday || dueToday) {
                    today += item
                }
            }
        }

        val sortedOverdue = overdue.sortedWith(
            compareBy<SharedWorkItem> {
                if (it.deadlineMillis in 1L until nowMillis) it.deadlineMillis else it.scheduledStartMillis
            }.thenByDescending { priorityRank(it.priority) }
        )
        val sortedToday = today.sortedWith(
            compareBy<SharedWorkItem>(
                { if (it.status == "IN_PROGRESS") 0 else if (it.status == "PAUSED") 1 else 2 },
                { if (it.scheduledStartMillis > 0L) it.scheduledStartMillis else Long.MAX_VALUE },
                { -priorityRank(it.priority) },
                { if (it.deadlineMillis > 0L) it.deadlineMillis else Long.MAX_VALUE }
            )
        )

        return TodayAgendaBreakdown(
            overdueItems = sortedOverdue,
            todayItems = sortedToday
        )
    }

    /**
     * Returns true for a paused item whose Date (and Due by, if any) are strictly after today.
     * Keeps multi-day paused projects out of Today's main list while remaining resumable in Focus/Schedule.
     */
    fun isPausedFutureTask(
        item: SharedWorkItem,
        nowMillis: Long = System.currentTimeMillis()
    ): Boolean {
        if (item.status != "PAUSED") return false
        if (isWorkItemOverdue(item, nowMillis)) return false
        val scheduledToday = item.scheduledStartMillis > 0L &&
            SharedTimeFormatting.isSameDay(item.scheduledStartMillis, nowMillis)
        val dueToday = item.deadlineMillis > 0L &&
            SharedTimeFormatting.isSameDay(item.deadlineMillis, nowMillis)
        return !scheduledToday && !dueToday
    }

    fun buildInProgressOutsideToday(
        activeWorkItems: List<SharedWorkItem>,
        nowMillis: Long = System.currentTimeMillis()
    ): List<SharedWorkItem> {
        return activeWorkItems.filter { item ->
            if (item.status != "PAUSED" && item.status != "IN_PROGRESS") return@filter false
            if (isWorkItemOverdue(item, nowMillis)) return@filter false
            val scheduledToday = item.scheduledStartMillis > 0L &&
                SharedTimeFormatting.isSameDay(item.scheduledStartMillis, nowMillis)
            val dueToday = item.deadlineMillis > 0L &&
                SharedTimeFormatting.isSameDay(item.deadlineMillis, nowMillis)
            !scheduledToday && !dueToday
        }.sortedWith(
            compareBy<SharedWorkItem>(
                { if (it.status == "IN_PROGRESS") 0 else 1 },
                { if (it.deadlineMillis > 0L) it.deadlineMillis else Long.MAX_VALUE },
                { if (it.scheduledStartMillis > 0L) it.scheduledStartMillis else Long.MAX_VALUE },
                { -priorityRank(it.priority) }
            )
        )
    }

    fun buildUpcomingSchedule(
        activeWorkItems: List<SharedWorkItem>,
        nowMillis: Long = System.currentTimeMillis()
    ): UpcomingScheduleBreakdown {
        val startOfToday = SharedTimeFormatting.startOfDayOffsetMillis(0, nowMillis)
        val endOfToday = SharedTimeFormatting.endOfDayOffsetMillis(0, nowMillis)
        val openItems = activeWorkItems.filter { it.status != "DONE" }

        val futureScheduled = ArrayList<SharedWorkItem>()
        val futureDeadlineUnscheduled = ArrayList<SharedWorkItem>()
        val unscheduledBacklog = ArrayList<SharedWorkItem>()

        for (item in openItems) {
            val isDeadlineOverdue = item.deadlineMillis in 1L until nowMillis
            val isPastScheduledWithoutFutureDeadline =
                item.deadlineMillis == 0L && item.scheduledStartMillis in 1L until startOfToday
            val scheduledToday = item.scheduledStartMillis > 0L &&
                SharedTimeFormatting.isSameDay(item.scheduledStartMillis, nowMillis)
            val dueToday = item.deadlineMillis > 0L &&
                SharedTimeFormatting.isSameDay(item.deadlineMillis, nowMillis)

            if (isDeadlineOverdue || isPastScheduledWithoutFutureDeadline || scheduledToday || dueToday) {
                continue
            }

            if (item.scheduledStartMillis > endOfToday) {
                futureScheduled += item
            } else if (item.scheduledStartMillis <= 0L && item.deadlineMillis > endOfToday) {
                futureDeadlineUnscheduled += item
            } else if (item.scheduledStartMillis <= 0L) {
                unscheduledBacklog += item
            }
        }

        val dayBuckets = futureScheduled
            .groupBy { SharedTimeFormatting.startOfDayOffsetMillis(0, it.scheduledStartMillis) }
            .entries
            .sortedBy { it.key }
            .map { (dayStart, dayItems) ->
                UpcomingDayBucket(
                    dayStartMillis = dayStart,
                    items = dayItems.sortedWith(
                        compareBy<SharedWorkItem> { it.scheduledStartMillis }
                            .thenByDescending { priorityRank(it.priority) }
                    )
                )
            }

        return UpcomingScheduleBreakdown(
            futureDayBuckets = dayBuckets,
            futureDeadlineUnscheduled = futureDeadlineUnscheduled.sortedWith(
                compareBy<SharedWorkItem> { it.deadlineMillis }
                    .thenByDescending { priorityRank(it.priority) }
            ),
            unscheduledBacklog = unscheduledBacklog.sortedWith(
                compareByDescending<SharedWorkItem> { priorityRank(it.priority) }
                    .thenByDescending { it.createdAtMillis }
            )
        )
    }

    /**
     * Builds a continuous day-by-day schedule starting at Today for [horizonDays] days
     * (e.g., 730 days = 2 years on Phone, 60 days on Wear OS).
     *
     * Items are placed on their scheduled start day (if >= Today), or on their deadline day
     * if unscheduled with a future deadline. Items further out than [horizonDays] go into
     * [ContinuousScheduleTimeline.beyondHorizonItems], and items with neither schedule nor
     * deadline go into [ContinuousScheduleTimeline.unscheduledBacklog].
     */
    fun buildContinuousScheduleTimeline(
        activeWorkItems: List<SharedWorkItem>,
        nowMillis: Long = System.currentTimeMillis(),
        horizonDays: Int = 730,
        keepOverdueOnOriginalDate: Boolean = false
    ): ContinuousScheduleTimeline {
        val safeHorizon = horizonDays.coerceAtLeast(1)
        val startOfToday = SharedTimeFormatting.startOfDayOffsetMillis(0, nowMillis)
        val endOfToday = SharedTimeFormatting.endOfDayForMillis(startOfToday)
        val openItems = activeWorkItems.filter { it.status != "DONE" }

        var historyDays = 0
        if (keepOverdueOnOriginalDate) {
            var earliestDayStart = startOfToday
            for (item in openItems) {
                val truePastMillis = resolveTruePastDateMillis(item, nowMillis, startOfToday, endOfToday)
                if (truePastMillis in 1L until startOfToday) {
                    val dayStart = SharedTimeFormatting.startOfDayOffsetMillis(0, truePastMillis)
                    if (dayStart < earliestDayStart) {
                        earliestDayStart = dayStart
                    }
                }
            }
            if (earliestDayStart < startOfToday) {
                historyDays = calendarDaysBetween(earliestDayStart, startOfToday).coerceIn(1, 3650)
            }
        }

        val totalDays = historyDays + safeHorizon
        val cal = java.util.Calendar.getInstance().apply {
            timeInMillis = startOfToday
            if (historyDays > 0) {
                add(java.util.Calendar.DAY_OF_YEAR, -historyDays)
            }
        }
        val dayStarts = LongArray(totalDays)
        val dayStartIndexMap = HashMap<Long, Int>(totalDays * 2)
        for (i in 0 until totalDays) {
            val ms = cal.timeInMillis
            dayStarts[i] = ms
            dayStartIndexMap[ms] = i
            cal.add(java.util.Calendar.DAY_OF_YEAR, 1)
        }
        val timelineStart = dayStarts[0]
        val horizonEndExclusive = cal.timeInMillis

        val bucketLists = Array(totalDays) { ArrayList<SharedWorkItem>() }
        val dottedDays = HashSet<Long>()
        val beyondHorizon = ArrayList<SharedWorkItem>()
        val backlog = ArrayList<SharedWorkItem>()

        for (item in openItems) {
            val anchorMillis = if (keepOverdueOnOriginalDate) {
                val truePastMillis = resolveTruePastDateMillis(item, nowMillis, startOfToday, endOfToday)
                when {
                    truePastMillis in 1L until startOfToday -> truePastMillis
                    item.scheduledStartMillis >= startOfToday -> item.scheduledStartMillis
                    item.scheduledStartMillis <= 0L && item.deadlineMillis >= startOfToday -> item.deadlineMillis
                    item.deadlineMillis in startOfToday..endOfToday -> item.deadlineMillis
                    else -> 0L
                }
            } else {
                when {
                    item.scheduledStartMillis >= startOfToday -> item.scheduledStartMillis
                    item.scheduledStartMillis <= 0L && item.deadlineMillis >= startOfToday -> item.deadlineMillis
                    item.scheduledStartMillis in 1L until startOfToday ||
                        (item.deadlineMillis in 1L until endOfToday) -> {
                        // Overdue items appear under Today in Schedule when keeping overdue grouped in Today
                        startOfToday
                    }
                    else -> 0L
                }
            }

            if (anchorMillis <= 0L) {
                backlog += item
            } else if (anchorMillis >= horizonEndExclusive) {
                beyondHorizon += item
            } else {
                val dayStart = SharedTimeFormatting.startOfDayOffsetMillis(0, anchorMillis)
                val idx = dayStartIndexMap[dayStart]
                if (idx != null) {
                    bucketLists[idx] += item
                    dottedDays += dayStart
                } else if (dayStart < timelineStart) {
                    // Safety fallback if clamped beyond max historical window
                    bucketLists[0] += item
                    dottedDays += dayStarts[0]
                } else {
                    beyondHorizon += item
                }
            }

            // Also mark a dot on the deadline day if it falls inside the displayed timeline
            val dotStartBound = if (keepOverdueOnOriginalDate) timelineStart else startOfToday
            if (item.deadlineMillis in dotStartBound until horizonEndExclusive) {
                dottedDays += SharedTimeFormatting.startOfDayOffsetMillis(0, item.deadlineMillis)
            }
        }

        val itemComparator = compareBy<SharedWorkItem>(
            { if (it.status == "IN_PROGRESS") 0 else if (it.status == "PAUSED") 1 else 2 },
            { if (it.scheduledStartMillis > 0L) it.scheduledStartMillis else Long.MAX_VALUE },
            { -priorityRank(it.priority) },
            { if (it.deadlineMillis > 0L) it.deadlineMillis else Long.MAX_VALUE }
        )

        val days = ArrayList<ContinuousScheduleDay>(totalDays)
        var plannedCount = 0
        var plannedMinutes = 0L
        for (i in 0 until totalDays) {
            val sortedItems = if (bucketLists[i].isEmpty()) {
                emptyList()
            } else {
                bucketLists[i].sortedWith(itemComparator)
            }
            plannedCount += sortedItems.size
            for (it in sortedItems) {
                plannedMinutes += it.totalPomodoroMinutes
            }
            days += ContinuousScheduleDay(
                dayOffset = i - historyDays,
                dayStartMillis = dayStarts[i],
                items = sortedItems
            )
        }

        return ContinuousScheduleTimeline(
            days = days,
            dottedDayStarts = dottedDays,
            beyondHorizonItems = beyondHorizon.sortedWith(itemComparator),
            unscheduledBacklog = backlog.sortedWith(
                compareByDescending<SharedWorkItem> { priorityRank(it.priority) }
                    .thenByDescending { it.createdAtMillis }
            ),
            totalPlannedItems = plannedCount + beyondHorizon.size + backlog.size,
            totalPlannedMinutes = plannedMinutes +
                beyondHorizon.sumOf { it.totalPomodoroMinutes } +
                backlog.sumOf { it.totalPomodoroMinutes },
            todayIndex = historyDays
        )
    }

    private fun resolveTruePastDateMillis(
        item: SharedWorkItem,
        nowMillis: Long,
        startOfToday: Long,
        endOfToday: Long
    ): Long {
        if (item.deadlineMillis in 1L until startOfToday) {
            return item.deadlineMillis
        }
        if (item.scheduledStartMillis in 1L until startOfToday) {
            return item.scheduledStartMillis
        }
        if (item.deadlineMillis in startOfToday until nowMillis && item.scheduledStartMillis <= 0L) {
            return item.deadlineMillis
        }
        return 0L
    }

    private fun calendarDaysBetween(startDayMillis: Long, endDayMillis: Long): Int {
        val cal = java.util.Calendar.getInstance().apply { timeInMillis = startDayMillis }
        var count = 0
        while (cal.timeInMillis < endDayMillis && count < 3650) {
            cal.add(java.util.Calendar.DAY_OF_YEAR, 1)
            count++
        }
        return count
    }

    private fun priorityRank(priority: String): Int = when (priority) {
        "HIGH" -> 3
        "MEDIUM" -> 2
        else -> 1
    }
}

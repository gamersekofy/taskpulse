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

    fun buildTodayAgenda(
        activeWorkItems: List<SharedWorkItem>,
        nowMillis: Long = System.currentTimeMillis()
    ): TodayAgendaBreakdown {
        val startOfToday = SharedTimeFormatting.startOfDayOffsetMillis(0, nowMillis)
        val openItems = activeWorkItems.filter { it.status != "DONE" }

        val overdue = ArrayList<SharedWorkItem>()
        val today = ArrayList<SharedWorkItem>()

        for (item in openItems) {
            val isDeadlineOverdue = item.deadlineMillis in 1L until nowMillis
            val isPastScheduledWithoutFutureDeadline =
                item.deadlineMillis == 0L && item.scheduledStartMillis in 1L until startOfToday

            if (isDeadlineOverdue || isPastScheduledWithoutFutureDeadline) {
                overdue += item
            } else {
                val scheduledToday = item.scheduledStartMillis > 0L &&
                    SharedTimeFormatting.isSameDay(item.scheduledStartMillis, nowMillis)
                val dueToday = item.deadlineMillis > 0L &&
                    SharedTimeFormatting.isSameDay(item.deadlineMillis, nowMillis)
                val activeSession = item.status == "IN_PROGRESS" || item.status == "PAUSED"
                if (scheduledToday || dueToday || activeSession) {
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

    private fun priorityRank(priority: String): Int = when (priority) {
        "HIGH" -> 3
        "MEDIUM" -> 2
        else -> 1
    }
}

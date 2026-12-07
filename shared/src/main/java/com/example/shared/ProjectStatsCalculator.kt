package com.example.shared

/** Per-project rollup used by both the phone and watch dashboard headers. */
data class SharedProjectStats(
    val project: SharedProject,
    val items: List<SharedWorkItem>,
    val doneCount: Int,
    val totalCount: Int,
    val totalProjectedMinutes: Long,
    val completionFraction: Float
)

/**
 * Which item the dashboard treats as "the one currently in focus".
 *
 * Only one item may be running at a time, so a running item always wins. A paused item is
 * surfaced only when nothing is running, so the dashboard never shows two focus cards.
 */
data class SharedFocusSelection(
    val activeRunningItem: SharedWorkItem?,
    val pausedItem: SharedWorkItem?
)

/**
 * Single source of truth for dashboard stat derivation.
 *
 * Previously duplicated between `:app`'s `TaskPulseViewModel` (which also summed elapsed
 * seconds, a phone-only field) and `:wear`'s `WatchSyncCoordinator.buildDashboardFromSnapshot`.
 * Both now delegate here so the two dashboards cannot disagree about progress percentages.
 */
object ProjectStatsCalculator {

    fun compute(
        projects: List<SharedProject>,
        workItems: List<SharedWorkItem>
    ): List<SharedProjectStats> = projects.map { project ->
        val projectItems = workItems.filter { it.projectId == project.id }
        val doneCount = projectItems.count { it.status == "DONE" }
        val totalCount = projectItems.size
        val totalProjected = projectItems.sumOf { it.totalWorkMinutes }
        val completionFraction = if (totalCount == 0) {
            0f
        } else {
            projectItems.sumOf {
                if (it.status == "DONE") 100L else it.progressPercent.coerceIn(0L, 100L)
            }.toFloat() / (totalCount * 100f)
        }
        SharedProjectStats(
            project = project,
            items = projectItems,
            doneCount = doneCount,
            totalCount = totalCount,
            totalProjectedMinutes = totalProjected,
            completionFraction = completionFraction.coerceIn(0f, 1f)
        )
    }

    /**
     * Selects the running item, falling back to a paused one only when nothing is running.
     * If several items claim `IN_PROGRESS` (possible after a cross-device race), the first
     * wins deterministically by list order.
     */
    fun selectFocus(workItems: List<SharedWorkItem>): SharedFocusSelection {
        val active = workItems.firstOrNull { it.status == "IN_PROGRESS" }
        val paused = if (active == null) {
            workItems.firstOrNull { it.status == "PAUSED" }
        } else {
            null
        }
        return SharedFocusSelection(activeRunningItem = active, pausedItem = paused)
    }
}

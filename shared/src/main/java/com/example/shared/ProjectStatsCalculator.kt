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
     * Selects the running item, falling back to the most recently updated paused item only when
     * nothing is running. That prevents an older overdue paused item from jumping back ahead of
     * a task the user just paused.
     */
    fun selectFocus(workItems: List<SharedWorkItem>): SharedFocusSelection {
        val active = workItems
            .filter { it.status == "IN_PROGRESS" }
            .maxByOrNull { it.updatedAtMillis }
        val paused = if (active == null) {
            workItems
                .filter { it.status == "PAUSED" }
                .maxByOrNull { it.updatedAtMillis }
        } else {
            null
        }
        return SharedFocusSelection(activeRunningItem = active, pausedItem = paused)
    }

    /**
     * Curated focus candidate queue capped at [maxCount] open items:
     * 1. Due or scheduled today (most urgent/recent first)
     * 2. Upcoming / unscheduled open tasks
     * 3. Overdue items last (so an old overdue backlog never buries today's work)
     */
    fun selectFocusCandidates(
        workItems: List<SharedWorkItem>,
        nowMillis: Long = System.currentTimeMillis(),
        maxCount: Int = 6,
        includeOverdue: Boolean = true
    ): List<SharedWorkItem> {
        if (maxCount <= 0) return emptyList()
        return workItems
            .asSequence()
            .filter { it.status != "DONE" }
            .filter { includeOverdue || !SharedWorkspaceFilter.isWorkItemOverdue(it, nowMillis) }
            .sortedWith(
                compareBy<SharedWorkItem>(
                    { item ->
                        val isOverdue = SharedWorkspaceFilter.isWorkItemOverdue(item, nowMillis)
                        val isToday = !isOverdue && (
                            (item.deadlineMillis > 0L && SharedTimeFormatting.isSameDay(item.deadlineMillis, nowMillis)) ||
                                (item.scheduledStartMillis > 0L && SharedTimeFormatting.isSameDay(item.scheduledStartMillis, nowMillis))
                            )
                        when {
                            isToday -> 0
                            !isOverdue -> 1
                            else -> 2
                        }
                    },
                    { item ->
                        when (item.status) {
                            "IN_PROGRESS" -> 0
                            "PAUSED" -> 1
                            else -> 2
                        }
                    },
                    { item ->
                        when (item.priority) {
                            "HIGH" -> 0
                            "MEDIUM" -> 1
                            else -> 2
                        }
                    },
                    { item ->
                        if (item.deadlineMillis > 0L) item.deadlineMillis else Long.MAX_VALUE
                    },
                    { item -> -item.updatedAtMillis }
                )
            )
            .take(maxCount)
            .toList()
    }

    /**
     * Picks a candidate uniformly at random from [candidates], excluding [currentId] whenever two
     * or more distinct candidates are available so the user always gets a fresh surprise pick.
     */
    fun <T> pickRandomCandidate(
        candidates: List<T>,
        currentId: String?,
        idSelector: (T) -> String,
        random: kotlin.random.Random = kotlin.random.Random.Default
    ): T? {
        if (candidates.isEmpty()) return null
        if (candidates.size == 1) return candidates.first()
        val pool = if (currentId != null) {
            candidates.filter { idSelector(it) != currentId }.ifEmpty { candidates }
        } else {
            candidates
        }
        return pool[random.nextInt(pool.size)]
    }

    /** Shared primary action label for the media-player task detail card on mobile and Wear OS. */
    fun mediaPlayerPrimaryLabel(isRunning: Boolean, isPaused: Boolean): String = when {
        isRunning -> "Pause"
        isPaused -> "Resume"
        else -> "Focus"
    }
}

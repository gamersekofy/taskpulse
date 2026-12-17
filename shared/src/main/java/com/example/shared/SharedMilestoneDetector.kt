package com.example.shared

enum class CompletionMilestone {
    TODAY_ALL_DONE,
    SERIES_FINISHED,
    PROJECT_ALL_DONE
}

object SharedMilestoneDetector {

    /**
     * Detects whether completing [completedItem] transitions the workspace across a celebration
     * milestone:
     * - [CompletionMilestone.TODAY_ALL_DONE]: Today's remaining open items drop from `> 0` to `0`.
     * - [CompletionMilestone.SERIES_FINISHED]: A recurring item completes without rolling over.
     * - [CompletionMilestone.PROJECT_ALL_DONE]: A non-Inbox project's open items drop from `> 0` to `0`.
     *
     * Returns `null` if [completedItem] was already completed or no milestone boundary was crossed.
     */
    fun detect(
        completedItem: SharedWorkItem,
        allItemsBefore: List<SharedWorkItem>,
        rolledOver: Boolean,
        nowMillis: Long
    ): CompletionMilestone? {
        if (completedItem.status == "DONE") return null

        val updatedItem = if (rolledOver) {
            completedItem.applySessionUpdate(completedItem.rolledOverOrCompletedAt(nowMillis).first)
                .copy(updatedAtMillis = nowMillis)
        } else {
            completedItem.copy(
                status = "DONE",
                progressPercent = 100L,
                sessionStartedAtMillis = 0L,
                updatedAtMillis = nowMillis
            )
        }
        val afterItems = allItemsBefore.map { existing ->
            if (existing.id == completedItem.id) updatedItem else existing
        }

        val todayBefore = TodayProgressCalculator.compute(allItemsBefore, nowMillis)
        val todayAfter = TodayProgressCalculator.compute(afterItems, nowMillis)
        val todayRemainingBefore = (todayBefore.totalCount - todayBefore.doneCount).coerceAtLeast(0)
        val todayRemainingAfter = (todayAfter.totalCount - todayAfter.doneCount).coerceAtLeast(0)
        if (todayRemainingBefore > 0 && todayRemainingAfter == 0) {
            return CompletionMilestone.TODAY_ALL_DONE
        }

        if (!rolledOver && completedItem.isRecurring) {
            return CompletionMilestone.SERIES_FINISHED
        }

        val projectId = completedItem.projectId
        val isInbox = projectId.isBlank() ||
            projectId == SharedRecurrenceEngine.INBOX_PROJECT_ID ||
            projectId == SharedRecurrenceEngine.INBOX_ROUTE_ID
        if (!rolledOver && !isInbox) {
            val openBefore = allItemsBefore.count { it.projectId == projectId && it.status != "DONE" }
            val openAfter = afterItems.count { it.projectId == projectId && it.status != "DONE" }
            if (openBefore > 0 && openAfter == 0) {
                return CompletionMilestone.PROJECT_ALL_DONE
            }
        }

        return null
    }
}

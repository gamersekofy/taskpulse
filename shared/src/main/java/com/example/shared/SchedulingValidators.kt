package com.example.shared

data class DeadlineWarning(
    val exceedsItemDeadline: Boolean,
    val exceedsProjectDeadline: Boolean,
    val message: String
)

data class SlotOverlapWarning(
    val overlappingTitles: List<String>,
    val message: String
)

object SchedulingValidators {

    /**
     * Checks whether the proposed scheduled work window (or 11:59 PM day-only anchor)
     * finishes after the work item's deadline or parent project's deadline.
     */
    fun validateDeadlineConflict(
        scheduledStartMillis: Long,
        scheduleHasTime: Boolean,
        totalDurationMinutes: Long,
        itemDeadlineMillis: Long,
        itemDeadlineHasTime: Boolean = false,
        projectDeadlineMillis: Long,
        is24Hour: Boolean = false
    ): DeadlineWarning? {
        if (scheduledStartMillis <= 0L) return null

        val effectiveEndMillis = if (scheduleHasTime) {
            scheduledStartMillis + totalDurationMinutes.coerceAtLeast(1L) * 60_000L
        } else {
            SharedTimeFormatting.endOfDayForMillis(scheduledStartMillis)
        }

        val exceedsItem = if (itemDeadlineMillis <= 0L) {
            false
        } else if (!itemDeadlineHasTime) {
            // Day-only ("Anytime") deadline: allow scheduling anywhere on the same calendar day
            // (and earlier days). Warn only if the scheduled window lands on or runs into a later day.
            val deadlineDayEnd = SharedTimeFormatting.endOfDayForMillis(itemDeadlineMillis)
            val startsSameDay = SharedTimeFormatting.isSameDay(scheduledStartMillis, itemDeadlineMillis)
            val endsPastDeadlineDay = effectiveEndMillis > deadlineDayEnd
            if (startsSameDay) {
                // Allow any same-day start (even a block running late evening on the same day).
                false
            } else {
                endsPastDeadlineDay
            }
        } else {
            effectiveEndMillis > itemDeadlineMillis
        }

        val exceedsProject = projectDeadlineMillis > 0L && effectiveEndMillis > projectDeadlineMillis

        if (!exceedsItem && !exceedsProject) return null

        val msg = when {
            exceedsItem && exceedsProject -> {
                val itemStr = SharedTimeFormatting.formatDateTime(itemDeadlineMillis, hasTime = itemDeadlineHasTime, is24Hour = is24Hour)
                val projStr = SharedTimeFormatting.formatDateTime(projectDeadlineMillis, hasTime = true, is24Hour = is24Hour)
                "Planned work finishes after both this item's deadline ($itemStr) and the project deadline ($projStr). You can still save if intentional."
            }
            exceedsItem -> {
                val itemStr = SharedTimeFormatting.formatDateTime(itemDeadlineMillis, hasTime = itemDeadlineHasTime, is24Hour = is24Hour)
                if (scheduleHasTime) {
                    "Planned work window finishes after the item deadline ($itemStr). You can still save if intentional."
                } else {
                    "Planned day finishes after the item deadline ($itemStr). Pick an earlier day or specific time if needed."
                }
            }
            else -> {
                val projStr = SharedTimeFormatting.formatDateTime(projectDeadlineMillis, hasTime = true, is24Hour = is24Hour)
                "Planned work extends past the parent project's deadline ($projStr). You can still save if intentional."
            }
        }

        return DeadlineWarning(
            exceedsItemDeadline = exceedsItem,
            exceedsProjectDeadline = exceedsProject,
            message = msg
        )
    }

    /**
     * Finds non-done active items whose exact scheduled window overlaps the candidate window.
     * Day-only items (scheduleHasTime = false) do not trigger clock-hour overlap warnings.
     */
    fun findSlotOverlaps(
        candidateId: String?,
        scheduledStartMillis: Long,
        scheduleHasTime: Boolean,
        totalDurationMinutes: Long,
        existingItems: List<SharedWorkItem>,
        nowMillis: Long = System.currentTimeMillis(),
        is24Hour: Boolean = false
    ): SlotOverlapWarning? {
        if (scheduledStartMillis <= 0L || !scheduleHasTime) return null

        val candStart = scheduledStartMillis
        val candEnd = scheduledStartMillis + totalDurationMinutes.coerceAtLeast(1L) * 60_000L

        val overlapping = existingItems.filter { item ->
            item.id != candidateId &&
                item.status != "DONE" &&
                item.scheduledStartMillis > 0L &&
                item.scheduleHasTime
        }.filter { other ->
            val otherStart = other.scheduledStartMillis
            val otherEnd = other.scheduledStartMillis + other.totalPomodoroMinutes.coerceAtLeast(1L) * 60_000L
            candStart < otherEnd && otherStart < candEnd
        }.sortedBy { it.scheduledStartMillis }

        if (overlapping.isEmpty()) return null

        val previewList = overlapping.take(2).joinToString(", ") { other ->
            val timeStr = SharedTimeFormatting.formatTimeOnly(other.scheduledStartMillis, is24Hour = is24Hour)
            val endStr = SharedTimeFormatting.formatTimeOnly(
                other.scheduledStartMillis + other.totalPomodoroMinutes.coerceAtLeast(1L) * 60_000L,
                is24Hour = is24Hour
            )
            "\"${other.title}\" ($timeStr–$endStr)"
        }
        val extraCount = overlapping.size - 2
        val suffix = if (extraCount > 0) " + $extraCount more" else ""

        return SlotOverlapWarning(
            overlappingTitles = overlapping.map { it.title },
            message = "Overlaps with $previewList$suffix. You can still save if you want concurrent blocks."
        )
    }
}

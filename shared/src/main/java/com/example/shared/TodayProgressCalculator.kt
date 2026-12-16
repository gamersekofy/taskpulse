package com.example.shared

data class TodayProgressSummary(
    val totalCount: Int,
    val doneCount: Int,
    val completionRatio: Float,
    val plannedMinutesLeft: Long,
    val focusedTodayMinutes: Long,
    val todayItems: List<SharedWorkItem>
)

object TodayProgressCalculator {

    /**
     * Scopes Today's Progress strictly to Today's cohort:
     * - Open items scheduled for today or with a deadline today (plus any actively running/paused session).
     * - Completed items that were scheduled for today, due today, or completed today (updatedAtMillis today).
     * Historical completed tasks from prior days and future tasks scheduled for later days are excluded.
     */
    fun compute(
        workItems: List<SharedWorkItem>,
        nowMillis: Long = System.currentTimeMillis()
    ): TodayProgressSummary {
        val todayCohort = workItems.filter { item ->
            val scheduledToday = item.scheduledStartMillis > 0L &&
                SharedTimeFormatting.isSameDay(item.scheduledStartMillis, nowMillis)
            val dueToday = item.deadlineMillis > 0L &&
                SharedTimeFormatting.isSameDay(item.deadlineMillis, nowMillis)
            val isDone = item.status == "DONE"
            val updatedToday = item.updatedAtMillis > 0L &&
                SharedTimeFormatting.isSameDay(item.updatedAtMillis, nowMillis)
            val activeSession = item.status == "IN_PROGRESS" || item.status == "PAUSED"

            if (isDone) {
                scheduledToday || dueToday || updatedToday
            } else {
                scheduledToday || dueToday || activeSession
            }
        }.sortedWith(
            compareBy<SharedWorkItem>(
                { it.status == "DONE" },
                { if (it.status == "IN_PROGRESS") 0 else if (it.status == "PAUSED") 1 else 2 },
                { if (it.scheduledStartMillis > 0L) it.scheduledStartMillis else Long.MAX_VALUE },
                { if (it.deadlineMillis > 0L) it.deadlineMillis else Long.MAX_VALUE }
            )
        )

        val totalCount = todayCohort.size
        val doneCount = todayCohort.count { it.status == "DONE" }
        val ratio = if (totalCount == 0) 0f else (doneCount.toFloat() / totalCount.toFloat()).coerceIn(0f, 1f)
        val plannedMinutesLeft = todayCohort
            .filter { it.status != "DONE" }
            .sumOf { item ->
                val remainingSeconds = (item.totalWorkMinutes * 60L - item.liveElapsedSeconds(nowMillis))
                    .coerceAtLeast(0L)
                (remainingSeconds + 59L) / 60L
            }
        val focusedTodayMinutes = todayCohort.sumOf { it.liveElapsedSeconds(nowMillis) } / 60L

        return TodayProgressSummary(
            totalCount = totalCount,
            doneCount = doneCount,
            completionRatio = ratio,
            plannedMinutesLeft = plannedMinutesLeft,
            focusedTodayMinutes = focusedTodayMinutes,
            todayItems = todayCohort
        )
    }
}

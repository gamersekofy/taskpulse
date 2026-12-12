package com.example.shared

import java.util.Calendar
import java.util.TimeZone

data class RecurrenceRolloverOutcome(
    val nextScheduledStartMillis: Long,
    val nextCompletedCount: Long,
    val seriesFinished: Boolean
)

object SharedRecurrenceEngine {
    const val INBOX_PROJECT_ID = ""
    const val INBOX_ROUTE_ID = "__INBOX__"
    const val INBOX_DISPLAY_NAME = "Inbox"
    const val INBOX_FILTER_KEY = "__INBOX__"

    const val RECURRENCE_NONE = "NONE"
    const val RECURRENCE_WEEKLY_DAYS = "WEEKLY_DAYS"
    const val RECURRENCE_INTERVAL_DAYS = "INTERVAL_DAYS"

    const val MAX_REPEAT_COUNT = 365L
    const val MAX_END_AFTER_DAYS = 3650L

    const val BIT_MON = 1L shl 0
    const val BIT_TUE = 1L shl 1
    const val BIT_WED = 1L shl 2
    const val BIT_THU = 1L shl 3
    const val BIT_FRI = 1L shl 4
    const val BIT_SAT = 1L shl 5
    const val BIT_SUN = 1L shl 6

    const val ALL_DAYS_MASK = 0b1111111L
    const val WEEKDAYS_MASK = BIT_MON or BIT_TUE or BIT_WED or BIT_THU or BIT_FRI
    const val WEEKENDS_MASK = BIT_SAT or BIT_SUN

    val dayBits = listOf(BIT_MON, BIT_TUE, BIT_WED, BIT_THU, BIT_FRI, BIT_SAT, BIT_SUN)
    val dayLabelsShort = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")

    fun calendarDayToBit(calDay: Int): Long = when (calDay) {
        Calendar.MONDAY -> BIT_MON
        Calendar.TUESDAY -> BIT_TUE
        Calendar.WEDNESDAY -> BIT_WED
        Calendar.THURSDAY -> BIT_THU
        Calendar.FRIDAY -> BIT_FRI
        Calendar.SATURDAY -> BIT_SAT
        Calendar.SUNDAY -> BIT_SUN
        else -> 0L
    }

    fun isDaySelected(mask: Long, dayIndex: Int): Boolean {
        val bit = dayBits.getOrNull(dayIndex) ?: return false
        return (mask and bit) != 0L
    }

    fun toggleDayBit(mask: Long, dayIndex: Int): Long {
        val bit = dayBits.getOrNull(dayIndex) ?: return mask
        return (mask and ALL_DAYS_MASK) xor bit
    }

    fun sanitizeType(raw: String): String = when (raw) {
        RECURRENCE_WEEKLY_DAYS -> RECURRENCE_WEEKLY_DAYS
        RECURRENCE_INTERVAL_DAYS -> RECURRENCE_INTERVAL_DAYS
        else -> RECURRENCE_NONE
    }

    fun sanitizeMask(mask: Long): Long = mask and ALL_DAYS_MASK

    fun sanitizeInterval(intervalDays: Long): Long = intervalDays.coerceIn(1L, 365L)

    fun sanitizeMaxCount(maxCount: Long): Long = maxCount.coerceIn(0L, MAX_REPEAT_COUNT)

    fun sanitizeCompletedCount(completedCount: Long): Long = completedCount.coerceIn(0L, MAX_REPEAT_COUNT)

    fun sanitizeEndAfterDays(endAfterDays: Long): Long = endAfterDays.coerceIn(0L, MAX_END_AFTER_DAYS)

    fun isRecurring(
        recurrenceType: String,
        recurrenceDaysMask: Long,
        recurrenceIntervalDays: Long
    ): Boolean = when (recurrenceType) {
        RECURRENCE_WEEKLY_DAYS -> (recurrenceDaysMask and ALL_DAYS_MASK) != 0L
        RECURRENCE_INTERVAL_DAYS -> recurrenceIntervalDays >= 1L
        else -> false
    }

    fun hasAnyRecurrenceBound(
        deadlineMillis: Long,
        recurrenceMaxCount: Long,
        recurrenceEndAfterDays: Long
    ): Boolean = deadlineMillis > 0L || recurrenceMaxCount > 0L || recurrenceEndAfterDays > 0L

    fun formatSummaryLabel(
        recurrenceType: String,
        recurrenceDaysMask: Long,
        recurrenceIntervalDays: Long
    ): String {
        if (!isRecurring(recurrenceType, recurrenceDaysMask, recurrenceIntervalDays)) {
            return "One time"
        }
        return when (recurrenceType) {
            RECURRENCE_INTERVAL_DAYS -> {
                val safeInterval = sanitizeInterval(recurrenceIntervalDays)
                if (safeInterval == 1L) "Daily" else "Every $safeInterval days"
            }
            RECURRENCE_WEEKLY_DAYS -> {
                val masked = sanitizeMask(recurrenceDaysMask)
                when (masked) {
                    ALL_DAYS_MASK -> "Daily"
                    WEEKDAYS_MASK -> "Weekdays"
                    WEEKENDS_MASK -> "Weekends"
                    else -> dayBits.mapIndexedNotNull { idx, bit ->
                        if ((masked and bit) != 0L) dayLabelsShort[idx] else null
                    }.joinToString(", ").ifEmpty { "One time" }
                }
            }
            else -> "One time"
        }
    }

    fun formatBoundBadgeLabel(
        status: String,
        recurrenceType: String,
        recurrenceDaysMask: Long,
        recurrenceIntervalDays: Long,
        recurrenceMaxCount: Long,
        recurrenceCompletedCount: Long,
        recurrenceEndAfterDays: Long,
        recurrenceEndAnchorMillis: Long,
        recurrenceSeriesFinished: Boolean
    ): String? {
        if (!isRecurring(recurrenceType, recurrenceDaysMask, recurrenceIntervalDays)) {
            return null
        }
        val safeMax = sanitizeMaxCount(recurrenceMaxCount)
        val safeCompleted = sanitizeCompletedCount(recurrenceCompletedCount)
        val safeDays = sanitizeEndAfterDays(recurrenceEndAfterDays)
        if (recurrenceSeriesFinished || (status == "DONE" && (safeMax > 0L || safeDays > 0L))) {
            return if (safeMax > 0L) {
                "Series finished ($safeCompleted/$safeMax)"
            } else {
                "Series finished"
            }
        }
        if (safeMax > 0L && safeDays > 0L) {
            return "$safeCompleted/$safeMax • ${safeDays}d limit"
        }
        if (safeMax > 0L) {
            return "$safeCompleted/$safeMax done"
        }
        if (safeDays > 0L) {
            if (recurrenceEndAnchorMillis > 0L) {
                val cutoff = computeDaySpanCutoffDayStart(recurrenceEndAnchorMillis, safeDays)
                val nowDay = startOfDayMillis(System.currentTimeMillis(), TimeZone.getDefault())
                return if (cutoff >= nowDay) {
                    "Until ${SharedTimeFormatting.formatRelativeDay(cutoff, nowDay)}"
                } else {
                    "${safeDays}d limit"
                }
            }
            return "${safeDays}d limit"
        }
        return null
    }

    fun initialOccurrenceMillis(
        recurrenceType: String,
        recurrenceDaysMask: Long,
        recurrenceIntervalDays: Long,
        nowMillis: Long
    ): Long {
        val tz = TimeZone.getDefault()
        val cal = Calendar.getInstance(tz).apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 0)
        }
        if (recurrenceType == RECURRENCE_WEEKLY_DAYS) {
            val mask = sanitizeMask(recurrenceDaysMask)
            if (mask != 0L) {
                for (offset in 0..6) {
                    val probe = (cal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, offset) }
                    val bit = calendarDayToBit(probe.get(Calendar.DAY_OF_WEEK))
                    if ((mask and bit) != 0L) {
                        return probe.timeInMillis
                    }
                }
            }
        }
        return cal.timeInMillis
    }

    fun nextOccurrenceMillis(
        anchorMillis: Long,
        hasTime: Boolean,
        recurrenceType: String,
        recurrenceDaysMask: Long,
        recurrenceIntervalDays: Long,
        nowMillis: Long
    ): Long {
        val tz = TimeZone.getDefault()
        val nowDayStart = startOfDayMillis(nowMillis, tz)
        val anchorDayStart = if (anchorMillis > 0L) startOfDayMillis(anchorMillis, tz) else nowDayStart

        val baseCal = Calendar.getInstance(tz).apply {
            timeInMillis = if (anchorMillis > 0L && anchorDayStart > nowDayStart) {
                anchorMillis
            } else {
                nowMillis
            }
            if (anchorMillis > 0L && hasTime) {
                val src = Calendar.getInstance(tz).apply { timeInMillis = anchorMillis }
                set(Calendar.HOUR_OF_DAY, src.get(Calendar.HOUR_OF_DAY))
                set(Calendar.MINUTE, src.get(Calendar.MINUTE))
                set(Calendar.SECOND, src.get(Calendar.SECOND))
                set(Calendar.MILLISECOND, 0)
            } else {
                set(Calendar.HOUR_OF_DAY, 23)
                set(Calendar.MINUTE, 59)
                set(Calendar.SECOND, 59)
                set(Calendar.MILLISECOND, 0)
            }
        }

        return when (recurrenceType) {
            RECURRENCE_WEEKLY_DAYS -> {
                val mask = sanitizeMask(recurrenceDaysMask)
                if (mask == 0L) {
                    baseCal.add(Calendar.DAY_OF_YEAR, 1)
                    baseCal.timeInMillis
                } else {
                    var foundMillis = baseCal.timeInMillis
                    for (offset in 1..7) {
                        val candidate = (baseCal.clone() as Calendar).apply {
                            add(Calendar.DAY_OF_YEAR, offset)
                        }
                        val bit = calendarDayToBit(candidate.get(Calendar.DAY_OF_WEEK))
                        if ((mask and bit) != 0L) {
                            foundMillis = candidate.timeInMillis
                            break
                        }
                    }
                    foundMillis
                }
            }
            RECURRENCE_INTERVAL_DAYS -> {
                val interval = sanitizeInterval(recurrenceIntervalDays).toInt()
                baseCal.add(Calendar.DAY_OF_YEAR, interval)
                baseCal.timeInMillis
            }
            else -> baseCal.timeInMillis
        }
    }

    fun resolveEndAnchorMillis(
        explicitAnchorMillis: Long,
        scheduledStartMillis: Long,
        nowMillis: Long
    ): Long {
        val tz = TimeZone.getDefault()
        val base = when {
            explicitAnchorMillis > 0L -> explicitAnchorMillis
            scheduledStartMillis > 0L -> scheduledStartMillis
            else -> nowMillis
        }
        return startOfDayMillis(base, tz)
    }

    fun computeDaySpanCutoffDayStart(
        anchorMillis: Long,
        endAfterDays: Long
    ): Long {
        val safeDays = sanitizeEndAfterDays(endAfterDays).coerceAtLeast(1L)
        val tz = TimeZone.getDefault()
        val anchorDay = startOfDayMillis(anchorMillis, tz)
        return Calendar.getInstance(tz).apply {
            timeInMillis = anchorDay
            add(Calendar.DAY_OF_YEAR, (safeDays - 1L).toInt())
        }.timeInMillis
    }

    fun nextOccurrenceExceedsDeadline(
        nextStartMillis: Long,
        scheduleHasTime: Boolean,
        deadlineMillis: Long,
        deadlineHasTime: Boolean
    ): Boolean {
        if (deadlineMillis <= 0L || nextStartMillis <= 0L) return false
        val tz = TimeZone.getDefault()
        if (!scheduleHasTime || !deadlineHasTime) {
            return startOfDayMillis(nextStartMillis, tz) > startOfDayMillis(deadlineMillis, tz)
        }
        return nextStartMillis > deadlineMillis
    }

    fun nextOccurrenceExceedsDaySpan(
        nextStartMillis: Long,
        endAfterDays: Long,
        anchorMillis: Long
    ): Boolean {
        val safeDays = sanitizeEndAfterDays(endAfterDays)
        if (safeDays <= 0L || nextStartMillis <= 0L) return false
        val tz = TimeZone.getDefault()
        val resolvedAnchor = if (anchorMillis > 0L) anchorMillis else nextStartMillis
        val cutoffDayStart = computeDaySpanCutoffDayStart(resolvedAnchor, safeDays)
        return startOfDayMillis(nextStartMillis, tz) > cutoffDayStart
    }

    /**
     * Evaluates recurring task completion under the fixed-deadline + dual-limit ("whichever comes
     * first") model:
     * - Recurrence applies strictly to "When I Want to Work" (`scheduledStartMillis`); deadlines
     *   never roll forward.
     * - If the next occurrence exceeds the fixed deadline, hits `recurrenceMaxCount`, or lands
     *   beyond `recurrenceEndAfterDays` from `recurrenceEndAnchorMillis`, the series finishes.
     */
    fun evaluateCompletionRollover(
        scheduledStartMillis: Long,
        scheduleHasTime: Boolean,
        deadlineMillis: Long,
        deadlineHasTime: Boolean,
        recurrenceType: String,
        recurrenceDaysMask: Long,
        recurrenceIntervalDays: Long,
        recurrenceMaxCount: Long,
        recurrenceCompletedCount: Long,
        recurrenceEndAfterDays: Long,
        recurrenceEndAnchorMillis: Long,
        nowMillis: Long
    ): RecurrenceRolloverOutcome {
        val nextStart = if (scheduledStartMillis > 0L || deadlineMillis <= 0L) {
            nextOccurrenceMillis(
                anchorMillis = scheduledStartMillis,
                hasTime = scheduleHasTime,
                recurrenceType = recurrenceType,
                recurrenceDaysMask = recurrenceDaysMask,
                recurrenceIntervalDays = recurrenceIntervalDays,
                nowMillis = nowMillis
            )
        } else {
            nextOccurrenceMillis(
                anchorMillis = nowMillis,
                hasTime = scheduleHasTime,
                recurrenceType = recurrenceType,
                recurrenceDaysMask = recurrenceDaysMask,
                recurrenceIntervalDays = recurrenceIntervalDays,
                nowMillis = nowMillis
            )
        }

        val safeMax = sanitizeMaxCount(recurrenceMaxCount)
        val nextCompleted = (sanitizeCompletedCount(recurrenceCompletedCount) + 1L).coerceAtMost(MAX_REPEAT_COUNT)
        val safeDays = sanitizeEndAfterDays(recurrenceEndAfterDays)
        val effectiveAnchor = if (safeDays > 0L) {
            resolveEndAnchorMillis(recurrenceEndAnchorMillis, scheduledStartMillis, nowMillis)
        } else {
            recurrenceEndAnchorMillis
        }

        val hitCountLimit = safeMax > 0L && nextCompleted >= safeMax
        val hitDeadlineLimit = nextOccurrenceExceedsDeadline(
            nextStartMillis = nextStart,
            scheduleHasTime = scheduleHasTime,
            deadlineMillis = deadlineMillis,
            deadlineHasTime = deadlineHasTime
        )
        val hitDaySpanLimit = nextOccurrenceExceedsDaySpan(
            nextStartMillis = nextStart,
            endAfterDays = safeDays,
            anchorMillis = effectiveAnchor
        )

        val finished = hitCountLimit || hitDeadlineLimit || hitDaySpanLimit
        return RecurrenceRolloverOutcome(
            nextScheduledStartMillis = nextStart.coerceAtLeast(0L),
            nextCompletedCount = nextCompleted,
            seriesFinished = finished
        )
    }

    private fun startOfDayMillis(millis: Long, tz: TimeZone): Long =
        Calendar.getInstance(tz).apply {
            timeInMillis = millis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
}

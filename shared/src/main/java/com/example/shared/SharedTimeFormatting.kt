package com.example.shared

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

enum class SharedDeadlineUrgency {
    NONE,
    DONE,
    COMFORTABLE,
    UPCOMING,
    SOON,
    CRITICAL,
    OVERDUE
}

data class SharedDeadlineDisplay(
    val label: String,
    val urgency: SharedDeadlineUrgency
)

object SharedTimeFormatting {

    fun formatDurationClock(totalSeconds: Long): String {
        val safe = totalSeconds.coerceAtLeast(0L)
        val hours = safe / 3600L
        val minutes = (safe % 3600L) / 60L
        val seconds = safe % 60L
        return if (hours > 0L) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%02d:%02d", minutes, seconds)
        }
    }

    fun formatMinutesCompact(minutes: Long): String {
        val safe = minutes.coerceAtLeast(0L)
        val h = safe / 60L
        val m = safe % 60L
        return when {
            h > 0L && m > 0L -> "${h}h ${m}m"
            h > 0L -> "${h}h"
            else -> "${m}m"
        }
    }

    fun formatLiveChipText(
        remainingSeconds: Long,
        overtimeSeconds: Long,
        isPaused: Boolean,
        isBreak: Boolean = false
    ): String {
        if (isPaused) return "Paused"
        if (overtimeSeconds > 0L) {
            val mins = (overtimeSeconds / 60L).coerceAtLeast(1L)
            return if (mins >= 60L) "+${mins / 60L}h" else "+${mins}m"
        }
        val prefix = if (isBreak) "R " else ""
        val core = when {
            remainingSeconds >= 3600L -> "${remainingSeconds / 3600L}h${(remainingSeconds % 3600L) / 60L}m"
            remainingSeconds >= 60L -> "${(remainingSeconds + 59L) / 60L}m"
            else -> "${remainingSeconds}s"
        }
        return "$prefix$core".take(6)
    }

    fun formatTimeOnly(millis: Long, is24Hour: Boolean = false): String {
        val pattern = if (is24Hour) "HH:mm" else "h:mm a"
        return SimpleDateFormat(pattern, Locale.getDefault()).format(Date(millis))
    }

    fun formatDeadlineCountdown(
        deadlineMillis: Long,
        nowMillis: Long,
        isDone: Boolean,
        is24Hour: Boolean = false
    ): SharedDeadlineDisplay {
        if (deadlineMillis <= 0L) {
            return SharedDeadlineDisplay("No deadline", SharedDeadlineUrgency.NONE)
        }
        if (isDone) {
            return SharedDeadlineDisplay("Completed", SharedDeadlineUrgency.DONE)
        }
        val diffMillis = deadlineMillis - nowMillis
        if (diffMillis <= 0L) {
            val overdueSec = (-diffMillis) / 1000L
            val label = when {
                overdueSec < 60L -> "Overdue just now"
                overdueSec < 3600L -> "Overdue ${overdueSec / 60L}m"
                overdueSec < 86400L -> "Overdue ${overdueSec / 3600L}h ${(overdueSec % 3600L) / 60L}m"
                else -> "Overdue ${overdueSec / 86400L}d"
            }
            return SharedDeadlineDisplay(label, SharedDeadlineUrgency.OVERDUE)
        }

        val sec = diffMillis / 1000L
        return when {
            sec < 3600L -> {
                val mins = (sec / 60L).coerceAtLeast(1L)
                SharedDeadlineDisplay("Due in ${mins}m", SharedDeadlineUrgency.CRITICAL)
            }
            sec < 6 * 3600L -> {
                val hrs = sec / 3600L
                val mins = (sec % 3600L) / 60L
                SharedDeadlineDisplay("Due in ${hrs}h ${mins}m", SharedDeadlineUrgency.SOON)
            }
            sec < 86400L -> {
                val hrs = sec / 3600L
                SharedDeadlineDisplay("Due in ${hrs}h", SharedDeadlineUrgency.SOON)
            }
            else -> {
                val days = sec / 86400L
                val dateFmt = SimpleDateFormat(
                    if (is24Hour) "MMM d, HH:mm" else "MMM d, h:mm a",
                    Locale.getDefault()
                )
                val urgency = if (days <= 2L) SharedDeadlineUrgency.UPCOMING else SharedDeadlineUrgency.COMFORTABLE
                SharedDeadlineDisplay("Due ${dateFmt.format(Date(deadlineMillis))}", urgency)
            }
        }
    }

    fun formatScheduleWindow(
        startMillis: Long,
        durationMinutes: Long,
        nowMillis: Long,
        scheduleHasTime: Boolean = true,
        is24Hour: Boolean = false
    ): String {
        if (startMillis <= 0L) return "Unscheduled • ${formatMinutesCompact(durationMinutes)}"
        val dayLabel = formatRelativeDay(startMillis, nowMillis)
        if (!scheduleHasTime) {
            return "$dayLabel • Anytime"
        }
        val endMillis = startMillis + durationMinutes * 60_000L
        val timeFmt = SimpleDateFormat(if (is24Hour) "HH:mm" else "h:mm a", Locale.getDefault())
        return "$dayLabel, ${timeFmt.format(Date(startMillis))} – ${timeFmt.format(Date(endMillis))}"
    }

    /**
     * Absolute date/time label, e.g. `Sun, Dec 7, 2025 • 5:30 PM`.
     *
     * The year is included: without it a deadline set for next year is indistinguishable from
     * one set this year, which made custom due dates look like "today".
     */
    fun formatDateTime(
        millis: Long,
        hasTime: Boolean = true,
        is24Hour: Boolean = false
    ): String {
        if (millis <= 0L) return "Not set"
        val pattern = when {
            !hasTime -> "EEE, MMM d, yyyy • 'Anytime'"
            is24Hour -> "EEE, MMM d, yyyy • HH:mm"
            else -> "EEE, MMM d, yyyy • h:mm a"
        }
        return SimpleDateFormat(pattern, Locale.getDefault()).format(Date(millis))
    }

    fun formatRelativeDay(targetMillis: Long, nowMillis: Long): String {
        val targetCal = Calendar.getInstance().apply { timeInMillis = targetMillis }
        val nowCal = Calendar.getInstance().apply { timeInMillis = nowMillis }

        val targetDay = targetCal.get(Calendar.DAY_OF_YEAR)
        val targetYear = targetCal.get(Calendar.YEAR)
        val nowDay = nowCal.get(Calendar.DAY_OF_YEAR)
        val nowYear = nowCal.get(Calendar.YEAR)

        if (targetYear == nowYear && targetDay == nowDay) return "Today"

        val tomorrowCal = (nowCal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, 1) }
        if (targetYear == tomorrowCal.get(Calendar.YEAR) && targetDay == tomorrowCal.get(Calendar.DAY_OF_YEAR)) {
            return "Tomorrow"
        }

        val yesterdayCal = (nowCal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -1) }
        if (targetYear == yesterdayCal.get(Calendar.YEAR) && targetDay == yesterdayCal.get(Calendar.DAY_OF_YEAR)) {
            return "Yesterday"
        }

        return SimpleDateFormat("EEE, MMM d", Locale.getDefault()).format(Date(targetMillis))
    }

    fun isSameDay(aMillis: Long, bMillis: Long): Boolean {
        if (aMillis <= 0L || bMillis <= 0L) return false
        val calA = Calendar.getInstance().apply { timeInMillis = aMillis }
        val calB = Calendar.getInstance().apply { timeInMillis = bMillis }
        return calA.get(Calendar.YEAR) == calB.get(Calendar.YEAR) &&
            calA.get(Calendar.DAY_OF_YEAR) == calB.get(Calendar.DAY_OF_YEAR)
    }

    fun endOfDayForMillis(dayMillis: Long): Long {
        return Calendar.getInstance().apply {
            timeInMillis = dayMillis
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    fun endOfDayOffsetMillis(daysAhead: Int, nowMillis: Long = System.currentTimeMillis()): Long {
        return Calendar.getInstance().apply {
            timeInMillis = nowMillis
            add(Calendar.DAY_OF_YEAR, daysAhead)
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    fun tonightAt20Millis(nowMillis: Long = System.currentTimeMillis()): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, 20)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (cal.timeInMillis <= nowMillis) {
            cal.add(Calendar.DAY_OF_YEAR, 1)
        }
        return cal.timeInMillis
    }

    fun tomorrowAt9Millis(nowMillis: Long = System.currentTimeMillis()): Long {
        return Calendar.getInstance().apply {
            timeInMillis = nowMillis
            add(Calendar.DAY_OF_YEAR, 1)
            set(Calendar.HOUR_OF_DAY, 9)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }
}

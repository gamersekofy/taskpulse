package com.example.shared

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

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

    private val dateFormatCache = object : ThreadLocal<HashMap<Pair<String, Locale>, SimpleDateFormat>>() {
        override fun initialValue(): HashMap<Pair<String, Locale>, SimpleDateFormat> = HashMap(8)
    }

    private val scratchCalA = ThreadLocal.withInitial { Calendar.getInstance() }
    private val scratchCalB = ThreadLocal.withInitial { Calendar.getInstance() }

    private fun cachedFormat(pattern: String): SimpleDateFormat {
        val locale = Locale.getDefault()
        val map = dateFormatCache.get()!!
        val key = pattern to locale
        val fmt = map[key] ?: SimpleDateFormat(pattern, locale).also { map[key] = it }
        fmt.timeZone = TimeZone.getDefault()
        return fmt
    }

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
        return cachedFormat(pattern).format(Date(millis))
    }

    fun isEndOfDayAnchor(millis: Long): Boolean {
        if (millis <= 0L) return false
        val cal = scratchCalA.get()!!.apply {
            timeZone = TimeZone.getDefault()
            timeInMillis = millis
        }
        return cal.get(Calendar.HOUR_OF_DAY) == 23 &&
            cal.get(Calendar.MINUTE) == 59 &&
            cal.get(Calendar.SECOND) >= 58
    }

    fun formatDeadlineCountdown(
        deadlineMillis: Long,
        nowMillis: Long,
        isDone: Boolean,
        is24Hour: Boolean = false,
        hasTime: Boolean = !isEndOfDayAnchor(deadlineMillis)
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
        if (!hasTime) {
            val days = sec / 86400L
            return when {
                isSameDay(deadlineMillis, nowMillis) ->
                    SharedDeadlineDisplay("Due Today", SharedDeadlineUrgency.SOON)
                isSameDay(deadlineMillis, startOfDayOffsetMillis(1, nowMillis)) ->
                    SharedDeadlineDisplay("Due Tomorrow", SharedDeadlineUrgency.UPCOMING)
                else -> {
                    val dateFmt = cachedFormat("MMM d")
                    val urgency = if (days <= 2L) SharedDeadlineUrgency.UPCOMING else SharedDeadlineUrgency.COMFORTABLE
                    SharedDeadlineDisplay("Due ${dateFmt.format(Date(deadlineMillis))}", urgency)
                }
            }
        }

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
                val dateFmt = cachedFormat(if (is24Hour) "MMM d, HH:mm" else "MMM d, h:mm a")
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
        val timeFmt = cachedFormat(if (is24Hour) "HH:mm" else "h:mm a")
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
        return cachedFormat(pattern).format(Date(millis))
    }

    fun formatRelativeDay(targetMillis: Long, nowMillis: Long): String {
        val tz = TimeZone.getDefault()
        val targetCal = scratchCalA.get()!!.apply {
            timeZone = tz
            timeInMillis = targetMillis
        }
        val nowCal = scratchCalB.get()!!.apply {
            timeZone = tz
            timeInMillis = nowMillis
        }

        val targetDay = targetCal.get(Calendar.DAY_OF_YEAR)
        val targetYear = targetCal.get(Calendar.YEAR)
        val nowDay = nowCal.get(Calendar.DAY_OF_YEAR)
        val nowYear = nowCal.get(Calendar.YEAR)

        if (targetYear == nowYear && targetDay == nowDay) return "Today"

        nowCal.add(Calendar.DAY_OF_YEAR, 1)
        if (targetYear == nowCal.get(Calendar.YEAR) && targetDay == nowCal.get(Calendar.DAY_OF_YEAR)) {
            return "Tomorrow"
        }

        nowCal.add(Calendar.DAY_OF_YEAR, -2)
        if (targetYear == nowCal.get(Calendar.YEAR) && targetDay == nowCal.get(Calendar.DAY_OF_YEAR)) {
            return "Yesterday"
        }

        return cachedFormat("EEE, MMM d").format(Date(targetMillis))
    }

    fun isSameDay(aMillis: Long, bMillis: Long): Boolean {
        if (aMillis <= 0L || bMillis <= 0L) return false
        val tz = TimeZone.getDefault()
        val calA = scratchCalA.get()!!.apply {
            timeZone = tz
            timeInMillis = aMillis
        }
        val calB = scratchCalB.get()!!.apply {
            timeZone = tz
            timeInMillis = bMillis
        }
        return calA.get(Calendar.YEAR) == calB.get(Calendar.YEAR) &&
            calA.get(Calendar.DAY_OF_YEAR) == calB.get(Calendar.DAY_OF_YEAR)
    }

    fun startOfDayOffsetMillis(daysAhead: Int, nowMillis: Long = System.currentTimeMillis()): Long {
        return scratchCalA.get()!!.apply {
            timeZone = TimeZone.getDefault()
            timeInMillis = nowMillis
            add(Calendar.DAY_OF_YEAR, daysAhead)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    fun endOfDayForMillis(dayMillis: Long): Long {
        return scratchCalA.get()!!.apply {
            timeZone = TimeZone.getDefault()
            timeInMillis = dayMillis
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    fun endOfDayOffsetMillis(daysAhead: Int, nowMillis: Long = System.currentTimeMillis()): Long {
        return scratchCalA.get()!!.apply {
            timeZone = TimeZone.getDefault()
            timeInMillis = nowMillis
            add(Calendar.DAY_OF_YEAR, daysAhead)
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    fun tonightAt20Millis(nowMillis: Long = System.currentTimeMillis()): Long {
        val cal = scratchCalA.get()!!.apply {
            timeZone = TimeZone.getDefault()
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
        return scratchCalA.get()!!.apply {
            timeZone = TimeZone.getDefault()
            timeInMillis = nowMillis
            add(Calendar.DAY_OF_YEAR, 1)
            set(Calendar.HOUR_OF_DAY, 9)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }
}

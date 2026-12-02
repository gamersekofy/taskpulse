package com.example.ui

import android.content.Context
import android.text.format.DateFormat
import com.example.shared.SharedDeadlineUrgency
import com.example.shared.SharedTimeFormatting

object TimeFormatting {

    fun is24Hour(context: Context): Boolean = DateFormat.is24HourFormat(context)

    fun formatDurationClock(totalSeconds: Long): String =
        SharedTimeFormatting.formatDurationClock(totalSeconds)

    fun formatMinutesCompact(minutes: Long): String =
        SharedTimeFormatting.formatMinutesCompact(minutes)

    /**
     * Short critical text for Android 16 Live Update status chip (<= 6 characters).
     */
    fun formatLiveChipText(
        remainingSeconds: Long,
        overtimeSeconds: Long,
        isPaused: Boolean,
        isBreak: Boolean = false
    ): String = SharedTimeFormatting.formatLiveChipText(
        remainingSeconds = remainingSeconds,
        overtimeSeconds = overtimeSeconds,
        isPaused = isPaused,
        isBreak = isBreak
    )

    fun formatDeadlineCountdown(
        deadlineMillis: Long,
        nowMillis: Long,
        isDone: Boolean,
        is24Hour: Boolean = false
    ): DeadlineDisplay {
        val shared = SharedTimeFormatting.formatDeadlineCountdown(
            deadlineMillis = deadlineMillis,
            nowMillis = nowMillis,
            isDone = isDone,
            is24Hour = is24Hour
        )
        return DeadlineDisplay(
            label = shared.label,
            urgency = DeadlineUrgency.valueOf(shared.urgency.name)
        )
    }

    fun formatScheduleWindow(
        startMillis: Long,
        durationMinutes: Long,
        nowMillis: Long,
        scheduleHasTime: Boolean = true,
        is24Hour: Boolean = false
    ): String = SharedTimeFormatting.formatScheduleWindow(
        startMillis = startMillis,
        durationMinutes = durationMinutes,
        nowMillis = nowMillis,
        scheduleHasTime = scheduleHasTime,
        is24Hour = is24Hour
    )

    fun formatDateTime(
        millis: Long,
        hasTime: Boolean = true,
        is24Hour: Boolean = false
    ): String = SharedTimeFormatting.formatDateTime(
        millis = millis,
        hasTime = hasTime,
        is24Hour = is24Hour
    )

    fun formatTimeOnly(
        millis: Long,
        is24Hour: Boolean = false
    ): String = SharedTimeFormatting.formatTimeOnly(millis = millis, is24Hour = is24Hour)

    fun formatRelativeDay(targetMillis: Long, nowMillis: Long): String =
        SharedTimeFormatting.formatRelativeDay(targetMillis, nowMillis)

    fun isSameDay(aMillis: Long, bMillis: Long): Boolean =
        SharedTimeFormatting.isSameDay(aMillis, bMillis)

    fun endOfDayForMillis(dayMillis: Long): Long =
        SharedTimeFormatting.endOfDayForMillis(dayMillis)
}

enum class DeadlineUrgency {
    NONE,
    DONE,
    COMFORTABLE,
    UPCOMING,
    SOON,
    CRITICAL,
    OVERDUE
}

data class DeadlineDisplay(
    val label: String,
    val urgency: DeadlineUrgency
)

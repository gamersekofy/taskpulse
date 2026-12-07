package com.example.wear.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.wear.compose.material3.DatePicker
import androidx.wear.compose.material3.DatePickerType
import androidx.wear.compose.material3.TimePicker
import androidx.wear.compose.material3.TimePickerType
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/**
 * Two-step custom date+time picker built on the Wear Compose Material 3 [DatePicker] and
 * [TimePicker], giving the watch parity with the phone's custom deadline picker.
 *
 * Wear has no combined date-time dialog, so the user picks a date, then a time. [onPicked]
 * receives an epoch-millis value in the device's default zone.
 *
 * State is hoisted into [WatchDateTimePickerState] (created with
 * [rememberWatchDateTimePickerState]). Keeping it *inside* this composable was a bug: callers
 * render the picker conditionally, so when it left composition between the date and time steps
 * its progress was destroyed, the user fell back to the date screen, and the picked date never
 * reached the caller.
 */
class WatchDateTimePickerState internal constructor(seed: LocalDateTime) {
    var pickedDate by mutableStateOf(seed.toLocalDate())
        internal set

    var pickingTime by mutableStateOf(false)
        internal set

    internal val initialTime: LocalTime = seed.toLocalTime()

    internal fun selectDate(date: LocalDate) {
        pickedDate = date
        pickingTime = true
    }
}

@Composable
fun rememberWatchDateTimePickerState(
    initialMillis: Long,
    zone: ZoneId = ZoneId.systemDefault()
): WatchDateTimePickerState = remember(initialMillis) {
    val millis = if (initialMillis > 0L) initialMillis else System.currentTimeMillis()
    WatchDateTimePickerState(Instant.ofEpochMilli(millis).atZone(zone).toLocalDateTime())
}

@Composable
fun WatchDateTimePicker(
    state: WatchDateTimePickerState,
    onPicked: (Long) -> Unit
) {
    // ZoneId.systemDefault() and LocalDate.now() both hit ICU/disk-backed lookups; calling them
    // on every recomposition made the picker visibly janky while scrolling the dials.
    val zone = remember { ZoneId.systemDefault() }
    val minDate = remember { LocalDate.now() }

    if (!state.pickingTime) {
        DatePicker(
            initialDate = state.pickedDate,
            datePickerType = DatePickerType.YearMonthDay,
            // Deadlines in the past are rarely useful; allow today onward.
            minValidDate = minDate,
            onDatePicked = { date -> state.selectDate(date) }
        )
    } else {
        TimePicker(
            initialTime = state.initialTime,
            timePickerType = TimePickerType.HoursMinutesAmPm12H,
            onTimePicked = { time -> onPicked(toEpochMillis(state.pickedDate, time, zone)) }
        )
    }
}

/** Exposed for unit testing the date+time -> epoch conversion. */
internal fun toEpochMillis(date: LocalDate, time: LocalTime, zone: ZoneId): Long =
    date.atTime(time).atZone(zone).toInstant().toEpochMilli()

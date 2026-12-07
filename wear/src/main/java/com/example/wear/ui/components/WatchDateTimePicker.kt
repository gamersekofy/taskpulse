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
import java.time.ZoneId

/**
 * Two-step custom date+time picker built on the Wear Compose Material 3 [DatePicker] and
 * [TimePicker], giving the watch parity with the phone's custom deadline picker.
 *
 * Wear has no combined date-time dialog, so the user picks a date then a time. [onPicked]
 * receives an epoch-millis value in the device's default zone.
 */
@Composable
fun WatchDateTimePicker(
    initialMillis: Long,
    onPicked: (Long) -> Unit
) {
    val zone = ZoneId.systemDefault()
    val initial = remember(initialMillis) {
        val millis = if (initialMillis > 0L) initialMillis else System.currentTimeMillis()
        Instant.ofEpochMilli(millis).atZone(zone).toLocalDateTime()
    }

    var pickedDate by remember { mutableStateOf(initial.toLocalDate()) }
    var pickingTime by remember { mutableStateOf(false) }

    if (!pickingTime) {
        DatePicker(
            initialDate = pickedDate,
            datePickerType = DatePickerType.YearMonthDay,
            // Deadlines in the past are rarely useful; allow today onward.
            minValidDate = LocalDate.now(),
            onDatePicked = { date ->
                pickedDate = date
                pickingTime = true
            }
        )
    } else {
        TimePicker(
            initialTime = initial.toLocalTime(),
            timePickerType = TimePickerType.HoursMinutesAmPm12H,
            onTimePicked = { time ->
                val millis = pickedDate.atTime(time)
                    .atZone(zone)
                    .toInstant()
                    .toEpochMilli()
                onPicked(millis)
            }
        )
    }
}

package com.example.wear.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import android.text.format.DateFormat
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import com.example.wear.ui.LocalIs24HourFormat
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.material3.Button
import androidx.wear.compose.material3.DatePicker
import androidx.wear.compose.material3.DatePickerType
import androidx.wear.compose.material3.FilledTonalButton
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.MaterialTheme
import com.example.wear.ui.components.WatchScreenScaffold as ScreenScaffold
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.TimePicker
import androidx.wear.compose.material3.TimePickerType
import androidx.wear.compose.material3.lazy.rememberTransformationSpec
import androidx.wear.compose.material3.lazy.transformedHeight
import com.example.wear.ui.WatchListDefaults
import com.example.wear.ui.icons.WatchTimerAndNotificationIcons
import com.example.wear.ui.rememberRotaryFocusRequester
import com.example.wear.ui.rotaryScrollableList
import com.example.wear.ui.theme.watchHeroSerifStyle
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

enum class WatchDateTimeStep {
    DATE,
    MODE_CHOICE,
    TIME
}

/**
 * Multi-step custom date(+time) picker built on Wear Compose Material 3 [DatePicker] and
 * [TimePicker]. When [allowDateOnly] is true, after selecting a date the user can choose
 * between `"Day Only"` (`hasTime = false`, end-of-day anchor) or `"Pick Clock Time"` (`hasTime = true`).
 */
class WatchDateTimePickerState internal constructor(seed: LocalDateTime) {
    var pickedDate by mutableStateOf(seed.toLocalDate())
        internal set

    var step by mutableStateOf(WatchDateTimeStep.DATE)
        internal set

    internal val initialTime: LocalTime = seed.toLocalTime()

    internal fun selectDate(
        date: LocalDate,
        allowDateOnly: Boolean,
        dateOnly: Boolean = false
    ) {
        pickedDate = date
        step = when {
            dateOnly -> WatchDateTimeStep.DATE
            allowDateOnly -> WatchDateTimeStep.MODE_CHOICE
            else -> WatchDateTimeStep.TIME
        }
    }

    internal fun proceedToTimePicker() {
        step = WatchDateTimeStep.TIME
    }

    internal fun resetStep() {
        step = WatchDateTimeStep.DATE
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
    allowDateOnly: Boolean = false,
    dateOnly: Boolean = false,
    minValidDate: LocalDate? = null,
    maxValidDate: LocalDate? = null,
    onPicked: (Long, Boolean) -> Unit
) {
    val zone = remember { ZoneId.systemDefault() }
    val minDate = remember(minValidDate) { minValidDate ?: LocalDate.now() }

    when (state.step) {
        WatchDateTimeStep.DATE -> {
            if (maxValidDate != null) {
                DatePicker(
                    initialDate = state.pickedDate,
                    datePickerType = DatePickerType.YearMonthDay,
                    minValidDate = minDate,
                    maxValidDate = maxValidDate,
                    onDatePicked = { date ->
                        state.selectDate(date, allowDateOnly = allowDateOnly, dateOnly = dateOnly)
                        if (dateOnly) {
                            onPicked(toEndOfDayMillis(date, zone), false)
                        }
                    }
                )
            } else {
                DatePicker(
                    initialDate = state.pickedDate,
                    datePickerType = DatePickerType.YearMonthDay,
                    minValidDate = minDate,
                    onDatePicked = { date ->
                        state.selectDate(date, allowDateOnly = allowDateOnly, dateOnly = dateOnly)
                        if (dateOnly) {
                            onPicked(toEndOfDayMillis(date, zone), false)
                        }
                    }
                )
            }
        }

        WatchDateTimeStep.MODE_CHOICE -> {
            val listState = rememberTransformingLazyColumnState()
            val transformationSpec = rememberTransformationSpec()
            val rotaryFocusRequester = rememberRotaryFocusRequester()
            val dateLabel = remember(state.pickedDate) {
                state.pickedDate.format(DateTimeFormatter.ofPattern("EEE, MMM d"))
            }

            ScreenScaffold(scrollState = listState) { contentPadding ->
                TransformingLazyColumn(
                    state = listState,
                    contentPadding = WatchListDefaults.edgeAwareContentPadding(contentPadding),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxSize()
                        .clipToBounds()
                        .rotaryScrollableList(listState, rotaryFocusRequester)
                ) {
                    item(key = "picker_mode_header") {
                        Text(
                            text = dateLabel,
                            style = watchHeroSerifStyle(),
                            color = MaterialTheme.colorScheme.onBackground,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp)
                        )
                    }

                    item(key = "picker_day_only") {
                        Button(
                            onClick = {
                                onPicked(toEndOfDayMillis(state.pickedDate, zone), false)
                            },
                            transformation = rememberSurfaceTransformation(transformationSpec),
                            modifier = Modifier
                                .transformedHeight(this, transformationSpec)
                                .fillMaxWidth()
                                .testTag("watch_picker_day_only_button"),
                            icon = { Icon(Icons.Rounded.Check, contentDescription = null) },
                            label = { Text("Day Only") },
                            secondaryLabel = { Text("Anytime on $dateLabel") }
                        )
                    }

                    item(key = "picker_pick_time") {
                        FilledTonalButton(
                            onClick = { state.proceedToTimePicker() },
                            transformation = rememberSurfaceTransformation(transformationSpec),
                            modifier = Modifier
                                .transformedHeight(this, transformationSpec)
                                .fillMaxWidth()
                                .testTag("watch_picker_pick_time_button"),
                            icon = {
                                Icon(
                                    WatchTimerAndNotificationIcons.Schedule,
                                    contentDescription = null
                                )
                            },
                            label = { Text("Pick Clock Time") },
                            secondaryLabel = { Text("Set exact hour & min") }
                        )
                    }
                }
            }
        }

        WatchDateTimeStep.TIME -> {
            val is24Hour = LocalIs24HourFormat.current ?: DateFormat.is24HourFormat(LocalContext.current)
            TimePicker(
                initialTime = state.initialTime,
                timePickerType = if (is24Hour) TimePickerType.HoursMinutes24H else TimePickerType.HoursMinutesAmPm12H,
                onTimePicked = { time -> onPicked(toEpochMillis(state.pickedDate, time, zone), true) }
            )
        }
    }
}

/** Exposed for unit testing the date+time -> epoch conversion. */
internal fun toEpochMillis(date: LocalDate, time: LocalTime, zone: ZoneId): Long =
    date.atTime(time).atZone(zone).toInstant().toEpochMilli()

/** End-of-day anchor (23:59:59) for date-only / Anytime deadlines and schedules. */
internal fun toEndOfDayMillis(date: LocalDate, zone: ZoneId): Long =
    date.atTime(23, 59, 59).atZone(zone).toInstant().toEpochMilli()

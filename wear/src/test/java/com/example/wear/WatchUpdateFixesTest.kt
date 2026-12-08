package com.example.wear

import com.example.wear.data.WatchWorkPriority
import com.example.wear.data.icon
import com.example.wear.liveupdates.WatchLiveSurfaceMode
import com.example.wear.liveupdates.WatchPomodoroNotificationHelper
import com.example.wear.ui.components.WatchDateTimePickerState
import com.example.wear.ui.components.WatchDateTimeStep
import com.example.wear.ui.components.toEndOfDayMillis
import com.example.wear.ui.screens.projectDetailEmptyLabel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

class WatchUpdateFixesTest {

    @Test
    fun resolveLiveSurfaceMode_routesSamsungApi36ToOngoingActivityCompat() {
        assertEquals(
            WatchLiveSurfaceMode.ONGOING_ACTIVITY_COMPAT,
            WatchPomodoroNotificationHelper.resolveLiveSurfaceMode(
                sdkInt = 36,
                manufacturer = "samsung",
                canPostPromoted = true
            )
        )
        assertEquals(
            WatchLiveSurfaceMode.ONGOING_ACTIVITY_COMPAT,
            WatchPomodoroNotificationHelper.resolveLiveSurfaceMode(
                sdkInt = 36,
                manufacturer = "Samsung",
                canPostPromoted = false
            )
        )
    }

    @Test
    fun resolveLiveSurfaceMode_allowsNativeLiveUpdateOnSupportedApi36AndApi37() {
        assertEquals(
            WatchLiveSurfaceMode.NATIVE_LIVE_UPDATE,
            WatchPomodoroNotificationHelper.resolveLiveSurfaceMode(
                sdkInt = 36,
                manufacturer = "Google",
                canPostPromoted = true
            )
        )
        assertEquals(
            WatchLiveSurfaceMode.ONGOING_ACTIVITY_COMPAT,
            WatchPomodoroNotificationHelper.resolveLiveSurfaceMode(
                sdkInt = 36,
                manufacturer = "Google",
                canPostPromoted = false
            )
        )
        assertEquals(
            WatchLiveSurfaceMode.NATIVE_LIVE_UPDATE,
            WatchPomodoroNotificationHelper.resolveLiveSurfaceMode(
                sdkInt = 37,
                manufacturer = "samsung",
                canPostPromoted = false
            )
        )
    }

    @Test
    fun shouldSetShortCriticalText_omitsStaticChipDuringPositiveCountdown() {
        assertFalse(
            WatchPomodoroNotificationHelper.shouldSetShortCriticalText(
                remainingSeconds = 39L,
                overtimeSeconds = 0L,
                isPaused = false
            )
        )
        assertFalse(
            WatchPomodoroNotificationHelper.shouldSetShortCriticalText(
                remainingSeconds = 90L,
                overtimeSeconds = 0L,
                isPaused = false
            )
        )
        assertTrue(
            WatchPomodoroNotificationHelper.shouldSetShortCriticalText(
                remainingSeconds = 0L,
                overtimeSeconds = 15L,
                isPaused = false
            )
        )
        assertTrue(
            WatchPomodoroNotificationHelper.shouldSetShortCriticalText(
                remainingSeconds = 45L,
                overtimeSeconds = 0L,
                isPaused = true
            )
        )
    }

    @Test
    fun watchWorkPriorityIcons_areDistinct() {
        val icons = WatchWorkPriority.entries.map { it.icon() }
        assertEquals(WatchWorkPriority.entries.size, icons.map { it.name }.toSet().size)
    }

    @Test
    fun dateTimePickerState_supportsDateOnlyChoiceAndReset() {
        val seed = LocalDateTime.of(2026, 12, 8, 10, 0)
        val state = WatchDateTimePickerState(seed)
        assertEquals(WatchDateTimeStep.DATE, state.step)

        val targetDate = LocalDate.of(2026, 12, 20)
        state.selectDate(targetDate, allowDateOnly = true)
        assertEquals(targetDate, state.pickedDate)
        assertEquals(WatchDateTimeStep.MODE_CHOICE, state.step)

        state.proceedToTimePicker()
        assertEquals(WatchDateTimeStep.TIME, state.step)

        state.resetStep()
        assertEquals(WatchDateTimeStep.DATE, state.step)

        state.selectDate(targetDate, allowDateOnly = false)
        assertEquals(WatchDateTimeStep.TIME, state.step)
    }

    @Test
    fun toEndOfDayMillis_keepsExactDateAt235959() {
        val zone = ZoneId.of("America/Los_Angeles")
        val date = LocalDate.of(2026, 12, 18)
        val millis = toEndOfDayMillis(date, zone)
        val zdt = Instant.ofEpochMilli(millis).atZone(zone)
        assertEquals(date, zdt.toLocalDate())
        assertEquals(LocalTime.of(23, 59, 59), zdt.toLocalTime())
    }

    @Test
    fun projectDetailEmptyLabel_formatsCleanly() {
        assertEquals("No work items.", projectDetailEmptyLabel("ALL"))
        assertEquals("No active work items.", projectDetailEmptyLabel("ACTIVE"))
        assertEquals("No completed work items.", projectDetailEmptyLabel("DONE"))
    }
}

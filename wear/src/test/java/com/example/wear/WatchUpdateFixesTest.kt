package com.example.wear

import com.example.shared.SharedProject
import com.example.shared.SharedWorkItem
import com.example.wear.data.WatchDashboardData
import com.example.wear.data.WatchFontSizePreset
import com.example.wear.data.WatchThemeColorPreset
import com.example.wear.data.WatchWorkPriority
import com.example.wear.data.icon
import com.example.wear.liveupdates.WatchLiveSurfaceMode
import com.example.wear.liveupdates.WatchPomodoroNotificationHelper
import com.example.wear.ui.components.WatchDateTimePickerState
import com.example.wear.ui.components.WatchDateTimeStep
import com.example.wear.ui.components.toEndOfDayMillis
import com.example.wear.ui.screens.computeWatchPomodoroArcSegments
import com.example.wear.ui.screens.projectDetailEmptyLabel
import com.example.wear.ui.screens.snapWatchSliderPercent
import com.example.wear.ui.theme.WatchTypography
import com.example.wear.ui.theme.watchColorSchemeForPreset
import com.example.wear.ui.theme.watchScaledTypography
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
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

        state.resetStep()
        val scheduleJumpDate = LocalDate.of(2027, 1, 12)
        state.selectDate(scheduleJumpDate, allowDateOnly = false, dateOnly = true)
        assertEquals(scheduleJumpDate, state.pickedDate)
        assertEquals(WatchDateTimeStep.DATE, state.step)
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

    @Test
    fun snapWatchSliderPercent_roundsToNearestFiveStep() {
        assertEquals(0, snapWatchSliderPercent(-4))
        assertEquals(0, snapWatchSliderPercent(2))
        assertEquals(5, snapWatchSliderPercent(3))
        assertEquals(25, snapWatchSliderPercent(23))
        assertEquals(25, snapWatchSliderPercent(27))
        assertEquals(30, snapWatchSliderPercent(28))
        assertEquals(100, snapWatchSliderPercent(99))
        assertEquals(100, snapWatchSliderPercent(120))
    }

    @Test
    fun watchDashboardData_projectForIncludesArchivedProjects() {
        val active = SharedProject(id = "p1", name = "Active", archived = false)
        val archived = SharedProject(id = "p2", name = "Archived", archived = true)
        val archivedItem = SharedWorkItem(id = "w2", projectId = "p2", title = "Read only")
        val data = WatchDashboardData(
            projects = listOf(active),
            workItems = emptyList(),
            archivedProjects = listOf(archived),
            archivedWorkItems = listOf(archivedItem)
        )

        assertNotNull(data.projectFor("p1"))
        assertTrue(data.projectFor("p2")?.archived == true)
        assertNull(data.projectFor(""))
    }

    @Test
    fun watchFontSizePresets_scaleTypographyAndDefaultToMedium() {
        assertEquals(WatchFontSizePreset.MEDIUM, WatchFontSizePreset.safeValueOf(null))
        assertEquals(WatchFontSizePreset.MEDIUM, WatchFontSizePreset.safeValueOf("UNKNOWN"))

        val small = watchScaledTypography(WatchFontSizePreset.SMALL.scale)
        val medium = watchScaledTypography(WatchFontSizePreset.MEDIUM.scale)
        val large = watchScaledTypography(WatchFontSizePreset.LARGE.scale)

        assertEquals(WatchTypography.bodyMedium.fontSize, medium.bodyMedium.fontSize)
        assertTrue(small.bodyMedium.fontSize < medium.bodyMedium.fontSize)
        assertTrue(large.bodyMedium.fontSize > medium.bodyMedium.fontSize)
        assertTrue(medium.titleSmall.fontSize.value >= 14f)
        assertTrue(medium.bodySmall.fontSize.value >= 12f)
    }

    @Test
    fun computeWatchPomodoroArcSegments_scalesByDurationAndTracksBreakAndWorkProgress() {
        val baseTime = 1_796_000_000_000L
        // Work 1 = 25m, Break 1 = 5m, Work 2 = 25m; currently 10s into Break 1
        val item = SharedWorkItem(
            id = "math_final",
            title = "Practice Math Final",
            status = "IN_PROGRESS",
            pomodoroWorkMinutes = 25L,
            pomodoroWorkPeriods = 2L,
            pomodoroBreakCount = 1L,
            pomodoroBreakMinutes = 5L,
            pomodoroPhase = "BREAK",
            currentPeriodIndex = 1L,
            phaseElapsedSeconds = 240L,
            sessionStartedAtMillis = baseTime
        )

        val snapStart = item.computePomodoroSnapshot(baseTime + 5_000L) // 245s/300s into Break 1 (55s left)
        val snapNearEnd = item.computePomodoroSnapshot(baseTime + 55_000L) // 295s/300s into Break 1 (5s left)
        val work2Item = item.copy(pomodoroPhase = "WORK", currentPeriodIndex = 2L, phaseElapsedSeconds = 18L, sessionStartedAtMillis = baseTime)
        val snapWork2 = work2Item.computePomodoroSnapshot(baseTime)

        val segsStart = computeWatchPomodoroArcSegments(snapStart)
        val segsEnd = computeWatchPomodoroArcSegments(snapNearEnd)
        val segsWork2 = computeWatchPomodoroArcSegments(snapWork2)

        assertEquals(3, segsStart.size)
        assertFalse(segsStart[0].isBreak)
        assertTrue(segsStart[1].isBreak)
        assertFalse(segsStart[2].isBreak)

        // Work (25m) sweep must be roughly 5x Break (5m) sweep
        assertTrue(
            "Expected 25m work sweep (${segsStart[0].sweepAngle}) >> 5m break sweep (${segsStart[1].sweepAngle})",
            segsStart[0].sweepAngle > segsStart[1].sweepAngle * 4f
        )

        // Work 1 stays 100% filled; Break 1 visibly grows between 55s remaining and 5s remaining; Work 2 stays 0% during break
        assertEquals(1f, segsStart[0].fillFraction, 1e-4f)
        assertTrue(segsEnd[1].fillFraction > segsStart[1].fillFraction)
        assertEquals(0f, segsStart[2].fillFraction, 1e-4f)

        // Once Work 2 begins, Work 1 and Break 1 remain 100% filled and Work 2 tracks its own fraction (~18/1500)
        assertEquals(1f, segsWork2[0].fillFraction, 1e-4f)
        assertEquals(1f, segsWork2[1].fillFraction, 1e-4f)
        assertTrue(segsWork2[2].fillFraction in 0.005f..0.05f)
    }

    @Test
    fun watchThemeColorPreset_providesDynamicPlusFiveDistinctPalettes() {
        assertEquals(6, WatchThemeColorPreset.entries.size)
        assertEquals(WatchThemeColorPreset.DYNAMIC, WatchThemeColorPreset.safeValueOf(null))
        assertEquals(WatchThemeColorPreset.DYNAMIC, WatchThemeColorPreset.safeValueOf("BAD"))

        val curatedPrimaries = WatchThemeColorPreset.entries
            .filter { it != WatchThemeColorPreset.DYNAMIC }
            .map { preset ->
                val scheme = watchColorSchemeForPreset(preset, dynamicScheme = null)
                assertEquals(androidx.compose.ui.graphics.Color.Black, scheme.background)
                scheme.primary
            }
            .toSet()
        assertEquals(5, curatedPrimaries.size)
    }

    @Test
    fun watchUserPreferences_defaultsOverdueSettingsOffAndEnforcesSyncTimestamp() {
        val defaults = com.example.wear.data.WatchUserPreferences()
        assertFalse(defaults.keepOverdueOnOriginalDate)
        assertFalse(defaults.hideOverdueInFocusSwitcher)
        assertEquals(0L, defaults.overdueSettingsUpdatedAtMillis)
    }

    @Test
    fun boundedRecurrence_stopsAtEarliestLimitAcrossCountDaysAndDeadline() {
        val start = 1_796_000_000_000L
        val medCourse = SharedWorkItem(
            id = "med_course",
            title = "Course Dose",
            status = "TODO",
            scheduledStartMillis = start,
            recurrenceType = com.example.shared.SharedRecurrenceEngine.RECURRENCE_INTERVAL_DAYS,
            recurrenceIntervalDays = 3L,
            recurrenceMaxCount = 2L,
            recurrenceCompletedCount = 1L,
            recurrenceEndAfterDays = 10L,
            recurrenceEndAnchorMillis = start
        )
        val (upd, rolled) = medCourse.rolledOverOrCompletedAt(start + 1_000L)
        assertFalse(rolled)
        assertEquals("DONE", upd.status)
        assertEquals(true, upd.recurrenceSeriesFinished)
        assertEquals(2L, upd.recurrenceCompletedCount)
    }
}


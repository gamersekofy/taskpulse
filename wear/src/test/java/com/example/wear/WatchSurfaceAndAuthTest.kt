package com.example.wear

import androidx.wear.watchface.complications.data.ComplicationType
import androidx.wear.watchface.complications.data.RangedValueComplicationData
import com.example.shared.OfflineNlpTaskParser
import com.example.shared.SchedulingValidators
import com.example.shared.SharedProject
import com.example.shared.SharedTimeFormatting
import com.example.shared.SharedWorkItem
import com.example.shared.WearSyncCodec
import com.example.wear.complications.TodayProgressComplicationService
import com.example.wear.data.WatchDashboardData
import com.example.wear.surfaces.WatchSurfaceDataSelector
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class WatchSurfaceAndAuthTest {

    @Test
    fun authTokenPayloadRoundTripAndInvalidInputs() {
        val encoded = WearSyncCodec.encodeAuthTokenPayload(
            idToken = "eyJhbGciOiJSUzI1NiIsInR5cCI6IkpXVCJ9.payload.sig",
            email = "watch@miaucorp.dev"
        )
        val decoded = WearSyncCodec.decodeAuthTokenPayload(encoded)
        assertNotNull(decoded)
        assertEquals("eyJhbGciOiJSUzI1NiIsInR5cCI6IkpXVCJ9.payload.sig", decoded?.idToken)
        assertEquals("watch@miaucorp.dev", decoded?.email)

        assertNull(WearSyncCodec.decodeAuthTokenPayload(null))
        assertNull(WearSyncCodec.decodeAuthTokenPayload(""))
        assertNull(WearSyncCodec.decodeAuthTokenPayload("""{"email":"only@example.com"}"""))
    }

    @Test
    fun focusSelectorPrefersActiveThenPausedThenHighestPriorityEarlierDeadline() {
        val lowEarly = SharedWorkItem(
            id = "low",
            title = "Low Task",
            priority = "LOW",
            status = "TODO",
            deadlineMillis = 10_000L
        )
        val highLater = SharedWorkItem(
            id = "high_later",
            title = "High Later",
            priority = "HIGH",
            status = "TODO",
            deadlineMillis = 50_000L
        )
        val highSoon = SharedWorkItem(
            id = "high_soon",
            title = "High Soon",
            priority = "HIGH",
            status = "TODO",
            deadlineMillis = 20_000L
        )
        val paused = SharedWorkItem(
            id = "paused",
            title = "Paused Task",
            priority = "LOW",
            status = "PAUSED"
        )
        val running = SharedWorkItem(
            id = "running",
            title = "Running Task",
            priority = "LOW",
            status = "IN_PROGRESS",
            sessionStartedAtMillis = 1_000L
        )

        val todoOnly = WatchDashboardData(workItems = listOf(lowEarly, highLater, highSoon))
        assertEquals("high_soon", WatchSurfaceDataSelector.selectFocusTarget(todoOnly)?.id)

        val withPaused = todoOnly.copy(pausedItem = paused)
        assertEquals("paused", WatchSurfaceDataSelector.selectFocusTarget(withPaused)?.id)

        val withRunning = withPaused.copy(activeRunningItem = running)
        assertEquals("running", WatchSurfaceDataSelector.selectFocusTarget(withRunning)?.id)
    }

    @Test
    fun todayAgendaAndSchedulePreviewSelectCorrectItemsAndHonorSettings() {
        val now = 1_700_000_000_000L
        val todayStart = SharedTimeFormatting.startOfDayOffsetMillis(0, now)
        val yesterdayStart = SharedTimeFormatting.startOfDayOffsetMillis(-1, todayStart)
        val tomorrowStart = SharedTimeFormatting.startOfDayOffsetMillis(1, todayStart)

        val overdueTask = SharedWorkItem(
            id = "overdue",
            title = "Overdue item",
            status = "TODO",
            scheduledStartMillis = yesterdayStart + 3_600_000L
        )
        val doneToday = SharedWorkItem(
            id = "done",
            title = "Done today",
            status = "DONE",
            scheduledStartMillis = todayStart + 3_600_000L,
            updatedAtMillis = todayStart + 7_200_000L
        )
        val openToday = SharedWorkItem(
            id = "today_open",
            title = "Open today",
            status = "TODO",
            scheduledStartMillis = todayStart + 10_800_000L,
            deadlineMillis = tomorrowStart - 60_000L
        )
        val futureDeadline = SharedWorkItem(
            id = "future_dl",
            title = "Future Deadline",
            status = "TODO",
            scheduledStartMillis = tomorrowStart + 86_400_000L,
            deadlineMillis = tomorrowStart + 172_800_000L
        )
        val noDeadline = SharedWorkItem(
            id = "no_dl",
            title = "No Deadline",
            status = "TODO"
        )

        val data = WatchDashboardData(
            workItems = listOf(overdueTask, doneToday, openToday, futureDeadline, noDeadline),
            keepOverdueOnOriginalDate = true,
            hideOverdueInToday = false
        )

        val agendaWithOverdue = WatchSurfaceDataSelector.selectTodayAgenda(data, now)
        assertEquals(1, agendaWithOverdue.completedTodayCount)
        assertEquals(2, agendaWithOverdue.totalTodayCount)
        assertEquals(0.5f, agendaWithOverdue.progressFraction, 0.001f)
        assertEquals(listOf("overdue", "today_open"), agendaWithOverdue.openTodayItems.map { it.id })

        val agendaHiddenOverdue = WatchSurfaceDataSelector.selectTodayAgenda(
            data.copy(hideOverdueInToday = true),
            now
        )
        assertEquals(listOf("today_open"), agendaHiddenOverdue.openTodayItems.map { it.id })

        val schedulePreview = WatchSurfaceDataSelector.selectSchedulePreview(data, now, maxItems = 3)
        assertEquals(listOf("overdue", "today_open", "future_dl"), schedulePreview.map { it.item.id })
        assertEquals(true, schedulePreview.first().isOverdueDay)

        val radar = WatchSurfaceDataSelector.selectDeadlineRadar(data, maxItems = 2)
        assertEquals(listOf("today_open", "future_dl"), radar.map { it.id })
    }

    @Test
    fun todayProgressComplicationRangedValueOmitsTodayTitle() {
        val service = Robolectric.setupService(TodayProgressComplicationService::class.java)
        val ranged = service.getPreviewData(ComplicationType.RANGED_VALUE) as? RangedValueComplicationData
        assertNotNull(ranged)
        assertNull(ranged?.title)
        assertEquals("3/5", ranged?.text?.getTextAt(service.resources, java.time.Instant.EPOCH).toString())
    }

    @Test
    fun schedulingValidatorsAndNlpParserWorkForWearQuickAdd() {
        val now = 1_700_000_000_000L
        val project = SharedProject(id = "p1", name = "Mobile")
        val parsed = OfflineNlpTaskParser.parse(
            input = "Ship Wear release #Mobile !high 3x25m tomorrow 2pm due in 3 days",
            projects = listOf(project),
            nowMillis = now
        )

        assertEquals("p1", parsed.matchedProjectId)
        assertEquals("HIGH", parsed.priority)
        assertEquals(3L, parsed.pomodoroWorkPeriods)
        assertEquals(25L, parsed.pomodoroWorkMinutes)
        assertTrue(parsed.scheduledStartMillis > now)
        assertTrue(parsed.deadlineMillis > parsed.scheduledStartMillis)
        assertTrue(parsed.title.contains("Ship Wear release"))

        val deadlineWarning = SchedulingValidators.validateDeadlineConflict(
            scheduledStartMillis = now + 7_200_000L,
            scheduleHasTime = true,
            totalDurationMinutes = 60L,
            itemDeadlineMillis = now + 3_600_000L,
            projectDeadlineMillis = 0L
        )
        assertNotNull(deadlineWarning)
        assertTrue(deadlineWarning?.exceedsItemDeadline == true)

        val existing = SharedWorkItem(
            id = "existing-1",
            title = "Design Review",
            status = "TODO",
            scheduledStartMillis = now + 7_200_000L,
            scheduleHasTime = true,
            pomodoroWorkPeriods = 2L,
            pomodoroWorkMinutes = 25L,
            pomodoroBreakCount = 1L,
            pomodoroBreakMinutes = 5L
        )
        val overlap = SchedulingValidators.findSlotOverlaps(
            candidateId = null,
            scheduledStartMillis = now + 7_800_000L,
            scheduleHasTime = true,
            totalDurationMinutes = 45L,
            existingItems = listOf(existing),
            nowMillis = now
        )
        assertNotNull(overlap)
        assertEquals(listOf("Design Review"), overlap?.overlappingTitles)
    }
}

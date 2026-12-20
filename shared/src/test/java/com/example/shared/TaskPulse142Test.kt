package com.example.shared

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TaskPulse142Test {

    @Test
    fun buildTodayAgenda_excludesFuturePausedTasksAndIncludesDueTodayOrScheduledToday() {
        val now = SharedTimeFormatting.startOfDayOffsetMillis(0) + 12 * 3_600_000L
        val tomorrow = SharedTimeFormatting.startOfDayOffsetMillis(1, now) + 9 * 3_600_000L
        val nextWeek = SharedTimeFormatting.endOfDayOffsetMillis(7, now)

        val pausedFutureWithDueBy = SharedWorkItem(
            id = "pasta",
            title = "Pasta Project",
            status = "PAUSED",
            scheduledStartMillis = tomorrow,
            deadlineMillis = nextWeek,
            progressPercent = 34L
        )
        val pausedToday = SharedWorkItem(
            id = "today_paused",
            title = "Draft Outline",
            status = "PAUSED",
            scheduledStartMillis = now,
            progressPercent = 50L
        )
        val pausedDueToday = SharedWorkItem(
            id = "due_today",
            title = "Submit Lab",
            status = "PAUSED",
            scheduledStartMillis = tomorrow,
            deadlineMillis = SharedTimeFormatting.endOfDayOffsetMillis(0, now),
            progressPercent = 20L
        )

        val agenda = SharedWorkspaceFilter.buildTodayAgenda(
            activeWorkItems = listOf(pausedFutureWithDueBy, pausedToday, pausedDueToday),
            nowMillis = now
        )
        assertEquals(emptyList<SharedWorkItem>(), agenda.overdueItems)
        assertEquals(listOf("today_paused", "due_today"), agenda.todayItems.map { it.id })
    }

    @Test
    fun todayProgressCalculator_excludesFuturePausedTask() {
        val now = SharedTimeFormatting.startOfDayOffsetMillis(0) + 12 * 3_600_000L
        val tomorrow = SharedTimeFormatting.startOfDayOffsetMillis(1, now) + 9 * 3_600_000L

        val pausedFuture = SharedWorkItem(
            id = "future_paused",
            title = "Multi-day Essay",
            status = "PAUSED",
            scheduledStartMillis = tomorrow,
            deadlineMillis = SharedTimeFormatting.endOfDayOffsetMillis(5, now),
            progressPercent = 34L,
            pomodoroWorkMinutes = 25L,
            pomodoroWorkPeriods = 2L
        )
        val doneToday = SharedWorkItem(
            id = "done_today",
            title = "Morning Review",
            status = "DONE",
            scheduledStartMillis = now,
            updatedAtMillis = now
        )

        val summary = TodayProgressCalculator.compute(
            workItems = listOf(pausedFuture, doneToday),
            nowMillis = now
        )
        assertEquals(1, summary.totalCount)
        assertEquals(1, summary.doneCount)
        assertEquals(1f, summary.completionRatio, 0.0001f)
        assertEquals(listOf("done_today"), summary.todayItems.map { it.id })
    }

    @Test
    fun inProgressOutsideToday_capturesPausedFutureAndExcludesTodayAndOverdue() {
        val now = SharedTimeFormatting.startOfDayOffsetMillis(0) + 12 * 3_600_000L
        val yesterday = SharedTimeFormatting.startOfDayOffsetMillis(-1, now) + 10 * 3_600_000L
        val tomorrow = SharedTimeFormatting.startOfDayOffsetMillis(1, now) + 9 * 3_600_000L
        val nextWeek = SharedTimeFormatting.endOfDayOffsetMillis(7, now)

        val pausedFuture = SharedWorkItem(
            id = "future_paused",
            status = "PAUSED",
            scheduledStartMillis = tomorrow,
            deadlineMillis = nextWeek,
            progressPercent = 34L
        )
        val runningUnscheduled = SharedWorkItem(
            id = "running_unsched",
            status = "IN_PROGRESS",
            scheduledStartMillis = 0L,
            deadlineMillis = 0L
        )
        val pausedToday = SharedWorkItem(
            id = "today_paused",
            status = "PAUSED",
            scheduledStartMillis = now
        )
        val pausedOverdue = SharedWorkItem(
            id = "overdue_paused",
            status = "PAUSED",
            scheduledStartMillis = yesterday,
            deadlineMillis = 0L
        )
        val todoFuture = SharedWorkItem(
            id = "todo_future",
            status = "TODO",
            scheduledStartMillis = tomorrow
        )

        assertTrue(SharedWorkspaceFilter.isPausedFutureTask(pausedFuture, now))
        assertFalse(SharedWorkspaceFilter.isPausedFutureTask(pausedToday, now))
        assertFalse(SharedWorkspaceFilter.isPausedFutureTask(pausedOverdue, now))
        assertFalse(SharedWorkspaceFilter.isPausedFutureTask(runningUnscheduled, now))

        val shelf = SharedWorkspaceFilter.buildInProgressOutsideToday(
            activeWorkItems = listOf(pausedFuture, runningUnscheduled, pausedToday, pausedOverdue, todoFuture),
            nowMillis = now
        )
        assertEquals(listOf("running_unsched", "future_paused"), shelf.map { it.id })
    }

    @Test
    fun cardMaterialDeck_assignsEightDistinctMaterialsWithSteelOnCardsZeroAndThree() {
        val deck = (0..7).map { SharedCardMaterial.forCardStyleIndex(it) }
        assertEquals(
            listOf(
                SharedCardMaterial.STEEL_LETTERS,
                SharedCardMaterial.MEDALLION_DOME,
                SharedCardMaterial.PRISM_GLASS,
                SharedCardMaterial.PRISMATIC_STEEL,
                SharedCardMaterial.CHROMATIC_LETTERS,
                SharedCardMaterial.RADIAL_SUNBURST,
                SharedCardMaterial.AURORA_SILK,
                SharedCardMaterial.HALFTONE_SHIMMER
            ),
            deck
        )
        assertEquals(
            listOf(true, false, false, true, false, false, false, false),
            deck.map { it.hasSteelLetters }
        )
        assertEquals(SharedCardMaterial.HALFTONE_SHIMMER, SharedCardMaterial.forCardStyleIndex(-1))
        assertEquals(SharedCardMaterial.STEEL_LETTERS, SharedCardMaterial.forCardStyleIndex(8))
    }

    @Test
    fun wearTimerSyncMath_computesNtpOffsetAndGuardsStaleEvents() {
        // Remote clock is 500ms ahead of local; RTT is 40ms (20ms each leg).
        val offset = WearTimerSyncMath.estimateRemoteMinusLocalOffsetMillis(
            clientSendMillis = 1_000L,
            serverReceiveMillis = 1_520L,
            serverSendMillis = 1_525L,
            clientReceiveMillis = 1_045L
        )
        assertEquals(500L, offset)

        assertTrue(WearTimerSyncMath.isIncomingTimerEventNewer(incomingUpdatedAtMillis = 2_000L, localUpdatedAtMillis = 1_900L))
        assertTrue(WearTimerSyncMath.isIncomingTimerEventNewer(incomingUpdatedAtMillis = 2_000L, localUpdatedAtMillis = 2_000L))
        assertFalse(WearTimerSyncMath.isIncomingTimerEventNewer(incomingUpdatedAtMillis = 1_800L, localUpdatedAtMillis = 2_000L))
        assertFalse(WearTimerSyncMath.isIncomingTimerEventNewer(incomingUpdatedAtMillis = 0L, localUpdatedAtMillis = 0L))
    }

    @Test
    fun wearLiveTimerState_adjustsSessionStartUsingClockOffset() {
        val state = WearLiveTimerState(
            itemId = "task_1",
            status = "IN_PROGRESS",
            pomodoroPhase = "WORK",
            currentPeriodIndex = 2L,
            elapsedSeconds = 600L,
            phaseElapsedSeconds = 120L,
            sessionStartedAtMillis = 10_500L,
            eventUpdatedAtMillis = 11_000L
        )
        val adjusted = state.adjustedSessionStartMillis(
            remoteMinusLocalOffsetMillis = 500L,
            localReceiveWallMillis = 12_000L
        )
        assertEquals(10_000L, adjusted)

        val updated = state.applyToWorkItem(
            item = SharedWorkItem(id = "task_1", status = "TODO", updatedAtMillis = 9_000L),
            remoteMinusLocalOffsetMillis = 500L,
            localReceiveWallMillis = 12_000L
        )
        assertEquals("IN_PROGRESS", updated.status)
        assertEquals(2L, updated.currentPeriodIndex)
        assertEquals(10_000L, updated.sessionStartedAtMillis)
        assertEquals(11_000L, updated.updatedAtMillis)
    }
}

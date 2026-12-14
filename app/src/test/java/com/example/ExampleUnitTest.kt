package com.example

import com.example.data.PomodoroPhase
import com.example.data.PomodoroSlotState
import com.example.data.Project
import com.example.data.ProjectColor
import com.example.data.WorkItem
import com.example.data.WorkStatus
import android.appwidget.AppWidgetProviderInfo
import com.example.liveupdates.WorkSessionNotificationHelper
import com.example.ui.TimeFormatting
import com.example.widget.WidgetLayoutBucket
import com.example.widget.WidgetLockOptionsParser
import com.example.widget.WidgetSnapshotCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun pomodoroCustomizablePeriodsAndBreakTimeline() {
        val startMillis = 1_000_000L
        val item = WorkItem(
            id = "item_pomo",
            title = "Pomodoro feature verification",
            projectedDurationMinutes = 50L,
            pomodoroWorkMinutes = 25L,
            pomodoroBreakMinutes = 5L,
            pomodoroWorkPeriods = 2L,
            pomodoroBreakCount = 1L,
            pomodoroPhase = PomodoroPhase.WORK.name,
            currentPeriodIndex = 1L,
            phaseElapsedSeconds = 300L,
            elapsedSeconds = 300L,
            sessionStartedAtMillis = startMillis,
            status = WorkStatus.IN_PROGRESS.name
        )

        val tenMinLater = startMillis + 600_000L
        val snap1 = item.computePomodoroSnapshot(tenMinLater)
        assertEquals(PomodoroPhase.WORK, snap1.currentPhase)
        assertEquals(1L, snap1.currentPeriodIndex)
        assertEquals(600L, snap1.phaseRemainingSeconds)
        assertEquals(0L, snap1.overtimeSeconds)
        assertEquals(3, snap1.slots.size)
        assertEquals(PomodoroSlotState.ACTIVE, snap1.slots[0].state)
        assertEquals(true, snap1.slots[1].isBreak)
        assertEquals("10m", TimeFormatting.formatLiveChipText(600L, 0L, isPaused = false, isBreak = false))

        val breakItem = item.copy(
            pomodoroPhase = PomodoroPhase.BREAK.name,
            currentPeriodIndex = 1L,
            phaseElapsedSeconds = 60L,
            sessionStartedAtMillis = startMillis
        )
        val snapBreak = breakItem.computePomodoroSnapshot(startMillis + 60_000L)
        assertEquals(PomodoroPhase.BREAK, snapBreak.currentPhase)
        assertEquals(180L, snapBreak.phaseRemainingSeconds)
        assertEquals(PomodoroSlotState.COMPLETED, snapBreak.slots[0].state)
        assertEquals(PomodoroSlotState.ACTIVE, snapBreak.slots[1].state)
        assertEquals("Work 2", snapBreak.nextSlot?.label)
        assertEquals("3m", TimeFormatting.formatLiveChipText(180L, 0L, isPaused = false, isBreak = true))
    }

    @Test
    fun legacyWorkItemWithoutPomodoroFieldsGracefullyDefaults() {
        val legacyItem = WorkItem(
            id = "legacy_1",
            title = "Legacy v1 task",
            projectedDurationMinutes = 45L,
            status = WorkStatus.TODO.name
        )
        assertEquals(1L, legacyItem.effectiveWorkPeriods)
        assertEquals(45L, legacyItem.effectiveWorkMinutes)
        assertEquals(0L, legacyItem.effectiveBreakCount)
        val snap = legacyItem.computePomodoroSnapshot(1_000_000L)
        assertEquals(1, snap.slots.size)
        assertNull(snap.nextSlot)
        assertEquals(2700L, snap.phaseRemainingSeconds)
    }

    @Test
    fun widgetSnapshotBuildAndJsonRoundTripPreservesHeroAndQueue() {
        val now = 2_000_000L
        val project = Project(id = "proj_1", name = "Widget Dev", colorKey = ProjectColor.INDIGO.name)
        val running = WorkItem(
            id = "w1",
            projectId = "proj_1",
            title = "Ship Glance Widget",
            status = WorkStatus.IN_PROGRESS.name,
            pomodoroWorkMinutes = 25L,
            pomodoroBreakMinutes = 5L,
            pomodoroWorkPeriods = 2L,
            pomodoroBreakCount = 1L,
            sessionStartedAtMillis = now - 60_000L
        )
        val upcoming = WorkItem(
            id = "w2",
            projectId = "proj_1",
            title = "Test 3-button nav bar",
            status = WorkStatus.TODO.name,
            scheduledStartMillis = now + 3_600_000L,
            pomodoroWorkMinutes = 15L,
            pomodoroWorkPeriods = 1L,
            pomodoroBreakCount = 0L
        )
        val done = WorkItem(
            id = "w3",
            projectId = "proj_1",
            title = "Fix Today deadline",
            status = WorkStatus.DONE.name
        )

        val state = WidgetSnapshotCodec.buildState(
            isSignedIn = true,
            userName = "Alex",
            projects = listOf(project),
            workItems = listOf(upcoming, done, running),
            nowMillis = now
        )

        assertTrue(state.isSignedIn)
        assertEquals(2, state.activeCount)
        assertEquals(1, state.doneCount)
        assertNotNull(state.heroItem)
        assertEquals("w1", state.heroItem?.id)
        assertEquals("Widget Dev", state.heroItem?.projectName)
        assertEquals(1440L, state.heroItem?.livePhaseRemainingSeconds(now))
        assertEquals(1, state.upNextItems.size)
        assertEquals("w2", state.upNextItems.first().id)
    }

    @Test
    fun widgetTodayCohortAndDeadlinesRoundTrip() {
        val cal = java.util.Calendar.getInstance().apply {
            set(2026, java.util.Calendar.NOVEMBER, 30, 10, 0, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }
        val now = cal.timeInMillis
        val yesterday = now - 86_400_000L
        val nextMonth = now + 30L * 86_400_000L
        val project = Project(id = "p1", name = "Math Class", colorKey = ProjectColor.MINT.name)

        val oldDone = WorkItem(
            id = "old",
            projectId = "p1",
            title = "Old Done",
            status = WorkStatus.DONE.name,
            scheduledStartMillis = yesterday,
            deadlineMillis = yesterday
        )
        val todayOpen = WorkItem(
            id = "today_open",
            projectId = "p1",
            title = "Today Day-Only Task",
            status = WorkStatus.TODO.name,
            scheduledStartMillis = TimeFormatting.endOfDayForMillis(now),
            scheduleHasTime = false,
            deadlineMillis = now + 7_200_000L
        )
        val futureItem = WorkItem(
            id = "future",
            projectId = "p1",
            title = "Next Month Task",
            status = WorkStatus.TODO.name,
            scheduledStartMillis = nextMonth,
            deadlineMillis = nextMonth
        )

        val state = WidgetSnapshotCodec.buildState(
            isSignedIn = true,
            userName = "Uzair",
            projects = listOf(project),
            workItems = listOf(oldDone, todayOpen, futureItem),
            nowMillis = now
        )

        assertEquals(0, state.todayDoneCount)
        assertEquals(1, state.todayTotalCount)
        assertEquals(1, state.todayAgendaItems.size)
        assertEquals("today_open", state.todayAgendaItems.first().id)
        assertEquals(false, state.todayAgendaItems.first().scheduleHasTime)
        assertEquals(2, state.urgentDeadlineItems.size)
        assertEquals("today_open", state.urgentDeadlineItems.first().id)
    }

    @Test
    fun lockScreenAndAodWidgetBucketsAndStylesResolveSafely() {
        val homeCompact = WidgetLockOptionsParser.resolveFromMap(
            options = emptyMap(),
            widthDp = 140f,
            heightDp = 128f
        )
        assertEquals(WidgetLayoutBucket.HOME_REGULAR, homeCompact.bucket)
        assertFalse(homeCompact.isLockOrAod)
        assertFalse(homeCompact.isMonotone)

        val homeTodayMin = WidgetLockOptionsParser.resolveFromMap(
            options = emptyMap(),
            widthDp = 180f,
            heightDp = 110f
        )
        assertEquals(WidgetLayoutBucket.HOME_REGULAR, homeTodayMin.bucket)
        assertFalse(homeTodayMin.isLockOrAod)

        val tinyColorful = WidgetLockOptionsParser.resolveFromMap(
            options = mapOf("appWidgetCategory" to AppWidgetProviderInfo.WIDGET_CATEGORY_KEYGUARD),
            widthDp = 60f,
            heightDp = 60f
        )
        assertEquals(WidgetLayoutBucket.TINY_LOCK, tinyColorful.bucket)
        assertTrue(tinyColorful.isLockOrAod)
        assertFalse(tinyColorful.isMonotone)

        val smallMonotone = WidgetLockOptionsParser.resolveFromMap(
            options = mapOf("widgetStyle" to "monotone", "targetHost" to "lockAndAod"),
            widthDp = 160f,
            heightDp = 56f
        )
        assertEquals(WidgetLayoutBucket.SMALL_LOCK, smallMonotone.bucket)
        assertTrue(smallMonotone.isLockOrAod)
        assertTrue(smallMonotone.isMonotone)

        val capabilityMaskNotForcedMonotone = WidgetLockOptionsParser.resolveFromMap(
            options = mapOf("widgetStyle" to 3, "sem_is_aod" to false),
            widthDp = 250f,
            heightDp = 152f
        )
        assertEquals(WidgetLayoutBucket.HOME_REGULAR, capabilityMaskNotForcedMonotone.bucket)
        assertFalse(capabilityMaskNotForcedMonotone.isMonotone)

        assertEquals("2h", WidgetLockOptionsParser.formatTinyDeadlineBadge("Due in 2h", 1))
        assertEquals("Late", WidgetLockOptionsParser.formatTinyDeadlineBadge("Overdue 1d", 2))
        assertEquals("Clear", WidgetLockOptionsParser.formatTinyDeadlineBadge(null, 0))
    }

    @Test
    fun liveNotificationUsesSystemChronometerForRunningCountdownAndShortTextOnlyForPausedOrOvertime() {
        assertFalse(
            WorkSessionNotificationHelper.shouldSetShortCriticalText(
                remainingSeconds = 1200L,
                overtimeSeconds = 0L,
                isPaused = false
            )
        )
        assertTrue(
            WorkSessionNotificationHelper.shouldSetShortCriticalText(
                remainingSeconds = 1200L,
                overtimeSeconds = 0L,
                isPaused = true
            )
        )
        assertTrue(
            WorkSessionNotificationHelper.shouldSetShortCriticalText(
                remainingSeconds = 0L,
                overtimeSeconds = 45L,
                isPaused = false
            )
        )
    }

    @Test
    fun widgetBuildStateFiltersOverdueWhenHideOverdueInTodayEnabledAndBuildsInboxScheduleLists() {
        val cal = java.util.Calendar.getInstance().apply {
            set(2026, java.util.Calendar.DECEMBER, 14, 10, 0, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }
        val now = cal.timeInMillis
        val yesterday = now - 86_400_000L
        val tomorrow = now + 86_400_000L
        val project = Project(id = "p1", name = "Courses", colorKey = ProjectColor.INDIGO.name)

        val overdue = WorkItem(
            id = "overdue_1",
            projectId = "p1",
            title = "Overdue homework",
            status = WorkStatus.TODO.name,
            scheduledStartMillis = yesterday,
            deadlineMillis = yesterday
        )
        val today = WorkItem(
            id = "today_1",
            projectId = "p1",
            title = "Practice exam",
            status = WorkStatus.TODO.name,
            scheduledStartMillis = now + 3_600_000L
        )
        val inboxTask = WorkItem(
            id = "inbox_1",
            projectId = "",
            title = "Buy notebook",
            status = WorkStatus.TODO.name,
            scheduledStartMillis = tomorrow
        )

        val shown = WidgetSnapshotCodec.buildState(
            isSignedIn = true,
            userName = "Alex",
            projects = listOf(project),
            workItems = listOf(overdue, today, inboxTask),
            nowMillis = now,
            hideOverdueInToday = false,
            keepOverdueOnOriginalDate = true
        )
        assertEquals(listOf("overdue_1", "today_1"), shown.todayAgendaItems.map { it.id })
        assertEquals(listOf("inbox_1"), shown.inboxItems.map { it.id })
        assertEquals(listOf("overdue_1", "today_1", "inbox_1"), shown.scheduleItems.map { it.id })

        val hidden = WidgetSnapshotCodec.buildState(
            isSignedIn = true,
            userName = "Alex",
            projects = listOf(project),
            workItems = listOf(overdue, today, inboxTask),
            nowMillis = now,
            hideOverdueInToday = true,
            keepOverdueOnOriginalDate = false
        )
        assertEquals(listOf("today_1"), hidden.todayAgendaItems.map { it.id })
        assertTrue(hidden.hideOverdueInToday)
    }
}

package com.example

import com.example.data.PomodoroPhase
import com.example.data.Project
import com.example.data.ProjectColor
import com.example.data.WorkItem
import com.example.data.WorkStatus
import com.example.shared.SharedTimeFormatting
import com.example.widget.TaskListScheduleRow
import com.example.widget.TaskPulseWidgetState
import com.example.widget.WidgetFocusItemSnapshot
import com.example.widget.WidgetSnapshotCodec
import com.example.widget.WidgetSnapshotStore
import com.example.widget.buildTaskListScheduleRows
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Round-trip coverage for [WidgetSnapshotCodec].
 *
 * Like `WearSyncCodec`, this codec hand-enumerates every field on both `encode` and `decode`
 * and swallows decode failures into an empty state. A field added to
 * [WidgetFocusItemSnapshot] but forgotten in the codec would blank the widget with no crash
 * and no log. These tests make that loud.
 */
// Robolectric: `WidgetSnapshotCodec.decode` logs decode failures via android.util.Log,
// which is a throwing stub in pure-JVM Android unit tests.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class WidgetSnapshotCodecTest {

    private fun sentinelItem(id: String): WidgetFocusItemSnapshot = WidgetFocusItemSnapshot(
        id = id,
        title = "Title $id",
        projectName = "Project $id",
        projectColorKey = ProjectColor.MINT.name,
        status = WorkStatus.PAUSED.name,
        phase = PomodoroPhase.BREAK.name,
        currentPeriodIndex = 2L,
        totalWorkPeriods = 4L,
        totalBreakCount = 3L,
        phaseDurationSeconds = 420L,
        phaseElapsedSeconds = 99L,
        elapsedSeconds = 1_234L,
        sessionStartedAtMillis = 5_678_901L,
        scheduledStartMillis = 2_345_678L,
        scheduleHasTime = false,
        deadlineMillis = 9_876_543L,
        overallFraction = 0.625f,
        totalMinutes = 133L,
        hasNextSlot = true,
        scheduleDayKey = "day_$id",
        scheduleDayLabel = "Label $id",
        scheduleDayIsOverdue = true
    )

    private fun assertItemEquals(expected: WidgetFocusItemSnapshot, actual: WidgetFocusItemSnapshot, label: String) {
        assertEquals("$label.id", expected.id, actual.id)
        assertEquals("$label.title", expected.title, actual.title)
        assertEquals("$label.projectName", expected.projectName, actual.projectName)
        assertEquals("$label.projectColorKey", expected.projectColorKey, actual.projectColorKey)
        assertEquals("$label.status", expected.status, actual.status)
        assertEquals("$label.phase", expected.phase, actual.phase)
        assertEquals("$label.currentPeriodIndex", expected.currentPeriodIndex, actual.currentPeriodIndex)
        assertEquals("$label.totalWorkPeriods", expected.totalWorkPeriods, actual.totalWorkPeriods)
        assertEquals("$label.totalBreakCount", expected.totalBreakCount, actual.totalBreakCount)
        assertEquals("$label.phaseDurationSeconds", expected.phaseDurationSeconds, actual.phaseDurationSeconds)
        assertEquals("$label.phaseElapsedSeconds", expected.phaseElapsedSeconds, actual.phaseElapsedSeconds)
        assertEquals("$label.elapsedSeconds", expected.elapsedSeconds, actual.elapsedSeconds)
        assertEquals("$label.sessionStartedAtMillis", expected.sessionStartedAtMillis, actual.sessionStartedAtMillis)
        assertEquals("$label.scheduledStartMillis", expected.scheduledStartMillis, actual.scheduledStartMillis)
        assertEquals("$label.scheduleHasTime", expected.scheduleHasTime, actual.scheduleHasTime)
        assertEquals("$label.deadlineMillis", expected.deadlineMillis, actual.deadlineMillis)
        // overallFraction is stored as a Double, so allow for float round-trip drift.
        assertEquals("$label.overallFraction", expected.overallFraction, actual.overallFraction, 1e-6f)
        assertEquals("$label.totalMinutes", expected.totalMinutes, actual.totalMinutes)
        assertEquals("$label.hasNextSlot", expected.hasNextSlot, actual.hasNextSlot)
        assertEquals("$label.scheduleDayKey", expected.scheduleDayKey, actual.scheduleDayKey)
        assertEquals("$label.scheduleDayLabel", expected.scheduleDayLabel, actual.scheduleDayLabel)
        assertEquals("$label.scheduleDayIsOverdue", expected.scheduleDayIsOverdue, actual.scheduleDayIsOverdue)
    }

    @Test
    fun roundTripPreservesEveryFieldOfEveryList() {
        val state = TaskPulseWidgetState(
            isSignedIn = true,
            userName = "Sentinel User",
            heroItem = sentinelItem("hero"),
            upNextItems = listOf(sentinelItem("up1"), sentinelItem("up2")),
            activeCount = 12,
            doneCount = 34,
            todayDoneCount = 5,
            todayTotalCount = 8,
            todayPlannedMinutes = 275L,
            todayAgendaItems = listOf(sentinelItem("today1")),
            inboxItems = listOf(sentinelItem("inbox1")),
            scheduleItems = listOf(sentinelItem("sched1"), sentinelItem("sched2")),
            urgentDeadlineItems = listOf(sentinelItem("urgent1"), sentinelItem("urgent2")),
            hideOverdueInToday = true,
            keepOverdueOnOriginalDate = true,
            updatedAtMillis = 4_567_890L
        )

        val decoded = WidgetSnapshotCodec.decode(WidgetSnapshotCodec.encode(state))

        assertEquals(state.isSignedIn, decoded.isSignedIn)
        assertEquals(state.userName, decoded.userName)
        assertEquals(state.activeCount, decoded.activeCount)
        assertEquals(state.doneCount, decoded.doneCount)
        assertEquals(state.todayDoneCount, decoded.todayDoneCount)
        assertEquals(state.todayTotalCount, decoded.todayTotalCount)
        assertEquals(state.todayPlannedMinutes, decoded.todayPlannedMinutes)
        assertEquals(state.hideOverdueInToday, decoded.hideOverdueInToday)
        assertEquals(state.keepOverdueOnOriginalDate, decoded.keepOverdueOnOriginalDate)
        assertEquals(state.updatedAtMillis, decoded.updatedAtMillis)

        assertItemEquals(state.heroItem!!, decoded.heroItem!!, "heroItem")
        assertEquals(2, decoded.upNextItems.size)
        state.upNextItems.forEachIndexed { i, item -> assertItemEquals(item, decoded.upNextItems[i], "upNextItems[$i]") }
        assertEquals(1, decoded.todayAgendaItems.size)
        assertItemEquals(state.todayAgendaItems[0], decoded.todayAgendaItems[0], "todayAgendaItems[0]")
        assertEquals(1, decoded.inboxItems.size)
        assertItemEquals(state.inboxItems[0], decoded.inboxItems[0], "inboxItems[0]")
        assertEquals(2, decoded.scheduleItems.size)
        state.scheduleItems.forEachIndexed { i, item ->
            assertItemEquals(item, decoded.scheduleItems[i], "scheduleItems[$i]")
        }
        assertEquals(2, decoded.urgentDeadlineItems.size)
        state.urgentDeadlineItems.forEachIndexed { i, item ->
            assertItemEquals(item, decoded.urgentDeadlineItems[i], "urgentDeadlineItems[$i]")
        }
    }

    @Test
    fun roundTripPreservesEmptyState() {
        val decoded = WidgetSnapshotCodec.decode(WidgetSnapshotCodec.encode(TaskPulseWidgetState()))
        assertEquals(TaskPulseWidgetState(), decoded)
        assertNull(decoded.heroItem)
        assertTrue(decoded.upNextItems.isEmpty())
    }

    @Test
    fun roundTripPreservesSignedOutState() {
        val signedOut = TaskPulseWidgetState(isSignedIn = false, updatedAtMillis = 111L)
        val decoded = WidgetSnapshotCodec.decode(WidgetSnapshotCodec.encode(signedOut))
        assertFalse(decoded.isSignedIn)
        assertEquals(111L, decoded.updatedAtMillis)
        assertNull(decoded.heroItem)
    }

    @Test
    fun decodeReturnsEmptyStateForNullBlankAndMalformed() {
        listOf(null, "", "   ", "{not valid json").forEach { input ->
            val decoded = WidgetSnapshotCodec.decode(input)
            assertEquals("isSignedIn for input=$input", false, decoded.isSignedIn)
            assertNull("heroItem for input=$input", decoded.heroItem)
            assertTrue("upNextItems for input=$input", decoded.upNextItems.isEmpty())
        }
    }

    @Test
    fun decodeToleratesStateMissingAllOptionalArrays() {
        val decoded = WidgetSnapshotCodec.decode("""{"isSignedIn":true,"userName":"U"}""")
        assertTrue(decoded.isSignedIn)
        assertEquals("U", decoded.userName)
        assertNull(decoded.heroItem)
        assertTrue(decoded.upNextItems.isEmpty())
        assertTrue(decoded.todayAgendaItems.isEmpty())
        assertTrue(decoded.urgentDeadlineItems.isEmpty())
        assertEquals(0, decoded.activeCount)
    }

    /**
     * `buildState` is the entry point used by the dashboard sync; it must produce a state
     * whose hero/queue/today/deadline selections survive a round-trip.
     */
    @Test
    fun buildStateRoundTripsFromDashboardInputs() {
        val project = Project(id = "p1", name = "Widget Project", colorKey = ProjectColor.INDIGO.name)
        val now = 10_000_000L
        val running = WorkItem(
            id = "w_running",
            projectId = "p1",
            title = "Running item",
            status = WorkStatus.IN_PROGRESS.name,
            scheduledStartMillis = now - 60_000L,
            pomodoroWorkMinutes = 25L,
            pomodoroWorkPeriods = 2L,
            pomodoroBreakCount = 1L,
            sessionStartedAtMillis = now - 120_000L
        )
        val due = WorkItem(
            id = "w_due",
            projectId = "p1",
            title = "Due today",
            status = WorkStatus.TODO.name,
            deadlineMillis = now + 3_600_000L
        )

        val state = WidgetSnapshotCodec.buildState(
            isSignedIn = true,
            userName = "Someone",
            projects = listOf(project),
            workItems = listOf(running, due),
            nowMillis = now
        )
        val decoded = WidgetSnapshotCodec.decode(WidgetSnapshotCodec.encode(state))

        assertEquals("hero should be the running item", "w_running", decoded.heroItem?.id)
        assertEquals("Running item", decoded.heroItem?.title)
        assertEquals("Widget Project", decoded.heroItem?.projectName)
        assertEquals(ProjectColor.INDIGO.name, decoded.heroItem?.projectColorKey)
        assertTrue("hero should be flagged running", decoded.heroItem?.isRunning == true)
        assertEquals(state, decoded)
    }

    @Test
    fun buildStatePopulatesScheduleDayBucketsAndPreservesMetadata() {
        val now = SharedTimeFormatting.startOfDayOffsetMillis(0) + 12L * 3_600_000L
        val overdue = WorkItem(
            id = "w_old",
            projectId = "",
            title = "Past item",
            status = WorkStatus.TODO.name,
            scheduledStartMillis = SharedTimeFormatting.startOfDayOffsetMillis(-2, now) + 9L * 3_600_000L
        )
        val today = WorkItem(
            id = "w_today",
            projectId = "",
            title = "Today item",
            status = WorkStatus.TODO.name,
            scheduledStartMillis = now + 3_600_000L
        )
        val tomorrow = WorkItem(
            id = "w_tom",
            projectId = "",
            title = "Tomorrow item",
            status = WorkStatus.TODO.name,
            scheduledStartMillis = SharedTimeFormatting.startOfDayOffsetMillis(1, now) + 10L * 3_600_000L
        )

        val stateWithOverdue = WidgetSnapshotCodec.buildState(
            isSignedIn = true,
            userName = "U",
            projects = emptyList(),
            workItems = listOf(overdue, today, tomorrow),
            hideOverdueInToday = false,
            keepOverdueOnOriginalDate = false,
            nowMillis = now
        )
        val expectedToday = WidgetSnapshotCodec.formatScheduleDayLabel(
            0,
            SharedTimeFormatting.startOfDayOffsetMillis(0, now)
        )
        val expectedTomorrow = WidgetSnapshotCodec.formatScheduleDayLabel(
            1,
            SharedTimeFormatting.startOfDayOffsetMillis(1, now)
        )
        assertEquals(3, stateWithOverdue.scheduleItems.size)
        assertEquals("Overdue", stateWithOverdue.scheduleItems[0].scheduleDayLabel)
        assertTrue(stateWithOverdue.scheduleItems[0].scheduleDayIsOverdue)
        assertEquals(expectedToday, stateWithOverdue.scheduleItems[1].scheduleDayLabel)
        assertFalse(stateWithOverdue.scheduleItems[1].scheduleDayIsOverdue)
        assertEquals(expectedTomorrow, stateWithOverdue.scheduleItems[2].scheduleDayLabel)

        val rows = buildTaskListScheduleRows(stateWithOverdue.scheduleItems, now)
        assertEquals(6, rows.size)
        val firstHeader = rows[0] as TaskListScheduleRow.DayHeader
        assertEquals("Overdue", firstHeader.label)
        assertTrue(firstHeader.isOverdue)
        assertTrue(firstHeader.isFirst)
        val secondHeader = rows[2] as TaskListScheduleRow.DayHeader
        assertEquals(expectedToday, secondHeader.label)
        assertFalse(secondHeader.isFirst)
        assertEquals(6, rows.map { it.stableId }.toSet().size)

        val hidden = WidgetSnapshotCodec.buildState(
            isSignedIn = true,
            userName = "U",
            projects = emptyList(),
            workItems = listOf(overdue, today),
            hideOverdueInToday = true,
            keepOverdueOnOriginalDate = true,
            nowMillis = now
        )
        assertEquals(listOf("w_today"), hidden.scheduleItems.map { it.id })

        val updated = stateWithOverdue.scheduleItems[1].copy(
            title = "Updated",
            scheduleDayKey = "",
            scheduleDayLabel = "",
            scheduleDayIsOverdue = false
        )
        val preserved = WidgetSnapshotStore.preserveScheduleBucket(updated, stateWithOverdue.scheduleItems[1])
        assertEquals(expectedToday, preserved.scheduleDayLabel)
        assertEquals(stateWithOverdue.scheduleItems[1].scheduleDayKey, preserved.scheduleDayKey)
    }
}

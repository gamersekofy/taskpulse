package com.example

import com.example.data.PomodoroPhase
import com.example.data.PomodoroSlotState
import com.example.data.WorkItem
import com.example.data.WorkStatus
import com.example.data.toShared
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Guards the invariant that `:app`'s `WorkItem.computePomodoroSnapshot` and
 * `:shared`'s `SharedWorkItem.computePomodoroSnapshot` return identical values.
 *
 * These two engines historically existed as hand-maintained duplicates: the shared
 * copy is what the unit tests exercise, while the app copy is what actually drives the
 * phone UI, the Android 16 Live Updates notification, and the Glance widgets. Silent
 * divergence between them produced phone/watch disagreements that were very hard to
 * trace.
 *
 * `:app`'s engine now delegates to [com.example.shared.SharedPomodoroEngine]; this test
 * keeps that delegation honest and would fail immediately if the two ever drift again.
 */
class PomodoroEngineParityTest {

    private val baseStartMillis = 1_000_000L

    /** Exercises one configuration at a spread of observation timestamps. */
    private fun assertParityAcrossTime(item: WorkItem) {
        // Sample well past the whole timeline so overtime / terminal-slot paths are hit,
        // but cap at a sane bound to keep the test fast.
        val sampleOffsets = buildList {
            add(0L)
            add(30_000L)
            add(60_000L)
            add(5 * 60_000L)
            add(24 * 60_000L)
            add(25 * 60_000L)
            add(26 * 60_000L)
            add(55 * 60_000L)
            add(120 * 60_000L)
            add(6 * 60 * 60_000L)
        }

        val sharedEquivalent = item.toShared()

        sampleOffsets.forEach { offset ->
            val nowMillis = baseStartMillis + offset
            val appSnap = item.computePomodoroSnapshot(nowMillis)
            val sharedSnap = sharedEquivalent.computePomodoroSnapshot(nowMillis)

            val context = "work=${item.pomodoroWorkPeriods} breakCount=${item.pomodoroBreakCount} " +
                "status=${item.status} phase=${item.pomodoroPhase} offset=$offset"

            assertEquals("currentPhase [$context]", sharedSnap.currentPhase, appSnap.currentPhase.name)
            assertEquals("currentPeriodIndex [$context]", sharedSnap.currentPeriodIndex, appSnap.currentPeriodIndex)
            assertEquals("totalWorkPeriods [$context]", sharedSnap.totalWorkPeriods, appSnap.totalWorkPeriods)
            assertEquals("totalBreakCount [$context]", sharedSnap.totalBreakCount, appSnap.totalBreakCount)
            assertEquals("phaseDurationSeconds [$context]", sharedSnap.phaseDurationSeconds, appSnap.phaseDurationSeconds)
            assertEquals("phaseElapsedSeconds [$context]", sharedSnap.phaseElapsedSeconds, appSnap.phaseElapsedSeconds)
            assertEquals("phaseRemainingSeconds [$context]", sharedSnap.phaseRemainingSeconds, appSnap.phaseRemainingSeconds)
            assertEquals("overtimeSeconds [$context]", sharedSnap.overtimeSeconds, appSnap.overtimeSeconds)
            assertEquals("phaseFraction [$context]", sharedSnap.phaseFraction, appSnap.phaseFraction, 1e-6f)
            assertEquals("overallFraction [$context]", sharedSnap.overallFraction, appSnap.overallFraction, 1e-6f)
            assertEquals("activeSlotIndex [$context]", sharedSnap.activeSlotIndex, appSnap.activeSlotIndex)
            assertEquals("slotCount [$context]", sharedSnap.slots.size, appSnap.slots.size)

            sharedSnap.slots.indices.forEach { i ->
                val sharedSlot = sharedSnap.slots[i]
                val appSlot = appSnap.slots[i]
                assertEquals("slot[$i].isBreak [$context]", sharedSlot.isBreak, appSlot.isBreak)
                assertEquals("slot[$i].index [$context]", sharedSlot.index, appSlot.index)
                assertEquals("slot[$i].durationMinutes [$context]", sharedSlot.durationMinutes, appSlot.durationMinutes)
                assertEquals("slot[$i].label [$context]", sharedSlot.label, appSlot.label)
                val expectedState = when {
                    sharedSlot.isCompleted -> PomodoroSlotState.COMPLETED
                    sharedSlot.isActive -> PomodoroSlotState.ACTIVE
                    else -> PomodoroSlotState.UPCOMING
                }
                assertEquals("slot[$i].state [$context]", expectedState, appSlot.state)
            }

            val sharedNext = sharedSnap.nextSlot
            val appNext = appSnap.nextSlot
            if (sharedNext == null) {
                assertTrue("nextSlot should be null [$context]", appNext == null)
            } else {
                assertTrue("nextSlot should be present [$context]", appNext != null)
                assertEquals("nextSlot.isBreak [$context]", sharedNext.isBreak, appNext!!.isBreak)
                assertEquals("nextSlot.index [$context]", sharedNext.index, appNext.index)
                assertEquals("nextSlot.durationMinutes [$context]", sharedNext.durationMinutes, appNext.durationMinutes)
                assertEquals("nextSlot.label [$context]", sharedNext.label, appNext.label)
            }

            // Derived accessors must agree too.
            assertEquals(
                "liveElapsedSeconds [$context]",
                sharedEquivalent.liveElapsedSeconds(nowMillis),
                item.liveElapsedSeconds(nowMillis)
            )
            assertEquals(
                "liveProgressFraction [$context]",
                sharedEquivalent.liveProgressFraction(nowMillis),
                item.liveProgressFraction(nowMillis),
                1e-6f
            )
        }

        // Config-derived values must agree regardless of timestamp.
        assertEquals(item.effectiveWorkPeriods, sharedEquivalent.effectiveWorkPeriods)
        assertEquals(item.effectiveWorkMinutes, sharedEquivalent.effectiveWorkMinutes)
        assertEquals(item.effectiveBreakCount, sharedEquivalent.effectiveBreakCount)
        assertEquals(item.effectiveBreakMinutes, sharedEquivalent.effectiveBreakMinutes)
        assertEquals(item.totalWorkMinutes, sharedEquivalent.totalWorkMinutes)
        assertEquals(item.totalBreakMinutes, sharedEquivalent.totalBreakMinutes)
        assertEquals(item.totalPomodoroMinutes, sharedEquivalent.totalPomodoroMinutes)
        assertEquals(item.projectedSeconds, sharedEquivalent.projectedSeconds)
    }

    @Test
    fun enginesAgreeAcrossWorkAndBreakCountMatrix() {
        for (workPeriods in 1L..4L) {
            // pomodoroBreakCount may legitimately range 0..workPeriods
            for (breakCount in 0L..workPeriods) {
                val item = WorkItem(
                    id = "matrix_${workPeriods}_$breakCount",
                    title = "Matrix $workPeriods x $breakCount",
                    projectedDurationMinutes = 50L,
                    pomodoroWorkMinutes = 25L,
                    pomodoroBreakMinutes = 5L,
                    pomodoroWorkPeriods = workPeriods,
                    pomodoroBreakCount = breakCount,
                    pomodoroPhase = PomodoroPhase.WORK.name,
                    currentPeriodIndex = 1L,
                    phaseElapsedSeconds = 300L,
                    elapsedSeconds = 300L,
                    sessionStartedAtMillis = baseStartMillis,
                    status = WorkStatus.IN_PROGRESS.name
                )
                assertParityAcrossTime(item)
            }
        }
    }

    @Test
    fun enginesAgreeWhenObservingBreakSlots() {
        for (workPeriods in 1L..3L) {
            for (breakIndex in 1L..workPeriods) {
                val item = WorkItem(
                    id = "brk_${workPeriods}_$breakIndex",
                    title = "Break observation $breakIndex",
                    projectedDurationMinutes = 50L,
                    pomodoroWorkMinutes = 25L,
                    pomodoroBreakMinutes = 5L,
                    pomodoroWorkPeriods = workPeriods,
                    pomodoroBreakCount = workPeriods,
                    pomodoroPhase = PomodoroPhase.BREAK.name,
                    currentPeriodIndex = breakIndex,
                    phaseElapsedSeconds = 60L,
                    elapsedSeconds = 1_500L,
                    sessionStartedAtMillis = baseStartMillis,
                    status = WorkStatus.IN_PROGRESS.name
                )
                assertParityAcrossTime(item)
            }
        }
    }

    @Test
    fun enginesAgreeForEveryStatus() {
        WorkStatus.entries.forEach { status ->
            val item = WorkItem(
                id = "status_${status.name}",
                title = "Status ${status.label}",
                projectedDurationMinutes = 50L,
                pomodoroWorkMinutes = 25L,
                pomodoroBreakMinutes = 5L,
                pomodoroWorkPeriods = 2L,
                pomodoroBreakCount = 1L,
                pomodoroPhase = PomodoroPhase.WORK.name,
                currentPeriodIndex = 1L,
                phaseElapsedSeconds = 60L,
                elapsedSeconds = 60L,
                progressPercent = 25L,
                // Paused/Done items must not be treated as running even with a start stamp.
                sessionStartedAtMillis = if (status == WorkStatus.IN_PROGRESS) baseStartMillis else 0L,
                status = status.name
            )
            assertParityAcrossTime(item)
        }
    }

    @Test
    fun enginesAgreeForLegacyItemsWithoutPomodoroFields() {
        val legacyItems = listOf(
            WorkItem(id = "legacy_a", title = "Legacy 45m", projectedDurationMinutes = 45L),
            WorkItem(
                id = "legacy_b",
                title = "Legacy defaults",
                projectedDurationMinutes = 50L,
                pomodoroWorkMinutes = 0L,
                pomodoroWorkPeriods = 0L,
                pomodoroBreakCount = -1L,
                status = WorkStatus.IN_PROGRESS.name,
                sessionStartedAtMillis = baseStartMillis
            ),
            WorkItem(
                id = "legacy_c",
                title = "Legacy break with zero breaks",
                projectedDurationMinutes = 30L,
                pomodoroWorkMinutes = 30L,
                pomodoroWorkPeriods = 1L,
                pomodoroBreakCount = 0L,
                // Phase says BREAK but there is no break slot configured.
                pomodoroPhase = PomodoroPhase.BREAK.name,
                currentPeriodIndex = 1L,
                status = WorkStatus.IN_PROGRESS.name,
                sessionStartedAtMillis = baseStartMillis
            )
        )
        legacyItems.forEach { assertParityAcrossTime(it) }
    }

    @Test
    fun enginesAgreeWhenPeriodIndexIsOutOfRange() {
        val outOfRange = listOf(
            WorkItem(
                id = "oob_high",
                title = "Period index past timeline",
                pomodoroWorkMinutes = 25L,
                pomodoroWorkPeriods = 2L,
                pomodoroBreakCount = 1L,
                currentPeriodIndex = 9L,
                status = WorkStatus.IN_PROGRESS.name,
                sessionStartedAtMillis = baseStartMillis
            ),
            WorkItem(
                id = "oob_zero",
                title = "Period index zero",
                pomodoroWorkMinutes = 25L,
                pomodoroWorkPeriods = 2L,
                pomodoroBreakCount = 1L,
                currentPeriodIndex = 0L,
                status = WorkStatus.IN_PROGRESS.name,
                sessionStartedAtMillis = baseStartMillis
            ),
            WorkItem(
                id = "oob_negative_elapsed",
                title = "Negative elapsed",
                pomodoroWorkMinutes = 25L,
                pomodoroWorkPeriods = 1L,
                pomodoroBreakCount = 0L,
                phaseElapsedSeconds = -500L,
                elapsedSeconds = -500L,
                status = WorkStatus.IN_PROGRESS.name,
                sessionStartedAtMillis = baseStartMillis
            )
        )
        outOfRange.forEach { assertParityAcrossTime(it) }
    }

    @Test
    fun enginesAgreeWhenObservedBeforeSessionStart() {
        // Clock skew / device time change can put `now` before `sessionStartedAtMillis`.
        val item = WorkItem(
            id = "skew",
            title = "Skewed clock",
            pomodoroWorkMinutes = 25L,
            pomodoroWorkPeriods = 2L,
            pomodoroBreakCount = 1L,
            phaseElapsedSeconds = 100L,
            status = WorkStatus.IN_PROGRESS.name,
            sessionStartedAtMillis = baseStartMillis
        )
        val shared = item.toShared()
        val nowBeforeStart = baseStartMillis - 60_000L
        val appSnap = item.computePomodoroSnapshot(nowBeforeStart)
        val sharedSnap = shared.computePomodoroSnapshot(nowBeforeStart)
        assertEquals(sharedSnap.phaseElapsedSeconds, appSnap.phaseElapsedSeconds)
        assertEquals(sharedSnap.phaseRemainingSeconds, appSnap.phaseRemainingSeconds)
        assertEquals(sharedSnap.overtimeSeconds, appSnap.overtimeSeconds)
        assertEquals(sharedSnap.overallFraction, appSnap.overallFraction, 1e-6f)
    }
}

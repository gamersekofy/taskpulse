package com.example.shared

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Locks the session state-transition rules that were previously duplicated across
 * `TaskPulseRepository`, `WatchFirestoreRepository`, and `WatchSyncCoordinator`'s
 * optimistic mirror. If the phase/period reset rules ever change, they change here once.
 */
class SessionTransitionsTest {

    private val startMillis = 1_000_000L

    private fun pausedSample(): SharedWorkItem = SharedWorkItem(
        id = "i1",
        title = "Sample",
        status = "PAUSED",
        pomodoroWorkMinutes = 25L,
        pomodoroBreakMinutes = 5L,
        pomodoroWorkPeriods = 2L,
        pomodoroBreakCount = 1L,
        pomodoroPhase = "WORK",
        currentPeriodIndex = 1L,
        phaseElapsedSeconds = 300L,
        elapsedSeconds = 300L,
        progressPercent = 20L
    )

    private fun runningSample(): SharedWorkItem = pausedSample().copy(
        status = "IN_PROGRESS",
        sessionStartedAtMillis = startMillis
    )

    // ---- startedAt -----------------------------------------------------------

    @Test
    fun startingAFreshTodoResetsTimelineToWorkOne() {
        val todo = pausedSample().copy(
            status = "TODO",
            pomodoroPhase = "BREAK",
            currentPeriodIndex = 2L,
            phaseElapsedSeconds = 900L
        )
        val update = todo.startedAt(startMillis)
        assertEquals("IN_PROGRESS", update.status)
        assertEquals("WORK", update.pomodoroPhase)
        assertEquals(1L, update.currentPeriodIndex)
        assertEquals(0L, update.phaseElapsedSeconds)
        assertEquals(startMillis.coerceAtLeast(1L), update.sessionStartedAtMillis)
    }

    @Test
    fun resumingAPausedItemPreservesItsPhaseAndPeriod() {
        val paused = pausedSample().copy(
            pomodoroPhase = "BREAK",
            currentPeriodIndex = 2L,
            phaseElapsedSeconds = 42L
        )
        val update = paused.startedAt(startMillis)
        assertEquals("IN_PROGRESS", update.status)
        assertEquals("BREAK", update.pomodoroPhase)
        assertEquals(2L, update.currentPeriodIndex)
        assertEquals(42L, update.phaseElapsedSeconds)
    }

    @Test
    fun startClampsOutOfRangePeriodIndex() {
        val paused = pausedSample().copy(currentPeriodIndex = 99L)
        assertEquals(12L, paused.startedAt(startMillis).currentPeriodIndex)
    }

    // ---- pausedAt ------------------------------------------------------------

    @Test
    fun pausingCapturesLiveCursorAndFreezesCountdown() {
        val running = runningSample()
        // 5 minutes into a 25 minute Work 1.
        val update = running.pausedAt(startMillis + 300_000L)
        assertEquals("PAUSED", update.status)
        assertEquals(0L, update.sessionStartedAtMillis)
        assertEquals(600L, update.phaseElapsedSeconds)
        assertEquals(600L, update.elapsedSeconds)
        assertEquals("WORK", update.pomodoroPhase)
    }

    @Test
    fun pausingNeverRegressesManualProgress() {
        // Manual progressPercent already higher than the timeline fraction must not drop back down.
        val running = runningSample().copy(progressPercent = 80L)
        assertEquals(80L, running.pausedAt(startMillis).progressPercent)
        val update = running.pausedAt(startMillis + 60_000L)
        assertTrue("expected progress >= 80%, got ${update.progressPercent}", update.progressPercent >= 80L)
        assertTrue("expected progress < 100%", update.progressPercent < 100L)
    }

    @Test
    fun pausingNeverReportsCompletion() {
        // Even deep into the timeline, pause must not jump to 100 — only complete does that.
        val running = runningSample().copy(
            pomodoroPhase = "BREAK",
            currentPeriodIndex = 1L,
            phaseElapsedSeconds = 300L
        )
        val update = running.pausedAt(startMillis + 3_600_000L)
        assertTrue("pause must not mark 100%", update.progressPercent < 100L)
    }

    // ---- advancedAt ----------------------------------------------------------

    @Test
    fun advancingWhileRunningMovesToNextSlotAndKeepsRunning() {
        val running = runningSample()
        val snap = running.computePomodoroSnapshot(startMillis)
        val next = snap.nextSlot!!
        assertTrue("expected the next slot to be a break", next.isBreak)

        val update = running.advancedAt(startMillis, next, keepRunning = true)
        assertEquals("IN_PROGRESS", update.status)
        assertEquals("BREAK", update.pomodoroPhase)
        assertEquals(next.index.toLong(), update.currentPeriodIndex)
        assertEquals(0L, update.phaseElapsedSeconds)
        assertEquals(startMillis, update.sessionStartedAtMillis)
    }

    @Test
    fun advancingWhilePausedLandsOnPaused() {
        val paused = pausedSample()
        val next = paused.computePomodoroSnapshot(startMillis).nextSlot!!
        val update = paused.advancedAt(startMillis, next, keepRunning = false)
        assertEquals("PAUSED", update.status)
        assertEquals(0L, update.sessionStartedAtMillis)
    }

    @Test
    fun advancingPastTheFinalSlotCompletesTheItem() {
        val running = runningSample()
        val update = running.advancedAt(startMillis, nextSlot = null, keepRunning = true)
        assertEquals("DONE", update.status)
        assertEquals(100L, update.progressPercent)
        assertEquals(0L, update.sessionStartedAtMillis)
        assertEquals(0L, update.phaseElapsedSeconds)
    }

    // ---- previousSlot / rewoundAt --------------------------------------------

    @Test
    fun previousSlotStepsOneSlotBackIncludingBreaks() {
        // Timeline: Work 1 (25m), Break 1 (5m), Work 2 (25m)
        val work1 = pausedSample().copy(pomodoroPhase = "WORK", currentPeriodIndex = 1L)
        assertNull(work1.computePomodoroSnapshot(startMillis).previousSlot)

        val break1 = pausedSample().copy(pomodoroPhase = "BREAK", currentPeriodIndex = 1L)
        val prevFromBreak = break1.computePomodoroSnapshot(startMillis).previousSlot!!
        assertFalse(prevFromBreak.isBreak)
        assertEquals(1, prevFromBreak.index)

        val work2 = pausedSample().copy(pomodoroPhase = "WORK", currentPeriodIndex = 2L)
        val prevFromWork2 = work2.computePomodoroSnapshot(startMillis).previousSlot!!
        assertTrue(prevFromWork2.isBreak)
        assertEquals(1, prevFromWork2.index)
    }

    @Test
    fun rewindingWhileRunningResetsPhaseClockAndPreservesRunningState() {
        val inBreak = runningSample().copy(
            pomodoroPhase = "BREAK",
            currentPeriodIndex = 1L,
            phaseElapsedSeconds = 120L,
            progressPercent = 50L
        )
        val now = startMillis + 30_000L
        val prev = inBreak.computePomodoroSnapshot(now).previousSlot!!
        val update = inBreak.rewoundAt(now, prev, keepRunning = true)

        assertEquals("IN_PROGRESS", update.status)
        assertEquals("WORK", update.pomodoroPhase)
        assertEquals(1L, update.currentPeriodIndex)
        assertEquals(0L, update.phaseElapsedSeconds)
        assertEquals(0L, update.progressPercent)
        assertEquals(now, update.sessionStartedAtMillis)

        // From Work 2 back to Break 1 lowers progress to Break 1 start share: 25 / 55 = 45%.
        val inWork2 = runningSample().copy(
            pomodoroPhase = "WORK",
            currentPeriodIndex = 2L,
            phaseElapsedSeconds = 60L,
            progressPercent = 70L
        )
        val prevBreak = inWork2.computePomodoroSnapshot(now).previousSlot!!
        val backToBreak = inWork2.rewoundAt(now, prevBreak, keepRunning = true)
        assertEquals("BREAK", backToBreak.pomodoroPhase)
        assertEquals(1L, backToBreak.currentPeriodIndex)
        assertEquals(45L, backToBreak.progressPercent)
    }

    @Test
    fun rewindingWhilePausedLandsOnPaused() {
        val pausedBreak = pausedSample().copy(pomodoroPhase = "BREAK", currentPeriodIndex = 1L, progressPercent = 48L)
        val prev = pausedBreak.computePomodoroSnapshot(startMillis).previousSlot!!
        val update = pausedBreak.rewoundAt(startMillis, prev, keepRunning = false)
        assertEquals("PAUSED", update.status)
        assertEquals(0L, update.sessionStartedAtMillis)
        assertEquals("WORK", update.pomodoroPhase)
        assertEquals(0L, update.progressPercent)
    }

    // ---- progressUpdatedAt / delta-based liveProgressFraction ----------------

    @Test
    fun loweringManualProgressBelowPomodoroStaysLoweredAndPersistsOnPause() {
        // 20m already elapsed in Work 1 (~36% of 55m timeline).
        val running = runningSample().copy(
            phaseElapsedSeconds = 1_200L,
            elapsedSeconds = 1_200L,
            progressPercent = 40L
        )
        val checkpointMillis = startMillis + 60_000L
        val (checkpointUpdate, rolledOver) = running.progressUpdatedAt(checkpointMillis, 10L)
        assertFalse(rolledOver)
        assertEquals(10L, checkpointUpdate.progressPercent)
        assertEquals(checkpointMillis, checkpointUpdate.sessionStartedAtMillis)
        assertEquals(1_260L, checkpointUpdate.phaseElapsedSeconds)

        val checkpointed = running.applySessionUpdate(checkpointUpdate)
        assertEquals(0.10f, checkpointed.liveProgressFraction(checkpointMillis), 0.001f)

        // 60s later: grows smoothly from 10% (10% + 60/3300 ~= 11.8%), never snaps back to 40%.
        val pauseMillis = checkpointMillis + 60_000L
        val liveAfterMinute = checkpointed.liveProgressFraction(pauseMillis)
        assertTrue("expected ~0.118, got $liveAfterMinute", liveAfterMinute in 0.11f..0.13f)

        val paused = checkpointed.applySessionUpdate(checkpointed.pausedAt(pauseMillis))
        assertEquals(11L, paused.progressPercent)
        assertEquals(0.11f, paused.liveProgressFraction(pauseMillis + 600_000L), 0.001f)

        // Setting 100% completes the item.
        val (doneUpdate, doneRolled) = paused.progressUpdatedAt(pauseMillis, 100L)
        assertFalse(doneRolled)
        assertEquals("DONE", doneUpdate.status)
        assertEquals(100L, doneUpdate.progressPercent)
    }

    // ---- completedAt / reopenedAt --------------------------------------------

    @Test
    fun completingMarksDoneAndFreezesElapsed() {
        val running = runningSample()
        val update = running.completedAt(startMillis + 120_000L)
        assertEquals("DONE", update.status)
        assertEquals(100L, update.progressPercent)
        assertEquals(0L, update.sessionStartedAtMillis)
        assertTrue("elapsed should include live time", update.elapsedSeconds >= 120L)
    }

    @Test
    fun reopeningResetsToWorkOneAndRestoresProgress() {
        val done = pausedSample().copy(
            status = "DONE",
            elapsedSeconds = 1_500L, // half of 2x25 = 50min projected
            pomodoroPhase = "BREAK",
            currentPeriodIndex = 2L,
            phaseElapsedSeconds = 200L,
            progressPercent = 100L
        )
        val update = done.reopenedAt()
        assertEquals("TODO", update.status)
        assertEquals("WORK", update.pomodoroPhase)
        assertEquals(1L, update.currentPeriodIndex)
        assertEquals(0L, update.phaseElapsedSeconds)
        assertEquals(0L, update.sessionStartedAtMillis)
        // 1500s / 3000s projected = 50%
        assertEquals(50L, update.progressPercent)
        assertTrue("reopen must never restore 100%", update.progressPercent <= 95L)
    }

    // ---- Field map -----------------------------------------------------------

    @Test
    fun firestoreFieldsCoverEveryMutableSessionKey() {
        val update = pausedSample().startedAt(startMillis)
        val fields = update.toFirestoreFields()
        val expected = setOf(
            "status",
            "progressPercent",
            "elapsedSeconds",
            "sessionStartedAtMillis",
            "pomodoroPhase",
            "currentPeriodIndex",
            "phaseElapsedSeconds"
        )
        assertEquals(expected, fields.keys)
        // These are exactly the keys firestore.rules permits on the live-transition branch;
        // `updatedAt` is added by the repository as a server timestamp.
        assertTrue("must not write updatedAt (server timestamp)", "updatedAt" !in fields)
    }

    // ---- applySessionUpdate --------------------------------------------------

    @Test
    fun applySessionUpdateMirrorsTheUpdateOntoTheItem() {
        val running = runningSample()
        val update = running.pausedAt(startMillis + 60_000L)
        val applied = running.applySessionUpdate(update)
        assertEquals(update.status, applied.status)
        assertEquals(update.progressPercent, applied.progressPercent)
        assertEquals(update.elapsedSeconds, applied.elapsedSeconds)
        assertEquals(update.sessionStartedAtMillis, applied.sessionStartedAtMillis)
        assertEquals(update.pomodoroPhase, applied.pomodoroPhase)
        assertEquals(update.currentPeriodIndex, applied.currentPeriodIndex)
        assertEquals(update.phaseElapsedSeconds, applied.phaseElapsedSeconds)
        // Identity/config fields must be untouched.
        assertEquals(running.id, applied.id)
        assertEquals(running.title, applied.title)
        assertEquals(running.pomodoroWorkPeriods, applied.pomodoroWorkPeriods)
    }
}

package com.example.shared

import org.junit.Assert.assertEquals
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
        // Manual progressPercent already higher than the timeline fraction must win.
        val running = runningSample().copy(progressPercent = 80L)
        val update = running.pausedAt(startMillis + 60_000L)
        assertEquals(80L, update.progressPercent)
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

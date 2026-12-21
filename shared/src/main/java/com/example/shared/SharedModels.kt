package com.example.shared

// NOTE: stability is declared for these types via Compose's `stabilityConfigurationFile`
// (see gradle/compose-stability.conf and the composeCompiler {} blocks in app/wear), not with
// @Immutable annotations. :shared deliberately has no Compose dependency so its logic stays
// testable as pure JVM code.
data class SharedPomodoroSlot(
    val isBreak: Boolean,
    val index: Int,
    val durationMinutes: Long,
    val isCompleted: Boolean = false,
    val isActive: Boolean = false
) {
    val label: String
        get() = if (isBreak) "Break $index" else "Work $index"
}

data class SharedPomodoroSnapshot(
    val currentPhase: String,
    val currentPeriodIndex: Long,
    val totalWorkPeriods: Long,
    val totalBreakCount: Long,
    val phaseDurationSeconds: Long,
    val phaseElapsedSeconds: Long,
    val phaseRemainingSeconds: Long,
    val overtimeSeconds: Long,
    val phaseFraction: Float,
    val overallFraction: Float,
    val slots: List<SharedPomodoroSlot>,
    val activeSlotIndex: Int,
    val nextSlot: SharedPomodoroSlot?,
    val previousSlot: SharedPomodoroSlot? = null
)

data class SharedProject(
    val id: String = "",
    val userId: String = "",
    val name: String = "",
    val description: String = "",
    val colorKey: String = "CORAL",
    val iconKey: String = "ROCKET",
    val deadlineMillis: Long = 0L,
    val archived: Boolean = false,
    val autoDeleteOnComplete: Boolean = false,
    val protectedProject: Boolean = false,
    val createdAtMillis: Long = 0L,
    val updatedAtMillis: Long = 0L
)

data class SharedWorkItem(
    val id: String = "",
    val userId: String = "",
    val projectId: String = "",
    val title: String = "",
    val notes: String = "",
    val priority: String = "MEDIUM",
    val status: String = "TODO",
    val scheduledStartMillis: Long = 0L,
    val scheduleHasTime: Boolean = true,
    val projectedDurationMinutes: Long = 50L,
    val deadlineMillis: Long = 0L,
    val deadlineHasTime: Boolean = false,
    val progressPercent: Long = 0L,
    val elapsedSeconds: Long = 0L,
    val sessionStartedAtMillis: Long = 0L,
    val pomodoroWorkMinutes: Long = 0L,
    val pomodoroBreakMinutes: Long = 5L,
    val pomodoroWorkPeriods: Long = 0L,
    val pomodoroBreakCount: Long = -1L,
    val pomodoroPhase: String = "WORK",
    val currentPeriodIndex: Long = 1L,
    val phaseElapsedSeconds: Long = 0L,
    val recurrenceType: String = SharedRecurrenceEngine.RECURRENCE_NONE,
    val recurrenceDaysMask: Long = 0L,
    val recurrenceIntervalDays: Long = 1L,
    val recurrenceMaxCount: Long = 0L,
    val recurrenceCompletedCount: Long = 0L,
    val recurrenceEndAfterDays: Long = 0L,
    val recurrenceEndAnchorMillis: Long = 0L,
    val recurrenceSeriesFinished: Boolean = false,
    val enableDndDuringFocus: Boolean = false,
    val publicName: String = "",
    val cardFinishOverride: String = "",
    val createdAtMillis: Long = 0L,
    val updatedAtMillis: Long = 0L
) {
    val isScheduled: Boolean
        get() = scheduledStartMillis > 0L

    val isDayOnlySchedule: Boolean
        get() = scheduledStartMillis > 0L && !scheduleHasTime

    val isRecurring: Boolean
        get() = SharedRecurrenceEngine.isRecurring(
            recurrenceType = recurrenceType,
            recurrenceDaysMask = recurrenceDaysMask,
            recurrenceIntervalDays = recurrenceIntervalDays
        )

    fun recurrenceSummary(): String = SharedRecurrenceEngine.formatSummaryLabel(
        recurrenceType = recurrenceType,
        recurrenceDaysMask = recurrenceDaysMask,
        recurrenceIntervalDays = recurrenceIntervalDays
    )

    fun recurrenceBoundBadge(): String? = SharedRecurrenceEngine.formatBoundBadgeLabel(
        status = status,
        recurrenceType = recurrenceType,
        recurrenceDaysMask = recurrenceDaysMask,
        recurrenceIntervalDays = recurrenceIntervalDays,
        recurrenceMaxCount = recurrenceMaxCount,
        recurrenceCompletedCount = recurrenceCompletedCount,
        recurrenceEndAfterDays = recurrenceEndAfterDays,
        recurrenceEndAnchorMillis = recurrenceEndAnchorMillis,
        recurrenceSeriesFinished = recurrenceSeriesFinished
    )

    val effectiveWorkPeriods: Long
        get() = if (pomodoroWorkPeriods > 0L) pomodoroWorkPeriods.coerceIn(1L, 12L) else 1L

    val effectiveWorkMinutes: Long
        get() = if (pomodoroWorkMinutes > 0L) {
            pomodoroWorkMinutes.coerceIn(1L, 120L)
        } else {
            projectedDurationMinutes.coerceIn(1L, 120L)
        }

    val effectiveBreakCount: Long
        get() = if (pomodoroBreakCount >= 0L) {
            pomodoroBreakCount.coerceIn(0L, effectiveWorkPeriods)
        } else {
            (effectiveWorkPeriods - 1L).coerceAtLeast(0L)
        }

    val effectiveBreakMinutes: Long
        get() = if (pomodoroBreakMinutes > 0L) pomodoroBreakMinutes.coerceIn(1L, 60L) else 5L

    val totalWorkMinutes: Long
        get() = (effectiveWorkPeriods * effectiveWorkMinutes).coerceIn(1L, 1440L)

    val totalBreakMinutes: Long
        get() = effectiveBreakCount * effectiveBreakMinutes

    val totalPomodoroMinutes: Long
        get() = totalWorkMinutes + totalBreakMinutes

    val projectedSeconds: Long
        get() = totalWorkMinutes * 60L

    fun computePomodoroSnapshot(nowMillis: Long): SharedPomodoroSnapshot =
        SharedPomodoroEngine.computeSnapshot(
            status = status,
            pomodoroPhase = pomodoroPhase,
            currentPeriodIndex = currentPeriodIndex,
            effectiveWorkPeriods = effectiveWorkPeriods,
            effectiveWorkMinutes = effectiveWorkMinutes,
            effectiveBreakCount = effectiveBreakCount,
            effectiveBreakMinutes = effectiveBreakMinutes,
            phaseElapsedSeconds = phaseElapsedSeconds,
            sessionStartedAtMillis = sessionStartedAtMillis,
            nowMillis = nowMillis
        )

    fun liveElapsedSeconds(nowMillis: Long): Long {
        if (status == "IN_PROGRESS" && sessionStartedAtMillis > 0L && pomodoroPhase == "WORK") {
            val delta = ((nowMillis - sessionStartedAtMillis) / 1000L).coerceAtLeast(0L)
            return (elapsedSeconds + delta).coerceAtMost(8_640_000L)
        }
        return elapsedSeconds.coerceAtLeast(0L)
    }

    fun liveProgressFraction(nowMillis: Long): Float {
        if (status == "DONE") return 1f
        val baseRatio = (progressPercent.coerceIn(0L, 100L) / 100f)
        if (status != "IN_PROGRESS" || sessionStartedAtMillis <= 0L) {
            return baseRatio.coerceIn(0f, 1f)
        }
        val snap = computePomodoroSnapshot(nowMillis)
        val totalTimelineSec = (snap.slots.sumOf { it.durationMinutes }.coerceAtLeast(1L)) * 60L
        val rawDeltaSec = ((nowMillis - sessionStartedAtMillis) / 1000L).coerceAtLeast(0L)
        val remainingBeforeRun = (snap.phaseDurationSeconds - phaseElapsedSeconds.coerceAtLeast(0L)).coerceAtLeast(0L)
        val effectiveDeltaSec = rawDeltaSec.coerceAtMost(remainingBeforeRun)
        val deltaRatio = effectiveDeltaSec.toFloat() / totalTimelineSec.toFloat()
        return (baseRatio + deltaRatio).coerceIn(0f, 1f)
    }

    // ---- Session state transitions -------------------------------------------------
    //
    // These are the single source of truth for how a work item's live-session fields change.
    // They are consumed by the phone Firestore repository, the watch Firestore repository,
    // and WatchSyncCoordinator's optimistic local mirror. Returning a typed [SessionUpdate]
    // (rather than performing writes) keeps them pure and unit-testable, and guarantees the
    // three persistence paths cannot drift in their phase/period reset rules.

    /** Fields written by a session transition; `null` means "leave unchanged". */
    data class SessionUpdate(
        val status: String,
        val progressPercent: Long,
        val elapsedSeconds: Long,
        val sessionStartedAtMillis: Long,
        val pomodoroPhase: String,
        val currentPeriodIndex: Long,
        val phaseElapsedSeconds: Long,
        val scheduledStartMillis: Long? = null,
        val recurrenceCompletedCount: Long? = null,
        val recurrenceSeriesFinished: Boolean? = null
    ) {
        /** Firestore field map (excludes `updatedAt`, which callers add as a server timestamp). */
        fun toFirestoreFields(): Map<String, Any> = buildMap {
            put("status", status)
            put("progressPercent", progressPercent)
            put("elapsedSeconds", elapsedSeconds)
            put("sessionStartedAtMillis", sessionStartedAtMillis)
            put("pomodoroPhase", pomodoroPhase)
            put("currentPeriodIndex", currentPeriodIndex)
            put("phaseElapsedSeconds", phaseElapsedSeconds)
            if (scheduledStartMillis != null) put("scheduledStartMillis", scheduledStartMillis)
            if (recurrenceCompletedCount != null) put("recurrenceCompletedCount", recurrenceCompletedCount)
            if (recurrenceSeriesFinished != null) put("recurrenceSeriesFinished", recurrenceSeriesFinished)
        }
    }

    /**
     * Starting a session. A fresh `TODO` restarts the timeline from Work 1; resuming a
     * `PAUSED` item continues its existing phase/period cursor.
     */
    fun startedAt(nowMillis: Long): SessionUpdate {
        val freshTodo = status == "TODO"
        return SessionUpdate(
            status = "IN_PROGRESS",
            progressPercent = progressPercent.coerceIn(0L, 100L),
            elapsedSeconds = elapsedSeconds.coerceIn(0L, 8_640_000L),
            sessionStartedAtMillis = nowMillis.coerceAtLeast(1L),
            pomodoroPhase = if (freshTodo) "WORK" else pomodoroPhase,
            currentPeriodIndex = if (freshTodo) 1L else currentPeriodIndex.coerceIn(1L, 12L),
            phaseElapsedSeconds = if (freshTodo) 0L else phaseElapsedSeconds.coerceIn(0L, 86_400L)
        )
    }

    /** Pausing captures the live cursor so the countdown and delta-based progress freeze accurately. */
    fun pausedAt(nowMillis: Long): SessionUpdate {
        val snap = computePomodoroSnapshot(nowMillis)
        val savedPercent = (liveProgressFraction(nowMillis) * 100f).toLong().coerceIn(0L, 99L)
        return SessionUpdate(
            status = "PAUSED",
            progressPercent = savedPercent,
            elapsedSeconds = liveElapsedSeconds(nowMillis).coerceIn(0L, 8_640_000L),
            sessionStartedAtMillis = 0L,
            pomodoroPhase = snap.currentPhase,
            currentPeriodIndex = snap.currentPeriodIndex.coerceIn(1L, 12L),
            phaseElapsedSeconds = snap.phaseElapsedSeconds.coerceIn(0L, 86_400L)
        )
    }

    /**
     * Advancing to [nextSlot], or completing/rolling over the item when it is `null`.
     * [keepRunning] is false when a paused item is stepped manually, which lands on PAUSED.
     */
    fun advancedAt(nowMillis: Long, nextSlot: SharedPomodoroSlot?, keepRunning: Boolean): SessionUpdate {
        if (nextSlot == null) return rolledOverOrCompletedAt(nowMillis).first
        val snap = computePomodoroSnapshot(nowMillis)
        val totalTimelineSec = (snap.slots.sumOf { it.durationMinutes }.coerceAtLeast(1L)) * 60L
        val targetIndex = (snap.activeSlotIndex + 1).coerceIn(0, snap.slots.size)
        val priorSec = snap.slots.take(targetIndex).sumOf { it.durationMinutes * 60L }
        val slotStartPercent = ((priorSec.toFloat() / totalTimelineSec.toFloat()) * 100f).toLong()
        return SessionUpdate(
            status = if (keepRunning) "IN_PROGRESS" else "PAUSED",
            progressPercent = slotStartPercent.coerceIn(progressPercent.coerceIn(0L, 99L), 99L),
            elapsedSeconds = liveElapsedSeconds(nowMillis).coerceIn(0L, 8_640_000L),
            sessionStartedAtMillis = if (keepRunning) nowMillis.coerceAtLeast(1L) else 0L,
            pomodoroPhase = if (nextSlot.isBreak) "BREAK" else "WORK",
            currentPeriodIndex = nextSlot.index.toLong().coerceIn(1L, 12L),
            phaseElapsedSeconds = 0L
        )
    }

    /**
     * Rewinding one slot back to [previousSlot] (including breaks). Resets the target slot's
     * elapsed clock to zero, preserves running/paused state, and lowers progress back to the
     * target slot's start share of the session so an accidental advance is cleanly undone.
     */
    fun rewoundAt(nowMillis: Long, previousSlot: SharedPomodoroSlot, keepRunning: Boolean): SessionUpdate {
        val snap = computePomodoroSnapshot(nowMillis)
        val totalTimelineSec = (snap.slots.sumOf { it.durationMinutes }.coerceAtLeast(1L)) * 60L
        val targetIndex = (snap.activeSlotIndex - 1).coerceAtLeast(0)
        val priorSec = snap.slots.take(targetIndex).sumOf { it.durationMinutes * 60L }
        val slotStartPercent = ((priorSec.toFloat() / totalTimelineSec.toFloat()) * 100f)
            .toLong()
            .coerceIn(0L, 99L)
        return SessionUpdate(
            status = if (keepRunning) "IN_PROGRESS" else "PAUSED",
            progressPercent = slotStartPercent,
            elapsedSeconds = liveElapsedSeconds(nowMillis).coerceIn(0L, 8_640_000L),
            sessionStartedAtMillis = if (keepRunning) nowMillis.coerceAtLeast(1L) else 0L,
            pomodoroPhase = if (previousSlot.isBreak) "BREAK" else "WORK",
            currentPeriodIndex = previousSlot.index.toLong().coerceIn(1L, 12L),
            phaseElapsedSeconds = 0L
        )
    }

    /**
     * Applies a manual progress slider update. At 100%, completes or rolls over recurring items.
     * While `IN_PROGRESS`, checkpoints the running cursor at [nowMillis] so live progress starts
     * immediately from [newPercent] (even below Pomodoro progress) and advances smoothly from there.
     */
    fun progressUpdatedAt(nowMillis: Long, newPercent: Long): Pair<SessionUpdate, Boolean> {
        val clamped = newPercent.coerceIn(0L, 100L)
        if (clamped >= 100L) return rolledOverOrCompletedAt(nowMillis)
        val isRunning = status == "IN_PROGRESS" && sessionStartedAtMillis > 0L
        val snap = if (isRunning) computePomodoroSnapshot(nowMillis) else null
        return SessionUpdate(
            status = status,
            progressPercent = clamped,
            elapsedSeconds = if (isRunning) liveElapsedSeconds(nowMillis).coerceIn(0L, 8_640_000L) else elapsedSeconds.coerceIn(0L, 8_640_000L),
            sessionStartedAtMillis = if (isRunning) nowMillis.coerceAtLeast(1L) else sessionStartedAtMillis.coerceAtLeast(0L),
            pomodoroPhase = snap?.currentPhase ?: pomodoroPhase,
            currentPeriodIndex = (snap?.currentPeriodIndex ?: currentPeriodIndex).coerceIn(1L, 12L),
            phaseElapsedSeconds = (snap?.phaseElapsedSeconds ?: phaseElapsedSeconds).coerceIn(0L, 86_400L)
        ) to false
    }

    fun completedAt(nowMillis: Long): SessionUpdate = SessionUpdate(
        status = "DONE",
        progressPercent = 100L,
        elapsedSeconds = liveElapsedSeconds(nowMillis).coerceIn(0L, 8_640_000L),
        sessionStartedAtMillis = 0L,
        pomodoroPhase = pomodoroPhase,
        currentPeriodIndex = currentPeriodIndex.coerceIn(1L, 12L),
        phaseElapsedSeconds = 0L
    )

    /**
     * Completes a one-time task (`DONE`) OR evaluates bounded recurrence rollover (`TODO` next
     * occurrence with fixed non-recurring deadline, or `DONE` with `recurrenceSeriesFinished = true`
     * when any deadline/count/day-span limit is reached). Returns `(update, wasRolledOver)`.
     */
    fun rolledOverOrCompletedAt(nowMillis: Long): Pair<SessionUpdate, Boolean> {
        if (!isRecurring) {
            return completedAt(nowMillis) to false
        }
        val outcome = SharedRecurrenceEngine.evaluateCompletionRollover(
            scheduledStartMillis = scheduledStartMillis,
            scheduleHasTime = scheduleHasTime,
            deadlineMillis = deadlineMillis,
            deadlineHasTime = deadlineHasTime,
            recurrenceType = recurrenceType,
            recurrenceDaysMask = recurrenceDaysMask,
            recurrenceIntervalDays = recurrenceIntervalDays,
            recurrenceMaxCount = recurrenceMaxCount,
            recurrenceCompletedCount = recurrenceCompletedCount,
            recurrenceEndAfterDays = recurrenceEndAfterDays,
            recurrenceEndAnchorMillis = recurrenceEndAnchorMillis,
            nowMillis = nowMillis
        )
        return if (outcome.seriesFinished) {
            SessionUpdate(
                status = "DONE",
                progressPercent = 100L,
                elapsedSeconds = liveElapsedSeconds(nowMillis).coerceIn(0L, 8_640_000L),
                sessionStartedAtMillis = 0L,
                pomodoroPhase = pomodoroPhase,
                currentPeriodIndex = currentPeriodIndex.coerceIn(1L, 12L),
                phaseElapsedSeconds = 0L,
                recurrenceCompletedCount = outcome.nextCompletedCount,
                recurrenceSeriesFinished = true
            ) to false
        } else {
            SessionUpdate(
                status = "TODO",
                progressPercent = 0L,
                elapsedSeconds = liveElapsedSeconds(nowMillis).coerceIn(0L, 8_640_000L),
                sessionStartedAtMillis = 0L,
                pomodoroPhase = "WORK",
                currentPeriodIndex = 1L,
                phaseElapsedSeconds = 0L,
                scheduledStartMillis = outcome.nextScheduledStartMillis,
                recurrenceCompletedCount = outcome.nextCompletedCount,
                recurrenceSeriesFinished = false
            ) to true
        }
    }

    /** Reopening resets the timeline to Work 1 and restores progress from logged time. */
    fun reopenedAt(): SessionUpdate {
        val adjustedCompleted = if (
            isRecurring &&
            recurrenceMaxCount > 0L &&
            recurrenceCompletedCount >= recurrenceMaxCount
        ) {
            (recurrenceCompletedCount - 1L).coerceAtLeast(0L)
        } else if (isRecurring) {
            recurrenceCompletedCount
        } else {
            null
        }
        return SessionUpdate(
            status = "TODO",
            progressPercent = ((elapsedSeconds.toFloat() / projectedSeconds) * 100f)
                .toLong()
                .coerceIn(0L, 95L),
            elapsedSeconds = elapsedSeconds.coerceIn(0L, 8_640_000L),
            sessionStartedAtMillis = 0L,
            pomodoroPhase = "WORK",
            currentPeriodIndex = 1L,
            phaseElapsedSeconds = 0L,
            recurrenceCompletedCount = adjustedCompleted,
            recurrenceSeriesFinished = if (isRecurring) false else null
        )
    }
}

/** Applies a [SharedWorkItem.SessionUpdate] to this item, for optimistic in-memory mirrors. */
fun SharedWorkItem.applySessionUpdate(update: SharedWorkItem.SessionUpdate): SharedWorkItem = copy(
    status = update.status,
    progressPercent = update.progressPercent,
    elapsedSeconds = update.elapsedSeconds,
    sessionStartedAtMillis = update.sessionStartedAtMillis,
    pomodoroPhase = update.pomodoroPhase,
    currentPeriodIndex = update.currentPeriodIndex,
    phaseElapsedSeconds = update.phaseElapsedSeconds,
    scheduledStartMillis = update.scheduledStartMillis ?: scheduledStartMillis,
    recurrenceCompletedCount = update.recurrenceCompletedCount ?: recurrenceCompletedCount,
    recurrenceSeriesFinished = update.recurrenceSeriesFinished ?: recurrenceSeriesFinished
)

object SharedPomodoroEngine {

    fun buildTimeline(
        effectiveWorkPeriods: Long,
        effectiveWorkMinutes: Long,
        effectiveBreakCount: Long,
        effectiveBreakMinutes: Long
    ): List<SharedPomodoroSlot> {
        val workCount = effectiveWorkPeriods.toInt().coerceIn(1, 12)
        val breakCount = effectiveBreakCount.toInt().coerceIn(0, workCount)
        val result = ArrayList<SharedPomodoroSlot>(workCount + breakCount)
        for (w in 1..workCount) {
            result += SharedPomodoroSlot(
                isBreak = false,
                index = w,
                durationMinutes = effectiveWorkMinutes.coerceIn(1L, 120L)
            )
            if (w <= breakCount) {
                result += SharedPomodoroSlot(
                    isBreak = true,
                    index = w,
                    durationMinutes = effectiveBreakMinutes.coerceIn(1L, 60L)
                )
            }
        }
        return result
    }

    fun computeSnapshot(
        status: String,
        pomodoroPhase: String,
        currentPeriodIndex: Long,
        effectiveWorkPeriods: Long,
        effectiveWorkMinutes: Long,
        effectiveBreakCount: Long,
        effectiveBreakMinutes: Long,
        phaseElapsedSeconds: Long,
        sessionStartedAtMillis: Long,
        nowMillis: Long
    ): SharedPomodoroSnapshot {
        val rawSlots = buildTimeline(
            effectiveWorkPeriods = effectiveWorkPeriods,
            effectiveWorkMinutes = effectiveWorkMinutes,
            effectiveBreakCount = effectiveBreakCount,
            effectiveBreakMinutes = effectiveBreakMinutes
        )
        val isDone = status == "DONE"
        val isRunning = status == "IN_PROGRESS" && sessionStartedAtMillis > 0L

        val desiredIsBreak = pomodoroPhase == "BREAK" && effectiveBreakCount > 0L
        val targetIndex = currentPeriodIndex.toInt().coerceAtLeast(1)
        var activeIdx = rawSlots.indexOfFirst { it.isBreak == desiredIsBreak && it.index == targetIndex }
        if (activeIdx < 0) {
            activeIdx = rawSlots.indexOfFirst { it.isBreak == desiredIsBreak }
        }
        if (activeIdx < 0) {
            activeIdx = 0
        }

        val activeSlot = rawSlots[activeIdx]
        val activePhase = if (activeSlot.isBreak) "BREAK" else "WORK"
        val phaseDurSec = (activeSlot.durationMinutes.coerceAtLeast(1L)) * 60L

        val deltaSec = if (isRunning) ((nowMillis - sessionStartedAtMillis) / 1000L).coerceAtLeast(0L) else 0L
        val curPhaseElapsed = (phaseElapsedSeconds.coerceAtLeast(0L) + deltaSec).coerceAtMost(86_400L)
        val curPhaseRemaining = (phaseDurSec - curPhaseElapsed).coerceAtLeast(0L)
        val overtime = (curPhaseElapsed - phaseDurSec).coerceAtLeast(0L)
        val curPhaseFraction = if (isDone) 1f else (curPhaseElapsed.toFloat() / phaseDurSec.toFloat()).coerceIn(0f, 1f)

        val statefulSlots = rawSlots.mapIndexed { idx, slot ->
            slot.copy(
                isCompleted = isDone || idx < activeIdx,
                isActive = !isDone && idx == activeIdx
            )
        }

        val totalTimelineSec = (rawSlots.sumOf { it.durationMinutes }.coerceAtLeast(1L)) * 60L
        val priorCompletedSec = rawSlots.take(activeIdx).sumOf { it.durationMinutes * 60L }
        val completedWithinActive = curPhaseElapsed.coerceAtMost(phaseDurSec)
        val timelineFraction = if (isDone) {
            1f
        } else {
            ((priorCompletedSec + completedWithinActive).toFloat() / totalTimelineSec.toFloat()).coerceIn(0f, 1f)
        }

        return SharedPomodoroSnapshot(
            currentPhase = activePhase,
            currentPeriodIndex = activeSlot.index.toLong(),
            totalWorkPeriods = effectiveWorkPeriods,
            totalBreakCount = effectiveBreakCount,
            phaseDurationSeconds = phaseDurSec,
            phaseElapsedSeconds = curPhaseElapsed,
            phaseRemainingSeconds = curPhaseRemaining,
            overtimeSeconds = overtime,
            phaseFraction = curPhaseFraction,
            overallFraction = timelineFraction,
            slots = statefulSlots,
            activeSlotIndex = activeIdx,
            nextSlot = rawSlots.getOrNull(activeIdx + 1),
            previousSlot = rawSlots.getOrNull(activeIdx - 1)
        )
    }
}

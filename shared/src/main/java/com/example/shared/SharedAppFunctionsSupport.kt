package com.example.shared

import java.util.Locale

enum class AppFunctionValidationErrorKind {
    INVALID_ARGUMENT,
    NOT_FOUND
}

data class ScopedTaskScheduleAndFocusEdit(
    val scheduledStartMillis: Long? = null,
    val scheduleHasTime: Boolean? = null,
    val deadlineMillis: Long? = null,
    val deadlineHasTime: Boolean? = null,
    val pomodoroWorkMinutes: Long? = null,
    val pomodoroBreakMinutes: Long? = null,
    val pomodoroWorkPeriods: Long? = null,
    val pomodoroBreakCount: Long? = null
)

sealed class ScopedEditValidationResult {
    data class Valid(
        val scheduledStartMillis: Long,
        val scheduleHasTime: Boolean,
        val deadlineMillis: Long,
        val deadlineHasTime: Boolean,
        val pomodoroWorkMinutes: Long,
        val pomodoroBreakMinutes: Long,
        val pomodoroWorkPeriods: Long,
        val pomodoroBreakCount: Long,
        val projectedDurationMinutes: Long
    ) : ScopedEditValidationResult()

    data class Invalid(
        val kind: AppFunctionValidationErrorKind,
        val message: String
    ) : ScopedEditValidationResult()
}

enum class AppFunctionFocusAction {
    START,
    PAUSE,
    RESUME,
    ADVANCE_PHASE;

    companion object {
        fun parse(raw: String): AppFunctionFocusAction? =
            when (raw.trim().uppercase(Locale.US).replace("-", "_").replace(" ", "_")) {
                "START", "BEGIN" -> START
                "PAUSE", "STOP" -> PAUSE
                "RESUME", "CONTINUE" -> RESUME
                "ADVANCE", "ADVANCE_PHASE", "NEXT", "NEXT_PHASE", "SKIP" -> ADVANCE_PHASE
                else -> null
            }
    }
}

object SharedAppFunctionsSupport {

    fun filterProjects(
        projects: List<SharedProject>,
        includeArchived: Boolean = false
    ): List<SharedProject> = projects
        .filter { includeArchived || !it.archived }
        .sortedWith(
            compareBy<SharedProject>(
                { it.archived },
                { it.name.lowercase(Locale.US) }
            )
        )

    fun resolveProject(
        projects: List<SharedProject>,
        projectIdOrName: String
    ): SharedProject? {
        val needle = projectIdOrName.trim()
        if (needle.isEmpty()) return null
        return projects.firstOrNull { it.id == needle }
            ?: projects.firstOrNull { it.name.equals(needle, ignoreCase = true) }
    }

    fun searchTasks(
        projects: List<SharedProject>,
        workItems: List<SharedWorkItem>,
        query: String = "",
        status: String = "",
        dueDateMillis: Long = 0L,
        projectId: String = "",
        includeArchivedProjects: Boolean = false,
        limit: Int = 25
    ): Result<List<SharedWorkItem>> {
        val archivedIds = projects.asSequence()
            .filter { it.archived && it.id.isNotBlank() }
            .map { it.id }
            .toHashSet()

        val normalizedStatus = status.trim().uppercase(Locale.US)
        if (normalizedStatus.isNotEmpty() &&
            normalizedStatus !in setOf("TODO", "IN_PROGRESS", "PAUSED", "DONE", "OPEN")
        ) {
            return Result.failure(
                IllegalArgumentException(
                    "Invalid status '$status'. Expected TODO, IN_PROGRESS, PAUSED, DONE, or OPEN."
                )
            )
        }

        val normalizedProject = projectId.trim()
        val filterInboxOnly = normalizedProject.equals(SharedRecurrenceEngine.INBOX_ROUTE_ID, ignoreCase = true) ||
            normalizedProject.equals(SharedRecurrenceEngine.INBOX_DISPLAY_NAME, ignoreCase = true)

        val resolvedProjectId = when {
            normalizedProject.isEmpty() -> null
            filterInboxOnly -> SharedRecurrenceEngine.INBOX_PROJECT_ID
            else -> resolveProject(projects, normalizedProject)?.id ?: normalizedProject
        }

        val needle = query.trim().lowercase(Locale.US)
        val effectiveLimit = limit.coerceIn(1, 100)

        val filtered = workItems
            .asSequence()
            .filter { item ->
                includeArchivedProjects ||
                    item.projectId.isBlank() ||
                    item.projectId !in archivedIds
            }
            .filter { item ->
                when (normalizedStatus) {
                    "" -> true
                    "OPEN" -> item.status != "DONE"
                    else -> item.status == normalizedStatus
                }
            }
            .filter { item ->
                if (resolvedProjectId == null) {
                    true
                } else {
                    item.projectId == resolvedProjectId
                }
            }
            .filter { item ->
                if (dueDateMillis <= 0L) {
                    true
                } else {
                    (item.deadlineMillis > 0L && SharedTimeFormatting.isSameDay(item.deadlineMillis, dueDateMillis)) ||
                        (item.scheduledStartMillis > 0L && SharedTimeFormatting.isSameDay(item.scheduledStartMillis, dueDateMillis))
                }
            }
            .filter { item ->
                if (needle.isEmpty()) {
                    true
                } else {
                    item.title.lowercase(Locale.US).contains(needle) ||
                        item.notes.lowercase(Locale.US).contains(needle)
                }
            }
            .sortedWith(
                compareBy<SharedWorkItem>(
                    { if (it.status == "IN_PROGRESS") 0 else if (it.status == "PAUSED") 1 else if (it.status == "TODO") 2 else 3 },
                    { if (it.scheduledStartMillis > 0L) it.scheduledStartMillis else Long.MAX_VALUE },
                    { if (it.deadlineMillis > 0L) it.deadlineMillis else Long.MAX_VALUE },
                    { -it.updatedAtMillis }
                )
            )
            .take(effectiveLimit)
            .toList()

        return Result.success(filtered)
    }

    /**
     * Enforces the user's strict edit scope for AI agents: ONLY scheduled work time,
     * due date, and allocated focus/Pomodoro timing may be edited.
     */
    fun validateScopedEdit(
        existing: SharedWorkItem,
        edit: ScopedTaskScheduleAndFocusEdit
    ): ScopedEditValidationResult {
        val hasAnyChange = edit.scheduledStartMillis != null ||
            edit.scheduleHasTime != null ||
            edit.deadlineMillis != null ||
            edit.deadlineHasTime != null ||
            edit.pomodoroWorkMinutes != null ||
            edit.pomodoroBreakMinutes != null ||
            edit.pomodoroWorkPeriods != null ||
            edit.pomodoroBreakCount != null

        if (!hasAnyChange) {
            return ScopedEditValidationResult.Invalid(
                AppFunctionValidationErrorKind.INVALID_ARGUMENT,
                "Provide at least one work time, due date, or focus allocation field to update."
            )
        }

        val rawWorkMinutes = edit.pomodoroWorkMinutes ?: existing.effectiveWorkMinutes
        val rawBreakMinutes = edit.pomodoroBreakMinutes ?: existing.effectiveBreakMinutes
        val rawWorkPeriods = edit.pomodoroWorkPeriods ?: existing.effectiveWorkPeriods
        val rawBreakCount = edit.pomodoroBreakCount ?: existing.effectiveBreakCount

        if (rawWorkMinutes !in 5L..120L) {
            return ScopedEditValidationResult.Invalid(
                AppFunctionValidationErrorKind.INVALID_ARGUMENT,
                "Work session length must be between 5 and 120 minutes."
            )
        }
        if (rawBreakMinutes !in 1L..60L) {
            return ScopedEditValidationResult.Invalid(
                AppFunctionValidationErrorKind.INVALID_ARGUMENT,
                "Break length must be between 1 and 60 minutes."
            )
        }
        if (rawWorkPeriods !in 1L..12L) {
            return ScopedEditValidationResult.Invalid(
                AppFunctionValidationErrorKind.INVALID_ARGUMENT,
                "Focus period count must be between 1 and 12."
            )
        }
        if (rawBreakCount < 0L || rawBreakCount > rawWorkPeriods) {
            return ScopedEditValidationResult.Invalid(
                AppFunctionValidationErrorKind.INVALID_ARGUMENT,
                "Break count must be between 0 and $rawWorkPeriods."
            )
        }

        val resolvedScheduled = edit.scheduledStartMillis ?: existing.scheduledStartMillis
        if (resolvedScheduled < 0L) {
            return ScopedEditValidationResult.Invalid(
                AppFunctionValidationErrorKind.INVALID_ARGUMENT,
                "Scheduled work time cannot be negative."
            )
        }
        val resolvedDeadline = edit.deadlineMillis ?: existing.deadlineMillis
        if (resolvedDeadline < 0L) {
            return ScopedEditValidationResult.Invalid(
                AppFunctionValidationErrorKind.INVALID_ARGUMENT,
                "Due date cannot be negative."
            )
        }

        val resolvedSchedHasTime = edit.scheduleHasTime ?: existing.scheduleHasTime
        val resolvedDeadlineHasTime = edit.deadlineHasTime ?: existing.deadlineHasTime
        val projected = (rawWorkMinutes * rawWorkPeriods).coerceIn(1L, 1440L)

        return ScopedEditValidationResult.Valid(
            scheduledStartMillis = resolvedScheduled,
            scheduleHasTime = resolvedSchedHasTime,
            deadlineMillis = resolvedDeadline,
            deadlineHasTime = resolvedDeadlineHasTime,
            pomodoroWorkMinutes = rawWorkMinutes,
            pomodoroBreakMinutes = rawBreakMinutes,
            pomodoroWorkPeriods = rawWorkPeriods,
            pomodoroBreakCount = rawBreakCount,
            projectedDurationMinutes = projected
        )
    }

    fun resolveProjectName(
        projectId: String,
        projects: List<SharedProject>
    ): String = if (projectId.isBlank()) {
        SharedRecurrenceEngine.INBOX_DISPLAY_NAME
    } else {
        projects.firstOrNull { it.id == projectId }?.name ?: SharedRecurrenceEngine.INBOX_DISPLAY_NAME
    }
}

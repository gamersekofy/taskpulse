package com.example.appfunctions

import androidx.appfunctions.AppFunctionSerializable
import com.example.shared.ProjectStatsCalculator
import com.example.shared.SharedProject
import com.example.shared.SharedWorkItem

/** Summary of a TaskPulse project exposed to on-device AI agents. */
@AppFunctionSerializable(isDescribedByKDoc = true)
data class TaskPulseAppFunctionProject(
    /** Unique project identifier. */
    val id: String,
    /** Display name of the project. */
    val name: String,
    /** Optional short description of the project. */
    val description: String,
    /** Project target deadline in epoch milliseconds, or 0 if unset. */
    val deadlineMillis: Long,
    /** Whether the project is currently archived. */
    val archived: Boolean,
    /** Number of non-completed tasks remaining in this project. */
    val openTaskCount: Int,
    /** Number of completed tasks in this project. */
    val completedTaskCount: Int,
    /** Total allocated focus duration in minutes across tasks in this project. */
    val totalFocusMinutes: Long
)

/** Summary of a TaskPulse work item exposed to on-device AI agents. */
@AppFunctionSerializable(isDescribedByKDoc = true)
data class TaskPulseAppFunctionTask(
    /** Unique task identifier. */
    val id: String,
    /** Owning project ID, or empty string when filed in Inbox. */
    val projectId: String,
    /** Display name of the owning project or Inbox. */
    val projectName: String,
    /** Task title. */
    val title: String,
    /** Task notes. */
    val notes: String,
    /** Priority level: LOW, MEDIUM, or HIGH. */
    val priority: String,
    /** Lifecycle status: TODO, IN_PROGRESS, PAUSED, or DONE. */
    val status: String,
    /** Planned work start time in epoch milliseconds, or 0 if unscheduled. */
    val scheduledStartMillis: Long,
    /** Whether the planned work start includes a specific time of day. */
    val scheduleHasTime: Boolean,
    /** Firm deadline in epoch milliseconds, or 0 if no deadline is set. */
    val deadlineMillis: Long,
    /** Whether the deadline includes a specific time of day. */
    val deadlineHasTime: Boolean,
    /** Total projected work minutes across all Pomodoro focus periods. */
    val projectedDurationMinutes: Long,
    /** Minutes per focus work interval. */
    val pomodoroWorkMinutes: Long,
    /** Minutes per break interval. */
    val pomodoroBreakMinutes: Long,
    /** Number of focus work intervals per session. */
    val pomodoroWorkPeriods: Long,
    /** Number of scheduled breaks per session. */
    val pomodoroBreakCount: Long,
    /** Current Pomodoro timer phase: WORK or BREAK. */
    val pomodoroPhase: String,
    /** Current 1-based focus/break interval index. */
    val currentPeriodIndex: Long,
    /** Elapsed active focus time in seconds. */
    val elapsedSeconds: Long,
    /** Completion percentage from 0 to 100. */
    val progressPercent: Long,
    /** Whether this task repeats on a recurring schedule. */
    val isRecurring: Boolean,
    /** Whether a bounded recurring series has completed its final occurrence. */
    val recurrenceSeriesFinished: Boolean
)

/** Result returned after archiving, unarchiving, or deleting a project. */
@AppFunctionSerializable(isDescribedByKDoc = true)
data class TaskPulseProjectActionResult(
    /** Unique project identifier that was modified. */
    val projectId: String,
    /** Display name of the affected project. */
    val projectName: String,
    /** True if the project is now archived. */
    val archived: Boolean,
    /** True if the project and its tasks were permanently deleted. */
    val deleted: Boolean,
    /** Number of child tasks affected (e.g. deleted alongside the project). */
    val affectedTaskCount: Int,
    /** Human-readable confirmation summary. */
    val message: String
)

/** Result returned after completing or deleting a task. */
@AppFunctionSerializable(isDescribedByKDoc = true)
data class TaskPulseTaskActionResult(
    /** Unique task identifier. */
    val taskId: String,
    /** Task title. */
    val title: String,
    /** Updated task status after the action (TODO, DONE, or DELETED). */
    val status: String,
    /** True if completing a recurring occurrence rolled the task forward to its next date. */
    val rolledOverToNextOccurrence: Boolean,
    /** True if the final occurrence of a bounded recurring series finished. */
    val recurrenceSeriesFinished: Boolean,
    /** Next scheduled start timestamp in epoch millis when rolled forward, else 0. */
    val nextScheduledStartMillis: Long,
    /** True if the task was deleted. */
    val deleted: Boolean,
    /** Human-readable confirmation summary. */
    val message: String
)

/** Result returned after controlling the Pomodoro focus timer. */
@AppFunctionSerializable(isDescribedByKDoc = true)
data class TaskPulseFocusControlResult(
    /** Focus timer action executed: START, PAUSE, RESUME, or ADVANCE_PHASE. */
    val action: String,
    /** Identifier of the affected focus task. */
    val taskId: String,
    /** Title of the affected focus task. */
    val taskTitle: String,
    /** Updated lifecycle status of the task after the focus control action. */
    val status: String,
    /** Current Pomodoro timer phase: WORK or BREAK. */
    val pomodoroPhase: String,
    /** Current 1-based focus/break interval index. */
    val currentPeriodIndex: Long,
    /** Human-readable confirmation summary. */
    val message: String
)

internal fun SharedProject.toAppFunctionProject(
    items: List<SharedWorkItem>
): TaskPulseAppFunctionProject {
    val owned = items.filter { it.projectId == id }
    val doneCount = owned.count { it.status == "DONE" }
    val totalMinutes = owned.sumOf { it.projectedDurationMinutes.coerceAtLeast(0L) }
    return TaskPulseAppFunctionProject(
        id = id,
        name = name,
        description = description,
        deadlineMillis = deadlineMillis,
        archived = archived,
        openTaskCount = (owned.size - doneCount).coerceAtLeast(0),
        completedTaskCount = doneCount,
        totalFocusMinutes = totalMinutes
    )
}

internal fun SharedWorkItem.toAppFunctionTask(
    projectName: String
): TaskPulseAppFunctionTask {
    return TaskPulseAppFunctionTask(
        id = id,
        projectId = projectId,
        projectName = projectName,
        title = title,
        notes = notes,
        priority = priority,
        status = status,
        scheduledStartMillis = scheduledStartMillis,
        scheduleHasTime = scheduleHasTime,
        deadlineMillis = deadlineMillis,
        deadlineHasTime = deadlineHasTime,
        projectedDurationMinutes = projectedDurationMinutes,
        pomodoroWorkMinutes = effectiveWorkMinutes,
        pomodoroBreakMinutes = effectiveBreakMinutes,
        pomodoroWorkPeriods = effectiveWorkPeriods,
        pomodoroBreakCount = effectiveBreakCount,
        pomodoroPhase = pomodoroPhase,
        currentPeriodIndex = currentPeriodIndex,
        elapsedSeconds = elapsedSeconds,
        progressPercent = progressPercent,
        isRecurring = isRecurring,
        recurrenceSeriesFinished = recurrenceSeriesFinished
    )
}

internal fun selectBestFocusStartCandidate(items: List<SharedWorkItem>): SharedWorkItem? {
    val selection = ProjectStatsCalculator.selectFocus(items)
    return selection.activeRunningItem
        ?: selection.pausedItem
        ?: items.filter { it.status == "TODO" }
            .sortedWith(
                compareBy<SharedWorkItem>(
                    { if (it.priority == "HIGH") 0 else if (it.priority == "MEDIUM") 1 else 2 },
                    { if (it.scheduledStartMillis > 0L) it.scheduledStartMillis else Long.MAX_VALUE },
                    { if (it.deadlineMillis > 0L) it.deadlineMillis else Long.MAX_VALUE }
                )
            )
            .firstOrNull()
}

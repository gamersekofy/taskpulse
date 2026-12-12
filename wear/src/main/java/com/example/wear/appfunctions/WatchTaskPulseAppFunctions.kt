package com.example.wear.appfunctions

import android.content.Context
import androidx.appfunctions.AppFunctionAppUnknownException
import androidx.appfunctions.AppFunctionContext
import androidx.appfunctions.AppFunctionException
import androidx.appfunctions.AppFunctionInvalidArgumentException
import androidx.appfunctions.service.AppFunction
import com.example.shared.AppFunctionFocusAction
import com.example.shared.ScopedTaskScheduleAndFocusEdit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Android AppFunctions entry points for TaskPulse (Wear OS).
 * Strictly exposes read/search for tasks & projects, archive/delete,
 * scoped edits limited to work time / due date / allocated focus time,
 * task completion, and Pomodoro focus session controls on the watch.
 */
class WatchTaskPulseAppFunctions @JvmOverloads constructor(
    private val backendOverride: WatchAppFunctionsBackend? = null
) {

    private fun resolveBackend(appContext: Context): WatchAppFunctionsBackend =
        backendOverride ?: WearCoordinatorAppFunctionsBackend(appContext.applicationContext)

    private inline fun <T> executeGuarded(block: () -> T): T {
        return try {
            block()
        } catch (e: AppFunctionException) {
            throw e
        } catch (e: IllegalArgumentException) {
            throw AppFunctionInvalidArgumentException(e.message ?: "Invalid argument.")
        } catch (e: Exception) {
            throw AppFunctionAppUnknownException(e.message ?: "TaskPulse Watch action failed.")
        }
    }

    /**
     * Lists projects in TaskPulse Watch along with open and completed task counts.
     *
     * @param includeArchived Whether to include archived projects. Defaults to false when omitted.
     * @return The list of projects ordered by archive state and name.
     */
    @AppFunction(isEnabled = true, isDescribedByKDoc = true)
    suspend fun listProjects(
        appFunctionContext: AppFunctionContext,
        includeArchived: Boolean? = null
    ): List<WatchAppFunctionProject> = withContext(Dispatchers.IO) {
        executeGuarded {
            resolveBackend(appFunctionContext.context).listProjects(
                includeArchived = includeArchived ?: false
            )
        }
    }

    /**
     * Gets details for a specific project by its ID or exact name on the watch.
     *
     * @param projectIdOrName Unique project ID or exact case-insensitive project name.
     * @return Project details including task counts and total focus minutes.
     */
    @AppFunction(isEnabled = true, isDescribedByKDoc = true)
    suspend fun getProject(
        appFunctionContext: AppFunctionContext,
        projectIdOrName: String
    ): WatchAppFunctionProject = withContext(Dispatchers.IO) {
        executeGuarded {
            resolveBackend(appFunctionContext.context).getProject(projectIdOrName)
        }
    }

    /**
     * Archives or unarchives a TaskPulse project without deleting its tasks.
     *
     * @param projectId Project ID or exact project name.
     * @param archived True to archive the project, false to unarchive. Defaults to true if omitted.
     * @return Confirmation of the updated archive state.
     */
    @AppFunction(isEnabled = true, isDescribedByKDoc = true)
    suspend fun archiveProject(
        appFunctionContext: AppFunctionContext,
        projectId: String,
        archived: Boolean? = null
    ): WatchProjectActionResult = withContext(Dispatchers.IO) {
        executeGuarded {
            resolveBackend(appFunctionContext.context).archiveProject(
                projectId = projectId,
                archived = archived ?: true
            )
        }
    }

    /**
     * Deletes a TaskPulse project and all tasks inside it.
     *
     * @param projectId Project ID or exact project name to delete.
     * @return Confirmation of project deletion and affected task count.
     */
    @AppFunction(isEnabled = true, isDescribedByKDoc = true)
    suspend fun deleteProject(
        appFunctionContext: AppFunctionContext,
        projectId: String
    ): WatchProjectActionResult = withContext(Dispatchers.IO) {
        executeGuarded {
            resolveBackend(appFunctionContext.context).deleteProject(projectId)
        }
    }

    /**
     * Lists tasks synced to TaskPulse Watch, optionally filtered by status or project.
     *
     * @param status Optional status filter: TODO, IN_PROGRESS, PAUSED, DONE, or OPEN.
     * @param projectId Optional project ID, project name, or "inbox" for unfiled tasks.
     * @param includeArchivedProjects Whether to include tasks belonging to archived projects.
     * @param limit Maximum number of tasks to return (1 to 100, default 25).
     * @return Matching tasks ordered by active focus state and schedule.
     */
    @AppFunction(isEnabled = true, isDescribedByKDoc = true)
    suspend fun listTasks(
        appFunctionContext: AppFunctionContext,
        status: String? = null,
        projectId: String? = null,
        includeArchivedProjects: Boolean? = null,
        limit: Int? = null
    ): List<WatchAppFunctionTask> = withContext(Dispatchers.IO) {
        executeGuarded {
            resolveBackend(appFunctionContext.context).listTasks(
                status = status,
                projectId = projectId,
                includeArchivedProjects = includeArchivedProjects ?: false,
                limit = limit ?: 25
            )
        }
    }

    /**
     * Gets full schedule, deadline, focus allocation, and recurrence status for a task by ID.
     *
     * @param taskId Unique identifier of the task.
     * @return The requested task details.
     */
    @AppFunction(isEnabled = true, isDescribedByKDoc = true)
    suspend fun getTask(
        appFunctionContext: AppFunctionContext,
        taskId: String
    ): WatchAppFunctionTask = withContext(Dispatchers.IO) {
        executeGuarded {
            resolveBackend(appFunctionContext.context).getTask(taskId)
        }
    }

    /**
     * Searches tasks by text, lifecycle status, due date, and project on Wear OS.
     *
     * @param query Optional case-insensitive search text matched against title and notes.
     * @param status Optional status filter: TODO, IN_PROGRESS, PAUSED, DONE, or OPEN.
     * @param dueDateMillis Optional epoch millis selecting tasks due or scheduled on that local date.
     * @param projectId Optional project ID, project name, or "inbox".
     * @param includeArchivedProjects Whether archived project tasks are included.
     * @param limit Maximum number of matching tasks (1 to 100, default 25).
     * @return Matching tasks sorted by focus activity and upcoming dates.
     */
    @AppFunction(isEnabled = true, isDescribedByKDoc = true)
    suspend fun searchTasks(
        appFunctionContext: AppFunctionContext,
        query: String? = null,
        status: String? = null,
        dueDateMillis: Long? = null,
        projectId: String? = null,
        includeArchivedProjects: Boolean? = null,
        limit: Int? = null
    ): List<WatchAppFunctionTask> = withContext(Dispatchers.IO) {
        executeGuarded {
            resolveBackend(appFunctionContext.context).searchTasks(
                query = query,
                status = status,
                dueDateMillis = dueDateMillis,
                projectId = projectId,
                includeArchivedProjects = includeArchivedProjects ?: false,
                limit = limit ?: 25
            )
        }
    }

    /**
     * Edits ONLY a task's planned work time, due date, and allocated Pomodoro focus timing.
     * Omitted (null) fields retain their existing values; pass 0 for scheduledStartMillis or
     * deadlineMillis to clear those dates.
     *
     * @param taskId Unique identifier of the task to update.
     * @param scheduledStartMillis Planned work start timestamp in epoch millis (0 clears work date).
     * @param scheduleHasTime Whether planned work includes a specific time of day.
     * @param deadlineMillis Due date timestamp in epoch millis (0 clears deadline).
     * @param deadlineHasTime Whether the due date includes a specific time of day.
     * @param pomodoroWorkMinutes Minutes per focus work period (5 to 120).
     * @param pomodoroBreakMinutes Minutes per break interval (1 to 60).
     * @param pomodoroWorkPeriods Number of focus work periods per session (1 to 12).
     * @param pomodoroBreakCount Number of breaks per session (0 up to pomodoroWorkPeriods).
     * @return Updated task details reflecting the new schedule and focus allocation.
     */
    @AppFunction(isEnabled = true, isDescribedByKDoc = true)
    suspend fun updateTaskScheduleAndFocus(
        appFunctionContext: AppFunctionContext,
        taskId: String,
        scheduledStartMillis: Long? = null,
        scheduleHasTime: Boolean? = null,
        deadlineMillis: Long? = null,
        deadlineHasTime: Boolean? = null,
        pomodoroWorkMinutes: Long? = null,
        pomodoroBreakMinutes: Long? = null,
        pomodoroWorkPeriods: Long? = null,
        pomodoroBreakCount: Long? = null
    ): WatchAppFunctionTask = withContext(Dispatchers.IO) {
        executeGuarded {
            resolveBackend(appFunctionContext.context).updateTaskScheduleAndFocus(
                taskId = taskId,
                edit = ScopedTaskScheduleAndFocusEdit(
                    scheduledStartMillis = scheduledStartMillis,
                    scheduleHasTime = scheduleHasTime,
                    deadlineMillis = deadlineMillis,
                    deadlineHasTime = deadlineHasTime,
                    pomodoroWorkMinutes = pomodoroWorkMinutes,
                    pomodoroBreakMinutes = pomodoroBreakMinutes,
                    pomodoroWorkPeriods = pomodoroWorkPeriods,
                    pomodoroBreakCount = pomodoroBreakCount
                )
            )
        }
    }

    /**
     * Completes a task, or finishes the current occurrence of a recurring series.
     * Bounded recurring series roll forward until their limit or deadline is reached,
     * after which they are marked DONE with recurrenceSeriesFinished = true.
     *
     * @param taskId Unique identifier of the task to complete.
     * @return Result showing whether the task completed or rolled forward to the next occurrence.
     */
    @AppFunction(isEnabled = true, isDescribedByKDoc = true)
    suspend fun completeTask(
        appFunctionContext: AppFunctionContext,
        taskId: String
    ): WatchTaskActionResult = withContext(Dispatchers.IO) {
        executeGuarded {
            resolveBackend(appFunctionContext.context).completeTask(taskId)
        }
    }

    /**
     * Permanently deletes a single task.
     *
     * @param taskId Unique identifier of the task to delete.
     * @return Confirmation that the task was deleted.
     */
    @AppFunction(isEnabled = true, isDescribedByKDoc = true)
    suspend fun deleteTask(
        appFunctionContext: AppFunctionContext,
        taskId: String
    ): WatchTaskActionResult = withContext(Dispatchers.IO) {
        executeGuarded {
            resolveBackend(appFunctionContext.context).deleteTask(taskId)
        }
    }

    /**
     * Controls the Pomodoro focus timer session on the watch.
     *
     * @param action Timer command: START, PAUSE, RESUME, or ADVANCE_PHASE.
     * @param taskId Optional task ID; when omitted, targets the active, paused, or highest-priority open task.
     * @return Updated focus session status and Pomodoro phase details.
     */
    @AppFunction(isEnabled = true, isDescribedByKDoc = true)
    suspend fun controlFocusSession(
        appFunctionContext: AppFunctionContext,
        action: String,
        taskId: String? = null
    ): WatchFocusControlResult = withContext(Dispatchers.IO) {
        executeGuarded {
            val parsed = AppFunctionFocusAction.parse(action)
                ?: throw AppFunctionInvalidArgumentException(
                    "Invalid focus action '$action'. Expected START, PAUSE, RESUME, or ADVANCE_PHASE."
                )
            resolveBackend(appFunctionContext.context).controlFocusSession(
                action = parsed,
                taskId = taskId
            )
        }
    }
}

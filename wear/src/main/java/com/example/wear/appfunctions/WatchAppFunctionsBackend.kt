package com.example.wear.appfunctions

import android.content.Context
import androidx.appfunctions.AppFunctionAppUnknownException
import androidx.appfunctions.AppFunctionElementNotFoundException
import androidx.appfunctions.AppFunctionInvalidArgumentException
import androidx.appfunctions.AppFunctionPermissionRequiredException
import com.example.shared.AppFunctionFocusAction
import com.example.shared.AppFunctionValidationErrorKind
import com.example.shared.ProjectStatsCalculator
import com.example.shared.ScopedEditValidationResult
import com.example.shared.ScopedTaskScheduleAndFocusEdit
import com.example.shared.SharedAppFunctionsSupport
import com.example.shared.SharedWorkItem
import com.example.shared.applySessionUpdate
import com.example.wear.data.SyncConnectionMode
import com.example.wear.data.WatchDashboardData
import com.example.wear.data.WatchSyncCoordinator
import com.example.wear.data.WatchWorkStatus
import com.example.wear.liveupdates.WatchPomodoroForegroundService
import com.example.wear.surfaces.WatchSurfaceUpdater

/**
 * Strictly scoped backend boundary for TaskPulse Wear OS AppFunctions.
 */
interface WatchAppFunctionsBackend {
    suspend fun listProjects(includeArchived: Boolean): List<WatchAppFunctionProject>
    suspend fun getProject(projectIdOrName: String): WatchAppFunctionProject
    suspend fun archiveProject(projectId: String, archived: Boolean): WatchProjectActionResult
    suspend fun deleteProject(projectId: String): WatchProjectActionResult
    suspend fun listTasks(
        status: String?,
        projectId: String?,
        includeArchivedProjects: Boolean,
        limit: Int
    ): List<WatchAppFunctionTask>
    suspend fun getTask(taskId: String): WatchAppFunctionTask
    suspend fun searchTasks(
        query: String?,
        status: String?,
        dueDateMillis: Long?,
        projectId: String?,
        includeArchivedProjects: Boolean,
        limit: Int
    ): List<WatchAppFunctionTask>
    suspend fun updateTaskScheduleAndFocus(
        taskId: String,
        edit: ScopedTaskScheduleAndFocusEdit
    ): WatchAppFunctionTask
    suspend fun completeTask(taskId: String): WatchTaskActionResult
    suspend fun deleteTask(taskId: String): WatchTaskActionResult
    suspend fun controlFocusSession(
        action: AppFunctionFocusAction,
        taskId: String?
    ): WatchFocusControlResult
}

class WearCoordinatorAppFunctionsBackend(
    private val context: Context
) : WatchAppFunctionsBackend {

    private val appContext: Context = context.applicationContext
    private val coordinator: WatchSyncCoordinator by lazy {
        WatchSyncCoordinator.getInstance(appContext)
    }

    private suspend fun requireReadyDashboard(): WatchDashboardData {
        val dashboard = coordinator.getFreshDashboardForAgent()
        if (dashboard.syncMode == SyncConnectionMode.NEEDS_SETUP &&
            dashboard.userId.isBlank() &&
            dashboard.projects.isEmpty() &&
            dashboard.workItems.isEmpty()
        ) {
            throw AppFunctionPermissionRequiredException(
                "Sign in with Google or connect your paired phone in TaskPulse Watch first."
            )
        }
        return dashboard
    }

    private fun WatchDashboardData.allProjects() = projects + archivedProjects
    private fun WatchDashboardData.allWorkItems() = workItems + archivedWorkItems

    override suspend fun listProjects(includeArchived: Boolean): List<WatchAppFunctionProject> {
        val dash = requireReadyDashboard()
        val allProjects = dash.allProjects()
        val allItems = dash.allWorkItems()
        return SharedAppFunctionsSupport.filterProjects(allProjects, includeArchived)
            .map { it.toWatchAppFunctionProject(allItems) }
    }

    override suspend fun getProject(projectIdOrName: String): WatchAppFunctionProject {
        if (projectIdOrName.isBlank()) {
            throw AppFunctionInvalidArgumentException("projectIdOrName cannot be blank.")
        }
        val dash = requireReadyDashboard()
        val allProjects = dash.allProjects()
        val allItems = dash.allWorkItems()
        val match = SharedAppFunctionsSupport.resolveProject(allProjects, projectIdOrName)
            ?: throw AppFunctionElementNotFoundException("Project '$projectIdOrName' was not found.")
        return match.toWatchAppFunctionProject(allItems)
    }

    override suspend fun archiveProject(
        projectId: String,
        archived: Boolean
    ): WatchProjectActionResult {
        val needle = projectId.trim()
        if (needle.isEmpty()) {
            throw AppFunctionInvalidArgumentException("projectId cannot be blank.")
        }
        val dash = requireReadyDashboard()
        val allProjects = dash.allProjects()
        val allItems = dash.allWorkItems()
        val match = SharedAppFunctionsSupport.resolveProject(allProjects, needle)
            ?: throw AppFunctionElementNotFoundException("Project '$needle' was not found.")

        val res = coordinator.setProjectArchivedAwait(match, archived)
        if (res.isFailure) {
            throw AppFunctionAppUnknownException(res.exceptionOrNull()?.message ?: "Failed to update project archive state.")
        }
        WatchSurfaceUpdater.requestAllUpdates(appContext)
        val childCount = allItems.count { it.projectId == match.id }
        val verb = if (archived) "Archived" else "Unarchived"
        return WatchProjectActionResult(
            projectId = match.id,
            projectName = match.name,
            archived = archived,
            deleted = false,
            affectedTaskCount = childCount,
            message = "$verb project \"${match.name}\"."
        )
    }

    override suspend fun deleteProject(projectId: String): WatchProjectActionResult {
        val needle = projectId.trim()
        if (needle.isEmpty()) {
            throw AppFunctionInvalidArgumentException("projectId cannot be blank.")
        }
        val dash = requireReadyDashboard()
        val allProjects = dash.allProjects()
        val allItems = dash.allWorkItems()
        val match = SharedAppFunctionsSupport.resolveProject(allProjects, needle)
            ?: throw AppFunctionElementNotFoundException("Project '$needle' was not found.")

        val children = allItems.filter { it.projectId == match.id }
        if (children.any { it.status == WatchWorkStatus.IN_PROGRESS.name }) {
            WatchPomodoroForegroundService.stop(appContext)
        }
        val res = coordinator.deleteProjectAwait(match, children)
        if (res.isFailure) {
            throw AppFunctionAppUnknownException(res.exceptionOrNull()?.message ?: "Failed to delete project.")
        }
        WatchSurfaceUpdater.requestAllUpdates(appContext)
        return WatchProjectActionResult(
            projectId = match.id,
            projectName = match.name,
            archived = match.archived,
            deleted = true,
            affectedTaskCount = children.size,
            message = "Deleted project \"${match.name}\" and ${children.size} tasks."
        )
    }

    override suspend fun listTasks(
        status: String?,
        projectId: String?,
        includeArchivedProjects: Boolean,
        limit: Int
    ): List<WatchAppFunctionTask> {
        return searchTasks(
            query = null,
            status = status,
            dueDateMillis = null,
            projectId = projectId,
            includeArchivedProjects = includeArchivedProjects,
            limit = limit
        )
    }

    override suspend fun getTask(taskId: String): WatchAppFunctionTask {
        val needle = taskId.trim()
        if (needle.isEmpty()) {
            throw AppFunctionInvalidArgumentException("taskId cannot be blank.")
        }
        val dash = requireReadyDashboard()
        val allProjects = dash.allProjects()
        val match = dash.allWorkItems().firstOrNull { it.id == needle }
            ?: throw AppFunctionElementNotFoundException("Task '$needle' was not found.")
        val projectName = SharedAppFunctionsSupport.resolveProjectName(match.projectId, allProjects)
        return match.toWatchAppFunctionTask(projectName)
    }

    override suspend fun searchTasks(
        query: String?,
        status: String?,
        dueDateMillis: Long?,
        projectId: String?,
        includeArchivedProjects: Boolean,
        limit: Int
    ): List<WatchAppFunctionTask> {
        val dash = requireReadyDashboard()
        val allProjects = dash.allProjects()
        val allItems = dash.allWorkItems()
        val effectiveLimit = if (limit <= 0) 25 else limit

        val matches = SharedAppFunctionsSupport.searchTasks(
            projects = allProjects,
            workItems = allItems,
            query = query.orEmpty(),
            status = status.orEmpty(),
            dueDateMillis = (dueDateMillis ?: 0L).coerceAtLeast(0L),
            projectId = projectId.orEmpty(),
            includeArchivedProjects = includeArchivedProjects,
            limit = effectiveLimit
        ).getOrElse { err ->
            throw AppFunctionInvalidArgumentException(err.message ?: "Invalid search parameters.")
        }

        return matches.map { item ->
            val pName = SharedAppFunctionsSupport.resolveProjectName(item.projectId, allProjects)
            item.toWatchAppFunctionTask(pName)
        }
    }

    override suspend fun updateTaskScheduleAndFocus(
        taskId: String,
        edit: ScopedTaskScheduleAndFocusEdit
    ): WatchAppFunctionTask {
        val needle = taskId.trim()
        if (needle.isEmpty()) {
            throw AppFunctionInvalidArgumentException("taskId cannot be blank.")
        }
        val dash = requireReadyDashboard()
        val allProjects = dash.allProjects()
        val existing = dash.allWorkItems().firstOrNull { it.id == needle }
            ?: throw AppFunctionElementNotFoundException("Task '$needle' was not found.")
        if (existing.status == WatchWorkStatus.DONE.name) {
            throw AppFunctionInvalidArgumentException("Completed task '${existing.title}' cannot be edited.")
        }

        val valid = when (val validation = SharedAppFunctionsSupport.validateScopedEdit(existing, edit)) {
            is ScopedEditValidationResult.Valid -> validation
            is ScopedEditValidationResult.Invalid -> {
                if (validation.kind == AppFunctionValidationErrorKind.NOT_FOUND) {
                    throw AppFunctionElementNotFoundException(validation.message)
                } else {
                    throw AppFunctionInvalidArgumentException(validation.message)
                }
            }
        }

        val res = coordinator.updateTaskScheduleAndFocusAwait(existing, valid)
        if (res.isFailure) {
            throw AppFunctionAppUnknownException(res.exceptionOrNull()?.message ?: "Failed to update task.")
        }

        val clampedIndex = existing.currentPeriodIndex.coerceIn(1L, valid.pomodoroWorkPeriods)
        val clampedPhase = if (valid.pomodoroBreakCount == 0L && existing.pomodoroPhase == "BREAK") {
            "WORK"
        } else {
            existing.pomodoroPhase
        }
        val updated = existing.copy(
            scheduledStartMillis = valid.scheduledStartMillis,
            scheduleHasTime = valid.scheduleHasTime,
            deadlineMillis = valid.deadlineMillis,
            deadlineHasTime = valid.deadlineHasTime,
            pomodoroWorkMinutes = valid.pomodoroWorkMinutes,
            pomodoroBreakMinutes = valid.pomodoroBreakMinutes,
            pomodoroWorkPeriods = valid.pomodoroWorkPeriods,
            pomodoroBreakCount = valid.pomodoroBreakCount,
            projectedDurationMinutes = valid.projectedDurationMinutes,
            pomodoroPhase = clampedPhase,
            currentPeriodIndex = clampedIndex
        )
        val projectName = SharedAppFunctionsSupport.resolveProjectName(updated.projectId, allProjects)
        if (updated.status == WatchWorkStatus.IN_PROGRESS.name) {
            WatchPomodoroForegroundService.syncActiveSession(appContext, updated, projectName)
        }
        WatchSurfaceUpdater.requestAllUpdates(appContext)
        return updated.toWatchAppFunctionTask(projectName)
    }

    override suspend fun completeTask(taskId: String): WatchTaskActionResult {
        val needle = taskId.trim()
        if (needle.isEmpty()) {
            throw AppFunctionInvalidArgumentException("taskId cannot be blank.")
        }
        val dash = requireReadyDashboard()
        val target = dash.allWorkItems().firstOrNull { it.id == needle }
            ?: throw AppFunctionElementNotFoundException("Task '$needle' was not found.")

        val now = System.currentTimeMillis()
        val (update, rolledOver) = target.rolledOverOrCompletedAt(now)
        coordinator.completeSessionAwait(target)
        if (target.status == WatchWorkStatus.IN_PROGRESS.name) {
            WatchPomodoroForegroundService.stop(appContext)
        }
        WatchSurfaceUpdater.requestAllUpdates(appContext)

        val seriesFinished = update.recurrenceSeriesFinished == true
        val msg = when {
            rolledOver -> "Completed occurrence and rolled \"${target.title}\" to its next date."
            seriesFinished -> "Completed final occurrence of recurring series \"${target.title}\"."
            else -> "Completed \"${target.title}\"."
        }
        return WatchTaskActionResult(
            taskId = target.id,
            title = target.title,
            status = update.status,
            rolledOverToNextOccurrence = rolledOver,
            recurrenceSeriesFinished = seriesFinished,
            nextScheduledStartMillis = if (rolledOver) (update.scheduledStartMillis ?: 0L) else 0L,
            deleted = false,
            message = msg
        )
    }

    override suspend fun deleteTask(taskId: String): WatchTaskActionResult {
        val needle = taskId.trim()
        if (needle.isEmpty()) {
            throw AppFunctionInvalidArgumentException("taskId cannot be blank.")
        }
        val dash = requireReadyDashboard()
        val target = dash.allWorkItems().firstOrNull { it.id == needle }
            ?: throw AppFunctionElementNotFoundException("Task '$needle' was not found.")

        val res = coordinator.deleteWorkItemAwait(target)
        if (res.isFailure) {
            throw AppFunctionAppUnknownException(res.exceptionOrNull()?.message ?: "Failed to delete task.")
        }
        if (target.status == WatchWorkStatus.IN_PROGRESS.name) {
            WatchPomodoroForegroundService.stop(appContext)
        }
        WatchSurfaceUpdater.requestAllUpdates(appContext)
        return WatchTaskActionResult(
            taskId = target.id,
            title = target.title,
            status = "DELETED",
            rolledOverToNextOccurrence = false,
            recurrenceSeriesFinished = false,
            nextScheduledStartMillis = 0L,
            deleted = true,
            message = "Deleted task \"${target.title}\"."
        )
    }

    override suspend fun controlFocusSession(
        action: AppFunctionFocusAction,
        taskId: String?
    ): WatchFocusControlResult {
        val dash = requireReadyDashboard()
        val allProjects = dash.allProjects()
        val activePool = dash.workItems
        val focusSelection = ProjectStatsCalculator.selectFocus(activePool)
        val currentlyRunning = focusSelection.activeRunningItem
        val currentPaused = focusSelection.pausedItem

        val requestedId = taskId?.trim().orEmpty()
        val explicitTarget = if (requestedId.isNotEmpty()) {
            dash.allWorkItems().firstOrNull { it.id == requestedId }
                ?: throw AppFunctionElementNotFoundException("Task '$requestedId' was not found.")
        } else null

        val now = System.currentTimeMillis()
        when (action) {
            AppFunctionFocusAction.START, AppFunctionFocusAction.RESUME -> {
                val target = explicitTarget
                    ?: (if (action == AppFunctionFocusAction.RESUME) currentPaused ?: currentlyRunning else null)
                    ?: selectBestWatchFocusStartCandidate(activePool)
                    ?: throw AppFunctionElementNotFoundException("No open task is available to start focusing.")

                if (target.status == WatchWorkStatus.DONE.name) {
                    throw AppFunctionInvalidArgumentException("Task '${target.title}' is already completed.")
                }

                if (target.id == currentlyRunning?.id) {
                    return WatchFocusControlResult(
                        action = action.name,
                        taskId = target.id,
                        taskTitle = target.title,
                        status = target.status,
                        pomodoroPhase = target.pomodoroPhase,
                        currentPeriodIndex = target.currentPeriodIndex,
                        message = "Focus timer is already running for \"${target.title}\"."
                    )
                }

                val startUpdate = target.startedAt(now)
                coordinator.startSessionAwait(target)
                val updated = target.applySessionUpdate(startUpdate)
                val projectName = SharedAppFunctionsSupport.resolveProjectName(target.projectId, allProjects)
                WatchPomodoroForegroundService.syncActiveSession(appContext, updated, projectName)
                WatchSurfaceUpdater.requestAllUpdates(appContext)
                return WatchFocusControlResult(
                    action = action.name,
                    taskId = target.id,
                    taskTitle = target.title,
                    status = updated.status,
                    pomodoroPhase = updated.pomodoroPhase,
                    currentPeriodIndex = updated.currentPeriodIndex,
                    message = "Focusing on \"${target.title}\"."
                )
            }

            AppFunctionFocusAction.PAUSE -> {
                val target = explicitTarget ?: currentlyRunning
                    ?: throw AppFunctionElementNotFoundException("No active focus timer is currently running.")
                if (target.status != WatchWorkStatus.IN_PROGRESS.name) {
                    return WatchFocusControlResult(
                        action = action.name,
                        taskId = target.id,
                        taskTitle = target.title,
                        status = target.status,
                        pomodoroPhase = target.pomodoroPhase,
                        currentPeriodIndex = target.currentPeriodIndex,
                        message = "Focus timer for \"${target.title}\" is not running."
                    )
                }
                val pauseUpdate = target.pausedAt(now)
                coordinator.pauseSessionAwait(target)
                WatchPomodoroForegroundService.stop(appContext)
                WatchSurfaceUpdater.requestAllUpdates(appContext)
                val updated = target.applySessionUpdate(pauseUpdate)
                return WatchFocusControlResult(
                    action = action.name,
                    taskId = target.id,
                    taskTitle = target.title,
                    status = updated.status,
                    pomodoroPhase = updated.pomodoroPhase,
                    currentPeriodIndex = updated.currentPeriodIndex,
                    message = "Paused focus session for \"${target.title}\"."
                )
            }

            AppFunctionFocusAction.ADVANCE_PHASE -> {
                val target = explicitTarget ?: currentlyRunning ?: currentPaused
                    ?: throw AppFunctionElementNotFoundException("No active or paused focus session to advance.")
                if (target.status == WatchWorkStatus.DONE.name) {
                    throw AppFunctionInvalidArgumentException("Task '${target.title}' is already completed.")
                }
                val nextSlot = target.computePomodoroSnapshot(now).nextSlot
                val keepRunning = target.status == WatchWorkStatus.IN_PROGRESS.name
                val advUpdate = target.advancedAt(now, nextSlot, keepRunning)
                coordinator.advancePhaseAwait(target)
                val updated = target.applySessionUpdate(advUpdate)
                val projectName = SharedAppFunctionsSupport.resolveProjectName(target.projectId, allProjects)
                if (updated.status == WatchWorkStatus.IN_PROGRESS.name) {
                    WatchPomodoroForegroundService.syncActiveSession(appContext, updated, projectName)
                } else {
                    WatchPomodoroForegroundService.stop(appContext)
                }
                WatchSurfaceUpdater.requestAllUpdates(appContext)
                val msg = nextSlot?.let { "Moved \"${target.title}\" to ${it.label}." }
                    ?: "Finished final focus phase for \"${target.title}\"."
                return WatchFocusControlResult(
                    action = action.name,
                    taskId = target.id,
                    taskTitle = target.title,
                    status = updated.status,
                    pomodoroPhase = updated.pomodoroPhase,
                    currentPeriodIndex = updated.currentPeriodIndex,
                    message = msg
                )
            }
        }
    }
}

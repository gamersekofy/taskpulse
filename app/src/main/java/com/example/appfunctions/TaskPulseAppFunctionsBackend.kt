package com.example.appfunctions

import android.content.Context
import androidx.appfunctions.AppFunctionAppUnknownException
import androidx.appfunctions.AppFunctionElementNotFoundException
import androidx.appfunctions.AppFunctionException
import androidx.appfunctions.AppFunctionInvalidArgumentException
import androidx.appfunctions.AppFunctionPermissionRequiredException
import com.example.R
import com.example.data.TaskPulseRepository
import com.example.data.WorkItem
import com.example.data.WorkStatus
import com.example.data.toShared
import com.example.liveupdates.WorkSessionForegroundService
import com.example.shared.AppFunctionFocusAction
import com.example.shared.AppFunctionValidationErrorKind
import com.example.shared.ProjectStatsCalculator
import com.example.shared.ScopedEditValidationResult
import com.example.shared.ScopedTaskScheduleAndFocusEdit
import com.example.shared.SharedAppFunctionsSupport
import com.example.shared.SharedProject
import com.example.shared.SharedRecurrenceEngine
import com.example.shared.SharedWorkItem
import com.example.shared.applySessionUpdate
import com.example.wearsync.PhoneWearSyncManager
import com.example.widget.WidgetSnapshotStore
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

/**
 * Narrow, strictly scoped backend boundary for TaskPulse Phone/Tablet AppFunctions.
 * Allows unit tests to swap Firestore I/O without weakening argument or scope checks.
 */
interface TaskPulseAppFunctionsBackend {
    suspend fun listProjects(includeArchived: Boolean): List<TaskPulseAppFunctionProject>
    suspend fun getProject(projectIdOrName: String): TaskPulseAppFunctionProject
    suspend fun archiveProject(projectId: String, archived: Boolean): TaskPulseProjectActionResult
    suspend fun deleteProject(projectId: String): TaskPulseProjectActionResult
    suspend fun listTasks(
        status: String?,
        projectId: String?,
        includeArchivedProjects: Boolean,
        limit: Int
    ): List<TaskPulseAppFunctionTask>
    suspend fun getTask(taskId: String): TaskPulseAppFunctionTask
    suspend fun searchTasks(
        query: String?,
        status: String?,
        dueDateMillis: Long?,
        projectId: String?,
        includeArchivedProjects: Boolean,
        limit: Int
    ): List<TaskPulseAppFunctionTask>
    suspend fun updateTaskScheduleAndFocus(
        taskId: String,
        edit: ScopedTaskScheduleAndFocusEdit
    ): TaskPulseAppFunctionTask
    suspend fun completeTask(taskId: String): TaskPulseTaskActionResult
    suspend fun deleteTask(taskId: String): TaskPulseTaskActionResult
    suspend fun controlFocusSession(
        action: AppFunctionFocusAction,
        taskId: String?
    ): TaskPulseFocusControlResult
}

class FirebasePhoneAppFunctionsBackend(
    private val context: Context
) : TaskPulseAppFunctionsBackend {

    private val appContext: Context = context.applicationContext

    private fun requireSignedInUid(): String {
        return Firebase.auth.currentUser?.uid
            ?: throw AppFunctionPermissionRequiredException(
                "Sign in with Google in TaskPulse before accessing tasks or focus controls."
            )
    }

    private fun createRepository(): TaskPulseRepository {
        val dbId = appContext.getString(R.string.firestore_database_id)
        return TaskPulseRepository(FirebaseFirestore.getInstance(dbId))
    }

    private suspend fun fetchSnapshot(
        repo: TaskPulseRepository,
        uid: String
    ): Pair<List<com.example.data.Project>, List<WorkItem>> {
        val projects = repo.fetchProjectsOnce(uid)
        val items = repo.fetchWorkItemsOnce(uid)
        return projects to items
    }

    private suspend fun syncSurfacesAfterMutation() {
        runCatching { WidgetSnapshotStore.syncFromRepository(appContext) }
        runCatching { PhoneWearSyncManager.publishFromRepository(appContext) }
    }

    override suspend fun listProjects(includeArchived: Boolean): List<TaskPulseAppFunctionProject> {
        val uid = requireSignedInUid()
        val repo = createRepository()
        val (projects, items) = fetchSnapshot(repo, uid)
        val sharedProjects = projects.map { it.toShared() }
        val sharedItems = items.map { it.toShared() }
        return SharedAppFunctionsSupport.filterProjects(sharedProjects, includeArchived)
            .map { it.toAppFunctionProject(sharedItems) }
    }

    override suspend fun getProject(projectIdOrName: String): TaskPulseAppFunctionProject {
        if (projectIdOrName.isBlank()) {
            throw AppFunctionInvalidArgumentException("projectIdOrName cannot be blank.")
        }
        val uid = requireSignedInUid()
        val repo = createRepository()
        val (projects, items) = fetchSnapshot(repo, uid)
        val sharedProjects = projects.map { it.toShared() }
        val sharedItems = items.map { it.toShared() }
        val match = SharedAppFunctionsSupport.resolveProject(sharedProjects, projectIdOrName)
            ?: throw AppFunctionElementNotFoundException("Project '$projectIdOrName' was not found.")
        return match.toAppFunctionProject(sharedItems)
    }

    override suspend fun archiveProject(
        projectId: String,
        archived: Boolean
    ): TaskPulseProjectActionResult {
        val needle = projectId.trim()
        if (needle.isEmpty()) {
            throw AppFunctionInvalidArgumentException("projectId cannot be blank.")
        }
        val uid = requireSignedInUid()
        val repo = createRepository()
        val (projects, items) = fetchSnapshot(repo, uid)
        val match = SharedAppFunctionsSupport.resolveProject(projects.map { it.toShared() }, needle)
            ?: throw AppFunctionElementNotFoundException("Project '$needle' was not found.")

        val res = repo.setProjectArchived(match.id, archived)
        if (res.isFailure) {
            throw AppFunctionAppUnknownException(res.exceptionOrNull()?.message ?: "Failed to update project archive state.")
        }

        val childCount = items.count { it.projectId == match.id }
        syncSurfacesAfterMutation()
        val verb = if (archived) "Archived" else "Unarchived"
        return TaskPulseProjectActionResult(
            projectId = match.id,
            projectName = match.name,
            archived = archived,
            deleted = false,
            affectedTaskCount = childCount,
            message = "$verb project \"${match.name}\"."
        )
    }

    override suspend fun deleteProject(projectId: String): TaskPulseProjectActionResult {
        val needle = projectId.trim()
        if (needle.isEmpty()) {
            throw AppFunctionInvalidArgumentException("projectId cannot be blank.")
        }
        val uid = requireSignedInUid()
        val repo = createRepository()
        val (projects, items) = fetchSnapshot(repo, uid)
        val match = SharedAppFunctionsSupport.resolveProject(projects.map { it.toShared() }, needle)
            ?: throw AppFunctionElementNotFoundException("Project '$needle' was not found.")

        val children = items.filter { it.projectId == match.id }
        if (children.any { it.statusEnum == WorkStatus.IN_PROGRESS }) {
            WorkSessionForegroundService.stop(appContext)
        }
        val res = repo.deleteProjectAndWorkItems(match.id, children.map { it.id })
        if (res.isFailure) {
            throw AppFunctionAppUnknownException(res.exceptionOrNull()?.message ?: "Failed to delete project.")
        }
        syncSurfacesAfterMutation()
        return TaskPulseProjectActionResult(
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
    ): List<TaskPulseAppFunctionTask> {
        return searchTasks(
            query = null,
            status = status,
            dueDateMillis = null,
            projectId = projectId,
            includeArchivedProjects = includeArchivedProjects,
            limit = limit
        )
    }

    override suspend fun getTask(taskId: String): TaskPulseAppFunctionTask {
        val needle = taskId.trim()
        if (needle.isEmpty()) {
            throw AppFunctionInvalidArgumentException("taskId cannot be blank.")
        }
        val uid = requireSignedInUid()
        val repo = createRepository()
        val (projects, items) = fetchSnapshot(repo, uid)
        val sharedProjects = projects.map { it.toShared() }
        val match = items.firstOrNull { it.id == needle }?.toShared()
            ?: throw AppFunctionElementNotFoundException("Task '$needle' was not found.")
        val projectName = SharedAppFunctionsSupport.resolveProjectName(match.projectId, sharedProjects)
        return match.toAppFunctionTask(projectName)
    }

    override suspend fun searchTasks(
        query: String?,
        status: String?,
        dueDateMillis: Long?,
        projectId: String?,
        includeArchivedProjects: Boolean,
        limit: Int
    ): List<TaskPulseAppFunctionTask> {
        val uid = requireSignedInUid()
        val repo = createRepository()
        val (projects, items) = fetchSnapshot(repo, uid)
        val sharedProjects = projects.map { it.toShared() }
        val sharedItems = items.map { it.toShared() }

        val effectiveLimit = if (limit <= 0) 25 else limit
        val searchResult = SharedAppFunctionsSupport.searchTasks(
            projects = sharedProjects,
            workItems = sharedItems,
            query = query.orEmpty(),
            status = status.orEmpty(),
            dueDateMillis = (dueDateMillis ?: 0L).coerceAtLeast(0L),
            projectId = projectId.orEmpty(),
            includeArchivedProjects = includeArchivedProjects,
            limit = effectiveLimit
        )
        val matches = searchResult.getOrElse { err ->
            throw AppFunctionInvalidArgumentException(err.message ?: "Invalid search parameters.")
        }
        return matches.map { item ->
            val pName = SharedAppFunctionsSupport.resolveProjectName(item.projectId, sharedProjects)
            item.toAppFunctionTask(pName)
        }
    }

    override suspend fun updateTaskScheduleAndFocus(
        taskId: String,
        edit: ScopedTaskScheduleAndFocusEdit
    ): TaskPulseAppFunctionTask {
        val needle = taskId.trim()
        if (needle.isEmpty()) {
            throw AppFunctionInvalidArgumentException("taskId cannot be blank.")
        }
        val uid = requireSignedInUid()
        val repo = createRepository()
        val (projects, items) = fetchSnapshot(repo, uid)
        val existing = items.firstOrNull { it.id == needle }
            ?: throw AppFunctionElementNotFoundException("Task '$needle' was not found.")
        if (existing.statusEnum == WorkStatus.DONE) {
            throw AppFunctionInvalidArgumentException("Completed task '${existing.title}' cannot be edited.")
        }

        val sharedProjects = projects.map { it.toShared() }
        val existingShared = existing.toShared()
        val valid = when (val result = SharedAppFunctionsSupport.validateScopedEdit(existingShared, edit)) {
            is ScopedEditValidationResult.Valid -> result
            is ScopedEditValidationResult.Invalid -> {
                if (result.kind == AppFunctionValidationErrorKind.NOT_FOUND) {
                    throw AppFunctionElementNotFoundException(result.message)
                } else {
                    throw AppFunctionInvalidArgumentException(result.message)
                }
            }
        }

        val writeRes = repo.updateTaskScheduleAndFocus(existing, valid)
        if (writeRes.isFailure) {
            throw AppFunctionAppUnknownException(writeRes.exceptionOrNull()?.message ?: "Failed to update task.")
        }

        val clampedIndex = existing.currentPeriodIndex.coerceIn(1L, valid.pomodoroWorkPeriods)
        val clampedPhase = if (valid.pomodoroBreakCount == 0L && existing.pomodoroPhase == "BREAK") {
            "WORK"
        } else {
            existing.pomodoroPhase
        }
        val updatedShared = existingShared.copy(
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
        val projectName = SharedAppFunctionsSupport.resolveProjectName(updatedShared.projectId, sharedProjects)
        if (existing.statusEnum == WorkStatus.IN_PROGRESS) {
            val updatedWorkItem = existing.copy(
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
            WorkSessionForegroundService.syncActiveSession(appContext, updatedWorkItem, projectName)
        }
        syncSurfacesAfterMutation()
        return updatedShared.toAppFunctionTask(projectName)
    }

    override suspend fun completeTask(taskId: String): TaskPulseTaskActionResult {
        val needle = taskId.trim()
        if (needle.isEmpty()) {
            throw AppFunctionInvalidArgumentException("taskId cannot be blank.")
        }
        val uid = requireSignedInUid()
        val repo = createRepository()
        val (_, items) = fetchSnapshot(repo, uid)
        val target = items.firstOrNull { it.id == needle }
            ?: throw AppFunctionElementNotFoundException("Task '$needle' was not found.")

        val now = System.currentTimeMillis()
        val (update, rolledOver) = target.toShared().rolledOverOrCompletedAt(now)
        val res = repo.completeWorkSession(target, now)
        if (res.isFailure) {
            throw AppFunctionAppUnknownException(res.exceptionOrNull()?.message ?: "Failed to complete task.")
        }
        if (target.statusEnum == WorkStatus.IN_PROGRESS) {
            WorkSessionForegroundService.stop(appContext)
        }
        syncSurfacesAfterMutation()

        val seriesFinished = update.recurrenceSeriesFinished == true
        val msg = when {
            rolledOver -> "Completed occurrence and rolled \"${target.title}\" to its next date."
            seriesFinished -> "Completed final occurrence of recurring series \"${target.title}\"."
            else -> "Completed \"${target.title}\"."
        }
        return TaskPulseTaskActionResult(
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

    override suspend fun deleteTask(taskId: String): TaskPulseTaskActionResult {
        val needle = taskId.trim()
        if (needle.isEmpty()) {
            throw AppFunctionInvalidArgumentException("taskId cannot be blank.")
        }
        val uid = requireSignedInUid()
        val repo = createRepository()
        val (_, items) = fetchSnapshot(repo, uid)
        val target = items.firstOrNull { it.id == needle }
            ?: throw AppFunctionElementNotFoundException("Task '$needle' was not found.")

        val res = repo.deleteWorkItem(target.id)
        if (res.isFailure) {
            throw AppFunctionAppUnknownException(res.exceptionOrNull()?.message ?: "Failed to delete task.")
        }
        if (target.statusEnum == WorkStatus.IN_PROGRESS) {
            WorkSessionForegroundService.stop(appContext)
        }
        syncSurfacesAfterMutation()
        return TaskPulseTaskActionResult(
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
    ): TaskPulseFocusControlResult {
        val uid = requireSignedInUid()
        val repo = createRepository()
        val (projects, items) = fetchSnapshot(repo, uid)
        val sharedProjects = projects.map { it.toShared() }
        val archivedIds = sharedProjects.filter { it.archived }.map { it.id }.toSet()
        val activePool = items.filter { it.projectId.isBlank() || it.projectId !in archivedIds }

        val currentlyRunning = activePool.firstOrNull { it.statusEnum == WorkStatus.IN_PROGRESS }
        val currentPaused = activePool.firstOrNull { it.statusEnum == WorkStatus.PAUSED }
        val requestedId = taskId?.trim().orEmpty()
        val explicitTarget = if (requestedId.isNotEmpty()) {
            items.firstOrNull { it.id == requestedId }
                ?: throw AppFunctionElementNotFoundException("Task '$requestedId' was not found.")
        } else null

        val now = System.currentTimeMillis()
        when (action) {
            AppFunctionFocusAction.START, AppFunctionFocusAction.RESUME -> {
                val target = explicitTarget
                    ?: (if (action == AppFunctionFocusAction.RESUME) currentPaused ?: currentlyRunning else null)
                    ?: selectBestFocusStartCandidate(activePool.map { it.toShared() })?.let { best ->
                        activePool.firstOrNull { it.id == best.id }
                    }
                    ?: throw AppFunctionElementNotFoundException("No open task is available to start focusing.")

                if (target.statusEnum == WorkStatus.DONE) {
                    throw AppFunctionInvalidArgumentException("Task '${target.title}' is already completed.")
                }

                if (target.id == currentlyRunning?.id) {
                    return TaskPulseFocusControlResult(
                        action = action.name,
                        taskId = target.id,
                        taskTitle = target.title,
                        status = target.status,
                        pomodoroPhase = target.pomodoroPhase,
                        currentPeriodIndex = target.currentPeriodIndex,
                        message = "Focus timer is already running for \"${target.title}\"."
                    )
                }

                val startUpdate = target.toShared().startedAt(now)
                val res = repo.startWorkSession(target, currentlyRunning, now)
                if (res.isFailure) {
                    throw AppFunctionAppUnknownException(res.exceptionOrNull()?.message ?: "Failed to start focus session.")
                }

                val updatedShared = target.toShared().applySessionUpdate(startUpdate)
                val updatedWorkItem = target.copy(
                    status = updatedShared.status,
                    progressPercent = updatedShared.progressPercent,
                    elapsedSeconds = updatedShared.elapsedSeconds,
                    sessionStartedAtMillis = updatedShared.sessionStartedAtMillis,
                    pomodoroPhase = updatedShared.pomodoroPhase,
                    currentPeriodIndex = updatedShared.currentPeriodIndex,
                    phaseElapsedSeconds = updatedShared.phaseElapsedSeconds
                )
                val projectName = SharedAppFunctionsSupport.resolveProjectName(target.projectId, sharedProjects)
                WorkSessionForegroundService.syncActiveSession(appContext, updatedWorkItem, projectName)
                syncSurfacesAfterMutation()
                return TaskPulseFocusControlResult(
                    action = action.name,
                    taskId = target.id,
                    taskTitle = target.title,
                    status = updatedShared.status,
                    pomodoroPhase = updatedShared.pomodoroPhase,
                    currentPeriodIndex = updatedShared.currentPeriodIndex,
                    message = "Focusing on \"${target.title}\"."
                )
            }

            AppFunctionFocusAction.PAUSE -> {
                val target = explicitTarget ?: currentlyRunning
                    ?: throw AppFunctionElementNotFoundException("No active focus timer is currently running.")
                if (target.statusEnum != WorkStatus.IN_PROGRESS) {
                    return TaskPulseFocusControlResult(
                        action = action.name,
                        taskId = target.id,
                        taskTitle = target.title,
                        status = target.status,
                        pomodoroPhase = target.pomodoroPhase,
                        currentPeriodIndex = target.currentPeriodIndex,
                        message = "Focus timer for \"${target.title}\" is not running."
                    )
                }
                val pauseUpdate = target.toShared().pausedAt(now)
                val res = repo.pauseWorkSession(target, now)
                if (res.isFailure) {
                    throw AppFunctionAppUnknownException(res.exceptionOrNull()?.message ?: "Failed to pause focus session.")
                }
                WorkSessionForegroundService.stop(appContext)
                syncSurfacesAfterMutation()
                val updatedShared = target.toShared().applySessionUpdate(pauseUpdate)
                return TaskPulseFocusControlResult(
                    action = action.name,
                    taskId = target.id,
                    taskTitle = target.title,
                    status = updatedShared.status,
                    pomodoroPhase = updatedShared.pomodoroPhase,
                    currentPeriodIndex = updatedShared.currentPeriodIndex,
                    message = "Paused focus session for \"${target.title}\"."
                )
            }

            AppFunctionFocusAction.ADVANCE_PHASE -> {
                val target = explicitTarget ?: currentlyRunning ?: currentPaused
                    ?: throw AppFunctionElementNotFoundException("No active or paused focus session to advance.")
                if (target.statusEnum == WorkStatus.DONE) {
                    throw AppFunctionInvalidArgumentException("Task '${target.title}' is already completed.")
                }
                val shared = target.toShared()
                val nextSlot = shared.computePomodoroSnapshot(now).nextSlot
                val keepRunning = target.statusEnum == WorkStatus.IN_PROGRESS
                val advUpdate = shared.advancedAt(now, nextSlot, keepRunning)
                val res = repo.advancePomodoroPhase(target, autoContinue = keepRunning, nowMillis = now)
                if (res.isFailure) {
                    throw AppFunctionAppUnknownException(res.exceptionOrNull()?.message ?: "Failed to advance Pomodoro phase.")
                }

                val updatedShared = shared.applySessionUpdate(advUpdate)
                val projectName = SharedAppFunctionsSupport.resolveProjectName(target.projectId, sharedProjects)
                if (updatedShared.status == WorkStatus.IN_PROGRESS.name) {
                    val updatedWorkItem = target.copy(
                        status = updatedShared.status,
                        progressPercent = updatedShared.progressPercent,
                        elapsedSeconds = updatedShared.elapsedSeconds,
                        sessionStartedAtMillis = updatedShared.sessionStartedAtMillis,
                        pomodoroPhase = updatedShared.pomodoroPhase,
                        currentPeriodIndex = updatedShared.currentPeriodIndex,
                        phaseElapsedSeconds = updatedShared.phaseElapsedSeconds,
                        scheduledStartMillis = updatedShared.scheduledStartMillis
                    )
                    WorkSessionForegroundService.syncActiveSession(appContext, updatedWorkItem, projectName)
                } else {
                    WorkSessionForegroundService.stop(appContext)
                }
                syncSurfacesAfterMutation()
                val msg = nextSlot?.let { "Moved \"${target.title}\" to ${it.label}." }
                    ?: "Finished final focus phase for \"${target.title}\"."
                return TaskPulseFocusControlResult(
                    action = action.name,
                    taskId = target.id,
                    taskTitle = target.title,
                    status = updatedShared.status,
                    pomodoroPhase = updatedShared.pomodoroPhase,
                    currentPeriodIndex = updatedShared.currentPeriodIndex,
                    message = msg
                )
            }
        }
    }
}

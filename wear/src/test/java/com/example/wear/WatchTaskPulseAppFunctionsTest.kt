package com.example.wear

import android.content.Context
import androidx.appfunctions.AppFunctionContext
import androidx.appfunctions.AppFunctionElementNotFoundException
import androidx.appfunctions.AppFunctionInvalidArgumentException
import androidx.appfunctions.service.AppFunction
import androidx.test.core.app.ApplicationProvider
import com.example.shared.AppFunctionFocusAction
import com.example.shared.AppFunctionValidationErrorKind
import com.example.shared.ScopedEditValidationResult
import com.example.shared.ScopedTaskScheduleAndFocusEdit
import com.example.shared.SharedAppFunctionsSupport
import com.example.shared.SharedProject
import com.example.shared.SharedRecurrenceEngine
import com.example.shared.SharedWorkItem
import com.example.shared.applySessionUpdate
import com.example.wear.appfunctions.WatchAppFunctionProject
import com.example.wear.appfunctions.WatchAppFunctionTask
import com.example.wear.appfunctions.WatchAppFunctionsBackend
import com.example.wear.appfunctions.WatchFocusControlResult
import com.example.wear.appfunctions.WatchProjectActionResult
import com.example.wear.appfunctions.WatchTaskActionResult
import com.example.wear.appfunctions.WatchTaskPulseAppFunctions
import com.example.wear.appfunctions.toWatchAppFunctionProject
import com.example.wear.appfunctions.toWatchAppFunctionTask
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class WatchTaskPulseAppFunctionsTest {

    private fun fakeContext(): AppFunctionContext {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        return object : AppFunctionContext {
            override val context: Context get() = ctx
        }
    }

    private class FakeWatchBackend : WatchAppFunctionsBackend {
        val projects = mutableListOf(
            SharedProject(id = "p1", name = "Training", archived = false),
            SharedProject(id = "p2", name = "Past", archived = true)
        )
        val tasks = mutableListOf(
            SharedWorkItem(
                id = "w1",
                projectId = "p1",
                title = "Jump rope",
                priority = "HIGH",
                status = "TODO",
                scheduledStartMillis = 1_796_000_000_000L,
                pomodoroWorkMinutes = 20L,
                pomodoroBreakMinutes = 5L,
                pomodoroWorkPeriods = 2L,
                pomodoroBreakCount = 1L,
                projectedDurationMinutes = 40L,
                recurrenceType = SharedRecurrenceEngine.RECURRENCE_INTERVAL_DAYS,
                recurrenceIntervalDays = 1L,
                recurrenceMaxCount = 1L,
                recurrenceCompletedCount = 0L
            )
        )

        override suspend fun listProjects(includeArchived: Boolean): List<WatchAppFunctionProject> =
            SharedAppFunctionsSupport.filterProjects(projects, includeArchived)
                .map { it.toWatchAppFunctionProject(tasks) }

        override suspend fun getProject(projectIdOrName: String): WatchAppFunctionProject =
            SharedAppFunctionsSupport.resolveProject(projects, projectIdOrName)
                ?.toWatchAppFunctionProject(tasks)
                ?: throw AppFunctionElementNotFoundException("Missing")

        override suspend fun archiveProject(projectId: String, archived: Boolean): WatchProjectActionResult {
            val idx = projects.indexOfFirst { it.id == projectId }
            if (idx < 0) throw AppFunctionElementNotFoundException("Missing")
            val updated = projects[idx].copy(archived = archived)
            projects[idx] = updated
            return WatchProjectActionResult(updated.id, updated.name, archived, false, 1, "Updated")
        }

        override suspend fun deleteProject(projectId: String): WatchProjectActionResult {
            val idx = projects.indexOfFirst { it.id == projectId }
            if (idx < 0) throw AppFunctionElementNotFoundException("Missing")
            val target = projects.removeAt(idx)
            val removed = tasks.count { it.projectId == target.id }
            tasks.removeAll { it.projectId == target.id }
            return WatchProjectActionResult(target.id, target.name, target.archived, true, removed, "Deleted")
        }

        override suspend fun listTasks(
            status: String?,
            projectId: String?,
            includeArchivedProjects: Boolean,
            limit: Int
        ): List<WatchAppFunctionTask> =
            searchTasks(null, status, null, projectId, includeArchivedProjects, limit)

        override suspend fun getTask(taskId: String): WatchAppFunctionTask =
            tasks.firstOrNull { it.id == taskId }?.let {
                it.toWatchAppFunctionTask(SharedAppFunctionsSupport.resolveProjectName(it.projectId, projects))
            } ?: throw AppFunctionElementNotFoundException("Missing")

        override suspend fun searchTasks(
            query: String?,
            status: String?,
            dueDateMillis: Long?,
            projectId: String?,
            includeArchivedProjects: Boolean,
            limit: Int
        ): List<WatchAppFunctionTask> {
            val matches = SharedAppFunctionsSupport.searchTasks(
                projects = projects,
                workItems = tasks,
                query = query.orEmpty(),
                status = status.orEmpty(),
                dueDateMillis = dueDateMillis ?: 0L,
                projectId = projectId.orEmpty(),
                includeArchivedProjects = includeArchivedProjects,
                limit = limit
            ).getOrElse { throw AppFunctionInvalidArgumentException(it.message ?: "Bad search") }
            return matches.map {
                it.toWatchAppFunctionTask(SharedAppFunctionsSupport.resolveProjectName(it.projectId, projects))
            }
        }

        override suspend fun updateTaskScheduleAndFocus(
            taskId: String,
            edit: ScopedTaskScheduleAndFocusEdit
        ): WatchAppFunctionTask {
            val idx = tasks.indexOfFirst { it.id == taskId }
            if (idx < 0) throw AppFunctionElementNotFoundException("Missing")
            val existing = tasks[idx]
            val valid = when (val res = SharedAppFunctionsSupport.validateScopedEdit(existing, edit)) {
                is ScopedEditValidationResult.Valid -> res
                is ScopedEditValidationResult.Invalid -> {
                    if (res.kind == AppFunctionValidationErrorKind.NOT_FOUND) {
                        throw AppFunctionElementNotFoundException(res.message)
                    } else {
                        throw AppFunctionInvalidArgumentException(res.message)
                    }
                }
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
                projectedDurationMinutes = valid.projectedDurationMinutes
            )
            tasks[idx] = updated
            return updated.toWatchAppFunctionTask(SharedAppFunctionsSupport.resolveProjectName(updated.projectId, projects))
        }

        override suspend fun completeTask(taskId: String): WatchTaskActionResult {
            val idx = tasks.indexOfFirst { it.id == taskId }
            if (idx < 0) throw AppFunctionElementNotFoundException("Missing")
            val target = tasks[idx]
            val (upd, rolled) = target.rolledOverOrCompletedAt(target.scheduledStartMillis + 60_000L)
            val saved = target.applySessionUpdate(upd)
            tasks[idx] = saved
            return WatchTaskActionResult(
                taskId = saved.id,
                title = saved.title,
                status = saved.status,
                rolledOverToNextOccurrence = rolled,
                recurrenceSeriesFinished = saved.recurrenceSeriesFinished,
                nextScheduledStartMillis = if (rolled) saved.scheduledStartMillis else 0L,
                deleted = false,
                message = "Completed"
            )
        }

        override suspend fun deleteTask(taskId: String): WatchTaskActionResult {
            val idx = tasks.indexOfFirst { it.id == taskId }
            if (idx < 0) throw AppFunctionElementNotFoundException("Missing")
            val target = tasks.removeAt(idx)
            return WatchTaskActionResult(target.id, target.title, "DELETED", false, false, 0L, true, "Deleted")
        }

        override suspend fun controlFocusSession(
            action: AppFunctionFocusAction,
            taskId: String?
        ): WatchFocusControlResult {
            val target = tasks.firstOrNull { taskId.isNullOrBlank() || it.id == taskId }
                ?: throw AppFunctionElementNotFoundException("Missing")
            val now = 1_796_000_000_000L
            val upd = when (action) {
                AppFunctionFocusAction.START, AppFunctionFocusAction.RESUME -> target.startedAt(now)
                AppFunctionFocusAction.PAUSE -> target.pausedAt(now)
                AppFunctionFocusAction.ADVANCE_PHASE -> target.advancedAt(
                    now,
                    target.computePomodoroSnapshot(now).nextSlot,
                    keepRunning = target.status == "IN_PROGRESS"
                )
            }
            val updated = target.applySessionUpdate(upd)
            tasks[0] = updated
            return WatchFocusControlResult(
                action = action.name,
                taskId = updated.id,
                taskTitle = updated.title,
                status = updated.status,
                pomodoroPhase = updated.pomodoroPhase,
                currentPeriodIndex = updated.currentPeriodIndex,
                message = "Controlled"
            )
        }
    }

    @Test
    fun watchAppFunctions_exposesExactScopedSet() {
        val invoker = Class.forName(
            "com.example.wear.appfunctions.\$WatchTaskPulseAppFunctions_AppFunctionInvoker"
        ).getDeclaredConstructor().newInstance()
        @Suppress("UNCHECKED_CAST")
        val ids = invoker.javaClass.getMethod("getSupportedFunctionIds").invoke(invoker) as Set<String>
        val exposedNames = ids.map { it.substringAfter('#') }.toSet()

        assertEquals(
            setOf(
                "listProjects",
                "getProject",
                "archiveProject",
                "deleteProject",
                "listTasks",
                "getTask",
                "searchTasks",
                "updateTaskScheduleAndFocus",
                "completeTask",
                "deleteTask",
                "controlFocusSession"
            ),
            exposedNames
        )
    }

    @Test
    fun watchAppFunctions_searchEditCompleteAndFocusControlWork() = runBlocking {
        val functions = WatchTaskPulseAppFunctions(FakeWatchBackend())
        val ctx = fakeContext()

        assertEquals(1, functions.listProjects(ctx, includeArchived = false).size)
        assertEquals(1, functions.searchTasks(ctx, query = "jump", projectId = "Training").size)

        val edited = functions.updateTaskScheduleAndFocus(
            appFunctionContext = ctx,
            taskId = "w1",
            pomodoroWorkMinutes = 35L
        )
        assertEquals(35L, edited.pomodoroWorkMinutes)
        assertEquals(70L, edited.projectedDurationMinutes)

        val started = functions.controlFocusSession(ctx, "START", "w1")
        assertEquals("IN_PROGRESS", started.status)

        val completed = functions.completeTask(ctx, "w1")
        assertEquals("DONE", completed.status)
        assertTrue(completed.recurrenceSeriesFinished)
        assertFalse(completed.rolledOverToNextOccurrence)
    }

    @Test(expected = AppFunctionInvalidArgumentException::class)
    fun watchAppFunctions_rejectsOutOfRangeFocusMinutes(): Unit = runBlocking {
        val functions = WatchTaskPulseAppFunctions(FakeWatchBackend())
        functions.updateTaskScheduleAndFocus(fakeContext(), taskId = "w1", pomodoroWorkMinutes = 200L)
    }
}

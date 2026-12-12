package com.example

import android.content.Context
import androidx.appfunctions.AppFunctionContext
import androidx.appfunctions.AppFunctionElementNotFoundException
import androidx.appfunctions.AppFunctionInvalidArgumentException
import androidx.appfunctions.service.AppFunction
import androidx.test.core.app.ApplicationProvider
import com.example.appfunctions.TaskPulseAppFunctionProject
import com.example.appfunctions.TaskPulseAppFunctionTask
import com.example.appfunctions.TaskPulseAppFunctions
import com.example.appfunctions.TaskPulseAppFunctionsBackend
import com.example.appfunctions.TaskPulseFocusControlResult
import com.example.appfunctions.TaskPulseProjectActionResult
import com.example.appfunctions.TaskPulseTaskActionResult
import com.example.appfunctions.toAppFunctionProject
import com.example.appfunctions.toAppFunctionTask
import com.example.shared.AppFunctionFocusAction
import com.example.shared.AppFunctionValidationErrorKind
import com.example.shared.ScopedEditValidationResult
import com.example.shared.ScopedTaskScheduleAndFocusEdit
import com.example.shared.SharedAppFunctionsSupport
import com.example.shared.SharedProject
import com.example.shared.SharedRecurrenceEngine
import com.example.shared.SharedWorkItem
import com.example.shared.applySessionUpdate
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
class TaskPulseAppFunctionsTest {

    private fun fakeContext(): AppFunctionContext {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        return object : AppFunctionContext {
            override val context: Context get() = ctx
        }
    }

    private class FakePhoneAppFunctionsBackend : TaskPulseAppFunctionsBackend {
        val projects = mutableListOf(
            SharedProject(id = "p_math", name = "Math 240", archived = false),
            SharedProject(id = "p_old", name = "Old Term", archived = true)
        )
        val tasks = mutableListOf(
            SharedWorkItem(
                id = "t_1",
                projectId = "p_math",
                title = "Practice integrals",
                notes = "Chapter 7",
                priority = "HIGH",
                status = "TODO",
                scheduledStartMillis = 1_796_000_000_000L,
                scheduleHasTime = false,
                deadlineMillis = 1_796_100_000_000L,
                pomodoroWorkMinutes = 25L,
                pomodoroBreakMinutes = 5L,
                pomodoroWorkPeriods = 2L,
                pomodoroBreakCount = 1L,
                projectedDurationMinutes = 50L
            ),
            SharedWorkItem(
                id = "t_rec",
                projectId = "p_math",
                title = "Dosage Check",
                status = "TODO",
                scheduledStartMillis = 1_796_000_000_000L,
                recurrenceType = SharedRecurrenceEngine.RECURRENCE_INTERVAL_DAYS,
                recurrenceIntervalDays = 3L,
                recurrenceMaxCount = 2L,
                recurrenceCompletedCount = 1L
            ),
            SharedWorkItem(
                id = "t_arch",
                projectId = "p_old",
                title = "Archived item",
                status = "DONE"
            )
        )

        override suspend fun listProjects(includeArchived: Boolean): List<TaskPulseAppFunctionProject> =
            SharedAppFunctionsSupport.filterProjects(projects, includeArchived)
                .map { it.toAppFunctionProject(tasks) }

        override suspend fun getProject(projectIdOrName: String): TaskPulseAppFunctionProject {
            val match = SharedAppFunctionsSupport.resolveProject(projects, projectIdOrName)
                ?: throw AppFunctionElementNotFoundException("Missing project")
            return match.toAppFunctionProject(tasks)
        }

        override suspend fun archiveProject(projectId: String, archived: Boolean): TaskPulseProjectActionResult {
            val idx = projects.indexOfFirst { it.id == projectId || it.name.equals(projectId, ignoreCase = true) }
            if (idx < 0) throw AppFunctionElementNotFoundException("Missing project")
            val updated = projects[idx].copy(archived = archived)
            projects[idx] = updated
            return TaskPulseProjectActionResult(
                projectId = updated.id,
                projectName = updated.name,
                archived = archived,
                deleted = false,
                affectedTaskCount = tasks.count { it.projectId == updated.id },
                message = "Updated"
            )
        }

        override suspend fun deleteProject(projectId: String): TaskPulseProjectActionResult {
            val idx = projects.indexOfFirst { it.id == projectId || it.name.equals(projectId, ignoreCase = true) }
            if (idx < 0) throw AppFunctionElementNotFoundException("Missing project")
            val target = projects.removeAt(idx)
            val removedTasks = tasks.count { it.projectId == target.id }
            tasks.removeAll { it.projectId == target.id }
            return TaskPulseProjectActionResult(
                projectId = target.id,
                projectName = target.name,
                archived = target.archived,
                deleted = true,
                affectedTaskCount = removedTasks,
                message = "Deleted"
            )
        }

        override suspend fun listTasks(
            status: String?,
            projectId: String?,
            includeArchivedProjects: Boolean,
            limit: Int
        ): List<TaskPulseAppFunctionTask> =
            searchTasks(null, status, null, projectId, includeArchivedProjects, limit)

        override suspend fun getTask(taskId: String): TaskPulseAppFunctionTask {
            val item = tasks.firstOrNull { it.id == taskId }
                ?: throw AppFunctionElementNotFoundException("Missing task")
            return item.toAppFunctionTask(SharedAppFunctionsSupport.resolveProjectName(item.projectId, projects))
        }

        override suspend fun searchTasks(
            query: String?,
            status: String?,
            dueDateMillis: Long?,
            projectId: String?,
            includeArchivedProjects: Boolean,
            limit: Int
        ): List<TaskPulseAppFunctionTask> {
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
                it.toAppFunctionTask(SharedAppFunctionsSupport.resolveProjectName(it.projectId, projects))
            }
        }

        override suspend fun updateTaskScheduleAndFocus(
            taskId: String,
            edit: ScopedTaskScheduleAndFocusEdit
        ): TaskPulseAppFunctionTask {
            val idx = tasks.indexOfFirst { it.id == taskId }
            if (idx < 0) throw AppFunctionElementNotFoundException("Missing task")
            val existing = tasks[idx]
            if (existing.status == "DONE") {
                throw AppFunctionInvalidArgumentException("Completed tasks cannot be edited.")
            }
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
            return updated.toAppFunctionTask(SharedAppFunctionsSupport.resolveProjectName(updated.projectId, projects))
        }

        override suspend fun completeTask(taskId: String): TaskPulseTaskActionResult {
            val idx = tasks.indexOfFirst { it.id == taskId }
            if (idx < 0) throw AppFunctionElementNotFoundException("Missing task")
            val target = tasks[idx]
            val (upd, rolled) = target.rolledOverOrCompletedAt(target.scheduledStartMillis + 60_000L)
            val saved = target.applySessionUpdate(upd)
            tasks[idx] = saved
            return TaskPulseTaskActionResult(
                taskId = saved.id,
                title = saved.title,
                status = saved.status,
                rolledOverToNextOccurrence = rolled,
                recurrenceSeriesFinished = saved.recurrenceSeriesFinished,
                nextScheduledStartMillis = if (rolled) saved.scheduledStartMillis else 0L,
                deleted = false,
                message = "Done"
            )
        }

        override suspend fun deleteTask(taskId: String): TaskPulseTaskActionResult {
            val idx = tasks.indexOfFirst { it.id == taskId }
            if (idx < 0) throw AppFunctionElementNotFoundException("Missing task")
            val target = tasks.removeAt(idx)
            return TaskPulseTaskActionResult(
                taskId = target.id,
                title = target.title,
                status = "DELETED",
                rolledOverToNextOccurrence = false,
                recurrenceSeriesFinished = false,
                nextScheduledStartMillis = 0L,
                deleted = true,
                message = "Deleted"
            )
        }

        override suspend fun controlFocusSession(
            action: AppFunctionFocusAction,
            taskId: String?
        ): TaskPulseFocusControlResult {
            val targetIdx = if (!taskId.isNullOrBlank()) {
                tasks.indexOfFirst { it.id == taskId }.also {
                    if (it < 0) throw AppFunctionElementNotFoundException("Missing task")
                }
            } else 0
            val target = tasks[targetIdx]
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
            tasks[targetIdx] = updated
            return TaskPulseFocusControlResult(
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
    fun exposedAppFunctions_matchStrictUserScope() {
        val invoker = Class.forName(
            "com.example.appfunctions.\$TaskPulseAppFunctions_AppFunctionInvoker"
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
    fun appFunctions_crudSearchScopedEditCompleteAndFocusControlWork() = runBlocking {
        val backend = FakePhoneAppFunctionsBackend()
        val functions = TaskPulseAppFunctions(backend)
        val ctx = fakeContext()

        assertEquals(1, functions.listProjects(ctx, includeArchived = false).size)
        assertEquals(2, functions.listProjects(ctx, includeArchived = true).size)
        assertEquals("Math 240", functions.getProject(ctx, "math 240").name)

        // Search by query and by project name
        val hits = functions.searchTasks(ctx, query = "integrals", projectId = "Math 240")
        assertEquals(listOf("t_1"), hits.map { it.id })

        // Scoped edit preserves omitted scheduledStartMillis while clearing deadlineMillis=0 and updating focus time
        val edited = functions.updateTaskScheduleAndFocus(
            appFunctionContext = ctx,
            taskId = "t_1",
            deadlineMillis = 0L,
            pomodoroWorkMinutes = 40L,
            pomodoroWorkPeriods = 3L,
            pomodoroBreakCount = 2L
        )
        assertEquals(1_796_000_000_000L, edited.scheduledStartMillis)
        assertEquals(0L, edited.deadlineMillis)
        assertEquals(40L, edited.pomodoroWorkMinutes)
        assertEquals(120L, edited.projectedDurationMinutes)
        assertEquals("Practice integrals", edited.title)

        // Complete final occurrence of bounded series (completed=1, max=2)
        val finished = functions.completeTask(ctx, "t_rec")
        assertEquals("DONE", finished.status)
        assertTrue(finished.recurrenceSeriesFinished)
        assertFalse(finished.rolledOverToNextOccurrence)

        // Focus control lifecycle
        val started = functions.controlFocusSession(ctx, "start", "t_1")
        assertEquals("IN_PROGRESS", started.status)
        val advanced = functions.controlFocusSession(ctx, "advance_phase", "t_1")
        assertEquals("BREAK", advanced.pomodoroPhase)
        val paused = functions.controlFocusSession(ctx, "pause", "t_1")
        assertEquals("PAUSED", paused.status)

        // Archive & delete project
        val archived = functions.archiveProject(ctx, "p_math", archived = true)
        assertTrue(archived.archived)
        val deletedTask = functions.deleteTask(ctx, "t_1")
        assertTrue(deletedTask.deleted)
        val deletedProj = functions.deleteProject(ctx, "p_old")
        assertTrue(deletedProj.deleted)
    }

    @Test(expected = AppFunctionInvalidArgumentException::class)
    fun controlFocusSession_rejectsUnsupportedAction(): Unit = runBlocking {
        val functions = TaskPulseAppFunctions(FakePhoneAppFunctionsBackend())
        functions.controlFocusSession(fakeContext(), "DELETE_ALL", null)
    }

    @Test(expected = AppFunctionInvalidArgumentException::class)
    fun updateTaskScheduleAndFocus_rejectsEmptyPayload(): Unit = runBlocking {
        val functions = TaskPulseAppFunctions(FakePhoneAppFunctionsBackend())
        functions.updateTaskScheduleAndFocus(fakeContext(), taskId = "t_1")
    }
}

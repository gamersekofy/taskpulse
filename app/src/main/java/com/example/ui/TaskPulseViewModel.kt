package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.PomodoroPhase
import com.example.data.Project
import com.example.data.ProjectColor
import com.example.data.ProjectIcon
import com.example.data.ProjectWithStats
import com.example.data.TaskPulseRepository
import com.example.data.UiState
import com.example.data.WorkItem
import com.example.data.WorkPriority
import com.example.data.WorkStatus
import com.example.data.toShared
import com.example.shared.NlpProjectHeuristics
import com.example.shared.ProjectStatsCalculator
import com.example.shared.SharedRecurrenceEngine
import com.example.shared.SharedTimeFormatting
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class DashboardData(
    val projects: List<Project>,
    val workItems: List<WorkItem>,
    val projectsWithStats: List<ProjectWithStats>,
    val activeRunningItem: WorkItem?,
    val pausedItem: WorkItem?
) {
    val inboxItems: List<WorkItem>
        get() = workItems.filter { it.projectId.isBlank() }

    fun projectNameFor(projectId: String): String =
        if (projectId.isBlank()) {
            SharedRecurrenceEngine.INBOX_DISPLAY_NAME
        } else {
            projects.firstOrNull { it.id == projectId }?.name ?: SharedRecurrenceEngine.INBOX_DISPLAY_NAME
        }

    fun projectFor(projectId: String): Project? =
        if (projectId.isBlank()) null else projects.firstOrNull { it.id == projectId }
}

class TaskPulseViewModel(
    private val repository: TaskPulseRepository,
    private val currentUserId: String
) : ViewModel() {

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events: SharedFlow<String> = _events.asSharedFlow()

    val tickerMillis: StateFlow<Long> = flow {
        while (true) {
            emit(System.currentTimeMillis())
            delay(1000L)
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = System.currentTimeMillis()
    )

    val dashboardState: StateFlow<UiState<DashboardData>> = combine(
        repository.observeProjects(currentUserId),
        repository.observeWorkItems(currentUserId)
    ) { projects, items ->
        // Stat rollups come from :shared so the phone and watch dashboards agree.
        val sharedStats = ProjectStatsCalculator.compute(
            projects = projects.map { it.toShared() },
            workItems = items.map { it.toShared() }
        )
        val statsById = sharedStats.associateBy { it.project.id }
        val stats = projects.map { project ->
            val shared = statsById.getValue(project.id)
            ProjectWithStats(
                project = project,
                items = items.filter { it.projectId == project.id },
                doneCount = shared.doneCount,
                totalCount = shared.totalCount,
                totalProjectedMinutes = shared.totalProjectedMinutes,
                // Elapsed seconds is a phone-only concern (not part of the shared rollup).
                totalElapsedSeconds = items.filter { it.projectId == project.id }.sumOf { it.elapsedSeconds },
                completionFraction = shared.completionFraction
            )
        }

        val focus = ProjectStatsCalculator.selectFocus(items.map { it.toShared() })
        // Map the shared selection back onto the phone model instances.
        val active = focus.activeRunningItem?.let { selected -> items.firstOrNull { it.id == selected.id } }
        val paused = focus.pausedItem?.let { selected -> items.firstOrNull { it.id == selected.id } }

        UiState.Success(
            DashboardData(
                projects = projects,
                workItems = items,
                projectsWithStats = stats,
                activeRunningItem = active,
                pausedItem = paused
            )
        ) as UiState<DashboardData>
    }.catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w(TAG, "Error observing TaskPulse data", rootError)
        emit(UiState.Error(rootError.message ?: "Failed to load projects and tasks."))
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = UiState.Loading
    )

    fun saveProject(
        existingProjectId: String?,
        name: String,
        description: String,
        color: ProjectColor,
        icon: ProjectIcon,
        deadlineMillis: Long,
        onComplete: (String?) -> Unit = {}
    ) {
        viewModelScope.launch {
            if (existingProjectId.isNullOrBlank()) {
                repository.createProject(name, description, color, icon, deadlineMillis)
                    .onSuccess { newId ->
                        _events.tryEmit("Project \"$name\" created")
                        onComplete(newId)
                    }
                    .onFailure { e ->
                        _events.tryEmit(e.message ?: "Could not create project")
                        onComplete(null)
                    }
            } else {
                repository.updateProject(existingProjectId, name, description, color, icon, deadlineMillis)
                    .onSuccess {
                        _events.tryEmit("Project updated")
                        onComplete(existingProjectId)
                    }
                    .onFailure { e ->
                        _events.tryEmit(e.message ?: "Could not update project")
                        onComplete(null)
                    }
            }
        }
    }

    fun deleteProject(project: Project, childItems: List<WorkItem>) {
        viewModelScope.launch {
            repository.deleteProjectAndWorkItems(project.id, childItems.map { it.id })
                .onSuccess { _events.tryEmit("Deleted \"${project.name}\"") }
                .onFailure { e -> _events.tryEmit(e.message ?: "Failed to delete project") }
        }
    }

    fun saveWorkItem(
        existingItem: WorkItem?,
        projectId: String,
        title: String,
        notes: String,
        priority: WorkPriority,
        scheduledStartMillis: Long,
        scheduleHasTime: Boolean = true,
        pomodoroWorkMinutes: Long,
        pomodoroBreakMinutes: Long,
        pomodoroWorkPeriods: Long,
        pomodoroBreakCount: Long,
        deadlineMillis: Long,
        deadlineHasTime: Boolean = false,
        recurrenceType: String = SharedRecurrenceEngine.RECURRENCE_NONE,
        recurrenceDaysMask: Long = 0L,
        recurrenceIntervalDays: Long = 1L,
        onComplete: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch {
            if (existingItem == null) {
                repository.createWorkItem(
                    projectId = projectId,
                    title = title,
                    notes = notes,
                    priority = priority,
                    scheduledStartMillis = scheduledStartMillis,
                    scheduleHasTime = scheduleHasTime,
                    pomodoroWorkMinutes = pomodoroWorkMinutes,
                    pomodoroBreakMinutes = pomodoroBreakMinutes,
                    pomodoroWorkPeriods = pomodoroWorkPeriods,
                    pomodoroBreakCount = pomodoroBreakCount,
                    deadlineMillis = deadlineMillis,
                    deadlineHasTime = deadlineHasTime,
                    recurrenceType = recurrenceType,
                    recurrenceDaysMask = recurrenceDaysMask,
                    recurrenceIntervalDays = recurrenceIntervalDays
                ).onSuccess {
                    _events.tryEmit("Added \"$title\"")
                    onComplete(true)
                }.onFailure { e ->
                    _events.tryEmit(e.message ?: "Could not add work item")
                    onComplete(false)
                }
            } else {
                repository.updateWorkItemDetails(
                    existingItem = existingItem,
                    projectId = projectId,
                    title = title,
                    notes = notes,
                    priority = priority,
                    scheduledStartMillis = scheduledStartMillis,
                    scheduleHasTime = scheduleHasTime,
                    pomodoroWorkMinutes = pomodoroWorkMinutes,
                    pomodoroBreakMinutes = pomodoroBreakMinutes,
                    pomodoroWorkPeriods = pomodoroWorkPeriods,
                    pomodoroBreakCount = pomodoroBreakCount,
                    deadlineMillis = deadlineMillis,
                    deadlineHasTime = deadlineHasTime,
                    recurrenceType = recurrenceType,
                    recurrenceDaysMask = recurrenceDaysMask,
                    recurrenceIntervalDays = recurrenceIntervalDays
                ).onSuccess {
                    _events.tryEmit("Work item updated")
                    onComplete(true)
                }.onFailure { e ->
                    _events.tryEmit(e.message ?: "Could not update work item")
                    onComplete(false)
                }
            }
        }
    }

    fun quickCreateFromNlp(
        parsed: com.example.shared.NlpParsedTask,
        projects: List<Project>,
        fallbackProjectId: String? = null,
        onComplete: (Boolean) -> Unit = {}
    ) {
        val cleanTitle = parsed.title.trim()
        if (cleanTitle.isEmpty()) {
            onComplete(false)
            return
        }
        viewModelScope.launch {
            var resolvedProjectId: String? = when (val matched = parsed.matchedProjectId) {
                null -> null
                SharedRecurrenceEngine.INBOX_PROJECT_ID -> SharedRecurrenceEngine.INBOX_PROJECT_ID
                else -> matched.takeIf { id -> projects.any { it.id == id } }
            }
            var createdProjectName: String? = null

            val suggestedName = parsed.suggestedProjectName?.trim().orEmpty()
            if (resolvedProjectId == null && suggestedName.isNotEmpty()) {
                val desiredName = suggestedName
                val existingMatch = projects.firstOrNull { it.name.equals(desiredName, ignoreCase = true) }
                if (existingMatch != null) {
                    resolvedProjectId = existingMatch.id
                } else {
                    val isClassLike = isAcademicKeywordMatch(desiredName) || isAcademicKeywordMatch(cleanTitle)
                    val icon = if (isClassLike) ProjectIcon.CLASS else ProjectIcon.ROCKET
                    val color = ProjectColor.entries[kotlin.math.abs(desiredName.hashCode()) % ProjectColor.entries.size]
                    val projRes = repository.createProject(
                        name = desiredName,
                        description = "",
                        color = color,
                        icon = icon,
                        deadlineMillis = 0L
                    )
                    projRes.onSuccess { newId ->
                        resolvedProjectId = newId
                        createdProjectName = desiredName
                    }.onFailure { e ->
                        _events.tryEmit(e.message ?: "Could not create project #$desiredName")
                        onComplete(false)
                        return@launch
                    }
                }
            }

            if (resolvedProjectId == null) {
                resolvedProjectId = fallbackProjectId?.takeIf { id ->
                    id == SharedRecurrenceEngine.INBOX_PROJECT_ID || projects.any { it.id == id }
                } ?: SharedRecurrenceEngine.INBOX_PROJECT_ID
            }

            val finalProjectId = resolvedProjectId ?: SharedRecurrenceEngine.INBOX_PROJECT_ID

            repository.createWorkItem(
                projectId = finalProjectId,
                title = cleanTitle,
                notes = "",
                priority = WorkPriority.safeValueOf(parsed.priority),
                scheduledStartMillis = parsed.scheduledStartMillis,
                scheduleHasTime = parsed.scheduleHasTime,
                pomodoroWorkMinutes = parsed.pomodoroWorkMinutes,
                pomodoroBreakMinutes = parsed.pomodoroBreakMinutes,
                pomodoroWorkPeriods = parsed.pomodoroWorkPeriods,
                pomodoroBreakCount = parsed.pomodoroBreakCount,
                deadlineMillis = parsed.deadlineMillis,
                deadlineHasTime = parsed.deadlineHasTime,
                recurrenceType = parsed.recurrenceType,
                recurrenceDaysMask = parsed.recurrenceDaysMask,
                recurrenceIntervalDays = parsed.recurrenceIntervalDays
            ).onSuccess {
                val msg = if (createdProjectName != null) {
                    "Added \"$cleanTitle\" to #$createdProjectName"
                } else {
                    "Added \"$cleanTitle\""
                }
                _events.tryEmit(msg)
                onComplete(true)
            }.onFailure { e ->
                _events.tryEmit(e.message ?: "Could not add work item")
                onComplete(false)
            }
        }
    }

    private fun isAcademicKeywordMatch(text: String): Boolean = NlpProjectHeuristics.isAcademicKeywordMatch(text)

    fun startSession(targetItem: WorkItem, currentlyRunning: WorkItem?) {
        viewModelScope.launch {
            repository.startWorkSession(targetItem, currentlyRunning)
                .onSuccess {
                    val label = if (targetItem.phaseEnum == PomodoroPhase.BREAK && targetItem.statusEnum == WorkStatus.PAUSED) {
                        "Resumed break on \"${targetItem.title}\""
                    } else {
                        "Pomodoro started for \"${targetItem.title}\""
                    }
                    _events.tryEmit(label)
                }
                .onFailure { e -> _events.tryEmit(e.message ?: "Could not start session") }
        }
    }

    fun pauseSession(item: WorkItem) {
        viewModelScope.launch {
            repository.pauseWorkSession(item)
                .onSuccess { _events.tryEmit("Pomodoro paused") }
                .onFailure { e -> _events.tryEmit(e.message ?: "Could not pause session") }
        }
    }

    fun advancePhase(item: WorkItem) {
        viewModelScope.launch {
            val nowMillis = System.currentTimeMillis()
            repository.advancePomodoroPhase(item, autoContinue = item.statusEnum == WorkStatus.IN_PROGRESS, nowMillis = nowMillis)
                .onSuccess { next ->
                    val msg = if (next == null) {
                        if (item.isRecurring) {
                            val nextStart = item.toShared().rolledOverOrCompletedAt(nowMillis).first.scheduledStartMillis ?: 0L
                            val dayLabel = if (nextStart > 0L) SharedTimeFormatting.formatRelativeDay(nextStart, nowMillis) else item.recurrenceSummary()
                            "Rolled \"${item.title}\" to $dayLabel"
                        } else {
                            "Completed \"${item.title}\"!"
                        }
                    } else {
                        "Moved to ${next.label} (${next.durationMinutes}m)"
                    }
                    _events.tryEmit(msg)
                }
                .onFailure { e -> _events.tryEmit(e.message ?: "Could not switch period") }
        }
    }

    fun completeSession(item: WorkItem) {
        viewModelScope.launch {
            val nowMillis = System.currentTimeMillis()
            repository.completeWorkSession(item, nowMillis)
                .onSuccess { rolledOver ->
                    val msg = if (rolledOver) {
                        val nextStart = item.toShared().rolledOverOrCompletedAt(nowMillis).first.scheduledStartMillis ?: 0L
                        val dayLabel = if (nextStart > 0L) SharedTimeFormatting.formatRelativeDay(nextStart, nowMillis) else item.recurrenceSummary()
                        "Rolled \"${item.title}\" to $dayLabel"
                    } else {
                        "Completed \"${item.title}\"!"
                    }
                    _events.tryEmit(msg)
                }
                .onFailure { e -> _events.tryEmit(e.message ?: "Could not complete work item") }
        }
    }

    fun reopenWorkItem(item: WorkItem) {
        viewModelScope.launch {
            repository.reopenWorkItem(item)
                .onSuccess { _events.tryEmit("Reopened \"${item.title}\"") }
                .onFailure { e -> _events.tryEmit(e.message ?: "Could not reopen work item") }
        }
    }

    fun updateProgress(item: WorkItem, newPercent: Long) {
        viewModelScope.launch {
            repository.updateProgressPercent(item, newPercent)
                .onSuccess { rolledOver ->
                    if (rolledOver) {
                        _events.tryEmit("Rolled \"${item.title}\" to next occurrence (${item.recurrenceSummary()})")
                    }
                }
                .onFailure { e -> _events.tryEmit(e.message ?: "Could not update progress") }
        }
    }

    fun postponeWorkItem(item: WorkItem) {
        viewModelScope.launch {
            repository.postponeWorkItem(item)
                .onSuccess { _events.tryEmit("Moved \"${item.title}\" forward 1 day") }
                .onFailure { e -> _events.tryEmit(e.message ?: "Could not postpone work item") }
        }
    }

    fun duplicateWorkItem(item: WorkItem) {
        viewModelScope.launch {
            repository.duplicateWorkItem(item)
                .onSuccess { _events.tryEmit("Duplicated \"${item.title}\"") }
                .onFailure { e -> _events.tryEmit(e.message ?: "Could not duplicate work item") }
        }
    }

    fun deleteWorkItem(item: WorkItem) {
        viewModelScope.launch {
            repository.deleteWorkItem(item.id)
                .onSuccess { _events.tryEmit("Removed \"${item.title}\"") }
                .onFailure { e -> _events.tryEmit(e.message ?: "Could not delete work item") }
        }
    }

    private companion object {
        const val TAG = "TaskPulseVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}

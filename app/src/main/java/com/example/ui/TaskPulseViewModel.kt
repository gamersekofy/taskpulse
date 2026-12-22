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
import com.example.nlp.AiCoreTaskEnhancer
import com.example.nlp.AiFocusCoaching
import com.example.nlp.AiWorkloadInsight
import com.example.security.ProjectLockController
import com.example.shared.CompletionMilestone
import com.example.shared.NlpProjectHeuristics
import com.example.shared.PublicAliasGenerator
import com.example.shared.ProjectItemSortOrder
import com.example.shared.ProjectStatsCalculator
import com.example.shared.SearchDueWindow
import com.example.shared.SearchStatusFilter
import com.example.shared.SharedMilestoneDetector
import com.example.shared.SharedRecurrenceEngine
import com.example.shared.SharedTaskSearchFilter
import com.example.shared.SharedTimeFormatting
import com.example.shared.SharedWorkspaceFilter
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class WorkloadInsightUiState(
    val fingerprint: String = "",
    val insight: AiWorkloadInsight? = null,
    val isLoading: Boolean = false
)

data class FocusCoachingUiState(
    val fingerprint: String = "",
    val coaching: AiFocusCoaching? = null,
    val isLoading: Boolean = false
)

data class UiFeedbackEvent(
    val message: String,
    val actionLabel: String? = null,
    val onAction: (() -> Unit)? = null
)

data class DashboardData(
    val projects: List<Project>,
    val workItems: List<WorkItem>,
    val projectsWithStats: List<ProjectWithStats>,
    val activeRunningItem: WorkItem?,
    val pausedItem: WorkItem?,
    val archivedProjects: List<Project> = emptyList(),
    val archivedWorkItems: List<WorkItem> = emptyList(),
    val archivedProjectsWithStats: List<ProjectWithStats> = emptyList()
) {
    val allProjectsForSync: List<Project>
        get() = projects + archivedProjects

    val allWorkItemsForSync: List<WorkItem>
        get() = workItems + archivedWorkItems

    val inboxItems: List<WorkItem>
        get() = workItems.filter { it.projectId.isBlank() }

    fun projectNameFor(projectId: String): String =
        if (projectId.isBlank()) {
            SharedRecurrenceEngine.INBOX_DISPLAY_NAME
        } else {
            projects.firstOrNull { it.id == projectId }?.name
                ?: archivedProjects.firstOrNull { it.id == projectId }?.name
                ?: SharedRecurrenceEngine.INBOX_DISPLAY_NAME
        }

    fun projectFor(projectId: String): Project? =
        if (projectId.isBlank()) {
            null
        } else {
            projects.firstOrNull { it.id == projectId }
                ?: archivedProjects.firstOrNull { it.id == projectId }
        }

    fun displayTitleFor(item: WorkItem, unlockedProjectIds: Set<String>): String =
        PublicAliasGenerator.displayTitle(
            item = item.toShared(),
            project = projectFor(item.projectId)?.toShared(),
            unlockedProjectIds = unlockedProjectIds
        )
}

class TaskPulseViewModel(
    private val repository: TaskPulseRepository,
    private val currentUserId: String
) : ViewModel() {

    private val _events = MutableSharedFlow<UiFeedbackEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<UiFeedbackEvent> = _events.asSharedFlow()

    private val _milestones = MutableSharedFlow<CompletionMilestone>(extraBufferCapacity = 8)
    val milestones: SharedFlow<CompletionMilestone> = _milestones.asSharedFlow()

    val projectLockController = ProjectLockController()

    // Persistent UI navigation/filter/sort state across bottom-tab switches
    private val _selectedProjectId = MutableStateFlow<String?>(null)
    val selectedProjectId: StateFlow<String?> = _selectedProjectId.asStateFlow()

    private val _isProjectDetailOpen = MutableStateFlow(false)
    val isProjectDetailOpen: StateFlow<Boolean> = _isProjectDetailOpen.asStateFlow()

    private val _viewingArchivedProjects = MutableStateFlow(false)
    val viewingArchivedProjects: StateFlow<Boolean> = _viewingArchivedProjects.asStateFlow()

    private val _projectItemFilters = MutableStateFlow<Map<String, String>>(emptyMap())
    val projectItemFilters: StateFlow<Map<String, String>> = _projectItemFilters.asStateFlow()

    private val _projectSortOrders = MutableStateFlow<Map<String, ProjectItemSortOrder>>(emptyMap())
    val projectSortOrders: StateFlow<Map<String, ProjectItemSortOrder>> = _projectSortOrders.asStateFlow()

    private val _hideOverdueInToday = MutableStateFlow(false)
    val hideOverdueInToday: StateFlow<Boolean> = _hideOverdueInToday.asStateFlow()

    private val _searchFilter = MutableStateFlow(SharedTaskSearchFilter())
    val searchFilter: StateFlow<SharedTaskSearchFilter> = _searchFilter.asStateFlow()

    // Session-scoped user pick for Focus hero; survives tab navigation until app process exits.
    private val _selectedFocusItemId = MutableStateFlow<String?>(null)
    val selectedFocusItemId: StateFlow<String?> = _selectedFocusItemId.asStateFlow()

    private val _workloadInsightState = MutableStateFlow(WorkloadInsightUiState())
    val workloadInsightState: StateFlow<WorkloadInsightUiState> = _workloadInsightState.asStateFlow()

    private val _focusCoachingState = MutableStateFlow(FocusCoachingUiState())
    val focusCoachingState: StateFlow<FocusCoachingUiState> = _focusCoachingState.asStateFlow()

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    private var workloadJob: Job? = null
    private var focusCoachingJob: Job? = null

    fun refreshFromCloud(onSynced: (suspend () -> Unit)? = null) {
        if (_isRefreshing.value) return
        viewModelScope.launch {
            _isRefreshing.value = true
            val startedAt = System.currentTimeMillis()
            try {
                repository.fetchProjectsOnce(currentUserId)
                repository.fetchWorkItemsOnce(currentUserId)
                onSynced?.invoke()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Pull-to-refresh sync failed", e)
                emitMessage(e.localizedMessage ?: "Couldn't refresh right now")
            } finally {
                val elapsed = System.currentTimeMillis() - startedAt
                if (elapsed < 450L) {
                    delay(450L - elapsed)
                }
                _isRefreshing.value = false
            }
        }
    }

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
    ) { allProjects, allItems ->
        val partition = SharedWorkspaceFilter.partition(
            projects = allProjects.map { it.toShared() },
            workItems = allItems.map { it.toShared() }
        )
        val activeProjectIds = partition.activeProjects.map { it.id }.toSet()
        val archivedProjectIds = partition.archivedProjects.map { it.id }.toSet()

        val activeProjects = allProjects.filter { !it.archived && it.id in activeProjectIds }
        val archivedProjects = allProjects.filter { it.archived || it.id in archivedProjectIds }
        val activeItems = allItems.filter { it.projectId.isBlank() || it.projectId !in archivedProjectIds }
        val archivedItems = allItems.filter { it.projectId.isNotBlank() && it.projectId in archivedProjectIds }

        fun buildStatsList(projectList: List<Project>, itemList: List<WorkItem>): List<ProjectWithStats> {
            val sharedStats = ProjectStatsCalculator.compute(
                projects = projectList.map { it.toShared() },
                workItems = itemList.map { it.toShared() }
            )
            val statsById = sharedStats.associateBy { it.project.id }
            return projectList.map { project ->
                val shared = statsById.getValue(project.id)
                val projItems = itemList.filter { it.projectId == project.id }
                ProjectWithStats(
                    project = project,
                    items = projItems,
                    doneCount = shared.doneCount,
                    totalCount = shared.totalCount,
                    totalProjectedMinutes = shared.totalProjectedMinutes,
                    totalElapsedSeconds = projItems.sumOf { it.elapsedSeconds },
                    completionFraction = shared.completionFraction
                )
            }
        }

        val activeStats = buildStatsList(activeProjects, activeItems)
        val archivedStats = buildStatsList(archivedProjects, archivedItems)

        val focus = ProjectStatsCalculator.selectFocus(activeItems.map { it.toShared() })
        val active = focus.activeRunningItem?.let { selected -> activeItems.firstOrNull { it.id == selected.id } }
        val paused = focus.pausedItem?.let { selected -> activeItems.firstOrNull { it.id == selected.id } }

        UiState.Success(
            DashboardData(
                projects = activeProjects,
                workItems = activeItems,
                projectsWithStats = activeStats,
                activeRunningItem = active,
                pausedItem = paused,
                archivedProjects = archivedProjects,
                archivedWorkItems = archivedItems,
                archivedProjectsWithStats = archivedStats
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

    fun selectProject(projectId: String?, openDetail: Boolean) {
        _selectedProjectId.value = projectId
        _isProjectDetailOpen.value = openDetail
    }

    fun setViewingArchivedProjects(viewing: Boolean) {
        _viewingArchivedProjects.value = viewing
        if (viewing) {
            _isProjectDetailOpen.value = false
            _selectedProjectId.value = null
        }
    }

    fun setProjectItemFilter(projectKey: String, filterName: String) {
        _projectItemFilters.value = _projectItemFilters.value + (projectKey to filterName)
        val currentSort = _projectSortOrders.value[projectKey]
        val validOptions = ProjectItemSortOrder.optionsForFilter(filterName)
        if (currentSort == null || currentSort !in validOptions) {
            _projectSortOrders.value = _projectSortOrders.value +
                (projectKey to ProjectItemSortOrder.defaultForFilter(filterName))
        }
    }

    fun setProjectSortOrder(projectKey: String, sortOrder: ProjectItemSortOrder) {
        _projectSortOrders.value = _projectSortOrders.value + (projectKey to sortOrder)
    }

    fun setHideOverdueInToday(hide: Boolean) {
        _hideOverdueInToday.value = hide
    }

    fun updateSearchQuery(query: String) {
        _searchFilter.value = _searchFilter.value.copy(query = query)
    }

    fun setSearchStatus(status: SearchStatusFilter) {
        _searchFilter.value = _searchFilter.value.copy(status = status)
    }

    fun setSearchDueWindow(dueWindow: SearchDueWindow) {
        _searchFilter.value = _searchFilter.value.copy(dueWindow = dueWindow)
    }

    fun toggleSearchPriority(priorityKey: String) {
        val current = _searchFilter.value.priorities
        val next = if (priorityKey in current) current - priorityKey else current + priorityKey
        _searchFilter.value = _searchFilter.value.copy(priorities = next)
    }

    fun toggleSearchProjectId(projectKey: String) {
        val current = _searchFilter.value.projectIds
        val next = if (projectKey in current) current - projectKey else current + projectKey
        _searchFilter.value = _searchFilter.value.copy(projectIds = next)
    }

    fun clearSearchFilters() {
        _searchFilter.value = _searchFilter.value.copy(
            status = SearchStatusFilter.ALL,
            priorities = emptySet(),
            projectIds = emptySet(),
            dueWindow = SearchDueWindow.ALL
        )
    }

    fun clearAllSearch() {
        _searchFilter.value = SharedTaskSearchFilter()
    }

    fun selectFocusCandidate(itemId: String?) {
        _selectedFocusItemId.value = itemId
    }

    fun ensureWorkloadInsight(
        data: DashboardData,
        nowMillis: Long,
        hideOverdue: Boolean,
        suggestionsEnabled: Boolean,
        aiCoreEnabled: Boolean,
        forceRefresh: Boolean = false
    ) {
        if (!suggestionsEnabled) {
            workloadJob?.cancel()
            _workloadInsightState.value = WorkloadInsightUiState()
            return
        }
        val dayKey = SharedTimeFormatting.startOfDayOffsetMillis(0, nowMillis)
        val fingerprint = buildString {
            append(dayKey).append('|').append(hideOverdue).append('|').append(aiCoreEnabled).append('|')
            data.workItems.forEach {
                append(it.id).append(':').append(it.status).append(':').append(it.priority)
                    .append(':').append(it.scheduledStartMillis).append(':').append(it.deadlineMillis)
                    .append(':').append(it.pomodoroWorkPeriods).append(':').append(it.pomodoroWorkMinutes)
                    .append(';')
            }
        }
        val current = _workloadInsightState.value
        if (!forceRefresh && current.fingerprint == fingerprint && (current.insight != null || current.isLoading)) {
            return
        }
        workloadJob?.cancel()
        if (!aiCoreEnabled) {
            val local = AiCoreTaskEnhancer.buildLocalWorkloadInsight(
                workItems = data.workItems,
                projects = data.projects,
                nowMillis = nowMillis,
                hideOverdue = hideOverdue
            )
            _workloadInsightState.value = WorkloadInsightUiState(
                fingerprint = fingerprint,
                insight = local,
                isLoading = false
            )
            return
        }

        val validPrevious = current.insight?.takeIf { prev ->
            prev.recommendedItemId == null || data.workItems.any {
                it.id == prev.recommendedItemId && it.statusEnum != WorkStatus.DONE
            }
        }
        _workloadInsightState.value = WorkloadInsightUiState(
            fingerprint = fingerprint,
            insight = if (forceRefresh) validPrevious else validPrevious,
            isLoading = true
        )
        workloadJob = viewModelScope.launch {
            val generated = AiCoreTaskEnhancer.generateWorkloadInsight(
                workItems = data.workItems,
                projects = data.projects,
                nowMillis = nowMillis,
                hideOverdue = hideOverdue,
                aiEnabled = true
            )
            _workloadInsightState.value = WorkloadInsightUiState(
                fingerprint = fingerprint,
                insight = generated,
                isLoading = false
            )
        }
    }

    fun ensureFocusCoaching(
        activeOrTopItem: WorkItem?,
        data: DashboardData,
        nowMillis: Long,
        openTodayCount: Int,
        overdueCount: Int,
        completedTodayCount: Int,
        focusedTodayMinutes: Long,
        suggestionsEnabled: Boolean,
        aiCoreEnabled: Boolean
    ) {
        if (!suggestionsEnabled) {
            focusCoachingJob?.cancel()
            _focusCoachingState.value = FocusCoachingUiState()
            return
        }
        val dayKey = SharedTimeFormatting.startOfDayOffsetMillis(0, nowMillis)
        val projectName = activeOrTopItem?.let { data.projectFor(it.projectId)?.name }
        val fingerprint = "${activeOrTopItem?.id}:${activeOrTopItem?.status}:${activeOrTopItem?.currentPeriodIndex}:${activeOrTopItem?.pomodoroPhase}:$openTodayCount:$overdueCount:$completedTodayCount:$dayKey:$aiCoreEnabled"
        val current = _focusCoachingState.value
        if (current.fingerprint == fingerprint && (current.coaching != null || current.isLoading)) {
            return
        }
        focusCoachingJob?.cancel()
        if (!aiCoreEnabled) {
            val local = AiCoreTaskEnhancer.buildLocalFocusCoaching(
                activeOrTopItem = activeOrTopItem,
                openTodayCount = openTodayCount,
                overdueCount = overdueCount,
                completedTodayCount = completedTodayCount,
                projectName = projectName,
                focusedTodayMinutes = focusedTodayMinutes,
                nowMillis = nowMillis
            )
            _focusCoachingState.value = FocusCoachingUiState(
                fingerprint = fingerprint,
                coaching = local,
                isLoading = false
            )
            return
        }

        _focusCoachingState.value = FocusCoachingUiState(
            fingerprint = fingerprint,
            coaching = current.coaching,
            isLoading = true
        )
        focusCoachingJob = viewModelScope.launch {
            val generated = AiCoreTaskEnhancer.generateFocusCoaching(
                activeOrTopItem = activeOrTopItem,
                openTodayCount = openTodayCount,
                overdueCount = overdueCount,
                completedTodayCount = completedTodayCount,
                aiEnabled = true,
                projectName = projectName,
                focusedTodayMinutes = focusedTodayMinutes,
                nowMillis = nowMillis
            )
            _focusCoachingState.value = FocusCoachingUiState(
                fingerprint = fingerprint,
                coaching = generated,
                isLoading = false
            )
        }
    }

    private fun emitMessage(message: String) {
        _events.tryEmit(UiFeedbackEvent(message = message))
    }

    private val pendingAutoDeleteJobs = mutableMapOf<String, kotlinx.coroutines.Job>()

    fun saveProject(
        existingProjectId: String?,
        name: String,
        description: String,
        color: ProjectColor,
        icon: ProjectIcon,
        deadlineMillis: Long,
        autoDeleteOnComplete: Boolean = false,
        protectedProject: Boolean = false,
        onComplete: (String?) -> Unit = {}
    ) {
        viewModelScope.launch {
            if (existingProjectId.isNullOrBlank()) {
                repository.createProject(
                    name = name,
                    description = description,
                    color = color,
                    icon = icon,
                    deadlineMillis = deadlineMillis,
                    autoDeleteOnComplete = autoDeleteOnComplete,
                    protectedProject = protectedProject
                )
                    .onSuccess { newId ->
                        emitMessage("Project \"$name\" created")
                        onComplete(newId)
                    }
                    .onFailure { e ->
                        emitMessage(e.message ?: "Could not create project")
                        onComplete(null)
                    }
            } else {
                repository.updateProject(
                    projectId = existingProjectId,
                    name = name,
                    description = description,
                    color = color,
                    icon = icon,
                    deadlineMillis = deadlineMillis,
                    autoDeleteOnComplete = autoDeleteOnComplete,
                    protectedProject = protectedProject
                )
                    .onSuccess {
                        emitMessage("Project updated")
                        onComplete(existingProjectId)
                    }
                    .onFailure { e ->
                        emitMessage(e.message ?: "Could not update project")
                        onComplete(null)
                    }
            }
        }
    }

    fun setProjectArchived(project: Project, archived: Boolean) {
        viewModelScope.launch {
            repository.setProjectArchived(project.id, archived)
                .onSuccess {
                    if (archived && _selectedProjectId.value == project.id) {
                        _isProjectDetailOpen.value = false
                        _selectedProjectId.value = null
                    }
                    if (!archived && _viewingArchivedProjects.value && _selectedProjectId.value == project.id) {
                        _isProjectDetailOpen.value = false
                        _selectedProjectId.value = null
                    }
                    emitMessage(
                        if (archived) "Archived \"${project.name}\""
                        else "Unarchived \"${project.name}\""
                    )
                }
                .onFailure { e ->
                    emitMessage(e.message ?: "Could not update project archive state")
                }
        }
    }

    fun deleteProject(project: Project, childItems: List<WorkItem>) {
        viewModelScope.launch {
            repository.deleteProjectAndWorkItems(project.id, childItems.map { it.id })
                .onSuccess {
                    if (_selectedProjectId.value == project.id) {
                        _isProjectDetailOpen.value = false
                        _selectedProjectId.value = null
                    }
                    emitMessage("Deleted \"${project.name}\"")
                }
                .onFailure { e -> emitMessage(e.message ?: "Failed to delete project") }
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
        recurrenceMaxCount: Long = existingItem?.recurrenceMaxCount ?: 0L,
        recurrenceEndAfterDays: Long = existingItem?.recurrenceEndAfterDays ?: 0L,
        recurrenceEndAnchorMillis: Long = existingItem?.recurrenceEndAnchorMillis ?: 0L,
        enableDndDuringFocus: Boolean = existingItem?.enableDndDuringFocus ?: false,
        cardFinishOverride: String = existingItem?.cardFinishOverride ?: "",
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
                    recurrenceIntervalDays = recurrenceIntervalDays,
                    recurrenceMaxCount = recurrenceMaxCount,
                    recurrenceEndAfterDays = recurrenceEndAfterDays,
                    recurrenceEndAnchorMillis = recurrenceEndAnchorMillis,
                    enableDndDuringFocus = enableDndDuringFocus,
                    cardFinishOverride = cardFinishOverride
                ).onSuccess {
                    emitMessage("Added \"$title\"")
                    onComplete(true)
                }.onFailure { e ->
                    emitMessage(e.message ?: "Could not add work item")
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
                    recurrenceIntervalDays = recurrenceIntervalDays,
                    recurrenceMaxCount = recurrenceMaxCount,
                    recurrenceEndAfterDays = recurrenceEndAfterDays,
                    recurrenceEndAnchorMillis = recurrenceEndAnchorMillis,
                    enableDndDuringFocus = enableDndDuringFocus,
                    cardFinishOverride = cardFinishOverride
                ).onSuccess {
                    emitMessage("Work item updated")
                    onComplete(true)
                }.onFailure { e ->
                    emitMessage(e.message ?: "Could not update work item")
                    onComplete(false)
                }
            }
        }
    }

    fun quickCreateFromNlp(
        parsed: com.example.shared.NlpParsedTask,
        projects: List<Project>,
        notes: String = "",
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
                        emitMessage(e.message ?: "Could not create project #$desiredName")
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
                notes = notes.trim(),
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
                recurrenceIntervalDays = parsed.recurrenceIntervalDays,
                recurrenceMaxCount = parsed.recurrenceMaxCount,
                recurrenceEndAfterDays = parsed.recurrenceEndAfterDays,
                recurrenceEndAnchorMillis = parsed.recurrenceEndAnchorMillis
            ).onSuccess {
                val msg = if (createdProjectName != null) {
                    "Added \"$cleanTitle\" to #$createdProjectName"
                } else {
                    "Added \"$cleanTitle\""
                }
                emitMessage(msg)
                onComplete(true)
            }.onFailure { e ->
                emitMessage(e.message ?: "Could not add work item")
                onComplete(false)
            }
        }
    }

    private fun isAcademicKeywordMatch(text: String): Boolean = NlpProjectHeuristics.isAcademicKeywordMatch(text)

    fun startSession(targetItem: WorkItem, currentlyRunning: WorkItem?) {
        _selectedFocusItemId.value = targetItem.id
        viewModelScope.launch {
            repository.startWorkSession(targetItem, currentlyRunning)
                .onSuccess {
                    val owningProject = (dashboardState.value as? UiState.Success)?.data?.projectFor(targetItem.projectId)
                    val safeTitle = safeToastTitle(targetItem, owningProject)
                    val label = if (targetItem.phaseEnum == PomodoroPhase.BREAK && targetItem.statusEnum == WorkStatus.PAUSED) {
                        "Resumed break on \"$safeTitle\""
                    } else {
                        "Pomodoro started for \"$safeTitle\""
                    }
                    emitMessage(label)
                }
                .onFailure { e -> emitMessage(e.message ?: "Could not start session") }
        }
    }

    fun pauseSession(item: WorkItem) {
        viewModelScope.launch {
            repository.pauseWorkSession(item)
                .onSuccess { emitMessage("Pomodoro paused") }
                .onFailure { e -> emitMessage(e.message ?: "Could not pause session") }
        }
    }

    fun advancePhase(item: WorkItem) {
        viewModelScope.launch {
            val nowMillis = System.currentTimeMillis()
            val snapshotBefore = item
            repository.advancePomodoroPhase(item, autoContinue = item.statusEnum == WorkStatus.IN_PROGRESS, nowMillis = nowMillis)
                .onSuccess { next ->
                    if (next == null) {
                        val owningProject = (dashboardState.value as? UiState.Success)?.data?.projectFor(item.projectId)
                        val safeTitle = safeToastTitle(item, owningProject)
                        val (outcomeUpdate, rolledOver) = item.toShared().rolledOverOrCompletedAt(nowMillis)
                        val msg = when {
                            rolledOver -> {
                                val nextStart = outcomeUpdate.scheduledStartMillis ?: 0L
                                val dayLabel = if (nextStart > 0L) SharedTimeFormatting.formatRelativeDay(nextStart, nowMillis) else item.recurrenceSummary()
                                "Rolled \"$safeTitle\" to $dayLabel"
                            }
                            item.isRecurring -> "Series finished: \"$safeTitle\""
                            else -> "Completed \"$safeTitle\"!"
                        }
                        _events.tryEmit(
                            UiFeedbackEvent(
                                message = msg,
                                actionLabel = "Undo",
                                onAction = { undoCompletion(snapshotBefore) }
                            )
                        )
                    } else {
                        emitMessage("Moved to ${next.label} (${next.durationMinutes}m)")
                    }
                }
                .onFailure { e -> emitMessage(e.message ?: "Could not switch period") }
        }
    }

    fun rewindPhase(item: WorkItem) {
        viewModelScope.launch {
            val nowMillis = System.currentTimeMillis()
            repository.rewindPomodoroPhase(
                item = item,
                autoContinue = item.statusEnum == WorkStatus.IN_PROGRESS,
                nowMillis = nowMillis
            )
                .onSuccess { prev ->
                    if (prev != null) {
                        emitMessage("Back to ${prev.label} (${prev.durationMinutes}m)")
                    }
                }
                .onFailure { e -> emitMessage(e.message ?: "Could not return to previous period") }
        }
    }

    fun completeSession(item: WorkItem) {
        viewModelScope.launch {
            val nowMillis = System.currentTimeMillis()
            val snapshotBefore = item
            val itemsBefore = (dashboardState.value as? UiState.Success)?.data
                ?.workItems.orEmpty().map { it.toShared() }
            repository.completeWorkSession(item, nowMillis)
                .onSuccess { rolledOver ->
                    if (_selectedFocusItemId.value == item.id) {
                        _selectedFocusItemId.value = null
                    }
                    SharedMilestoneDetector.detect(
                        completedItem = snapshotBefore.toShared(),
                        allItemsBefore = itemsBefore,
                        rolledOver = rolledOver,
                        nowMillis = nowMillis
                    )?.let { _milestones.tryEmit(it) }
                    val owningProject = (dashboardState.value as? UiState.Success)?.data?.projectFor(item.projectId)
                    val safeTitle = safeToastTitle(item, owningProject)
                    val shouldAutoDelete = !rolledOver && owningProject?.autoDeleteOnComplete == true
                    val msg = when {
                        rolledOver -> {
                            val nextStart = item.toShared().rolledOverOrCompletedAt(nowMillis).first.scheduledStartMillis ?: 0L
                            val dayLabel = if (nextStart > 0L) SharedTimeFormatting.formatRelativeDay(nextStart, nowMillis) else item.recurrenceSummary()
                            "Rolled \"$safeTitle\" to $dayLabel"
                        }
                        shouldAutoDelete -> "Completed \"$safeTitle\" — removing soon"
                        item.isRecurring -> "Series finished: \"$safeTitle\""
                        else -> "Completed \"$safeTitle\""
                    }
                    if (shouldAutoDelete) {
                        pendingAutoDeleteJobs.remove(item.id)?.cancel()
                        pendingAutoDeleteJobs[item.id] = viewModelScope.launch {
                            kotlinx.coroutines.delay(6_000L)
                            pendingAutoDeleteJobs.remove(item.id)
                            repository.deleteWorkItem(item.id)
                        }
                    }
                    _events.tryEmit(
                        UiFeedbackEvent(
                            message = msg,
                            actionLabel = "Undo",
                            onAction = { undoCompletion(snapshotBefore) }
                        )
                    )
                }
                .onFailure { e -> emitMessage(e.message ?: "Could not complete work item") }
        }
    }

    fun undoCompletion(previousItem: WorkItem) {
        pendingAutoDeleteJobs.remove(previousItem.id)?.cancel()
        viewModelScope.launch {
            val owningProject = (dashboardState.value as? UiState.Success)?.data?.projectFor(previousItem.projectId)
            val safeTitle = safeToastTitle(previousItem, owningProject)
            repository.restoreWorkItemSnapshot(previousItem)
                .onSuccess { emitMessage("Undid completion for \"$safeTitle\"") }
                .onFailure { e -> emitMessage(e.message ?: "Could not undo completion") }
        }
    }

    fun reopenWorkItem(item: WorkItem) {
        viewModelScope.launch {
            val owningProject = (dashboardState.value as? UiState.Success)?.data?.projectFor(item.projectId)
            val safeTitle = safeToastTitle(item, owningProject)
            repository.reopenWorkItem(item)
                .onSuccess { emitMessage("Reopened \"$safeTitle\"") }
                .onFailure { e -> emitMessage(e.message ?: "Could not reopen work item") }
        }
    }

    fun resetWorkSession(item: WorkItem) {
        viewModelScope.launch {
            val owningProject = (dashboardState.value as? UiState.Success)?.data?.projectFor(item.projectId)
            val safeTitle = safeToastTitle(item, owningProject)
            repository.resetWorkSession(item)
                .onSuccess { emitMessage("Reset progress for \"$safeTitle\"") }
                .onFailure { e -> emitMessage(e.message ?: "Could not reset session") }
        }
    }

    private fun resolveTargetDayAnchor(item: WorkItem, offsetDays: Int, nowMillis: Long): Long {
        val targetDayStart = SharedTimeFormatting.startOfDayOffsetMillis(offsetDays, nowMillis)
        if (!item.scheduleHasTime || item.scheduledStartMillis <= 0L) return targetDayStart
        val srcCal = java.util.Calendar.getInstance().apply { timeInMillis = item.scheduledStartMillis }
        return java.util.Calendar.getInstance().apply {
            timeInMillis = targetDayStart
            set(java.util.Calendar.HOUR_OF_DAY, srcCal.get(java.util.Calendar.HOUR_OF_DAY))
            set(java.util.Calendar.MINUTE, srcCal.get(java.util.Calendar.MINUTE))
            set(java.util.Calendar.SECOND, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    fun continueToday(item: WorkItem) {
        viewModelScope.launch {
            val owningProject = (dashboardState.value as? UiState.Success)?.data?.projectFor(item.projectId)
            val safeTitle = safeToastTitle(item, owningProject)
            val newStart = resolveTargetDayAnchor(item, 0, System.currentTimeMillis())
            repository.rescheduleWorkItemDate(item, newStart, item.scheduleHasTime)
                .onSuccess { emitMessage("Moved \"$safeTitle\" to Today") }
                .onFailure { e -> emitMessage(e.message ?: "Could not move task to Today") }
        }
    }

    fun moveToTomorrow(item: WorkItem) {
        viewModelScope.launch {
            val owningProject = (dashboardState.value as? UiState.Success)?.data?.projectFor(item.projectId)
            val safeTitle = safeToastTitle(item, owningProject)
            val newStart = resolveTargetDayAnchor(item, 1, System.currentTimeMillis())
            repository.rescheduleWorkItemDate(item, newStart, item.scheduleHasTime)
                .onSuccess { emitMessage("Moved \"$safeTitle\" to Tomorrow") }
                .onFailure { e -> emitMessage(e.message ?: "Could not move task to Tomorrow") }
        }
    }

    fun updateProgress(item: WorkItem, newPercent: Long) {
        viewModelScope.launch {
            val nowMillis = System.currentTimeMillis()
            val snapshotBefore = item
            val itemsBefore = if (newPercent >= 100L) {
                (dashboardState.value as? UiState.Success)?.data
                    ?.workItems.orEmpty().map { it.toShared() }
            } else {
                emptyList()
            }
            repository.updateProgressPercent(item, newPercent)
                .onSuccess { rolledOver ->
                    val owningProject = (dashboardState.value as? UiState.Success)?.data?.projectFor(item.projectId)
                    val safeTitle = safeToastTitle(item, owningProject)
                    if (newPercent >= 100L && itemsBefore.isNotEmpty()) {
                        SharedMilestoneDetector.detect(
                            completedItem = snapshotBefore.toShared(),
                            allItemsBefore = itemsBefore,
                            rolledOver = rolledOver,
                            nowMillis = nowMillis
                        )?.let { _milestones.tryEmit(it) }
                    }
                    if (rolledOver) {
                        _events.tryEmit(
                            UiFeedbackEvent(
                                message = "Rolled \"$safeTitle\" to next occurrence (${item.recurrenceSummary()})",
                                actionLabel = "Undo",
                                onAction = { undoCompletion(snapshotBefore) }
                            )
                        )
                    } else if (newPercent >= 100L) {
                        val shouldAutoDelete = owningProject?.autoDeleteOnComplete == true
                        val doneMsg = when {
                            shouldAutoDelete -> "Completed \"$safeTitle\" — removing soon"
                            item.isRecurring -> "Series finished: \"$safeTitle\""
                            else -> "Completed \"$safeTitle\""
                        }
                        if (shouldAutoDelete) {
                            pendingAutoDeleteJobs.remove(item.id)?.cancel()
                            pendingAutoDeleteJobs[item.id] = viewModelScope.launch {
                                kotlinx.coroutines.delay(6_000L)
                                pendingAutoDeleteJobs.remove(item.id)
                                repository.deleteWorkItem(item.id)
                            }
                        }
                        _events.tryEmit(
                            UiFeedbackEvent(
                                message = doneMsg,
                                actionLabel = "Undo",
                                onAction = { undoCompletion(snapshotBefore) }
                            )
                        )
                    }
                }
                .onFailure { e -> emitMessage(e.message ?: "Could not update progress") }
        }
    }

    fun postponeWorkItem(item: WorkItem) {
        viewModelScope.launch {
            val owningProject = (dashboardState.value as? UiState.Success)?.data?.projectFor(item.projectId)
            val safeTitle = safeToastTitle(item, owningProject)
            repository.postponeWorkItem(item)
                .onSuccess { emitMessage("Moved \"$safeTitle\" forward 1 day") }
                .onFailure { e -> emitMessage(e.message ?: "Could not postpone work item") }
        }
    }

    fun duplicateWorkItem(item: WorkItem) {
        viewModelScope.launch {
            val owningProject = (dashboardState.value as? UiState.Success)?.data?.projectFor(item.projectId)
            val safeTitle = safeToastTitle(item, owningProject)
            repository.duplicateWorkItem(item)
                .onSuccess { emitMessage("Duplicated \"$safeTitle\"") }
                .onFailure { e -> emitMessage(e.message ?: "Could not duplicate work item") }
        }
    }

    fun deleteWorkItem(item: WorkItem) {
        viewModelScope.launch {
            val owningProject = (dashboardState.value as? UiState.Success)?.data?.projectFor(item.projectId)
            val safeTitle = safeToastTitle(item, owningProject)
            repository.deleteWorkItem(item.id)
                .onSuccess {
                    if (_selectedFocusItemId.value == item.id) {
                        _selectedFocusItemId.value = null
                    }
                    emitMessage("Removed \"$safeTitle\"")
                }
                .onFailure { e -> emitMessage(e.message ?: "Could not delete work item") }
        }
    }

    private companion object {
        const val TAG = "TaskPulseVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}

/**
 * Always resolves a toast-safe display title using the public alias whenever the owning
 * project is protected, because snackbars float globally outside unlocked project views.
 */
internal fun safeToastTitle(item: WorkItem, owningProject: Project?): String =
    PublicAliasGenerator.displayTitle(
        item = item.toShared(),
        project = owningProject?.toShared(),
        unlockedProjectIds = emptySet()
    )


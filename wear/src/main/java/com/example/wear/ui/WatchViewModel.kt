package com.example.wear.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.shared.NlpParsedTask
import com.example.shared.ProjectItemSortOrder
import com.example.shared.SearchDueWindow
import com.example.shared.SearchStatusFilter
import com.example.shared.SharedMilestoneDetector
import com.example.shared.SharedRecurrenceEngine
import com.example.shared.SharedTaskSearchFilter
import com.example.shared.SharedWorkItem
import com.example.wear.data.WatchDashboardData
import com.example.wear.data.WatchFontSizePreset
import com.example.wear.data.WatchPreferencesStore
import com.example.wear.data.WatchSyncCoordinator
import com.example.wear.data.WatchThemeColorPreset
import com.example.wear.data.WatchUserPreferences
import com.example.wear.security.WatchProjectLockController
import com.example.wear.ui.components.WatchParticleKind
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

class WatchViewModel(application: Application) : AndroidViewModel(application) {

    private val coordinator = WatchSyncCoordinator.getInstance(application)
    private val preferencesStore = WatchPreferencesStore.getInstance(application)

    val dashboardData: StateFlow<WatchDashboardData> = coordinator.dashboardData
    val events: SharedFlow<String> = coordinator.events
    val isRefreshing: StateFlow<Boolean> = coordinator.isRefreshing
    val userPreferences: StateFlow<WatchUserPreferences> = preferencesStore.preferences
    val projectLockController = WatchProjectLockController()

    private val _particleEvents = MutableSharedFlow<WatchParticleKind>(extraBufferCapacity = 8)
    val particleEvents: SharedFlow<WatchParticleKind> = _particleEvents.asSharedFlow()

    private val _lastDeletedCardColor = MutableStateFlow<Long?>(null)
    val lastDeletedCardColor: StateFlow<Long?> = _lastDeletedCardColor.asStateFlow()

    private val _projectFilters = MutableStateFlow<Map<String, String>>(emptyMap())
    val projectFilters: StateFlow<Map<String, String>> = _projectFilters.asStateFlow()

    private val _projectSortOrders = MutableStateFlow<Map<String, ProjectItemSortOrder>>(emptyMap())
    val projectSortOrders: StateFlow<Map<String, ProjectItemSortOrder>> = _projectSortOrders.asStateFlow()

    val hideOverdueInToday: StateFlow<Boolean> = preferencesStore.preferences
        .map { it.hideOverdueInToday }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = preferencesStore.preferences.value.hideOverdueInToday
        )

    private val _searchFilter = MutableStateFlow(SharedTaskSearchFilter())
    val searchFilter: StateFlow<SharedTaskSearchFilter> = _searchFilter.asStateFlow()

    private val _pendingQuickAddDraft = MutableStateFlow<NlpParsedTask?>(null)
    val pendingQuickAddDraft: StateFlow<NlpParsedTask?> = _pendingQuickAddDraft.asStateFlow()

    private val _selectedFocusCandidateId = MutableStateFlow<String?>(null)
    val selectedFocusCandidateId: StateFlow<String?> = _selectedFocusCandidateId.asStateFlow()

    // NOTE: there is deliberately no app-wide 1 Hz ticker here. A ticker that emitted a `Long`
    // into the composition invalidated the whole Wear UI once per second. Timing is now read
    // at the leaf via `rememberNow()` (see ComposeClock.kt), so only countdown text recomposes.

    fun setProjectFilter(projectId: String, filterName: String) {
        _projectFilters.value = _projectFilters.value + (projectId to filterName)
        val valid = ProjectItemSortOrder.optionsForFilter(filterName)
        val current = _projectSortOrders.value[projectId]
        if (current == null || current !in valid) {
            _projectSortOrders.value = _projectSortOrders.value +
                (projectId to ProjectItemSortOrder.defaultForFilter(filterName))
        }
    }

    fun setProjectSortOrder(projectId: String, sortOrder: ProjectItemSortOrder) {
        _projectSortOrders.value = _projectSortOrders.value + (projectId to sortOrder)
    }

    fun setHideOverdueInToday(hide: Boolean) {
        coordinator.updateOverdueSettings(hideOverdueInToday = hide)
    }

    fun updateSearchQuery(query: String) {
        _searchFilter.value = _searchFilter.value.copy(query = query)
    }

    fun setSearchFilter(filter: SharedTaskSearchFilter) {
        _searchFilter.value = filter
    }

    fun clearSearchFilters() {
        _searchFilter.value = _searchFilter.value.copy(
            status = SearchStatusFilter.ALL,
            priorities = emptySet(),
            projectIds = emptySet(),
            dueWindow = SearchDueWindow.ALL
        )
    }

    fun setPendingQuickAddDraft(draft: NlpParsedTask?) {
        _pendingQuickAddDraft.value = draft
    }

    fun selectFocusCandidate(itemId: String?) {
        _selectedFocusCandidateId.value = itemId
    }

    fun setFontSizePreset(preset: WatchFontSizePreset) = preferencesStore.setFontSizePreset(preset)
    fun setThemeColorPreset(preset: WatchThemeColorPreset) = preferencesStore.setThemeColorPreset(preset)
    fun setEdgeBlurEnabled(enabled: Boolean) = preferencesStore.setEdgeBlurEnabled(enabled)
    fun setMediaPlayerDetailView(enabled: Boolean) = preferencesStore.setMediaPlayerDetailView(enabled)
    fun setAuroraBackdropEnabled(enabled: Boolean) = preferencesStore.setAuroraBackdropEnabled(enabled)
    fun setAuroraColorCycleEnabled(enabled: Boolean) = preferencesStore.setAuroraColorCycleEnabled(enabled)
    fun setConfettiAndSparksEnabled(enabled: Boolean) = preferencesStore.setConfettiAndSparksEnabled(enabled)
    fun setGlowProgressRingsEnabled(enabled: Boolean) = preferencesStore.setGlowProgressRingsEnabled(enabled)
    fun setShimmerLoadingEnabled(enabled: Boolean) = preferencesStore.setShimmerLoadingEnabled(enabled)
    fun setCardTilt3dEnabled(enabled: Boolean) = preferencesStore.setCardTilt3dEnabled(enabled)
    fun setSpotlightBeamStyle(style: com.example.wear.data.WatchSpotlightBeamStyle) =
        preferencesStore.setSpotlightBeamStyle(style)

    fun setIridescentFoilEnabled(enabled: Boolean) =
        preferencesStore.setIridescentFoilEnabled(enabled)

    fun setTaskDeletionEffect(effect: com.example.shared.SharedTaskDeletionEffect) =
        preferencesStore.setTaskDeletionEffect(effect)

    fun setBreathingFocusOrbEnabled(enabled: Boolean) =
        preferencesStore.setBreathingFocusOrbEnabled(enabled)

    fun setKeepOverdueOnOriginalDate(enabled: Boolean) {
        val currentHideFocus = preferencesStore.preferences.value.hideOverdueInFocusSwitcher
        coordinator.updateOverdueSettings(
            keepOverdueOnOriginalDate = enabled,
            hideOverdueInFocusSwitcher = currentHideFocus
        )
    }

    fun setHideOverdueInFocusSwitcher(enabled: Boolean) {
        val currentKeepOriginal = preferencesStore.preferences.value.keepOverdueOnOriginalDate
        coordinator.updateOverdueSettings(
            keepOverdueOnOriginalDate = currentKeepOriginal,
            hideOverdueInFocusSwitcher = enabled
        )
    }

    fun requestSyncFromPhone() = coordinator.requestSyncFromPhone()
    fun refreshWorkspace() = coordinator.refreshWorkspace()
    fun requestPhoneAuthSignIn() = coordinator.requestPhoneAuthSignIn()

    fun startSession(item: SharedWorkItem) {
        _selectedFocusCandidateId.value = item.id
        coordinator.startSession(item)
    }
    fun pauseSession(item: SharedWorkItem) = coordinator.pauseSession(item)
    fun advancePhase(item: SharedWorkItem) {
        coordinator.advancePhase(item)
    }
    fun rewindPhase(item: SharedWorkItem) {
        coordinator.rewindPhase(item)
    }
    fun completeSession(item: SharedWorkItem) {
        if (_selectedFocusCandidateId.value == item.id) {
            _selectedFocusCandidateId.value = null
        }
        val nowMillis = System.currentTimeMillis()
        val itemsBefore = dashboardData.value.workItems
        val rolledOver = item.rolledOverOrCompletedAt(nowMillis).second
        if (SharedMilestoneDetector.detect(item, itemsBefore, rolledOver, nowMillis) != null) {
            _particleEvents.tryEmit(WatchParticleKind.CONFETTI)
        }
        coordinator.completeSession(item)
    }
    fun resetSession(item: SharedWorkItem) = coordinator.resetSession(item)
    fun continueToday(item: SharedWorkItem) = coordinator.continueToday(item)
    fun moveToTomorrow(item: SharedWorkItem) = coordinator.moveToTomorrow(item)
    fun reopenWorkItem(item: SharedWorkItem) = coordinator.reopenWorkItem(item)
    fun postponeWorkItem(item: SharedWorkItem) = coordinator.postponeWorkItem(item)
    fun duplicateWorkItem(item: SharedWorkItem) = coordinator.duplicateWorkItem(item)
    fun updateProgress(item: SharedWorkItem, percent: Long) {
        if (percent >= 100L) {
            val nowMillis = System.currentTimeMillis()
            val itemsBefore = dashboardData.value.workItems
            val rolledOver = item.rolledOverOrCompletedAt(nowMillis).second
            if (SharedMilestoneDetector.detect(item, itemsBefore, rolledOver, nowMillis) != null) {
                _particleEvents.tryEmit(WatchParticleKind.CONFETTI)
            }
        }
        coordinator.updateProgress(item, percent)
    }
    fun deleteWorkItem(item: SharedWorkItem, cardColorArgb: Long? = null) {
        if (_selectedFocusCandidateId.value == item.id) {
            _selectedFocusCandidateId.value = null
        }
        _lastDeletedCardColor.value = cardColorArgb
        _particleEvents.tryEmit(WatchParticleKind.DELETE_SPARKS)
        coordinator.deleteWorkItem(item)
    }

    fun saveProject(
        existingProjectId: String?,
        name: String,
        description: String,
        colorKey: String,
        iconKey: String,
        deadlineMillis: Long,
        autoDeleteOnComplete: Boolean = false,
        protectedProject: Boolean = false
    ) = coordinator.saveProject(
        existingProjectId = existingProjectId,
        name = name,
        description = description,
        colorKey = colorKey,
        iconKey = iconKey,
        deadlineMillis = deadlineMillis,
        autoDeleteOnComplete = autoDeleteOnComplete,
        protectedProject = protectedProject
    )

    fun setProjectArchived(projectId: String, archived: Boolean) {
        val project = dashboardData.value.projectFor(projectId) ?: return
        coordinator.setProjectArchived(project, archived)
    }

    fun deleteProject(projectId: String, childItems: List<SharedWorkItem>) {
        val project = dashboardData.value.projectFor(projectId) ?: return
        coordinator.deleteProject(project, childItems)
    }

    fun saveWorkItem(
        existingItem: SharedWorkItem?,
        projectId: String,
        title: String,
        notes: String,
        priorityKey: String,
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
        cardFinishOverride: String = existingItem?.cardFinishOverride ?: ""
    ) = coordinator.saveWorkItem(
        existingItem = existingItem,
        projectId = projectId,
        title = title,
        notes = notes,
        priorityKey = priorityKey,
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
        cardFinishOverride = cardFinishOverride
    )

    fun onAppResumed() = coordinator.onAppResumed()

    fun onSignedOut() = coordinator.onDirectSignOut()
}

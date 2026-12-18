package com.example.ui.screens

import android.os.Build
import androidx.activity.BackEventCompat
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.Unarchive
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.AddToHomeScreen
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Nfc
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfo
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.Project
import com.example.data.ProjectColor
import com.example.data.ProjectWithStats
import com.example.data.WorkItem
import com.example.data.WorkStatus
import com.example.data.toShared
import com.example.shared.ProjectItemSortOrder
import com.example.shared.SharedRecurrenceEngine
import com.example.shared.SharedWorkspaceFilter
import com.example.ui.DashboardData
import com.example.ui.TimeFormatting
import com.example.ui.components.DeadlineBadge
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GlowingProgressRing
import com.example.ui.components.LocalVisualEffectsConfig
import com.example.ui.components.PulsePullToRefreshBox
import com.example.ui.components.WorkItemExpressiveCard
import com.example.ui.components.bouncyPressScale
import com.example.ui.components.consumeSecondaryClickForContextMenu
import com.example.ui.components.rememberExpressiveHaptics
import com.example.ui.computeFocusAdaptiveMetrics
import com.example.ui.isFocusHeightMediumOrLarger
import com.example.ui.isFocusWidthExpandedOrLarger
import com.example.ui.theme.CardGroupPosition
import com.example.ui.theme.CondensedStatStyle
import com.example.ui.theme.LocalConnectedListCards
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.LocalPulseDensity
import com.example.ui.theme.LocalPulseFontScale
import com.example.ui.theme.cardShapeForGroup
import com.example.ui.theme.scaledBy
import kotlin.coroutines.cancellation.CancellationException

private enum class ProjectItemFilter(val label: String) {
    ALL("All"),
    ACTIVE("Active"),
    DONE("Done")
}

@Composable
fun ProjectsScreen(
    data: DashboardData,
    nowMillis: Long,
    onCreateProject: () -> Unit,
    onEditProject: (Project) -> Unit,
    onDeleteProject: (Project, List<WorkItem>) -> Unit,
    onAddWorkItemForProject: (String) -> Unit,
    onStartOrPauseItem: (WorkItem) -> Unit,
    onAdvancePhase: (WorkItem) -> Unit,
    onCompleteItem: (WorkItem) -> Unit,
    onReopenItem: (WorkItem) -> Unit,
    onInspectItem: (WorkItem) -> Unit,
    onEditItem: (WorkItem) -> Unit,
    onPostponeItem: (WorkItem) -> Unit,
    onDuplicateItem: (WorkItem) -> Unit,
    onDeleteItem: (WorkItem) -> Unit,
    onArchiveProject: (Project) -> Unit = {},
    onUnarchiveProject: (Project) -> Unit = {},
    onPinProjectToHomeScreen: ((Project) -> Unit)? = null,
    onWriteProjectNfcTag: ((Project) -> Unit)? = null,
    selectedProjectId: String? = null,
    onSelectProject: ((String?) -> Unit)? = null,
    isProjectDetailOpen: Boolean? = null,
    onSetProjectDetailOpen: ((Boolean) -> Unit)? = null,
    onOpenProjectDetail: ((String?, Boolean) -> Unit)? = null,
    viewingArchivedProjects: Boolean? = null,
    onSetViewingArchivedProjects: ((Boolean) -> Unit)? = null,
    projectItemFilters: Map<String, String> = emptyMap(),
    onSetProjectItemFilter: ((String, String) -> Unit)? = null,
    projectSortOrders: Map<String, ProjectItemSortOrder> = emptyMap(),
    onSetProjectSortOrder: ((String, ProjectItemSortOrder) -> Unit)? = null,
    onNavigateBackFromJump: (() -> Unit)? = null,
    isRefreshing: Boolean = false,
    onRefresh: (() -> Unit)? = null,
    onFabExpandedChange: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var localSelectedProjectId by rememberSaveable { mutableStateOf<String?>(null) }
    var localIsDetailOpenOnPhone by rememberSaveable { mutableStateOf(false) }
    var localViewingArchived by rememberSaveable { mutableStateOf(false) }
    var localFilters by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var localSortOrders by remember { mutableStateOf<Map<String, ProjectItemSortOrder>>(emptyMap()) }

    val activeSelectedId = if (onOpenProjectDetail != null || onSelectProject != null) selectedProjectId else localSelectedProjectId
    val activeDetailOpen = if (onOpenProjectDetail != null || onSetProjectDetailOpen != null) (isProjectDetailOpen ?: false) else localIsDetailOpenOnPhone
    val activeViewingArchived = if (onSetViewingArchivedProjects != null) (viewingArchivedProjects ?: false) else localViewingArchived
    val activeFilters = if (onSetProjectItemFilter != null) projectItemFilters else localFilters
    val activeSortOrders = if (onSetProjectSortOrder != null) projectSortOrders else localSortOrders

    val updateSelectedProject: (String?, Boolean) -> Unit = { id, open ->
        when {
            onOpenProjectDetail != null -> onOpenProjectDetail(id, open)
            onSelectProject != null -> {
                onSelectProject(id)
                onSetProjectDetailOpen?.invoke(open)
            }
            else -> {
                localSelectedProjectId = id
                localIsDetailOpenOnPhone = open
            }
        }
    }
    val updateViewingArchived: (Boolean) -> Unit = { archivedView ->
        if (onSetViewingArchivedProjects != null) {
            onSetViewingArchivedProjects(archivedView)
        } else {
            localViewingArchived = archivedView
            if (archivedView) {
                localIsDetailOpenOnPhone = false
                localSelectedProjectId = null
            }
        }
    }
    val updateProjectFilter: (String, ProjectItemFilter) -> Unit = { projectKey, nextFilter ->
        if (onSetProjectItemFilter != null) {
            onSetProjectItemFilter(projectKey, nextFilter.name)
        } else {
            localFilters = localFilters + (projectKey to nextFilter.name)
            val valid = ProjectItemSortOrder.optionsForFilter(nextFilter.name)
            val curSort = localSortOrders[projectKey]
            if (curSort == null || curSort !in valid) {
                localSortOrders = localSortOrders + (projectKey to ProjectItemSortOrder.defaultForFilter(nextFilter.name))
            }
        }
    }
    val updateProjectSort: (String, ProjectItemSortOrder) -> Unit = { projectKey, nextSort ->
        if (onSetProjectSortOrder != null) {
            onSetProjectSortOrder(projectKey, nextSort)
        } else {
            localSortOrders = localSortOrders + (projectKey to nextSort)
        }
    }

    val inboxItems = data.inboxItems
    val inboxDoneCount = inboxItems.count { it.statusEnum == WorkStatus.DONE }
    val inboxStats = ProjectWithStats(
        project = Project(
            id = SharedRecurrenceEngine.INBOX_ROUTE_ID,
            name = SharedRecurrenceEngine.INBOX_DISPLAY_NAME,
            description = "Quick captures and tasks not assigned to a project",
            colorKey = ProjectColor.SKY.name
        ),
        items = inboxItems,
        doneCount = inboxDoneCount,
        totalCount = inboxItems.size,
        totalProjectedMinutes = inboxItems.sumOf { it.totalPomodoroMinutes },
        totalElapsedSeconds = inboxItems.sumOf { it.elapsedSeconds },
        completionFraction = if (inboxItems.isEmpty()) 0f else inboxDoneCount.toFloat() / inboxItems.size
    )
    val allWorkspaces = listOf(inboxStats) + data.projectsWithStats + data.archivedProjectsWithStats

    val selectedStats = if (activeViewingArchived) {
        data.archivedProjectsWithStats.firstOrNull { it.project.id == activeSelectedId }
            ?: data.archivedProjectsWithStats.firstOrNull()
    } else {
        allWorkspaces.firstOrNull { it.project.id == activeSelectedId } ?: inboxStats
    }

    // Close detail pane automatically if the inspected project was removed
    LaunchedEffect(allWorkspaces, activeSelectedId) {
        if (activeSelectedId != null && allWorkspaces.none { it.project.id == activeSelectedId }) {
            updateSelectedProject(SharedRecurrenceEngine.INBOX_ROUTE_ID, false)
        }
    }

    val configuration = LocalConfiguration.current
    val adaptiveInfo = currentWindowAdaptiveInfo()
    val activeProjectsListState = rememberLazyListState()
    val archivedProjectsListState = rememberLazyListState()
    val currentProjectsListState = if (activeViewingArchived) archivedProjectsListState else activeProjectsListState

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isTwoPane = computeFocusAdaptiveMetrics(
            containerMaxWidthDp = maxWidth.value.toInt(),
            windowWidthAtLeastExpanded = adaptiveInfo.windowSizeClass.isFocusWidthExpandedOrLarger(),
            windowHeightAtLeastMedium = adaptiveInfo.windowSizeClass.isFocusHeightMediumOrLarger(),
            screenHeightDp = configuration.screenHeightDp,
            orientation = configuration.orientation,
            smallestScreenWidthDp = configuration.smallestScreenWidthDp
        ).isTabletSplit

        PulsePullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier.fillMaxSize()
        ) {
        val effects = LocalVisualEffectsConfig.current
        val darkTheme = LocalIsDarkTheme.current
        val colorScheme = MaterialTheme.colorScheme
        val paneBg = if (effects.auroraBackdrop) Color.Transparent else colorScheme.background
        val frostedBaseTint = remember(colorScheme.surfaceContainerLow, colorScheme.primaryContainer, darkTheme) {
            lerp(
                colorScheme.surfaceContainerLow,
                colorScheme.primaryContainer,
                if (darkTheme) 0.18f else 0.14f
            )
        }
        val frostedMaxAlpha = if (darkTheme) 0.80f else 0.86f
        val twoPaneBackProgress = remember { Animatable(0f) }
        val singlePaneBackProgress = remember { Animatable(0f) }
        var singlePaneBackEdge by remember { mutableIntStateOf(BackEventCompat.EDGE_LEFT) }

        if (isTwoPane) {
            PredictiveBackHandler(enabled = onNavigateBackFromJump != null || activeViewingArchived) { progressFlow ->
                try {
                    progressFlow.collect { event ->
                        twoPaneBackProgress.snapTo(event.progress.coerceIn(0f, 1f))
                    }
                    twoPaneBackProgress.snapTo(0f)
                    if (onNavigateBackFromJump != null) {
                        onNavigateBackFromJump()
                    } else {
                        updateViewingArchived(false)
                    }
                } catch (_: CancellationException) {
                    try {
                        twoPaneBackProgress.animateTo(0f, spring(stiffness = Spring.StiffnessMediumLow))
                    } finally {
                        twoPaneBackProgress.snapTo(0f)
                    }
                }
            }
            val tp = twoPaneBackProgress.value
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val s = 1f - 0.04f * tp
                        scaleX = s
                        scaleY = s
                    }
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Surface(
                    color = paneBg,
                    contentColor = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier
                        .weight(0.95f)
                        .fillMaxHeight()
                ) {
                    ProjectsListPane(
                        inboxStats = inboxStats,
                        projectsWithStats = data.projectsWithStats,
                        archivedProjectsWithStats = data.archivedProjectsWithStats,
                        viewingArchived = activeViewingArchived,
                        listState = currentProjectsListState,
                        selectedProjectId = selectedStats?.project?.id,
                        highlightSelection = true,
                        nowMillis = nowMillis,
                        onOpenArchivedList = { updateViewingArchived(true) },
                        onExitArchivedList = { updateViewingArchived(false) },
                        onSelectProject = { projectId ->
                            updateSelectedProject(projectId, true)
                        },
                        onEditProject = onEditProject,
                        onArchiveProject = onArchiveProject,
                        onUnarchiveProject = onUnarchiveProject,
                        onDeleteProject = onDeleteProject,
                        onAddWorkItemForProject = onAddWorkItemForProject,
                        onCreateProject = onCreateProject,
                        onFabExpandedChange = onFabExpandedChange
                    )
                }

                Surface(
                    color = paneBg,
                    contentColor = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier
                        .weight(1.25f)
                        .fillMaxHeight()
                ) {
                    ProjectDetailPane(
                        stats = selectedStats,
                        nowMillis = nowMillis,
                        canNavigateBack = onNavigateBackFromJump != null,
                        viewingArchived = activeViewingArchived,
                        filterForProject = { key ->
                            ProjectItemFilter.entries.firstOrNull { it.name == activeFilters[key] } ?: ProjectItemFilter.ALL
                        },
                        sortForProject = { key, filter ->
                            val valid = ProjectItemSortOrder.optionsForFilter(filter.name)
                            val saved = activeSortOrders[key]
                            if (saved != null && saved in valid) saved else ProjectItemSortOrder.defaultForFilter(filter.name)
                        },
                        onSetFilter = { key, next -> updateProjectFilter(key, next) },
                        onSetSortOrder = { key, next -> updateProjectSort(key, next) },
                        onBack = { onNavigateBackFromJump?.invoke() },
                        onEditProject = onEditProject,
                        onArchiveProject = onArchiveProject,
                        onUnarchiveProject = onUnarchiveProject,
                        onPinProjectToHomeScreen = onPinProjectToHomeScreen,
                        onWriteProjectNfcTag = onWriteProjectNfcTag,
                        onDeleteProject = onDeleteProject,
                        onAddWorkItem = onAddWorkItemForProject,
                        onStartOrPauseItem = onStartOrPauseItem,
                        onAdvancePhase = onAdvancePhase,
                        onCompleteItem = onCompleteItem,
                        onReopenItem = onReopenItem,
                        onInspectItem = onInspectItem,
                        onEditItem = onEditItem,
                        onPostponeItem = onPostponeItem,
                        onDuplicateItem = onDuplicateItem,
                        onDeleteItem = onDeleteItem,
                        onCreateProject = onCreateProject
                    )
                }
            }
        } else {
            val showingDetail = activeDetailOpen
            val detailSlide = remember { Animatable(if (showingDetail) 1f else 0f) }

            LaunchedEffect(showingDetail) {
                onFabExpandedChange(true)
                singlePaneBackProgress.snapTo(0f)
                if (showingDetail) {
                    detailSlide.animateTo(1f, tween(250))
                } else {
                    try {
                        detailSlide.animateTo(0f, tween(220))
                    } finally {
                        detailSlide.snapTo(0f)
                    }
                }
            }

            PredictiveBackHandler(enabled = showingDetail || activeViewingArchived || onNavigateBackFromJump != null) { progressFlow ->
                try {
                    progressFlow.collect { event ->
                        singlePaneBackEdge = event.swipeEdge
                        singlePaneBackProgress.snapTo(event.progress.coerceIn(0f, 1f))
                    }
                    val p = singlePaneBackProgress.value.coerceIn(0f, 1f)
                    if (onNavigateBackFromJump != null) {
                        singlePaneBackProgress.snapTo(0f)
                        onNavigateBackFromJump()
                    } else if (showingDetail) {
                        detailSlide.snapTo((1f - p).coerceIn(0f, 1f))
                        singlePaneBackProgress.snapTo(0f)
                        updateSelectedProject(activeSelectedId, false)
                    } else if (activeViewingArchived) {
                        singlePaneBackProgress.snapTo(0f)
                        updateViewingArchived(false)
                    } else {
                        singlePaneBackProgress.snapTo(0f)
                    }
                } catch (_: CancellationException) {
                    try {
                        singlePaneBackProgress.animateTo(0f, spring(stiffness = Spring.StiffnessMediumLow))
                    } finally {
                        singlePaneBackProgress.snapTo(0f)
                    }
                }
            }

            val sp = singlePaneBackProgress.value.coerceIn(0f, 1f)
            val slide = detailSlide.value.coerceIn(0f, 1f)
            val detailBackP = if (showingDetail && onNavigateBackFromJump == null) sp else 0f
            val archivedBackP = if (!showingDetail && activeViewingArchived && onNavigateBackFromJump == null) sp else 0f
            val jumpBackP = if (onNavigateBackFromJump != null) sp else 0f
            val isDetailAnimating = slide > 0.001f && slide < 0.999f
            val showDetailLayer = showingDetail || slide > 0.001f
            val showListUnderneath = !showingDetail || isDetailAnimating || detailBackP > 0.001f
            val edgeDir = if (singlePaneBackEdge == BackEventCompat.EDGE_LEFT) 1f else -1f

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        if (jumpBackP > 0.001f) {
                            val s = 1f - 0.06f * jumpBackP
                            scaleX = s
                            scaleY = s
                            translationX = edgeDir * size.width * 0.08f * jumpBackP
                            alpha = 1f
                            shape = RoundedCornerShape((28f * jumpBackP).dp)
                            clip = true
                        }
                    }
            ) {
                if (!showingDetail && activeViewingArchived && archivedBackP > 0.001f) {
                    val archivedPeekBlur = if (effects.auroraBackdrop && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        ((1f - archivedBackP) * 9f).coerceIn(0f, 9f).dp
                    } else {
                        0.dp
                    }
                    Surface(
                        color = paneBg,
                        contentColor = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier
                            .fillMaxSize()
                            .then(if (archivedPeekBlur > 0.25.dp) Modifier.blur(archivedPeekBlur) else Modifier)
                            .graphicsLayer {
                                val s = 0.94f + 0.06f * archivedBackP
                                scaleX = s
                                scaleY = s
                                translationX = -size.width * 0.04f * (1f - archivedBackP)
                            }
                    ) {
                        ProjectsListPane(
                            inboxStats = inboxStats,
                            projectsWithStats = data.projectsWithStats,
                            archivedProjectsWithStats = data.archivedProjectsWithStats,
                            viewingArchived = false,
                            listState = activeProjectsListState,
                            selectedProjectId = selectedStats?.project?.id,
                            highlightSelection = false,
                            nowMillis = nowMillis,
                            onOpenArchivedList = { updateViewingArchived(true) },
                            onExitArchivedList = { updateViewingArchived(false) },
                            onSelectProject = { projectId -> updateSelectedProject(projectId, true) },
                            onEditProject = onEditProject,
                            onArchiveProject = onArchiveProject,
                            onUnarchiveProject = onUnarchiveProject,
                            onDeleteProject = onDeleteProject,
                            onAddWorkItemForProject = onAddWorkItemForProject,
                            onCreateProject = onCreateProject,
                            onFabExpandedChange = onFabExpandedChange
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Color.Black.copy(
                                    alpha = (if (effects.auroraBackdrop) 0.16f else 0.24f) * (1f - archivedBackP)
                                )
                            )
                    )
                }

                if (showListUnderneath) {
                    val revealP = (1f - slide + detailBackP).coerceIn(0f, 1f)
                    val listIsForeground = !showDetailLayer && archivedBackP > 0.001f
                    val listFrostT = if (listIsForeground) {
                        (archivedBackP / 0.14f).coerceIn(0f, 1f)
                    } else if (!showDetailLayer && jumpBackP > 0.001f) {
                        (jumpBackP / 0.14f).coerceIn(0f, 1f)
                    } else {
                        0f
                    }
                    val listBg = when {
                        !effects.auroraBackdrop -> colorScheme.background
                        listFrostT > 0.001f -> frostedBaseTint.copy(alpha = frostedMaxAlpha * listFrostT)
                        else -> Color.Transparent
                    }
                    val listBorder = if (effects.auroraBackdrop && listIsForeground && listFrostT > 0.05f) {
                        BorderStroke(
                            1.dp,
                            colorScheme.onSurface.copy(alpha = (if (darkTheme) 0.16f else 0.10f) * listFrostT)
                        )
                    } else {
                        null
                    }
                    val isDraggingBack = detailBackP > 0.001f
                    val isForwardEnter = showingDetail && isDetailAnimating && !isDraggingBack
                    val listPeekBlur = if (showDetailLayer && isDraggingBack && effects.auroraBackdrop && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        ((1f - revealP) * 10f).coerceIn(0f, 10f).dp
                    } else {
                        0.dp
                    }
                    val listCorner = if (listIsForeground) (28f * archivedBackP).dp else 0.dp
                    Surface(
                        color = listBg,
                        contentColor = MaterialTheme.colorScheme.onBackground,
                        shape = RoundedCornerShape(listCorner),
                        border = listBorder,
                        shadowElevation = if (listIsForeground) 12.dp else 0.dp,
                        modifier = Modifier
                            .fillMaxSize()
                            .then(if (listPeekBlur > 0.25.dp) Modifier.blur(listPeekBlur) else Modifier)
                            .graphicsLayer {
                                if (showDetailLayer) {
                                    val s = 0.94f + 0.06f * revealP
                                    scaleX = s
                                    scaleY = s
                                    translationX = -size.width * 0.04f * (1f - revealP)
                                    if (isForwardEnter && effects.auroraBackdrop) {
                                        alpha = (1f - slide * 1.45f).coerceIn(0f, 1f)
                                    } else if (!showingDetail && isDetailAnimating && effects.auroraBackdrop) {
                                        alpha = (1f - slide).coerceIn(0f, 1f)
                                    }
                                } else if (listIsForeground) {
                                    val s = 1f - 0.07f * archivedBackP
                                    scaleX = s
                                    scaleY = s
                                    translationX = edgeDir * size.width * 0.14f * archivedBackP
                                    alpha = 1f
                                    shape = RoundedCornerShape(listCorner)
                                    clip = true
                                }
                            }
                    ) {
                        ProjectsListPane(
                            inboxStats = inboxStats,
                            projectsWithStats = data.projectsWithStats,
                            archivedProjectsWithStats = data.archivedProjectsWithStats,
                            viewingArchived = activeViewingArchived,
                            listState = currentProjectsListState,
                            selectedProjectId = selectedStats?.project?.id,
                            highlightSelection = false,
                            nowMillis = nowMillis,
                            onOpenArchivedList = { updateViewingArchived(true) },
                            onExitArchivedList = { updateViewingArchived(false) },
                            onSelectProject = { projectId ->
                                updateSelectedProject(projectId, true)
                            },
                            onEditProject = onEditProject,
                            onArchiveProject = onArchiveProject,
                            onUnarchiveProject = onUnarchiveProject,
                            onDeleteProject = onDeleteProject,
                            onAddWorkItemForProject = onAddWorkItemForProject,
                            onCreateProject = onCreateProject,
                            onFabExpandedChange = onFabExpandedChange
                        )
                    }
                    if (showDetailLayer && (!effects.auroraBackdrop || isDraggingBack)) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Color.Black.copy(
                                        alpha = (if (effects.auroraBackdrop) 0.16f else 0.28f) * (1f - revealP)
                                    )
                                )
                        )
                    }
                }

                if (showDetailLayer) {
                    val isDraggingBack = detailBackP > 0.001f
                    val isExitingDetail = !showingDetail && isDetailAnimating
                    val detailFrostT = when {
                        isDraggingBack -> (detailBackP / 0.14f).coerceIn(0f, 1f)
                        jumpBackP > 0.001f -> (jumpBackP / 0.14f).coerceIn(0f, 1f)
                        isExitingDetail -> (slide * (1f - slide) * 4f).coerceIn(0f, 1f) * 0.55f
                        else -> 0f
                    }
                    val detailBg = when {
                        !effects.auroraBackdrop -> colorScheme.background
                        detailFrostT > 0.001f -> frostedBaseTint.copy(alpha = frostedMaxAlpha * detailFrostT)
                        else -> Color.Transparent
                    }
                    val detailBorder = if (effects.auroraBackdrop && (isDraggingBack || (isExitingDetail && detailFrostT > 0.08f))) {
                        BorderStroke(
                            1.dp,
                            colorScheme.onSurface.copy(alpha = (if (darkTheme) 0.16f else 0.10f) * detailFrostT)
                        )
                    } else {
                        null
                    }
                    val detailCorner = if (isDraggingBack) (28f * detailBackP).dp else 0.dp
                    Surface(
                        color = detailBg,
                        contentColor = MaterialTheme.colorScheme.onBackground,
                        shape = RoundedCornerShape(detailCorner),
                        border = detailBorder,
                        shadowElevation = if (isDraggingBack || (!effects.auroraBackdrop && isDetailAnimating)) 14.dp else 0.dp,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                val baseTx = size.width * (1f - slide)
                                val dragTx = if (isDraggingBack) {
                                    edgeDir * size.width * 0.14f * detailBackP
                                } else {
                                    0f
                                }
                                val s = if (isDraggingBack) 1f - 0.07f * detailBackP else 1f
                                scaleX = s
                                scaleY = s
                                translationX = baseTx + dragTx
                                alpha = 1f
                                shape = RoundedCornerShape(detailCorner)
                                clip = isDraggingBack || isDetailAnimating
                            }
                    ) {
                        ProjectDetailPane(
                            stats = selectedStats,
                            nowMillis = nowMillis,
                            canNavigateBack = true,
                            viewingArchived = activeViewingArchived,
                            filterForProject = { key ->
                                ProjectItemFilter.entries.firstOrNull { it.name == activeFilters[key] } ?: ProjectItemFilter.ALL
                            },
                            sortForProject = { key, filter ->
                                val valid = ProjectItemSortOrder.optionsForFilter(filter.name)
                                val saved = activeSortOrders[key]
                                if (saved != null && saved in valid) saved else ProjectItemSortOrder.defaultForFilter(filter.name)
                            },
                            onSetFilter = { key, next -> updateProjectFilter(key, next) },
                            onSetSortOrder = { key, next -> updateProjectSort(key, next) },
                            onBack = {
                                if (onNavigateBackFromJump != null) {
                                    onNavigateBackFromJump()
                                } else {
                                    updateSelectedProject(activeSelectedId, false)
                                }
                            },
                            onEditProject = onEditProject,
                            onArchiveProject = onArchiveProject,
                            onUnarchiveProject = onUnarchiveProject,
                            onPinProjectToHomeScreen = onPinProjectToHomeScreen,
                            onWriteProjectNfcTag = onWriteProjectNfcTag,
                            onDeleteProject = onDeleteProject,
                            onAddWorkItem = onAddWorkItemForProject,
                            onStartOrPauseItem = onStartOrPauseItem,
                            onAdvancePhase = onAdvancePhase,
                            onCompleteItem = onCompleteItem,
                            onReopenItem = onReopenItem,
                            onInspectItem = onInspectItem,
                            onEditItem = onEditItem,
                            onPostponeItem = onPostponeItem,
                            onDuplicateItem = onDuplicateItem,
                            onDeleteItem = onDeleteItem,
                            onCreateProject = onCreateProject,
                            onFabExpandedChange = onFabExpandedChange
                        )
                    }
                }
            }
        }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ProjectsListPane(
    inboxStats: ProjectWithStats,
    projectsWithStats: List<ProjectWithStats>,
    archivedProjectsWithStats: List<ProjectWithStats>,
    viewingArchived: Boolean,
    listState: LazyListState,
    selectedProjectId: String?,
    highlightSelection: Boolean,
    nowMillis: Long,
    onOpenArchivedList: () -> Unit,
    onExitArchivedList: () -> Unit,
    onSelectProject: (String) -> Unit,
    onEditProject: (Project) -> Unit,
    onArchiveProject: (Project) -> Unit,
    onUnarchiveProject: (Project) -> Unit,
    onDeleteProject: (Project, List<WorkItem>) -> Unit,
    onAddWorkItemForProject: (String) -> Unit,
    onCreateProject: () -> Unit,
    onFabExpandedChange: (Boolean) -> Unit
) {
    val haptics = rememberExpressiveHaptics()
    val density = LocalPulseDensity.current
    val darkTheme = LocalIsDarkTheme.current
    val connectedCards = LocalConnectedListCards.current
    val itemSpacing = if (connectedCards) 2.dp else density.listSpacing
    val sectionGapExtra = if (connectedCards) (density.listSpacing - 2.dp).coerceAtLeast(0.dp) else 0.dp
    var pendingDeleteStats by remember { mutableStateOf<ProjectWithStats?>(null) }

    val isAtTop by remember(listState) {
        derivedStateOf {
            listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset < 120
        }
    }
    LaunchedEffect(isAtTop, viewingArchived) {
        onFabExpandedChange(isAtTop)
    }

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .testTag("projects_list"),
        contentPadding = PaddingValues(
            start = density.screenHorizontalPadding,
            end = density.screenHorizontalPadding,
            top = density.screenTopPadding,
            bottom = 132.dp
        ),
        verticalArrangement = Arrangement.spacedBy(itemSpacing)
    ) {
        if (viewingArchived) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = sectionGapExtra),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(
                        onClick = {
                            haptics.select()
                            onExitArchivedList()
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("archived_list_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back to active projects"
                        )
                    }
                    Column {
                        Text("Archived", style = MaterialTheme.typography.headlineMedium)
                        Text(
                            text = if (archivedProjectsWithStats.size == 1) {
                                "1 archived project"
                            } else {
                                "${archivedProjectsWithStats.size} archived projects"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (archivedProjectsWithStats.isEmpty()) {
                item {
                    EmptyStateCard(
                        title = "No archived projects",
                        subtitle = "Archived projects appear here.",
                        actionLabel = "Back to projects",
                        onAction = onExitArchivedList
                    )
                }
            } else {
                itemsIndexed(archivedProjectsWithStats, key = { _, it -> it.project.id }) { idx, stats ->
                    WorkspaceSummaryCard(
                        stats = stats,
                        isInbox = false,
                        isSelected = highlightSelection && stats.project.id == selectedProjectId,
                        darkTheme = darkTheme,
                        nowMillis = nowMillis,
                        onSelect = { onSelectProject(stats.project.id) },
                        onAddWorkItem = {},
                        onEditProject = {},
                        onArchiveProject = {},
                        onUnarchiveProject = { onUnarchiveProject(stats.project) },
                        onRequestDeleteProject = { pendingDeleteStats = stats },
                        cardPosition = CardGroupPosition.forIndex(idx, archivedProjectsWithStats.size)
                    )
                }
            }
        } else {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = sectionGapExtra),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val totalOpenTasks = remember(inboxStats, projectsWithStats) {
                        (inboxStats.totalCount - inboxStats.doneCount).coerceAtLeast(0) +
                            projectsWithStats.sumOf { (it.totalCount - it.doneCount).coerceAtLeast(0) }
                    }
                    val summaryHeadline = when {
                        projectsWithStats.isEmpty() && totalOpenTasks == 0 -> "No projects yet"
                        totalOpenTasks == 0 -> "All caught up"
                        totalOpenTasks == 1 -> "1 open task"
                        else -> "$totalOpenTasks open tasks"
                    }
                    val summarySubtitle = if (projectsWithStats.size == 1) {
                        "1 active project"
                    } else {
                        "${projectsWithStats.size} active projects"
                    }
                    Column {
                        Text(
                            text = summaryHeadline,
                            style = MaterialTheme.typography.titleLarge,
                            modifier = Modifier.testTag("projects_summary_headline")
                        )
                        Text(
                            text = summarySubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    val newProjInteraction = remember { MutableInteractionSource() }
                    FilledTonalButton(
                        onClick = {
                            haptics.select()
                            onCreateProject()
                        },
                        shapes = ButtonDefaults.shapes(),
                        interactionSource = newProjInteraction,
                        modifier = Modifier
                            .height(48.dp)
                            .bouncyPressScale(newProjInteraction)
                            .testTag("new_project_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Project")
                    }
                }
            }

            // WhatsApp-style "Archived" entry row above Inbox & active projects
            item(key = "__archived_entry__") {
                ArchivedEntryRow(
                    archivedCount = archivedProjectsWithStats.size,
                    onClick = {
                        haptics.select()
                        onOpenArchivedList()
                    },
                    modifier = Modifier.padding(bottom = sectionGapExtra)
                )
            }

            item(key = SharedRecurrenceEngine.INBOX_ROUTE_ID) {
                WorkspaceSummaryCard(
                    stats = inboxStats,
                    isInbox = true,
                    isSelected = highlightSelection && inboxStats.project.id == selectedProjectId,
                    darkTheme = darkTheme,
                    nowMillis = nowMillis,
                    onSelect = { onSelectProject(inboxStats.project.id) },
                    onAddWorkItem = { onAddWorkItemForProject(SharedRecurrenceEngine.INBOX_PROJECT_ID) },
                    onEditProject = {},
                    onArchiveProject = {},
                    onUnarchiveProject = {},
                    onRequestDeleteProject = {},
                    modifier = Modifier.padding(bottom = sectionGapExtra)
                )
            }

            if (projectsWithStats.isEmpty()) {
                item {
                    EmptyStateCard(
                        title = "No projects yet",
                        subtitle = "Group tasks by project and track deadlines.",
                        actionLabel = "New project",
                        onAction = onCreateProject
                    )
                }
            } else {
                itemsIndexed(projectsWithStats, key = { _, it -> it.project.id }) { idx, stats ->
                    WorkspaceSummaryCard(
                        stats = stats,
                        isInbox = false,
                        isSelected = highlightSelection && stats.project.id == selectedProjectId,
                        darkTheme = darkTheme,
                        nowMillis = nowMillis,
                        onSelect = { onSelectProject(stats.project.id) },
                        onAddWorkItem = { onAddWorkItemForProject(stats.project.id) },
                        onEditProject = { onEditProject(stats.project) },
                        onArchiveProject = { onArchiveProject(stats.project) },
                        onUnarchiveProject = {},
                        onRequestDeleteProject = { pendingDeleteStats = stats },
                        cardPosition = CardGroupPosition.forIndex(idx, projectsWithStats.size)
                    )
                }
            }
        }
    }

    pendingDeleteStats?.let { statsToDelete ->
        DeleteProjectExpressiveDialog(
            stats = statsToDelete,
            onDismiss = { pendingDeleteStats = null },
            onConfirmDelete = {
                pendingDeleteStats = null
                onDeleteProject(statsToDelete.project, statsToDelete.items)
            }
        )
    }
}

@Composable
private fun ArchivedEntryRow(
    archivedCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onClick)
            .testTag("archived_projects_entry")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Archive,
                    contentDescription = "Archived projects",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp)
                )
                Text(
                    text = "Archived",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (archivedCount > 0) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                    ) {
                        Text(
                            text = archivedCount.toString(),
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                        )
                    }
                }
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ProjectDetailPane(
    stats: ProjectWithStats?,
    nowMillis: Long,
    canNavigateBack: Boolean,
    viewingArchived: Boolean,
    filterForProject: (String) -> ProjectItemFilter,
    sortForProject: (String, ProjectItemFilter) -> ProjectItemSortOrder,
    onSetFilter: (String, ProjectItemFilter) -> Unit,
    onSetSortOrder: (String, ProjectItemSortOrder) -> Unit,
    onBack: () -> Unit,
    onEditProject: (Project) -> Unit,
    onArchiveProject: (Project) -> Unit,
    onUnarchiveProject: (Project) -> Unit,
    onPinProjectToHomeScreen: ((Project) -> Unit)? = null,
    onWriteProjectNfcTag: ((Project) -> Unit)? = null,
    onDeleteProject: (Project, List<WorkItem>) -> Unit,
    onAddWorkItem: (String) -> Unit,
    onStartOrPauseItem: (WorkItem) -> Unit,
    onAdvancePhase: (WorkItem) -> Unit,
    onCompleteItem: (WorkItem) -> Unit,
    onReopenItem: (WorkItem) -> Unit,
    onInspectItem: (WorkItem) -> Unit,
    onEditItem: (WorkItem) -> Unit,
    onPostponeItem: (WorkItem) -> Unit,
    onDuplicateItem: (WorkItem) -> Unit,
    onDeleteItem: (WorkItem) -> Unit,
    onCreateProject: () -> Unit,
    onFabExpandedChange: ((Boolean) -> Unit)? = null
) {
    val haptics = rememberExpressiveHaptics()
    val density = LocalPulseDensity.current
    val darkTheme = LocalIsDarkTheme.current

    if (stats == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            if (viewingArchived) {
                EmptyStateCard(
                    title = "No project selected",
                    subtitle = "Choose an archived project to view or restore it."
                )
            } else {
                EmptyStateCard(
                    title = "Select a project",
                    subtitle = "Tasks and deadlines appear here.",
                    actionLabel = "New project",
                    onAction = onCreateProject
                )
            }
        }
        return
    }

    val project = stats.project
    val isInbox = project.id == SharedRecurrenceEngine.INBOX_ROUTE_ID
    val isReadOnly = project.archived
    val isProjectCompleted = !isInbox && !isReadOnly && stats.totalCount > 0 && stats.doneCount == stats.totalCount
    val targetProjectIdForNewItem = if (isInbox) SharedRecurrenceEngine.INBOX_PROJECT_ID else project.id
    val accentVibrant = project.accent.vibrantColor(darkTheme)
    val accentOnVibrant = project.accent.onVibrantColor(darkTheme)
    val filter = filterForProject(project.id)
    val sortOrder = sortForProject(project.id, filter)
    var showSortMenu by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    val detailListState = rememberLazyListState()
    if (onFabExpandedChange != null) {
        val isAtTop by remember {
            derivedStateOf {
                detailListState.firstVisibleItemIndex == 0 && detailListState.firstVisibleItemScrollOffset < 120
            }
        }
        LaunchedEffect(isAtTop) {
            onFabExpandedChange(isAtTop)
        }
    }

    val itemsById = remember(stats.items) { stats.items.associateBy { it.id } }
    val filteredItems = remember(stats.items, filter, sortOrder) {
        val filtered = stats.items.filter { item ->
            when (filter) {
                ProjectItemFilter.ALL -> true
                ProjectItemFilter.ACTIVE -> item.statusEnum != WorkStatus.DONE
                ProjectItemFilter.DONE -> item.statusEnum == WorkStatus.DONE
            }
        }
        SharedWorkspaceFilter.sortWorkItems(
            items = filtered.map { it.toShared() },
            sortOrder = sortOrder
        ).mapNotNull { itemsById[it.id] }
    }

    val connectedCards = LocalConnectedListCards.current
    val itemSpacing = if (connectedCards) 2.dp else density.listSpacing
    val sectionGapExtra = if (connectedCards) (density.listSpacing - 2.dp).coerceAtLeast(0.dp) else 0.dp

    LazyColumn(
        state = detailListState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = density.screenHorizontalPadding,
            end = density.screenHorizontalPadding,
            top = density.screenTopPadding,
            bottom = 132.dp
        ),
        verticalArrangement = Arrangement.spacedBy(itemSpacing)
    ) {
        item {
            Card(
                shape = cardShapeForGroup(
                    position = CardGroupPosition.SINGLE,
                    connected = connectedCards,
                    standardCornerRadius = density.cardCornerRadius
                ),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = sectionGapExtra)
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (canNavigateBack) {
                            IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back to projects")
                            }
                        }
                        Surface(
                            shape = CircleShape,
                            color = accentVibrant,
                            contentColor = accentOnVibrant,
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (isInbox) Icons.Rounded.Inbox else project.icon.vector,
                                    contentDescription = null
                                )
                            }
                        }
                        Text(
                            text = project.name,
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    if (isReadOnly) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                        ) {
                            Text(
                                text = "Archived • Read-only",
                                style = MaterialTheme.typography.labelMedium,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    if (project.description.isNotBlank()) {
                        Text(
                            text = project.description,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    if (!isInbox) {
                        FlowRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("project_detail_actions_row"),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (!isReadOnly) {
                                val editInteraction = remember { MutableInteractionSource() }
                                FilledTonalButton(
                                    onClick = {
                                        haptics.select()
                                        onEditProject(project)
                                    },
                                    shapes = ButtonDefaults.shapes(),
                                    interactionSource = editInteraction,
                                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .bouncyPressScale(editInteraction)
                                        .testTag("detail_edit_project_button")
                                ) {
                                    Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Edit", style = MaterialTheme.typography.labelLarge)
                                }

                                val archiveInteraction = remember { MutableInteractionSource() }
                                FilledTonalButton(
                                    onClick = {
                                        haptics.confirm()
                                        onArchiveProject(project)
                                    },
                                    shapes = ButtonDefaults.shapes(),
                                    interactionSource = archiveInteraction,
                                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .bouncyPressScale(archiveInteraction)
                                        .testTag("detail_archive_project_icon")
                                ) {
                                    Icon(Icons.Outlined.Archive, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Archive", style = MaterialTheme.typography.labelLarge)
                                }

                                if (onPinProjectToHomeScreen != null) {
                                    FilledTonalButton(
                                        onClick = {
                                            haptics.select()
                                            onPinProjectToHomeScreen(project)
                                        },
                                        shapes = ButtonDefaults.shapes(),
                                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                                        modifier = Modifier
                                            .height(48.dp)
                                            .testTag("detail_pin_project_button")
                                    ) {
                                        Icon(
                                            androidx.compose.material.icons.Icons.Rounded.AddToHomeScreen,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text("Add to home", style = MaterialTheme.typography.labelLarge)
                                    }
                                }

                                if (onWriteProjectNfcTag != null) {
                                    FilledTonalButton(
                                        onClick = {
                                            haptics.select()
                                            onWriteProjectNfcTag(project)
                                        },
                                        shapes = ButtonDefaults.shapes(),
                                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                                        modifier = Modifier
                                            .height(48.dp)
                                            .testTag("detail_write_project_nfc_button")
                                    ) {
                                        Icon(
                                            androidx.compose.material.icons.Icons.Rounded.Nfc,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text("Write NFC", style = MaterialTheme.typography.labelLarge)
                                    }
                                }
                            } else {
                                val unarchiveInteraction = remember { MutableInteractionSource() }
                                FilledTonalButton(
                                    onClick = {
                                        haptics.confirm()
                                        onUnarchiveProject(project)
                                    },
                                    shapes = ButtonDefaults.shapes(),
                                    interactionSource = unarchiveInteraction,
                                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .bouncyPressScale(unarchiveInteraction)
                                        .testTag("detail_unarchive_project_icon")
                                ) {
                                    Icon(Icons.Outlined.Unarchive, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Unarchive", style = MaterialTheme.typography.labelLarge)
                                }
                            }

                            val deleteInteraction = remember { MutableInteractionSource() }
                            FilledTonalButton(
                                onClick = {
                                    haptics.reject()
                                    confirmDelete = true
                                },
                                shapes = ButtonDefaults.shapes(),
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = MaterialTheme.colorScheme.errorContainer,
                                    contentColor = MaterialTheme.colorScheme.onErrorContainer
                                ),
                                interactionSource = deleteInteraction,
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .bouncyPressScale(deleteInteraction)
                                    .testTag("detail_delete_project_button")
                            ) {
                                Icon(Icons.Rounded.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Delete", style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }

                    val useGlowRings = LocalVisualEffectsConfig.current.glowProgressRings
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${stats.doneCount} of ${stats.totalCount} work items done",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        if (useGlowRings) {
                            Box(contentAlignment = Alignment.Center) {
                                GlowingProgressRing(
                                    progress = stats.completionFraction,
                                    color = accentVibrant,
                                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                    strokeWidth = 5.5.dp,
                                    modifier = Modifier.size(54.dp)
                                )
                                Text(
                                    text = "${(stats.completionFraction * 100).toInt()}%",
                                    style = CondensedStatStyle.scaledBy(LocalPulseFontScale.current).copy(fontSize = 14.sp),
                                    color = accentVibrant
                                )
                            }
                        } else {
                            Text(
                                text = "${(stats.completionFraction * 100).toInt()}%",
                                style = CondensedStatStyle.scaledBy(LocalPulseFontScale.current),
                                color = accentVibrant
                            )
                        }
                    }

                    if (!useGlowRings) {
                        LinearWavyProgressIndicator(
                            progress = { stats.completionFraction },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(12.dp),
                            color = accentVibrant,
                            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                            amplitude = { 0f }
                        )
                    }

                    if (!isReadOnly || project.deadlineMillis > 0L) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (!isReadOnly) {
                                val addInteraction = remember { MutableInteractionSource() }
                                Button(
                                    onClick = {
                                        haptics.select()
                                        onAddWorkItem(targetProjectIdForNewItem)
                                    },
                                    shapes = ButtonDefaults.shapes(),
                                    interactionSource = addInteraction,
                                    modifier = Modifier
                                        .height(48.dp)
                                        .bouncyPressScale(addInteraction)
                                        .testTag("add_item_in_project_button")
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text("Add Work Item")
                                }
                            } else {
                                Spacer(Modifier.width(1.dp))
                            }

                            if (project.deadlineMillis > 0L) {
                                Spacer(Modifier.width(10.dp))
                                Box(modifier = Modifier.testTag("project_detail_deadline_badge")) {
                                    DeadlineBadge(
                                        deadlineMillis = project.deadlineMillis,
                                        nowMillis = nowMillis,
                                        isDone = stats.totalCount > 0 && stats.doneCount == stats.totalCount
                                    )
                                }
                            }
                        }
                    }

                    if (isProjectCompleted) {
                        FilledTonalButton(
                            onClick = {
                                haptics.confirm()
                                onArchiveProject(project)
                            },
                            shapes = ButtonDefaults.shapes(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("detail_archive_completed_project_button")
                        ) {
                            Icon(Icons.Outlined.Archive, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Archive Completed Project")
                        }
                    }
                }
            }
        }

        item {
            Column(
                modifier = Modifier.padding(bottom = sectionGapExtra),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.weight(1f)) {
                        ProjectItemFilter.entries.forEachIndexed { idx, option ->
                            SegmentedButton(
                                selected = filter == option,
                                onClick = {
                                    haptics.select()
                                    onSetFilter(project.id, option)
                                },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                shape = SegmentedButtonDefaults.itemShape(
                                    index = idx,
                                    count = ProjectItemFilter.entries.size
                                ),
                                modifier = Modifier.testTag("project_filter_${option.name.lowercase()}")
                            ) {
                                Text(
                                    text = option.label,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    Box {
                        IconButton(
                            onClick = {
                                haptics.select()
                                showSortMenu = true
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("project_sort_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Sort,
                                contentDescription = "Sort work items (${sortOrder.label})",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        DropdownMenu(
                            expanded = showSortMenu,
                            onDismissRequest = { showSortMenu = false }
                        ) {
                            ProjectItemSortOrder.optionsForFilter(filter.name).forEach { option ->
                                val selected = sortOrder == option
                                DropdownMenuItem(
                                    text = { Text(option.label) },
                                    trailingIcon = if (selected) {
                                        { Icon(Icons.Rounded.Check, contentDescription = "Selected") }
                                    } else {
                                        null
                                    },
                                    onClick = {
                                        showSortMenu = false
                                        haptics.select()
                                        onSetSortOrder(project.id, option)
                                    },
                                    modifier = Modifier.testTag("project_sort_option_${option.name.lowercase()}")
                                )
                            }
                        }
                    }
                }

                Text(
                    text = "Sorted by ${sortOrder.label}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }
        }

        if (filteredItems.isEmpty()) {
            item {
                if (isReadOnly) {
                    EmptyStateCard(
                        title = "No work items matching filter",
                        subtitle = "This archived project is read-only."
                    )
                } else {
                    EmptyStateCard(
                        title = if (isInbox) "Inbox is clear" else "No work items here yet",
                        subtitle = if (isInbox) {
                            "Quickly capture tasks without a project or add an Inbox work item below."
                        } else {
                            "Schedule a work item under ${project.name} with Pomodoro focus periods and a deadline."
                        },
                        actionLabel = "Add Work Item",
                        onAction = { onAddWorkItem(targetProjectIdForNewItem) }
                    )
                }
            }
        } else {
            itemsIndexed(filteredItems, key = { _, it -> it.id }) { idx, item ->
                WorkItemExpressiveCard(
                    item = item,
                    project = if (isInbox) null else project,
                    nowMillis = nowMillis,
                    onStartOrPause = { if (!isReadOnly) onStartOrPauseItem(item) },
                    onToggleComplete = {
                        if (!isReadOnly) {
                            if (item.statusEnum == WorkStatus.DONE) onReopenItem(item)
                            else onCompleteItem(item)
                        }
                    },
                    onClick = { onInspectItem(item) },
                    onEdit = if (isReadOnly) null else ({ onEditItem(item) }),
                    onAdvancePhase = if (isReadOnly) null else ({ onAdvancePhase(item) }),
                    onPostpone = if (isReadOnly) null else ({ onPostponeItem(item) }),
                    onDuplicate = if (isReadOnly) null else ({ onDuplicateItem(item) }),
                    onDelete = if (isReadOnly) null else ({ onDeleteItem(item) }),
                    readOnly = isReadOnly,
                    cardPosition = CardGroupPosition.forIndex(idx, filteredItems.size)
                )
            }
        }
    }

    if (!isInbox && confirmDelete) {
        DeleteProjectExpressiveDialog(
            stats = stats,
            onDismiss = { confirmDelete = false },
            onConfirmDelete = {
                confirmDelete = false
                onDeleteProject(project, stats.items)
            }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun WorkspaceSummaryCard(
    stats: ProjectWithStats,
    isInbox: Boolean,
    isSelected: Boolean,
    darkTheme: Boolean,
    nowMillis: Long,
    onSelect: () -> Unit,
    onAddWorkItem: () -> Unit,
    onEditProject: () -> Unit,
    onArchiveProject: () -> Unit,
    onUnarchiveProject: () -> Unit,
    onRequestDeleteProject: () -> Unit,
    cardPosition: CardGroupPosition = CardGroupPosition.SINGLE,
    modifier: Modifier = Modifier
) {
    val density = LocalPulseDensity.current
    val connectedCards = LocalConnectedListCards.current
    val cardShape = cardShapeForGroup(
        position = cardPosition,
        connected = connectedCards,
        standardCornerRadius = density.cardCornerRadius
    )
    val haptics = rememberExpressiveHaptics()
    val project = stats.project
    val isArchived = project.archived
    val isCompletedProject = !isInbox && !isArchived && stats.totalCount > 0 && stats.doneCount == stats.totalCount
    val accentVibrant = project.accent.vibrantColor(darkTheme)
    val accentOnVibrant = project.accent.onVibrantColor(darkTheme)
    var showProjectMenu by remember { mutableStateOf(false) }

    Card(
        shape = cardShape,
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) {
                MaterialTheme.colorScheme.surfaceContainerHighest
            } else {
                MaterialTheme.colorScheme.surfaceContainer
            }
        ),
        modifier = modifier
            .fillMaxWidth()
            .clip(cardShape)
            .consumeSecondaryClickForContextMenu {
                haptics.thud()
                showProjectMenu = true
            }
            .combinedClickable(
                onClick = {
                    haptics.select()
                    onSelect()
                },
                onLongClick = {
                    haptics.thud()
                    showProjectMenu = true
                }
            )
            .testTag(if (isInbox) "project_card_inbox" else "project_card_${project.id}")
    ) {
        Column(
            modifier = Modifier.padding(density.cardPadding),
            verticalArrangement = Arrangement.spacedBy(density.cardVerticalSpacing)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = accentVibrant,
                        contentColor = accentOnVibrant,
                        modifier = Modifier.size(44.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isInbox) Icons.Rounded.Inbox else project.icon.vector,
                                contentDescription = null
                            )
                        }
                    }
                    Column {
                        Text(
                            text = project.name,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${stats.doneCount}/${stats.totalCount} items • ${TimeFormatting.formatMinutesCompact(stats.totalProjectedMinutes)} est.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                val useGlowRings = LocalVisualEffectsConfig.current.glowProgressRings
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    if (useGlowRings) {
                        Box(contentAlignment = Alignment.Center) {
                            GlowingProgressRing(
                                progress = stats.completionFraction,
                                color = accentVibrant,
                                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                strokeWidth = 4.5.dp,
                                modifier = Modifier.size(44.dp)
                            )
                            Text(
                                text = "${(stats.completionFraction * 100).toInt()}%",
                                style = CondensedStatStyle.scaledBy(LocalPulseFontScale.current).copy(fontSize = 12.sp),
                                color = accentVibrant
                            )
                        }
                    } else {
                        Text(
                            text = "${(stats.completionFraction * 100).toInt()}%",
                            style = CondensedStatStyle.scaledBy(LocalPulseFontScale.current),
                            color = accentVibrant
                        )
                    }

                    Box {
                        IconButton(
                            onClick = {
                                haptics.select()
                                showProjectMenu = true
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag(if (isInbox) "project_menu_inbox" else "project_menu_${project.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MoreVert,
                                contentDescription = "More options for ${project.name}",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        DropdownMenu(
                            expanded = showProjectMenu,
                            onDismissRequest = { showProjectMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text(if (isInbox) "Open Inbox" else "Open Project") },
                                leadingIcon = {
                                    Icon(
                                        imageVector = if (isInbox) Icons.Rounded.Inbox else Icons.Rounded.FolderOpen,
                                        contentDescription = null
                                    )
                                },
                                onClick = {
                                    showProjectMenu = false
                                    onSelect()
                                }
                            )
                            if (!isArchived) {
                                DropdownMenuItem(
                                    text = { Text("Add Work Item") },
                                    leadingIcon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                                    onClick = {
                                        showProjectMenu = false
                                        onAddWorkItem()
                                    }
                                )
                            }
                            if (!isInbox) {
                                if (!isArchived) {
                                    DropdownMenuItem(
                                        text = { Text("Edit Project") },
                                        leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                                        onClick = {
                                            showProjectMenu = false
                                            onEditProject()
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Archive Project") },
                                        leadingIcon = { Icon(Icons.Outlined.Archive, contentDescription = null) },
                                        onClick = {
                                            showProjectMenu = false
                                            haptics.confirm()
                                            onArchiveProject()
                                        }
                                    )
                                } else {
                                    DropdownMenuItem(
                                        text = { Text("Unarchive Project") },
                                        leadingIcon = { Icon(Icons.Outlined.Unarchive, contentDescription = null) },
                                        onClick = {
                                            showProjectMenu = false
                                            haptics.confirm()
                                            onUnarchiveProject()
                                        }
                                    )
                                }
                                HorizontalDivider()
                                DropdownMenuItem(
                                    text = { Text("Delete Project", color = MaterialTheme.colorScheme.error) },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Rounded.Delete,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    },
                                    onClick = {
                                        showProjectMenu = false
                                        haptics.reject()
                                        onRequestDeleteProject()
                                    }
                                )
                            }
                        }
                    }
                }
            }

            if (project.description.isNotBlank()) {
                Text(
                    text = project.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (!LocalVisualEffectsConfig.current.glowProgressRings) {
                LinearWavyProgressIndicator(
                    progress = { stats.completionFraction },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp),
                    color = accentVibrant,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    amplitude = { 0f }
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!isInbox && project.deadlineMillis > 0L) {
                    DeadlineBadge(
                        deadlineMillis = project.deadlineMillis,
                        nowMillis = nowMillis,
                        isDone = stats.totalCount > 0 && stats.doneCount == stats.totalCount
                    )
                } else {
                    Spacer(Modifier.width(1.dp))
                }

                if (isCompletedProject) {
                    FilledTonalButton(
                        onClick = {
                            haptics.confirm()
                            onArchiveProject()
                        },
                        shapes = ButtonDefaults.shapes(),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                        modifier = Modifier
                            .height(40.dp)
                            .testTag("archive_project_button_${project.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Archive,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Archive", style = MaterialTheme.typography.labelLarge)
                    }
                } else if (isArchived) {
                    FilledTonalButton(
                        onClick = {
                            haptics.confirm()
                            onUnarchiveProject()
                        },
                        shapes = ButtonDefaults.shapes(),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                        modifier = Modifier
                            .height(40.dp)
                            .testTag("unarchive_project_button_${project.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Unarchive,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Unarchive", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun DeleteProjectExpressiveDialog(
    stats: ProjectWithStats,
    onDismiss: () -> Unit,
    onConfirmDelete: () -> Unit
) {
    val haptics = rememberExpressiveHaptics()
    val project = stats.project
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(30.dp),
        icon = {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.errorContainer,
                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.size(56.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteForever,
                        contentDescription = null,
                        modifier = Modifier.size(30.dp)
                    )
                }
            }
        },
        title = {
            Text(
                text = "Delete \"${project.name}\"?",
                style = MaterialTheme.typography.headlineSmall
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "This action cannot be undone. Everything inside this workspace will be permanently removed.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f),
                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Rounded.Warning, contentDescription = null, modifier = Modifier.size(20.dp))
                        Text(
                            text = if (stats.items.isEmpty()) {
                                "0 linked work items will be removed."
                            } else if (stats.items.size == 1) {
                                "1 linked work item will also be permanently deleted."
                            } else {
                                "${stats.items.size} linked work items will also be permanently deleted."
                            },
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    haptics.reject()
                    onConfirmDelete()
                },
                shapes = ButtonDefaults.shapes(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                )
            ) {
                Text("Delete Project")
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDismiss,
                shapes = ButtonDefaults.shapes()
            ) {
                Text("Keep Project")
            }
        }
    )
}

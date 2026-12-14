package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfo
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.WorkItem
import com.example.data.WorkStatus
import com.example.data.toShared
import com.example.nlp.AiCoreTaskEnhancer
import com.example.nlp.AiFocusCoaching
import com.example.shared.ProjectStatsCalculator
import com.example.shared.SharedRecurrenceEngine
import com.example.shared.SharedTimeFormatting
import com.example.shared.SharedWorkspaceFilter
import com.example.shared.TodayProgressCalculator
import com.example.ui.DashboardData
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.LiveSessionHeroCard
import com.example.ui.components.PulsePullToRefreshBox
import com.example.ui.components.WorkItemExpressiveCard
import com.example.ui.components.bouncyPressScale
import com.example.ui.components.rememberExpressiveHaptics
import com.example.ui.computeFocusAdaptiveMetrics
import com.example.ui.isFocusHeightMediumOrLarger
import com.example.ui.isFocusWidthExpandedOrLarger
import com.example.ui.theme.CardGroupPosition
import com.example.ui.theme.LocalConnectedListCards
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.LocalPulseDensity
import com.example.ui.theme.cardShapeForGroup

@Composable
fun FocusScreen(
    data: DashboardData,
    nowMillis: Long,
    hasNotificationPermission: Boolean,
    canPostPromotedLiveUpdates: Boolean,
    isAndroid16OrAbove: Boolean,
    hideOverdueInFocusSwitcher: Boolean = false,
    workloadSuggestionsEnabled: Boolean = true,
    aiCoreSuggestionsEnabled: Boolean = true,
    cachedFocusCoaching: AiFocusCoaching? = null,
    isFocusCoachingLoading: Boolean = false,
    onRequestFocusCoaching: ((activeOrTopItem: WorkItem?, openTodayCount: Int, overdueCount: Int, completedTodayCount: Int, focusedTodayMinutes: Long) -> Unit)? = null,
    selectedFocusItemId: String? = null,
    onSelectFocusItem: (String?) -> Unit = {},
    onRequestNotificationPermission: () -> Unit,
    onOpenLiveUpdateSettings: () -> Unit,
    onStartOrPauseItem: (WorkItem) -> Unit,
    onAdvancePhase: (WorkItem) -> Unit,
    onCompleteItem: (WorkItem) -> Unit,
    onReopenItem: (WorkItem) -> Unit,
    onInspectItem: (WorkItem) -> Unit,
    onDuplicateItem: (WorkItem) -> Unit,
    onDeleteItem: (WorkItem) -> Unit,
    onCreateWorkItem: () -> Unit,
    isRefreshing: Boolean = false,
    onRefresh: (() -> Unit)? = null,
    onFabExpandedChange: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val focusCandidates = remember(data.workItems, nowMillis, hideOverdueInFocusSwitcher) {
        val itemsById = data.workItems.associateBy { it.id }
        ProjectStatsCalculator.selectFocusCandidates(
            workItems = data.workItems.map { it.toShared() },
            nowMillis = nowMillis,
            maxCount = 6,
            includeOverdue = !hideOverdueInFocusSwitcher
        ).mapNotNull { itemsById[it.id] }
    }

    val selectedOpenItem = remember(selectedFocusItemId, data.workItems) {
        selectedFocusItemId?.let { id ->
            data.workItems.firstOrNull { it.id == id && it.statusEnum != WorkStatus.DONE }
        }
    }

    val activeOrPaused: WorkItem? = when {
        data.activeRunningItem != null -> data.activeRunningItem
        selectedOpenItem != null -> selectedOpenItem.takeIf { it.statusEnum == WorkStatus.PAUSED }
        else -> data.pausedItem
    }

    val topQueueItem: WorkItem? = when {
        data.activeRunningItem != null -> null
        selectedOpenItem != null -> selectedOpenItem.takeIf { it.statusEnum == WorkStatus.TODO }
        activeOrPaused == null -> focusCandidates.firstOrNull { it.statusEnum == WorkStatus.TODO }
            ?: focusCandidates.firstOrNull()
        else -> null
    }

    val currentHeroId = activeOrPaused?.id ?: topQueueItem?.id

    val recentlyCompleted = remember(data.workItems) {
        data.workItems
            .filter { it.statusEnum == WorkStatus.DONE }
            .sortedByDescending { it.updatedAt?.toDate()?.time ?: 0L }
            .take(5)
    }

    val configuration = LocalConfiguration.current
    val adaptiveInfo = currentWindowAdaptiveInfo()

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val adaptiveMetrics = computeFocusAdaptiveMetrics(
            containerMaxWidthDp = maxWidth.value.toInt(),
            windowWidthAtLeastExpanded = adaptiveInfo.windowSizeClass.isFocusWidthExpandedOrLarger(),
            windowHeightAtLeastMedium = adaptiveInfo.windowSizeClass.isFocusHeightMediumOrLarger(),
            screenHeightDp = configuration.screenHeightDp,
            orientation = configuration.orientation,
            smallestScreenWidthDp = configuration.smallestScreenWidthDp
        )
        val isTabletSplit = adaptiveMetrics.isTabletSplit
        val isPhoneLandscape = adaptiveMetrics.isPhoneLandscape

        val tabletPrimaryListState = rememberLazyListState()
        val tabletSecondaryListState = rememberLazyListState()
        val phoneListState = rememberLazyListState()

        val isAtTop by remember(isTabletSplit) {
            derivedStateOf {
                if (isTabletSplit) {
                    (tabletPrimaryListState.firstVisibleItemIndex == 0 && tabletPrimaryListState.firstVisibleItemScrollOffset < 120) &&
                        (tabletSecondaryListState.firstVisibleItemIndex == 0 && tabletSecondaryListState.firstVisibleItemScrollOffset < 120)
                } else {
                    phoneListState.firstVisibleItemIndex == 0 && phoneListState.firstVisibleItemScrollOffset < 120
                }
            }
        }
        LaunchedEffect(isAtTop) {
            onFabExpandedChange(isAtTop)
        }

        val density = LocalPulseDensity.current
        val connectedCards = LocalConnectedListCards.current
        val itemSpacing = if (connectedCards) 2.dp else density.listSpacing
        val sectionGapExtra = if (connectedCards) (density.listSpacing - 2.dp).coerceAtLeast(0.dp) else 0.dp
        PulsePullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier.fillMaxSize()
        ) {
        if (isTabletSplit) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                LazyColumn(
                    state = tabletPrimaryListState,
                    modifier = Modifier
                        .weight(1.15f)
                        .fillMaxHeight(),
                    contentPadding = PaddingValues(top = density.screenTopPadding, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(density.listSpacing)
                ) {
                    if (workloadSuggestionsEnabled) {
                        item(key = "tablet_focus_coaching_banner") {
                            FocusAiCoachingBanner(
                                activeOrTopItem = activeOrPaused ?: topQueueItem,
                                data = data,
                                nowMillis = nowMillis,
                                aiCoreSuggestionsEnabled = aiCoreSuggestionsEnabled,
                                cachedCoaching = cachedFocusCoaching,
                                isLoading = isFocusCoachingLoading,
                                onRequestCoaching = onRequestFocusCoaching
                            )
                        }
                    }
                    item {
                        FocusHeroSection(
                            activeOrPaused = activeOrPaused,
                            topQueueItem = topQueueItem,
                            currentHeroId = currentHeroId,
                            focusCandidates = focusCandidates,
                            isRunning = data.activeRunningItem != null,
                            data = data,
                            nowMillis = nowMillis,
                            hasNotificationPermission = hasNotificationPermission,
                            canPostPromotedLiveUpdates = canPostPromotedLiveUpdates,
                            isAndroid16OrAbove = isAndroid16OrAbove,
                            compactMode = false,
                            onSelectFocusItem = onSelectFocusItem,
                            onRequestNotificationPermission = onRequestNotificationPermission,
                            onOpenLiveUpdateSettings = onOpenLiveUpdateSettings,
                            onStartOrPauseItem = onStartOrPauseItem,
                            onAdvancePhase = onAdvancePhase,
                            onCompleteItem = onCompleteItem,
                            onInspectItem = onInspectItem,
                            onCreateWorkItem = onCreateWorkItem
                        )
                    }
                }

                LazyColumn(
                    state = tabletSecondaryListState,
                    modifier = Modifier
                        .weight(0.95f)
                        .fillMaxHeight(),
                    contentPadding = PaddingValues(top = density.screenTopPadding, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(itemSpacing)
                ) {
                    item {
                        Text(
                            text = "Recently Completed",
                            style = MaterialTheme.typography.titleLarge,
                            modifier = Modifier.padding(bottom = if (connectedCards && recentlyCompleted.isNotEmpty()) 6.dp else sectionGapExtra)
                        )
                    }
                    if (recentlyCompleted.isEmpty()) {
                        item {
                            EmptyStateCard(
                                title = "No recent completions",
                                subtitle = "Completed work items will show up here for quick review or reopening.",
                                actionLabel = "Add Work Item",
                                onAction = onCreateWorkItem
                            )
                        }
                    } else {
                        itemsIndexed(recentlyCompleted, key = { _, it -> "done_${it.id}" }) { idx, item ->
                            WorkItemExpressiveCard(
                                item = item,
                                project = data.projectFor(item.projectId),
                                nowMillis = nowMillis,
                                onStartOrPause = {},
                                onToggleComplete = { onReopenItem(item) },
                                onClick = { onInspectItem(item) },
                                onDuplicate = { onDuplicateItem(item) },
                                onDelete = { onDeleteItem(item) },
                                cardPosition = CardGroupPosition.forIndex(idx, recentlyCompleted.size)
                            )
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                state = phoneListState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = density.screenHorizontalPadding,
                    end = density.screenHorizontalPadding,
                    top = density.screenTopPadding,
                    bottom = 96.dp
                ),
                verticalArrangement = Arrangement.spacedBy(itemSpacing)
            ) {
                if (workloadSuggestionsEnabled) {
                    item(key = "phone_focus_coaching_banner") {
                        FocusAiCoachingBanner(
                            activeOrTopItem = activeOrPaused ?: topQueueItem,
                            data = data,
                            nowMillis = nowMillis,
                            aiCoreSuggestionsEnabled = aiCoreSuggestionsEnabled,
                            cachedCoaching = cachedFocusCoaching,
                            isLoading = isFocusCoachingLoading,
                            onRequestCoaching = onRequestFocusCoaching,
                            modifier = Modifier.padding(bottom = sectionGapExtra)
                        )
                    }
                }
                item {
                    FocusHeroSection(
                        activeOrPaused = activeOrPaused,
                        topQueueItem = topQueueItem,
                        currentHeroId = currentHeroId,
                        focusCandidates = focusCandidates,
                        isRunning = data.activeRunningItem != null,
                        data = data,
                        nowMillis = nowMillis,
                        hasNotificationPermission = hasNotificationPermission,
                        canPostPromotedLiveUpdates = canPostPromotedLiveUpdates,
                        isAndroid16OrAbove = isAndroid16OrAbove,
                        compactMode = isPhoneLandscape,
                        onSelectFocusItem = onSelectFocusItem,
                        onRequestNotificationPermission = onRequestNotificationPermission,
                        onOpenLiveUpdateSettings = onOpenLiveUpdateSettings,
                        onStartOrPauseItem = onStartOrPauseItem,
                        onAdvancePhase = onAdvancePhase,
                        onCompleteItem = onCompleteItem,
                        onInspectItem = onInspectItem,
                        onCreateWorkItem = onCreateWorkItem
                    )
                }

                if (recentlyCompleted.isNotEmpty()) {
                    item {
                        Text(
                            text = "Recently Completed",
                            style = MaterialTheme.typography.titleLarge,
                            modifier = Modifier.padding(
                                top = 6.dp + sectionGapExtra,
                                bottom = if (connectedCards) 6.dp else 0.dp
                            )
                        )
                    }
                    itemsIndexed(recentlyCompleted, key = { _, it -> "done_${it.id}" }) { idx, item ->
                        WorkItemExpressiveCard(
                            item = item,
                            project = data.projectFor(item.projectId),
                            nowMillis = nowMillis,
                            onStartOrPause = {},
                            onToggleComplete = { onReopenItem(item) },
                            onClick = { onInspectItem(item) },
                            onDuplicate = { onDuplicateItem(item) },
                            onDelete = { onDeleteItem(item) },
                            cardPosition = CardGroupPosition.forIndex(idx, recentlyCompleted.size)
                        )
                    }
                }
            }
        }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun FocusHeroSection(
    activeOrPaused: WorkItem?,
    topQueueItem: WorkItem?,
    currentHeroId: String?,
    focusCandidates: List<WorkItem>,
    isRunning: Boolean,
    data: DashboardData,
    nowMillis: Long,
    hasNotificationPermission: Boolean,
    canPostPromotedLiveUpdates: Boolean,
    isAndroid16OrAbove: Boolean,
    compactMode: Boolean,
    onSelectFocusItem: (String?) -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onOpenLiveUpdateSettings: () -> Unit,
    onStartOrPauseItem: (WorkItem) -> Unit,
    onAdvancePhase: (WorkItem) -> Unit,
    onCompleteItem: (WorkItem) -> Unit,
    onInspectItem: (WorkItem) -> Unit,
    onCreateWorkItem: () -> Unit
) {
    val haptics = rememberExpressiveHaptics()
    var switchExpanded by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (activeOrPaused != null) {
            LiveSessionHeroCard(
                item = activeOrPaused,
                project = data.projectFor(activeOrPaused.projectId),
                nowMillis = nowMillis,
                hasNotificationPermission = hasNotificationPermission,
                canPostPromotedLiveUpdates = canPostPromotedLiveUpdates,
                isAndroid16OrAbove = isAndroid16OrAbove,
                onTogglePauseResume = { onStartOrPauseItem(activeOrPaused) },
                onAdvancePhase = { onAdvancePhase(activeOrPaused) },
                onComplete = { onCompleteItem(activeOrPaused) },
                onRequestNotificationPermission = onRequestNotificationPermission,
                onOpenLiveUpdateSettings = onOpenLiveUpdateSettings,
                onInspectItem = { onInspectItem(activeOrPaused) },
                compactMode = compactMode
            )
        } else {
            val density = LocalPulseDensity.current
            val connectedCards = LocalConnectedListCards.current
            Card(
                shape = cardShapeForGroup(
                    position = CardGroupPosition.SINGLE,
                    connected = connectedCards,
                    standardCornerRadius = density.cardCornerRadius
                ),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                ),
                border = BorderStroke(
                    width = if (connectedCards) 0.75.dp else 1.dp,
                    color = MaterialTheme.colorScheme.outlineVariant
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("idle_focus_hero_card")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(if (compactMode || density.isCompact) density.cardPadding else 20.dp),
                    verticalArrangement = Arrangement.spacedBy(density.cardVerticalSpacing)
                ) {
                    Text(
                        text = if (topQueueItem != null) "Ready for a focus session?" else "Plan your next sprint",
                        style = MaterialTheme.typography.headlineSmall
                    )
                    Text(
                        text = if (topQueueItem != null) {
                            "Up next: \"${topQueueItem.title}\" (${topQueueItem.effectiveWorkPeriods}×${topQueueItem.effectiveWorkMinutes}m Pomodoro)"
                        } else {
                            "Schedule a work item with custom Pomodoro focus and break blocks to get started."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val primaryInteraction = remember { MutableInteractionSource() }
                        when {
                            topQueueItem != null -> {
                                Button(
                                    onClick = {
                                        haptics.confirm()
                                        onStartOrPauseItem(topQueueItem)
                                    },
                                    shapes = ButtonDefaults.shapes(),
                                    interactionSource = primaryInteraction,
                                    modifier = Modifier
                                        .height(48.dp)
                                        .bouncyPressScale(primaryInteraction)
                                        .testTag("idle_start_focus_button")
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text("Start Focus")
                                }
                            }
                            else -> {
                                Button(
                                    onClick = {
                                        haptics.select()
                                        onCreateWorkItem()
                                    },
                                    shapes = ButtonDefaults.shapes(),
                                    interactionSource = primaryInteraction,
                                    modifier = Modifier
                                        .height(48.dp)
                                        .bouncyPressScale(primaryInteraction)
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text("Schedule Work Item")
                                }
                            }
                        }

                        if (!hasNotificationPermission) {
                            FilledTonalButton(
                                onClick = onRequestNotificationPermission,
                                shapes = ButtonDefaults.shapes(),
                                modifier = Modifier.height(48.dp)
                            ) {
                                Text("Enable Alerts")
                            }
                        }
                    }
                }
            }
        }

        val showSwitcherTrigger = !isRunning &&
            (focusCandidates.size > 1 || (currentHeroId != null && focusCandidates.none { it.id == currentHeroId }))
        if (showSwitcherTrigger) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilledTonalButton(
                    onClick = {
                        haptics.select()
                        switchExpanded = !switchExpanded
                    },
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("focus_switch_task_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SwapHoriz,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Switch Task (${focusCandidates.size})")
                    Spacer(Modifier.width(4.dp))
                    Icon(
                        imageVector = if (switchExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            AnimatedVisibility(
                visible = switchExpanded,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                FocusCandidateSwitcherCard(
                    candidates = focusCandidates,
                    selectedId = currentHeroId,
                    data = data,
                    nowMillis = nowMillis,
                    onSelectCandidate = { picked ->
                        haptics.select()
                        onSelectFocusItem(picked.id)
                        switchExpanded = false
                    }
                )
            }
        }
    }
}

@Composable
private fun FocusCandidateSwitcherCard(
    candidates: List<WorkItem>,
    selectedId: String?,
    data: DashboardData,
    nowMillis: Long,
    onSelectCandidate: (WorkItem) -> Unit
) {
    val darkTheme = LocalIsDarkTheme.current
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("focus_candidate_switcher_list")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Focus Queue",
                style = MaterialTheme.typography.titleSmall
            )

            candidates.forEach { candidate ->
                val isSelected = candidate.id == selectedId
                val project = data.projectFor(candidate.projectId)
                val accentColor = project?.accent?.vibrantColor(darkTheme) ?: MaterialTheme.colorScheme.primary
                val sharedCandidate = candidate.toShared()
                val isOverdue = SharedWorkspaceFilter.isWorkItemOverdue(sharedCandidate, nowMillis)
                val isDueToday = candidate.deadlineMillis > 0L &&
                    SharedTimeFormatting.isSameDay(candidate.deadlineMillis, nowMillis) &&
                    !isOverdue
                val isScheduledToday = candidate.scheduledStartMillis > 0L &&
                    SharedTimeFormatting.isSameDay(candidate.scheduledStartMillis, nowMillis)
                val statusHint = when {
                    candidate.statusEnum == WorkStatus.PAUSED -> "Paused"
                    isOverdue -> "Overdue"
                    isDueToday -> "Due Today"
                    isScheduledToday -> "Today"
                    else -> "${candidate.effectiveWorkPeriods}×${candidate.effectiveWorkMinutes}m"
                }

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (isSelected) {
                        MaterialTheme.colorScheme.secondaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainer
                    },
                    border = if (isSelected) {
                        BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f))
                    } else {
                        null
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onSelectCandidate(candidate) }
                        .testTag("focus_candidate_${candidate.id}")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(accentColor)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = candidate.title,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = project?.name ?: SharedRecurrenceEngine.INBOX_DISPLAY_NAME,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = if (isOverdue) {
                                MaterialTheme.colorScheme.errorContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHighest
                            },
                            contentColor = if (isOverdue) {
                                MaterialTheme.colorScheme.onErrorContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        ) {
                            Text(
                                text = statusHint,
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = "Selected focus task",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FocusAiCoachingBanner(
    activeOrTopItem: WorkItem?,
    data: DashboardData,
    nowMillis: Long,
    aiCoreSuggestionsEnabled: Boolean,
    cachedCoaching: AiFocusCoaching? = null,
    isLoading: Boolean = false,
    onRequestCoaching: ((activeOrTopItem: WorkItem?, openTodayCount: Int, overdueCount: Int, completedTodayCount: Int, focusedTodayMinutes: Long) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val stats = remember(data.workItems, nowMillis) {
        val shared = data.workItems.map { it.toShared() }
        val agenda = SharedWorkspaceFilter.buildTodayAgenda(shared, nowMillis)
        val progress = TodayProgressCalculator.compute(shared, nowMillis)
        val completedToday = data.workItems.count {
            it.statusEnum == WorkStatus.DONE &&
                SharedTimeFormatting.isSameDay(it.updatedAt?.toDate()?.time ?: 0L, nowMillis)
        }
        Triple(agenda.todayItems.size, agenda.overdueItems.size, completedToday) to progress.focusedTodayMinutes
    }
    val counts = stats.first
    val focusedTodayMinutes = stats.second
    val projectName = remember(activeOrTopItem?.projectId, data.projects) {
        activeOrTopItem?.let { data.projectFor(it.projectId)?.name }
    }
    val coachingKey = remember(
        activeOrTopItem?.id,
        activeOrTopItem?.status,
        activeOrTopItem?.currentPeriodIndex,
        activeOrTopItem?.pomodoroPhase,
        counts,
        focusedTodayMinutes,
        aiCoreSuggestionsEnabled
    ) {
        "${activeOrTopItem?.id}:${activeOrTopItem?.status}:${activeOrTopItem?.currentPeriodIndex}:${activeOrTopItem?.pomodoroPhase}:${counts.first}:${counts.second}:${counts.third}:$focusedTodayMinutes:$aiCoreSuggestionsEnabled"
    }
    var localCoaching by remember { mutableStateOf<AiFocusCoaching?>(null) }

    if (onRequestCoaching != null) {
        LaunchedEffect(coachingKey, aiCoreSuggestionsEnabled) {
            onRequestCoaching(activeOrTopItem, counts.first, counts.second, counts.third, focusedTodayMinutes)
        }
    } else {
        LaunchedEffect(coachingKey, aiCoreSuggestionsEnabled) {
            localCoaching = if (!aiCoreSuggestionsEnabled) {
                AiCoreTaskEnhancer.buildLocalFocusCoaching(
                    activeOrTopItem = activeOrTopItem,
                    openTodayCount = counts.first,
                    overdueCount = counts.second,
                    completedTodayCount = counts.third,
                    projectName = projectName,
                    focusedTodayMinutes = focusedTodayMinutes,
                    nowMillis = nowMillis
                )
            } else {
                AiCoreTaskEnhancer.generateFocusCoaching(
                    activeOrTopItem = activeOrTopItem,
                    openTodayCount = counts.first,
                    overdueCount = counts.second,
                    completedTodayCount = counts.third,
                    aiEnabled = true,
                    projectName = projectName,
                    focusedTodayMinutes = focusedTodayMinutes,
                    nowMillis = nowMillis
                )
            }
        }
    }

    val coaching = if (onRequestCoaching != null) cachedCoaching else localCoaching
    val density = LocalPulseDensity.current
    val connectedCards = LocalConnectedListCards.current

    Surface(
        shape = cardShapeForGroup(
            position = CardGroupPosition.SINGLE,
            connected = connectedCards,
            standardCornerRadius = density.cardCornerRadius
        ),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(
            width = if (connectedCards) 0.75.dp else 1.dp,
            color = MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = modifier
            .fillMaxWidth()
            .testTag("focus_coaching_banner")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(density.cardPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (coaching == null && isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
            }
            if (coaching == null) {
                Text(
                    text = if (aiCoreSuggestionsEnabled) "Tuning focus plan…" else "Loading focus tip…",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
            } else {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = coaching.headline,
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = if (coaching.usedAiCore) {
                                MaterialTheme.colorScheme.tertiaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            },
                            contentColor = if (coaching.usedAiCore) {
                                MaterialTheme.colorScheme.onTertiaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.testTag("focus_coaching_engine_badge")
                        ) {
                            Text(
                                text = if (coaching.usedAiCore) "AICore" else "Coach",
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Text(
                        text = coaching.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfo
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.WorkItem
import com.example.data.WorkStatus
import com.example.ui.DashboardData
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.LiveSessionHeroCard
import com.example.ui.components.WorkItemExpressiveCard
import com.example.ui.components.bouncyPressScale
import com.example.ui.components.rememberExpressiveHaptics
import com.example.ui.computeFocusAdaptiveMetrics
import com.example.ui.isFocusHeightMediumOrLarger
import com.example.ui.isFocusWidthExpandedOrLarger
import com.example.ui.theme.CardGroupPosition
import com.example.ui.theme.LocalConnectedListCards
import com.example.ui.theme.LocalPulseDensity

@Composable
fun FocusScreen(
    data: DashboardData,
    nowMillis: Long,
    hasNotificationPermission: Boolean,
    canPostPromotedLiveUpdates: Boolean,
    isAndroid16OrAbove: Boolean,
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
    onFabExpandedChange: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val activeOrPaused = data.activeRunningItem ?: data.pausedItem

    val nextQueueItem = remember(data.workItems, activeOrPaused?.id) {
        data.workItems
            .filter { it.id != activeOrPaused?.id && it.statusEnum != WorkStatus.DONE }
            .sortedWith(
                compareBy<WorkItem>(
                    { if (it.scheduledStartMillis > 0L) it.scheduledStartMillis else Long.MAX_VALUE },
                    { if (it.deadlineMillis > 0L) it.deadlineMillis else Long.MAX_VALUE }
                )
            )
            .firstOrNull()
    }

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
                    item {
                        FocusHeroSection(
                            activeOrPaused = activeOrPaused,
                            topQueueItem = nextQueueItem,
                            data = data,
                            nowMillis = nowMillis,
                            hasNotificationPermission = hasNotificationPermission,
                            canPostPromotedLiveUpdates = canPostPromotedLiveUpdates,
                            isAndroid16OrAbove = isAndroid16OrAbove,
                            compactMode = false,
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
                item {
                    FocusHeroSection(
                        activeOrPaused = activeOrPaused,
                        topQueueItem = nextQueueItem,
                        data = data,
                        nowMillis = nowMillis,
                        hasNotificationPermission = hasNotificationPermission,
                        canPostPromotedLiveUpdates = canPostPromotedLiveUpdates,
                        isAndroid16OrAbove = isAndroid16OrAbove,
                        compactMode = isPhoneLandscape,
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

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun FocusHeroSection(
    activeOrPaused: WorkItem?,
    topQueueItem: WorkItem?,
    data: DashboardData,
    nowMillis: Long,
    hasNotificationPermission: Boolean,
    canPostPromotedLiveUpdates: Boolean,
    isAndroid16OrAbove: Boolean,
    compactMode: Boolean,
    onRequestNotificationPermission: () -> Unit,
    onOpenLiveUpdateSettings: () -> Unit,
    onStartOrPauseItem: (WorkItem) -> Unit,
    onAdvancePhase: (WorkItem) -> Unit,
    onCompleteItem: (WorkItem) -> Unit,
    onInspectItem: (WorkItem) -> Unit,
    onCreateWorkItem: () -> Unit
) {
    val haptics = rememberExpressiveHaptics()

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
        Card(
            shape = RoundedCornerShape(30.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow
            ),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(if (compactMode) 16.dp else 20.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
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
}

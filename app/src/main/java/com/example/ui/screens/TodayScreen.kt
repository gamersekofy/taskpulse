package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfo
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.WorkItem
import com.example.data.toShared
import com.example.nlp.AiCoreTaskEnhancer
import com.example.nlp.AiWorkloadInsight
import com.example.shared.SharedWorkspaceFilter
import com.example.shared.TodayProgressCalculator
import com.example.ui.DashboardData
import com.example.ui.TimeFormatting
import com.example.ui.components.BriefingShimmerPlaceholder
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GlowingProgressRing
import com.example.ui.components.LocalVisualEffectsConfig
import com.example.ui.components.PulsePullToRefreshBox
import com.example.ui.components.WorkItemExpressiveCard
import com.example.ui.components.bouncyPressScale
import com.example.ui.components.rememberExpressiveHaptics
import com.example.ui.computeFocusAdaptiveMetrics
import com.example.ui.isFocusHeightMediumOrLarger
import com.example.ui.isFocusWidthExpandedOrLarger
import com.example.ui.theme.CardGroupPosition
import com.example.ui.theme.CondensedStatStyle
import com.example.ui.theme.DarkMintTertiary
import com.example.ui.theme.LocalConnectedListCards
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.LocalPulseDensity
import com.example.ui.theme.LocalPulseFontScale
import com.example.ui.theme.MintTertiary
import com.example.ui.theme.SplitPillEndShape
import com.example.ui.theme.SplitPillStartShape
import com.example.ui.theme.cardShapeForGroup
import com.example.ui.theme.scaledBy
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun TodayScreen(
    data: DashboardData,
    nowMillis: Long,
    hideOverdue: Boolean,
    onSetHideOverdue: (Boolean) -> Unit,
    onStartOrPauseItem: (WorkItem) -> Unit,
    onAdvancePhase: (WorkItem) -> Unit,
    onCompleteItem: (WorkItem) -> Unit,
    onInspectItem: (WorkItem) -> Unit,
    onEditItem: (WorkItem) -> Unit,
    onPostponeItem: (WorkItem) -> Unit,
    onDuplicateItem: (WorkItem) -> Unit,
    onDeleteItem: (WorkItem) -> Unit,
    onCreateWorkItem: () -> Unit,
    onOpenQuickCapture: () -> Unit = {},
    useQuickCaptureForAdd: Boolean = true,
    workloadSuggestionsEnabled: Boolean = true,
    aiCoreSuggestionsEnabled: Boolean = true,
    cachedWorkloadInsight: AiWorkloadInsight? = null,
    isWorkloadInsightLoading: Boolean = false,
    onRequestWorkloadInsight: ((forceRefresh: Boolean) -> Unit)? = null,
    isRefreshing: Boolean = false,
    onRefresh: (() -> Unit)? = null,
    onFabExpandedChange: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val haptics = rememberExpressiveHaptics()
    val primaryAddAction = if (useQuickCaptureForAdd) onOpenQuickCapture else onCreateWorkItem
    val agenda = remember(data.workItems, nowMillis) {
        val sharedAgenda = SharedWorkspaceFilter.buildTodayAgenda(
            activeWorkItems = data.workItems.map { it.toShared() },
            nowMillis = nowMillis
        )
        val byId = data.workItems.associateBy { it.id }
        sharedAgenda.overdueItems.mapNotNull { byId[it.id] } to
            sharedAgenda.todayItems.mapNotNull { byId[it.id] }
    }
    val overdueItems = agenda.first
    val todayItems = agenda.second
    val todayDateLabel = remember(nowMillis) {
        SimpleDateFormat("EEE, MMM d", Locale.getDefault()).format(Date(nowMillis))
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
        val primaryListState = rememberLazyListState()
        val secondaryListState = rememberLazyListState()
        val phoneListState = rememberLazyListState()

        val isAtTop by remember(isTabletSplit) {
            derivedStateOf {
                if (isTabletSplit) {
                    (primaryListState.firstVisibleItemIndex == 0 && primaryListState.firstVisibleItemScrollOffset < 120) &&
                        (secondaryListState.firstVisibleItemIndex == 0 && secondaryListState.firstVisibleItemScrollOffset < 120)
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
                    state = primaryListState,
                    modifier = Modifier
                        .weight(0.95f)
                        .fillMaxHeight(),
                    contentPadding = PaddingValues(top = density.screenTopPadding, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(density.listSpacing)
                ) {
                    item {
                        TodayProgressCard(data = data, nowMillis = nowMillis)
                    }
                    if (workloadSuggestionsEnabled) {
                        item(key = "tablet_workload_briefing") {
                            TodayWorkloadBriefingCard(
                                data = data,
                                nowMillis = nowMillis,
                                hideOverdue = hideOverdue,
                                aiCoreSuggestionsEnabled = aiCoreSuggestionsEnabled,
                                cachedInsight = cachedWorkloadInsight,
                                isLoading = isWorkloadInsightLoading,
                                onRequestRefresh = onRequestWorkloadInsight,
                                onStartRecommended = onStartOrPauseItem,
                                onInspectRecommended = onInspectItem
                            )
                        }
                    }
                }

                LazyColumn(
                    state = secondaryListState,
                    modifier = Modifier
                        .weight(1.25f)
                        .fillMaxHeight(),
                    contentPadding = PaddingValues(top = density.screenTopPadding, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(itemSpacing)
                ) {
                    if (overdueItems.isNotEmpty()) {
                        item(key = "tablet_overdue_header") {
                            OverdueHeaderRow(
                                count = overdueItems.size,
                                hidden = hideOverdue,
                                onToggleHide = {
                                    haptics.select()
                                    onSetHideOverdue(!hideOverdue)
                                },
                                modifier = Modifier.padding(bottom = if (connectedCards && !hideOverdue) 6.dp else 0.dp)
                            )
                        }
                        item(key = "tablet_overdue_reveal_container") {
                            AnimatedVisibility(
                                visible = !hideOverdue,
                                enter = expandVertically(
                                    animationSpec = tween(240),
                                    expandFrom = Alignment.Top
                                ) + fadeIn(animationSpec = tween(200)),
                                exit = shrinkVertically(
                                    animationSpec = tween(200),
                                    shrinkTowards = Alignment.Top
                                ) + fadeOut(animationSpec = tween(150)),
                                modifier = Modifier.testTag("today_overdue_reveal_container")
                            ) {
                                Column(
                                    modifier = Modifier.padding(bottom = sectionGapExtra),
                                    verticalArrangement = Arrangement.spacedBy(itemSpacing)
                                ) {
                                    overdueItems.forEachIndexed { idx, item ->
                                        WorkItemExpressiveCard(
                                            item = item,
                                            project = data.projectFor(item.projectId),
                                            nowMillis = nowMillis,
                                            onStartOrPause = { onStartOrPauseItem(item) },
                                            onToggleComplete = { onCompleteItem(item) },
                                            onClick = { onInspectItem(item) },
                                            onEdit = { onEditItem(item) },
                                            onAdvancePhase = { onAdvancePhase(item) },
                                            onPostpone = { onPostponeItem(item) },
                                            onDuplicate = { onDuplicateItem(item) },
                                            onDelete = { onDeleteItem(item) },
                                            cardPosition = CardGroupPosition.forIndex(idx, overdueItems.size)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    item(key = "tablet_today_header") {
                        TodayDateHeaderRow(
                            dateLabel = todayDateLabel,
                            count = todayItems.size,
                            onAddClick = primaryAddAction,
                            modifier = Modifier
                                .animateItem()
                                .padding(bottom = if (connectedCards) 6.dp else 0.dp)
                        )
                    }

                    if (todayItems.isEmpty()) {
                        item(key = "tablet_today_empty") {
                            EmptyStateCard(
                                title = "All clear today",
                                subtitle = "Add a task to plan for $todayDateLabel.",
                                actionLabel = if (useQuickCaptureForAdd) "Quick add" else "Add task",
                                onAction = primaryAddAction,
                                modifier = Modifier.animateItem()
                            )
                        }
                    } else {
                        itemsIndexed(todayItems, key = { _, it -> "today_${it.id}" }) { idx, item ->
                            WorkItemExpressiveCard(
                                item = item,
                                project = data.projectFor(item.projectId),
                                nowMillis = nowMillis,
                                onStartOrPause = { onStartOrPauseItem(item) },
                                onToggleComplete = { onCompleteItem(item) },
                                onClick = { onInspectItem(item) },
                                onEdit = { onEditItem(item) },
                                onAdvancePhase = { onAdvancePhase(item) },
                                onPostpone = { onPostponeItem(item) },
                                onDuplicate = { onDuplicateItem(item) },
                                onDelete = { onDeleteItem(item) },
                                hideTodayAnytime = true,
                                cardPosition = CardGroupPosition.forIndex(idx, todayItems.size),
                                modifier = Modifier.animateItem()
                            )
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                state = phoneListState,
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("today_list"),
                contentPadding = PaddingValues(
                    start = density.screenHorizontalPadding,
                    end = density.screenHorizontalPadding,
                    top = density.screenTopPadding,
                    bottom = 132.dp
                ),
                verticalArrangement = Arrangement.spacedBy(itemSpacing)
            ) {
                item(key = "phone_today_progress") {
                    TodayProgressCard(
                        data = data,
                        nowMillis = nowMillis,
                        modifier = Modifier.padding(bottom = sectionGapExtra)
                    )
                }

                if (workloadSuggestionsEnabled) {
                    item(key = "phone_workload_briefing") {
                        TodayWorkloadBriefingCard(
                            data = data,
                            nowMillis = nowMillis,
                            hideOverdue = hideOverdue,
                            aiCoreSuggestionsEnabled = aiCoreSuggestionsEnabled,
                            cachedInsight = cachedWorkloadInsight,
                            isLoading = isWorkloadInsightLoading,
                            onRequestRefresh = onRequestWorkloadInsight,
                            onStartRecommended = onStartOrPauseItem,
                            onInspectRecommended = onInspectItem,
                            modifier = Modifier.padding(bottom = sectionGapExtra)
                        )
                    }
                }

                if (overdueItems.isNotEmpty()) {
                    item(key = "phone_overdue_header") {
                        OverdueHeaderRow(
                            count = overdueItems.size,
                            hidden = hideOverdue,
                            onToggleHide = {
                                haptics.select()
                                onSetHideOverdue(!hideOverdue)
                            },
                            modifier = Modifier.padding(bottom = if (connectedCards && !hideOverdue) 6.dp else 0.dp)
                        )
                    }
                    item(key = "phone_overdue_reveal_container") {
                        AnimatedVisibility(
                            visible = !hideOverdue,
                            enter = expandVertically(
                                animationSpec = tween(240),
                                expandFrom = Alignment.Top
                            ) + fadeIn(animationSpec = tween(200)),
                            exit = shrinkVertically(
                                animationSpec = tween(200),
                                shrinkTowards = Alignment.Top
                            ) + fadeOut(animationSpec = tween(150)),
                            modifier = Modifier.testTag("today_overdue_reveal_container")
                        ) {
                            Column(
                                modifier = Modifier.padding(bottom = sectionGapExtra),
                                verticalArrangement = Arrangement.spacedBy(itemSpacing)
                            ) {
                                overdueItems.forEachIndexed { idx, item ->
                                    WorkItemExpressiveCard(
                                        item = item,
                                        project = data.projectFor(item.projectId),
                                        nowMillis = nowMillis,
                                        onStartOrPause = { onStartOrPauseItem(item) },
                                        onToggleComplete = { onCompleteItem(item) },
                                        onClick = { onInspectItem(item) },
                                        onEdit = { onEditItem(item) },
                                        onAdvancePhase = { onAdvancePhase(item) },
                                        onPostpone = { onPostponeItem(item) },
                                        onDuplicate = { onDuplicateItem(item) },
                                        onDelete = { onDeleteItem(item) },
                                        cardPosition = CardGroupPosition.forIndex(idx, overdueItems.size)
                                    )
                                }
                            }
                        }
                    }
                }

                item(key = "phone_today_header") {
                    TodayDateHeaderRow(
                        dateLabel = todayDateLabel,
                        count = todayItems.size,
                        onAddClick = primaryAddAction,
                        modifier = Modifier
                            .animateItem()
                            .padding(bottom = if (connectedCards) 6.dp else 0.dp)
                    )
                }

                if (todayItems.isEmpty()) {
                    item(key = "phone_today_empty") {
                        EmptyStateCard(
                            title = "All clear today",
                            subtitle = "Add a task to plan for $todayDateLabel.",
                            actionLabel = if (useQuickCaptureForAdd) "Quick add" else "Add task",
                            onAction = primaryAddAction,
                            modifier = Modifier.animateItem()
                        )
                    }
                } else {
                    itemsIndexed(todayItems, key = { _, it -> "today_${it.id}" }) { idx, item ->
                        WorkItemExpressiveCard(
                            item = item,
                            project = data.projectFor(item.projectId),
                            nowMillis = nowMillis,
                            onStartOrPause = { onStartOrPauseItem(item) },
                            onToggleComplete = { onCompleteItem(item) },
                            onClick = { onInspectItem(item) },
                            onEdit = { onEditItem(item) },
                            onAdvancePhase = { onAdvancePhase(item) },
                            onPostpone = { onPostponeItem(item) },
                            onDuplicate = { onDuplicateItem(item) },
                            onDelete = { onDeleteItem(item) },
                            hideTodayAnytime = true,
                            cardPosition = CardGroupPosition.forIndex(idx, todayItems.size),
                            modifier = Modifier.animateItem()
                        )
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun OverdueHeaderRow(
    count: Int,
    hidden: Boolean,
    onToggleHide: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Warning,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = "Overdue ($count)",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.error
            )
        }
        TextButton(
            onClick = onToggleHide,
            modifier = Modifier.testTag("today_toggle_overdue_button")
        ) {
            Icon(
                imageVector = if (hidden) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                contentDescription = null,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(4.dp))
            Text(if (hidden) "Show" else "Hide")
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun TodayDateHeaderRow(
    dateLabel: String,
    count: Int,
    onAddClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = rememberExpressiveHaptics()
    val addInteraction = remember { MutableInteractionSource() }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column {
            Text("$dateLabel • Today", style = MaterialTheme.typography.titleLarge)
            Text(
                text = if (count == 1) "1 task planned" else "$count tasks planned",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        FilledTonalButton(
            onClick = {
                haptics.select()
                onAddClick()
            },
            shapes = ButtonDefaults.shapes(),
            interactionSource = addInteraction,
            modifier = Modifier
                .height(48.dp)
                .bouncyPressScale(addInteraction)
                .testTag("today_add_work_item_button")
        ) {
            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(4.dp))
            Text("Add", style = MaterialTheme.typography.labelLarge)
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun TodayWorkloadBriefingCard(
    data: DashboardData,
    nowMillis: Long,
    hideOverdue: Boolean,
    aiCoreSuggestionsEnabled: Boolean,
    cachedInsight: AiWorkloadInsight? = null,
    isLoading: Boolean = false,
    onRequestRefresh: ((forceRefresh: Boolean) -> Unit)? = null,
    onStartRecommended: (WorkItem) -> Unit,
    onInspectRecommended: (WorkItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalPulseDensity.current
    val connectedCards = LocalConnectedListCards.current
    val haptics = rememberExpressiveHaptics()
    var localRefreshNonce by remember { mutableIntStateOf(0) }
    val dayKey = remember(nowMillis) {
        com.example.shared.SharedTimeFormatting.startOfDayOffsetMillis(0, nowMillis)
    }
    val snapshotKey = remember(data.workItems, hideOverdue, dayKey, aiCoreSuggestionsEnabled) {
        buildString {
            append(dayKey).append('|').append(hideOverdue).append('|').append(aiCoreSuggestionsEnabled).append('|')
            data.workItems.forEach {
                append(it.id).append(':').append(it.status).append(':').append(it.priority)
                    .append(':').append(it.scheduledStartMillis).append(':').append(it.deadlineMillis)
                    .append(';')
            }
        }
    }

    var localInsight by remember { mutableStateOf<AiWorkloadInsight?>(null) }
    if (onRequestRefresh != null) {
        LaunchedEffect(snapshotKey, aiCoreSuggestionsEnabled) {
            onRequestRefresh(false)
        }
    } else {
        LaunchedEffect(snapshotKey, aiCoreSuggestionsEnabled, localRefreshNonce) {
            localInsight = if (!aiCoreSuggestionsEnabled) {
                AiCoreTaskEnhancer.buildLocalWorkloadInsight(
                    workItems = data.workItems,
                    projects = data.projects,
                    nowMillis = nowMillis,
                    hideOverdue = hideOverdue
                )
            } else {
                AiCoreTaskEnhancer.generateWorkloadInsight(
                    workItems = data.workItems,
                    projects = data.projects,
                    nowMillis = nowMillis,
                    hideOverdue = hideOverdue,
                    aiEnabled = true
                )
            }
        }
    }

    val insight = if (onRequestRefresh != null) cachedInsight else localInsight
    val recommendedItem = remember(insight?.recommendedItemId, data.workItems) {
        insight?.recommendedItemId?.let { recId ->
            data.workItems.firstOrNull { it.id == recId }
        }
    }

    val cardShape = cardShapeForGroup(
        position = CardGroupPosition.SINGLE,
        connected = connectedCards,
        standardCornerRadius = density.cardCornerRadius
    )

    Card(
        shape = cardShape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = modifier
            .fillMaxWidth()
            .testTag("today_workload_briefing_card")
    ) {
        if (insight == null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(density.cardPadding),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val useShimmer = LocalVisualEffectsConfig.current.shimmerLoading
                if (isLoading && useShimmer) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    BriefingShimmerPlaceholder(modifier = Modifier.weight(1f))
                } else {
                    if (isLoading) {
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
                    Text(
                        text = "Checking today…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            val refreshInset = (density.cardPadding - 14.dp).coerceAtLeast(0.dp)
            Box(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(density.cardPadding),
                    verticalArrangement = Arrangement.spacedBy(density.cardVerticalSpacing)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(end = 36.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = insight.headline,
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Text(
                        text = insight.rationale,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (recommendedItem != null) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FilledTonalButton(
                                onClick = {
                                    haptics.confirm()
                                    onStartRecommended(recommendedItem)
                                },
                                shape = SplitPillStartShape,
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                modifier = Modifier
                                    .height(42.dp)
                                    .testTag("today_briefing_start_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = "Start",
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                            FilledTonalButton(
                                onClick = {
                                    haptics.select()
                                    onInspectRecommended(recommendedItem)
                                },
                                shape = SplitPillEndShape,
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    contentColor = MaterialTheme.colorScheme.onSurface
                                ),
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                modifier = Modifier.height(42.dp)
                            ) {
                                Text("Details", style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }

                IconButton(
                    onClick = {
                        haptics.select()
                        if (onRequestRefresh != null) {
                            onRequestRefresh(true)
                        } else {
                            localRefreshNonce++
                        }
                    },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = refreshInset, end = refreshInset)
                        .size(48.dp)
                        .testTag("today_briefing_refresh_button")
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(14.dp),
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Refresh suggestion",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun TodayProgressCard(
    data: DashboardData,
    nowMillis: Long,
    modifier: Modifier = Modifier
) {
    val summary = remember(data.workItems, nowMillis) {
        TodayProgressCalculator.compute(
            workItems = data.workItems.map { it.toShared() },
            nowMillis = nowMillis
        )
    }

    val density = LocalPulseDensity.current
    val connectedCards = LocalConnectedListCards.current
    val darkTheme = LocalIsDarkTheme.current
    val mintTone = if (darkTheme) DarkMintTertiary else MintTertiary
    val heroBg = lerp(
        MaterialTheme.colorScheme.surfaceContainer,
        MaterialTheme.colorScheme.primaryContainer,
        if (darkTheme) 0.36f else 0.48f
    )
    Card(
        shape = cardShapeForGroup(
            position = CardGroupPosition.SINGLE,
            connected = connectedCards,
            standardCornerRadius = density.cardCornerRadius
        ),
        colors = CardDefaults.cardColors(
            containerColor = heroBg,
            contentColor = MaterialTheme.colorScheme.onSurface
        ),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(density.cardPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                val trackColor = MaterialTheme.colorScheme.surface.copy(alpha = if (darkTheme) 0.45f else 0.65f)
                if (LocalVisualEffectsConfig.current.glowProgressRings) {
                    GlowingProgressRing(
                        progress = summary.completionRatio,
                        color = mintTone,
                        trackColor = trackColor,
                        strokeWidth = 7.dp,
                        modifier = Modifier
                            .size(72.dp)
                            .testTag("today_progress_glow_ring")
                    )
                } else {
                    CircularWavyProgressIndicator(
                        progress = { summary.completionRatio },
                        modifier = Modifier.size(72.dp),
                        color = mintTone,
                        trackColor = trackColor
                    )
                }
                Text(
                    text = "${(summary.completionRatio * 100).toInt()}%",
                    style = CondensedStatStyle.scaledBy(LocalPulseFontScale.current)
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text("Progress", style = MaterialTheme.typography.titleMedium)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StatMiniPill(Icons.Rounded.CheckCircle, "${summary.doneCount}/${summary.totalCount} done")
                    StatMiniPill(Icons.Rounded.Timer, "${TimeFormatting.formatMinutesCompact(summary.plannedMinutesLeft)} left")
                }
                Text(
                    text = if (summary.totalCount == 0) {
                        "${data.projects.size} projects"
                    } else {
                        "${TimeFormatting.formatMinutesCompact(summary.focusedTodayMinutes)} focused • ${data.projects.size} projects"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun StatMiniPill(icon: ImageVector, label: String) {
    Surface(
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary)
            Text(label, style = MaterialTheme.typography.labelSmall)
        }
    }
}

package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfo
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.WorkItem
import com.example.data.toShared
import com.example.shared.SharedTimeFormatting
import com.example.shared.SharedWorkspaceFilter
import com.example.ui.DashboardData
import com.example.ui.TimeFormatting
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.PausedSessionContinueBar
import com.example.ui.components.PulseModalBottomSheet
import com.example.ui.components.PulsePullToRefreshBox
import com.example.ui.components.WorkItemExpressiveCard
import com.example.ui.components.rememberExpressiveHaptics
import com.example.ui.computeFocusAdaptiveMetrics
import com.example.ui.isFocusHeightMediumOrLarger
import com.example.ui.isFocusWidthExpandedOrLarger
import com.example.ui.theme.CardGroupPosition
import com.example.ui.theme.LocalConnectedListCards
import com.example.ui.theme.LocalPulseDensity
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs

private const val PHONE_SCHEDULE_HORIZON_DAYS = 730

private sealed interface ScheduleFeedRow {
    val key: String
    val dayStartMillis: Long

    data class DayHeader(
        val dayOffset: Int,
        override val dayStartMillis: Long,
        val itemCount: Int,
        val totalMinutes: Long
    ) : ScheduleFeedRow {
        override val key: String = "day_hdr_$dayStartMillis"
    }

    data class ItemCard(
        override val dayStartMillis: Long,
        val workItem: WorkItem,
        val cardPosition: CardGroupPosition = CardGroupPosition.SINGLE
    ) : ScheduleFeedRow {
        override val key: String = "sched_item_${dayStartMillis}_${workItem.id}"
    }
}

private data class CalendarDayCell(
    val dayStartMillis: Long,
    val dayOfMonth: Int,
    val monthShortLabel: String?,
    val inDisplayedMonth: Boolean,
    val withinHorizon: Boolean
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ScheduleScreen(
    data: DashboardData,
    nowMillis: Long,
    keepOverdueOnOriginalDate: Boolean = false,
    onStartOrPauseItem: (WorkItem) -> Unit,
    onAdvancePhase: (WorkItem) -> Unit,
    onCompleteItem: (WorkItem) -> Unit,
    onReopenItem: (WorkItem) -> Unit,
    onInspectItem: (WorkItem) -> Unit,
    onEditItem: (WorkItem) -> Unit,
    onPostponeItem: (WorkItem) -> Unit,
    onDuplicateItem: (WorkItem) -> Unit,
    onDeleteItem: (WorkItem) -> Unit,
    onAddWorkItem: () -> Unit,
    onContinueToday: ((WorkItem) -> Unit)? = null,
    onMoveToTomorrow: ((WorkItem) -> Unit)? = null,
    onResetSession: ((WorkItem) -> Unit)? = null,
    isRefreshing: Boolean = false,
    onRefresh: (() -> Unit)? = null,
    onFabExpandedChange: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val haptics = rememberExpressiveHaptics()
    val density = LocalPulseDensity.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    val startOfTodayMillis = remember(nowMillis) {
        SharedTimeFormatting.startOfDayOffsetMillis(0, nowMillis)
    }
    val horizonEndMillis = remember(startOfTodayMillis) {
        SharedTimeFormatting.startOfDayOffsetMillis(PHONE_SCHEDULE_HORIZON_DAYS - 1, startOfTodayMillis)
    }

    val timeline = remember(data.workItems, nowMillis, keepOverdueOnOriginalDate) {
        SharedWorkspaceFilter.buildContinuousScheduleTimeline(
            activeWorkItems = data.workItems.map { it.toShared() },
            nowMillis = nowMillis,
            horizonDays = PHONE_SCHEDULE_HORIZON_DAYS,
            keepOverdueOnOriginalDate = keepOverdueOnOriginalDate
        )
    }
    val timelineStartMillis = remember(timeline, startOfTodayMillis) {
        timeline.days.firstOrNull()?.dayStartMillis ?: startOfTodayMillis
    }
    val itemById = remember(data.workItems) { data.workItems.associateBy { it.id } }

    val connectedCards = LocalConnectedListCards.current
    val configuration = LocalConfiguration.current
    val adaptiveInfo = currentWindowAdaptiveInfo()

    val (feedRows, dayIndexMap) = remember(timeline, itemById) {
        val rows = ArrayList<ScheduleFeedRow>(timeline.days.size + data.workItems.size)
        val idxMap = HashMap<Long, Int>(timeline.days.size * 2)
        for (day in timeline.days) {
            idxMap[day.dayStartMillis] = rows.size
            val dayWorkItems = day.items.mapNotNull { itemById[it.id] }
            rows += ScheduleFeedRow.DayHeader(
                dayOffset = day.dayOffset,
                dayStartMillis = day.dayStartMillis,
                itemCount = dayWorkItems.size,
                totalMinutes = dayWorkItems.sumOf { it.totalPomodoroMinutes }
            )
            dayWorkItems.forEachIndexed { itemIdx, wi ->
                rows += ScheduleFeedRow.ItemCard(
                    dayStartMillis = day.dayStartMillis,
                    workItem = wi,
                    cardPosition = CardGroupPosition.forIndex(itemIdx, dayWorkItems.size)
                )
            }
        }
        rows to idxMap
    }

    val sharedWorkItems = remember(data.workItems) { data.workItems.map { it.toShared() } }
    val todayAgenda = remember(sharedWorkItems, nowMillis) {
        SharedWorkspaceFilter.buildTodayAgenda(
            activeWorkItems = sharedWorkItems,
            nowMillis = nowMillis
        )
    }
    val rawOverdueItems = remember(todayAgenda, itemById) {
        todayAgenda.overdueItems.mapNotNull { itemById[it.id] }
    }
    val overdueItems = remember(rawOverdueItems, keepOverdueOnOriginalDate) {
        if (keepOverdueOnOriginalDate) emptyList() else rawOverdueItems
    }
    val unscheduledItems = remember(timeline.unscheduledBacklog, itemById) {
        timeline.unscheduledBacklog.mapNotNull { itemById[it.id] }
    }
    val beyondHorizonItems = remember(timeline.beyondHorizonItems, itemById) {
        timeline.beyondHorizonItems.mapNotNull { itemById[it.id] }
    }
    val unscheduledAndLaterItems = remember(unscheduledItems, beyondHorizonItems) {
        unscheduledItems + beyondHorizonItems
    }
    val inProgressItems = remember(sharedWorkItems, nowMillis, itemById) {
        SharedWorkspaceFilter.buildInProgressOutsideToday(
            activeWorkItems = sharedWorkItems,
            nowMillis = nowMillis
        ).mapNotNull { itemById[it.id] }
    }
    val attentionCount = overdueItems.size + inProgressItems.size + unscheduledAndLaterItems.size
    val attentionSubtitle = remember(overdueItems.size, inProgressItems.size, unscheduledAndLaterItems.size, keepOverdueOnOriginalDate) {
        when {
            attentionCount == 0 ->
                if (keepOverdueOnOriginalDate) "No unscheduled tasks" else "Nothing overdue"
            else -> buildList {
                if (overdueItems.isNotEmpty()) add("${overdueItems.size} overdue")
                if (inProgressItems.isNotEmpty()) add("${inProgressItems.size} in progress")
                if (unscheduledAndLaterItems.isNotEmpty()) add("${unscheduledAndLaterItems.size} unscheduled")
            }.joinToString(" • ")
        }
    }

    var selectedDayMillis by rememberSaveable { mutableStateOf(startOfTodayMillis) }
    var displayedMonthStartMillis by rememberSaveable {
        mutableStateOf(monthStartMillisFor(startOfTodayMillis))
    }
    var isProgrammaticScroll by remember { mutableStateOf(false) }
    var showUnscheduledSheet by remember { mutableStateOf(false) }

    // Keep Today centered when Schedule opens or overdue-history mode / midnight changes
    LaunchedEffect(startOfTodayMillis, keepOverdueOnOriginalDate) {
        val todayListIndex = dayIndexMap[startOfTodayMillis] ?: 0
        isProgrammaticScroll = true
        try {
            selectedDayMillis = startOfTodayMillis
            displayedMonthStartMillis = monthStartMillisFor(startOfTodayMillis)
            listState.scrollToItem(todayListIndex)
        } finally {
            isProgrammaticScroll = false
        }
    }

    // Keep selectedDayMillis within current timeline bounds
    LaunchedEffect(timelineStartMillis, startOfTodayMillis, horizonEndMillis) {
        if (selectedDayMillis < timelineStartMillis || selectedDayMillis > horizonEndMillis) {
            selectedDayMillis = startOfTodayMillis
            displayedMonthStartMillis = monthStartMillisFor(startOfTodayMillis)
        }
    }

    val isAtTop by remember(dayIndexMap, startOfTodayMillis) {
        derivedStateOf {
            val todayIdx = dayIndexMap[startOfTodayMillis] ?: 0
            listState.firstVisibleItemIndex <= todayIdx && listState.firstVisibleItemScrollOffset < 120
        }
    }
    LaunchedEffect(isAtTop) {
        onFabExpandedChange(isAtTop)
    }

    // List scroll -> Calendar selection sync (ignores programmatic jumps)
    LaunchedEffect(feedRows) {
        snapshotFlow { listState.firstVisibleItemIndex to listState.isScrollInProgress }
            .distinctUntilChanged()
            .collect { (firstIdx, scrolling) ->
                if (!isProgrammaticScroll && (scrolling || firstIdx >= 0)) {
                    val rowDay = feedRows.getOrNull(firstIdx)?.dayStartMillis
                    if (rowDay != null && rowDay != selectedDayMillis && listState.isScrollInProgress) {
                        selectedDayMillis = rowDay
                        displayedMonthStartMillis = monthStartMillisFor(rowDay)
                    }
                }
            }
    }

    val scrollToDay: (Long) -> Unit = { targetDayStart ->
        val clamped = targetDayStart.coerceIn(timelineStartMillis, horizonEndMillis)
        selectedDayMillis = clamped
        displayedMonthStartMillis = monthStartMillisFor(clamped)
        val targetIndex = dayIndexMap[clamped] ?: 0
        scope.launch {
            isProgrammaticScroll = true
            try {
                listState.animateScrollToItem(targetIndex)
            } finally {
                isProgrammaticScroll = false
            }
        }
    }

    val stepWeek: (Int) -> Unit = { deltaWeeks ->
        val nextDay = stepScheduleWeekMillis(
            currentDayMillis = selectedDayMillis,
            deltaWeeks = deltaWeeks,
            minDayMillis = timelineStartMillis,
            horizonEndMillis = horizonEndMillis
        )
        if (nextDay != selectedDayMillis) {
            haptics.select()
            scrollToDay(nextDay)
        }
    }

    val stepMonth: (Int) -> Unit = { deltaMonths ->
        val nextMonth = stepScheduleMonthMillis(
            displayedMonthStartMillis = displayedMonthStartMillis,
            deltaMonths = deltaMonths,
            minDayMillis = timelineStartMillis,
            horizonEndMillis = horizonEndMillis
        )
        if (nextMonth != displayedMonthStartMillis) {
            haptics.select()
            displayedMonthStartMillis = nextMonth
        }
    }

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

        var isCalendarExpanded by rememberSaveable(isTabletSplit) { mutableStateOf(isTabletSplit) }
        val timelineSpacing = if (connectedCards) 2.dp else if (density.isCompact) 6.dp else 8.dp

        PulsePullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier.fillMaxSize()
        ) {
        if (isTabletSplit) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 20.dp)
                    .testTag("schedule_tablet_split"),
                horizontalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                Column(
                    modifier = Modifier
                        .weight(0.92f)
                        .widthIn(min = 300.dp, max = 420.dp)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState())
                        .padding(top = density.screenTopPadding, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Card(
                        shape = RoundedCornerShape(density.cardCornerRadius),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        IntegratedScheduleCalendar(
                            displayedMonthStartMillis = displayedMonthStartMillis,
                            selectedDayMillis = selectedDayMillis,
                            startOfTodayMillis = startOfTodayMillis,
                            minDayMillis = timelineStartMillis,
                            horizonEndMillis = horizonEndMillis,
                            dottedDayStarts = timeline.dottedDayStarts,
                            isExpanded = isCalendarExpanded,
                            unscheduledCount = attentionCount,
                            showDivider = false,
                            showBacklogBadge = false,
                            onToggleExpanded = {
                                haptics.select()
                                isCalendarExpanded = !isCalendarExpanded
                            },
                            onSetExpanded = { next ->
                                if (isCalendarExpanded != next) {
                                    haptics.select()
                                    isCalendarExpanded = next
                                }
                            },
                            onStepMonth = stepMonth,
                            onStepWeek = stepWeek,
                            onSelectDay = { dayStart ->
                                haptics.select()
                                scrollToDay(dayStart)
                            },
                            onJumpToday = {
                                haptics.confirm()
                                scrollToDay(startOfTodayMillis)
                            },
                            onOpenUnscheduled = {}
                        )
                    }

                    // Tablet Overdue & Unscheduled attention panel
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("schedule_attention_panel_header"),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (keepOverdueOnOriginalDate) "Unscheduled" else "Overdue & Unscheduled",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = attentionSubtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (overdueItems.isNotEmpty()) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                        TextButton(
                            onClick = {
                                haptics.select()
                                onAddWorkItem()
                            },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Add")
                        }
                    }

                    if (overdueItems.isNotEmpty()) {
                        Text(
                            text = "Overdue (${overdueItems.size})",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.error
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(if (connectedCards) 2.dp else 8.dp)) {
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

                    if (inProgressItems.isNotEmpty()) {
                        Text(
                            text = "In progress (${inProgressItems.size})",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.tertiary
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            inProgressItems.forEachIndexed { idx, item ->
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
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
                                        cardPosition = CardGroupPosition.forIndex(idx, inProgressItems.size)
                                    )
                                    if (onResetSession != null) {
                                        PausedSessionContinueBar(
                                            onContinueToday = { onContinueToday?.invoke(item) },
                                            onMoveToTomorrow = { onMoveToTomorrow?.invoke(item) },
                                            onResetSession = { onResetSession(item) },
                                            showDateActions = onContinueToday != null && onMoveToTomorrow != null,
                                            testTagPrefix = "paused_${item.id}"
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (unscheduledAndLaterItems.isNotEmpty()) {
                        Text(
                            text = "Unscheduled (${unscheduledAndLaterItems.size})",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(if (connectedCards) 2.dp else 8.dp)) {
                            unscheduledAndLaterItems.forEachIndexed { idx, item ->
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
                                    cardPosition = CardGroupPosition.forIndex(idx, unscheduledAndLaterItems.size)
                                )
                            }
                        }
                    }

                    if (attentionCount == 0) {
                        EmptyStateCard(
                            title = "All caught up",
                            subtitle = "No overdue or unscheduled tasks."
                        )
                    }
                }

                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .weight(1.28f)
                        .fillMaxHeight()
                        .testTag("schedule_continuous_list"),
                    contentPadding = PaddingValues(top = density.screenTopPadding, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(timelineSpacing)
                ) {
                    items(
                        items = feedRows,
                        key = { it.key },
                        contentType = { row ->
                            when (row) {
                                is ScheduleFeedRow.DayHeader -> if (row.itemCount > 0) 0 else 1
                                is ScheduleFeedRow.ItemCard -> 2
                            }
                        }
                    ) { row ->
                        when (row) {
                            is ScheduleFeedRow.DayHeader -> {
                                ContinuousDayHeader(
                                    dayOffset = row.dayOffset,
                                    dayStartMillis = row.dayStartMillis,
                                    itemCount = row.itemCount,
                                    totalMinutes = row.totalMinutes,
                                    isSelected = row.dayStartMillis == selectedDayMillis
                                )
                            }
                            is ScheduleFeedRow.ItemCard -> {
                                WorkItemExpressiveCard(
                                    item = row.workItem,
                                    project = data.projectFor(row.workItem.projectId),
                                    nowMillis = nowMillis,
                                    onStartOrPause = { onStartOrPauseItem(row.workItem) },
                                    onToggleComplete = { onCompleteItem(row.workItem) },
                                    onClick = { onInspectItem(row.workItem) },
                                    onEdit = { onEditItem(row.workItem) },
                                    onAdvancePhase = { onAdvancePhase(row.workItem) },
                                    onPostpone = { onPostponeItem(row.workItem) },
                                    onDuplicate = { onDuplicateItem(row.workItem) },
                                    onDelete = { onDeleteItem(row.workItem) },
                                    cardPosition = row.cardPosition
                                )
                            }
                        }
                    }
                }
            }
        } else if (isPhoneLandscape) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp)
                    .testTag("schedule_phone_landscape_split"),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(
                    modifier = Modifier
                        .weight(0.44f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState())
                        .padding(top = 4.dp, bottom = 80.dp)
                ) {
                    Card(
                        shape = RoundedCornerShape(density.cardCornerRadius),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        IntegratedScheduleCalendar(
                            displayedMonthStartMillis = displayedMonthStartMillis,
                            selectedDayMillis = selectedDayMillis,
                            startOfTodayMillis = startOfTodayMillis,
                            minDayMillis = timelineStartMillis,
                            horizonEndMillis = horizonEndMillis,
                            dottedDayStarts = timeline.dottedDayStarts,
                            isExpanded = isCalendarExpanded,
                            unscheduledCount = attentionCount,
                            showDivider = false,
                            showBacklogBadge = true,
                            onToggleExpanded = {
                                haptics.select()
                                isCalendarExpanded = !isCalendarExpanded
                            },
                            onSetExpanded = { next ->
                                if (isCalendarExpanded != next) {
                                    haptics.select()
                                    isCalendarExpanded = next
                                }
                            },
                            onStepMonth = stepMonth,
                            onStepWeek = stepWeek,
                            onSelectDay = { dayStart ->
                                haptics.select()
                                scrollToDay(dayStart)
                            },
                            onJumpToday = {
                                haptics.confirm()
                                scrollToDay(startOfTodayMillis)
                            },
                            onOpenUnscheduled = {
                                haptics.select()
                                showUnscheduledSheet = true
                            }
                        )
                    }
                }

                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .weight(0.56f)
                        .fillMaxHeight()
                        .testTag("schedule_continuous_list"),
                    contentPadding = PaddingValues(top = 4.dp, bottom = 88.dp),
                    verticalArrangement = Arrangement.spacedBy(timelineSpacing)
                ) {
                    items(
                        items = feedRows,
                        key = { it.key },
                        contentType = { row ->
                            when (row) {
                                is ScheduleFeedRow.DayHeader -> if (row.itemCount > 0) 0 else 1
                                is ScheduleFeedRow.ItemCard -> 2
                            }
                        }
                    ) { row ->
                        when (row) {
                            is ScheduleFeedRow.DayHeader -> {
                                ContinuousDayHeader(
                                    dayOffset = row.dayOffset,
                                    dayStartMillis = row.dayStartMillis,
                                    itemCount = row.itemCount,
                                    totalMinutes = row.totalMinutes,
                                    isSelected = row.dayStartMillis == selectedDayMillis
                                )
                            }
                            is ScheduleFeedRow.ItemCard -> {
                                WorkItemExpressiveCard(
                                    item = row.workItem,
                                    project = data.projectFor(row.workItem.projectId),
                                    nowMillis = nowMillis,
                                    onStartOrPause = { onStartOrPauseItem(row.workItem) },
                                    onToggleComplete = { onCompleteItem(row.workItem) },
                                    onClick = { onInspectItem(row.workItem) },
                                    onEdit = { onEditItem(row.workItem) },
                                    onAdvancePhase = { onAdvancePhase(row.workItem) },
                                    onPostpone = { onPostponeItem(row.workItem) },
                                    onDuplicate = { onDuplicateItem(row.workItem) },
                                    onDelete = { onDeleteItem(row.workItem) },
                                    compactMetadata = true,
                                    cardPosition = row.cardPosition
                                )
                            }
                        }
                    }
                }
            }
        } else {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.TopCenter
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 840.dp)
                        .fillMaxSize()
                ) {
                    IntegratedScheduleCalendar(
                        displayedMonthStartMillis = displayedMonthStartMillis,
                        selectedDayMillis = selectedDayMillis,
                        startOfTodayMillis = startOfTodayMillis,
                        minDayMillis = timelineStartMillis,
                        horizonEndMillis = horizonEndMillis,
                        dottedDayStarts = timeline.dottedDayStarts,
                        isExpanded = isCalendarExpanded,
                        unscheduledCount = attentionCount,
                        onToggleExpanded = {
                            haptics.select()
                            isCalendarExpanded = !isCalendarExpanded
                        },
                        onSetExpanded = { next ->
                            if (isCalendarExpanded != next) {
                                haptics.select()
                                isCalendarExpanded = next
                            }
                        },
                        onStepMonth = stepMonth,
                        onStepWeek = stepWeek,
                        onSelectDay = { dayStart ->
                            haptics.select()
                            scrollToDay(dayStart)
                        },
                        onJumpToday = {
                            haptics.confirm()
                            scrollToDay(startOfTodayMillis)
                        },
                        onOpenUnscheduled = {
                            haptics.select()
                            showUnscheduledSheet = true
                        }
                    )

                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .testTag("schedule_continuous_list"),
                        contentPadding = PaddingValues(
                            start = density.screenHorizontalPadding,
                            end = density.screenHorizontalPadding,
                            top = density.screenTopPadding,
                            bottom = 132.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(timelineSpacing)
                    ) {
                        items(
                            items = feedRows,
                            key = { it.key },
                            contentType = { row ->
                                when (row) {
                                    is ScheduleFeedRow.DayHeader -> if (row.itemCount > 0) 0 else 1
                                    is ScheduleFeedRow.ItemCard -> 2
                                }
                            }
                        ) { row ->
                            when (row) {
                                is ScheduleFeedRow.DayHeader -> {
                                    ContinuousDayHeader(
                                        dayOffset = row.dayOffset,
                                        dayStartMillis = row.dayStartMillis,
                                        itemCount = row.itemCount,
                                        totalMinutes = row.totalMinutes,
                                        isSelected = row.dayStartMillis == selectedDayMillis
                                    )
                                }
                                is ScheduleFeedRow.ItemCard -> {
                                    WorkItemExpressiveCard(
                                        item = row.workItem,
                                        project = data.projectFor(row.workItem.projectId),
                                        nowMillis = nowMillis,
                                        onStartOrPause = { onStartOrPauseItem(row.workItem) },
                                        onToggleComplete = { onCompleteItem(row.workItem) },
                                        onClick = { onInspectItem(row.workItem) },
                                        onEdit = { onEditItem(row.workItem) },
                                        onAdvancePhase = { onAdvancePhase(row.workItem) },
                                        onPostpone = { onPostponeItem(row.workItem) },
                                        onDuplicate = { onDuplicateItem(row.workItem) },
                                        onDelete = { onDeleteItem(row.workItem) },
                                        cardPosition = row.cardPosition
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        }
    }

    if (showUnscheduledSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        PulseModalBottomSheet(
            onDismissRequest = { showUnscheduledSheet = false },
            sheetState = sheetState,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 24.dp)
                    .navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = if (keepOverdueOnOriginalDate) "Unscheduled" else "Overdue & Unscheduled",
                            style = MaterialTheme.typography.headlineSmall
                        )
                        Text(
                            text = attentionSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (overdueItems.isNotEmpty()) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                    TextButton(
                        onClick = {
                            showUnscheduledSheet = false
                            onAddWorkItem()
                        },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Add")
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (overdueItems.isNotEmpty()) {
                        item {
                            Text(
                                text = "Overdue (${overdueItems.size})",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                        items(overdueItems, key = { "sheet_overdue_${it.id}" }) { item ->
                            WorkItemExpressiveCard(
                                item = item,
                                project = data.projectFor(item.projectId),
                                nowMillis = nowMillis,
                                onStartOrPause = { onStartOrPauseItem(item) },
                                onToggleComplete = { onCompleteItem(item) },
                                onClick = {
                                    showUnscheduledSheet = false
                                    onInspectItem(item)
                                },
                                onEdit = {
                                    showUnscheduledSheet = false
                                    onEditItem(item)
                                },
                                onAdvancePhase = { onAdvancePhase(item) },
                                onPostpone = { onPostponeItem(item) },
                                onDuplicate = { onDuplicateItem(item) },
                                onDelete = {
                                    showUnscheduledSheet = false
                                    onDeleteItem(item)
                                }
                            )
                        }
                    }

                    if (inProgressItems.isNotEmpty()) {
                        item {
                            Text(
                                text = "In progress (${inProgressItems.size})",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.tertiary
                            )
                        }
                        items(inProgressItems, key = { "sheet_in_progress_${it.id}" }) { item ->
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                WorkItemExpressiveCard(
                                    item = item,
                                    project = data.projectFor(item.projectId),
                                    nowMillis = nowMillis,
                                    onStartOrPause = { onStartOrPauseItem(item) },
                                    onToggleComplete = { onCompleteItem(item) },
                                    onClick = {
                                        showUnscheduledSheet = false
                                        onInspectItem(item)
                                    },
                                    onEdit = {
                                        showUnscheduledSheet = false
                                        onEditItem(item)
                                    },
                                    onAdvancePhase = { onAdvancePhase(item) },
                                    onPostpone = { onPostponeItem(item) },
                                    onDuplicate = { onDuplicateItem(item) },
                                    onDelete = {
                                        showUnscheduledSheet = false
                                        onDeleteItem(item)
                                    }
                                )
                                if (onResetSession != null) {
                                    PausedSessionContinueBar(
                                        onContinueToday = { onContinueToday?.invoke(item) },
                                        onMoveToTomorrow = { onMoveToTomorrow?.invoke(item) },
                                        onResetSession = { onResetSession(item) },
                                        showDateActions = onContinueToday != null && onMoveToTomorrow != null,
                                        testTagPrefix = "paused_sheet_${item.id}"
                                    )
                                }
                            }
                        }
                    }

                    if (unscheduledAndLaterItems.isNotEmpty()) {
                        item {
                            Text(
                                text = "Unscheduled (${unscheduledAndLaterItems.size})",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        items(unscheduledAndLaterItems, key = { "backlog_${it.id}" }) { item ->
                            WorkItemExpressiveCard(
                                item = item,
                                project = data.projectFor(item.projectId),
                                nowMillis = nowMillis,
                                onStartOrPause = { onStartOrPauseItem(item) },
                                onToggleComplete = { onCompleteItem(item) },
                                onClick = {
                                    showUnscheduledSheet = false
                                    onInspectItem(item)
                                },
                                onEdit = {
                                    showUnscheduledSheet = false
                                    onEditItem(item)
                                },
                                onAdvancePhase = { onAdvancePhase(item) },
                                onPostpone = { onPostponeItem(item) },
                                onDuplicate = { onDuplicateItem(item) },
                                onDelete = {
                                    showUnscheduledSheet = false
                                    onDeleteItem(item)
                                }
                            )
                        }
                    }

                    if (attentionCount == 0) {
                        item {
                            EmptyStateCard(
                                title = "All caught up",
                                subtitle = "No overdue or unscheduled work items right now."
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun IntegratedScheduleCalendar(
    displayedMonthStartMillis: Long,
    selectedDayMillis: Long,
    startOfTodayMillis: Long,
    minDayMillis: Long,
    horizonEndMillis: Long,
    dottedDayStarts: Set<Long>,
    isExpanded: Boolean,
    unscheduledCount: Int,
    showDivider: Boolean = true,
    showBacklogBadge: Boolean = true,
    onToggleExpanded: () -> Unit,
    onSetExpanded: (Boolean) -> Unit,
    onStepMonth: (Int) -> Unit,
    onStepWeek: (Int) -> Unit,
    onSelectDay: (Long) -> Unit,
    onJumpToday: () -> Unit,
    onOpenUnscheduled: () -> Unit
) {
    val monthTitle = remember(displayedMonthStartMillis) {
        SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(Date(displayedMonthStartMillis))
    }

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize()
            .pointerInput(isExpanded, displayedMonthStartMillis, selectedDayMillis, minDayMillis, horizonEndMillis) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    var totalDx = 0f
                    var totalDy = 0f
                    var lockedAxis: Orientation? = null
                    val touchSlop = viewConfiguration.touchSlop
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        val delta = change.position - change.previousPosition
                        totalDx += delta.x
                        totalDy += delta.y
                        if (lockedAxis == null) {
                            if (abs(totalDx) > touchSlop || abs(totalDy) > touchSlop) {
                                lockedAxis = if (abs(totalDx) >= abs(totalDy)) {
                                    Orientation.Horizontal
                                } else {
                                    Orientation.Vertical
                                }
                            }
                        }
                        if (lockedAxis != null) {
                            change.consume()
                        }
                    }
                    when (lockedAxis) {
                        Orientation.Horizontal -> {
                            if (abs(totalDx) > 40f) {
                                val delta = if (totalDx < 0f) 1 else -1
                                if (isExpanded) {
                                    onStepMonth(delta)
                                } else {
                                    onStepWeek(delta)
                                }
                            }
                        }
                        Orientation.Vertical -> {
                            if (totalDy > 32f) {
                                onSetExpanded(true)
                            } else if (totalDy < -32f) {
                                onSetExpanded(false)
                            }
                        }
                        null -> Unit
                    }
                }
            }
            .testTag("schedule_calendar_container")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp)
                .padding(top = 6.dp, bottom = 4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(onClick = onToggleExpanded)
                        .minimumInteractiveComponentSize()
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                        .testTag("schedule_calendar_expand_toggle"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = monthTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Icon(
                        imageVector = if (isExpanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                        contentDescription = if (isExpanded) "Collapse month calendar" else "Expand month calendar",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    if (showBacklogBadge && unscheduledCount > 0) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .clickable(onClick = onOpenUnscheduled)
                                .testTag("schedule_backlog_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Rounded.Inbox, contentDescription = null, modifier = Modifier.size(14.dp))
                                Text("$unscheduledCount", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }

                    if (isExpanded) {
                        val canGoPrev = displayedMonthStartMillis > monthStartMillisFor(minDayMillis)
                        val canGoNext = displayedMonthStartMillis < monthStartMillisFor(horizonEndMillis)
                        IconButton(
                            onClick = { onStepMonth(-1) },
                            enabled = canGoPrev,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("schedule_prev_month_button")
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Previous month")
                        }
                        IconButton(
                            onClick = { onStepMonth(1) },
                            enabled = canGoNext,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("schedule_next_month_button")
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Next month")
                        }
                    }

                    val isNotOnToday = selectedDayMillis != startOfTodayMillis
                    IconButton(
                        onClick = onJumpToday,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("schedule_jump_today_button")
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (isNotOnToday) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = if (isNotOnToday) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Today,
                                contentDescription = "Jump to Today",
                                modifier = Modifier
                                    .padding(6.dp)
                                    .size(20.dp)
                            )
                        }
                    }
                }
            }

            // Day-of-week header S M T W T F S
            val weekdayLabels = remember { listOf("S", "M", "T", "W", "T", "F", "S") }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 2.dp),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                weekdayLabels.forEach { label ->
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            AnimatedContent(
                targetState = isExpanded,
                transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(150)) },
                label = "schedule_calendar_mode"
            ) { expanded ->
                if (!expanded) {
                    val weekCells = remember(selectedDayMillis, minDayMillis, horizonEndMillis) {
                        buildWeekCellsFor(selectedDayMillis, minDayMillis, horizonEndMillis)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        weekCells.forEach { cell ->
                            CalendarDayItem(
                                cell = cell,
                                isSelected = cell.dayStartMillis == selectedDayMillis,
                                isToday = cell.dayStartMillis == startOfTodayMillis,
                                hasTaskDot = cell.dayStartMillis in dottedDayStarts,
                                showMonthTag = cell.monthShortLabel != null,
                                onClick = { if (cell.withinHorizon) onSelectDay(cell.dayStartMillis) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                } else {
                    val monthWeeks = remember(displayedMonthStartMillis, minDayMillis, horizonEndMillis) {
                        buildMonthGridWeeks(displayedMonthStartMillis, minDayMillis, horizonEndMillis)
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        monthWeeks.forEach { week ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly
                            ) {
                                week.forEach { cell ->
                                    CalendarDayItem(
                                        cell = cell,
                                        isSelected = cell.dayStartMillis == selectedDayMillis,
                                        isToday = cell.dayStartMillis == startOfTodayMillis,
                                        hasTaskDot = cell.dayStartMillis in dottedDayStarts,
                                        showMonthTag = false,
                                        onClick = { if (cell.withinHorizon) onSelectDay(cell.dayStartMillis) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Drag handle indicator
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggleExpanded)
                    .padding(vertical = 6.dp)
                    .testTag("schedule_calendar_handle"),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .width(36.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.outlineVariant)
                )
            }

            if (showDivider) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
            }
        }
    }
}

@Composable
private fun CalendarDayItem(
    cell: CalendarDayCell,
    isSelected: Boolean,
    isToday: Boolean,
    hasTaskDot: Boolean,
    showMonthTag: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val contentAlpha = when {
        !cell.withinHorizon -> 0.35f
        !cell.inDisplayedMonth -> 0.55f
        else -> 1f
    }
    Column(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = cell.withinHorizon, onClick = onClick)
            .alpha(contentAlpha)
            .padding(vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        if (showMonthTag && cell.monthShortLabel != null) {
            Text(
                text = cell.monthShortLabel,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, lineHeight = 10.sp),
                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .then(
                    when {
                        isSelected -> Modifier.background(MaterialTheme.colorScheme.primary)
                        isToday -> Modifier
                            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f))
                            .border(1.5.dp, MaterialTheme.colorScheme.primary, CircleShape)
                        else -> Modifier
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = cell.dayOfMonth.toString(),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (isSelected || isToday || hasTaskDot) FontWeight.SemiBold else FontWeight.Normal,
                color = when {
                    isSelected -> MaterialTheme.colorScheme.onPrimary
                    isToday -> MaterialTheme.colorScheme.primary
                    else -> MaterialTheme.colorScheme.onSurface
                }
            )
        }
        Spacer(Modifier.height(2.dp))
        Box(
            modifier = Modifier
                .size(5.dp)
                .clip(CircleShape)
                .background(
                    if (hasTaskDot) {
                        if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primary.copy(alpha = 0.85f)
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0f)
                    }
                )
        )
    }
}

@Composable
private fun ContinuousDayHeader(
    dayOffset: Int,
    dayStartMillis: Long,
    itemCount: Int,
    totalMinutes: Long,
    isSelected: Boolean
) {
    val fullDateText = remember(dayOffset, dayStartMillis) {
        val dateStr = SimpleDateFormat("EEEE, MMM d yyyy", Locale.getDefault()).format(Date(dayStartMillis))
        when (dayOffset) {
            -1 -> "Yesterday • $dateStr"
            0 -> "Today • $dateStr"
            1 -> "Tomorrow • $dateStr"
            else -> dateStr
        }
    }
    val hasTasks = itemCount > 0
    val headerColor = when {
        hasTasks && dayOffset < 0 -> MaterialTheme.colorScheme.error
        hasTasks || dayOffset == 0 -> MaterialTheme.colorScheme.onSurface
        isSelected -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = if (hasTasks) 10.dp else 4.dp, bottom = if (hasTasks) 2.dp else 4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = fullDateText,
                style = if (hasTasks || dayOffset == 0) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyLarge,
                fontWeight = if (hasTasks || dayOffset == 0) FontWeight.SemiBold else FontWeight.Medium,
                color = headerColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (hasTasks && totalMinutes > 0L) {
                Text(
                    text = TimeFormatting.formatMinutesCompact(totalMinutes),
                    style = MaterialTheme.typography.labelLarge,
                    color = if (dayOffset < 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                )
            }
        }
        if (!hasTasks) {
            Spacer(Modifier.height(6.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f))
        }
    }
}

internal fun stepScheduleWeekMillis(
    currentDayMillis: Long,
    deltaWeeks: Int,
    minDayMillis: Long,
    horizonEndMillis: Long
): Long {
    val shifted = SharedTimeFormatting.startOfDayOffsetMillis(deltaWeeks * 7, currentDayMillis)
    return shifted.coerceIn(minDayMillis, horizonEndMillis)
}

internal fun stepScheduleMonthMillis(
    displayedMonthStartMillis: Long,
    deltaMonths: Int,
    minDayMillis: Long,
    horizonEndMillis: Long
): Long {
    val minMonth = monthStartMillisFor(minDayMillis)
    val maxMonth = monthStartMillisFor(horizonEndMillis)
    return shiftMonthStartMillis(displayedMonthStartMillis, deltaMonths).coerceIn(minMonth, maxMonth)
}

internal fun monthStartMillisFor(dayMillis: Long): Long {
    val cal = Calendar.getInstance().apply {
        timeInMillis = dayMillis
        set(Calendar.DAY_OF_MONTH, 1)
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    return cal.timeInMillis
}

internal fun shiftMonthStartMillis(monthStartMillis: Long, deltaMonths: Int): Long {
    val cal = Calendar.getInstance().apply {
        timeInMillis = monthStartMillis
        add(Calendar.MONTH, deltaMonths)
        set(Calendar.DAY_OF_MONTH, 1)
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    return cal.timeInMillis
}

private fun buildWeekCellsFor(
    anchorDayMillis: Long,
    minDayMillis: Long,
    horizonEndMillis: Long
): List<CalendarDayCell> {
    val cal = Calendar.getInstance().apply {
        timeInMillis = anchorDayMillis
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
        val dow = get(Calendar.DAY_OF_WEEK) // Sunday = 1
        add(Calendar.DAY_OF_YEAR, -(dow - Calendar.SUNDAY))
    }
    val anchorCal = Calendar.getInstance().apply { timeInMillis = anchorDayMillis }
    val targetMonth = anchorCal.get(Calendar.MONTH)
    val shortMonthFmt = SimpleDateFormat("MMM", Locale.getDefault())
    val cells = ArrayList<CalendarDayCell>(7)
    for (i in 0 until 7) {
        val ms = cal.timeInMillis
        val dom = cal.get(Calendar.DAY_OF_MONTH)
        val m = cal.get(Calendar.MONTH)
        cells += CalendarDayCell(
            dayStartMillis = ms,
            dayOfMonth = dom,
            monthShortLabel = if (dom == 1) shortMonthFmt.format(Date(ms)) else null,
            inDisplayedMonth = (m == targetMonth),
            withinHorizon = ms in minDayMillis..horizonEndMillis
        )
        cal.add(Calendar.DAY_OF_YEAR, 1)
    }
    return cells
}

private fun buildMonthGridWeeks(
    monthStartMillis: Long,
    minDayMillis: Long,
    horizonEndMillis: Long
): List<List<CalendarDayCell>> {
    val cal = Calendar.getInstance().apply {
        timeInMillis = monthStartMillis
        set(Calendar.DAY_OF_MONTH, 1)
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    val targetMonth = cal.get(Calendar.MONTH)
    val targetYear = cal.get(Calendar.YEAR)
    val leadingBlanks = cal.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY
    cal.add(Calendar.DAY_OF_YEAR, -leadingBlanks)

    val daysInMonth = Calendar.getInstance().apply { timeInMillis = monthStartMillis }
        .getActualMaximum(Calendar.DAY_OF_MONTH)
    val totalCells = leadingBlanks + daysInMonth
    val weekCount = ((totalCells + 6) / 7).coerceIn(4, 6)

    val weeks = ArrayList<List<CalendarDayCell>>(weekCount)
    for (w in 0 until weekCount) {
        val row = ArrayList<CalendarDayCell>(7)
        for (d in 0 until 7) {
            val ms = cal.timeInMillis
            val inMonth = cal.get(Calendar.MONTH) == targetMonth && cal.get(Calendar.YEAR) == targetYear
            row += CalendarDayCell(
                dayStartMillis = ms,
                dayOfMonth = cal.get(Calendar.DAY_OF_MONTH),
                monthShortLabel = null,
                inDisplayedMonth = inMonth,
                withinHorizon = ms in minDayMillis..horizonEndMillis
            )
            cal.add(Calendar.DAY_OF_YEAR, 1)
        }
        weeks += row
    }
    return weeks
}

package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.data.WorkItem
import com.example.data.toShared
import com.example.shared.SharedWorkspaceFilter
import com.example.ui.DashboardData
import com.example.ui.TimeFormatting
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.WorkItemExpressiveCard
import com.example.ui.components.bouncyPressScale
import com.example.ui.components.rememberExpressiveHaptics

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ScheduleScreen(
    data: DashboardData,
    nowMillis: Long,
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
    onFabExpandedChange: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val haptics = rememberExpressiveHaptics()
    val gridState = rememberLazyGridState()
    val isAtTop by remember {
        derivedStateOf {
            gridState.firstVisibleItemIndex == 0 && gridState.firstVisibleItemScrollOffset < 120
        }
    }
    LaunchedEffect(isAtTop) {
        onFabExpandedChange(isAtTop)
    }

    val upcoming = remember(data.workItems, nowMillis) {
        SharedWorkspaceFilter.buildUpcomingSchedule(
            activeWorkItems = data.workItems.map { it.toShared() },
            nowMillis = nowMillis
        )
    }
    val itemById = remember(data.workItems) { data.workItems.associateBy { it.id } }

    val futureDayBuckets = remember(upcoming, itemById) {
        upcoming.futureDayBuckets.map { bucket ->
            bucket.dayStartMillis to bucket.items.mapNotNull { itemById[it.id] }
        }.filter { it.second.isNotEmpty() }
    }
    val futureDeadlineUnscheduled = remember(upcoming, itemById) {
        upcoming.futureDeadlineUnscheduled.mapNotNull { itemById[it.id] }
    }
    val unscheduledBacklog = remember(upcoming, itemById) {
        upcoming.unscheduledBacklog.mapNotNull { itemById[it.id] }
    }

    val totalUpcomingItems = futureDayBuckets.sumOf { it.second.size } +
        futureDeadlineUnscheduled.size +
        unscheduledBacklog.size
    val totalPlannedMinutes = futureDayBuckets.sumOf { (_, list) -> list.sumOf { it.totalPomodoroMinutes } } +
        futureDeadlineUnscheduled.sumOf { it.totalPomodoroMinutes } +
        unscheduledBacklog.sumOf { it.totalPomodoroMinutes }

    LazyVerticalGrid(
        state = gridState,
        columns = GridCells.Adaptive(minSize = 330.dp),
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Card(
                shape = RoundedCornerShape(28.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Rounded.CalendarToday, contentDescription = null, modifier = Modifier.size(18.dp))
                            Text("Upcoming Timeline", style = MaterialTheme.typography.headlineSmall)
                        }
                        Text(
                            text = "$totalUpcomingItems upcoming items • ${TimeFormatting.formatMinutesCompact(totalPlannedMinutes)} with breaks",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    val addInteraction = remember { MutableInteractionSource() }
                    FilledTonalButton(
                        onClick = {
                            haptics.select()
                            onAddWorkItem()
                        },
                        shapes = ButtonDefaults.shapes(),
                        interactionSource = addInteraction,
                        modifier = Modifier
                            .height(48.dp)
                            .bouncyPressScale(addInteraction)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Schedule")
                    }
                }
            }
        }

        if (totalUpcomingItems == 0) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                EmptyStateCard(
                    title = "Nothing scheduled ahead",
                    subtitle = "Today's tasks live in the Today tab. Plan upcoming sessions here for tomorrow and beyond.",
                    actionLabel = "Schedule Work Item",
                    onAction = onAddWorkItem
                )
            }
        }

        futureDayBuckets.forEach { (dayStartMillis, dayItems) ->
            item(span = { GridItemSpan(maxLineSpan) }) {
                val dayLabel = TimeFormatting.formatRelativeDay(dayStartMillis, nowMillis)
                val mins = dayItems.sumOf { it.totalPomodoroMinutes }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(dayLabel, style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = TimeFormatting.formatMinutesCompact(mins),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
            items(dayItems, key = { "sched_${it.id}" }) { item ->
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
                    onDelete = { onDeleteItem(item) }
                )
            }
        }

        if (futureDeadlineUnscheduled.isNotEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Text(
                    text = "Upcoming Deadlines",
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }
            items(futureDeadlineUnscheduled, key = { "future_due_${it.id}" }) { item ->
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
                    onDelete = { onDeleteItem(item) }
                )
            }
        }

        if (unscheduledBacklog.isNotEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Text(
                    text = "Unscheduled Backlog",
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }
            items(unscheduledBacklog, key = { "unsched_${it.id}" }) { item ->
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
                    onDelete = { onDeleteItem(item) }
                )
            }
        }
    }
}

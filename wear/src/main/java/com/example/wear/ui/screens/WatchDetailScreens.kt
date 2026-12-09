package com.example.wear.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberOverscrollEffect
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PlayArrow
import com.example.wear.ui.icons.WatchSyncAndEditorIcons
import com.example.wear.ui.icons.WatchTimerAndNotificationIcons
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import android.text.format.DateFormat
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.items
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.material3.Button
import androidx.wear.compose.material3.ButtonDefaults
import androidx.wear.compose.material3.ButtonGroup
import androidx.wear.compose.material3.Card
import androidx.wear.compose.material3.CardDefaults
import androidx.wear.compose.material3.EdgeButton
import androidx.wear.compose.material3.FilledTonalButton
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.IconButton
import androidx.wear.compose.material3.IconButtonDefaults
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.lazy.rememberTransformationSpec
import androidx.wear.compose.material3.lazy.transformedHeight
import com.example.shared.SharedRecurrenceEngine
import com.example.shared.SharedTimeFormatting
import com.example.shared.SharedWorkItem
import com.example.wear.data.WatchDashboardData
import com.example.wear.data.WatchProjectColor
import com.example.wear.data.WatchProjectIcon
import com.example.wear.data.WatchWorkStatus
import com.example.wear.data.accentColor
import com.example.wear.data.priorityEnum
import com.example.wear.data.snapshot
import com.example.wear.data.statusEnum
import com.example.wear.ui.components.WatchDeadlineChip
import com.example.wear.ui.components.WatchDeleteConfirmDialog
import com.example.wear.ui.components.WatchPomodoroSlotStrip
import com.example.wear.ui.components.WatchProjectBadge
import com.example.wear.ui.components.WatchWorkItemCard
import com.example.wear.ui.components.rememberSurfaceTransformation
import com.example.wear.ui.theme.WatchBreakMintColor
import com.example.wear.ui.theme.WatchHeroSerifStyle
import com.example.wear.ui.theme.rememberWatchHaptics
import com.example.wear.ui.rememberNow
import com.example.wear.ui.LocalIs24HourFormat
import com.example.wear.ui.WatchListDefaults
import com.example.wear.ui.rememberRotaryFocusRequester
import com.example.wear.ui.rotaryScrollableList

private enum class WatchProjectFilter(val label: String) {
    ALL("All"),
    ACTIVE("Active"),
    DONE("Done")
}

internal fun projectDetailEmptyLabel(filterName: String): String = when (filterName) {
    WatchProjectFilter.ACTIVE.name -> "No active work items."
    WatchProjectFilter.DONE.name -> "No completed work items."
    else -> "No work items."
}

@Composable
fun WatchProjectDetailScreen(
    projectId: String,
    data: WatchDashboardData,
    selectedFilterName: String,
    onFilterSelected: (String) -> Unit,
    onEditProject: () -> Unit,
    onDeleteProject: (List<SharedWorkItem>) -> Unit,
    onAddWorkItem: () -> Unit,
    onInspectItem: (SharedWorkItem) -> Unit,
    onToggleFocus: (SharedWorkItem) -> Unit
) {
    val isInbox = projectId == SharedRecurrenceEngine.INBOX_ROUTE_ID
    val project = if (isInbox) null else data.projectFor(projectId)
    val haptics = rememberWatchHaptics()
    val listState = rememberTransformingLazyColumnState()
    val transformationSpec = rememberTransformationSpec()
    val rotaryFocusRequester = rememberRotaryFocusRequester()

    val filter = WatchProjectFilter.entries.firstOrNull { it.name == selectedFilterName } ?: WatchProjectFilter.ALL
    var showDeleteDialog by remember { mutableStateOf(false) }

    val allItems = remember(data.workItems, projectId, isInbox) {
        if (isInbox) {
            data.workItems.filter { it.projectId.isBlank() }
        } else {
            data.workItems.filter { it.projectId == projectId }
        }
    }
    val filteredItems = remember(allItems, filter) {
        when (filter) {
            WatchProjectFilter.ALL -> allItems
            WatchProjectFilter.ACTIVE -> allItems.filter { it.statusEnum() != WatchWorkStatus.DONE }
            WatchProjectFilter.DONE -> allItems.filter { it.statusEnum() == WatchWorkStatus.DONE }
        }
    }

    val accent = if (isInbox) {
        WatchProjectColor.SKY
    } else {
        WatchProjectColor.safeValueOf(project?.colorKey ?: "CORAL")
    }
    val icon = WatchProjectIcon.safeValueOf(project?.iconKey ?: "ROCKET")

    ScreenScaffold(
        scrollState = listState
    ) { contentPadding ->
        TransformingLazyColumn(
            state = listState,
            contentPadding = WatchListDefaults.edgeAwareContentPadding(contentPadding),
            modifier = Modifier
                .fillMaxSize()
                // Clip list content to the scaffold bounds so items scrolling out do not
                // draw over the TimeText / elements above them.
                .clipToBounds()
                .rotaryScrollableList(listState, rotaryFocusRequester)
        ) {
            item(key = "proj_header") {
                Card(
                    onClick = { if (!isInbox) onEditProject() },
                    enabled = !isInbox,
                    transformation = rememberSurfaceTransformation(transformationSpec),
                    border = BorderStroke(1.dp, accent.accent.copy(alpha = 0.65f)),
                    modifier = Modifier
                        .transformedHeight(this, transformationSpec)
                        .fillMaxWidth()
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (isInbox) {
                                WatchProjectBadge(
                                    color = accent,
                                    vector = WatchSyncAndEditorIcons.Inbox,
                                    size = 30.dp
                                )
                            } else {
                                WatchProjectBadge(color = accent, icon = icon, size = 30.dp)
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isInbox) SharedRecurrenceEngine.INBOX_DISPLAY_NAME else (project?.name ?: "Project"),
                                    style = WatchHeroSerifStyle,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${allItems.count { it.statusEnum() == WatchWorkStatus.DONE }}/${allItems.size} completed",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (isInbox) {
                            Text(
                                text = "Quick tasks & standalone reminders",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        } else if (!project?.description.isNullOrBlank()) {
                            Text(
                                text = project?.description.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (project != null && project.deadlineMillis > 0L) {
                            WatchDeadlineChip(project.deadlineMillis, isDone = false)
                        }
                    }
                }
            }

            item(key = "proj_actions") {
                val addInteraction = remember { MutableInteractionSource() }
                val editInteraction = remember { MutableInteractionSource() }
                val deleteInteraction = remember { MutableInteractionSource() }
                ButtonGroup(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    IconButton(
                        onClick = {
                            haptics.select()
                            onAddWorkItem()
                        },
                        interactionSource = addInteraction,
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = accent.accent,
                            contentColor = Color.Black
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .animateWidth(addInteraction)
                            .testTag("watch_project_add_item")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "New work item"
                        )
                    }
                    if (!isInbox) {
                        IconButton(
                            onClick = {
                                haptics.select()
                                onEditProject()
                            },
                            interactionSource = editInteraction,
                            colors = IconButtonDefaults.filledTonalIconButtonColors(),
                            modifier = Modifier
                                .weight(1f)
                                .animateWidth(editInteraction)
                                .testTag("watch_project_edit_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = "Edit project"
                            )
                        }
                        IconButton(
                            onClick = {
                                haptics.select()
                                showDeleteDialog = true
                            },
                            interactionSource = deleteInteraction,
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = MaterialTheme.colorScheme.errorContainer,
                                // Explicit contrast: onErrorContainer on an errorContainer fill was
                                // hard to read against the dark red button.
                                contentColor = MaterialTheme.colorScheme.error
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .animateWidth(deleteInteraction)
                                .testTag("watch_project_delete_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Delete,
                                contentDescription = "Delete project",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }

            item(key = "proj_filters") {
                ButtonGroup(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    WatchProjectFilter.entries.forEach { option ->
                        val interaction = remember(option) { MutableInteractionSource() }
                        val selected = filter == option
                        Button(
                            onClick = {
                                haptics.select()
                                onFilterSelected(option.name)
                            },
                            interactionSource = interaction,
                            colors = if (selected) {
                                ButtonDefaults.buttonColors(containerColor = accent.accent, contentColor = Color.Black)
                            } else {
                                ButtonDefaults.filledTonalButtonColors()
                            },
                            modifier = Modifier
                                .weight(1f)
                                .animateWidth(interaction)
                                .testTag("watch_filter_${option.name.lowercase()}")
                        ) {
                            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                Text(option.label, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                            }
                        }
                    }
                }
            }

            if (filteredItems.isEmpty()) {
                item(key = "proj_empty") {
                    Card(
                        onClick = onAddWorkItem,
                        transformation = rememberSurfaceTransformation(transformationSpec),
                        modifier = Modifier
                            .transformedHeight(this, transformationSpec)
                            .fillMaxWidth()
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = projectDetailEmptyLabel(filter.name),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            } else {
                items(filteredItems, key = { it.id }) { item ->
                    WatchWorkItemCard(
                        item = item,
                        project = project,
                        transformation = rememberSurfaceTransformation(transformationSpec),
                        modifier = Modifier.transformedHeight(this, transformationSpec),
                        onInspect = {
                            haptics.select()
                            onInspectItem(item)
                        },
                        onToggleFocus = {
                            haptics.confirm()
                            onToggleFocus(item)
                        }
                    )
                }
            }
        }
    }

    WatchDeleteConfirmDialog(
        visible = showDeleteDialog,
        title = "Delete Project?",
        message = "Removes \"${project?.name ?: "project"}\" and its ${allItems.size} work item(s).",
        transformationSpec = transformationSpec,
        onDismiss = { showDeleteDialog = false },
        onConfirm = {
            haptics.confirm()
            showDeleteDialog = false
            onDeleteProject(allItems)
        }
    )
}

@Composable
fun WatchWorkItemDetailScreen(
    itemId: String,
    data: WatchDashboardData,
    isAmbient: Boolean = false,
    onStartSession: (SharedWorkItem) -> Unit,
    onPauseSession: (SharedWorkItem) -> Unit,
    onAdvancePhase: (SharedWorkItem) -> Unit,
    onCompleteSession: (SharedWorkItem) -> Unit,
    onReopenItem: (SharedWorkItem) -> Unit,
    onPostponeItem: (SharedWorkItem) -> Unit,
    onDuplicateItem: (SharedWorkItem) -> Unit,
    onUpdateProgress: (SharedWorkItem, Long) -> Unit,
    onEditItem: (SharedWorkItem) -> Unit,
    onDeleteItem: (SharedWorkItem) -> Unit
) {
    val item = data.workItems.firstOrNull { it.id == itemId }
    val haptics = rememberWatchHaptics()
    val listState = rememberTransformingLazyColumnState()
    val transformationSpec = rememberTransformationSpec()
    val rotaryFocusRequester = rememberRotaryFocusRequester()
    var showDeleteConfirm by remember { mutableStateOf(false) }

    if (item == null) {
        ScreenScaffold { contentPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(contentPadding),
                contentAlignment = Alignment.Center
            ) {
                Text("Work item removed", style = MaterialTheme.typography.bodyMedium)
            }
        }
        return
    }

    val project = data.projectFor(item.projectId)
    val accent = item.accentColor(project)
    val status = item.statusEnum()
    val isRunning = status == WatchWorkStatus.IN_PROGRESS
    val isPaused = status == WatchWorkStatus.PAUSED
    val isDone = status == WatchWorkStatus.DONE
    val snap = remember(item) { item.snapshot(0L) }

    if (isAmbient && isRunning) {
        val ambientNow by rememberNow(periodMillis = 60_000L)
        WatchAmbientFocusOverlay(
            item = item,
            project = project,
            nowMillis = ambientNow
        )
        return
    }

    ScreenScaffold(
        scrollState = listState,
        edgeButton = {
            EdgeButton(
                onClick = {
                    haptics.confirm()
                    when {
                        isDone -> onReopenItem(item)
                        isRunning -> onPauseSession(item)
                        else -> onStartSession(item)
                    }
                },
                modifier = Modifier
                    .testTag("watch_item_primary_edge_button")
                    .scrollable(
                        listState,
                        orientation = Orientation.Vertical,
                        reverseDirection = true,
                        overscrollEffect = rememberOverscrollEffect()
                    )
            ) {
                Icon(
                    imageVector = when {
                        isDone -> WatchTimerAndNotificationIcons.Replay
                        isRunning -> WatchTimerAndNotificationIcons.Pause
                        else -> Icons.Rounded.PlayArrow
                    },
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    when {
                        isDone -> " Reopen"
                        isRunning -> " Pause"
                        else -> " Start Focus"
                    }
                )
            }
        }
    ) { contentPadding ->
        TransformingLazyColumn(
            state = listState,
            contentPadding = WatchListDefaults.edgeAwareContentPaddingForEdgeButton(contentPadding),
            modifier = Modifier
                .fillMaxSize()
                // Clip list content to the scaffold bounds so items scrolling out do not
                // draw over the TimeText / elements above them.
                .clipToBounds()
                .rotaryScrollableList(listState, rotaryFocusRequester)
        ) {
            item(key = "item_summary") {
                Card(
                    onClick = { onEditItem(item) },
                    transformation = rememberSurfaceTransformation(transformationSpec),
                    border = BorderStroke(1.dp, accent.accent.copy(alpha = 0.65f)),
                    modifier = Modifier
                        .transformedHeight(this, transformationSpec)
                        .fillMaxWidth()
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = project?.name ?: SharedRecurrenceEngine.INBOX_DISPLAY_NAME,
                            style = WatchHeroSerifStyle.copy(fontSize = MaterialTheme.typography.labelLarge.fontSize),
                            color = accent.accent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (item.notes.isNotBlank()) {
                            Text(
                                text = item.notes,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${item.priorityEnum().label} • ${item.effectiveWorkPeriods}×${item.effectiveWorkMinutes}m",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (item.deadlineMillis > 0L || isDone) {
                                WatchDeadlineChip(item.deadlineMillis, isDone)
                            }
                        }
                        if (item.scheduledStartMillis > 0L) {
                            WatchItemScheduleLabel(item = item)
                        }
                        if (SharedRecurrenceEngine.isRecurring(
                                item.recurrenceType,
                                item.recurrenceDaysMask,
                                item.recurrenceIntervalDays
                            )
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = WatchSyncAndEditorIcons.Repeat,
                                    contentDescription = null,
                                    tint = accent.accent,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "Repeat: ${
                                        SharedRecurrenceEngine.formatSummaryLabel(
                                            item.recurrenceType,
                                            item.recurrenceDaysMask,
                                            item.recurrenceIntervalDays
                                        )
                                    }",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = accent.accent,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        WatchPomodoroSlotStrip(slots = snap.slots, accentColor = accent.accent)
                    }
                }
            }

            item(key = "item_progress_tuner") {
                val minusInteraction = remember { MutableInteractionSource() }
                val plusInteraction = remember { MutableInteractionSource() }
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    LiveItemProgressLabel(
                        item = item,
                        isRunning = isRunning,
                        isPaused = isPaused,
                        isDone = isDone
                    )
                    ButtonGroup(
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        FilledTonalButton(
                            onClick = {
                                haptics.select()
                                val currentPct = (item.liveProgressFraction(System.currentTimeMillis()) * 100f).toInt().coerceIn(0, 100)
                                onUpdateProgress(item, (currentPct - 10).coerceAtLeast(0).toLong())
                            },
                            interactionSource = minusInteraction,
                            modifier = Modifier
                                .weight(1f)
                                .animateWidth(minusInteraction)
                                .testTag("watch_item_progress_minus")
                        ) {
                            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                Text("-10%")
                            }
                        }
                        FilledTonalButton(
                            onClick = {
                                haptics.select()
                                val currentPct = (item.liveProgressFraction(System.currentTimeMillis()) * 100f).toInt().coerceIn(0, 100)
                                onUpdateProgress(item, (currentPct + 10).coerceAtMost(100).toLong())
                            },
                            interactionSource = plusInteraction,
                            modifier = Modifier
                                .weight(1f)
                                .animateWidth(plusInteraction)
                                .testTag("watch_item_progress_plus")
                        ) {
                            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                Text("+10%")
                            }
                        }
                    }
                }
            }

            if (!isDone) {
                item(key = "act_next_period") {
                    FilledTonalButton(
                        onClick = {
                            haptics.confirm()
                            onAdvancePhase(item)
                        },
                        transformation = rememberSurfaceTransformation(transformationSpec),
                        modifier = Modifier
                            .transformedHeight(this, transformationSpec)
                            .fillMaxWidth()
                            .testTag("watch_item_next_period"),
                        icon = { Icon(WatchTimerAndNotificationIcons.SkipNext, contentDescription = null) },
                        label = {
                            Text(snap.nextSlot?.let { "Next: ${it.label}" } ?: "Finish Last Period")
                        }
                    )
                }

                item(key = "act_complete") {
                    Button(
                        onClick = {
                            haptics.confirm()
                            onCompleteSession(item)
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = WatchBreakMintColor,
                            contentColor = Color.Black
                        ),
                        transformation = rememberSurfaceTransformation(transformationSpec),
                        modifier = Modifier
                            .transformedHeight(this, transformationSpec)
                            .fillMaxWidth()
                            .testTag("watch_item_complete"),
                        icon = { Icon(Icons.Rounded.CheckCircle, contentDescription = null) },
                        label = { Text("Mark Completed") }
                    )
                }

                item(key = "act_postpone") {
                    FilledTonalButton(
                        onClick = {
                            haptics.select()
                            onPostponeItem(item)
                        },
                        transformation = rememberSurfaceTransformation(transformationSpec),
                        modifier = Modifier
                            .transformedHeight(this, transformationSpec)
                            .fillMaxWidth()
                            .testTag("watch_item_postpone"),
                        icon = { Icon(WatchTimerAndNotificationIcons.Schedule, contentDescription = null) },
                        label = { Text("Postpone +1 Day") }
                    )
                }
            }

            item(key = "act_edit") {
                FilledTonalButton(
                    onClick = {
                        haptics.select()
                        onEditItem(item)
                    },
                    transformation = rememberSurfaceTransformation(transformationSpec),
                    modifier = Modifier
                        .transformedHeight(this, transformationSpec)
                        .fillMaxWidth()
                        .testTag("watch_item_edit"),
                    icon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                    label = { Text("Edit Work Item") }
                )
            }

            item(key = "act_duplicate") {
                FilledTonalButton(
                    onClick = {
                        haptics.select()
                        onDuplicateItem(item)
                    },
                    transformation = rememberSurfaceTransformation(transformationSpec),
                    modifier = Modifier
                        .transformedHeight(this, transformationSpec)
                        .fillMaxWidth()
                        .testTag("watch_item_duplicate"),
                    icon = { Icon(WatchSyncAndEditorIcons.ContentCopy, contentDescription = null) },
                    label = { Text("Duplicate") }
                )
            }

            item(key = "act_delete") {
                Button(
                    onClick = {
                        haptics.select()
                        showDeleteConfirm = true
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.error
                    ),
                    transformation = rememberSurfaceTransformation(transformationSpec),
                    modifier = Modifier
                        .transformedHeight(this, transformationSpec)
                        .fillMaxWidth()
                        .testTag("watch_item_delete"),
                    // Explicit tint: inheriting `onErrorContainer` on an errorContainer fill gave
                    // a muddy, low-contrast icon against the dark red button.
                    icon = {
                        Icon(
                            imageVector = Icons.Rounded.Delete,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error
                        )
                    },
                    label = {
                        Text(
                            text = "Delete",
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                )
            }
        }
    }

    WatchDeleteConfirmDialog(
        visible = showDeleteConfirm,
        title = "Delete Work Item?",
        message = "Remove \"${item.title}\" permanently?",
        transformationSpec = transformationSpec,
        onDismiss = { showDeleteConfirm = false },
        onConfirm = {
            haptics.confirm()
            showDeleteConfirm = false
            onDeleteItem(item)
        }
    )
}

@Composable
private fun WatchItemScheduleLabel(item: SharedWorkItem) {
    val is24Hour = LocalIs24HourFormat.current ?: DateFormat.is24HourFormat(LocalContext.current)
    val now by rememberNow(periodMillis = 60_000L)
    Text(
        text = SharedTimeFormatting.formatScheduleWindow(
            startMillis = item.scheduledStartMillis,
            durationMinutes = item.totalPomodoroMinutes,
            nowMillis = now,
            scheduleHasTime = item.scheduleHasTime,
            is24Hour = is24Hour
        ),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun LiveItemProgressLabel(
    item: SharedWorkItem,
    isRunning: Boolean,
    isPaused: Boolean,
    isDone: Boolean
) {
    val pct = if (isRunning) {
        val now by rememberNow(periodMillis = 1_000L)
        (item.liveProgressFraction(now) * 100f).toInt().coerceIn(0, 100)
    } else {
        remember(item, isPaused, isDone) {
            when {
                isDone -> 100
                isPaused -> (item.liveProgressFraction(0L) * 100f).toInt().coerceIn(0, 100)
                else -> item.progressPercent.toInt().coerceIn(0, 100)
            }
        }
    }
    Text(
        text = "PROGRESS • $pct%",
        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(horizontal = 8.dp)
    )
}

@Composable
fun WatchAccountSyncScreen(
    data: WatchDashboardData,
    hasNotificationPermission: Boolean,
    onSignInWithGoogle: () -> Unit,
    onSignInViaPhone: () -> Unit,
    onSignOut: () -> Unit,
    onSyncFromPhone: () -> Unit,
    onOpenPhoneApp: () -> Unit,
    onRequestNotificationPermission: () -> Unit
) {
    val haptics = rememberWatchHaptics()
    val listState = rememberTransformingLazyColumnState()
    val transformationSpec = rememberTransformationSpec()
    val rotaryFocusRequester = rememberRotaryFocusRequester()

    ScreenScaffold(scrollState = listState) { contentPadding ->
        TransformingLazyColumn(
            state = listState,
            contentPadding = WatchListDefaults.edgeAwareContentPadding(contentPadding),
            modifier = Modifier
                .fillMaxSize()
                // Clip list content to the scaffold bounds so items scrolling out do not
                // draw over the TimeText / elements above them.
                .clipToBounds()
                .rotaryScrollableList(listState, rotaryFocusRequester)
        ) {
            item(key = "acc_header") {
                Text(
                    text = "Settings",
                    style = WatchHeroSerifStyle,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp)
                )
            }

            item(key = "acc_status") {
                Card(
                    onClick = onSyncFromPhone,
                    transformation = rememberSurfaceTransformation(transformationSpec),
                    modifier = Modifier
                        .transformedHeight(this, transformationSpec)
                        .fillMaxWidth()
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = data.syncMode.label,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = buildString {
                                append(if (data.userName.isNotBlank()) "${data.userName}\n" else "")
                                append(if (data.userEmail.isNotBlank()) data.userEmail else "Not signed in on watch")
                                if (data.pendingQueueCount > 0) append("\nPending edits: ${data.pendingQueueCount}")
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (!data.isDirectCloudSignedIn) {
                item(key = "acc_signin") {
                    Button(
                        onClick = {
                            haptics.confirm()
                            onSignInWithGoogle()
                        },
                        transformation = rememberSurfaceTransformation(transformationSpec),
                        modifier = Modifier
                            .transformedHeight(this, transformationSpec)
                            .fillMaxWidth()
                            .testTag("watch_google_signin_button"),
                        icon = { Icon(Icons.Rounded.AccountCircle, contentDescription = null) },
                        label = { Text("Google Sign-In") },
                        secondaryLabel = { Text("Cloud sync") }
                    )
                }

                item(key = "acc_phone_signin") {
                    FilledTonalButton(
                        onClick = {
                            haptics.confirm()
                            onSignInViaPhone()
                        },
                        enabled = data.isPhoneConnected,
                        transformation = rememberSurfaceTransformation(transformationSpec),
                        modifier = Modifier
                            .transformedHeight(this, transformationSpec)
                            .fillMaxWidth()
                            .testTag("watch_phone_signin_button"),
                        icon = { Icon(WatchSyncAndEditorIcons.PhoneAndroid, contentDescription = null) },
                        label = { Text("Sign In via Phone") },
                        secondaryLabel = {
                            Text(if (data.isPhoneConnected) "Use paired phone account" else "Connect paired phone")
                        }
                    )
                }
            }

            item(key = "acc_sync_phone") {
                FilledTonalButton(
                    onClick = {
                        haptics.select()
                        onSyncFromPhone()
                    },
                    transformation = rememberSurfaceTransformation(transformationSpec),
                    modifier = Modifier
                        .transformedHeight(this, transformationSpec)
                        .fillMaxWidth()
                        .testTag("watch_sync_phone_button"),
                    icon = { Icon(WatchSyncAndEditorIcons.Sync, contentDescription = null) },
                    label = { Text("Sync Phone") }
                )
            }

            item(key = "acc_open_phone") {
                FilledTonalButton(
                    onClick = {
                        haptics.select()
                        onOpenPhoneApp()
                    },
                    transformation = rememberSurfaceTransformation(transformationSpec),
                    modifier = Modifier
                        .transformedHeight(this, transformationSpec)
                        .fillMaxWidth()
                        .testTag("watch_open_phone_button"),
                    icon = { Icon(WatchSyncAndEditorIcons.PhoneAndroid, contentDescription = null) },
                    label = { Text("Open on Phone") }
                )
            }

            if (!hasNotificationPermission) {
                item(key = "acc_notif") {
                    FilledTonalButton(
                        onClick = {
                            haptics.select()
                            onRequestNotificationPermission()
                        },
                        transformation = rememberSurfaceTransformation(transformationSpec),
                        modifier = Modifier
                            .transformedHeight(this, transformationSpec)
                            .fillMaxWidth()
                            .testTag("watch_grant_notif_button"),
                        icon = { Icon(WatchTimerAndNotificationIcons.NotificationsActive, contentDescription = null) },
                        label = { Text("Live Alerts") }
                    )
                }
            }

            if (data.isDirectCloudSignedIn) {
                item(key = "acc_signout") {
                    FilledTonalButton(
                        onClick = {
                            haptics.confirm()
                            onSignOut()
                        },
                        transformation = rememberSurfaceTransformation(transformationSpec),
                        modifier = Modifier
                            .transformedHeight(this, transformationSpec)
                            .fillMaxWidth()
                            .testTag("watch_signout_button"),
                        icon = { Icon(WatchSyncAndEditorIcons.Logout, contentDescription = null) },
                        label = { Text("Sign Out") }
                    )
                }
            }
        }
    }
}

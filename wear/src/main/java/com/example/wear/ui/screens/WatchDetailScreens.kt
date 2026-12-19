package com.example.wear.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberOverscrollEffect
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PlayArrow
import com.example.wear.ui.icons.WatchCategoryIcons
import com.example.wear.ui.icons.WatchSyncAndEditorIcons
import com.example.wear.ui.icons.WatchTimerAndNotificationIcons
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import android.text.format.DateFormat
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.rotary.onRotaryScrollEvent
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.items
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.foundation.requestFocusOnHierarchyActive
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
import com.example.wear.ui.components.WatchScreenScaffold as ScreenScaffold
import androidx.wear.compose.material3.Stepper
import androidx.wear.compose.material3.StepperDefaults
import androidx.wear.compose.material3.StepperLevelIndicator
import androidx.wear.compose.material3.SwitchButton
import androidx.wear.compose.material3.Text
import coil.compose.AsyncImage
import coil.request.ImageRequest
import androidx.wear.compose.material3.lazy.rememberTransformationSpec
import androidx.wear.compose.material3.lazy.transformedHeight
import com.example.shared.ProjectItemSortOrder
import com.example.shared.SharedRecurrenceEngine
import com.example.shared.SharedTimeFormatting
import com.example.shared.SharedWorkItem
import com.example.shared.SharedWorkspaceFilter
import com.example.wear.data.WatchDashboardData
import com.example.wear.data.WatchFontSizePreset
import com.example.wear.data.WatchProjectColor
import com.example.wear.data.WatchProjectIcon
import com.example.wear.data.WatchThemeColorPreset
import com.example.wear.data.WatchWorkStatus
import com.example.wear.data.accentColor
import com.example.wear.data.priorityEnum
import com.example.wear.data.snapshot
import com.example.wear.data.statusEnum
import com.example.wear.ui.components.WatchDeadlineChip
import com.example.wear.ui.components.WatchDeleteConfirmDialog
import com.example.wear.ui.components.WatchFilterPillBar
import com.example.wear.ui.components.WatchLinearProgressBar
import com.example.wear.ui.components.WatchMediaPlayerDetailCard
import com.example.wear.ui.components.WatchOverdueChip
import com.example.wear.ui.components.WatchPomodoroSlotStrip
import com.example.wear.ui.components.WatchProjectBadge
import com.example.wear.ui.components.WatchStepperDonePill
import com.example.wear.ui.components.WatchWorkItemCard
import com.example.wear.ui.components.isWatchEdgeBlurSupported
import com.example.wear.ui.components.rememberSurfaceTransformation
import com.example.wear.ui.theme.LocalWatchStepperVisibilityReporter
import com.example.wear.ui.theme.WatchBreakMintColor
import com.example.wear.ui.theme.rememberWatchHaptics
import com.example.wear.ui.theme.watchHeroSerifStyle
import com.example.wear.ui.rememberNow
import com.example.wear.ui.LocalIs24HourFormat
import com.example.wear.ui.WatchListDefaults
import com.example.wear.ui.rememberRotaryFocusRequester
import com.example.wear.ui.rotaryScrollableList
import kotlinx.coroutines.delay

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
    selectedSortOrder: ProjectItemSortOrder = ProjectItemSortOrder.defaultForFilter(selectedFilterName),
    onFilterSelected: (String) -> Unit,
    onSortOrderSelected: (ProjectItemSortOrder) -> Unit = {},
    onEditProject: () -> Unit,
    onArchiveProject: () -> Unit = {},
    onUnarchiveProject: () -> Unit = {},
    onDeleteProject: (List<SharedWorkItem>) -> Unit,
    onAddWorkItem: () -> Unit,
    onInspectItem: (SharedWorkItem) -> Unit,
    onToggleFocus: (SharedWorkItem) -> Unit
) {
    val isInbox = projectId == SharedRecurrenceEngine.INBOX_ROUTE_ID
    val project = if (isInbox) null else data.projectFor(projectId)
    val isReadOnly = project?.archived == true
    val haptics = rememberWatchHaptics()
    val listState = rememberTransformingLazyColumnState()
    val transformationSpec = rememberTransformationSpec()
    val rotaryFocusRequester = rememberRotaryFocusRequester()

    val filter = WatchProjectFilter.entries.firstOrNull { it.name == selectedFilterName } ?: WatchProjectFilter.ALL
    val validSorts = remember(filter) { ProjectItemSortOrder.optionsForFilter(filter.name) }
    val effectiveSort = if (selectedSortOrder in validSorts) {
        selectedSortOrder
    } else {
        ProjectItemSortOrder.defaultForFilter(filter.name)
    }

    var showDeleteDialog by remember { mutableStateOf(false) }
    var showSortPicker by remember { mutableStateOf(false) }

    if (showSortPicker) {
        BackHandler { showSortPicker = false }
        WatchSortPickerSubScreen(
            options = validSorts,
            selected = effectiveSort,
            onSelect = { nextSort ->
                onSortOrderSelected(nextSort)
                showSortPicker = false
            }
        )
        return
    }

    val allItems = remember(data.workItems, data.archivedWorkItems, projectId, isInbox, isReadOnly) {
        when {
            isInbox -> data.workItems.filter { it.projectId.isBlank() }
            isReadOnly -> data.archivedWorkItems.filter { it.projectId == projectId }
            else -> data.workItems.filter { it.projectId == projectId }
        }
    }
    val doneCount = remember(allItems) {
        allItems.count { it.statusEnum() == WatchWorkStatus.DONE }
    }
    val isProjectCompleted = !isInbox && !isReadOnly && allItems.isNotEmpty() && doneCount == allItems.size

    val filteredItems = remember(allItems, filter, effectiveSort) {
        val base = when (filter) {
            WatchProjectFilter.ALL -> allItems
            WatchProjectFilter.ACTIVE -> allItems.filter { it.statusEnum() != WatchWorkStatus.DONE }
            WatchProjectFilter.DONE -> allItems.filter { it.statusEnum() == WatchWorkStatus.DONE }
        }
        SharedWorkspaceFilter.sortWorkItems(base, effectiveSort)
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
                    onClick = { if (!isInbox && !isReadOnly) onEditProject() },
                    enabled = !isInbox && !isReadOnly,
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
                                    style = watchHeroSerifStyle(),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (isReadOnly) {
                                        "Archived • Read-only"
                                    } else {
                                        "$doneCount/${allItems.size} completed"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (isReadOnly) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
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
                val unarchiveInteraction = remember { MutableInteractionSource() }
                val deleteInteraction = remember { MutableInteractionSource() }
                ButtonGroup(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (!isReadOnly) {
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
                    } else if (!isInbox) {
                        IconButton(
                            onClick = {
                                haptics.confirm()
                                onUnarchiveProject()
                            },
                            interactionSource = unarchiveInteraction,
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = accent.accent,
                                contentColor = Color.Black
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .animateWidth(unarchiveInteraction)
                                .testTag("watch_project_unarchive_button")
                        ) {
                            Icon(
                                imageVector = WatchSyncAndEditorIcons.Unarchive,
                                contentDescription = "Unarchive project"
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

            if (isProjectCompleted) {
                item(key = "proj_archive_completed") {
                    FilledTonalButton(
                        onClick = {
                            haptics.confirm()
                            onArchiveProject()
                        },
                        transformation = rememberSurfaceTransformation(transformationSpec),
                        modifier = Modifier
                            .transformedHeight(this, transformationSpec)
                            .fillMaxWidth()
                            .testTag("watch_project_archive_button"),
                        icon = { Icon(WatchSyncAndEditorIcons.Archive, contentDescription = null) },
                        label = { Text("Archive Completed Project", maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    )
                }
            } else if (!isInbox && !isReadOnly) {
                item(key = "proj_archive_action") {
                    FilledTonalButton(
                        onClick = {
                            haptics.confirm()
                            onArchiveProject()
                        },
                        transformation = rememberSurfaceTransformation(transformationSpec),
                        modifier = Modifier
                            .transformedHeight(this, transformationSpec)
                            .fillMaxWidth()
                            .testTag("watch_project_archive_button"),
                        icon = { Icon(WatchSyncAndEditorIcons.Archive, contentDescription = null) },
                        label = { Text("Archive Project", maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    )
                }
            }

            item(key = "proj_filters") {
                WatchFilterPillBar(
                    options = WatchProjectFilter.entries.map { it.name to it.label },
                    selectedKey = filter.name,
                    testTagPrefix = "watch_filter_",
                    activeContainerColor = accent.accent,
                    activeContentColor = Color.Black,
                    onSelect = onFilterSelected
                )
            }

            item(key = "proj_sort_btn") {
                FilledTonalButton(
                    onClick = {
                        haptics.select()
                        showSortPicker = true
                    },
                    transformation = rememberSurfaceTransformation(transformationSpec),
                    modifier = Modifier
                        .transformedHeight(this, transformationSpec)
                        .fillMaxWidth()
                        .testTag("watch_project_sort_button"),
                    icon = { Icon(WatchSyncAndEditorIcons.Sort, contentDescription = null) },
                    label = {
                        Text(
                            text = "Sort: ${effectiveSort.shortLabel}",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                )
            }

            if (filteredItems.isEmpty()) {
                item(key = "proj_empty") {
                    Card(
                        onClick = { if (!isReadOnly) onAddWorkItem() },
                        enabled = !isReadOnly,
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
                        readOnly = isReadOnly,
                        onInspect = {
                            haptics.select()
                            onInspectItem(item)
                        },
                        onToggleFocus = {
                            if (!isReadOnly) {
                                haptics.confirm()
                                onToggleFocus(item)
                            }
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
private fun WatchSortPickerSubScreen(
    options: List<ProjectItemSortOrder>,
    selected: ProjectItemSortOrder,
    onSelect: (ProjectItemSortOrder) -> Unit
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
                .clipToBounds()
                .rotaryScrollableList(listState, rotaryFocusRequester)
        ) {
            item(key = "sort_header") {
                Text(
                    text = "Sort Items",
                    style = watchHeroSerifStyle(),
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp)
                )
            }

            items(options, key = { it.name }) { option ->
                val isSelected = option == selected
                val itemModifier = Modifier
                    .transformedHeight(this, transformationSpec)
                    .fillMaxWidth()
                    .testTag("watch_sort_option_${option.name.lowercase()}")
                val transform = rememberSurfaceTransformation(transformationSpec)
                if (isSelected) {
                    Button(
                        onClick = {
                            haptics.select()
                            onSelect(option)
                        },
                        transformation = transform,
                        modifier = itemModifier,
                        icon = { Icon(Icons.Rounded.Check, contentDescription = null) },
                        label = { Text(option.label, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    )
                } else {
                    FilledTonalButton(
                        onClick = {
                            haptics.select()
                            onSelect(option)
                        },
                        transformation = transform,
                        modifier = itemModifier,
                        label = { Text(option.label, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    )
                }
            }
        }
    }
}

internal fun snapWatchSliderPercent(percent: Int): Int = ((percent.coerceIn(0, 100) + 2) / 5) * 5

@Composable
fun WatchWorkItemDetailScreen(
    itemId: String,
    data: WatchDashboardData,
    isAmbient: Boolean = false,
    onStartSession: (SharedWorkItem) -> Unit,
    onPauseSession: (SharedWorkItem) -> Unit,
    onRewindPhase: ((SharedWorkItem) -> Unit)? = null,
    onAdvancePhase: (SharedWorkItem) -> Unit,
    onCompleteSession: (SharedWorkItem) -> Unit,
    onReopenItem: (SharedWorkItem) -> Unit,
    onPostponeItem: (SharedWorkItem) -> Unit,
    onDuplicateItem: (SharedWorkItem) -> Unit,
    onOpenProgressStepper: (SharedWorkItem) -> Unit,
    onEditItem: (SharedWorkItem) -> Unit,
    onDeleteItem: (SharedWorkItem) -> Unit,
    onOpenProject: ((String) -> Unit)? = null,
    mediaPlayerDetailView: Boolean = false
) {
    val item = (data.workItems + data.archivedWorkItems).firstOrNull { it.id == itemId }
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
    val isReadOnly = project?.archived == true
    val accent = item.accentColor(project)
    val status = item.statusEnum()
    val isRunning = status == WatchWorkStatus.IN_PROGRESS
    val isPaused = status == WatchWorkStatus.PAUSED
    val isDone = status == WatchWorkStatus.DONE
    val snap = remember(item) { item.snapshot(0L) }

    val livePct = if (isRunning) {
        val now by rememberNow(periodMillis = 1_000L)
        (item.liveProgressFraction(now) * 100f).toInt().coerceIn(0, 100)
    } else {
        when {
            isDone -> 100
            isPaused -> (item.liveProgressFraction(0L) * 100f).toInt().coerceIn(0, 100)
            else -> item.progressPercent.toInt().coerceIn(0, 100)
        }
    }

    if (isAmbient && isRunning && !isReadOnly) {
        val ambientNow by rememberNow(periodMillis = 60_000L)
        WatchAmbientFocusOverlay(
            item = item,
            project = project,
            nowMillis = ambientNow
        )
        return
    }

    val showMediaPlayer = mediaPlayerDetailView
    val showPrimaryEdgeButton = !isReadOnly && (!showMediaPlayer || isDone)
    val bodyContent: @Composable BoxScope.(PaddingValues) -> Unit = { contentPadding ->
        TransformingLazyColumn(
            state = listState,
            contentPadding = if (!showPrimaryEdgeButton) {
                WatchListDefaults.edgeAwareContentPadding(contentPadding)
            } else {
                WatchListDefaults.edgeAwareContentPaddingForEdgeButton(contentPadding)
            },
            modifier = Modifier
                .fillMaxSize()
                // Clip list content to the scaffold bounds so items scrolling out do not
                // draw over the TimeText / elements above them.
                .clipToBounds()
                .rotaryScrollableList(listState, rotaryFocusRequester)
        ) {
            item(key = "item_summary") {
                if (showMediaPlayer) {
                    WatchMediaPlayerDetailCard(
                        item = item,
                        project = project,
                        isReadOnly = isReadOnly,
                        transformation = rememberSurfaceTransformation(transformationSpec),
                        onStartOrPause = {
                            haptics.confirm()
                            if (isRunning) onPauseSession(item) else onStartSession(item)
                        },
                        onRewindPhase = onRewindPhase?.let { rewind ->
                            {
                                haptics.select()
                                rewind(item)
                            }
                        },
                        onAdvancePhase = {
                            haptics.confirm()
                            onAdvancePhase(item)
                        },
                        onEdit = { onEditItem(item) },
                        modifier = Modifier.transformedHeight(this, transformationSpec)
                    )
                } else Card(
                    onClick = { if (!isReadOnly) onEditItem(item) },
                    enabled = !isReadOnly,
                    transformation = rememberSurfaceTransformation(transformationSpec),
                    border = BorderStroke(1.dp, accent.accent.copy(alpha = 0.65f)),
                    modifier = Modifier
                        .transformedHeight(this, transformationSpec)
                        .fillMaxWidth()
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = if (isReadOnly && project != null) {
                                "${project.name} • Archived"
                            } else {
                                project?.name ?: SharedRecurrenceEngine.INBOX_DISPLAY_NAME
                            },
                            style = watchHeroSerifStyle().copy(fontSize = MaterialTheme.typography.labelLarge.fontSize),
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
                            val nowForOverdue by rememberNow(periodMillis = 60_000L)
                            val isOverdue = !isDone && SharedWorkspaceFilter.isWorkItemOverdue(item, nowForOverdue)
                            if (item.deadlineMillis > 0L || isDone) {
                                WatchDeadlineChip(item.deadlineMillis, isDone)
                            } else if (isOverdue) {
                                WatchOverdueChip()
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
                        val boundBadge = remember(item) { item.recurrenceBoundBadge() }
                        if (boundBadge != null) {
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(
                                        if (item.recurrenceSeriesFinished || isDone) {
                                            WatchBreakMintColor.copy(alpha = 0.2f)
                                        } else {
                                            MaterialTheme.colorScheme.secondaryContainer
                                        }
                                    )
                                    .padding(horizontal = 8.dp, vertical = 2.dp)
                                    .testTag("watch_item_detail_bound_badge")
                            ) {
                                Text(
                                    text = boundBadge,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (item.recurrenceSeriesFinished || isDone) {
                                        WatchBreakMintColor
                                    } else {
                                        MaterialTheme.colorScheme.onSecondaryContainer
                                    },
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
                val itemScope = this
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (!isDone && !isReadOnly) {
                        FilledTonalButton(
                            onClick = {
                                haptics.select()
                                onOpenProgressStepper(item)
                            },
                            transformation = rememberSurfaceTransformation(transformationSpec),
                            modifier = Modifier
                                .transformedHeight(itemScope, transformationSpec)
                                .fillMaxWidth()
                                .testTag("watch_item_progress_button"),
                            icon = {
                                Icon(
                                    imageVector = Icons.Rounded.Edit,
                                    contentDescription = null,
                                    tint = accent.accent
                                )
                            },
                            label = {
                                Text(
                                    text = "Progress • $livePct%",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            secondaryLabel = {
                                Text(
                                    text = "Tap to adjust",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        )
                        WatchLinearProgressBar(
                            fraction = livePct / 100f,
                            fillColor = accent.accent,
                            trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp)
                        )
                    } else {
                        LiveItemProgressLabel(
                            item = item,
                            isRunning = isRunning,
                            isPaused = isPaused,
                            isDone = isDone
                        )
                        WatchLinearProgressBar(
                            fraction = (if (isDone) 100 else livePct) / 100f,
                            fillColor = accent.accent,
                            trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp)
                        )
                    }
                }
            }

            if (onOpenProject != null) {
                item(key = "item_go_to_project") {
                    FilledTonalButton(
                        onClick = {
                            haptics.select()
                            onOpenProject(item.projectId.ifBlank { SharedRecurrenceEngine.INBOX_ROUTE_ID })
                        },
                        transformation = rememberSurfaceTransformation(transformationSpec),
                        modifier = Modifier
                            .transformedHeight(this, transformationSpec)
                            .fillMaxWidth()
                            .testTag("watch_item_go_to_project"),
                        icon = {
                            Icon(
                                imageVector = if (project != null) WatchSyncAndEditorIcons.Folder else WatchSyncAndEditorIcons.Inbox,
                                contentDescription = null,
                                tint = accent.accent
                            )
                        },
                        label = {
                            Text(
                                text = if (project != null) "Go to Project" else "Go to Inbox",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        secondaryLabel = project?.let { proj ->
                            { Text(proj.name, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                        }
                    )
                }
            }

            if (isReadOnly) {
                item(key = "item_archived_notice") {
                    Card(
                        onClick = {},
                        enabled = false,
                        transformation = rememberSurfaceTransformation(transformationSpec),
                        modifier = Modifier
                            .transformedHeight(this, transformationSpec)
                            .fillMaxWidth()
                            .testTag("watch_item_readonly_notice")
                    ) {
                        Text(
                            text = "This work item belongs to an archived project. Unarchive the project to edit or track focus time.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                if (!isDone) {
                    val prevSlot = snap.previousSlot
                    if (!showMediaPlayer && prevSlot != null && onRewindPhase != null) {
                        item(key = "act_previous_period") {
                            FilledTonalButton(
                                onClick = {
                                    haptics.select()
                                    onRewindPhase(item)
                                },
                                transformation = rememberSurfaceTransformation(transformationSpec),
                                modifier = Modifier
                                    .transformedHeight(this, transformationSpec)
                                    .fillMaxWidth()
                                    .testTag("watch_item_previous_period"),
                                icon = { Icon(WatchTimerAndNotificationIcons.SkipPrevious, contentDescription = null) },
                                label = {
                                    Text(
                                        text = "Prev: ${prevSlot.label}",
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            )
                        }
                    }

                    if (!showMediaPlayer) item(key = "act_next_period") {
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
    }

    if (!showPrimaryEdgeButton) {
        ScreenScaffold(scrollState = listState, content = bodyContent)
    } else {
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
                            else -> " Focus"
                        }
                    )
                }
            },
            content = bodyContent
        )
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
fun WatchItemProgressStepperScreen(
    itemId: String,
    data: WatchDashboardData,
    onCommitProgress: (SharedWorkItem, Long) -> Unit,
    onDone: () -> Unit
) {
    val item = (data.workItems + data.archivedWorkItems).firstOrNull { it.id == itemId }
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

    val reportStepperVisible = LocalWatchStepperVisibilityReporter.current
    DisposableEffect(Unit) {
        reportStepperVisible(true)
        onDispose {
            reportStepperVisible(false)
        }
    }

    val haptics = rememberWatchHaptics()
    val project = data.projectFor(item.projectId)
    val accent = item.accentColor(project)
    val initialPct = remember(item.id) {
        val status = item.statusEnum()
        snapWatchSliderPercent(
            when (status) {
                WatchWorkStatus.DONE -> 100
                WatchWorkStatus.IN_PROGRESS -> (item.liveProgressFraction(System.currentTimeMillis()) * 100f).toInt()
                WatchWorkStatus.PAUSED -> (item.liveProgressFraction(0L) * 100f).toInt()
                WatchWorkStatus.TODO -> item.progressPercent.toInt()
            }
        )
    }
    var stagedPct by remember(item.id) { mutableIntStateOf(initialPct) }
    val progression = 0..100 step 5
    val progressionValues = remember { progression.toList() }
    val rotaryFocusRequester = rememberRotaryFocusRequester()
    var rotaryAccumulator by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(item.id) {
        delay(50L)
        runCatching { rotaryFocusRequester.requestFocus() }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onRotaryScrollEvent { event ->
                val delta = event.verticalScrollPixels
                if (delta != 0f) {
                    if (rotaryAccumulator * delta < 0f) {
                        rotaryAccumulator = 0f
                    }
                    rotaryAccumulator += delta
                    val threshold = 24f
                    if (kotlin.math.abs(rotaryAccumulator) >= threshold && progressionValues.isNotEmpty()) {
                        val steps = (rotaryAccumulator / threshold).toInt()
                        rotaryAccumulator -= steps * threshold
                        val idx = progressionValues.indexOf(stagedPct).let { if (it < 0) 0 else it }
                        val nextIdx = (idx + steps).coerceIn(0, progressionValues.lastIndex)
                        val nextVal = progressionValues[nextIdx]
                        if (nextVal != stagedPct) {
                            haptics.select()
                            stagedPct = nextVal
                        }
                    }
                }
                true
            }
            .requestFocusOnHierarchyActive()
            .focusRequester(rotaryFocusRequester)
            .focusable()
            .testTag("watch_progress_stepper_screen")
    ) {
        Stepper(
            value = stagedPct,
            onValueChange = { next ->
                val snapped = snapWatchSliderPercent(next)
                if (snapped != stagedPct) {
                    haptics.select()
                    stagedPct = snapped
                }
            },
            valueProgression = progression,
            decreaseIcon = {
                Icon(
                    imageVector = WatchTimerAndNotificationIcons.Remove,
                    contentDescription = "Decrease 5%",
                    modifier = Modifier.size(StepperDefaults.IconSize)
                )
            },
            increaseIcon = {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = "Increase 5%",
                    modifier = Modifier.size(StepperDefaults.IconSize)
                )
            }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                Text(
                    text = "Progress",
                    style = MaterialTheme.typography.labelSmall,
                    color = accent.accent,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "$stagedPct%",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    modifier = Modifier.testTag("watch_progress_stepper_value")
                )
                WatchStepperDonePill(
                    onClick = {
                        haptics.confirm()
                        onCommitProgress(item, stagedPct.toLong())
                        onDone()
                    },
                    containerColor = accent.accent,
                    contentColor = Color.Black,
                    modifier = Modifier.testTag("watch_progress_done_button")
                )
            }
        }

        StepperLevelIndicator(
            value = { stagedPct },
            valueProgression = progression,
            modifier = Modifier.align(Alignment.CenterStart)
        )
    }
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
    isDone: Boolean,
    overridePercent: Int? = null
) {
    val pct = overridePercent ?: if (isRunning) {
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
    fontSizePreset: WatchFontSizePreset = WatchFontSizePreset.MEDIUM,
    themeColorPreset: WatchThemeColorPreset = WatchThemeColorPreset.DYNAMIC,
    onSelectFontSizePreset: (WatchFontSizePreset) -> Unit = {},
    onOpenAppearance: () -> Unit = {},
    onSetKeepOverdueOnOriginalDate: (Boolean) -> Unit = {},
    onSetHideOverdueInFocusSwitcher: (Boolean) -> Unit = {},
    onSignInWithGoogle: () -> Unit,
    onSignInViaPhone: () -> Unit,
    onSignOut: () -> Unit,
    onSyncFromPhone: () -> Unit,
    onOpenPhoneApp: () -> Unit,
    onRequestNotificationPermission: () -> Unit
) {
    val context = LocalContext.current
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
                    style = watchHeroSerifStyle(),
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp)
                )
            }

            item(key = "acc_appearance") {
                FilledTonalButton(
                    onClick = {
                        haptics.select()
                        onOpenAppearance()
                    },
                    transformation = rememberSurfaceTransformation(transformationSpec),
                    modifier = Modifier
                        .transformedHeight(this, transformationSpec)
                        .fillMaxWidth()
                        .testTag("watch_open_appearance_button"),
                    icon = {
                        Icon(
                            imageVector = WatchCategoryIcons.Palette,
                            contentDescription = null
                        )
                    },
                    label = {
                        Text(
                            text = "Appearance",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    secondaryLabel = {
                        Text(
                            text = "${themeColorPreset.label} • ${fontSizePreset.label}",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                )
            }

            item(key = "acc_overdue_label") {
                Text(
                    text = "FOCUS & SCHEDULE",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 8.dp)
                )
            }

            item(key = "acc_keep_overdue_original") {
                SwitchButton(
                    checked = data.keepOverdueOnOriginalDate,
                    onCheckedChange = { checked ->
                        haptics.select()
                        onSetKeepOverdueOnOriginalDate(checked)
                    },
                    transformation = rememberSurfaceTransformation(transformationSpec),
                    modifier = Modifier
                        .transformedHeight(this, transformationSpec)
                        .fillMaxWidth()
                        .testTag("watch_settings_keep_overdue_original"),
                    label = {
                        Text(
                            text = "Overdue on true dates",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    secondaryLabel = {
                        Text(
                            text = "Schedule timeline",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                )
            }

            item(key = "acc_hide_overdue_switcher") {
                SwitchButton(
                    checked = data.hideOverdueInFocusSwitcher,
                    onCheckedChange = { checked ->
                        haptics.select()
                        onSetHideOverdueInFocusSwitcher(checked)
                    },
                    transformation = rememberSurfaceTransformation(transformationSpec),
                    modifier = Modifier
                        .transformedHeight(this, transformationSpec)
                        .fillMaxWidth()
                        .testTag("watch_settings_hide_overdue_switcher"),
                    label = {
                        Text(
                            text = "Hide overdue in Switcher",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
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
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        val avatarInitial = data.userName.trim().firstOrNull()
                            ?: data.userEmail.trim().firstOrNull()
                        when {
                            data.userPhotoUrl.isNotBlank() -> {
                                AsyncImage(
                                    model = ImageRequest.Builder(context)
                                        .data(data.userPhotoUrl)
                                        .crossfade(true)
                                        .build(),
                                    contentDescription = "Account avatar",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .testTag("watch_account_avatar_image")
                                )
                            }
                            avatarInitial != null -> {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = avatarInitial.uppercaseChar().toString(),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                            else -> {
                                Icon(
                                    imageVector = Icons.Rounded.AccountCircle,
                                    contentDescription = "Account avatar",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(34.dp)
                                )
                            }
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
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

@Composable
fun WatchAppearanceScreen(
    themeColorPreset: WatchThemeColorPreset,
    fontSizePreset: WatchFontSizePreset,
    edgeBlurEnabled: Boolean = false,
    mediaPlayerDetailView: Boolean = false,
    auroraBackdropEnabled: Boolean = false,
    auroraColorCycleEnabled: Boolean = false,
    confettiAndSparksEnabled: Boolean = true,
    glowProgressRingsEnabled: Boolean = true,
    shimmerLoadingEnabled: Boolean = true,
    cardTilt3dEnabled: Boolean = false,
    spotlightBeamStyle: com.example.wear.data.WatchSpotlightBeamStyle = com.example.wear.data.WatchSpotlightBeamStyle.BLINDING,
    liquidGlassEdgesEnabled: Boolean = false,
    iridescentFoilEnabled: Boolean = false,
    taskDeletionEffect: com.example.shared.SharedTaskDeletionEffect = com.example.shared.SharedTaskDeletionEffect.SPARKS,
    breathingFocusOrbEnabled: Boolean = false,
    onSelectThemeColorPreset: (WatchThemeColorPreset) -> Unit,
    onSelectFontSizePreset: (WatchFontSizePreset) -> Unit,
    onSetEdgeBlurEnabled: (Boolean) -> Unit = {},
    onSetMediaPlayerDetailView: (Boolean) -> Unit = {},
    onSetAuroraBackdropEnabled: (Boolean) -> Unit = {},
    onSetAuroraColorCycleEnabled: (Boolean) -> Unit = {},
    onSetConfettiAndSparksEnabled: (Boolean) -> Unit = {},
    onSetGlowProgressRingsEnabled: (Boolean) -> Unit = {},
    onSetShimmerLoadingEnabled: (Boolean) -> Unit = {},
    onSetCardTilt3dEnabled: (Boolean) -> Unit = {},
    onSetSpotlightBeamStyle: (com.example.wear.data.WatchSpotlightBeamStyle) -> Unit = {},
    onSetLiquidGlassEdgesEnabled: (Boolean) -> Unit = {},
    onSetIridescentFoilEnabled: (Boolean) -> Unit = {},
    onSetTaskDeletionEffect: (com.example.shared.SharedTaskDeletionEffect) -> Unit = {},
    onSetBreathingFocusOrbEnabled: (Boolean) -> Unit = {}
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
                .clipToBounds()
                .rotaryScrollableList(listState, rotaryFocusRequester)
                .testTag("watch_appearance_screen")
        ) {
            item(key = "app_header") {
                Text(
                    text = "Appearance",
                    style = watchHeroSerifStyle(),
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp)
                )
            }

            item(key = "app_color_label") {
                Text(
                    text = "THEME COLOR",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 8.dp)
                )
            }

            item(key = "app_color_presets") {
                val presetRows = remember { WatchThemeColorPreset.entries.chunked(2) }
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    presetRows.forEach { rowPresets ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            rowPresets.forEach { preset ->
                                val selected = preset == themeColorPreset
                                Button(
                                    onClick = {
                                        haptics.select()
                                        onSelectThemeColorPreset(preset)
                                    },
                                    colors = if (selected) {
                                        ButtonDefaults.buttonColors()
                                    } else {
                                        ButtonDefaults.filledTonalButtonColors()
                                    },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("watch_theme_color_${preset.name.lowercase()}")
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(12.dp)
                                                .clip(CircleShape)
                                                .background(Color(preset.swatchHex))
                                                .then(
                                                    if (selected) {
                                                        Modifier.border(1.5.dp, Color.White, CircleShape)
                                                    } else {
                                                        Modifier
                                                    }
                                                )
                                        )
                                        Text(
                                            text = preset.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item(key = "app_font_label") {
                Text(
                    text = "FONT SIZE",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 8.dp)
                )
            }

            item(key = "app_font_presets") {
                ButtonGroup(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    WatchFontSizePreset.entries.forEach { preset ->
                        val interaction = remember(preset) { MutableInteractionSource() }
                        val selected = fontSizePreset == preset
                        Button(
                            onClick = {
                                haptics.select()
                                onSelectFontSizePreset(preset)
                            },
                            interactionSource = interaction,
                            colors = if (selected) {
                                ButtonDefaults.buttonColors()
                            } else {
                                ButtonDefaults.filledTonalButtonColors()
                            },
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp),
                            modifier = Modifier
                                .weight(1f)
                                .animateWidth(interaction)
                                .testTag("watch_font_size_${preset.name.lowercase()}")
                        ) {
                            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                Text(
                                    text = preset.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }
            }

            item(key = "app_effects_label") {
                Text(
                    text = "VISUAL EFFECTS",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 8.dp)
                )
            }

            item(key = "app_edge_blur_toggle") {
                val blurSupported = isWatchEdgeBlurSupported()
                SwitchButton(
                    checked = blurSupported && edgeBlurEnabled,
                    onCheckedChange = { checked ->
                        haptics.select()
                        onSetEdgeBlurEnabled(checked)
                    },
                    enabled = blurSupported,
                    transformation = rememberSurfaceTransformation(transformationSpec),
                    modifier = Modifier
                        .transformedHeight(this, transformationSpec)
                        .fillMaxWidth()
                        .testTag("watch_settings_edge_blur"),
                    label = {
                        Text(
                            text = "Edge blur",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    secondaryLabel = {
                        Text(
                            text = if (blurSupported) "Top & bottom frost" else "Requires Wear OS 4+",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                )
            }

            item(key = "app_media_player_toggle") {
                SwitchButton(
                    checked = mediaPlayerDetailView,
                    onCheckedChange = { checked ->
                        haptics.select()
                        onSetMediaPlayerDetailView(checked)
                    },
                    transformation = rememberSurfaceTransformation(transformationSpec),
                    modifier = Modifier
                        .transformedHeight(this, transformationSpec)
                        .fillMaxWidth()
                        .testTag("watch_settings_media_player_detail"),
                    label = { Text("Media-player task view", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    secondaryLabel = { Text("Wallet controls in details", maxLines = 1, overflow = TextOverflow.Ellipsis) }
                )
            }

            item(key = "app_aurora_toggle") {
                SwitchButton(
                    checked = auroraBackdropEnabled,
                    onCheckedChange = { checked ->
                        haptics.select()
                        onSetAuroraBackdropEnabled(checked)
                    },
                    transformation = rememberSurfaceTransformation(transformationSpec),
                    modifier = Modifier
                        .transformedHeight(this, transformationSpec)
                        .fillMaxWidth()
                        .testTag("watch_settings_aurora_backdrop"),
                    label = { Text("Aurora backdrop", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    secondaryLabel = { Text("Subtle ambient glow", maxLines = 1, overflow = TextOverflow.Ellipsis) }
                )
            }

            if (auroraBackdropEnabled) {
                item(key = "app_aurora_cycle_toggle") {
                    SwitchButton(
                        checked = auroraColorCycleEnabled,
                        onCheckedChange = { checked ->
                            haptics.select()
                            onSetAuroraColorCycleEnabled(checked)
                        },
                        transformation = rememberSurfaceTransformation(transformationSpec),
                        modifier = Modifier
                            .transformedHeight(this, transformationSpec)
                            .fillMaxWidth()
                            .testTag("watch_settings_aurora_color_cycle"),
                        label = { Text("Cycle aurora colors", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        secondaryLabel = { Text("Smooth hue rotation", maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    )
                }
            }

            item(key = "app_confetti_toggle") {
                SwitchButton(
                    checked = confettiAndSparksEnabled,
                    onCheckedChange = { checked ->
                        haptics.select()
                        onSetConfettiAndSparksEnabled(checked)
                    },
                    transformation = rememberSurfaceTransformation(transformationSpec),
                    modifier = Modifier
                        .transformedHeight(this, transformationSpec)
                        .fillMaxWidth()
                        .testTag("watch_settings_confetti_sparks"),
                    label = { Text("Confetti & sparks", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    secondaryLabel = { Text("Milestones & deletes", maxLines = 1, overflow = TextOverflow.Ellipsis) }
                )
            }

            item(key = "app_spotlight_beam_style") {
                val isSoft = spotlightBeamStyle == com.example.wear.data.WatchSpotlightBeamStyle.SOFT
                SwitchButton(
                    checked = isSoft,
                    onCheckedChange = { useSoft ->
                        haptics.select()
                        onSetSpotlightBeamStyle(
                            if (useSoft) {
                                com.example.wear.data.WatchSpotlightBeamStyle.SOFT
                            } else {
                                com.example.wear.data.WatchSpotlightBeamStyle.BLINDING
                            }
                        )
                    },
                    transformation = rememberSurfaceTransformation(transformationSpec),
                    modifier = Modifier
                        .transformedHeight(this, transformationSpec)
                        .fillMaxWidth()
                        .testTag("watch_settings_spotlight_beam_style"),
                    label = { Text("Calm spotlight", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    secondaryLabel = {
                        Text(
                            text = if (isSoft) "Soft • Calm & pastel" else "Blinding • Bright & crisp",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                )
            }

            item(key = "app_glow_rings_toggle") {
                SwitchButton(
                    checked = glowProgressRingsEnabled,
                    onCheckedChange = { checked ->
                        haptics.select()
                        onSetGlowProgressRingsEnabled(checked)
                    },
                    transformation = rememberSurfaceTransformation(transformationSpec),
                    modifier = Modifier
                        .transformedHeight(this, transformationSpec)
                        .fillMaxWidth()
                        .testTag("watch_settings_glow_rings"),
                    label = { Text("Glowing progress rings", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    secondaryLabel = { Text("Soft luminous arcs", maxLines = 1, overflow = TextOverflow.Ellipsis) }
                )
            }

            item(key = "app_shimmer_toggle") {
                SwitchButton(
                    checked = shimmerLoadingEnabled,
                    onCheckedChange = { checked ->
                        haptics.select()
                        onSetShimmerLoadingEnabled(checked)
                    },
                    transformation = rememberSurfaceTransformation(transformationSpec),
                    modifier = Modifier
                        .transformedHeight(this, transformationSpec)
                        .fillMaxWidth()
                        .testTag("watch_settings_shimmer_loading"),
                    label = { Text("Shimmer loading", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    secondaryLabel = { Text("Animated sync placeholders", maxLines = 1, overflow = TextOverflow.Ellipsis) }
                )
            }

            item(key = "app_card_tilt_toggle") {
                SwitchButton(
                    checked = cardTilt3dEnabled,
                    onCheckedChange = { checked ->
                        haptics.select()
                        onSetCardTilt3dEnabled(checked)
                    },
                    transformation = rememberSurfaceTransformation(transformationSpec),
                    modifier = Modifier
                        .transformedHeight(this, transformationSpec)
                        .fillMaxWidth()
                        .testTag("watch_settings_card_tilt"),
                    label = { Text("3D card tilt", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    secondaryLabel = { Text("Subtle press perspective", maxLines = 1, overflow = TextOverflow.Ellipsis) }
                )
            }

            item(key = "app_phase2_header") {
                Text(
                    text = "ADVANCED SHADERS",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp, bottom = 2.dp)
                )
            }

            item(key = "app_liquid_glass_toggle") {
                val supported = com.example.wear.ui.components.isWatchOpticalShaderSupported()
                SwitchButton(
                    checked = liquidGlassEdgesEnabled && supported,
                    enabled = supported,
                    onCheckedChange = { checked ->
                        haptics.select()
                        onSetLiquidGlassEdgesEnabled(checked)
                    },
                    transformation = rememberSurfaceTransformation(transformationSpec),
                    modifier = Modifier
                        .transformedHeight(this, transformationSpec)
                        .fillMaxWidth()
                        .testTag("watch_settings_liquid_glass"),
                    label = { Text("Liquid glass edges", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    secondaryLabel = {
                        Text(
                            text = if (supported) "Edge refraction & rim" else "Needs Wear OS 4+",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                )
            }

            item(key = "app_iridescent_foil_toggle") {
                SwitchButton(
                    checked = iridescentFoilEnabled,
                    onCheckedChange = { checked ->
                        haptics.select()
                        onSetIridescentFoilEnabled(checked)
                    },
                    transformation = rememberSurfaceTransformation(transformationSpec),
                    modifier = Modifier
                        .transformedHeight(this, transformationSpec)
                        .fillMaxWidth()
                        .testTag("watch_settings_iridescent_foil"),
                    label = { Text("Iridescent foil", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    secondaryLabel = { Text("Wrist-tilt metallic sheen", maxLines = 1, overflow = TextOverflow.Ellipsis) }
                )
            }

            item(key = "app_ember_dissolve_toggle") {
                val isEmber = taskDeletionEffect == com.example.shared.SharedTaskDeletionEffect.EMBER_DISSOLVE
                SwitchButton(
                    checked = isEmber,
                    onCheckedChange = { checked ->
                        haptics.select()
                        onSetTaskDeletionEffect(
                            if (checked) com.example.shared.SharedTaskDeletionEffect.EMBER_DISSOLVE
                            else com.example.shared.SharedTaskDeletionEffect.SPARKS
                        )
                    },
                    transformation = rememberSurfaceTransformation(transformationSpec),
                    modifier = Modifier
                        .transformedHeight(this, transformationSpec)
                        .fillMaxWidth()
                        .testTag("watch_settings_ember_dissolve"),
                    label = { Text("Ember dissolve", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    secondaryLabel = {
                        Text(
                            text = if (isEmber) "Card burn on delete" else "Sparks on delete",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                )
            }

            item(key = "app_breathing_orb_toggle") {
                SwitchButton(
                    checked = breathingFocusOrbEnabled,
                    onCheckedChange = { checked ->
                        haptics.select()
                        onSetBreathingFocusOrbEnabled(checked)
                    },
                    transformation = rememberSurfaceTransformation(transformationSpec),
                    modifier = Modifier
                        .transformedHeight(this, transformationSpec)
                        .fillMaxWidth()
                        .testTag("watch_settings_breathing_orb"),
                    label = { Text("Breathing focus orb", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    secondaryLabel = { Text("Ambient Focus glow", maxLines = 1, overflow = TextOverflow.Ellipsis) }
                )
            }
        }
    }
}

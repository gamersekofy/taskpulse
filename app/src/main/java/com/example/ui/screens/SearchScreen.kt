package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.itemsIndexed
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.WorkItem
import com.example.data.WorkPriority
import com.example.data.WorkStatus
import com.example.data.toShared
import com.example.shared.SearchDueWindow
import com.example.shared.SearchStatusFilter
import com.example.shared.SharedRecurrenceEngine
import com.example.shared.SharedTaskMatchKind
import com.example.shared.SharedTaskSearchEngine
import com.example.shared.SharedTaskSearchFilter
import com.example.ui.DashboardData
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.PulsePullToRefreshBox
import com.example.ui.components.RegisterWindowEscapeHandler
import com.example.ui.components.WorkItemExpressiveCard
import com.example.ui.components.rememberExpressiveHaptics
import com.example.ui.theme.CardGroupPosition
import com.example.ui.theme.LocalConnectedListCards
import com.example.ui.theme.LocalPulseDensity

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SearchScreen(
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
    onCreateWorkItem: () -> Unit,
    filter: SharedTaskSearchFilter? = null,
    onUpdateQuery: ((String) -> Unit)? = null,
    onSetStatus: ((SearchStatusFilter) -> Unit)? = null,
    onTogglePriority: ((String) -> Unit)? = null,
    onSetDueWindow: ((SearchDueWindow) -> Unit)? = null,
    onToggleProjectId: ((String) -> Unit)? = null,
    onClearProjectIds: (() -> Unit)? = null,
    onClearAll: (() -> Unit)? = null,
    isRefreshing: Boolean = false,
    onRefresh: (() -> Unit)? = null,
    onFabExpandedChange: (Boolean) -> Unit = {},
    escapeEnabled: Boolean = true,
    onExitSearch: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val haptics = rememberExpressiveHaptics()
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    var isSearchFocused by remember { mutableStateOf(false) }

    val handleEscape: () -> Unit = {
        if (isSearchFocused) {
            focusManager.clearFocus()
            keyboardController?.hide()
        } else {
            onExitSearch?.invoke()
        }
    }
    RegisterWindowEscapeHandler(
        enabled = escapeEnabled,
        hasFocusedTextInput = { isSearchFocused },
        onClearTextFocus = {
            focusManager.clearFocus()
            keyboardController?.hide()
        },
        onDismiss = {
            onExitSearch?.invoke()
        }
    )
    val gridState = rememberLazyStaggeredGridState()
    val isAtTop by remember {
        derivedStateOf {
            gridState.firstVisibleItemIndex == 0 && gridState.firstVisibleItemScrollOffset < 120
        }
    }
    LaunchedEffect(isAtTop) {
        onFabExpandedChange(isAtTop)
    }

    var localQuery by rememberSaveable { mutableStateOf("") }
    var localStatusName by rememberSaveable { mutableStateOf(SearchStatusFilter.ALL.name) }
    var localPrioritiesCsv by rememberSaveable { mutableStateOf("") }
    var localProjectIdsCsv by rememberSaveable { mutableStateOf("") }
    var localDueWindowName by rememberSaveable { mutableStateOf(SearchDueWindow.ALL.name) }

    val query = filter?.query ?: localQuery
    val statusFilter = filter?.status
        ?: (SearchStatusFilter.entries.firstOrNull { it.name == localStatusName } ?: SearchStatusFilter.ALL)
    val dueWindow = filter?.dueWindow
        ?: (SearchDueWindow.entries.firstOrNull { it.name == localDueWindowName } ?: SearchDueWindow.ALL)
    val selectedPriorities = filter?.priorities ?: remember(localPrioritiesCsv) {
        localPrioritiesCsv.split(',').filter { it.isNotBlank() }.toSet()
    }
    val rawProjectIds = filter?.projectIds ?: remember(localProjectIdsCsv) {
        localProjectIdsCsv.split(',').filter { it.isNotBlank() }.toSet()
    }

    val validProjectIds = remember(rawProjectIds, data.projects) {
        val validCatalog = data.projects.mapTo(hashSetOf()) { it.id }
        rawProjectIds.filterTo(linkedSetOf()) { id ->
            id.isNotBlank() && (id == SharedRecurrenceEngine.INBOX_FILTER_KEY || id in validCatalog)
        }
    }

    val activeFilter = remember(query, statusFilter, selectedPriorities, validProjectIds, dueWindow) {
        SharedTaskSearchFilter(
            query = query,
            status = statusFilter,
            priorities = selectedPriorities,
            projectIds = validProjectIds,
            dueWindow = dueWindow
        )
    }

    val sharedProjects = remember(data.projects) { data.projects.map { it.toShared() } }
    val sharedItems = remember(data.workItems) { data.workItems.map { it.toShared() } }
    val itemsById = remember(data.workItems) { data.workItems.associateBy { it.id } }

    val results = remember(sharedItems, sharedProjects, activeFilter, nowMillis) {
        SharedTaskSearchEngine.search(
            items = sharedItems,
            projects = sharedProjects,
            filter = activeFilter,
            nowMillis = nowMillis
        )
    }

    val setQueryValue: (String) -> Unit = { next ->
        if (onUpdateQuery != null) onUpdateQuery(next) else localQuery = next
    }
    val setStatusValue: (SearchStatusFilter) -> Unit = { next ->
        if (onSetStatus != null) onSetStatus(next) else localStatusName = next.name
    }
    val togglePriorityValue: (String) -> Unit = { priKey ->
        if (onTogglePriority != null) {
            onTogglePriority(priKey)
        } else {
            val next = if (priKey in selectedPriorities) selectedPriorities - priKey else selectedPriorities + priKey
            localPrioritiesCsv = next.joinToString(",")
        }
    }
    val setDueWindowValue: (SearchDueWindow) -> Unit = { next ->
        if (onSetDueWindow != null) onSetDueWindow(next) else localDueWindowName = next.name
    }
    val toggleProjectValue: (String) -> Unit = { projKey ->
        if (onToggleProjectId != null) {
            onToggleProjectId(projKey)
        } else {
            val next = if (projKey in validProjectIds) validProjectIds - projKey else validProjectIds + projKey
            localProjectIdsCsv = next.joinToString(",")
        }
    }
    val clearProjectSelection: () -> Unit = {
        if (onClearProjectIds != null) {
            onClearProjectIds()
        } else {
            validProjectIds.forEach { id -> onToggleProjectId?.invoke(id) }
            localProjectIdsCsv = ""
        }
    }

    val resetFilters = {
        haptics.select()
        if (onClearAll != null) {
            onClearAll()
        } else {
            localQuery = ""
            localStatusName = SearchStatusFilter.ALL.name
            localPrioritiesCsv = ""
            localProjectIdsCsv = ""
            localDueWindowName = SearchDueWindow.ALL.name
        }
    }

    val density = LocalPulseDensity.current
    val connectedCards = LocalConnectedListCards.current
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val contentWidthDp = (maxWidth - density.screenHorizontalPadding * 2).coerceAtLeast(0.dp)
        val isSingleColumn = contentWidthDp < (660.dp + density.listSpacing)
        val groupSpacing = if (connectedCards && isSingleColumn) 2.dp else density.listSpacing
        val headerBottomGap = if (connectedCards && isSingleColumn) (density.listSpacing - 2.dp).coerceAtLeast(0.dp) else 0.dp

        PulsePullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier.fillMaxSize()
        ) {
        LazyVerticalStaggeredGrid(
            state = gridState,
            columns = StaggeredGridCells.Adaptive(minSize = 330.dp),
            modifier = Modifier
                .fillMaxSize()
                .testTag("search_results_grid"),
            contentPadding = PaddingValues(
                start = density.screenHorizontalPadding,
                end = density.screenHorizontalPadding,
                top = density.screenTopPadding,
                bottom = 96.dp
            ),
            verticalItemSpacing = groupSpacing,
            horizontalArrangement = Arrangement.spacedBy(density.listSpacing)
        ) {
            item(span = StaggeredGridItemSpan.FullLine) {
                Column(
                    modifier = Modifier.padding(bottom = headerBottomGap),
                    verticalArrangement = Arrangement.spacedBy(density.listSpacing)
                ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { raw ->
                        val sanitized = raw.replace("\n", "")
                        if (sanitized.length <= 100) setQueryValue(sanitized)
                    },
                    placeholder = { Text("Search tasks...") },
                    leadingIcon = {
                        Icon(Icons.Rounded.Search, contentDescription = null)
                    },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(
                                onClick = {
                                    haptics.select()
                                    setQueryValue("")
                                },
                                modifier = Modifier.testTag("search_clear_query_button")
                            ) {
                                Icon(Icons.Rounded.Close, contentDescription = "Clear search query")
                            }
                        }
                    },
                    minLines = 1,
                    maxLines = 2,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged { isSearchFocused = it.isFocused }
                        .onPreviewKeyEvent { event ->
                            if (escapeEnabled &&
                                event.key == Key.Escape &&
                                event.type == KeyEventType.KeyDown &&
                                event.nativeKeyEvent.repeatCount == 0
                            ) {
                                handleEscape()
                                true
                            } else {
                                false
                            }
                        }
                        .testTag("search_query_input")
                )

                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.FilterList,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = if (activeFilter.activeFilterCount > 0) {
                                        "Filters (${activeFilter.activeFilterCount})"
                                    } else {
                                        "Filters"
                                    },
                                    style = MaterialTheme.typography.titleSmall
                                )
                            }
                            if (!activeFilter.isDefault) {
                                TextButton(
                                    onClick = resetFilters,
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("search_reset_filters_button")
                                ) {
                                    Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Reset")
                                }
                            }
                        }

                        // Status + Divider + Icon-only Priority filter row
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            SearchStatusFilter.entries.forEach { st ->
                                FilterChip(
                                    selected = statusFilter == st,
                                    onClick = {
                                        haptics.select()
                                        setStatusValue(st)
                                    },
                                    label = { Text(st.label, maxLines = 1) },
                                    modifier = Modifier
                                        .align(Alignment.CenterVertically)
                                        .testTag("search_status_chip_${st.name.lowercase()}")
                                )
                            }

                            VerticalDivider(
                                thickness = 1.dp,
                                color = MaterialTheme.colorScheme.outlineVariant,
                                modifier = Modifier
                                    .align(Alignment.CenterVertically)
                                    .height(22.dp)
                                    .padding(horizontal = 2.dp)
                            )

                            WorkPriority.entries.forEach { pri ->
                                val isSelected = pri.name in selectedPriorities
                                FilterChip(
                                    selected = isSelected,
                                    onClick = {
                                        haptics.select()
                                        togglePriorityValue(pri.name)
                                    },
                                    label = {
                                        Icon(
                                            imageVector = pri.icon,
                                            contentDescription = "${pri.label} priority filter",
                                            modifier = Modifier.size(18.dp)
                                        )
                                    },
                                    modifier = Modifier
                                        .align(Alignment.CenterVertically)
                                        .testTag("search_priority_chip_${pri.name.lowercase()}")
                                )
                            }
                        }

                        // Due / Schedule window filter chips
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            SearchDueWindow.entries.forEach { win ->
                                FilterChip(
                                    selected = dueWindow == win,
                                    onClick = {
                                        haptics.select()
                                        setDueWindowValue(win)
                                    },
                                    label = { Text(win.label, maxLines = 1) },
                                    modifier = Modifier.testTag("search_due_chip_${win.name.lowercase()}")
                                )
                            }
                        }

                        // Multi-select Project + Inbox filter chips
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FilterChip(
                                selected = validProjectIds.isEmpty(),
                                onClick = {
                                    haptics.select()
                                    clearProjectSelection()
                                },
                                label = { Text("All", maxLines = 1) },
                                modifier = Modifier.testTag("search_project_chip_all")
                            )
                            val inboxSelected = SharedRecurrenceEngine.INBOX_FILTER_KEY in validProjectIds
                            FilterChip(
                                selected = inboxSelected,
                                onClick = {
                                    haptics.select()
                                    toggleProjectValue(SharedRecurrenceEngine.INBOX_FILTER_KEY)
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.Inbox,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                label = { Text(SharedRecurrenceEngine.INBOX_DISPLAY_NAME, maxLines = 1) },
                                modifier = Modifier.testTag("search_project_chip_inbox")
                            )
                            data.projects.forEach { proj ->
                                val isSelected = proj.id in validProjectIds
                                FilterChip(
                                    selected = isSelected,
                                    onClick = {
                                        haptics.select()
                                        toggleProjectValue(proj.id)
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = proj.icon.vector,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = proj.name,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    modifier = Modifier.testTag("search_project_chip_${proj.id}")
                                )
                            }
                        }
                    }
                }

                val hasFuzzy = results.any { it.matchKind == SharedTaskMatchKind.FUZZY }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (results.size == 1) "1 matching task" else "${results.size} matching tasks",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (query.isNotBlank() && hasFuzzy) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                        ) {
                            Text(
                                text = "Close matches",
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
        }

        if (results.isEmpty()) {
            item(span = StaggeredGridItemSpan.FullLine) {
                EmptyStateCard(
                    title = if (activeFilter.isDefault) "No tasks yet" else "No matching tasks",
                    subtitle = if (activeFilter.isDefault) {
                        "Add a task to get started."
                    } else {
                        "Try another search or clear filters."
                    },
                    actionLabel = if (activeFilter.isDefault) "Add task" else "Clear filters",
                    onAction = if (activeFilter.isDefault) onCreateWorkItem else resetFilters
                )
            }
        } else {
            itemsIndexed(results, key = { _, res -> res.item.id }) { idx, res ->
                val workItem = itemsById[res.item.id] ?: return@itemsIndexed
                val project = data.projectFor(workItem.projectId)
                WorkItemExpressiveCard(
                    item = workItem,
                    project = project,
                    nowMillis = nowMillis,
                    onStartOrPause = { onStartOrPauseItem(workItem) },
                    onToggleComplete = {
                        if (workItem.statusEnum == WorkStatus.DONE) {
                            onReopenItem(workItem)
                        } else {
                            onCompleteItem(workItem)
                        }
                    },
                    onClick = { onInspectItem(workItem) },
                    onEdit = { onEditItem(workItem) },
                    onAdvancePhase = { onAdvancePhase(workItem) },
                    onPostpone = { onPostponeItem(workItem) },
                    onDuplicate = { onDuplicateItem(workItem) },
                    onDelete = { onDeleteItem(workItem) },
                    cardPosition = if (isSingleColumn) {
                        CardGroupPosition.forIndex(idx, results.size)
                    } else {
                        CardGroupPosition.SINGLE
                    }
                )
            }
        }
    }
    }
    }
}

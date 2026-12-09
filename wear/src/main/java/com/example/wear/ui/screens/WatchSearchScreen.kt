package com.example.wear.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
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
import androidx.wear.compose.material3.FilledTonalButton
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.lazy.rememberTransformationSpec
import androidx.wear.compose.material3.lazy.transformedHeight
import com.example.shared.SearchDueWindow
import com.example.shared.SearchStatusFilter
import com.example.shared.SharedProject
import com.example.shared.SharedRecurrenceEngine
import com.example.shared.SharedTaskSearchEngine
import com.example.shared.SharedTaskSearchFilter
import com.example.shared.SharedWorkItem
import com.example.wear.data.WatchDashboardData
import com.example.wear.data.WatchProjectColor
import com.example.wear.data.WatchProjectIcon
import com.example.wear.data.WatchWorkPriority
import com.example.wear.data.icon
import com.example.wear.ui.WatchListDefaults
import com.example.wear.ui.components.WatchProjectBadge
import com.example.wear.ui.components.WatchWorkItemCard
import com.example.wear.ui.components.rememberSurfaceTransformation
import com.example.wear.ui.components.rememberWatchTextInputLauncher
import com.example.wear.ui.icons.WatchSyncAndEditorIcons
import com.example.wear.ui.rememberNow
import com.example.wear.ui.rememberRotaryFocusRequester
import com.example.wear.ui.rotaryScrollableList
import com.example.wear.ui.theme.WatchHeroSerifStyle
import com.example.wear.ui.theme.rememberWatchHaptics

@Composable
fun WatchSearchPage(
    data: WatchDashboardData,
    onInspectItem: (SharedWorkItem) -> Unit,
    onToggleFocus: (SharedWorkItem) -> Unit
) {
    val haptics = rememberWatchHaptics()
    val listState = rememberTransformingLazyColumnState()
    val transformationSpec = rememberTransformationSpec()
    val rotaryFocusRequester = rememberRotaryFocusRequester()

    var query by rememberSaveable { mutableStateOf("") }
    var statusFilterName by rememberSaveable { mutableStateOf(SearchStatusFilter.ALL.name) }
    var selectedPriorities by remember { mutableStateOf<Set<String>>(emptySet()) }
    var selectedProjectIds by rememberSaveable { mutableStateOf<List<String>>(emptyList()) }
    var dueWindowName by rememberSaveable { mutableStateOf(SearchDueWindow.ALL.name) }
    var showFilters by remember { mutableStateOf(false) }

    val statusFilter = SearchStatusFilter.entries.firstOrNull { it.name == statusFilterName }
        ?: SearchStatusFilter.ALL
    val dueWindow = SearchDueWindow.entries.firstOrNull { it.name == dueWindowName }
        ?: SearchDueWindow.ALL

    val validProjectIds = remember(selectedProjectIds, data.projects) {
        val known = data.projects.mapTo(mutableSetOf()) { it.id }
        selectedProjectIds.filterTo(linkedSetOf()) { id ->
            id == SharedRecurrenceEngine.INBOX_FILTER_KEY || id in known
        }
    }

    val effectiveFilter = remember(query, statusFilter, selectedPriorities, validProjectIds, dueWindow) {
        SharedTaskSearchFilter(
            query = query,
            status = statusFilter,
            priorities = selectedPriorities,
            projectIds = validProjectIds,
            dueWindow = dueWindow
        )
    }

    val launchSearchInput = rememberWatchTextInputLauncher(
        promptLabel = "Search tasks",
        currentValue = query
    ) { spoken ->
        query = spoken
    }

    if (showFilters) {
        BackHandler { showFilters = false }
        WatchSearchFilterSubScreen(
            projects = data.projects,
            selectedProjectIds = effectiveFilter.projectIds,
            selectedDueWindow = dueWindow,
            onToggleProject = { projId ->
                selectedProjectIds = if (projId == null) {
                    emptyList()
                } else {
                    val current = validProjectIds.toMutableSet()
                    if (projId in current) current.remove(projId) else current.add(projId)
                    current.toList()
                }
            },
            onSelectDueWindow = { window ->
                dueWindowName = window.name
            },
            onResetAll = {
                query = ""
                statusFilterName = SearchStatusFilter.ALL.name
                selectedPriorities = emptySet()
                selectedProjectIds = emptyList()
                dueWindowName = SearchDueWindow.ALL.name
                showFilters = false
            },
            onDone = { showFilters = false }
        )
        return
    }

    val now by rememberNow(periodMillis = 60_000L)
    val results = remember(data.workItems, data.projects, effectiveFilter, now / 60_000L) {
        SharedTaskSearchEngine.search(
            items = data.workItems,
            projects = data.projects,
            filter = effectiveFilter,
            nowMillis = now
        )
    }

    val extraFilterSummary = remember(effectiveFilter.projectIds, dueWindow, data.projects) {
        buildList {
            if (SharedRecurrenceEngine.INBOX_FILTER_KEY in effectiveFilter.projectIds) {
                add(SharedRecurrenceEngine.INBOX_DISPLAY_NAME)
            }
            effectiveFilter.projectIds.forEach { id ->
                if (id != SharedRecurrenceEngine.INBOX_FILTER_KEY) {
                    data.projectFor(id)?.name?.let { add(it) }
                }
            }
            if (dueWindow != SearchDueWindow.ALL) {
                add(dueWindow.label)
            }
        }.joinToString(" • ")
    }

    ScreenScaffold(scrollState = listState) { contentPadding ->
        TransformingLazyColumn(
            state = listState,
            contentPadding = WatchListDefaults.edgeAwareContentPadding(contentPadding),
            modifier = Modifier
                .fillMaxSize()
                .clipToBounds()
                .rotaryScrollableList(listState, rotaryFocusRequester)
        ) {
            item(key = "search_header") {
                Text(
                    text = "Search",
                    style = WatchHeroSerifStyle,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }

            item(key = "search_query_btn") {
                FilledTonalButton(
                    onClick = {
                        haptics.select()
                        launchSearchInput()
                    },
                    transformation = rememberSurfaceTransformation(transformationSpec),
                    modifier = Modifier
                        .transformedHeight(this, transformationSpec)
                        .fillMaxWidth()
                        .testTag("watch_search_query_button"),
                    icon = { Icon(WatchSyncAndEditorIcons.Search, contentDescription = null) },
                    label = {
                        Text(
                            text = query.ifBlank { "Search tasks..." },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    secondaryLabel = if (query.isNotBlank()) {
                        { Text("Tap to edit query") }
                    } else {
                        { Text("Title, notes, project (fuzzy)") }
                    }
                )
            }

            if (query.isNotBlank()) {
                item(key = "search_clear_query") {
                    FilledTonalButton(
                        onClick = {
                            haptics.select()
                            query = ""
                        },
                        transformation = rememberSurfaceTransformation(transformationSpec),
                        modifier = Modifier
                            .transformedHeight(this, transformationSpec)
                            .fillMaxWidth()
                            .testTag("watch_search_clear_button"),
                        icon = { Icon(Icons.Rounded.Clear, contentDescription = null) },
                        label = { Text("Clear Query") }
                    )
                }
            }

            item(key = "search_status_group") {
                ButtonGroup(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    SearchStatusFilter.entries.forEach { option ->
                        val interaction = remember(option) { MutableInteractionSource() }
                        val selected = statusFilter == option
                        Button(
                            onClick = {
                                haptics.select()
                                statusFilterName = option.name
                            },
                            interactionSource = interaction,
                            colors = if (selected) {
                                ButtonDefaults.buttonColors()
                            } else {
                                ButtonDefaults.filledTonalButtonColors()
                            },
                            modifier = Modifier
                                .weight(1f)
                                .animateWidth(interaction)
                                .testTag("watch_search_status_${option.name.lowercase()}")
                        ) {
                            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                Text(
                                    text = option.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            item(key = "search_priority_group") {
                ButtonGroup(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    WatchWorkPriority.entries.forEach { p ->
                        val interaction = remember(p) { MutableInteractionSource() }
                        val selected = p.name in selectedPriorities
                        Button(
                            onClick = {
                                haptics.select()
                                selectedPriorities = if (selected) {
                                    selectedPriorities - p.name
                                } else {
                                    selectedPriorities + p.name
                                }
                            },
                            interactionSource = interaction,
                            colors = if (selected) {
                                ButtonDefaults.buttonColors()
                            } else {
                                ButtonDefaults.filledTonalButtonColors()
                            },
                            modifier = Modifier
                                .weight(1f)
                                .animateWidth(interaction)
                                .testTag("watch_search_priority_${p.name.lowercase()}")
                        ) {
                            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = p.icon(),
                                    contentDescription = "${p.label} priority",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            item(key = "search_filters_btn") {
                FilledTonalButton(
                    onClick = {
                        haptics.select()
                        showFilters = true
                    },
                    transformation = rememberSurfaceTransformation(transformationSpec),
                    modifier = Modifier
                        .transformedHeight(this, transformationSpec)
                        .fillMaxWidth()
                        .testTag("watch_search_filters_button"),
                    icon = { Icon(WatchSyncAndEditorIcons.FilterList, contentDescription = null) },
                    label = {
                        Text(
                            text = if (extraFilterSummary.isBlank()) "Project & Date Filters" else extraFilterSummary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                )
            }

            item(key = "search_count") {
                Text(
                    text = "${results.size} ${if (results.size == 1) "RESULT" else "RESULTS"}",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                )
            }

            if (results.isEmpty()) {
                item(key = "search_empty") {
                    Card(
                        onClick = {
                            haptics.select()
                            query = ""
                            statusFilterName = SearchStatusFilter.ALL.name
                            selectedPriorities = emptySet()
                            selectedProjectIds = emptyList()
                            dueWindowName = SearchDueWindow.ALL.name
                        },
                        transformation = rememberSurfaceTransformation(transformationSpec),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                        modifier = Modifier
                            .transformedHeight(this, transformationSpec)
                            .fillMaxWidth()
                            .testTag("watch_search_empty_card")
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (effectiveFilter.isDefault) {
                                    "No work items yet."
                                } else {
                                    "No matching work items. Tap to reset filters."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            } else {
                items(results, key = { "sr_${it.item.id}" }) { result ->
                    WatchWorkItemCard(
                        item = result.item,
                        project = result.project,
                        transformation = rememberSurfaceTransformation(transformationSpec),
                        modifier = Modifier.transformedHeight(this, transformationSpec),
                        onInspect = {
                            haptics.select()
                            onInspectItem(result.item)
                        },
                        onToggleFocus = {
                            haptics.confirm()
                            onToggleFocus(result.item)
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun WatchSearchFilterSubScreen(
    projects: List<SharedProject>,
    selectedProjectIds: Set<String>,
    selectedDueWindow: SearchDueWindow,
    onToggleProject: (String?) -> Unit,
    onSelectDueWindow: (SearchDueWindow) -> Unit,
    onResetAll: () -> Unit,
    onDone: () -> Unit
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
            item(key = "sf_header") {
                Text(
                    text = "Filters",
                    style = WatchHeroSerifStyle,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp)
                )
            }

            item(key = "sf_done") {
                Button(
                    onClick = {
                        haptics.confirm()
                        onDone()
                    },
                    transformation = rememberSurfaceTransformation(transformationSpec),
                    modifier = Modifier
                        .transformedHeight(this, transformationSpec)
                        .fillMaxWidth()
                        .testTag("watch_search_filters_done"),
                    icon = { Icon(Icons.Rounded.Check, contentDescription = null) },
                    label = { Text("Apply") }
                )
            }

            item(key = "sf_due_label") {
                Text(
                    text = "DATE WINDOW",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 8.dp)
                )
            }

            items(SearchDueWindow.entries, key = { "due_${it.name}" }) { window ->
                val selected = selectedDueWindow == window
                val itemModifier = Modifier
                    .transformedHeight(this, transformationSpec)
                    .fillMaxWidth()
                    .testTag("watch_search_due_${window.name.lowercase()}")
                val transform = rememberSurfaceTransformation(transformationSpec)
                if (selected) {
                    Button(
                        onClick = {
                            haptics.select()
                            onSelectDueWindow(window)
                        },
                        transformation = transform,
                        modifier = itemModifier,
                        label = {
                            Text(
                                text = window.label,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    )
                } else {
                    FilledTonalButton(
                        onClick = {
                            haptics.select()
                            onSelectDueWindow(window)
                        },
                        transformation = transform,
                        modifier = itemModifier,
                        label = {
                            Text(
                                text = window.label,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    )
                }
            }

            item(key = "sf_proj_label") {
                Text(
                    text = "WORKSPACE",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 8.dp)
                )
            }

            item(key = "sf_proj_all") {
                val selected = selectedProjectIds.isEmpty()
                val itemModifier = Modifier
                    .transformedHeight(this, transformationSpec)
                    .fillMaxWidth()
                    .testTag("watch_search_project_all")
                val transform = rememberSurfaceTransformation(transformationSpec)
                if (selected) {
                    Button(
                        onClick = {
                            haptics.select()
                            onToggleProject(null)
                        },
                        transformation = transform,
                        modifier = itemModifier,
                        label = { Text("All Workspaces") }
                    )
                } else {
                    FilledTonalButton(
                        onClick = {
                            haptics.select()
                            onToggleProject(null)
                        },
                        transformation = transform,
                        modifier = itemModifier,
                        label = { Text("All Workspaces") }
                    )
                }
            }

            item(key = "sf_proj_inbox") {
                val selected = SharedRecurrenceEngine.INBOX_FILTER_KEY in selectedProjectIds
                val itemModifier = Modifier
                    .transformedHeight(this, transformationSpec)
                    .fillMaxWidth()
                    .testTag("watch_search_project_inbox")
                val transform = rememberSurfaceTransformation(transformationSpec)
                if (selected) {
                    Button(
                        onClick = {
                            haptics.select()
                            onToggleProject(SharedRecurrenceEngine.INBOX_FILTER_KEY)
                        },
                        transformation = transform,
                        modifier = itemModifier,
                        icon = {
                            WatchProjectBadge(
                                color = WatchProjectColor.SKY,
                                vector = WatchSyncAndEditorIcons.Inbox,
                                size = 22.dp
                            )
                        },
                        label = {
                            Text(
                                text = SharedRecurrenceEngine.INBOX_DISPLAY_NAME,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    )
                } else {
                    FilledTonalButton(
                        onClick = {
                            haptics.select()
                            onToggleProject(SharedRecurrenceEngine.INBOX_FILTER_KEY)
                        },
                        transformation = transform,
                        modifier = itemModifier,
                        icon = {
                            WatchProjectBadge(
                                color = WatchProjectColor.SKY,
                                vector = WatchSyncAndEditorIcons.Inbox,
                                size = 22.dp
                            )
                        },
                        label = {
                            Text(
                                text = SharedRecurrenceEngine.INBOX_DISPLAY_NAME,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    )
                }
            }

            items(projects, key = { "sf_p_${it.id}" }) { proj ->
                val accent = WatchProjectColor.safeValueOf(proj.colorKey)
                val icon = WatchProjectIcon.safeValueOf(proj.iconKey)
                val selected = proj.id in selectedProjectIds
                val itemModifier = Modifier
                    .transformedHeight(this, transformationSpec)
                    .fillMaxWidth()
                    .testTag("watch_search_project_${proj.id}")
                val transform = rememberSurfaceTransformation(transformationSpec)
                if (selected) {
                    Button(
                        onClick = {
                            haptics.select()
                            onToggleProject(proj.id)
                        },
                        transformation = transform,
                        modifier = itemModifier,
                        icon = { WatchProjectBadge(color = accent, icon = icon, size = 22.dp) },
                        label = {
                            Text(
                                text = proj.name,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    )
                } else {
                    FilledTonalButton(
                        onClick = {
                            haptics.select()
                            onToggleProject(proj.id)
                        },
                        transformation = transform,
                        modifier = itemModifier,
                        icon = { WatchProjectBadge(color = accent, icon = icon, size = 22.dp) },
                        label = {
                            Text(
                                text = proj.name,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    )
                }
            }

            item(key = "sf_reset") {
                FilledTonalButton(
                    onClick = {
                        haptics.select()
                        onResetAll()
                    },
                    transformation = rememberSurfaceTransformation(transformationSpec),
                    modifier = Modifier
                        .transformedHeight(this, transformationSpec)
                        .fillMaxWidth()
                        .testTag("watch_search_reset_filters"),
                    icon = { Icon(Icons.Rounded.Clear, contentDescription = null) },
                    label = { Text("Reset All Filters") }
                )
            }
        }
    }
}

package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfo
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusTarget
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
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
import com.example.nlp.AiCoreTaskEnhancer
import com.example.shared.NlpParsedTask
import com.example.shared.SharedRecurrenceEngine
import com.example.shared.TodayProgressCalculator
import com.example.ui.DashboardData
import com.example.ui.TimeFormatting
import com.example.ui.components.DeadlineBadge
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.LiveSessionHeroCard
import com.example.ui.components.WorkItemExpressiveCard
import com.example.ui.components.bouncyPressScale
import com.example.ui.components.rememberExpressiveHaptics
import com.example.ui.computeFocusAdaptiveMetrics
import com.example.ui.isFocusHeightMediumOrLarger
import com.example.ui.isFocusWidthExpandedOrLarger
import com.example.ui.sheets.WorkItemDraft
import com.example.ui.theme.CondensedStatStyle
import com.example.ui.theme.DarkMintTertiary
import com.example.ui.theme.MintTertiary
import kotlinx.coroutines.delay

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
    onEditItem: (WorkItem) -> Unit,
    onPostponeItem: (WorkItem) -> Unit,
    onDuplicateItem: (WorkItem) -> Unit,
    onDeleteItem: (WorkItem) -> Unit,
    onCreateWorkItem: () -> Unit,
    onCreateProject: () -> Unit,
    onQuickCreateParsed: (NlpParsedTask) -> Unit,
    onRefineParsedDraft: (WorkItemDraft) -> Unit,
    autoFocusQuickCapture: Boolean = false,
    onQuickCaptureFocusConsumed: () -> Unit = {},
    smartCaptureAiEnabled: Boolean = true,
    defaultWorkMinutes: Int = 25,
    defaultBreakMinutes: Int = 5,
    defaultWorkPeriods: Int = 2,
    onFabExpandedChange: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val activeOrPaused = data.activeRunningItem ?: data.pausedItem

    val queueItems = data.workItems
        .filter { it.id != activeOrPaused?.id && it.statusEnum != WorkStatus.DONE }
        .sortedWith(
            compareBy<WorkItem>(
                { if (it.scheduledStartMillis > 0L) it.scheduledStartMillis else Long.MAX_VALUE },
                { if (it.deadlineMillis > 0L) it.deadlineMillis else Long.MAX_VALUE }
            )
        )

    val completedToday = data.workItems
        .filter { it.statusEnum == WorkStatus.DONE }
        .sortedByDescending { it.updatedAt?.toDate()?.time ?: 0L }
        .take(5)

    val urgentDeadlines = data.workItems
        .filter { it.statusEnum != WorkStatus.DONE && it.deadlineMillis > 0L }
        .sortedBy { it.deadlineMillis }
        .take(4)

    val configuration = LocalConfiguration.current
    val adaptiveInfo = currentWindowAdaptiveInfo()

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        // Compute responsive layout from IME-invariant WindowSizeClass & Configuration so opening
        // the keyboard on portrait phones or landscape tablets never flips panes or unmounts inputs.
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
                        .weight(1.3f)
                        .fillMaxHeight(),
                    contentPadding = PaddingValues(top = 12.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    item {
                        FocusHeroSection(
                            activeOrPaused = activeOrPaused,
                            topQueueItem = queueItems.firstOrNull(),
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
                            onCreateProject = onCreateProject,
                            onCreateWorkItem = onCreateWorkItem
                        )
                    }

                    item {
                        QuickCaptureCard(
                            data = data,
                            nowMillis = nowMillis,
                            autoFocus = autoFocusQuickCapture,
                            onFocusConsumed = onQuickCaptureFocusConsumed,
                            smartCaptureAiEnabled = smartCaptureAiEnabled,
                            defaultWorkMinutes = defaultWorkMinutes,
                            defaultBreakMinutes = defaultBreakMinutes,
                            defaultWorkPeriods = defaultWorkPeriods,
                            onQuickCreate = onQuickCreateParsed,
                            onRefine = onRefineParsedDraft
                        )
                    }

                    item {
                        SectionHeaderRow(
                            title = "Scheduled & Ready",
                            countLabel = "${queueItems.size} active",
                            onAddClick = onCreateWorkItem
                        )
                    }

                    if (queueItems.isEmpty() && activeOrPaused == null) {
                        item {
                            EmptyStateCard(
                                title = "Your focus queue is clear",
                                subtitle = "Add a work item to Inbox or a project with your preferred start time, Pomodoro sessions, and deadline.",
                                actionLabel = "Add Work Item",
                                onAction = onCreateWorkItem
                            )
                        }
                    } else {
                        items(queueItems, key = { it.id }) { item ->
                            WorkItemExpressiveCard(
                                item = item,
                                project = data.projectFor(item.projectId),
                                nowMillis = nowMillis,
                                onStartOrPause = { onStartOrPauseItem(item) },
                                onToggleComplete = {
                                    if (item.statusEnum == WorkStatus.DONE) onReopenItem(item)
                                    else onCompleteItem(item)
                                },
                                onClick = { onInspectItem(item) },
                                onEdit = { onEditItem(item) },
                                onAdvancePhase = { onAdvancePhase(item) },
                                onPostpone = { onPostponeItem(item) },
                                onDuplicate = { onDuplicateItem(item) },
                                onDelete = { onDeleteItem(item) }
                            )
                        }
                    }

                    if (completedToday.isNotEmpty()) {
                        item {
                            Text(
                                text = "Recently Completed",
                                style = MaterialTheme.typography.titleLarge,
                                modifier = Modifier.padding(top = 8.dp)
                            )
                        }
                        items(completedToday, key = { "done_${it.id}" }) { item ->
                            WorkItemExpressiveCard(
                                item = item,
                                project = data.projectFor(item.projectId),
                                nowMillis = nowMillis,
                                onStartOrPause = {},
                                onToggleComplete = { onReopenItem(item) },
                                onClick = { onInspectItem(item) },
                                onDuplicate = { onDuplicateItem(item) },
                                onDelete = { onDeleteItem(item) }
                            )
                        }
                    }
                }

                LazyColumn(
                    state = tabletSecondaryListState,
                    modifier = Modifier
                        .weight(0.95f)
                        .fillMaxHeight(),
                    contentPadding = PaddingValues(top = 12.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    item {
                        TodayProgressCard(data = data, nowMillis = nowMillis)
                    }
                    item {
                        DeadlineRadarCard(
                            urgentDeadlines = urgentDeadlines,
                            data = data,
                            nowMillis = nowMillis,
                            onInspectItem = onInspectItem
                        )
                    }
                }
            }
        } else {
            LazyColumn(
                state = phoneListState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    FocusHeroSection(
                        activeOrPaused = activeOrPaused,
                        topQueueItem = queueItems.firstOrNull(),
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
                        onCreateProject = onCreateProject,
                        onCreateWorkItem = onCreateWorkItem
                    )
                }

                item {
                    QuickCaptureCard(
                        data = data,
                        nowMillis = nowMillis,
                        autoFocus = autoFocusQuickCapture,
                        onFocusConsumed = onQuickCaptureFocusConsumed,
                        smartCaptureAiEnabled = smartCaptureAiEnabled,
                        defaultWorkMinutes = defaultWorkMinutes,
                        defaultBreakMinutes = defaultBreakMinutes,
                        defaultWorkPeriods = defaultWorkPeriods,
                        onQuickCreate = onQuickCreateParsed,
                        onRefine = onRefineParsedDraft
                    )
                }

                if (isPhoneLandscape) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            TodayProgressCard(
                                data = data,
                                nowMillis = nowMillis,
                                modifier = Modifier.weight(1f)
                            )
                            if (urgentDeadlines.isNotEmpty()) {
                                DeadlineRadarCard(
                                    urgentDeadlines = urgentDeadlines,
                                    data = data,
                                    nowMillis = nowMillis,
                                    onInspectItem = onInspectItem,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                } else {
                    item {
                        TodayProgressCard(data = data, nowMillis = nowMillis)
                    }

                    if (urgentDeadlines.isNotEmpty()) {
                        item {
                            DeadlineRadarCard(
                                urgentDeadlines = urgentDeadlines,
                                data = data,
                                nowMillis = nowMillis,
                                onInspectItem = onInspectItem
                            )
                        }
                    }
                }

                item {
                    SectionHeaderRow(
                        title = "Scheduled & Ready",
                        countLabel = "${queueItems.size} active",
                        onAddClick = onCreateWorkItem
                    )
                }

                if (queueItems.isEmpty() && activeOrPaused == null) {
                    item {
                        EmptyStateCard(
                            title = "Your focus queue is clear",
                            subtitle = "Add a work item to Inbox or a project with your preferred start time, Pomodoro sessions, and deadline.",
                            actionLabel = "Add Work Item",
                            onAction = onCreateWorkItem
                        )
                    }
                } else {
                    items(queueItems, key = { it.id }) { item ->
                        WorkItemExpressiveCard(
                            item = item,
                            project = data.projectFor(item.projectId),
                            nowMillis = nowMillis,
                            onStartOrPause = { onStartOrPauseItem(item) },
                            onToggleComplete = {
                                if (item.statusEnum == WorkStatus.DONE) onReopenItem(item)
                                else onCompleteItem(item)
                            },
                            onClick = { onInspectItem(item) },
                            onEdit = { onEditItem(item) },
                            onAdvancePhase = { onAdvancePhase(item) },
                            onPostpone = { onPostponeItem(item) },
                            onDuplicate = { onDuplicateItem(item) },
                            onDelete = { onDeleteItem(item) }
                        )
                    }
                }

                if (completedToday.isNotEmpty()) {
                    item {
                        Text(
                            text = "Recently Completed",
                            style = MaterialTheme.typography.titleLarge,
                            modifier = Modifier.padding(top = 8.dp)
                        )
                    }
                    items(completedToday, key = { "done_${it.id}" }) { item ->
                        WorkItemExpressiveCard(
                            item = item,
                            project = data.projectFor(item.projectId),
                            nowMillis = nowMillis,
                            onStartOrPause = {},
                            onToggleComplete = { onReopenItem(item) },
                            onClick = { onInspectItem(item) },
                            onDuplicate = { onDuplicateItem(item) },
                            onDelete = { onDeleteItem(item) }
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
    onCreateProject: () -> Unit,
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

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun QuickCaptureCard(
    data: DashboardData,
    nowMillis: Long,
    autoFocus: Boolean,
    onFocusConsumed: () -> Unit,
    smartCaptureAiEnabled: Boolean = true,
    defaultWorkMinutes: Int = 25,
    defaultBreakMinutes: Int = 5,
    defaultWorkPeriods: Int = 2,
    onQuickCreate: (NlpParsedTask) -> Unit,
    onRefine: (WorkItemDraft) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val is24Hour = TimeFormatting.is24Hour(context)
    val haptics = rememberExpressiveHaptics()
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusRequester = remember { FocusRequester() }
    val idleFocusRequester = remember { FocusRequester() }

    var rawInput by rememberSaveable { mutableStateOf("") }
    var isFocused by remember { mutableStateOf(false) }
    var isBlurSinkActive by remember { mutableStateOf(false) }
    var aiEnhanced by remember { mutableStateOf<NlpParsedTask?>(null) }
    var suppressProject by remember { mutableStateOf(false) }
    var suppressSchedule by remember { mutableStateOf(false) }
    var suppressDeadline by remember { mutableStateOf(false) }
    var suppressDuration by remember { mutableStateOf(false) }
    var suppressPriority by remember { mutableStateOf(false) }
    var suppressRecurrence by remember { mutableStateOf(false) }

    val blurQuickCapture: () -> Unit = {
        isBlurSinkActive = true
        val moved = runCatching { idleFocusRequester.requestFocus() }.getOrDefault(false)
        if (!moved) {
            focusManager.clearFocus(force = true)
        }
        keyboardController?.hide()
    }

    BackHandler(enabled = isFocused) {
        blurQuickCapture()
    }

    LaunchedEffect(autoFocus) {
        if (autoFocus) {
            focusRequester.requestFocus()
            onFocusConsumed()
        }
    }

    LaunchedEffect(rawInput) {
        if (rawInput.isBlank()) {
            suppressProject = false
            suppressSchedule = false
            suppressDeadline = false
            suppressDuration = false
            suppressPriority = false
            suppressRecurrence = false
            aiEnhanced = null
        }
    }

    val offlineParsed = remember(rawInput, data.projects) {
        AiCoreTaskEnhancer.parseInstant(
            input = rawInput,
            projects = data.projects,
            nowMillis = nowMillis
        )
    }

    LaunchedEffect(rawInput, data.projects, smartCaptureAiEnabled) {
        aiEnhanced = null
        val trimmed = rawInput.trim()
        if (smartCaptureAiEnabled && trimmed.length >= 6) {
            delay(450L)
            val snapshotOffline = AiCoreTaskEnhancer.parseInstant(trimmed, data.projects, nowMillis)
            val enhanced = AiCoreTaskEnhancer.enhanceWithAiCore(
                rawInput = trimmed,
                projects = data.projects,
                offlineResult = snapshotOffline,
                nowMillis = nowMillis,
                enabled = true
            )
            if (enhanced.source == com.example.shared.NlpParseSource.AICORE) {
                aiEnhanced = enhanced
            }
        }
    }

    val defaultBreaksForPeriods = (defaultWorkPeriods - 1).coerceIn(0, defaultWorkPeriods)
    val activeParsed = (aiEnhanced?.takeIf { smartCaptureAiEnabled && it.rawInput == rawInput.trim() } ?: offlineParsed).let { base ->
        val useDefaults = suppressDuration || !base.durationExplicit
        base.copy(
            matchedProjectId = if (suppressProject) null else base.matchedProjectId,
            suggestedProjectName = if (suppressProject) null else base.suggestedProjectName,
            scheduledStartMillis = if (suppressSchedule) 0L else base.scheduledStartMillis,
            scheduleHasTime = if (suppressSchedule) false else base.scheduleHasTime,
            deadlineMillis = if (suppressDeadline) 0L else base.deadlineMillis,
            pomodoroWorkPeriods = if (useDefaults) defaultWorkPeriods.toLong() else base.pomodoroWorkPeriods,
            pomodoroWorkMinutes = if (useDefaults) defaultWorkMinutes.toLong() else base.pomodoroWorkMinutes,
            pomodoroBreakMinutes = if (useDefaults) defaultBreakMinutes.toLong() else base.pomodoroBreakMinutes,
            pomodoroBreakCount = if (useDefaults) defaultBreaksForPeriods.toLong() else base.pomodoroBreakCount,
            durationExplicit = if (suppressDuration) false else base.durationExplicit,
            priority = if (suppressPriority) "MEDIUM" else base.priority,
            priorityExplicit = if (suppressPriority) false else base.priorityExplicit,
            recurrenceType = if (suppressRecurrence) SharedRecurrenceEngine.RECURRENCE_NONE else base.recurrenceType,
            recurrenceDaysMask = if (suppressRecurrence) 0L else base.recurrenceDaysMask,
            recurrenceIntervalDays = if (suppressRecurrence) 1L else base.recurrenceIntervalDays
        )
    }

    val submitQuickCapture: () -> Unit = {
        if (activeParsed.title.isNotBlank()) {
            haptics.confirm()
            onQuickCreate(activeParsed)
            rawInput = ""
            aiEnhanced = null
        }
    }

    Card(
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Text("Quick Capture", style = MaterialTheme.typography.titleMedium)
            }

            Box(
                modifier = Modifier
                    .size(1.dp)
                    .alpha(0f)
                    .clearAndSetSemantics { }
                    .focusRequester(idleFocusRequester)
                    .focusProperties { canFocus = isFocused || isBlurSinkActive }
                    .onFocusChanged { focusState ->
                        isBlurSinkActive = focusState.isFocused
                    }
                    .focusTarget()
            )

            OutlinedTextField(
                value = rawInput,
                onValueChange = { rawInput = it },
                placeholder = {
                    Text(
                        text = "e.g. Study calculus tomorrow, due Friday, for 2h #mathclass",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                singleLine = true,
                shape = RoundedCornerShape(18.dp),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { submitQuickCapture() }),
                trailingIcon = {
                    if (rawInput.isNotEmpty()) {
                        IconButton(onClick = { rawInput = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear quick capture")
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester)
                    .onFocusChanged { focusState -> isFocused = focusState.isFocused }
                    .onPreviewKeyEvent { keyEvent ->
                        val isEscape = keyEvent.key == Key.Escape ||
                            keyEvent.nativeKeyEvent.keyCode == android.view.KeyEvent.KEYCODE_ESCAPE
                        if (isEscape) {
                            if (keyEvent.type == KeyEventType.KeyDown || keyEvent.type == KeyEventType.KeyUp) {
                                blurQuickCapture()
                            }
                            true
                        } else {
                            false
                        }
                    }
                    .testTag("quick_capture_input")
            )

            if (rawInput.isNotBlank()) {
                val matchedProject = activeParsed.matchedProjectId?.takeIf { it.isNotBlank() }?.let { id -> data.projectFor(id) }
                val isExplicitInbox = activeParsed.matchedProjectId == SharedRecurrenceEngine.INBOX_PROJECT_ID
                val projectChipLabel = when {
                    matchedProject != null -> "#${matchedProject.name}"
                    isExplicitInbox -> "#${SharedRecurrenceEngine.INBOX_DISPLAY_NAME}"
                    !activeParsed.suggestedProjectName.isNullOrBlank() -> "+#${activeParsed.suggestedProjectName}"
                    else -> null
                }
                val isRecurring = SharedRecurrenceEngine.isRecurring(
                    recurrenceType = activeParsed.recurrenceType,
                    recurrenceDaysMask = activeParsed.recurrenceDaysMask,
                    recurrenceIntervalDays = activeParsed.recurrenceIntervalDays
                )
                val hasChips = projectChipLabel != null ||
                    activeParsed.scheduledStartMillis > 0L ||
                    activeParsed.deadlineMillis > 0L ||
                    activeParsed.durationExplicit ||
                    activeParsed.priorityExplicit ||
                    isRecurring

                if (hasChips) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .testTag("quick_capture_chips_row"),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (projectChipLabel != null) {
                            InputChip(
                                selected = true,
                                onClick = { suppressProject = true },
                                label = { Text(projectChipLabel, maxLines = 1) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = if (isExplicitInbox) Icons.Rounded.Inbox else Icons.Rounded.Folder,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                trailingIcon = { Icon(Icons.Rounded.Close, contentDescription = "Remove project tag", modifier = Modifier.size(14.dp)) }
                            )
                        }
                        if (isRecurring) {
                            InputChip(
                                selected = true,
                                onClick = { suppressRecurrence = true },
                                label = {
                                    Text(
                                        SharedRecurrenceEngine.formatSummaryLabel(
                                            activeParsed.recurrenceType,
                                            activeParsed.recurrenceDaysMask,
                                            activeParsed.recurrenceIntervalDays
                                        ),
                                        maxLines = 1
                                    )
                                },
                                leadingIcon = { Icon(Icons.Rounded.Repeat, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                trailingIcon = { Icon(Icons.Rounded.Close, contentDescription = "Remove repeat schedule", modifier = Modifier.size(14.dp)) }
                            )
                        }
                        if (activeParsed.deadlineMillis > 0L) {
                            val dueLabel = TimeFormatting.formatDateTime(
                                millis = activeParsed.deadlineMillis,
                                hasTime = activeParsed.deadlineHasTime,
                                is24Hour = is24Hour
                            )
                            InputChip(
                                selected = true,
                                onClick = { suppressDeadline = true },
                                label = { Text("Due: $dueLabel", maxLines = 1) },
                                leadingIcon = { Icon(Icons.Rounded.Event, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                trailingIcon = { Icon(Icons.Rounded.Close, contentDescription = "Remove deadline", modifier = Modifier.size(14.dp)) }
                            )
                        }
                        if (activeParsed.scheduledStartMillis > 0L) {
                            val schedLabel = TimeFormatting.formatScheduleWindow(
                                startMillis = activeParsed.scheduledStartMillis,
                                durationMinutes = activeParsed.pomodoroWorkPeriods * activeParsed.pomodoroWorkMinutes +
                                    activeParsed.pomodoroBreakCount * activeParsed.pomodoroBreakMinutes,
                                nowMillis = nowMillis,
                                scheduleHasTime = activeParsed.scheduleHasTime,
                                is24Hour = is24Hour
                            )
                            InputChip(
                                selected = true,
                                onClick = { suppressSchedule = true },
                                label = { Text("Work: $schedLabel", maxLines = 1) },
                                leadingIcon = { Icon(Icons.Rounded.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                trailingIcon = { Icon(Icons.Rounded.Close, contentDescription = "Remove schedule", modifier = Modifier.size(14.dp)) }
                            )
                        }
                        if (activeParsed.durationExplicit) {
                            InputChip(
                                selected = true,
                                onClick = { suppressDuration = true },
                                label = { Text("${activeParsed.pomodoroWorkPeriods}×${activeParsed.pomodoroWorkMinutes}m", maxLines = 1) },
                                leadingIcon = { Icon(Icons.Rounded.Timer, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                trailingIcon = { Icon(Icons.Rounded.Close, contentDescription = "Reset duration", modifier = Modifier.size(14.dp)) }
                            )
                        }
                        if (activeParsed.priorityExplicit) {
                            InputChip(
                                selected = true,
                                onClick = { suppressPriority = true },
                                label = { Text(WorkPriority.safeValueOf(activeParsed.priority).label, maxLines = 1) },
                                leadingIcon = { Icon(Icons.Rounded.Flag, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                trailingIcon = { Icon(Icons.Rounded.Close, contentDescription = "Reset priority", modifier = Modifier.size(14.dp)) }
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = submitQuickCapture,
                        enabled = activeParsed.title.isNotBlank(),
                        shapes = ButtonDefaults.shapes(),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("quick_capture_add_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Quick Add")
                    }
                    OutlinedButton(
                        onClick = {
                            haptics.select()
                            val draft = WorkItemDraft(
                                projectId = activeParsed.matchedProjectId,
                                suggestedProjectName = activeParsed.suggestedProjectName,
                                title = activeParsed.title,
                                priority = WorkPriority.safeValueOf(activeParsed.priority),
                                scheduledStartMillis = activeParsed.scheduledStartMillis,
                                scheduleHasTime = activeParsed.scheduleHasTime,
                                deadlineMillis = activeParsed.deadlineMillis,
                                deadlineHasTime = activeParsed.deadlineHasTime,
                                workMinutes = activeParsed.pomodoroWorkMinutes.toInt().coerceIn(5, 90),
                                workPeriods = activeParsed.pomodoroWorkPeriods.toInt().coerceIn(1, 12),
                                breakCount = activeParsed.pomodoroBreakCount.toInt().coerceIn(0, 12),
                                breakMinutes = activeParsed.pomodoroBreakMinutes.toInt().coerceIn(1, 30),
                                recurrenceType = activeParsed.recurrenceType,
                                recurrenceDaysMask = activeParsed.recurrenceDaysMask,
                                recurrenceIntervalDays = activeParsed.recurrenceIntervalDays
                            )
                            rawInput = ""
                            onRefine(draft)
                        },
                        shapes = ButtonDefaults.shapes(),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("quick_capture_refine_button")
                    ) {
                        Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Refine")
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun TodayProgressCard(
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

    val darkTheme = isSystemInDarkTheme()
    val mintTone = if (darkTheme) DarkMintTertiary else MintTertiary
    Card(
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                CircularWavyProgressIndicator(
                    progress = { summary.completionRatio },
                    modifier = Modifier.size(72.dp),
                    color = mintTone,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
                )
                Text(
                    text = "${(summary.completionRatio * 100).toInt()}%",
                    style = CondensedStatStyle
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text("Today's Progress", style = MaterialTheme.typography.titleMedium)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StatMiniPill(Icons.Rounded.CheckCircle, "${summary.doneCount}/${summary.totalCount} today")
                    StatMiniPill(Icons.Rounded.Timer, "${TimeFormatting.formatMinutesCompact(summary.plannedMinutesLeft)} left")
                }
                Text(
                    text = if (summary.totalCount == 0) {
                        "No tasks scheduled or due today • ${data.projects.size} projects"
                    } else {
                        "${TimeFormatting.formatMinutesCompact(summary.focusedTodayMinutes)} focused today • ${data.projects.size} projects"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun StatMiniPill(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String) {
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

@Composable
private fun DeadlineRadarCard(
    urgentDeadlines: List<WorkItem>,
    data: DashboardData,
    nowMillis: Long,
    onInspectItem: (WorkItem) -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Bolt,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Text("Upcoming Deadlines", style = MaterialTheme.typography.titleMedium)
            }

            if (urgentDeadlines.isEmpty()) {
                Text(
                    text = "All upcoming deadlines are clear!",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                urgentDeadlines.forEach { item ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { onInspectItem(item) }
                            .padding(vertical = 6.dp, horizontal = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = data.projectNameFor(item.projectId),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        DeadlineBadge(
                            deadlineMillis = item.deadlineMillis,
                            nowMillis = nowMillis,
                            isDone = false
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SectionHeaderRow(
    title: String,
    countLabel: String,
    onAddClick: () -> Unit
) {
    val haptics = rememberExpressiveHaptics()
    val addInteraction = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column {
            Text(title, style = MaterialTheme.typography.titleLarge)
            Text(countLabel, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                .testTag("section_add_button")
        ) {
            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(4.dp))
            Text("Add", style = MaterialTheme.typography.labelLarge)
        }
    }
}

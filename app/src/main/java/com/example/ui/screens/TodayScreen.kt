package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Warning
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
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusTarget
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.WorkItem
import com.example.data.WorkPriority
import com.example.data.toShared
import com.example.nlp.AiCoreEnhancementState
import com.example.nlp.AiCoreTaskEnhancer
import com.example.shared.NlpParsedTask
import com.example.shared.SharedRecurrenceEngine
import com.example.shared.SharedWorkspaceFilter
import com.example.shared.TodayProgressCalculator
import com.example.ui.DashboardData
import com.example.ui.TimeFormatting
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.WorkItemExpressiveCard
import com.example.ui.components.bouncyPressScale
import com.example.ui.components.rememberExpressiveHaptics
import com.example.ui.computeFocusAdaptiveMetrics
import com.example.ui.isFocusHeightMediumOrLarger
import com.example.ui.isFocusWidthExpandedOrLarger
import com.example.ui.sheets.WorkItemDraft
import com.example.ui.theme.CardGroupPosition
import com.example.ui.theme.CondensedStatStyle
import com.example.ui.theme.DarkMintTertiary
import com.example.ui.theme.LocalConnectedListCards
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.LocalPulseDensity
import com.example.ui.theme.LocalPulseFontScale
import com.example.ui.theme.MintTertiary
import com.example.ui.theme.scaledBy
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val MAX_QUICK_CAPTURE_TITLE_LENGTH = 100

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
    val haptics = rememberExpressiveHaptics()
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
                            onAddClick = onCreateWorkItem,
                            modifier = Modifier
                                .animateItem()
                                .padding(bottom = if (connectedCards) 6.dp else 0.dp)
                        )
                    }

                    if (todayItems.isEmpty()) {
                        item(key = "tablet_today_empty") {
                            EmptyStateCard(
                                title = "Nothing left for Today",
                                subtitle = "Use Quick Capture or add a work item to plan something for $todayDateLabel.",
                                actionLabel = "Add Work Item",
                                onAction = onCreateWorkItem,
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
                    bottom = 96.dp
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

                item(key = "phone_quick_capture") {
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
                        onRefine = onRefineParsedDraft,
                        modifier = Modifier.padding(bottom = sectionGapExtra)
                    )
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
                        onAddClick = onCreateWorkItem,
                        modifier = Modifier
                            .animateItem()
                            .padding(bottom = if (connectedCards) 6.dp else 0.dp)
                    )
                }

                if (todayItems.isEmpty()) {
                    item(key = "phone_today_empty") {
                        EmptyStateCard(
                            title = "Nothing left for Today",
                            subtitle = "Use Quick Capture above or tap + Work Item to schedule work for $todayDateLabel.",
                            actionLabel = "Add Work Item",
                            onAction = onCreateWorkItem,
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
                            cardPosition = CardGroupPosition.forIndex(idx, todayItems.size),
                            modifier = Modifier.animateItem()
                        )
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

    val density = LocalPulseDensity.current
    var rawInput by rememberSaveable { mutableStateOf("") }
    var isFocused by remember { mutableStateOf(false) }
    var isBlurSinkActive by remember { mutableStateOf(false) }
    var aiEnhanced by remember { mutableStateOf<NlpParsedTask?>(null) }
    var aiStateLabel by remember { mutableStateOf<String?>(null) }
    var aiStateIsProminent by remember { mutableStateOf(false) }
    var suppressProject by remember { mutableStateOf(false) }
    var suppressSchedule by remember { mutableStateOf(false) }
    var suppressDeadline by remember { mutableStateOf(false) }
    var suppressDuration by remember { mutableStateOf(false) }
    var suppressPriority by remember { mutableStateOf(false) }
    var suppressRecurrence by remember { mutableStateOf(false) }
    var suppressRecurrenceLimit by remember { mutableStateOf(false) }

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
            suppressRecurrenceLimit = false
            aiEnhanced = null
            aiStateLabel = null
            aiStateIsProminent = false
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
        aiStateLabel = null
        aiStateIsProminent = false
        val trimmed = rawInput.trim()
        if (trimmed.length >= 6) {
            if (!smartCaptureAiEnabled) {
                aiStateLabel = "Offline parser"
                return@LaunchedEffect
            }
            delay(450L)
            aiStateLabel = "AI reading…"
            val snapshotOffline = AiCoreTaskEnhancer.parseInstant(trimmed, data.projects, nowMillis)
            val outcome = AiCoreTaskEnhancer.enhanceWithAiCoreOutcome(
                rawInput = trimmed,
                projects = data.projects,
                offlineResult = snapshotOffline,
                nowMillis = nowMillis,
                enabled = true
            )
            when (outcome.state) {
                AiCoreEnhancementState.ENHANCED -> {
                    aiEnhanced = outcome.parsedTask
                    aiStateLabel = "AI refined"
                    aiStateIsProminent = true
                }
                AiCoreEnhancementState.NO_CHANGES -> {
                    aiStateLabel = "AI ready"
                    aiStateIsProminent = false
                }
                AiCoreEnhancementState.TIMED_OUT -> {
                    aiStateLabel = "Offline parser"
                    aiStateIsProminent = false
                }
                AiCoreEnhancementState.UNAVAILABLE -> {
                    aiStateLabel = "Local NLP"
                    aiStateIsProminent = false
                }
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
            recurrenceIntervalDays = if (suppressRecurrence) 1L else base.recurrenceIntervalDays,
            recurrenceMaxCount = if (suppressRecurrence || suppressRecurrenceLimit) 0L else base.recurrenceMaxCount,
            recurrenceEndAfterDays = if (suppressRecurrence || suppressRecurrenceLimit) 0L else base.recurrenceEndAfterDays,
            recurrenceEndAnchorMillis = if (suppressRecurrence || suppressRecurrenceLimit) 0L else base.recurrenceEndAnchorMillis
        )
    }

    val titleLength = activeParsed.title.length
    val isTitleOverLimit = titleLength > MAX_QUICK_CAPTURE_TITLE_LENGTH
    val canSubmitQuickCapture = activeParsed.title.isNotBlank() && !isTitleOverLimit

    val submitQuickCapture: () -> Unit = {
        if (canSubmitQuickCapture) {
            haptics.confirm()
            onQuickCreate(activeParsed)
            rawInput = ""
            aiEnhanced = null
        }
    }

    Card(
        shape = RoundedCornerShape(density.cardCornerRadius),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(density.cardPadding),
            verticalArrangement = Arrangement.spacedBy(density.cardVerticalSpacing)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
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
                aiStateLabel?.let { statusText ->
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (aiStateIsProminent) {
                            MaterialTheme.colorScheme.tertiaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                        contentColor = if (aiStateIsProminent) {
                            MaterialTheme.colorScheme.onTertiaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.testTag("quick_capture_ai_status_chip")
                    ) {
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                        )
                    }
                }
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
                onValueChange = { rawInput = it.replace("\n", "") },
                placeholder = {
                    Text(
                        text = "e.g. Study calculus tomorrow, due Friday, for 2h #mathclass",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                isError = isTitleOverLimit,
                supportingText = if (rawInput.isNotEmpty() || isFocused) {
                    {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("quick_capture_char_counter"),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (isTitleOverLimit) {
                                    "Title exceeds $MAX_QUICK_CAPTURE_TITLE_LENGTH characters"
                                } else {
                                    "Dates, times & #projects parsed automatically"
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "$titleLength / $MAX_QUICK_CAPTURE_TITLE_LENGTH",
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                } else {
                    null
                },
                minLines = 1,
                maxLines = 3,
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
                        val nativeKeyCode = keyEvent.nativeKeyEvent.keyCode
                        val isEscape = keyEvent.key == Key.Escape ||
                            nativeKeyCode == android.view.KeyEvent.KEYCODE_ESCAPE
                        val isEnter = keyEvent.key == Key.Enter ||
                            keyEvent.key == Key.NumPadEnter ||
                            nativeKeyCode == android.view.KeyEvent.KEYCODE_ENTER ||
                            nativeKeyCode == android.view.KeyEvent.KEYCODE_NUMPAD_ENTER
                        when {
                            isEscape -> {
                                if (keyEvent.type == KeyEventType.KeyDown || keyEvent.type == KeyEventType.KeyUp) {
                                    blurQuickCapture()
                                }
                                true
                            }
                            isEnter && !keyEvent.isShiftPressed && !keyEvent.isCtrlPressed && !keyEvent.isAltPressed -> {
                                if (keyEvent.type == KeyEventType.KeyDown) {
                                    submitQuickCapture()
                                }
                                true
                            }
                            else -> false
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
                val recurrenceBoundBadge = SharedRecurrenceEngine.formatBoundBadgeLabel(
                    status = "TODO",
                    recurrenceType = activeParsed.recurrenceType,
                    recurrenceDaysMask = activeParsed.recurrenceDaysMask,
                    recurrenceIntervalDays = activeParsed.recurrenceIntervalDays,
                    recurrenceMaxCount = activeParsed.recurrenceMaxCount,
                    recurrenceCompletedCount = 0L,
                    recurrenceEndAfterDays = activeParsed.recurrenceEndAfterDays,
                    recurrenceEndAnchorMillis = activeParsed.recurrenceEndAnchorMillis,
                    recurrenceSeriesFinished = false
                )
                val hasChips = projectChipLabel != null ||
                    activeParsed.scheduledStartMillis > 0L ||
                    activeParsed.deadlineMillis > 0L ||
                    activeParsed.durationExplicit ||
                    activeParsed.priorityExplicit ||
                    isRecurring ||
                    recurrenceBoundBadge != null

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
                        if (recurrenceBoundBadge != null) {
                            InputChip(
                                selected = true,
                                onClick = { suppressRecurrenceLimit = true },
                                label = { Text(recurrenceBoundBadge, maxLines = 1) },
                                trailingIcon = { Icon(Icons.Rounded.Close, contentDescription = "Remove repeat limit", modifier = Modifier.size(14.dp)) },
                                modifier = Modifier.testTag("quick_capture_recurrence_bound_chip")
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
                        enabled = canSubmitQuickCapture,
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
                                recurrenceIntervalDays = activeParsed.recurrenceIntervalDays,
                                recurrenceMaxCount = activeParsed.recurrenceMaxCount,
                                recurrenceEndAfterDays = activeParsed.recurrenceEndAfterDays,
                                recurrenceEndAnchorMillis = activeParsed.recurrenceEndAnchorMillis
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
    val darkTheme = LocalIsDarkTheme.current
    val mintTone = if (darkTheme) DarkMintTertiary else MintTertiary
    Card(
        shape = RoundedCornerShape(density.cardCornerRadius),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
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
                CircularWavyProgressIndicator(
                    progress = { summary.completionRatio },
                    modifier = Modifier.size(72.dp),
                    color = mintTone,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
                )
                Text(
                    text = "${(summary.completionRatio * 100).toInt()}%",
                    style = CondensedStatStyle.scaledBy(LocalPulseFontScale.current)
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

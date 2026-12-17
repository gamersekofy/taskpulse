package com.example.wear.ui.screens

import android.text.format.DateFormat
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberOverscrollEffect
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.material3.Card
import androidx.wear.compose.material3.CardDefaults
import androidx.wear.compose.material3.EdgeButton
import androidx.wear.compose.material3.FilledTonalButton
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.MaterialTheme
import com.example.wear.ui.components.WatchScreenScaffold as ScreenScaffold
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.lazy.rememberTransformationSpec
import androidx.wear.compose.material3.lazy.transformedHeight
import com.example.shared.NlpParsedTask
import com.example.shared.OfflineNlpTaskParser
import com.example.shared.SchedulingValidators
import com.example.shared.SharedProject
import com.example.shared.SharedRecurrenceEngine
import com.example.shared.SharedTimeFormatting
import com.example.shared.SharedWorkItem
import com.example.wear.data.WatchProjectColor
import com.example.wear.data.WatchProjectIcon
import com.example.wear.data.WatchWorkPriority
import com.example.wear.ui.LocalIs24HourFormat
import com.example.wear.ui.WatchListDefaults
import com.example.wear.ui.components.WatchProjectBadge
import com.example.wear.ui.components.rememberSurfaceTransformation
import com.example.wear.ui.components.rememberWatchTextInputLauncher
import com.example.wear.ui.icons.WatchSyncAndEditorIcons
import com.example.wear.ui.rememberRotaryFocusRequester
import com.example.wear.ui.rotaryScrollableList
import com.example.wear.ui.theme.rememberWatchHaptics
import com.example.wear.ui.theme.watchHeroSerifStyle
import kotlinx.coroutines.delay

@Composable
fun WatchQuickAddScreen(
    projects: List<SharedProject>,
    existingItems: List<SharedWorkItem>,
    defaultProjectId: String?,
    onSave: (
        projectId: String,
        title: String,
        priorityKey: String,
        scheduledStartMillis: Long,
        scheduleHasTime: Boolean,
        pomodoroWorkMinutes: Long,
        pomodoroBreakMinutes: Long,
        pomodoroWorkPeriods: Long,
        pomodoroBreakCount: Long,
        deadlineMillis: Long,
        deadlineHasTime: Boolean,
        recurrenceType: String,
        recurrenceDaysMask: Long,
        recurrenceIntervalDays: Long,
        recurrenceMaxCount: Long,
        recurrenceEndAfterDays: Long,
        recurrenceEndAnchorMillis: Long
    ) -> Unit,
    onEditDetails: (NlpParsedTask) -> Unit
) {
    val haptics = rememberWatchHaptics()
    val listState = rememberTransformingLazyColumnState()
    val transformationSpec = rememberTransformationSpec()
    val rotaryFocusRequester = rememberRotaryFocusRequester()
    val is24Hour = LocalIs24HourFormat.current ?: DateFormat.is24HourFormat(LocalContext.current)

    var rawText by remember { mutableStateOf("") }
    var overrideProjectId by remember { mutableStateOf<String?>(null) }
    var overrideRecurrence by remember { mutableStateOf<Triple<String, Long, Long>?>(null) }
    var overrideEndBounds by remember { mutableStateOf<Triple<Long, Long, Long>?>(null) }
    var showProjectPicker by remember { mutableStateOf(false) }
    var showRecurrencePicker by remember { mutableStateOf(false) }
    var autoLaunched by remember { mutableStateOf(false) }

    val parsed = remember(rawText, projects) {
        OfflineNlpTaskParser.parse(rawText, projects)
    }

    val resolvedRecurrenceType = overrideRecurrence?.first ?: parsed.recurrenceType
    val resolvedRecurrenceMask = overrideRecurrence?.second ?: parsed.recurrenceDaysMask
    val resolvedRecurrenceInterval = overrideRecurrence?.third ?: parsed.recurrenceIntervalDays
    val resolvedRecurrenceMaxCount = overrideEndBounds?.first ?: parsed.recurrenceMaxCount
    val resolvedRecurrenceEndDays = overrideEndBounds?.second ?: parsed.recurrenceEndAfterDays
    val resolvedRecurrenceEndAnchor = overrideEndBounds?.third ?: parsed.recurrenceEndAnchorMillis

    val resolvedProjectId = remember(overrideProjectId, parsed.matchedProjectId, defaultProjectId, projects) {
        val candidate = overrideProjectId ?: parsed.matchedProjectId ?: defaultProjectId
        when {
            candidate == null -> SharedRecurrenceEngine.INBOX_PROJECT_ID
            candidate == SharedRecurrenceEngine.INBOX_PROJECT_ID ||
                candidate == SharedRecurrenceEngine.INBOX_ROUTE_ID -> SharedRecurrenceEngine.INBOX_PROJECT_ID
            projects.any { it.id == candidate } -> candidate
            else -> SharedRecurrenceEngine.INBOX_PROJECT_ID
        }
    }

    val resolvedProject = projects.firstOrNull { it.id == resolvedProjectId }

    val effectiveDraft = remember(
        parsed,
        resolvedProjectId,
        resolvedRecurrenceType,
        resolvedRecurrenceMask,
        resolvedRecurrenceInterval,
        resolvedRecurrenceMaxCount,
        resolvedRecurrenceEndDays,
        resolvedRecurrenceEndAnchor
    ) {
        parsed.copy(
            matchedProjectId = resolvedProjectId,
            recurrenceType = resolvedRecurrenceType,
            recurrenceDaysMask = resolvedRecurrenceMask,
            recurrenceIntervalDays = resolvedRecurrenceInterval,
            recurrenceMaxCount = resolvedRecurrenceMaxCount,
            recurrenceEndAfterDays = resolvedRecurrenceEndDays,
            recurrenceEndAnchorMillis = resolvedRecurrenceEndAnchor
        )
    }

    val launchInput = rememberWatchTextInputLauncher(
        promptLabel = "Quick Add Task",
        currentValue = rawText
    ) { spokenOrTyped ->
        rawText = spokenOrTyped
    }

    LaunchedEffect(Unit) {
        if (!autoLaunched && rawText.isBlank()) {
            autoLaunched = true
            delay(150L)
            runCatching { launchInput() }
        }
    }

    if (showProjectPicker) {
        BackHandler { showProjectPicker = false }
        WatchProjectPickerSubScreen(
            projects = projects,
            selectedProjectId = resolvedProjectId,
            onSelect = { picked ->
                overrideProjectId = picked
                showProjectPicker = false
            }
        )
        return
    }

    if (showRecurrencePicker) {
        BackHandler { showRecurrencePicker = false }
        WatchRecurrenceSubScreen(
            initialType = resolvedRecurrenceType,
            initialDaysMask = resolvedRecurrenceMask,
            initialIntervalDays = resolvedRecurrenceInterval,
            initialMaxCount = resolvedRecurrenceMaxCount,
            initialEndAfterDays = resolvedRecurrenceEndDays,
            initialEndAnchorMillis = resolvedRecurrenceEndAnchor,
            scheduledStartMillis = parsed.scheduledStartMillis,
            onConfirm = { rType, rMask, rInterval, rMaxCount, rEndDays, rEndAnchor ->
                overrideRecurrence = Triple(rType, rMask, rInterval)
                overrideEndBounds = Triple(rMaxCount, rEndDays, rEndAnchor)
                showRecurrencePicker = false
            }
        )
        return
    }

    val totalDurationMinutes = parsed.pomodoroWorkPeriods * parsed.pomodoroWorkMinutes
    val deadlineWarning = remember(
        parsed.scheduledStartMillis,
        parsed.scheduleHasTime,
        totalDurationMinutes,
        parsed.deadlineMillis,
        parsed.deadlineHasTime,
        resolvedProject?.deadlineMillis,
        is24Hour
    ) {
        SchedulingValidators.validateDeadlineConflict(
            scheduledStartMillis = parsed.scheduledStartMillis,
            scheduleHasTime = parsed.scheduleHasTime,
            totalDurationMinutes = totalDurationMinutes,
            itemDeadlineMillis = parsed.deadlineMillis,
            itemDeadlineHasTime = parsed.deadlineHasTime,
            projectDeadlineMillis = resolvedProject?.deadlineMillis ?: 0L,
            is24Hour = is24Hour
        )
    }
    val overlapWarning = remember(
        parsed.scheduledStartMillis,
        parsed.scheduleHasTime,
        totalDurationMinutes,
        existingItems,
        is24Hour
    ) {
        SchedulingValidators.findSlotOverlaps(
            candidateId = null,
            scheduledStartMillis = parsed.scheduledStartMillis,
            scheduleHasTime = parsed.scheduleHasTime,
            totalDurationMinutes = totalDurationMinutes,
            existingItems = existingItems,
            is24Hour = is24Hour
        )
    }

    val canSave = parsed.title.isNotBlank()

    ScreenScaffold(
        scrollState = listState,
        edgeButton = {
            EdgeButton(
                enabled = canSave,
                onClick = {
                    if (canSave) {
                        haptics.confirm()
                        onSave(
                            resolvedProjectId,
                            parsed.title,
                            parsed.priority,
                            parsed.scheduledStartMillis,
                            parsed.scheduleHasTime,
                            parsed.pomodoroWorkMinutes,
                            parsed.pomodoroBreakMinutes,
                            parsed.pomodoroWorkPeriods,
                            parsed.pomodoroBreakCount,
                            parsed.deadlineMillis,
                            parsed.deadlineHasTime,
                            resolvedRecurrenceType,
                            resolvedRecurrenceMask,
                            resolvedRecurrenceInterval,
                            resolvedRecurrenceMaxCount,
                            resolvedRecurrenceEndDays,
                            resolvedRecurrenceEndAnchor
                        )
                    }
                },
                modifier = Modifier
                    .testTag("watch_quick_add_save_button")
                    .scrollable(
                        listState,
                        orientation = Orientation.Vertical,
                        reverseDirection = true,
                        overscrollEffect = rememberOverscrollEffect()
                    )
            ) {
                Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                Text(" Save")
            }
        }
    ) { contentPadding ->
        TransformingLazyColumn(
            state = listState,
            contentPadding = WatchListDefaults.edgeAwareContentPaddingForEdgeButton(contentPadding),
            modifier = Modifier
                .fillMaxSize()
                .clipToBounds()
                .rotaryScrollableList(listState, rotaryFocusRequester)
        ) {
            item(key = "qa_header") {
                Text(
                    text = "Quick Add",
                    style = watchHeroSerifStyle(),
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp)
                )
            }

            item(key = "qa_input") {
                FilledTonalButton(
                    onClick = {
                        haptics.select()
                        launchInput()
                    },
                    transformation = rememberSurfaceTransformation(transformationSpec),
                    modifier = Modifier
                        .transformedHeight(this, transformationSpec)
                        .fillMaxWidth()
                        .testTag("watch_quick_add_input_button"),
                    icon = { Icon(WatchSyncAndEditorIcons.AutoAwesome, contentDescription = null) },
                    label = {
                        Text(
                            text = rawText.ifBlank { "Speak or type task" },
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    secondaryLabel = {
                        Text(
                            text = "e.g. Lab 2x25m tmrw 4pm #cs",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                )
            }

            if (canSave) {
                item(key = "qa_preview") {
                    val accent = WatchProjectColor.safeValueOf(resolvedProject?.colorKey ?: "SKY")
                    Card(
                        onClick = { onEditDetails(effectiveDraft) },
                        transformation = rememberSurfaceTransformation(transformationSpec),
                        border = BorderStroke(1.dp, accent.accent.copy(alpha = 0.65f)),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                        modifier = Modifier
                            .transformedHeight(this, transformationSpec)
                            .fillMaxWidth()
                            .testTag("watch_quick_add_preview_card")
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = parsed.title,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${WatchWorkPriority.safeValueOf(parsed.priority).label} • ${parsed.pomodoroWorkPeriods}×${parsed.pomodoroWorkMinutes}m",
                                style = MaterialTheme.typography.labelSmall,
                                color = accent.accent
                            )
                            if (parsed.scheduledStartMillis > 0L) {
                                Text(
                                    text = "Start: ${SharedTimeFormatting.formatDateTime(parsed.scheduledStartMillis, parsed.scheduleHasTime, is24Hour)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (parsed.deadlineMillis > 0L) {
                                Text(
                                    text = "Due: ${SharedTimeFormatting.formatDateTime(parsed.deadlineMillis, parsed.deadlineHasTime, is24Hour)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (SharedRecurrenceEngine.isRecurring(
                                    resolvedRecurrenceType,
                                    resolvedRecurrenceMask,
                                    resolvedRecurrenceInterval
                                )
                            ) {
                                val boundPreview = SharedRecurrenceEngine.formatBoundBadgeLabel(
                                    status = "TODO",
                                    recurrenceType = resolvedRecurrenceType,
                                    recurrenceDaysMask = resolvedRecurrenceMask,
                                    recurrenceIntervalDays = resolvedRecurrenceInterval,
                                    recurrenceMaxCount = resolvedRecurrenceMaxCount,
                                    recurrenceCompletedCount = 0L,
                                    recurrenceEndAfterDays = resolvedRecurrenceEndDays,
                                    recurrenceEndAnchorMillis = resolvedRecurrenceEndAnchor,
                                    recurrenceSeriesFinished = false
                                )
                                Text(
                                    text = buildString {
                                        append("Repeat: ")
                                        append(
                                            SharedRecurrenceEngine.formatSummaryLabel(
                                                resolvedRecurrenceType,
                                                resolvedRecurrenceMask,
                                                resolvedRecurrenceInterval
                                            )
                                        )
                                        if (boundPreview != null) {
                                            append(" • ")
                                            append(boundPreview)
                                        }
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = accent.accent
                                )
                            }
                        }
                    }
                }

                item(key = "qa_project") {
                    val projAccent = WatchProjectColor.safeValueOf(resolvedProject?.colorKey ?: "SKY")
                    val badgeVector = resolvedProject?.let { WatchProjectIcon.safeValueOf(it.iconKey).vector }
                        ?: WatchSyncAndEditorIcons.Inbox
                    FilledTonalButton(
                        onClick = {
                            haptics.select()
                            showProjectPicker = true
                        },
                        transformation = rememberSurfaceTransformation(transformationSpec),
                        modifier = Modifier
                            .transformedHeight(this, transformationSpec)
                            .fillMaxWidth()
                            .testTag("watch_quick_add_project_picker"),
                        icon = { WatchProjectBadge(color = projAccent, vector = badgeVector, size = 24.dp) },
                        label = {
                            Text(
                                text = resolvedProject?.name ?: SharedRecurrenceEngine.INBOX_DISPLAY_NAME,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        secondaryLabel = { Text("Tap to change workspace") }
                    )
                }

                if (deadlineWarning != null) {
                    item(key = "qa_deadline_warn") {
                        WatchSchedulingWarningCard(
                            title = "Schedule vs Deadline",
                            message = deadlineWarning.message,
                            modifier = Modifier.transformedHeight(this, transformationSpec)
                        )
                    }
                }

                if (overlapWarning != null) {
                    item(key = "qa_overlap_warn") {
                        WatchSchedulingWarningCard(
                            title = "Schedule Overlap",
                            message = overlapWarning.message,
                            modifier = Modifier.transformedHeight(this, transformationSpec)
                        )
                    }
                }

                item(key = "qa_repeat") {
                    val repeatSummary = SharedRecurrenceEngine.formatSummaryLabel(
                        recurrenceType = resolvedRecurrenceType,
                        recurrenceDaysMask = resolvedRecurrenceMask,
                        recurrenceIntervalDays = resolvedRecurrenceInterval
                    )
                    FilledTonalButton(
                        onClick = {
                            haptics.select()
                            showRecurrencePicker = true
                        },
                        transformation = rememberSurfaceTransformation(transformationSpec),
                        modifier = Modifier
                            .transformedHeight(this, transformationSpec)
                            .fillMaxWidth()
                            .testTag("watch_quick_add_repeat_button"),
                        icon = { Icon(WatchSyncAndEditorIcons.Repeat, contentDescription = null) },
                        label = {
                            Text(
                                text = "Repeat: $repeatSummary",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        secondaryLabel = { Text("Tap for days or Every N days") }
                    )
                }

                item(key = "qa_edit_details") {
                    FilledTonalButton(
                        onClick = {
                            haptics.select()
                            onEditDetails(effectiveDraft)
                        },
                        transformation = rememberSurfaceTransformation(transformationSpec),
                        modifier = Modifier
                            .transformedHeight(this, transformationSpec)
                            .fillMaxWidth()
                            .testTag("watch_quick_add_edit_button"),
                        icon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                        label = { Text("Edit Details") }
                    )
                }
            }
        }
    }
}

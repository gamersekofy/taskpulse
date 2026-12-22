package com.example.wear.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Edit
import com.example.wear.ui.icons.WatchSyncAndEditorIcons
import com.example.wear.ui.icons.WatchTimerAndNotificationIcons
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import android.text.format.DateFormat
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.material3.AlertDialog
import androidx.wear.compose.material3.AlertDialogDefaults
import androidx.wear.compose.material3.Button
import androidx.wear.compose.material3.ButtonDefaults
import androidx.wear.compose.material3.ButtonGroup
import androidx.wear.compose.material3.Card
import androidx.wear.compose.material3.CardDefaults
import androidx.wear.compose.material3.CompactButton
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
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.lazy.rememberTransformationSpec
import androidx.wear.compose.material3.lazy.transformedHeight
import androidx.compose.foundation.BorderStroke
import com.example.shared.NlpParsedTask
import com.example.shared.SchedulingValidators
import com.example.shared.SharedCardMaterial
import com.example.shared.SharedProject
import com.example.shared.SharedRecurrenceEngine
import com.example.shared.SharedTimeFormatting
import com.example.shared.SharedWorkItem
import com.example.wear.data.WatchProjectColor
import com.example.wear.ui.icons.WatchCategoryIcons
import com.example.wear.data.WatchProjectIcon
import com.example.wear.data.WatchWorkPriority
import com.example.wear.ui.LocalIs24HourFormat
import com.example.wear.ui.components.WatchDateTimePicker
import com.example.wear.ui.components.WatchPresetItem
import com.example.wear.ui.components.WatchPresetOption
import com.example.wear.ui.components.WatchPresetRow
import com.example.wear.ui.components.WatchProjectBadge
import com.example.wear.ui.components.WatchStepperDonePill
import com.example.wear.ui.components.rememberSurfaceTransformation
import com.example.wear.ui.components.rememberWatchDateTimePickerState
import com.example.wear.ui.components.rememberWatchTextInputLauncher
import com.example.wear.ui.DeadlinePresets

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.rotary.onRotaryScrollEvent
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.wear.compose.foundation.requestFocusOnHierarchyActive
import com.example.wear.data.icon
import com.example.wear.ui.WatchListDefaults
import com.example.wear.ui.rememberRotaryFocusRequester
import com.example.wear.ui.rotaryScrollableList
import com.example.wear.ui.theme.LocalWatchStepperVisibilityReporter
import com.example.wear.ui.theme.WatchUrgentSoonColor
import com.example.wear.ui.theme.rememberWatchHaptics
import com.example.wear.ui.theme.watchHeroSerifStyle
import androidx.wear.compose.foundation.lazy.items
import kotlinx.coroutines.delay

private enum class PomodoroTunerField(val title: String, val unit: String) {
    WORK_PERIODS("Work Periods", "sessions"),
    WORK_MINUTES("Work Length", "min"),
    BREAK_COUNT("Break Count", "breaks"),
    BREAK_MINUTES("Break Length", "min"),
    INTERVAL_DAYS("Interval", "days"),
    MAX_COMPLETIONS("End After", "repeats"),
    END_AFTER_DAYS("End After", "days")
}



@Composable
fun WatchProjectEditorScreen(
    existingProject: SharedProject?,
    onSave: (
        name: String,
        description: String,
        colorKey: String,
        iconKey: String,
        deadlineMillis: Long,
        autoDeleteOnComplete: Boolean,
        protectedProject: Boolean
    ) -> Unit
) {
    val haptics = rememberWatchHaptics()
    val listState = rememberTransformingLazyColumnState()
    val transformationSpec = rememberTransformationSpec()
    val rotaryFocusRequester = rememberRotaryFocusRequester()

    var name by remember(existingProject?.id) { mutableStateOf(existingProject?.name.orEmpty()) }
    var description by remember(existingProject?.id) { mutableStateOf(existingProject?.description.orEmpty()) }
    var colorKey by remember(existingProject?.id) { mutableStateOf(existingProject?.colorKey ?: WatchProjectColor.CORAL.name) }
    var iconKey by remember(existingProject?.id) { mutableStateOf(existingProject?.iconKey ?: WatchProjectIcon.ROCKET.name) }
    var deadlineMillis by remember(existingProject?.id) { mutableLongStateOf(existingProject?.deadlineMillis ?: 0L) }
    var autoDeleteOnComplete by remember(existingProject?.id) { mutableStateOf(existingProject?.autoDeleteOnComplete ?: false) }
    var protectedProject by remember(existingProject?.id) { mutableStateOf(existingProject?.protectedProject ?: false) }
    var showDeadlinePicker by remember(existingProject?.id) { mutableStateOf(false) }
    // Hoisted so the date step survives to the time step while the picker is shown.
    val deadlinePickerState = rememberWatchDateTimePickerState(initialMillis = deadlineMillis)

    val launchNameInput = rememberWatchTextInputLauncher(
        promptLabel = "Project Name",
        currentValue = name
    ) { name = it }
    val launchDescInput = rememberWatchTextInputLauncher(
        promptLabel = "Project Description",
        currentValue = description
    ) { description = it }

    val canSave = name.trim().isNotEmpty()

    if (showDeadlinePicker) {
        BackHandler { showDeadlinePicker = false }
        // Wear has no combined date/time dialog, so WatchDateTimePicker steps through both.
        WatchDateTimePicker(
            state = deadlinePickerState,
            allowDateOnly = true,
            onPicked = { picked, _ ->
                deadlineMillis = picked
                showDeadlinePicker = false
            }
        )
        return
    }

    ScreenScaffold(
        scrollState = listState,
        edgeButton = {
            EdgeButton(
                enabled = canSave,
                onClick = {
                    if (canSave) {
                        haptics.confirm()
                        onSave(
                            name.trim(),
                            description.trim(),
                            colorKey,
                            iconKey,
                            deadlineMillis,
                            autoDeleteOnComplete,
                            protectedProject
                        )
                    }
                },
                modifier = Modifier
                    .testTag("watch_project_save_button")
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
            contentPadding = WatchListDefaults.edgeAwareContentPadding(contentPadding),
            modifier = Modifier
                .fillMaxSize()
                // Clip to scaffold bounds so scrolled-out items do not overlap elements above.
                .clipToBounds()
                .rotaryScrollableList(listState, rotaryFocusRequester)
        ) {
            item(key = "pe_header") {
                Text(
                    text = if (existingProject == null) "New Project" else "Edit Project",
                    style = watchHeroSerifStyle(),
                    modifier = Modifier.padding(horizontal = 6.dp)
                )
            }

            item(key = "pe_name") {
                FilledTonalButton(
                    onClick = {
                        haptics.select()
                        launchNameInput()
                    },
                    transformation = rememberSurfaceTransformation(transformationSpec),
                    modifier = Modifier
                        .transformedHeight(this, transformationSpec)
                        .fillMaxWidth()
                        .testTag("watch_project_name_input"),
                    icon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                    label = {
                        Text(
                            // Keep it clean: the Wear keyboard offers both typing and dictation,
                            // so a long hint is unnecessary noise.
                            text = name.ifBlank { "Name" },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    secondaryLabel = if (name.isBlank()) {
                        { Text("Project name") }
                    } else {
                        null
                    }
                )
            }

            item(key = "pe_desc") {
                FilledTonalButton(
                    onClick = {
                        haptics.select()
                        launchDescInput()
                    },
                    transformation = rememberSurfaceTransformation(transformationSpec),
                    modifier = Modifier
                        .transformedHeight(this, transformationSpec)
                        .fillMaxWidth()
                        .testTag("watch_project_desc_input"),
                    icon = { Icon(WatchSyncAndEditorIcons.Notes, contentDescription = null) },
                    label = {
                        Text(
                            text = description.ifBlank { "Add description" },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                )
            }

            item(key = "pe_color_label") {
                Text(
                    text = "COLOR",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 8.dp)
                )
            }

            item(key = "pe_colors") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    // Six 38dp swatches plus gaps are wider than a watch screen, which squeezed
                    // the last one into an oval. Use weight so they divide the width evenly and
                    // keep their aspect ratio via aspectRatio(1f).
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    WatchProjectColor.entries.forEach { entry ->
                        val selected = colorKey == entry.name
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .aspectRatio(1f)
                                .clip(CircleShape)
                                .background(entry.accent)
                                .then(
                                    if (selected) Modifier.border(2.5.dp, Color.White, CircleShape) else Modifier
                                )
                                .clickable {
                                    haptics.select()
                                    colorKey = entry.name
                                }
                                .testTag("watch_color_${entry.name.lowercase()}"),
                            contentAlignment = Alignment.Center
                        ) {
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = entry.label,
                                    tint = Color.Black,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            item(key = "pe_icon_label") {
                Text(
                    text = "BADGE ICON",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 8.dp)
                )
            }

            item(key = "pe_icons") {
                val iconRows = remember { WatchProjectIcon.entries.chunked(4) }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    // Tighter vertical rhythm: the previous 6.dp left large gaps between rows.
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    val activeAccent = WatchProjectColor.safeValueOf(colorKey)
                    iconRows.forEach { rowIcons ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            // Pack the icons towards the centre with a small fixed gap instead of
                            // SpaceEvenly, which spread them to the screen edges.
                            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            rowIcons.forEach { entry ->
                                val selected = iconKey == entry.name
                                Box(
                                    // 40.dp visible disc, comfortably tappable, was 32.dp.
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (selected) activeAccent.accent else MaterialTheme.colorScheme.surfaceContainerHigh
                                        )
                                        .clickable {
                                            haptics.select()
                                            iconKey = entry.name
                                        }
                                        .testTag("watch_icon_${entry.name.lowercase()}"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = entry.vector,
                                        contentDescription = entry.label,
                                        tint = if (selected) Color.Black else MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item(key = "pe_deadline_label") {
                Text(
                    text = "DUE BY",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 8.dp)
                )
            }

            item(key = "pe_deadline_row1") {
                val now = remember { System.currentTimeMillis() }
                val in3d = remember(now) { SharedTimeFormatting.endOfDayOffsetMillis(3, now) }
                val nextWk = remember(now) { SharedTimeFormatting.endOfDayOffsetMillis(7, now) }
                val in2Wk = remember(now) { SharedTimeFormatting.endOfDayOffsetMillis(14, now) }

                val presets = listOf(
                    "None" to 0L,
                    "+3d" to in3d,
                    "1 Wk" to nextWk,
                    "2 Wk" to in2Wk,
                    null to DeadlinePresets.CUSTOM
                )
                val targets = presets.map { it.second }
                val selection = DeadlinePresets.selection(targets, deadlineMillis)
                WatchPresetRow(
                    options = presets.mapIndexed { i, (label, _) ->
                        val option = if (label == null) {
                            WatchPresetOption.Glyph(WatchTimerAndNotificationIcons.Schedule, "Pick a custom deadline")
                        } else {
                            WatchPresetOption.Label(label)
                        }
                        WatchPresetItem(option = option, selected = selection[i])
                    },
                    onSelect = { index ->
                        haptics.select()
                        val target = presets[index].second
                        if (target == DeadlinePresets.CUSTOM) {
                            deadlinePickerState.resetStep()
                            showDeadlinePicker = true
                        } else {
                            deadlineMillis = target
                        }
                    }
                )
            }

            if (deadlineMillis > 0L) {
                item(key = "pe_deadline_value") {
                    val is24Hour = LocalIs24HourFormat.current ?: DateFormat.is24HourFormat(LocalContext.current)
                    val deadlineHasTime = !SharedTimeFormatting.isEndOfDayAnchor(deadlineMillis)
                    Text(
                        // Include the year: a custom deadline set for next year was
                        // indistinguishable from one this year without it.
                        text = SharedTimeFormatting.formatDateTime(
                            millis = deadlineMillis,
                            hasTime = deadlineHasTime,
                            is24Hour = is24Hour
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 8.dp)
                    )
                }
            }

            item(key = "pe_auto_delete") {
                androidx.wear.compose.material3.SwitchButton(
                    checked = autoDeleteOnComplete,
                    onCheckedChange = {
                        haptics.select()
                        autoDeleteOnComplete = it
                    },
                    transformation = rememberSurfaceTransformation(transformationSpec),
                    modifier = Modifier
                        .transformedHeight(this, transformationSpec)
                        .fillMaxWidth()
                        .testTag("watch_project_auto_delete_switch"),
                    label = { Text("Delete on done", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    secondaryLabel = { Text("No history", maxLines = 1) }
                )
            }

            item(key = "pe_protected") {
                androidx.wear.compose.material3.SwitchButton(
                    checked = protectedProject,
                    onCheckedChange = {
                        haptics.select()
                        protectedProject = it
                    },
                    transformation = rememberSurfaceTransformation(transformationSpec),
                    modifier = Modifier
                        .transformedHeight(this, transformationSpec)
                        .fillMaxWidth()
                        .testTag("watch_project_protected_switch"),
                    label = { Text("Lock project", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    secondaryLabel = { Text("Uses watch lock", maxLines = 1) }
                )
            }
        }
    }
}

@Composable
fun WatchWorkItemEditorScreen(
    existingItem: SharedWorkItem?,
    projects: List<SharedProject>,
    initialProjectId: String?,
    allWorkItems: List<SharedWorkItem> = emptyList(),
    initialDraft: NlpParsedTask? = null,
    initialScheduledStartMillis: Long = 0L,
    initialScheduleHasTime: Boolean = true,
    onSave: (
        projectId: String,
        title: String,
        notes: String,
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
        recurrenceEndAnchorMillis: Long,
        cardFinishOverride: String
    ) -> Unit
) {
    val haptics = rememberWatchHaptics()
    val listState = rememberTransformingLazyColumnState()
    val transformationSpec = rememberTransformationSpec()
    val rotaryFocusRequester = rememberRotaryFocusRequester()

    val draft = if (existingItem == null) initialDraft else null
    val draftKey = Triple(existingItem?.id ?: draft?.rawInput, initialScheduledStartMillis, initialScheduleHasTime)

    val defaultProjectId = remember(
        existingItem?.id,
        existingItem?.projectId,
        draft?.matchedProjectId,
        initialProjectId,
        projects
    ) {
        val candidate = existingItem?.projectId
            ?: draft?.matchedProjectId
            ?: initialProjectId
        when {
            candidate == null -> SharedRecurrenceEngine.INBOX_PROJECT_ID
            candidate == SharedRecurrenceEngine.INBOX_PROJECT_ID ||
                candidate == SharedRecurrenceEngine.INBOX_ROUTE_ID -> SharedRecurrenceEngine.INBOX_PROJECT_ID
            projects.any { it.id == candidate } -> candidate
            else -> SharedRecurrenceEngine.INBOX_PROJECT_ID
        }
    }

    var projectId by remember(draftKey, defaultProjectId) { mutableStateOf(defaultProjectId) }
    var title by remember(draftKey) { mutableStateOf(existingItem?.title ?: draft?.title.orEmpty()) }
    var notes by remember(draftKey) { mutableStateOf(existingItem?.notes.orEmpty()) }
    var priorityKey by remember(draftKey) {
        mutableStateOf(existingItem?.priority ?: draft?.priority ?: WatchWorkPriority.MEDIUM.name)
    }
    var scheduledStartMillis by remember(draftKey) {
        mutableLongStateOf(existingItem?.scheduledStartMillis ?: draft?.scheduledStartMillis ?: initialScheduledStartMillis)
    }
    var scheduleHasTime by remember(draftKey) {
        mutableStateOf(existingItem?.scheduleHasTime ?: draft?.scheduleHasTime ?: initialScheduleHasTime)
    }
    var deadlineMillis by remember(draftKey) {
        mutableLongStateOf(existingItem?.deadlineMillis ?: draft?.deadlineMillis ?: 0L)
    }
    var deadlineHasTime by remember(draftKey) {
        mutableStateOf(existingItem?.deadlineHasTime ?: draft?.deadlineHasTime ?: false)
    }
    var recurrenceType by remember(draftKey) {
        mutableStateOf(
            SharedRecurrenceEngine.sanitizeType(
                existingItem?.recurrenceType ?: draft?.recurrenceType ?: SharedRecurrenceEngine.RECURRENCE_NONE
            )
        )
    }
    var recurrenceDaysMask by remember(draftKey) {
        mutableLongStateOf(
            SharedRecurrenceEngine.sanitizeMask(
                existingItem?.recurrenceDaysMask ?: draft?.recurrenceDaysMask ?: 0L
            )
        )
    }
    var recurrenceIntervalDays by remember(draftKey) {
        mutableLongStateOf(
            SharedRecurrenceEngine.sanitizeInterval(
                existingItem?.recurrenceIntervalDays ?: draft?.recurrenceIntervalDays ?: 1L
            )
        )
    }
    var recurrenceMaxCount by remember(draftKey) {
        mutableLongStateOf(
            SharedRecurrenceEngine.sanitizeMaxCount(
                existingItem?.recurrenceMaxCount ?: draft?.recurrenceMaxCount ?: 0L
            )
        )
    }
    var recurrenceEndAfterDays by remember(draftKey) {
        mutableLongStateOf(
            SharedRecurrenceEngine.sanitizeEndAfterDays(
                existingItem?.recurrenceEndAfterDays ?: draft?.recurrenceEndAfterDays ?: 0L
            )
        )
    }
    var recurrenceEndAnchorMillis by remember(draftKey) {
        mutableLongStateOf(
            existingItem?.recurrenceEndAnchorMillis ?: draft?.recurrenceEndAnchorMillis ?: 0L
        )
    }
    var cardFinishOverride by remember(draftKey) {
        mutableStateOf(SharedCardMaterial.fromOverrideOrNull(existingItem?.cardFinishOverride)?.name.orEmpty())
    }
    var showDeadlinePicker by remember(draftKey) { mutableStateOf(false) }
    var showSchedulePicker by remember(draftKey) { mutableStateOf(false) }
    var showProjectPicker by remember(draftKey) { mutableStateOf(false) }
    var showRecurrenceScreen by remember(draftKey) { mutableStateOf(false) }
    var showCardFinishPicker by remember(draftKey) { mutableStateOf(false) }
    var showRecurrenceInfoDialog by remember(draftKey) { mutableStateOf(false) }
    var moreOptionsExpanded by remember(draftKey) {
        val hasDeadline = (existingItem?.deadlineMillis ?: draft?.deadlineMillis ?: 0L) > 0L
        val hasRepeat = SharedRecurrenceEngine.sanitizeType(
            existingItem?.recurrenceType ?: draft?.recurrenceType ?: SharedRecurrenceEngine.RECURRENCE_NONE
        ) != SharedRecurrenceEngine.RECURRENCE_NONE
        val hasFinishOverride = SharedCardMaterial.fromOverrideOrNull(existingItem?.cardFinishOverride) != null
        mutableStateOf(hasDeadline || hasRepeat || hasFinishOverride)
    }
    val deadlinePickerState = rememberWatchDateTimePickerState(initialMillis = deadlineMillis)
    val schedulePickerState = rememberWatchDateTimePickerState(initialMillis = scheduledStartMillis)

    var workPeriods by remember(draftKey) {
        mutableIntStateOf((existingItem?.effectiveWorkPeriods ?: draft?.pomodoroWorkPeriods ?: 2L).toInt().coerceIn(1, 12))
    }
    var workMinutes by remember(draftKey) {
        mutableIntStateOf((existingItem?.effectiveWorkMinutes ?: draft?.pomodoroWorkMinutes ?: 25L).toInt().coerceIn(5, 120))
    }
    var breakCount by remember(draftKey) {
        mutableIntStateOf((existingItem?.effectiveBreakCount ?: draft?.pomodoroBreakCount ?: 1L).toInt().coerceIn(0, 12))
    }
    var breakMinutes by remember(draftKey) {
        mutableIntStateOf((existingItem?.effectiveBreakMinutes ?: draft?.pomodoroBreakMinutes ?: 5L).toInt().coerceIn(1, 60))
    }

    var activeStepperField by remember { mutableStateOf<PomodoroTunerField?>(null) }

    if (activeStepperField != null) {
        BackHandler { activeStepperField = null }
        PomodoroStepperSubScreen(
            field = activeStepperField!!,
            workPeriods = workPeriods,
            workMinutes = workMinutes,
            breakCount = breakCount,
            breakMinutes = breakMinutes,
            intervalDays = recurrenceIntervalDays.toInt(),
            maxCount = recurrenceMaxCount.toInt().coerceAtLeast(1),
            endAfterDays = recurrenceEndAfterDays.toInt().coerceAtLeast(1),
            onChange = { next ->
                haptics.select()
                when (activeStepperField!!) {
                    PomodoroTunerField.WORK_PERIODS -> {
                        workPeriods = next.coerceIn(1, 12)
                        if (breakCount > workPeriods) breakCount = workPeriods
                    }
                    PomodoroTunerField.WORK_MINUTES -> workMinutes = next.coerceIn(5, 120)
                    PomodoroTunerField.BREAK_COUNT -> breakCount = next.coerceIn(0, workPeriods)
                    PomodoroTunerField.BREAK_MINUTES -> breakMinutes = next.coerceIn(1, 60)
                    PomodoroTunerField.INTERVAL_DAYS -> recurrenceIntervalDays = next.toLong().coerceIn(1L, 365L)
                    PomodoroTunerField.MAX_COMPLETIONS -> {
                        recurrenceMaxCount = next.toLong().coerceIn(1L, 365L)
                        recurrenceEndAfterDays = 0L
                        recurrenceEndAnchorMillis = 0L
                    }
                    PomodoroTunerField.END_AFTER_DAYS -> {
                        recurrenceEndAfterDays = next.toLong().coerceIn(1L, 3650L)
                        recurrenceMaxCount = 0L
                        if (recurrenceEndAnchorMillis <= 0L) {
                            recurrenceEndAnchorMillis = SharedRecurrenceEngine.resolveEndAnchorMillis(
                                explicitAnchorMillis = 0L,
                                scheduledStartMillis = scheduledStartMillis,
                                nowMillis = System.currentTimeMillis()
                            )
                        }
                    }
                }
            },
            onDone = {
                haptics.confirm()
                activeStepperField = null
            }
        )
        return
    }

    if (showRecurrenceScreen) {
        BackHandler { showRecurrenceScreen = false }
        WatchRecurrenceSubScreen(
            initialType = recurrenceType,
            initialDaysMask = recurrenceDaysMask,
            initialIntervalDays = recurrenceIntervalDays,
            initialMaxCount = recurrenceMaxCount,
            initialEndAfterDays = recurrenceEndAfterDays,
            initialEndAnchorMillis = recurrenceEndAnchorMillis,
            scheduledStartMillis = scheduledStartMillis,
            onConfirm = { pickedType, pickedMask, pickedInterval, pickedMaxCount, pickedEndDays, pickedEndAnchor ->
                recurrenceType = pickedType
                recurrenceDaysMask = pickedMask
                recurrenceIntervalDays = pickedInterval
                recurrenceMaxCount = pickedMaxCount
                recurrenceEndAfterDays = pickedEndDays
                recurrenceEndAnchorMillis = pickedEndAnchor
                if (SharedRecurrenceEngine.isRecurring(pickedType, pickedMask, pickedInterval) && scheduledStartMillis <= 0L) {
                    scheduledStartMillis = SharedRecurrenceEngine.initialOccurrenceMillis(
                        recurrenceType = pickedType,
                        recurrenceDaysMask = pickedMask,
                        recurrenceIntervalDays = pickedInterval,
                        nowMillis = System.currentTimeMillis()
                    )
                    scheduleHasTime = false
                }
                showRecurrenceScreen = false
            }
        )
        return
    }

    if (showCardFinishPicker) {
        BackHandler { showCardFinishPicker = false }
        WatchCardFinishPickerSubScreen(
            selectedFinishName = cardFinishOverride,
            onSelect = { nextFinish ->
                cardFinishOverride = nextFinish
                showCardFinishPicker = false
            }
        )
        return
    }

    if (showProjectPicker) {
        BackHandler { showProjectPicker = false }
        WatchProjectPickerSubScreen(
            projects = projects,
            selectedProjectId = projectId,
            onSelect = { pickedId ->
                projectId = pickedId
                showProjectPicker = false
            }
        )
        return
    }

    if (showDeadlinePicker) {
        BackHandler { showDeadlinePicker = false }
        WatchDateTimePicker(
            state = deadlinePickerState,
            allowDateOnly = true,
            onPicked = { picked, pickedHasTime ->
                deadlineMillis = picked
                deadlineHasTime = pickedHasTime
                showDeadlinePicker = false
            }
        )
        return
    }

    if (showSchedulePicker) {
        BackHandler { showSchedulePicker = false }
        WatchDateTimePicker(
            state = schedulePickerState,
            allowDateOnly = true,
            onPicked = { picked, pickedHasTime ->
                scheduledStartMillis = picked
                scheduleHasTime = pickedHasTime
                showSchedulePicker = false
            }
        )
        return
    }

    val launchTitleInput = rememberWatchTextInputLauncher(
        promptLabel = "Work Item Title",
        currentValue = title
    ) { title = it }
    val launchNotesInput = rememberWatchTextInputLauncher(
        promptLabel = "Notes",
        currentValue = notes
    ) { notes = it }

    val selectedProject = projects.firstOrNull { it.id == projectId }
    val canSave = title.trim().isNotEmpty()
    val is24Hour = LocalIs24HourFormat.current ?: DateFormat.is24HourFormat(LocalContext.current)
    val totalDurationMinutes = workPeriods.toLong().coerceIn(1L, 12L) * workMinutes.toLong().coerceIn(5L, 120L)
    val projectDeadlineMillis = selectedProject?.deadlineMillis ?: 0L

    val deadlineWarning = remember(
        scheduledStartMillis,
        scheduleHasTime,
        totalDurationMinutes,
        deadlineMillis,
        deadlineHasTime,
        projectDeadlineMillis,
        is24Hour
    ) {
        SchedulingValidators.validateDeadlineConflict(
            scheduledStartMillis = scheduledStartMillis,
            scheduleHasTime = scheduleHasTime,
            totalDurationMinutes = totalDurationMinutes,
            itemDeadlineMillis = deadlineMillis,
            itemDeadlineHasTime = deadlineHasTime,
            projectDeadlineMillis = projectDeadlineMillis,
            is24Hour = is24Hour
        )
    }

    val overlapWarning = remember(
        existingItem?.id,
        scheduledStartMillis,
        scheduleHasTime,
        totalDurationMinutes,
        allWorkItems,
        is24Hour
    ) {
        SchedulingValidators.findSlotOverlaps(
            candidateId = existingItem?.id,
            scheduledStartMillis = scheduledStartMillis,
            scheduleHasTime = scheduleHasTime,
            totalDurationMinutes = totalDurationMinutes,
            existingItems = allWorkItems,
            is24Hour = is24Hour
        )
    }

    ScreenScaffold(
        scrollState = listState,
        edgeButton = {
            EdgeButton(
                enabled = canSave,
                onClick = {
                    if (canSave) {
                        haptics.confirm()
                        val resolvedAnchor = if (recurrenceEndAfterDays > 0L) {
                            SharedRecurrenceEngine.resolveEndAnchorMillis(
                                explicitAnchorMillis = recurrenceEndAnchorMillis,
                                scheduledStartMillis = scheduledStartMillis,
                                nowMillis = System.currentTimeMillis()
                            )
                        } else {
                            0L
                        }
                        onSave(
                            projectId,
                            title.trim(),
                            notes.trim(),
                            priorityKey,
                            scheduledStartMillis,
                            scheduleHasTime,
                            workMinutes.toLong(),
                            breakMinutes.toLong(),
                            workPeriods.toLong(),
                            breakCount.toLong(),
                            deadlineMillis,
                            deadlineHasTime,
                            recurrenceType,
                            recurrenceDaysMask,
                            recurrenceIntervalDays,
                            recurrenceMaxCount,
                            recurrenceEndAfterDays,
                            resolvedAnchor,
                            cardFinishOverride
                        )
                    }
                },
                modifier = Modifier
                    .testTag("watch_item_save_button")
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
                // Clip to scaffold bounds so scrolled-out items do not overlap elements above.
                .clipToBounds()
                .rotaryScrollableList(listState, rotaryFocusRequester)
        ) {
            item(key = "wi_header") {
                Text(
                    text = if (existingItem == null) "New Work Item" else "Edit Work Item",
                    style = watchHeroSerifStyle(),
                    modifier = Modifier.padding(horizontal = 6.dp)
                )
            }

            item(key = "wi_title") {
                FilledTonalButton(
                    onClick = {
                        haptics.select()
                        launchTitleInput()
                    },
                    transformation = rememberSurfaceTransformation(transformationSpec),
                    modifier = Modifier
                        .transformedHeight(this, transformationSpec)
                        .fillMaxWidth()
                        .testTag("watch_item_title_input"),
                    icon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                    label = {
                        Text(
                            // See the project editor: keep the hint short and clean.
                            text = title.ifBlank { "Name" },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                )
            }

            item(key = "wi_project") {
                val isInbox = selectedProject == null
                val projAccent = if (isInbox) WatchProjectColor.SKY else WatchProjectColor.safeValueOf(selectedProject?.colorKey ?: "CORAL")
                val badgeVector = selectedProject?.let { WatchProjectIcon.safeValueOf(it.iconKey).vector }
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
                        .testTag("watch_item_project_picker"),
                    icon = { WatchProjectBadge(color = projAccent, vector = badgeVector, size = 24.dp) },
                    label = {
                        Text(
                            text = selectedProject?.name ?: SharedRecurrenceEngine.INBOX_DISPLAY_NAME,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    secondaryLabel = { Text("Tap to change workspace") }
                )
            }

            item(key = "wi_notes") {
                FilledTonalButton(
                    onClick = {
                        haptics.select()
                        launchNotesInput()
                    },
                    transformation = rememberSurfaceTransformation(transformationSpec),
                    modifier = Modifier
                        .transformedHeight(this, transformationSpec)
                        .fillMaxWidth()
                        .testTag("watch_item_notes_input"),
                    icon = { Icon(WatchSyncAndEditorIcons.Notes, contentDescription = null) },
                    label = { Text(notes.ifBlank { "Add notes (optional)" }, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                )
            }

            item(key = "wi_priority_label") {
                Text(
                    text = "PRIORITY",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 8.dp)
                )
            }

            item(key = "wi_priority") {
                ButtonGroup(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    WatchWorkPriority.entries.forEach { p ->
                        val interaction = remember(p) { MutableInteractionSource() }
                        val selected = priorityKey == p.name
                        Button(
                            onClick = {
                                haptics.select()
                                priorityKey = p.name
                            },
                            interactionSource = interaction,
                            colors = if (selected) ButtonDefaults.buttonColors() else ButtonDefaults.filledTonalButtonColors(),
                            modifier = Modifier
                                .weight(1f)
                                .animateWidth(interaction)
                                .testTag("watch_priority_${p.name.lowercase()}")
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

            item(key = "wi_pomodoro_label") {
                Text(
                    text = "POMODORO PLAN",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 8.dp)
                )
            }

            item(key = "wi_pomo_periods") {
                FilledTonalButton(
                    onClick = {
                        haptics.select()
                        activeStepperField = PomodoroTunerField.WORK_PERIODS
                    },
                    transformation = rememberSurfaceTransformation(transformationSpec),
                    modifier = Modifier
                        .transformedHeight(this, transformationSpec)
                        .fillMaxWidth()
                        .testTag("watch_tune_work_periods"),
                    icon = { Icon(WatchTimerAndNotificationIcons.Timer, contentDescription = null) },
                    label = { Text("$workPeriods Work Period${if (workPeriods == 1) "" else "s"}") },
                    secondaryLabel = { Text("Tap to tune with Stepper") }
                )
            }

            item(key = "wi_pomo_work_len") {
                FilledTonalButton(
                    onClick = {
                        haptics.select()
                        activeStepperField = PomodoroTunerField.WORK_MINUTES
                    },
                    transformation = rememberSurfaceTransformation(transformationSpec),
                    modifier = Modifier
                        .transformedHeight(this, transformationSpec)
                        .fillMaxWidth()
                        .testTag("watch_tune_work_minutes"),
                    label = { Text("Work Length: ${workMinutes}m") }
                )
            }

            item(key = "wi_pomo_breaks") {
                FilledTonalButton(
                    onClick = {
                        haptics.select()
                        activeStepperField = PomodoroTunerField.BREAK_COUNT
                    },
                    transformation = rememberSurfaceTransformation(transformationSpec),
                    modifier = Modifier
                        .transformedHeight(this, transformationSpec)
                        .fillMaxWidth()
                        .testTag("watch_tune_break_count"),
                    label = { Text("Breaks: $breakCount × ${breakMinutes}m") },
                    secondaryLabel = { Text("Tap to adjust break count") }
                )
            }

            if (breakCount > 0) {
                item(key = "wi_pomo_break_len") {
                    FilledTonalButton(
                        onClick = {
                            haptics.select()
                            activeStepperField = PomodoroTunerField.BREAK_MINUTES
                        },
                        transformation = rememberSurfaceTransformation(transformationSpec),
                        modifier = Modifier
                            .transformedHeight(this, transformationSpec)
                            .fillMaxWidth()
                            .testTag("watch_tune_break_minutes"),
                        label = { Text("Break Length: ${breakMinutes}m") }
                    )
                }
            }

            item(key = "wi_start_label") {
                Text(
                    text = "DATE",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 8.dp)
                )
            }

            item(key = "wi_start_presets") {
                val now = remember { System.currentTimeMillis() }
                val todayAnytime = remember(now) { SharedTimeFormatting.endOfDayOffsetMillis(0, now) }
                val tmrwAnytime = remember(now) { SharedTimeFormatting.endOfDayOffsetMillis(1, now) }
                val isNone = scheduledStartMillis <= 0L
                val isNow = scheduledStartMillis > 0L && scheduleHasTime &&
                    kotlin.math.abs(scheduledStartMillis - now) < 600_000L
                val isToday = scheduledStartMillis > 0L && !scheduleHasTime &&
                    SharedTimeFormatting.isSameDay(scheduledStartMillis, todayAnytime)
                val isTmrw = scheduledStartMillis > 0L && !scheduleHasTime &&
                    SharedTimeFormatting.isSameDay(scheduledStartMillis, tmrwAnytime)
                val isCustom = scheduledStartMillis > 0L && !isNow && !isToday && !isTmrw

                WatchPresetRow(
                    options = listOf(
                        WatchPresetItem(WatchPresetOption.Label("None"), selected = isNone),
                        WatchPresetItem(WatchPresetOption.Label("Now"), selected = isNow),
                        WatchPresetItem(WatchPresetOption.Label("Today"), selected = isToday),
                        WatchPresetItem(WatchPresetOption.Label("Tmrw"), selected = isTmrw),
                        WatchPresetItem(
                            WatchPresetOption.Glyph(
                                WatchTimerAndNotificationIcons.Schedule,
                                "Pick custom date and time"
                            ),
                            selected = isCustom
                        )
                    ),
                    onSelect = { index ->
                        haptics.select()
                        when (index) {
                            0 -> {
                                scheduledStartMillis = 0L
                                scheduleHasTime = true
                            }
                            1 -> {
                                scheduledStartMillis = System.currentTimeMillis()
                                scheduleHasTime = true
                            }
                            2 -> {
                                scheduledStartMillis = todayAnytime
                                scheduleHasTime = false
                            }
                            3 -> {
                                scheduledStartMillis = tmrwAnytime
                                scheduleHasTime = false
                            }
                            else -> {
                                schedulePickerState.resetStep()
                                showSchedulePicker = true
                            }
                        }
                    }
                )
            }

            if (scheduledStartMillis > 0L) {
                item(key = "wi_start_value") {
                    Text(
                        text = SharedTimeFormatting.formatDateTime(
                            millis = scheduledStartMillis,
                            hasTime = scheduleHasTime,
                            is24Hour = is24Hour
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 8.dp)
                    )
                }
            }

            item(key = "wi_more_options_toggle") {
                val summary = buildList {
                    if (deadlineMillis > 0L) add("Due by set")
                    if (recurrenceType != SharedRecurrenceEngine.RECURRENCE_NONE) add("Repeats")
                }.joinToString(" · ").ifEmpty { "Due by, Repeat" }
                FilledTonalButton(
                    onClick = {
                        haptics.select()
                        moreOptionsExpanded = !moreOptionsExpanded
                    },
                    transformation = rememberSurfaceTransformation(transformationSpec),
                    modifier = Modifier
                        .transformedHeight(this, transformationSpec)
                        .fillMaxWidth()
                        .testTag("watch_editor_more_options_toggle"),
                    label = {
                        Text(
                            text = if (moreOptionsExpanded) "Hide options" else "More options",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    secondaryLabel = {
                        Text(
                            text = summary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                )
            }

            val isIntervalMode = recurrenceType == SharedRecurrenceEngine.RECURRENCE_INTERVAL_DAYS
            if (moreOptionsExpanded && !isIntervalMode) {
                item(key = "wi_deadline_label") {
                    Text(
                        text = "DUE BY",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 8.dp)
                    )
                }

                item(key = "wi_deadline_presets") {
                    val now = remember { System.currentTimeMillis() }
                    val todayEod = remember(now) { SharedTimeFormatting.endOfDayOffsetMillis(0, now) }
                    val tomorrowEod = remember(now) { SharedTimeFormatting.endOfDayOffsetMillis(1, now) }
                    val threeDaysEod = remember(now) { SharedTimeFormatting.endOfDayOffsetMillis(3, now) }
                    val deadlineOptions = listOf(
                        "None" to 0L,
                        "Today" to todayEod,
                        "Tmrw" to tomorrowEod,
                        "+3d" to threeDaysEod,
                        null to DeadlinePresets.CUSTOM
                    )
                    val targets = deadlineOptions.map { it.second }
                    val selection = DeadlinePresets.selection(targets, deadlineMillis)
                    WatchPresetRow(
                        options = deadlineOptions.mapIndexed { i, (label, _) ->
                            val option = if (label == null) {
                                WatchPresetOption.Glyph(WatchTimerAndNotificationIcons.Schedule, "Pick a custom deadline")
                            } else {
                                WatchPresetOption.Label(label)
                            }
                            WatchPresetItem(option = option, selected = selection[i])
                        },
                        onSelect = { index ->
                            haptics.select()
                            val target = deadlineOptions[index].second
                            if (target == DeadlinePresets.CUSTOM) {
                                deadlinePickerState.resetStep()
                                showDeadlinePicker = true
                            } else {
                                deadlineMillis = target
                                deadlineHasTime = false
                            }
                        }
                    )
                }

                if (deadlineMillis > 0L) {
                    item(key = "wi_deadline_value") {
                        Text(
                            text = SharedTimeFormatting.formatDateTime(
                                millis = deadlineMillis,
                                hasTime = deadlineHasTime,
                                is24Hour = is24Hour
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 8.dp)
                        )
                    }
                }
            } else if (moreOptionsExpanded) {
                item(key = "wi_end_rec_label") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "END RECURRENCE",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )
                        IconButton(
                            onClick = {
                                haptics.select()
                                showRecurrenceInfoDialog = true
                            },
                            colors = IconButtonDefaults.filledTonalIconButtonColors(),
                            modifier = Modifier
                                .size(34.dp)
                                .testTag("watch_end_rec_info_button")
                        ) {
                            Icon(
                                imageVector = WatchSyncAndEditorIcons.Info,
                                contentDescription = "How repeat and deadlines work",
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }

                item(key = "wi_end_rec_modes") {
                    WatchEndRecurrenceModeRow(
                        maxCount = recurrenceMaxCount,
                        endAfterDays = recurrenceEndAfterDays,
                        onSelectNever = {
                            haptics.select()
                            recurrenceMaxCount = 0L
                            recurrenceEndAfterDays = 0L
                            recurrenceEndAnchorMillis = 0L
                        },
                        onSelectRepeats = {
                            haptics.select()
                            if (recurrenceMaxCount <= 0L) recurrenceMaxCount = 5L
                            recurrenceEndAfterDays = 0L
                            recurrenceEndAnchorMillis = 0L
                            activeStepperField = PomodoroTunerField.MAX_COMPLETIONS
                        },
                        onSelectDays = {
                            haptics.select()
                            recurrenceMaxCount = 0L
                            if (recurrenceEndAfterDays <= 0L) recurrenceEndAfterDays = 10L
                            if (recurrenceEndAnchorMillis <= 0L) {
                                recurrenceEndAnchorMillis = SharedRecurrenceEngine.resolveEndAnchorMillis(
                                    explicitAnchorMillis = 0L,
                                    scheduledStartMillis = scheduledStartMillis,
                                    nowMillis = System.currentTimeMillis()
                                )
                            }
                            activeStepperField = PomodoroTunerField.END_AFTER_DAYS
                        }
                    )
                }

                if (recurrenceMaxCount > 0L) {
                    item(key = "wi_end_rec_count_btn") {
                        FilledTonalButton(
                            onClick = {
                                haptics.select()
                                activeStepperField = PomodoroTunerField.MAX_COMPLETIONS
                            },
                            transformation = rememberSurfaceTransformation(transformationSpec),
                            modifier = Modifier
                                .transformedHeight(this, transformationSpec)
                                .fillMaxWidth()
                                .testTag("watch_end_max_count_button"),
                            label = { Text("End after $recurrenceMaxCount repeats") },
                            secondaryLabel = { Text("Tap to tune") }
                        )
                    }
                } else if (recurrenceEndAfterDays > 0L) {
                    item(key = "wi_end_rec_days_btn") {
                        FilledTonalButton(
                            onClick = {
                                haptics.select()
                                activeStepperField = PomodoroTunerField.END_AFTER_DAYS
                            },
                            transformation = rememberSurfaceTransformation(transformationSpec),
                            modifier = Modifier
                                .transformedHeight(this, transformationSpec)
                                .fillMaxWidth()
                                .testTag("watch_end_days_button"),
                            label = { Text("End after $recurrenceEndAfterDays days") },
                            secondaryLabel = { Text("Tap to tune") }
                        )
                    }
                }

                if (deadlineMillis > 0L) {
                    item(key = "wi_interval_also_due") {
                        val dueStr = SharedTimeFormatting.formatDateTime(
                            millis = deadlineMillis,
                            hasTime = deadlineHasTime,
                            is24Hour = is24Hour
                        )
                        FilledTonalButton(
                            onClick = {
                                haptics.select()
                                deadlineMillis = 0L
                                deadlineHasTime = false
                            },
                            transformation = rememberSurfaceTransformation(transformationSpec),
                            modifier = Modifier
                                .transformedHeight(this, transformationSpec)
                                .fillMaxWidth()
                                .testTag("watch_interval_also_due_chip"),
                            icon = { Icon(WatchSyncAndEditorIcons.DeleteForever, contentDescription = "Clear deadline") },
                            label = { Text("Also due $dueStr", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            secondaryLabel = { Text("Stops first • Tap to clear") }
                        )
                    }
                }
            }

            if (moreOptionsExpanded) {
            item(key = "wi_repeat_label") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "REPEAT",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary
                    )
                    IconButton(
                        onClick = {
                            haptics.select()
                            showRecurrenceInfoDialog = true
                        },
                        colors = IconButtonDefaults.filledTonalIconButtonColors(),
                        modifier = Modifier
                            .size(34.dp)
                            .testTag("watch_repeat_deadline_info_button")
                    ) {
                        Icon(
                            imageVector = WatchSyncAndEditorIcons.Info,
                            contentDescription = "How repeat and deadlines work",
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            item(key = "wi_repeat_button") {
                val repeatSummary = SharedRecurrenceEngine.formatSummaryLabel(
                    recurrenceType = recurrenceType,
                    recurrenceDaysMask = recurrenceDaysMask,
                    recurrenceIntervalDays = recurrenceIntervalDays
                )
                val boundLabel = SharedRecurrenceEngine.formatBoundBadgeLabel(
                    status = "TODO",
                    recurrenceType = recurrenceType,
                    recurrenceDaysMask = recurrenceDaysMask,
                    recurrenceIntervalDays = recurrenceIntervalDays,
                    recurrenceMaxCount = recurrenceMaxCount,
                    recurrenceCompletedCount = 0L,
                    recurrenceEndAfterDays = recurrenceEndAfterDays,
                    recurrenceEndAnchorMillis = recurrenceEndAnchorMillis,
                    recurrenceSeriesFinished = false
                )
                val isRepeating = SharedRecurrenceEngine.isRecurring(
                    recurrenceType = recurrenceType,
                    recurrenceDaysMask = recurrenceDaysMask,
                    recurrenceIntervalDays = recurrenceIntervalDays
                )
                FilledTonalButton(
                    onClick = {
                        haptics.select()
                        showRecurrenceScreen = true
                    },
                    transformation = rememberSurfaceTransformation(transformationSpec),
                    modifier = Modifier
                        .transformedHeight(this, transformationSpec)
                        .fillMaxWidth()
                        .testTag("watch_item_repeat_button"),
                    icon = { Icon(WatchSyncAndEditorIcons.Repeat, contentDescription = null) },
                    label = {
                        Text(
                            text = repeatSummary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    secondaryLabel = when {
                        boundLabel != null -> { { Text(boundLabel, maxLines = 1, overflow = TextOverflow.Ellipsis) } }
                        isRepeating -> { { Text("Tap to change schedule") } }
                        else -> null
                    }
                )
            }

            item(key = "wi_card_finish_label") {
                Text(
                    text = "CARD FINISH",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 8.dp)
                )
            }

            item(key = "wi_card_finish_button") {
                val activeMaterial = SharedCardMaterial.fromOverrideOrNull(cardFinishOverride)
                FilledTonalButton(
                    onClick = {
                        haptics.select()
                        showCardFinishPicker = true
                    },
                    transformation = rememberSurfaceTransformation(transformationSpec),
                    modifier = Modifier
                        .transformedHeight(this, transformationSpec)
                        .fillMaxWidth()
                        .testTag("watch_item_card_finish_button"),
                    icon = { Icon(WatchCategoryIcons.Palette, contentDescription = null) },
                    label = {
                        Text(
                            text = activeMaterial?.label ?: "Auto",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    secondaryLabel = {
                        Text(
                            text = if (activeMaterial == null) "Matches deck order" else "Tap to change finish",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                )
            }
            }

            if (deadlineWarning != null) {
                item(key = "wi_deadline_warning") {
                    WatchSchedulingWarningCard(
                        title = "Schedule vs Deadline",
                        message = deadlineWarning.message,
                        modifier = Modifier
                            .transformedHeight(this, transformationSpec)
                            .testTag("watch_deadline_warning_card")
                    )
                }
            }

            if (overlapWarning != null) {
                item(key = "wi_overlap_warning") {
                    WatchSchedulingWarningCard(
                        title = "Schedule Overlap",
                        message = overlapWarning.message,
                        modifier = Modifier
                            .transformedHeight(this, transformationSpec)
                            .testTag("watch_overlap_warning_card")
                    )
                }
            }
        }
    }

    AlertDialog(
        visible = showRecurrenceInfoDialog,
        onDismissRequest = { showRecurrenceInfoDialog = false },
        icon = {
            Icon(
                imageVector = WatchSyncAndEditorIcons.Info,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(26.dp)
            )
        },
        title = { Text("Repeat & Due by", maxLines = 2, overflow = TextOverflow.Ellipsis) },
        text = {
            Text(
                text = "Only Date repeats. Due by stays fixed and ends the series once passed.",
                style = MaterialTheme.typography.bodySmall
            )
        },
        confirmButton = {
            AlertDialogDefaults.ConfirmButton(onClick = { showRecurrenceInfoDialog = false })
        }
    )
}

@Composable
internal fun WatchSchedulingWarningCard(
    title: String,
    message: String,
    modifier: Modifier = Modifier
) {
    Card(
        onClick = {},
        border = BorderStroke(1.dp, WatchUrgentSoonColor.copy(alpha = 0.72f)),
        colors = CardDefaults.cardColors(
            containerColor = WatchUrgentSoonColor.copy(alpha = 0.14f)
        ),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                imageVector = WatchSyncAndEditorIcons.WarningAmber,
                contentDescription = null,
                tint = WatchUrgentSoonColor,
                modifier = Modifier.size(18.dp)
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = WatchUrgentSoonColor
                )
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
fun WatchProjectPickerSubScreen(
    projects: List<SharedProject>,
    selectedProjectId: String,
    onSelect: (String) -> Unit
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
            item(key = "pp_header") {
                Text(
                    text = "Workspace",
                    style = watchHeroSerifStyle(),
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp)
                )
            }

            item(key = "pp_inbox") {
                val selected = selectedProjectId.isBlank()
                val itemModifier = Modifier
                    .transformedHeight(this, transformationSpec)
                    .fillMaxWidth()
                    .testTag("watch_project_pick_inbox")
                val transform = rememberSurfaceTransformation(transformationSpec)
                if (selected) {
                    Button(
                        onClick = {
                            haptics.select()
                            onSelect(SharedRecurrenceEngine.INBOX_PROJECT_ID)
                        },
                        transformation = transform,
                        modifier = itemModifier,
                        icon = {
                            WatchProjectBadge(
                                color = WatchProjectColor.SKY,
                                vector = WatchSyncAndEditorIcons.Inbox,
                                size = 24.dp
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
                            onSelect(SharedRecurrenceEngine.INBOX_PROJECT_ID)
                        },
                        transformation = transform,
                        modifier = itemModifier,
                        icon = {
                            WatchProjectBadge(
                                color = WatchProjectColor.SKY,
                                vector = WatchSyncAndEditorIcons.Inbox,
                                size = 24.dp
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

            items(projects, key = { it.id }) { proj ->
                val accent = WatchProjectColor.safeValueOf(proj.colorKey)
                val icon = WatchProjectIcon.safeValueOf(proj.iconKey)
                val selected = proj.id == selectedProjectId
                val itemModifier = Modifier
                    .transformedHeight(this, transformationSpec)
                    .fillMaxWidth()
                    .testTag("watch_project_pick_${proj.id}")
                val transform = rememberSurfaceTransformation(transformationSpec)
                if (selected) {
                    Button(
                        onClick = {
                            haptics.select()
                            onSelect(proj.id)
                        },
                        transformation = transform,
                        modifier = itemModifier,
                        icon = { WatchProjectBadge(color = accent, icon = icon, size = 24.dp) },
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
                            onSelect(proj.id)
                        },
                        transformation = transform,
                        modifier = itemModifier,
                        icon = { WatchProjectBadge(color = accent, icon = icon, size = 24.dp) },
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
        }
    }
}

@Composable
internal fun WatchRecurrenceSubScreen(
    initialType: String,
    initialDaysMask: Long,
    initialIntervalDays: Long,
    initialMaxCount: Long = 0L,
    initialEndAfterDays: Long = 0L,
    initialEndAnchorMillis: Long = 0L,
    scheduledStartMillis: Long = 0L,
    onConfirm: (
        type: String,
        daysMask: Long,
        intervalDays: Long,
        maxCount: Long,
        endAfterDays: Long,
        endAnchorMillis: Long
    ) -> Unit
) {
    val haptics = rememberWatchHaptics()
    val listState = rememberTransformingLazyColumnState()
    val transformationSpec = rememberTransformationSpec()
    val rotaryFocusRequester = rememberRotaryFocusRequester()

    var draftType by remember { mutableStateOf(SharedRecurrenceEngine.sanitizeType(initialType)) }
    var draftMask by remember { mutableLongStateOf(SharedRecurrenceEngine.sanitizeMask(initialDaysMask)) }
    var draftInterval by remember { mutableLongStateOf(SharedRecurrenceEngine.sanitizeInterval(initialIntervalDays)) }
    var draftMaxCount by remember { mutableLongStateOf(SharedRecurrenceEngine.sanitizeMaxCount(initialMaxCount)) }
    var draftEndDays by remember { mutableLongStateOf(SharedRecurrenceEngine.sanitizeEndAfterDays(initialEndAfterDays)) }
    var draftEndAnchor by remember { mutableLongStateOf(initialEndAnchorMillis) }
    var activeSubStepper by remember { mutableStateOf<PomodoroTunerField?>(null) }

    if (activeSubStepper != null) {
        BackHandler { activeSubStepper = null }
        PomodoroStepperSubScreen(
            field = activeSubStepper!!,
            workPeriods = 1,
            workMinutes = 25,
            breakCount = 0,
            breakMinutes = 5,
            intervalDays = draftInterval.toInt(),
            maxCount = draftMaxCount.toInt().coerceAtLeast(1),
            endAfterDays = draftEndDays.toInt().coerceAtLeast(1),
            onChange = { next ->
                haptics.select()
                when (activeSubStepper!!) {
                    PomodoroTunerField.INTERVAL_DAYS -> {
                        draftInterval = next.toLong().coerceIn(1L, 365L)
                        draftType = SharedRecurrenceEngine.RECURRENCE_INTERVAL_DAYS
                        draftMask = 0L
                    }
                    PomodoroTunerField.MAX_COMPLETIONS -> {
                        draftMaxCount = next.toLong().coerceIn(1L, 365L)
                        draftEndDays = 0L
                        draftEndAnchor = 0L
                    }
                    PomodoroTunerField.END_AFTER_DAYS -> {
                        draftEndDays = next.toLong().coerceIn(1L, 3650L)
                        draftMaxCount = 0L
                        if (draftEndAnchor <= 0L) {
                            draftEndAnchor = SharedRecurrenceEngine.resolveEndAnchorMillis(
                                explicitAnchorMillis = 0L,
                                scheduledStartMillis = scheduledStartMillis,
                                nowMillis = System.currentTimeMillis()
                            )
                        }
                    }
                    else -> Unit
                }
            },
            onDone = {
                haptics.confirm()
                activeSubStepper = null
            }
        )
        return
    }

    val toggleDay: (Int) -> Unit = { dayIdx ->
        haptics.select()
        val baseMask = if (draftType == SharedRecurrenceEngine.RECURRENCE_WEEKLY_DAYS) draftMask else 0L
        val nextMask = SharedRecurrenceEngine.toggleDayBit(baseMask, dayIdx)
        if (nextMask == 0L) {
            draftType = SharedRecurrenceEngine.RECURRENCE_NONE
            draftMask = 0L
        } else {
            draftType = SharedRecurrenceEngine.RECURRENCE_WEEKLY_DAYS
            draftMask = nextMask
        }
    }

    ScreenScaffold(scrollState = listState) { contentPadding ->
        TransformingLazyColumn(
            state = listState,
            contentPadding = WatchListDefaults.edgeAwareContentPadding(contentPadding),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .fillMaxSize()
                .clipToBounds()
                .rotaryScrollableList(listState, rotaryFocusRequester)
        ) {
            item(key = "rec_confirm") {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Button(
                        onClick = {
                            haptics.confirm()
                            val isRecurring = SharedRecurrenceEngine.isRecurring(draftType, draftMask, draftInterval)
                            val finalMax = if (isRecurring) draftMaxCount else 0L
                            val finalDays = if (isRecurring) draftEndDays else 0L
                            val finalAnchor = if (isRecurring && finalDays > 0L) {
                                SharedRecurrenceEngine.resolveEndAnchorMillis(
                                    explicitAnchorMillis = draftEndAnchor,
                                    scheduledStartMillis = scheduledStartMillis,
                                    nowMillis = System.currentTimeMillis()
                                )
                            } else 0L
                            onConfirm(draftType, draftMask, draftInterval, finalMax, finalDays, finalAnchor)
                        },
                        contentPadding = PaddingValues(0.dp),
                        modifier = Modifier
                            .width(72.dp)
                            .height(36.dp)
                            .testTag("watch_recurrence_confirm_button")
                    ) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = "Apply repeat schedule",
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            item(key = "rec_mode_row") {
                val isOneTime = draftType == SharedRecurrenceEngine.RECURRENCE_NONE
                val isInterval = draftType == SharedRecurrenceEngine.RECURRENCE_INTERVAL_DAYS
                val intervalPillLabel = when {
                    !isInterval -> "Every N days"
                    draftInterval == 1L -> "Every 1 day"
                    else -> "Every $draftInterval days"
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = {
                            haptics.select()
                            draftType = SharedRecurrenceEngine.RECURRENCE_NONE
                            draftMask = 0L
                        },
                        shape = CircleShape,
                        colors = if (isOneTime) ButtonDefaults.buttonColors() else ButtonDefaults.filledTonalButtonColors(),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp)
                            .testTag("watch_recurrence_one_time")
                    ) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text(
                                text = "One time",
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Button(
                        onClick = {
                            haptics.select()
                            if (isInterval) {
                                activeSubStepper = PomodoroTunerField.INTERVAL_DAYS
                            } else {
                                draftType = SharedRecurrenceEngine.RECURRENCE_INTERVAL_DAYS
                                draftMask = 0L
                            }
                        },
                        shape = CircleShape,
                        colors = if (isInterval) ButtonDefaults.buttonColors() else ButtonDefaults.filledTonalButtonColors(),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp)
                            .testTag("watch_recurrence_interval_toggle")
                    ) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text(
                                text = intervalPillLabel,
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            if (draftType == SharedRecurrenceEngine.RECURRENCE_INTERVAL_DAYS) {
                item(key = "rec_interval_edit") {
                    FilledTonalButton(
                        onClick = {
                            haptics.select()
                            activeSubStepper = PomodoroTunerField.INTERVAL_DAYS
                        },
                        transformation = rememberSurfaceTransformation(transformationSpec),
                        modifier = Modifier
                            .transformedHeight(this, transformationSpec)
                            .fillMaxWidth()
                            .testTag("watch_recurrence_interval_edit"),
                        icon = { Icon(WatchSyncAndEditorIcons.Repeat, contentDescription = null) },
                        label = {
                            Text(
                                text = if (draftInterval == 1L) "Every 1 day (Daily)" else "Every $draftInterval days",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        secondaryLabel = { Text("Tap to change interval") }
                    )
                }
            }

            item(key = "rec_days_row_1") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    for (dayIdx in 0..3) {
                        val selected = draftType == SharedRecurrenceEngine.RECURRENCE_WEEKLY_DAYS &&
                            SharedRecurrenceEngine.isDaySelected(draftMask, dayIdx)
                        RecurrenceDayCircleButton(
                            label = SharedRecurrenceEngine.dayLabelsShort[dayIdx],
                            selected = selected,
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                                .testTag("watch_recurrence_day_$dayIdx"),
                            onClick = { toggleDay(dayIdx) }
                        )
                    }
                }
            }

            item(key = "rec_days_row_2") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    for (dayIdx in 4..6) {
                        val selected = draftType == SharedRecurrenceEngine.RECURRENCE_WEEKLY_DAYS &&
                            SharedRecurrenceEngine.isDaySelected(draftMask, dayIdx)
                        RecurrenceDayCircleButton(
                            label = SharedRecurrenceEngine.dayLabelsShort[dayIdx],
                            selected = selected,
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                                .testTag("watch_recurrence_day_$dayIdx"),
                            onClick = { toggleDay(dayIdx) }
                        )
                    }
                }
            }

            if (SharedRecurrenceEngine.isRecurring(draftType, draftMask, draftInterval)) {
                item(key = "rec_end_label") {
                    Text(
                        text = "END RECURRENCE",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 8.dp)
                    )
                }

                item(key = "rec_end_modes") {
                    WatchEndRecurrenceModeRow(
                        maxCount = draftMaxCount,
                        endAfterDays = draftEndDays,
                        onSelectNever = {
                            haptics.select()
                            draftMaxCount = 0L
                            draftEndDays = 0L
                            draftEndAnchor = 0L
                        },
                        onSelectRepeats = {
                            haptics.select()
                            if (draftMaxCount <= 0L) draftMaxCount = 5L
                            draftEndDays = 0L
                            draftEndAnchor = 0L
                            activeSubStepper = PomodoroTunerField.MAX_COMPLETIONS
                        },
                        onSelectDays = {
                            haptics.select()
                            draftMaxCount = 0L
                            if (draftEndDays <= 0L) draftEndDays = 10L
                            if (draftEndAnchor <= 0L) {
                                draftEndAnchor = SharedRecurrenceEngine.resolveEndAnchorMillis(
                                    explicitAnchorMillis = 0L,
                                    scheduledStartMillis = scheduledStartMillis,
                                    nowMillis = System.currentTimeMillis()
                                )
                            }
                            activeSubStepper = PomodoroTunerField.END_AFTER_DAYS
                        }
                    )
                }

                if (draftMaxCount > 0L) {
                    item(key = "rec_end_count_btn") {
                        FilledTonalButton(
                            onClick = {
                                haptics.select()
                                activeSubStepper = PomodoroTunerField.MAX_COMPLETIONS
                            },
                            transformation = rememberSurfaceTransformation(transformationSpec),
                            modifier = Modifier
                                .transformedHeight(this, transformationSpec)
                                .fillMaxWidth(),
                            label = { Text("After $draftMaxCount repeats") },
                            secondaryLabel = { Text("Tap to tune") }
                        )
                    }
                } else if (draftEndDays > 0L) {
                    item(key = "rec_end_days_btn") {
                        FilledTonalButton(
                            onClick = {
                                haptics.select()
                                activeSubStepper = PomodoroTunerField.END_AFTER_DAYS
                            },
                            transformation = rememberSurfaceTransformation(transformationSpec),
                            modifier = Modifier
                                .transformedHeight(this, transformationSpec)
                                .fillMaxWidth(),
                            label = { Text("After $draftEndDays days") },
                            secondaryLabel = { Text("Tap to tune") }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WatchEndRecurrenceModeRow(
    maxCount: Long,
    endAfterDays: Long,
    onSelectNever: () -> Unit,
    onSelectRepeats: () -> Unit,
    onSelectDays: () -> Unit
) {
    val isNever = maxCount <= 0L && endAfterDays <= 0L
    val isRepeats = maxCount > 0L
    val isDays = endAfterDays > 0L
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val pills = listOf(
            Triple("Never", isNever, onSelectNever) to "watch_end_mode_never",
            Triple(if (isRepeats) "${maxCount}×" else "Repeats", isRepeats, onSelectRepeats) to "watch_end_mode_count",
            Triple(if (isDays) "${endAfterDays}d" else "Days", isDays, onSelectDays) to "watch_end_mode_days"
        )
        pills.forEach { (itemTriple, tag) ->
            val (label, selected, onClick) = itemTriple
            Button(
                onClick = onClick,
                shape = CircleShape,
                colors = if (selected) ButtonDefaults.buttonColors() else ButtonDefaults.filledTonalButtonColors(),
                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(42.dp)
                    .testTag(tag)
            ) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = label,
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

@Composable
private fun RecurrenceDayCircleButton(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        shape = CircleShape,
        colors = if (selected) ButtonDefaults.buttonColors() else ButtonDefaults.filledTonalButtonColors(),
        contentPadding = PaddingValues(0.dp),
        modifier = modifier
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
private fun PomodoroStepperSubScreen(
    field: PomodoroTunerField,
    workPeriods: Int,
    workMinutes: Int,
    breakCount: Int,
    breakMinutes: Int,
    intervalDays: Int = 1,
    maxCount: Int = 5,
    endAfterDays: Int = 10,
    onChange: (Int) -> Unit,
    onDone: () -> Unit
) {
    val reportStepperVisible = LocalWatchStepperVisibilityReporter.current
    DisposableEffect(Unit) {
        reportStepperVisible(true)
        onDispose {
            reportStepperVisible(false)
        }
    }

    val (currentVal, progression) = when (field) {
        PomodoroTunerField.WORK_PERIODS -> workPeriods to (1..12)
        PomodoroTunerField.WORK_MINUTES -> workMinutes to (5..120 step 5)
        PomodoroTunerField.BREAK_COUNT -> breakCount to (0..workPeriods.coerceAtLeast(1))
        PomodoroTunerField.BREAK_MINUTES -> breakMinutes to (1..60)
        PomodoroTunerField.INTERVAL_DAYS -> intervalDays to (1..365)
        PomodoroTunerField.MAX_COMPLETIONS -> maxCount to (1..365)
        PomodoroTunerField.END_AFTER_DAYS -> endAfterDays to (1..3650)
    }
    val progressionValues = remember(progression) { progression.toList() }
    val rotaryFocusRequester = rememberRotaryFocusRequester()
    var rotaryAccumulator by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(field) {
        delay(50L)
        runCatching { rotaryFocusRequester.requestFocus() }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            // Intercept rotary events ABOVE focusable() in the modifier chain so crown ticks
            // bubble properly regardless of active child focus inside Stepper.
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
                        val idx = progressionValues.indexOf(currentVal).let { if (it < 0) 0 else it }
                        val nextIdx = (idx + steps).coerceIn(0, progressionValues.lastIndex)
                        val nextVal = progressionValues[nextIdx]
                        if (nextVal != currentVal) {
                            onChange(nextVal)
                        }
                    }
                }
                true
            }
            .requestFocusOnHierarchyActive()
            .focusRequester(rotaryFocusRequester)
            .focusable()
    ) {
        Stepper(
            value = currentVal,
            onValueChange = onChange,
            valueProgression = progression,
            decreaseIcon = {
                Icon(
                    imageVector = WatchTimerAndNotificationIcons.Remove,
                    contentDescription = "Decrease",
                    modifier = Modifier.size(StepperDefaults.IconSize)
                )
            },
            increaseIcon = {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = "Increase",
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
                    text = field.title,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "$currentVal ${field.unit}",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    textAlign = TextAlign.Center,
                    maxLines = 1
                )
                WatchStepperDonePill(
                    onClick = onDone,
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.testTag("watch_stepper_done_button")
                )
            }
        }

        StepperLevelIndicator(
            value = { currentVal },
            valueProgression = progression,
            modifier = Modifier.align(Alignment.CenterStart)
        )
    }
}

@Composable
private fun WatchCardFinishPickerSubScreen(
    selectedFinishName: String,
    onSelect: (String) -> Unit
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
                .testTag("watch_card_finish_picker")
        ) {
            item(key = "cf_header") {
                Text(
                    text = "Card Finish",
                    style = watchHeroSerifStyle(),
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
            item(key = "cf_auto") {
                val isSelected = selectedFinishName.isBlank()
                FilledTonalButton(
                    onClick = {
                        haptics.select()
                        onSelect("")
                    },
                    colors = if (isSelected) {
                        ButtonDefaults.filledTonalButtonColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    } else {
                        ButtonDefaults.filledTonalButtonColors()
                    },
                    transformation = rememberSurfaceTransformation(transformationSpec),
                    modifier = Modifier
                        .transformedHeight(this, transformationSpec)
                        .fillMaxWidth()
                        .testTag("watch_card_finish_AUTO"),
                    icon = {
                        if (isSelected) {
                            Icon(Icons.Rounded.Check, contentDescription = "Selected")
                        } else {
                            Icon(WatchSyncAndEditorIcons.AutoAwesome, contentDescription = null)
                        }
                    },
                    label = { Text("Auto", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    secondaryLabel = { Text("Uses wallet deck order", maxLines = 1) }
                )
            }
            SharedCardMaterial.entries.forEachIndexed { idx, material ->
                val swatchStyle = com.example.wear.ui.components.WatchWalletCardStyles[
                    idx % com.example.wear.ui.components.WatchWalletCardStyles.size
                ]
                item(key = "cf_${material.name}") {
                    val isSelected = selectedFinishName == material.name
                    FilledTonalButton(
                        onClick = {
                            haptics.select()
                            onSelect(material.name)
                        },
                        colors = if (isSelected) {
                            ButtonDefaults.filledTonalButtonColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        } else {
                            ButtonDefaults.filledTonalButtonColors()
                        },
                        transformation = rememberSurfaceTransformation(transformationSpec),
                        modifier = Modifier
                            .transformedHeight(this, transformationSpec)
                            .fillMaxWidth()
                            .testTag("watch_card_finish_${material.name}"),
                        icon = {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(24.dp)
                                    .clip(CircleShape)
                                    .background(swatchStyle.background)
                                    .border(
                                        width = if (isSelected) 2.dp else 1.dp,
                                        color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else swatchStyle.ink.copy(alpha = 0.35f),
                                        shape = CircleShape
                                    )
                            ) {
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = "Selected",
                                        tint = swatchStyle.ink,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        },
                        label = {
                            Text(
                                text = material.label,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    )
                }
            }
        }
    }
}


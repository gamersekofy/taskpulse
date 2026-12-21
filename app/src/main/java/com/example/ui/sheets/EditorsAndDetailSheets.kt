package com.example.ui.sheets

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.AddToHomeScreen
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.Nfc
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroup
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.InputChip
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.TonalToggleButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.example.data.PomodoroPhase
import com.example.data.PomodoroSlot
import com.example.data.PomodoroSlotState
import com.example.data.Project
import com.example.data.ProjectColor
import com.example.data.ProjectIcon
import com.example.data.WorkItem
import com.example.data.WorkPriority
import com.example.data.WorkStatus
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import com.example.data.toShared
import com.example.shared.SchedulingValidators
import com.example.shared.SharedRecurrenceEngine
import com.example.shared.SharedTimeFormatting
import com.example.ui.TimeFormatting
import com.example.ui.components.DeadlineBadge
import com.example.ui.components.PausedSessionContinueBar
import com.example.ui.components.InboxAccentBadge
import com.example.ui.components.MetaPill
import com.example.ui.components.PomodoroTimelineStrip
import com.example.ui.components.ProjectAccentBadge
import com.example.ui.components.PulseModalBottomSheet
import com.example.ui.components.bouncyPressScale
import com.example.ui.components.rememberExpressiveHaptics
import com.example.ui.components.trackSheetTextFocus
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.CountdownCondensedLargeStyle
import com.example.ui.theme.DarkAmberContainer
import com.example.ui.theme.DarkMintTertiary
import com.example.ui.theme.DarkOnAmberContainer
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.MintTertiary
import com.example.ui.theme.OnAmberContainer
import java.util.Calendar
import kotlin.math.roundToInt

data class WorkItemDraft(
    val projectId: String? = null,
    val suggestedProjectName: String? = null,
    val title: String = "",
    val notes: String = "",
    val priority: WorkPriority = WorkPriority.MEDIUM,
    val scheduledStartMillis: Long = 0L,
    val scheduleHasTime: Boolean = true,
    val deadlineMillis: Long = 0L,
    val deadlineHasTime: Boolean = false,
    val workMinutes: Int = 25,
    val workPeriods: Int = 2,
    val breakCount: Int = 1,
    val breakMinutes: Int = 5,
    val recurrenceType: String = SharedRecurrenceEngine.RECURRENCE_NONE,
    val recurrenceDaysMask: Long = 0L,
    val recurrenceIntervalDays: Long = 1L,
    val recurrenceMaxCount: Long = 0L,
    val recurrenceEndAfterDays: Long = 0L,
    val recurrenceEndAnchorMillis: Long = 0L
)

private enum class EndRecurrenceMode(val label: String) {
    NEVER("Never"),
    AFTER_COMPLETIONS("Repeats"),
    AFTER_DAYS("Days")
}

private enum class ProjectDeadlinePreset(val label: String) {
    NONE("None"),
    THREE_DAYS("In 3d"),
    NEXT_WEEK("Next Wk"),
    CUSTOM("Custom")
}

private enum class SchedulePreset(val label: String) {
    UNSCHEDULED("Unscheduled"),
    TODAY_ANYTIME("Today"),
    TOMORROW_ANYTIME("Tmrw"),
    RIGHT_NOW("Now"),
    IN_1_HOUR("In 1h"),
    CUSTOM("Custom")
}

private enum class TaskDeadlinePreset(val label: String) {
    NONE("None"),
    TODAY_END("Today"),
    TOMORROW_END("Tmrw"),
    CUSTOM("Custom")
}

@Composable
private fun rememberSheetUpwardOverscrollClamp(scrollState: ScrollState): NestedScrollConnection {
    return remember(scrollState) {
        object : NestedScrollConnection {
            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset {
                // Absorb unused upward drag once scrolled to bottom (or when content fits without scrolling)
                // so Material 3 ModalBottomSheet never stretches/spasms past its Expanded anchor.
                return if (available.y < 0f && !scrollState.canScrollForward) {
                    Offset(0f, available.y)
                } else {
                    Offset.Zero
                }
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                return if (available.y < 0f && !scrollState.canScrollForward) {
                    Velocity(0f, available.y)
                } else {
                    Velocity.Zero
                }
            }
        }
    }
}

@OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
    ExperimentalLayoutApi::class
)
@Composable
fun ProjectEditorSheet(
    existingProject: Project?,
    onDismiss: () -> Unit,
    onSave: (
        name: String,
        description: String,
        color: ProjectColor,
        icon: ProjectIcon,
        deadlineMillis: Long,
        autoDeleteOnComplete: Boolean,
        protectedProject: Boolean
    ) -> Unit
) {
    val haptics = rememberExpressiveHaptics()
    val focusManager = LocalFocusManager.current
    val isImeVisible = WindowInsets.isImeVisible
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scrollState = rememberScrollState()
    val upwardOverscrollClamp = rememberSheetUpwardOverscrollClamp(scrollState)

    val projectKey = existingProject?.id ?: "new"
    var name by rememberSaveable(projectKey) { mutableStateOf(existingProject?.name.orEmpty()) }
    var description by rememberSaveable(projectKey) { mutableStateOf(existingProject?.description.orEmpty()) }
    var selectedColorName by rememberSaveable(projectKey) { mutableStateOf((existingProject?.accent ?: ProjectColor.CORAL).name) }
    var selectedIconName by rememberSaveable(projectKey) { mutableStateOf((existingProject?.icon ?: ProjectIcon.ROCKET).name) }
    val selectedColor = ProjectColor.safeValueOf(selectedColorName)
    val selectedIcon = ProjectIcon.safeValueOf(selectedIconName)
    var deadlineMillis by rememberSaveable(projectKey) { mutableLongStateOf(existingProject?.deadlineMillis ?: 0L) }
    var deadlineHasTime by rememberSaveable(projectKey) {
        mutableStateOf(
            existingProject != null &&
                existingProject.deadlineMillis > 0L &&
                !SharedTimeFormatting.isEndOfDayAnchor(existingProject.deadlineMillis)
        )
    }
    var deadlinePresetName by rememberSaveable(projectKey) {
        mutableStateOf(
            if ((existingProject?.deadlineMillis ?: 0L) <= 0L) ProjectDeadlinePreset.NONE.name
            else ProjectDeadlinePreset.CUSTOM.name
        )
    }
    val deadlinePreset = ProjectDeadlinePreset.entries.firstOrNull { it.name == deadlinePresetName } ?: ProjectDeadlinePreset.NONE
    var autoDeleteOnComplete by rememberSaveable(projectKey) {
        mutableStateOf(existingProject?.autoDeleteOnComplete ?: false)
    }
    var protectedProject by rememberSaveable(projectKey) {
        mutableStateOf(existingProject?.protectedProject ?: false)
    }
    var showDateTimePicker by rememberSaveable { mutableStateOf(false) }

    PulseModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .nestedScroll(upwardOverscrollClamp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(state = scrollState, overscrollEffect = null)
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 24.dp)
                    .imePadding()
                    .navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = if (existingProject == null) "Create Project" else "Edit Project",
                    style = MaterialTheme.typography.headlineMedium
                )

            OutlinedTextField(
                value = name,
                onValueChange = { raw ->
                    val sanitized = raw.replace("\n", "")
                    if (sanitized.length <= 60) name = sanitized
                },
                label = { Text("Project name") },
                placeholder = { Text("e.g. Mobile App Launch") },
                supportingText = {
                    Text(
                        text = "${name.length} / 60",
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("project_name_counter"),
                        textAlign = TextAlign.End
                    )
                },
                minLines = 1,
                maxLines = 2,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .trackSheetTextFocus()
                    .testTag("project_name_input")
            )

            OutlinedTextField(
                value = description,
                onValueChange = { if (it.length <= 300) description = it },
                label = { Text("Goal or notes (optional)") },
                supportingText = {
                    Text(
                        text = "${description.length} / 300",
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.End
                    )
                },
                minLines = 2,
                maxLines = 5,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .trackSheetTextFocus()
            )

            Text("Color", style = MaterialTheme.typography.titleSmall)
            val darkTheme = LocalIsDarkTheme.current
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ProjectColor.entries.forEach { colorOption ->
                    val selected = colorOption == selectedColor
                    val swatchColor = colorOption.vibrantColor(darkTheme)
                    val swatchCheckTint = colorOption.onVibrantColor(darkTheme)
                    val interaction = remember(colorOption) { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .requiredSize(44.dp)
                            .bouncyPressScale(interaction, pressedScale = 0.88f)
                            .clip(CircleShape)
                            .background(swatchColor)
                            .then(
                                if (selected) {
                                    Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                } else {
                                    Modifier
                                }
                            )
                            .clickable(interactionSource = interaction, indication = null) {
                                haptics.select()
                                selectedColorName = colorOption.name
                            }
                            .testTag("color_swatch_${colorOption.name}"),
                        contentAlignment = Alignment.Center
                    ) {
                        if (selected) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = "Selected ${colorOption.label}",
                                tint = swatchCheckTint,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            Text("Badge Icon", style = MaterialTheme.typography.titleSmall)
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("project_badge_icon_flow")
            ) {
                val itemsPerRow = when {
                    maxWidth >= 460.dp -> 4
                    maxWidth >= 285.dp -> 3
                    else -> 2
                }
                val iconRows = remember(itemsPerRow) {
                    ProjectIcon.entries.chunked(itemsPerRow)
                }
                val labelStyle = if (maxWidth < 340.dp) {
                    MaterialTheme.typography.labelMedium
                } else {
                    MaterialTheme.typography.labelLarge
                }

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    iconRows.forEach { rowIcons ->
                        if (rowIcons.size == 1) {
                            val iconOption = rowIcons.first()
                            val selected = iconOption == selectedIcon
                            val interaction = remember(iconOption) { MutableInteractionSource() }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)
                            ) {
                                TonalToggleButton(
                                    checked = selected,
                                    onCheckedChange = {
                                        haptics.select()
                                        selectedIconName = iconOption.name
                                    },
                                    shapes = ToggleButtonDefaults.shapes(),
                                    interactionSource = interaction,
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .bouncyPressScale(interaction)
                                        .testTag("project_icon_${iconOption.name}")
                                ) {
                                    Icon(
                                        imageVector = iconOption.vector,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(5.dp))
                                    Text(
                                        text = iconOption.label,
                                        maxLines = 1,
                                        softWrap = false,
                                        style = labelStyle
                                    )
                                }
                                if (itemsPerRow > 1) {
                                    Spacer(Modifier.weight((itemsPerRow - 1).toFloat()))
                                }
                            }
                        } else {
                            ButtonGroup(
                                horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                rowIcons.forEachIndexed { idx, iconOption ->
                                    val selected = iconOption == selectedIcon
                                    val interaction = remember(iconOption) { MutableInteractionSource() }
                                    val shapes = when (idx) {
                                        0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                                        rowIcons.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                                        else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                                    }
                                    TonalToggleButton(
                                        checked = selected,
                                        onCheckedChange = {
                                            haptics.select()
                                            selectedIconName = iconOption.name
                                        },
                                        shapes = shapes,
                                        interactionSource = interaction,
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .animateWidth(interaction)
                                            .bouncyPressScale(interaction)
                                            .testTag("project_icon_${iconOption.name}")
                                    ) {
                                        Icon(
                                            imageVector = iconOption.vector,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(Modifier.width(5.dp))
                                        Text(
                                            text = iconOption.label,
                                            maxLines = 1,
                                            softWrap = false,
                                            style = labelStyle
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            val is24Hour = TimeFormatting.is24Hour(LocalContext.current)
            Text("Due by", style = MaterialTheme.typography.titleSmall)
            if (deadlineMillis > 0L) {
                Text(
                    text = TimeFormatting.formatDateTime(
                        deadlineMillis,
                        hasTime = deadlineHasTime,
                        is24Hour = is24Hour
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            ButtonGroup(
                horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
                modifier = Modifier.fillMaxWidth()
            ) {
                ProjectDeadlinePreset.entries.forEachIndexed { idx, preset ->
                    val interaction = remember(preset) { MutableInteractionSource() }
                    val shapes = when (idx) {
                        0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                        ProjectDeadlinePreset.entries.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                        else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                    }
                    TonalToggleButton(
                        checked = deadlinePreset == preset,
                        onCheckedChange = {
                            haptics.select()
                            when (preset) {
                                ProjectDeadlinePreset.NONE -> {
                                    deadlinePresetName = preset.name
                                    deadlineMillis = 0L
                                    deadlineHasTime = false
                                }
                                ProjectDeadlinePreset.THREE_DAYS -> {
                                    deadlinePresetName = preset.name
                                    deadlineMillis = endOfDayPlusDays(3)
                                    deadlineHasTime = false
                                }
                                ProjectDeadlinePreset.NEXT_WEEK -> {
                                    deadlinePresetName = preset.name
                                    deadlineMillis = endOfDayPlusDays(7)
                                    deadlineHasTime = false
                                }
                                ProjectDeadlinePreset.CUSTOM -> {
                                    showDateTimePicker = true
                                }
                            }
                        },
                        shapes = shapes,
                        interactionSource = interaction,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .animateWidth(interaction)
                    ) {
                        Text(
                            text = preset.label,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .clickable {
                                val next = !autoDeleteOnComplete
                                haptics.toggle(next)
                                autoDeleteOnComplete = next
                            }
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteSweep,
                            contentDescription = null,
                            tint = if (autoDeleteOnComplete) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Delete tasks when completed",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = "Clears after undo toast, no history",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = autoDeleteOnComplete,
                            onCheckedChange = { next ->
                                haptics.toggle(next)
                                autoDeleteOnComplete = next
                            },
                            modifier = Modifier.testTag("project_auto_delete_switch")
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .clickable {
                                val next = !protectedProject
                                haptics.toggle(next)
                                protectedProject = next
                            }
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = if (protectedProject) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Protect with device lock",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = "Shows alias outside this project",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = protectedProject,
                            onCheckedChange = { next ->
                                haptics.toggle(next)
                                protectedProject = next
                            },
                            modifier = Modifier.testTag("project_protected_switch")
                        )
                    }
                }
            }

            val saveInteraction = remember { MutableInteractionSource() }
            Button(
                onClick = {
                    if (name.isNotBlank()) {
                        focusManager.clearFocus()
                        haptics.confirm()
                        onSave(
                            name.trim(),
                            description.trim(),
                            selectedColor,
                            selectedIcon,
                            deadlineMillis,
                            autoDeleteOnComplete,
                            protectedProject
                        )
                    }
                },
                enabled = name.isNotBlank(),
                shapes = ButtonDefaults.shapes(),
                interactionSource = saveInteraction,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .bouncyPressScale(saveInteraction)
                    .testTag("save_project_button")
            ) {
                Text(
                    text = if (existingProject == null) "Launch Project" else "Save Changes",
                    style = MaterialTheme.typography.titleMedium
                )
            }
        }
        }
    }

    if (showDateTimePicker) {
        DateTimePickerModal(
            initialMillis = if (deadlineMillis > 0L) deadlineMillis else endOfDayPlusDays(2),
            allowDateOnly = true,
            onDismiss = { showDateTimePicker = false },
            onConfirm = { picked, pickedHasTime ->
                haptics.confirm()
                deadlineMillis = picked
                deadlineHasTime = pickedHasTime
                deadlinePresetName = ProjectDeadlinePreset.CUSTOM.name
                showDateTimePicker = false
            }
        )
    }
}

@OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
    ExperimentalLayoutApi::class
)
@Composable
fun WorkItemEditorSheet(
    projects: List<Project>,
    allWorkItems: List<WorkItem> = emptyList(),
    defaultProjectId: String?,
    existingItem: WorkItem?,
    initialDraft: WorkItemDraft? = null,
    defaultWorkMinutes: Int = 25,
    defaultBreakMinutes: Int = 5,
    defaultWorkPeriods: Int = 2,
    onDismiss: () -> Unit,
    onSave: (
        projectId: String,
        title: String,
        notes: String,
        priority: WorkPriority,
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
    onEnableDndDuringFocusCommit: (Boolean) -> Unit = {},
    onCardFinishOverrideCommit: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    val is24Hour = TimeFormatting.is24Hour(context)
    val haptics = rememberExpressiveHaptics()
    val focusManager = LocalFocusManager.current
    val isImeVisible = WindowInsets.isImeVisible
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val itemKey = existingItem?.id ?: initialDraft?.title?.takeIf { it.isNotBlank() }?.let { "draft_$it" } ?: "new_${defaultProjectId.orEmpty()}"
    var selectedProjectId by rememberSaveable(itemKey) {
        mutableStateOf(
            when {
                existingItem != null -> existingItem.projectId.takeIf { id ->
                    id == SharedRecurrenceEngine.INBOX_PROJECT_ID || projects.any { it.id == id }
                } ?: SharedRecurrenceEngine.INBOX_PROJECT_ID
                initialDraft?.projectId != null -> initialDraft.projectId.takeIf { id ->
                    id == SharedRecurrenceEngine.INBOX_PROJECT_ID || projects.any { it.id == id }
                } ?: SharedRecurrenceEngine.INBOX_PROJECT_ID
                defaultProjectId != null -> defaultProjectId.takeIf { id ->
                    id == SharedRecurrenceEngine.INBOX_PROJECT_ID || projects.any { it.id == id }
                } ?: SharedRecurrenceEngine.INBOX_PROJECT_ID
                else -> SharedRecurrenceEngine.INBOX_PROJECT_ID
            }
        )
    }
    var title by rememberSaveable(itemKey) {
        mutableStateOf(existingItem?.title ?: initialDraft?.title.orEmpty())
    }
    var notes by rememberSaveable(itemKey) {
        mutableStateOf(existingItem?.notes ?: initialDraft?.notes.orEmpty())
    }
    var priorityName by rememberSaveable(itemKey) {
        mutableStateOf((existingItem?.priorityEnum ?: initialDraft?.priority ?: WorkPriority.MEDIUM).name)
    }
    val priority = WorkPriority.safeValueOf(priorityName)
    var enableDndDuringFocus by rememberSaveable(itemKey) {
        mutableStateOf(existingItem?.enableDndDuringFocus ?: false)
    }
    var cardFinishOverride by rememberSaveable(itemKey) {
        mutableStateOf(existingItem?.cardFinishOverride.orEmpty())
    }
    var hasDndPolicyAccess by remember {
        mutableStateOf(com.example.liveupdates.FocusDndController.hasNotificationPolicyAccess(context))
    }
    DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                hasDndPolicyAccess = com.example.liveupdates.FocusDndController.hasNotificationPolicyAccess(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    var deadlineMillis by rememberSaveable(itemKey) {
        mutableLongStateOf(
            existingItem?.deadlineMillis
                ?: initialDraft?.deadlineMillis
                ?: 0L
        )
    }
    var deadlineHasTime by rememberSaveable(itemKey) {
        mutableStateOf(
            existingItem?.deadlineHasTime
                ?: initialDraft?.deadlineHasTime
                ?: false
        )
    }
    var deadlinePreset by remember(existingItem, initialDraft) {
        mutableStateOf(
            when {
                existingItem != null -> {
                    if (existingItem.deadlineMillis <= 0L) TaskDeadlinePreset.NONE else TaskDeadlinePreset.CUSTOM
                }
                initialDraft != null -> {
                    if (initialDraft.deadlineMillis <= 0L) TaskDeadlinePreset.NONE else TaskDeadlinePreset.CUSTOM
                }
                else -> TaskDeadlinePreset.NONE
            }
        )
    }

    var deadlineTouchedByUser by remember(existingItem, initialDraft) {
        mutableStateOf(existingItem != null || initialDraft != null)
    }

    var scheduledStartMillis by rememberSaveable(itemKey) {
        mutableLongStateOf(
            existingItem?.scheduledStartMillis
                ?: initialDraft?.scheduledStartMillis
                ?: endOfDayPlusDays(0)
        )
    }
    var scheduleHasTime by rememberSaveable(itemKey) {
        mutableStateOf(
            existingItem?.scheduleHasTime
                ?: initialDraft?.scheduleHasTime
                ?: false
        )
    }
    var schedulePreset by remember(existingItem, initialDraft) {
        mutableStateOf(
            when {
                existingItem != null && existingItem.scheduledStartMillis <= 0L -> SchedulePreset.UNSCHEDULED
                existingItem != null -> SchedulePreset.CUSTOM
                initialDraft != null && initialDraft.scheduledStartMillis <= 0L -> SchedulePreset.UNSCHEDULED
                initialDraft != null -> SchedulePreset.CUSTOM
                else -> SchedulePreset.TODAY_ANYTIME
            }
        )
    }

    // Customizable Pomodoro state
    val fallbackWorkMinutes = defaultWorkMinutes.coerceIn(5, 90)
    val fallbackWorkPeriods = defaultWorkPeriods.coerceIn(1, 12)
    val fallbackBreakMinutes = defaultBreakMinutes.coerceIn(1, 30)
    val fallbackBreakCount = (fallbackWorkPeriods - 1).coerceIn(0, 12)

    var workMinutes by rememberSaveable(itemKey, fallbackWorkMinutes) {
        mutableIntStateOf((existingItem?.effectiveWorkMinutes?.toInt() ?: initialDraft?.workMinutes ?: fallbackWorkMinutes).coerceIn(5, 90))
    }
    var workPeriods by rememberSaveable(itemKey, fallbackWorkPeriods) {
        mutableIntStateOf((existingItem?.effectiveWorkPeriods?.toInt() ?: initialDraft?.workPeriods ?: fallbackWorkPeriods).coerceIn(1, 12))
    }
    var breakCount by rememberSaveable(itemKey, fallbackBreakCount) {
        mutableIntStateOf((existingItem?.effectiveBreakCount?.toInt() ?: initialDraft?.breakCount ?: fallbackBreakCount).coerceIn(0, 12))
    }
    var breakMinutes by rememberSaveable(itemKey, fallbackBreakMinutes) {
        mutableIntStateOf((existingItem?.effectiveBreakMinutes?.toInt() ?: initialDraft?.breakMinutes ?: fallbackBreakMinutes).coerceIn(1, 30))
    }

    var recurrenceType by remember(existingItem, initialDraft) {
        mutableStateOf(
            SharedRecurrenceEngine.sanitizeType(
                existingItem?.recurrenceType
                    ?: initialDraft?.recurrenceType
                    ?: SharedRecurrenceEngine.RECURRENCE_NONE
            )
        )
    }
    var recurrenceDaysMask by remember(existingItem, initialDraft) {
        mutableLongStateOf(
            SharedRecurrenceEngine.sanitizeMask(
                existingItem?.recurrenceDaysMask
                    ?: initialDraft?.recurrenceDaysMask
                    ?: 0L
            )
        )
    }
    var recurrenceIntervalDays by remember(existingItem, initialDraft) {
        mutableIntStateOf(
            SharedRecurrenceEngine.sanitizeInterval(
                existingItem?.recurrenceIntervalDays
                    ?: initialDraft?.recurrenceIntervalDays
                    ?: 1L
            ).toInt()
        )
    }
    var recurrenceMaxCount by remember(existingItem, initialDraft) {
        mutableIntStateOf(
            SharedRecurrenceEngine.sanitizeMaxCount(
                existingItem?.recurrenceMaxCount
                    ?: initialDraft?.recurrenceMaxCount
                    ?: 0L
            ).toInt()
        )
    }
    var recurrenceEndAfterDays by remember(existingItem, initialDraft) {
        mutableIntStateOf(
            SharedRecurrenceEngine.sanitizeEndAfterDays(
                existingItem?.recurrenceEndAfterDays
                    ?: initialDraft?.recurrenceEndAfterDays
                    ?: 0L
            ).toInt()
        )
    }
    var recurrenceEndAnchorMillis by remember(existingItem, initialDraft) {
        mutableLongStateOf(
            existingItem?.recurrenceEndAnchorMillis
                ?: initialDraft?.recurrenceEndAnchorMillis
                ?: 0L
        )
    }
    var endRecurrenceMode by remember(existingItem, initialDraft) {
        val initMax = existingItem?.recurrenceMaxCount ?: initialDraft?.recurrenceMaxCount ?: 0L
        val initDays = existingItem?.recurrenceEndAfterDays ?: initialDraft?.recurrenceEndAfterDays ?: 0L
        mutableStateOf(
            when {
                initMax > 0L -> EndRecurrenceMode.AFTER_COMPLETIONS
                initDays > 0L -> EndRecurrenceMode.AFTER_DAYS
                else -> EndRecurrenceMode.NEVER
            }
        )
    }

    var pickingWorkspace by remember { mutableStateOf(false) }
    var pickingSchedule by remember { mutableStateOf(false) }
    var pickingDeadline by remember { mutableStateOf(false) }
    var showRecurrenceInfoDialog by remember { mutableStateOf(false) }
    var moreOptionsExpanded by remember(existingItem, initialDraft) {
        val hasDeadline = (existingItem?.deadlineMillis ?: initialDraft?.deadlineMillis ?: 0L) > 0L
        val hasRepeat = SharedRecurrenceEngine.sanitizeType(
            existingItem?.recurrenceType ?: initialDraft?.recurrenceType ?: SharedRecurrenceEngine.RECURRENCE_NONE
        ) != SharedRecurrenceEngine.RECURRENCE_NONE
        val hasDnd = existingItem?.enableDndDuringFocus ?: false
        mutableStateOf(hasDeadline || hasRepeat || hasDnd)
    }

    // Ensure breakCount never exceeds workPeriods
    LaunchedEffect(workPeriods) {
        if (breakCount > workPeriods) {
            breakCount = workPeriods
        }
    }

    val previewSlots = remember(workMinutes, workPeriods, breakCount, breakMinutes) {
        buildList {
            for (w in 1..workPeriods) {
                add(PomodoroSlot(isBreak = false, index = w, durationMinutes = workMinutes.toLong(), state = PomodoroSlotState.UPCOMING))
                if (w <= breakCount) {
                    add(PomodoroSlot(isBreak = true, index = w, durationMinutes = breakMinutes.toLong(), state = PomodoroSlotState.ACTIVE))
                }
            }
        }
    }

    val totalFocusMin = workPeriods * workMinutes
    val totalRestMin = breakCount * breakMinutes
    val totalPlanMin = (totalFocusMin + totalRestMin).toLong()
    val selectedProject = projects.firstOrNull { it.id == selectedProjectId }
    val deadlineWarning = remember(
        scheduledStartMillis,
        scheduleHasTime,
        totalPlanMin,
        deadlineMillis,
        deadlineHasTime,
        selectedProject?.deadlineMillis,
        is24Hour
    ) {
        SchedulingValidators.validateDeadlineConflict(
            scheduledStartMillis = scheduledStartMillis,
            scheduleHasTime = scheduleHasTime,
            totalDurationMinutes = totalPlanMin,
            itemDeadlineMillis = deadlineMillis,
            itemDeadlineHasTime = deadlineHasTime,
            projectDeadlineMillis = selectedProject?.deadlineMillis ?: 0L,
            is24Hour = is24Hour
        )
    }
    val overlapWarning = remember(
        existingItem?.id,
        scheduledStartMillis,
        scheduleHasTime,
        totalPlanMin,
        allWorkItems,
        is24Hour
    ) {
        SchedulingValidators.findSlotOverlaps(
            candidateId = existingItem?.id,
            scheduledStartMillis = scheduledStartMillis,
            scheduleHasTime = scheduleHasTime,
            totalDurationMinutes = totalPlanMin,
            existingItems = allWorkItems.map { it.toShared() },
            is24Hour = is24Hour
        )
    }

    val sheetScrollState = rememberScrollState()
    val upwardOverscrollClamp = rememberSheetUpwardOverscrollClamp(sheetScrollState)

    PulseModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .nestedScroll(upwardOverscrollClamp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(state = sheetScrollState, overscrollEffect = null)
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 24.dp)
                    .imePadding()
                    .navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = if (existingItem == null) "New Work Item" else "Edit Work Item",
                    style = MaterialTheme.typography.headlineMedium
                )

            Text("Project", style = MaterialTheme.typography.titleSmall)
            if (initialDraft?.suggestedProjectName != null && projects.none { it.name.equals(initialDraft.suggestedProjectName, ignoreCase = true) }) {
                Text(
                    text = "Tip: #${initialDraft.suggestedProjectName} isn't a project yet — pick a workspace below.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            val darkTheme = LocalIsDarkTheme.current
            val selectorInteraction = remember { MutableInteractionSource() }
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 54.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .clickable(interactionSource = selectorInteraction, indication = null) {
                        haptics.select()
                        pickingWorkspace = true
                    }
                    .bouncyPressScale(selectorInteraction)
                    .testTag("work_item_project_selector")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (selectedProject != null) {
                            Surface(
                                shape = CircleShape,
                                color = selectedProject.accent.vibrantColor(darkTheme),
                                contentColor = selectedProject.accent.onVibrantColor(darkTheme),
                                modifier = Modifier.size(32.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = selectedProject.icon.vector,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            Text(
                                text = selectedProject.name,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        } else {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(32.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.Inbox,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            Text(
                                text = SharedRecurrenceEngine.INBOX_DISPLAY_NAME,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = "Choose project or Inbox",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = { raw ->
                    val sanitized = raw.replace("\n", "")
                    if (sanitized.length <= 100) title = sanitized
                },
                label = { Text("What are you working on?") },
                placeholder = { Text("e.g. Finalize sprint wireframes") },
                supportingText = {
                    Text(
                        text = "${title.length} / 100",
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("work_item_title_counter"),
                        textAlign = TextAlign.End
                    )
                },
                minLines = 1,
                maxLines = 3,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .trackSheetTextFocus()
                    .testTag("work_item_title_input")
            )

            OutlinedTextField(
                value = notes,
                onValueChange = { if (it.length <= 500) notes = it },
                label = { Text("Notes or milestones (optional)") },
                supportingText = {
                    Text(
                        text = "${notes.length} / 500",
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.End
                    )
                },
                minLines = 2,
                maxLines = 5,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .trackSheetTextFocus()
            )

            Text("Priority", style = MaterialTheme.typography.titleSmall)
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                WorkPriority.entries.forEachIndexed { idx, p ->
                    SegmentedButton(
                        selected = p == priority,
                        onClick = {
                            haptics.select()
                            priorityName = p.name
                        },
                        shape = SegmentedButtonDefaults.itemShape(
                            index = idx,
                            count = WorkPriority.entries.size
                        ),
                        icon = {},
                        modifier = Modifier.testTag("priority_seg_${p.name}")
                    ) {
                        Icon(
                            imageVector = p.icon,
                            contentDescription = "${p.label} priority",
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            // 1. Date (supports Day-Only 11:59 PM anchor, Unscheduled, or exact clock)
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Date", style = MaterialTheme.typography.titleSmall)
                    val scheduleSummary = when {
                        scheduledStartMillis <= 0L -> "Optional — not tied to a specific day or time"
                        !scheduleHasTime -> "${TimeFormatting.formatRelativeDay(scheduledStartMillis, System.currentTimeMillis())} • Anytime (until 11:59 PM)"
                        else -> TimeFormatting.formatDateTime(scheduledStartMillis, hasTime = true, is24Hour = is24Hour)
                    }
                    Text(
                        text = scheduleSummary,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary
                    )

                    val scheduleRows = remember {
                        listOf(
                            listOf(SchedulePreset.TODAY_ANYTIME, SchedulePreset.TOMORROW_ANYTIME, SchedulePreset.UNSCHEDULED),
                            listOf(SchedulePreset.RIGHT_NOW, SchedulePreset.IN_1_HOUR, SchedulePreset.CUSTOM)
                        )
                    }
                    scheduleRows.forEach { rowPresets ->
                        ButtonGroup(
                            horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            rowPresets.forEachIndexed { idx, preset ->
                                val interaction = remember(preset) { MutableInteractionSource() }
                                val shapes = when (idx) {
                                    0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                                    rowPresets.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                                    else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                                }
                                TonalToggleButton(
                                    checked = schedulePreset == preset,
                                    onCheckedChange = {
                                        haptics.select()
                                        when (preset) {
                                            SchedulePreset.UNSCHEDULED -> {
                                                schedulePreset = preset
                                                scheduledStartMillis = 0L
                                                scheduleHasTime = false
                                            }
                                            SchedulePreset.TODAY_ANYTIME -> {
                                                schedulePreset = preset
                                                scheduledStartMillis = endOfDayPlusDays(0)
                                                scheduleHasTime = false
                                            }
                                            SchedulePreset.TOMORROW_ANYTIME -> {
                                                schedulePreset = preset
                                                scheduledStartMillis = endOfDayPlusDays(1)
                                                scheduleHasTime = false
                                            }
                                            SchedulePreset.RIGHT_NOW -> {
                                                schedulePreset = preset
                                                scheduledStartMillis = System.currentTimeMillis()
                                                scheduleHasTime = true
                                            }
                                            SchedulePreset.IN_1_HOUR -> {
                                                schedulePreset = preset
                                                scheduledStartMillis = System.currentTimeMillis() + 3600_000L
                                                scheduleHasTime = true
                                            }
                                            SchedulePreset.CUSTOM -> {
                                                pickingSchedule = true
                                            }
                                        }
                                    },
                                    shapes = shapes,
                                    interactionSource = interaction,
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 10.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .animateWidth(interaction)
                                ) {
                                    Text(
                                        preset.label,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 2. Collapsed-by-default More options (Due by, Repeat, Focus DND)
            val moreOptionsSummary = buildList {
                if (deadlineMillis > 0L) add("Due by set")
                if (recurrenceType != SharedRecurrenceEngine.RECURRENCE_NONE) add("Repeats")
                if (enableDndDuringFocus) add("Focus DND")
            }.joinToString(" · ").ifEmpty { "Due by, Repeat, Focus DND" }

            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("editor_more_options_card")
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .clickable {
                                haptics.select()
                                moreOptionsExpanded = !moreOptionsExpanded
                            }
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                            .testTag("editor_more_options_toggle"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "More options",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = moreOptionsSummary,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = if (moreOptionsExpanded) "Collapse more options" else "Expand more options",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .size(22.dp)
                                .graphicsLayer { rotationZ = if (moreOptionsExpanded) 180f else 0f }
                        )
                    }

                    AnimatedVisibility(visible = moreOptionsExpanded) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
            // 2a. Due by (swaps dynamically to End Recurrence when "Every N days" is selected)
            AnimatedContent(
                targetState = recurrenceType == SharedRecurrenceEngine.RECURRENCE_INTERVAL_DAYS,
                label = "deadline_or_end_recurrence_card"
            ) { isIntervalMode ->
                if (!isIntervalMode) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("editor_deadline_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text("Due by", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = if (deadlineMillis > 0L) {
                                    TimeFormatting.formatDateTime(deadlineMillis, hasTime = deadlineHasTime, is24Hour = is24Hour)
                                } else {
                                    "No due date"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.tertiary
                            )
                            ButtonGroup(
                                horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                TaskDeadlinePreset.entries.forEachIndexed { idx, preset ->
                                    val interaction = remember(preset) { MutableInteractionSource() }
                                    val shapes = when (idx) {
                                        0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                                        TaskDeadlinePreset.entries.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                                        else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                                    }
                                    TonalToggleButton(
                                        checked = deadlinePreset == preset,
                                        onCheckedChange = {
                                            haptics.select()
                                            when (preset) {
                                                TaskDeadlinePreset.NONE -> {
                                                    deadlineTouchedByUser = true
                                                    deadlinePreset = preset
                                                    deadlineMillis = 0L
                                                    deadlineHasTime = false
                                                }
                                                TaskDeadlinePreset.TODAY_END -> {
                                                    deadlineTouchedByUser = true
                                                    deadlinePreset = preset
                                                    deadlineMillis = endOfDayPlusDays(0)
                                                    deadlineHasTime = false
                                                }
                                                TaskDeadlinePreset.TOMORROW_END -> {
                                                    deadlineTouchedByUser = true
                                                    deadlinePreset = preset
                                                    deadlineMillis = endOfDayPlusDays(1)
                                                    deadlineHasTime = false
                                                }
                                                TaskDeadlinePreset.CUSTOM -> {
                                                    pickingDeadline = true
                                                }
                                            }
                                        },
                                        shapes = shapes,
                                        interactionSource = interaction,
                                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 10.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .animateWidth(interaction)
                                    ) {
                                        Text(
                                            preset.label,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            style = MaterialTheme.typography.labelMedium
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("editor_end_recurrence_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            EndRecurrenceControls(
                                mode = endRecurrenceMode,
                                maxCount = recurrenceMaxCount,
                                endAfterDays = recurrenceEndAfterDays,
                                haptics = haptics,
                                onModeChange = { nextMode ->
                                    endRecurrenceMode = nextMode
                                    when (nextMode) {
                                        EndRecurrenceMode.NEVER -> {
                                            recurrenceMaxCount = 0
                                            recurrenceEndAfterDays = 0
                                            recurrenceEndAnchorMillis = 0L
                                        }
                                        EndRecurrenceMode.AFTER_COMPLETIONS -> {
                                            if (recurrenceMaxCount <= 0) recurrenceMaxCount = 5
                                            recurrenceEndAfterDays = 0
                                            recurrenceEndAnchorMillis = 0L
                                        }
                                        EndRecurrenceMode.AFTER_DAYS -> {
                                            recurrenceMaxCount = 0
                                            if (recurrenceEndAfterDays <= 0) recurrenceEndAfterDays = 10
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
                                onMaxCountChange = { recurrenceMaxCount = it },
                                onEndAfterDaysChange = { recurrenceEndAfterDays = it }
                            )
                            if (deadlineMillis > 0L) {
                                val dueStr = TimeFormatting.formatDateTime(
                                    deadlineMillis,
                                    hasTime = deadlineHasTime,
                                    is24Hour = is24Hour
                                )
                                InputChip(
                                    selected = true,
                                    onClick = {
                                        haptics.select()
                                        deadlineTouchedByUser = true
                                        deadlineMillis = 0L
                                        deadlineHasTime = false
                                        deadlinePreset = TaskDeadlinePreset.NONE
                                    },
                                    label = { Text("Also due $dueStr • stops first", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                    trailingIcon = {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Clear deadline",
                                            modifier = Modifier.size(16.dp)
                                        )
                                    },
                                    modifier = Modifier.testTag("interval_also_due_chip")
                                )
                            }
                        }
                    }
                }
            }

            // 2b. Repeat / Recurrence Section (Only Date repeats)
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Repeat,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text("Repeat", style = MaterialTheme.typography.titleSmall)
                            IconButton(
                                onClick = {
                                    haptics.select()
                                    showRecurrenceInfoDialog = true
                                },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("repeat_deadline_info_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Info,
                                    contentDescription = "How repeat and deadlines work",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        Text(
                            text = SharedRecurrenceEngine.formatSummaryLabel(
                                recurrenceType = recurrenceType,
                                recurrenceDaysMask = recurrenceDaysMask,
                                recurrenceIntervalDays = recurrenceIntervalDays.toLong()
                            ),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    val repeatModes = remember {
                        listOf(
                            SharedRecurrenceEngine.RECURRENCE_NONE to "One time",
                            SharedRecurrenceEngine.RECURRENCE_WEEKLY_DAYS to "Weekly days",
                            SharedRecurrenceEngine.RECURRENCE_INTERVAL_DAYS to "Every N days"
                        )
                    }
                    ButtonGroup(
                        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        repeatModes.forEachIndexed { idx, (mode, label) ->
                            val interaction = remember(mode) { MutableInteractionSource() }
                            val shapes = when (idx) {
                                0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                                repeatModes.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                                else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                            }
                            TonalToggleButton(
                                checked = recurrenceType == mode,
                                onCheckedChange = {
                                    haptics.select()
                                    recurrenceType = mode
                                    if (mode != SharedRecurrenceEngine.RECURRENCE_NONE && !deadlineTouchedByUser) {
                                        deadlineMillis = 0L
                                        deadlineHasTime = false
                                        deadlinePreset = TaskDeadlinePreset.NONE
                                    }
                                    if (mode == SharedRecurrenceEngine.RECURRENCE_WEEKLY_DAYS && recurrenceDaysMask == 0L) {
                                        val todayBit = SharedRecurrenceEngine.calendarDayToBit(
                                            Calendar.getInstance().get(Calendar.DAY_OF_WEEK)
                                        )
                                        recurrenceDaysMask = if (todayBit != 0L) todayBit else SharedRecurrenceEngine.BIT_MON
                                    }
                                    if (mode != SharedRecurrenceEngine.RECURRENCE_NONE && scheduledStartMillis <= 0L) {
                                        scheduledStartMillis = SharedRecurrenceEngine.initialOccurrenceMillis(
                                            recurrenceType = mode,
                                            recurrenceDaysMask = recurrenceDaysMask,
                                            recurrenceIntervalDays = recurrenceIntervalDays.toLong(),
                                            nowMillis = System.currentTimeMillis()
                                        )
                                        scheduleHasTime = false
                                        schedulePreset = SchedulePreset.CUSTOM
                                    }
                                },
                                shapes = shapes,
                                interactionSource = interaction,
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .animateWidth(interaction)
                                    .testTag("repeat_mode_${mode.lowercase()}")
                            ) {
                                Text(
                                    text = label,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        }
                    }

                    if (recurrenceType == SharedRecurrenceEngine.RECURRENCE_WEEKLY_DAYS) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            SharedRecurrenceEngine.dayLabelsShort.forEachIndexed { dayIdx, dayName ->
                                val selected = SharedRecurrenceEngine.isDaySelected(recurrenceDaysMask, dayIdx)
                                val bg by animateColorAsState(
                                    targetValue = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
                                    label = "repeat_day_bg_$dayIdx"
                                )
                                val fg by animateColorAsState(
                                    targetValue = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                    label = "repeat_day_fg_$dayIdx"
                                )
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .clip(CircleShape)
                                        .clickable {
                                            haptics.select()
                                            recurrenceDaysMask = SharedRecurrenceEngine.toggleDayBit(recurrenceDaysMask, dayIdx)
                                        }
                                        .testTag("repeat_day_${dayName.lowercase()}"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = bg,
                                        contentColor = fg,
                                        modifier = Modifier.size(38.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = dayName.take(1),
                                                style = MaterialTheme.typography.labelLarge
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        EndRecurrenceControls(
                            mode = endRecurrenceMode,
                            maxCount = recurrenceMaxCount,
                            endAfterDays = recurrenceEndAfterDays,
                            haptics = haptics,
                            onModeChange = { nextMode ->
                                endRecurrenceMode = nextMode
                                when (nextMode) {
                                    EndRecurrenceMode.NEVER -> {
                                        recurrenceMaxCount = 0
                                        recurrenceEndAfterDays = 0
                                        recurrenceEndAnchorMillis = 0L
                                    }
                                    EndRecurrenceMode.AFTER_COMPLETIONS -> {
                                        if (recurrenceMaxCount <= 0) recurrenceMaxCount = 5
                                        recurrenceEndAfterDays = 0
                                        recurrenceEndAnchorMillis = 0L
                                    }
                                    EndRecurrenceMode.AFTER_DAYS -> {
                                        recurrenceMaxCount = 0
                                        if (recurrenceEndAfterDays <= 0) recurrenceEndAfterDays = 10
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
                            onMaxCountChange = { recurrenceMaxCount = it },
                            onEndAfterDaysChange = { recurrenceEndAfterDays = it }
                        )
                    } else if (recurrenceType == SharedRecurrenceEngine.RECURRENCE_INTERVAL_DAYS) {
                        PomodoroCountStepper(
                            label = "Repeat every (days)",
                            value = recurrenceIntervalDays,
                            min = 1,
                            max = 365,
                            allowDirectNumericInput = true,
                            onChange = { next ->
                                haptics.sliderStep()
                                recurrenceIntervalDays = next
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            // 2c. Focus DND (inside More options; mobile-only)
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clickable {
                                val next = !enableDndDuringFocus
                                haptics.toggle(next)
                                enableDndDuringFocus = next
                            },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DoNotDisturbOn,
                            contentDescription = null,
                            tint = if (enableDndDuringFocus) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Silence notifications while working",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = "Only during work periods — breaks stay unmuted",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = enableDndDuringFocus,
                            onCheckedChange = { next ->
                                haptics.toggle(next)
                                enableDndDuringFocus = next
                            },
                            modifier = Modifier.testTag("editor_enable_dnd_switch")
                        )
                    }
                    if (enableDndDuringFocus && !hasDndPolicyAccess) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("editor_dnd_permission_banner")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "Allow Do Not Disturb access so TaskPulse can mute alerts automatically.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.weight(1f)
                                )
                                FilledTonalButton(
                                    onClick = {
                                        haptics.select()
                                        runCatching {
                                            context.startActivity(
                                                com.example.liveupdates.FocusDndController.createPolicyAccessSettingsIntent()
                                            )
                                        }
                                    },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("editor_dnd_allow_button")
                                ) {
                                    Text("Allow")
                                }
                            }
                        }
                    }
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Card finish",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = "Auto cycles through all 8 finishes in the wallet deck, or pin one for this task.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.testTag("editor_card_finish_row")
                        ) {
                            FilterChip(
                                selected = cardFinishOverride.isBlank(),
                                onClick = {
                                    haptics.select()
                                    cardFinishOverride = ""
                                },
                                label = { Text("Auto") },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("editor_card_finish_AUTO")
                            )
                            com.example.shared.SharedCardMaterial.entries.forEach { material ->
                                FilterChip(
                                    selected = cardFinishOverride == material.name,
                                    onClick = {
                                        haptics.select()
                                        cardFinishOverride = material.name
                                    },
                                    label = { Text(material.label) },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("editor_card_finish_${material.name}")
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

            // Customizable Pomodoro Timer Section

            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Pomodoro Plan", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "${workPeriods}×${workMinutes}m focus" +
                                    if (breakCount > 0) " • ${breakCount}×${breakMinutes}m break" else " • No breaks",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        ) {
                            Text(
                                text = "${TimeFormatting.formatMinutesCompact(totalPlanMin.toLong())} total",
                                style = MaterialTheme.typography.labelLarge,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }

                    PomodoroTimelineStrip(
                        slots = previewSlots,
                        workAccent = MaterialTheme.colorScheme.primary
                    )

                    // Work period length presets + haptic slider
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Work Period Length", style = MaterialTheme.typography.labelLarge)
                            Text(
                                text = "${workMinutes}m",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        ButtonGroup(
                            horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            val workPresets = listOf(15, 25, 45, 60)
                            workPresets.forEachIndexed { idx, mins ->
                                val interaction = remember(mins) { MutableInteractionSource() }
                                val shapes = when (idx) {
                                    0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                                    workPresets.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                                    else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                                }
                                TonalToggleButton(
                                    checked = workMinutes == mins,
                                    onCheckedChange = {
                                        haptics.select()
                                        workMinutes = mins
                                    },
                                    shapes = shapes,
                                    interactionSource = interaction,
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .animateWidth(interaction)
                                ) {
                                    Text("${mins}m", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                        Slider(
                            value = workMinutes.toFloat(),
                            onValueChange = { raw ->
                                val snapped = ((raw / 5f).roundToInt() * 5).coerceIn(5, 90)
                                if (snapped != workMinutes) {
                                    haptics.sliderStep()
                                    workMinutes = snapped
                                }
                            },
                            valueRange = 5f..90f,
                            steps = 16
                        )
                    }

                    // Work periods & Breaks steppers
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        PomodoroCountStepper(
                            label = "Work Periods",
                            value = workPeriods,
                            min = 1,
                            max = 12,
                            onChange = { next ->
                                haptics.sliderStep()
                                workPeriods = next
                                if (breakCount == 0 && next > 1) {
                                    breakCount = (next - 1).coerceAtLeast(0)
                                }
                            },
                            modifier = Modifier.weight(1f)
                        )
                        PomodoroCountStepper(
                            label = "Breaks",
                            value = breakCount,
                            min = 0,
                            max = workPeriods,
                            onChange = { next ->
                                haptics.sliderStep()
                                breakCount = next
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    if (breakCount > 0) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Break Length", style = MaterialTheme.typography.labelLarge)
                                Text(
                                    text = "${breakMinutes}m",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MintTertiary
                                )
                            }
                            Slider(
                                value = breakMinutes.toFloat(),
                                onValueChange = { raw ->
                                    val snapped = raw.roundToInt().coerceIn(1, 30)
                                    if (snapped != breakMinutes) {
                                        haptics.sliderStep()
                                        breakMinutes = snapped
                                    }
                                },
                                valueRange = 1f..30f,
                                steps = 28
                            )
                        }
                    }
                }
            }



            if (deadlineWarning != null) {
                EditorWarningBanner(
                    message = deadlineWarning.message,
                    modifier = Modifier.testTag("deadline_conflict_warning")
                )
            }
            if (overlapWarning != null) {
                EditorWarningBanner(
                    message = overlapWarning.message,
                    modifier = Modifier.testTag("slot_overlap_warning")
                )
            }

            val saveInteraction = remember { MutableInteractionSource() }
            Button(
                onClick = {
                    if (title.isNotBlank()) {
                        focusManager.clearFocus()
                        haptics.confirm()
                        val effectiveMask = SharedRecurrenceEngine.sanitizeMask(recurrenceDaysMask)
                        val effectiveRecurrenceType = when {
                            recurrenceType == SharedRecurrenceEngine.RECURRENCE_WEEKLY_DAYS && effectiveMask == 0L ->
                                SharedRecurrenceEngine.RECURRENCE_NONE
                            else -> recurrenceType
                        }
                        val isEffectiveRecurring = effectiveRecurrenceType != SharedRecurrenceEngine.RECURRENCE_NONE
                        val outMaxCount = if (isEffectiveRecurring && endRecurrenceMode == EndRecurrenceMode.AFTER_COMPLETIONS) {
                            recurrenceMaxCount.coerceIn(1, SharedRecurrenceEngine.MAX_REPEAT_COUNT.toInt()).toLong()
                        } else {
                            0L
                        }
                        val outEndAfterDays = if (isEffectiveRecurring && endRecurrenceMode == EndRecurrenceMode.AFTER_DAYS) {
                            recurrenceEndAfterDays.coerceIn(1, SharedRecurrenceEngine.MAX_END_AFTER_DAYS.toInt()).toLong()
                        } else {
                            0L
                        }
                        val outEndAnchor = if (outEndAfterDays > 0L) {
                            SharedRecurrenceEngine.resolveEndAnchorMillis(
                                explicitAnchorMillis = recurrenceEndAnchorMillis,
                                scheduledStartMillis = scheduledStartMillis,
                                nowMillis = System.currentTimeMillis()
                            )
                        } else {
                            0L
                        }
                        onEnableDndDuringFocusCommit(enableDndDuringFocus)
                        onCardFinishOverrideCommit(cardFinishOverride)
                        onSave(
                            selectedProjectId,
                            title.trim(),
                            notes.trim(),
                            priority,
                            scheduledStartMillis,
                            scheduleHasTime,
                            workMinutes.toLong(),
                            breakMinutes.toLong(),
                            workPeriods.toLong(),
                            breakCount.toLong(),
                            deadlineMillis,
                            deadlineHasTime,
                            effectiveRecurrenceType,
                            if (effectiveRecurrenceType == SharedRecurrenceEngine.RECURRENCE_WEEKLY_DAYS) effectiveMask else 0L,
                            recurrenceIntervalDays.toLong().coerceIn(1L, 365L),
                            outMaxCount,
                            outEndAfterDays,
                            outEndAnchor
                        )
                    }
                },
                enabled = title.isNotBlank(),
                shapes = ButtonDefaults.shapes(),
                interactionSource = saveInteraction,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .bouncyPressScale(saveInteraction)
                    .testTag("save_work_item_button")
            ) {
                Text(
                    text = if (existingItem == null) "Schedule Work Item" else "Save Changes",
                    style = MaterialTheme.typography.titleMedium
                )
            }
        }
        }
    }

    if (pickingWorkspace) {
        WorkspacePickerSheet(
            projects = projects,
            selectedProjectId = selectedProjectId,
            onSelect = { projId ->
                haptics.select()
                selectedProjectId = projId
                pickingWorkspace = false
            },
            onDismiss = { pickingWorkspace = false }
        )
    }

    if (pickingSchedule) {
        DateTimePickerModal(
            initialMillis = if (scheduledStartMillis > 0L) scheduledStartMillis else System.currentTimeMillis(),
            allowDateOnly = true,
            onDismiss = { pickingSchedule = false },
            onConfirm = { picked, pickedHasTime ->
                haptics.confirm()
                scheduledStartMillis = picked
                scheduleHasTime = pickedHasTime
                schedulePreset = SchedulePreset.CUSTOM
                pickingSchedule = false
            }
        )
    }

    if (pickingDeadline) {
        DateTimePickerModal(
            initialMillis = if (deadlineMillis > 0L) deadlineMillis else endOfDayPlusDays(1),
            allowDateOnly = true,
            onDismiss = { pickingDeadline = false },
            onConfirm = { picked, pickedHasTime ->
                haptics.confirm()
                deadlineTouchedByUser = true
                deadlineMillis = picked
                deadlineHasTime = pickedHasTime
                deadlinePreset = TaskDeadlinePreset.CUSTOM
                pickingDeadline = false
            }
        )
    }

    if (showRecurrenceInfoDialog) {
        AlertDialog(
            onDismissRequest = { showRecurrenceInfoDialog = false },
            title = { Text("Repeat & Due by", style = MaterialTheme.typography.titleLarge) },
            text = {
                Text(
                    text = "Only Date repeats. Due by stays fixed and stops future repeats once passed.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                TextButton(
                    onClick = { showRecurrenceInfoDialog = false },
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Text("Got it")
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun EndRecurrenceControls(
    mode: EndRecurrenceMode,
    maxCount: Int,
    endAfterDays: Int,
    haptics: com.example.ui.components.ExpressiveHaptics,
    onModeChange: (EndRecurrenceMode) -> Unit,
    onMaxCountChange: (Int) -> Unit,
    onEndAfterDaysChange: (Int) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("End Recurrence", style = MaterialTheme.typography.titleSmall)
        ButtonGroup(
            horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
            modifier = Modifier.fillMaxWidth()
        ) {
            EndRecurrenceMode.entries.forEachIndexed { idx, option ->
                val interaction = remember(option) { MutableInteractionSource() }
                val shapes = when (idx) {
                    0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                    EndRecurrenceMode.entries.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                    else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                }
                TonalToggleButton(
                    checked = mode == option,
                    onCheckedChange = {
                        haptics.select()
                        onModeChange(option)
                    },
                    shapes = shapes,
                    interactionSource = interaction,
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .animateWidth(interaction)
                        .testTag("end_recurrence_${option.name.lowercase()}")
                ) {
                    Text(
                        text = option.label,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
        }
        when (mode) {
            EndRecurrenceMode.NEVER -> Unit
            EndRecurrenceMode.AFTER_COMPLETIONS -> {
                PomodoroCountStepper(
                    label = "Stop after completions",
                    value = maxCount.coerceIn(1, SharedRecurrenceEngine.MAX_REPEAT_COUNT.toInt()),
                    min = 1,
                    max = SharedRecurrenceEngine.MAX_REPEAT_COUNT.toInt(),
                    allowDirectNumericInput = true,
                    onChange = { next ->
                        haptics.sliderStep()
                        onMaxCountChange(next)
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
            EndRecurrenceMode.AFTER_DAYS -> {
                PomodoroCountStepper(
                    label = "Stop after days",
                    value = endAfterDays.coerceIn(1, SharedRecurrenceEngine.MAX_END_AFTER_DAYS.toInt()),
                    min = 1,
                    max = SharedRecurrenceEngine.MAX_END_AFTER_DAYS.toInt(),
                    allowDirectNumericInput = true,
                    onChange = { next ->
                        haptics.sliderStep()
                        onEndAfterDaysChange(next)
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WorkspacePickerSheet(
    projects: List<Project>,
    selectedProjectId: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val darkTheme = LocalIsDarkTheme.current
    PulseModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Select Workspace",
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item(key = "__inbox__") {
                    val isSelected = selectedProjectId.isBlank()
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = if (isSelected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .clickable { onSelect(SharedRecurrenceEngine.INBOX_PROJECT_ID) }
                            .testTag("workspace_option_inbox")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(36.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Rounded.Inbox, contentDescription = null, modifier = Modifier.size(18.dp))
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = SharedRecurrenceEngine.INBOX_DISPLAY_NAME,
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = "Tasks without a project",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = "Selected",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
                items(projects, key = { it.id }) { proj ->
                    val isSelected = proj.id == selectedProjectId
                    val accent = proj.accent.vibrantColor(darkTheme)
                    val onAccent = proj.accent.onVibrantColor(darkTheme)
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = if (isSelected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .clickable { onSelect(proj.id) }
                            .testTag("workspace_option_${proj.id}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = accent,
                                contentColor = onAccent,
                                modifier = Modifier.size(36.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(proj.icon.vector, contentDescription = null, modifier = Modifier.size(18.dp))
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = proj.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (proj.description.isNotBlank()) {
                                    Text(
                                        text = proj.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = "Selected",
                                    tint = accent
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EditorWarningBanner(
    message: String,
    modifier: Modifier = Modifier
) {
    val darkTheme = LocalIsDarkTheme.current
    val bg = if (darkTheme) DarkAmberContainer else AmberContainer
    val fg = if (darkTheme) DarkOnAmberContainer else OnAmberContainer
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = bg,
        contentColor = fg,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.WarningAmber,
                contentDescription = null,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PomodoroCountStepper(
    label: String,
    value: Int,
    min: Int,
    max: Int,
    onChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    allowDirectNumericInput: Boolean = false
) {
    var isEditingNumber by remember { mutableStateOf(false) }
    var hasReceivedFocus by remember { mutableStateOf(false) }
    var textFieldValue by remember {
        val text = value.toString()
        mutableStateOf(TextFieldValue(text = text, selection = TextRange(0, text.length)))
    }
    val numberFocusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current

    fun commitText() {
        val parsed = textFieldValue.text.filter { it.isDigit() }.toIntOrNull()
        val resolved = (parsed ?: value).coerceIn(min, max)
        onChange(resolved)
        val resolvedStr = resolved.toString()
        textFieldValue = TextFieldValue(text = resolvedStr, selection = TextRange(resolvedStr.length))
        hasReceivedFocus = false
        isEditingNumber = false
        keyboardController?.hide()
    }

    LaunchedEffect(value, isEditingNumber) {
        if (!isEditingNumber) {
            val text = value.toString()
            textFieldValue = TextFieldValue(text = text, selection = TextRange(text.length))
        }
    }

    LaunchedEffect(isEditingNumber) {
        if (isEditingNumber) {
            hasReceivedFocus = false
            val text = value.toString()
            textFieldValue = TextFieldValue(text = text, selection = TextRange(0, text.length))
            kotlinx.coroutines.yield()
            runCatching {
                numberFocusRequester.requestFocus()
                keyboardController?.show()
            }
        }
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(label, style = MaterialTheme.typography.labelMedium)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilledTonalIconButton(
                    onClick = {
                        if (isEditingNumber) commitText()
                        if (value > min) onChange(value - 1)
                    },
                    enabled = value > min,
                    shapes = IconButtonDefaults.shapes(),
                    modifier = Modifier.size(38.dp)
                ) {
                    Icon(Icons.Rounded.Remove, contentDescription = "Decrease $label", modifier = Modifier.size(18.dp))
                }

                if (allowDirectNumericInput && isEditingNumber) {
                    Box(
                        modifier = Modifier
                            .defaultMinSize(minWidth = 56.dp, minHeight = 36.dp)
                            .widthIn(min = 56.dp, max = 72.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f))
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        BasicTextField(
                            value = textFieldValue,
                            onValueChange = { incoming ->
                                val digits = incoming.text.filter { it.isDigit() }.take(3)
                                val nextSelection = if (digits == incoming.text) {
                                    TextRange(
                                        incoming.selection.start.coerceIn(0, digits.length),
                                        incoming.selection.end.coerceIn(0, digits.length)
                                    )
                                } else {
                                    TextRange(digits.length)
                                }
                                textFieldValue = TextFieldValue(text = digits, selection = nextSelection)
                                digits.toIntOrNull()?.let { n ->
                                    if (n in min..max) onChange(n)
                                }
                            },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.titleLarge.copy(
                                color = MaterialTheme.colorScheme.primary,
                                textAlign = TextAlign.Center
                            ),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Number,
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(
                                onDone = { commitText() }
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(numberFocusRequester)
                                .trackSheetTextFocus()
                                .onFocusChanged { state ->
                                    if (state.isFocused) {
                                        hasReceivedFocus = true
                                    } else if (isEditingNumber && hasReceivedFocus) {
                                        commitText()
                                    }
                                }
                                .testTag("stepper_numeric_input")
                        )
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .defaultMinSize(minWidth = 56.dp, minHeight = 36.dp)
                            .widthIn(min = 56.dp, max = 72.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .then(
                                if (allowDirectNumericInput) {
                                    Modifier
                                        .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.65f))
                                        .clickable {
                                            val text = value.toString()
                                            textFieldValue = TextFieldValue(
                                                text = text,
                                                selection = TextRange(0, text.length)
                                            )
                                            hasReceivedFocus = false
                                            isEditingNumber = true
                                        }
                                        .testTag("stepper_value_button")
                                } else Modifier
                            )
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = value.toString(),
                            style = MaterialTheme.typography.titleLarge,
                            color = if (allowDirectNumericInput) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                FilledIconButton(
                    onClick = {
                        if (isEditingNumber) commitText()
                        if (value < max) onChange(value + 1)
                    },
                    enabled = value < max,
                    shapes = IconButtonDefaults.shapes(),
                    modifier = Modifier.size(38.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Increase $label", modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

internal fun formatDetailScheduleLabel(startMillis: Long, formattedWindow: String): String =
    if (startMillis > 0L) "Scheduled: $formattedWindow" else formattedWindow

@OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
    ExperimentalLayoutApi::class
)
@Composable
fun WorkItemDetailSheet(
    item: WorkItem,
    project: Project?,
    nowMillis: Long,
    onDismiss: () -> Unit,
    onStartOrPause: () -> Unit,
    onAdvancePhase: () -> Unit,
    onRewindPhase: (() -> Unit)? = null,
    onComplete: () -> Unit,
    onReopen: () -> Unit,
    onUpdateProgress: (Long) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onOpenProject: (() -> Unit)? = null,
    onPinToHomeScreen: (() -> Unit)? = null,
    onWriteNfcTag: (() -> Unit)? = null,
    onContinueToday: (() -> Unit)? = null,
    onMoveToTomorrow: (() -> Unit)? = null,
    onResetSession: (() -> Unit)? = null,
    readOnly: Boolean = false,
    mediaPlayerDetailView: Boolean = false,
    walletCandidates: List<WorkItem> = emptyList()
) {
    val haptics = rememberExpressiveHaptics()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isDone = item.statusEnum == WorkStatus.DONE
    val isRunning = item.statusEnum == WorkStatus.IN_PROGRESS
    val snap = item.computePomodoroSnapshot(nowMillis)
    val isBreak = snap.currentPhase == PomodoroPhase.BREAK

    var sliderProgress by remember(item.id, item.progressPercent) {
        mutableFloatStateOf(item.progressPercent.toFloat())
    }
    var lastHapticPercent by remember(item.id) { mutableIntStateOf(item.progressPercent.toInt()) }

    val scrollState = rememberScrollState()
    val upwardOverscrollClamp = rememberSheetUpwardOverscrollClamp(scrollState)

    PulseModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .nestedScroll(upwardOverscrollClamp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(state = scrollState, overscrollEffect = null)
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 24.dp)
                    .navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
            val is24Hour = TimeFormatting.is24Hour(LocalContext.current)
            val scheduleLabel = formatDetailScheduleLabel(
                startMillis = item.scheduledStartMillis,
                formattedWindow = TimeFormatting.formatScheduleWindow(
                    startMillis = item.scheduledStartMillis,
                    durationMinutes = item.totalPomodoroMinutes,
                    nowMillis = nowMillis,
                    scheduleHasTime = item.scheduleHasTime,
                    is24Hour = is24Hour
                )
            )

            if (mediaPlayerDetailView) {
                WorkItemMediaPlayerCard(
                    item = item,
                    project = project,
                    walletCandidates = walletCandidates,
                    nowMillis = nowMillis,
                    snap = snap,
                    isDone = isDone,
                    isRunning = isRunning,
                    readOnly = readOnly,
                    onStartOrPause = onStartOrPause,
                    onRewindPhase = onRewindPhase,
                    onAdvancePhase = onAdvancePhase,
                    onOpenProject = onOpenProject
                )

                if (item.notes.isNotBlank()) {
                    Text(
                        text = item.notes,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = scheduleLabel,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.testTag("detail_schedule_label")
                        )
                        DeadlineBadge(item.deadlineMillis, nowMillis, isDone)
                        if (item.isRecurring) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Repeat,
                                            contentDescription = null,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = item.recurrenceSummary(),
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    }
                                }
                                item.recurrenceBoundBadge()?.let { boundLabel ->
                                    MetaPill(
                                        icon = if (item.recurrenceSeriesFinished) Icons.Rounded.CheckCircle else Icons.Rounded.Repeat,
                                        text = boundLabel,
                                        containerColor = if (item.recurrenceSeriesFinished) {
                                            MaterialTheme.colorScheme.tertiaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f)
                                        },
                                        contentColor = if (item.recurrenceSeriesFinished) {
                                            MaterialTheme.colorScheme.onTertiaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSecondaryContainer
                                        },
                                        modifier = Modifier.testTag("detail_recurrence_bound_badge")
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (project != null) {
                        ProjectAccentBadge(
                            project = project,
                            onClick = onOpenProject?.let { open ->
                                {
                                    haptics.select()
                                    open()
                                }
                            },
                            modifier = Modifier.testTag("detail_project_badge")
                        )
                    } else {
                        InboxAccentBadge(
                            onClick = onOpenProject?.let { open ->
                                {
                                    haptics.select()
                                    open()
                                }
                            },
                            modifier = Modifier.testTag("detail_project_badge")
                        )
                    }
                    if (readOnly) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                        ) {
                            Text(
                                text = "Archived • Read-only",
                                style = MaterialTheme.typography.labelMedium,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                Text(
                    text = item.title,
                    style = MaterialTheme.typography.headlineMedium
                )

                if (item.notes.isNotBlank()) {
                    Text(
                        text = item.notes,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        val darkTheme = LocalIsDarkTheme.current
                        val mintTone = if (darkTheme) DarkMintTertiary else MintTertiary
                        val workAccent = project?.accent?.vibrantColor(darkTheme) ?: MaterialTheme.colorScheme.primary
                        val labelText = when {
                            isDone -> "Complete"
                            snap.overtimeSeconds > 0L -> "Overtime"
                            isBreak -> "Break ${snap.currentPeriodIndex}"
                            else -> "Work ${snap.currentPeriodIndex} of ${snap.totalWorkPeriods} • Remaining"
                        }
                        Text(
                            text = labelText,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isBreak) mintTone else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = when {
                                isDone -> "Completed"
                                snap.overtimeSeconds > 0L -> "+${TimeFormatting.formatDurationClock(snap.overtimeSeconds)}"
                                else -> TimeFormatting.formatDurationClock(snap.phaseRemainingSeconds)
                            },
                            style = CountdownCondensedLargeStyle
                        )
                        PomodoroTimelineStrip(
                            slots = snap.slots,
                            workAccent = workAccent
                        )
                        LinearWavyProgressIndicator(
                            progress = { snap.phaseFraction },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(10.dp),
                            color = if (isBreak) mintTone else workAccent,
                            trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            amplitude = { p -> if (isRunning && p > 0f && p < 1f) 1f else 0f }
                        )
                        Text(
                            text = scheduleLabel,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.testTag("detail_schedule_label")
                        )
                        DeadlineBadge(item.deadlineMillis, nowMillis, isDone)
                        if (item.isRecurring) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Repeat,
                                            contentDescription = null,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = item.recurrenceSummary(),
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    }
                                }
                                item.recurrenceBoundBadge()?.let { boundLabel ->
                                    MetaPill(
                                        icon = if (item.recurrenceSeriesFinished) Icons.Rounded.CheckCircle else Icons.Rounded.Repeat,
                                        text = boundLabel,
                                        containerColor = if (item.recurrenceSeriesFinished) {
                                            MaterialTheme.colorScheme.tertiaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f)
                                        },
                                        contentColor = if (item.recurrenceSeriesFinished) {
                                            MaterialTheme.colorScheme.onTertiaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSecondaryContainer
                                        },
                                        modifier = Modifier.testTag("detail_recurrence_bound_badge")
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (!isDone && !readOnly) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Task Progress", style = MaterialTheme.typography.titleSmall)
                        Text("${sliderProgress.roundToInt()}%", style = MaterialTheme.typography.titleSmall)
                    }
                    Slider(
                        value = sliderProgress,
                        onValueChange = { raw ->
                            sliderProgress = raw
                            val rounded = (raw / 5f).roundToInt() * 5
                            if (rounded != lastHapticPercent) {
                                lastHapticPercent = rounded
                                haptics.sliderStep()
                            }
                        },
                        onValueChangeFinished = {
                            onUpdateProgress(sliderProgress.roundToInt().toLong())
                        },
                        valueRange = 0f..100f
                    )
                }
            }

            if (item.statusEnum == WorkStatus.PAUSED && !readOnly && onResetSession != null) {
                PausedSessionContinueBar(
                    onContinueToday = { onContinueToday?.invoke() },
                    onMoveToTomorrow = { onMoveToTomorrow?.invoke() },
                    onResetSession = onResetSession,
                    showDateActions = onContinueToday != null && onMoveToTomorrow != null,
                    collapsible = false
                )
            }

            if (readOnly) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "This work item belongs to an archived project and is read-only. Unarchive the project to edit or run Pomodoro sessions.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            } else {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                if (!isDone) {
                    if (!mediaPlayerDetailView) {
                        val startInteraction = remember { MutableInteractionSource() }
                        Button(
                            onClick = {
                                haptics.confirm()
                                onStartOrPause()
                            },
                            shapes = ButtonDefaults.shapes(),
                            interactionSource = startInteraction,
                            modifier = Modifier
                                .height(48.dp)
                                .bouncyPressScale(startInteraction)
                        ) {
                            Icon(
                                imageVector = if (isRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = null
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(if (isRunning) "Pause" else "Start Work")
                        }

                        if (snap.previousSlot != null && onRewindPhase != null) {
                            val prevSlot = snap.previousSlot
                            FilledTonalButton(
                                onClick = {
                                    haptics.select()
                                    onRewindPhase()
                                },
                                shapes = ButtonDefaults.shapes(),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("detail_previous_period_button")
                            ) {
                                Icon(Icons.Rounded.SkipPrevious, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "Prev: ${prevSlot.label}",
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }

                        if (snap.nextSlot != null) {
                            FilledTonalButton(
                                onClick = {
                                    haptics.select()
                                    onAdvancePhase()
                                },
                                shapes = ButtonDefaults.shapes(),
                                modifier = Modifier.height(48.dp)
                            ) {
                                Icon(Icons.Rounded.SkipNext, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text(if (isBreak) "Skip Break" else "Next Period")
                            }
                        }
                    }

                    FilledTonalButton(
                        onClick = {
                            haptics.confirm()
                            onComplete()
                        },
                        shapes = ButtonDefaults.shapes(),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Complete")
                    }

                    OutlinedButton(
                        onClick = {
                            haptics.select()
                            onEdit()
                        },
                        shapes = ButtonDefaults.shapes(),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Icon(Icons.Rounded.Edit, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Edit")
                    }

                    if (onPinToHomeScreen != null) {
                        OutlinedButton(
                            onClick = {
                                haptics.select()
                                onPinToHomeScreen()
                            },
                            shapes = ButtonDefaults.shapes(),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("detail_pin_shortcut_button")
                        ) {
                            Icon(Icons.Rounded.AddToHomeScreen, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Add to home")
                        }
                    }

                    if (onWriteNfcTag != null) {
                        OutlinedButton(
                            onClick = {
                                haptics.select()
                                onWriteNfcTag()
                            },
                            shapes = ButtonDefaults.shapes(),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("detail_write_nfc_button")
                        ) {
                            Icon(Icons.Rounded.Nfc, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Write NFC")
                        }
                    }
                } else {
                    FilledTonalButton(
                        onClick = {
                            haptics.select()
                            onReopen()
                        },
                        shapes = ButtonDefaults.shapes(),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Reopen Task")
                    }
                }

                    OutlinedButton(
                        onClick = {
                            haptics.reject()
                            onDelete()
                        },
                        shapes = ButtonDefaults.shapes(),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        ),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Icon(Icons.Rounded.Delete, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Delete")
                    }
                }
            }
        }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DateTimePickerModal(
    initialMillis: Long,
    allowDateOnly: Boolean = false,
    onDismiss: () -> Unit,
    onConfirm: (millis: Long, hasTime: Boolean) -> Unit
) {
    val is24Hour = TimeFormatting.is24Hour(LocalContext.current)
    val initialCal = remember(initialMillis) {
        Calendar.getInstance().apply { timeInMillis = initialMillis }
    }
    val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
    val timePickerState = rememberTimePickerState(
        initialHour = initialCal.get(Calendar.HOUR_OF_DAY),
        initialMinute = initialCal.get(Calendar.MINUTE),
        is24Hour = is24Hour
    )
    var step by remember { mutableIntStateOf(0) }

    fun selectedDayEndOfDay(): Long {
        val selectedDateUtc = datePickerState.selectedDateMillis ?: initialMillis
        val utcCal = Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply {
            timeInMillis = selectedDateUtc
        }
        val localCal = Calendar.getInstance().apply {
            set(Calendar.YEAR, utcCal.get(Calendar.YEAR))
            set(Calendar.MONTH, utcCal.get(Calendar.MONTH))
            set(Calendar.DAY_OF_MONTH, utcCal.get(Calendar.DAY_OF_MONTH))
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 0)
        }
        return localCal.timeInMillis
    }

    if (step == 0) {
        DatePickerDialog(
            onDismissRequest = onDismiss,
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (allowDateOnly) {
                        TextButton(
                            onClick = { onConfirm(selectedDayEndOfDay(), false) },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Text("Day Only")
                        }
                    }
                    TextButton(
                        onClick = { step = 1 },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Text("Next: Time")
                    }
                }
            },
            dismissButton = {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Text("Cancel")
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    } else {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text("Select Time", style = MaterialTheme.typography.titleLarge) },
            text = { TimePicker(state = timePickerState) },
            confirmButton = {
                TextButton(
                    onClick = {
                        val selectedDateUtc = datePickerState.selectedDateMillis ?: initialMillis
                        val utcCal = Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply {
                            timeInMillis = selectedDateUtc
                        }
                        val localCal = Calendar.getInstance().apply {
                            set(Calendar.YEAR, utcCal.get(Calendar.YEAR))
                            set(Calendar.MONTH, utcCal.get(Calendar.MONTH))
                            set(Calendar.DAY_OF_MONTH, utcCal.get(Calendar.DAY_OF_MONTH))
                            set(Calendar.HOUR_OF_DAY, timePickerState.hour)
                            set(Calendar.MINUTE, timePickerState.minute)
                            set(Calendar.SECOND, 0)
                            set(Calendar.MILLISECOND, 0)
                        }
                        onConfirm(localCal.timeInMillis, true)
                    },
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Text("Confirm")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Text("Cancel")
                }
            }
        )
    }
}

private fun endOfDayPlusDays(daysToAdd: Int): Long {
    val cal = Calendar.getInstance().apply {
        add(Calendar.DAY_OF_YEAR, daysToAdd)
        set(Calendar.HOUR_OF_DAY, 23)
        set(Calendar.MINUTE, 59)
        set(Calendar.SECOND, 59)
        set(Calendar.MILLISECOND, 0)
    }
    return cal.timeInMillis
}

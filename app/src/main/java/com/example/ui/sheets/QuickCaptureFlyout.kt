package com.example.ui.sheets

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Notes
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.InputChip
import androidx.compose.material3.InputChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.example.data.Project
import com.example.data.WorkPriority
import com.example.nlp.AiCoreEnhanceOutcome
import com.example.nlp.AiCoreEnhancementState
import com.example.nlp.AiCoreTaskEnhancer
import com.example.shared.NlpParsedTask
import com.example.shared.OfflineNlpTaskParser
import com.example.shared.SharedRecurrenceEngine
import com.example.ui.DashboardData
import com.example.ui.TimeFormatting
import com.example.ui.components.rememberExpressiveHaptics
import com.example.ui.theme.LocalIsDarkTheme
import kotlinx.coroutines.delay
import java.util.Calendar
import kotlin.math.roundToInt

private const val MAX_QUICK_CAPTURE_TITLE_LENGTH = 100
private const val MAX_QUICK_CAPTURE_NOTES_LENGTH = 500

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickCaptureFlyoutSheet(
    data: DashboardData,
    nowMillis: Long,
    smartCaptureAiEnabled: Boolean,
    defaultWorkMinutes: Int,
    defaultBreakMinutes: Int,
    defaultWorkPeriods: Int,
    defaultProjectId: String? = null,
    onDismiss: () -> Unit,
    onQuickCreate: (parsed: NlpParsedTask, notes: String) -> Unit,
    onRefine: (WorkItemDraft) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        dragHandle = { BottomSheetDefaults.DragHandle() },
        modifier = Modifier.testTag("quick_capture_sheet")
    ) {
        QuickCaptureFlyoutContent(
            data = data,
            nowMillis = nowMillis,
            autoFocus = true,
            smartCaptureAiEnabled = smartCaptureAiEnabled,
            defaultWorkMinutes = defaultWorkMinutes,
            defaultBreakMinutes = defaultBreakMinutes,
            defaultWorkPeriods = defaultWorkPeriods,
            defaultProjectId = defaultProjectId,
            onQuickCreate = { parsed, notes ->
                onQuickCreate(parsed, notes)
                onDismiss()
            },
            onRefine = { draft ->
                onDismiss()
                onRefine(draft)
            },
            onRequestClose = onDismiss
        )
    }
}

@Composable
internal fun QuickCaptureFlyoutContent(
    data: DashboardData,
    nowMillis: Long,
    autoFocus: Boolean = false,
    smartCaptureAiEnabled: Boolean = true,
    defaultWorkMinutes: Int = 25,
    defaultBreakMinutes: Int = 5,
    defaultWorkPeriods: Int = 2,
    defaultProjectId: String? = null,
    onQuickCreate: (parsed: NlpParsedTask, notes: String) -> Unit,
    onRefine: (WorkItemDraft) -> Unit,
    onRequestClose: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val darkTheme = LocalIsDarkTheme.current
    val is24Hour = TimeFormatting.is24Hour(context)
    val haptics = rememberExpressiveHaptics()
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val titleFocusRequester = remember { FocusRequester() }

    var inputValue by remember { mutableStateOf(TextFieldValue("")) }
    var notesText by remember { mutableStateOf("") }
    var showNotesField by remember { mutableStateOf(false) }
    var isFocused by remember { mutableStateOf(false) }
    var textLayoutResult by remember { mutableStateOf<TextLayoutResult?>(null) }

    var aiEnhanced by remember { mutableStateOf<NlpParsedTask?>(null) }
    var aiStatusLabel by remember { mutableStateOf<String?>(null) }
    var aiStatusProminent by remember { mutableStateOf(false) }

    // Manual chip overrides (persist cleanly over live keystrokes)
    var manualProjectId by remember(defaultProjectId) { mutableStateOf(defaultProjectId) }
    var manualSuggestedProjectName by remember { mutableStateOf<String?>(null) }
    var suppressParsedProject by remember { mutableStateOf(false) }

    var manualScheduleMillis by remember { mutableStateOf<Long?>(null) }
    var manualScheduleHasTime by remember { mutableStateOf(false) }
    var suppressParsedSchedule by remember { mutableStateOf(false) }

    var manualDeadlineMillis by remember { mutableStateOf<Long?>(null) }
    var manualDeadlineHasTime by remember { mutableStateOf(false) }
    var suppressParsedDeadline by remember { mutableStateOf(false) }

    var manualPriority by remember { mutableStateOf<String?>(null) }
    var manualPomodoro by remember { mutableStateOf<Pair<Long, Long>?>(null) } // periods to mins
    var manualRecurrence by remember { mutableStateOf<Triple<String, Long, Long>?>(null) }
    var suppressParsedRecurrence by remember { mutableStateOf(false) }

    // Dropdown & modal states
    var showDateMenu by remember { mutableStateOf(false) }
    var showDueMenu by remember { mutableStateOf(false) }
    var showPriorityMenu by remember { mutableStateOf(false) }
    var showDurationMenu by remember { mutableStateOf(false) }
    var showProjectMenu by remember { mutableStateOf(false) }
    var showRepeatMenu by remember { mutableStateOf(false) }
    var customPickerTarget by remember { mutableStateOf<String?>(null) } // "SCHEDULE" | "DEADLINE"

    LaunchedEffect(autoFocus) {
        if (autoFocus) {
            titleFocusRequester.requestFocus()
            keyboardController?.show()
        }
    }

    val rawInput = inputValue.text
    LaunchedEffect(rawInput) {
        if (rawInput.isBlank()) {
            aiEnhanced = null
            aiStatusLabel = null
            aiStatusProminent = false
        }
    }

    val offlineParsed = remember(rawInput, data.projects, nowMillis) {
        AiCoreTaskEnhancer.parseInstant(
            input = rawInput,
            projects = data.projects,
            nowMillis = nowMillis
        )
    }

    LaunchedEffect(rawInput, data.projects, smartCaptureAiEnabled) {
        aiEnhanced = null
        aiStatusLabel = null
        aiStatusProminent = false
        val trimmed = rawInput.trim()
        if (trimmed.length >= 6) {
            if (!smartCaptureAiEnabled) {
                aiStatusLabel = "Local NLP"
                return@LaunchedEffect
            }
            delay(450L)
            aiStatusLabel = "AI reading…"
            val snapshotOffline = AiCoreTaskEnhancer.parseInstant(trimmed, data.projects, nowMillis)
            val outcome: AiCoreEnhanceOutcome = AiCoreTaskEnhancer.enhanceWithAiCoreOutcome(
                rawInput = trimmed,
                projects = data.projects,
                offlineResult = snapshotOffline,
                nowMillis = nowMillis,
                enabled = true
            )
            when (outcome.state) {
                AiCoreEnhancementState.ENHANCED -> {
                    aiEnhanced = outcome.parsedTask
                    aiStatusLabel = "AI refined"
                    aiStatusProminent = true
                }
                AiCoreEnhancementState.NO_CHANGES -> {
                    aiStatusLabel = "AICore ready"
                    aiStatusProminent = false
                }
                AiCoreEnhancementState.TIMED_OUT,
                AiCoreEnhancementState.UNAVAILABLE -> {
                    aiStatusLabel = "Local NLP"
                    aiStatusProminent = false
                }
            }
        }
    }

    val defaultBreaksForPeriods = (defaultWorkPeriods - 1).coerceIn(0, defaultWorkPeriods)
    val baseParsed = aiEnhanced?.takeIf { smartCaptureAiEnabled && it.rawInput == rawInput.trim() } ?: offlineParsed

    val resolvedProjectId: String? = when {
        manualProjectId != null -> manualProjectId
        manualSuggestedProjectName != null -> null
        suppressParsedProject -> null
        else -> baseParsed.matchedProjectId
    }
    val resolvedSuggestedProject: String? = when {
        manualProjectId != null -> null
        manualSuggestedProjectName != null -> manualSuggestedProjectName
        suppressParsedProject -> null
        else -> baseParsed.suggestedProjectName
    }
    val resolvedScheduleMillis: Long = when {
        manualScheduleMillis != null -> manualScheduleMillis ?: 0L
        suppressParsedSchedule -> 0L
        else -> baseParsed.scheduledStartMillis
    }
    val resolvedScheduleHasTime: Boolean = when {
        manualScheduleMillis != null -> manualScheduleHasTime
        suppressParsedSchedule -> false
        else -> baseParsed.scheduleHasTime
    }
    val resolvedDeadlineMillis: Long = when {
        manualDeadlineMillis != null -> manualDeadlineMillis ?: 0L
        suppressParsedDeadline -> 0L
        else -> baseParsed.deadlineMillis
    }
    val resolvedDeadlineHasTime: Boolean = when {
        manualDeadlineMillis != null -> manualDeadlineHasTime
        suppressParsedDeadline -> false
        else -> baseParsed.deadlineHasTime
    }
    val resolvedPriority: String = manualPriority ?: baseParsed.priority
    val resolvedPriorityExplicit: Boolean = manualPriority != null || baseParsed.priorityExplicit

    val resolvedPomodoroPeriods: Long = manualPomodoro?.first
        ?: if (baseParsed.durationExplicit) baseParsed.pomodoroWorkPeriods else defaultWorkPeriods.toLong()
    val resolvedPomodoroMinutes: Long = manualPomodoro?.second
        ?: if (baseParsed.durationExplicit) baseParsed.pomodoroWorkMinutes else defaultWorkMinutes.toLong()
    val resolvedBreakMinutes: Long = if (manualPomodoro == null && baseParsed.durationExplicit) {
        baseParsed.pomodoroBreakMinutes
    } else {
        defaultBreakMinutes.toLong()
    }
    val resolvedBreakCount: Long = if (manualPomodoro == null && baseParsed.durationExplicit) {
        baseParsed.pomodoroBreakCount
    } else {
        (resolvedPomodoroPeriods - 1L).coerceAtLeast(0L)
    }

    val resolvedRecurrenceType: String = when {
        manualRecurrence != null -> manualRecurrence!!.first
        suppressParsedRecurrence -> SharedRecurrenceEngine.RECURRENCE_NONE
        else -> baseParsed.recurrenceType
    }
    val resolvedRecurrenceDaysMask: Long = when {
        manualRecurrence != null -> manualRecurrence!!.second
        suppressParsedRecurrence -> 0L
        else -> baseParsed.recurrenceDaysMask
    }
    val resolvedRecurrenceInterval: Long = when {
        manualRecurrence != null -> manualRecurrence!!.third
        suppressParsedRecurrence -> 1L
        else -> baseParsed.recurrenceIntervalDays
    }

    val activeParsed = baseParsed.copy(
        matchedProjectId = resolvedProjectId,
        suggestedProjectName = resolvedSuggestedProject,
        priority = resolvedPriority,
        priorityExplicit = resolvedPriorityExplicit,
        scheduledStartMillis = resolvedScheduleMillis,
        scheduleHasTime = resolvedScheduleHasTime,
        deadlineMillis = resolvedDeadlineMillis,
        deadlineHasTime = resolvedDeadlineHasTime,
        pomodoroWorkPeriods = resolvedPomodoroPeriods,
        pomodoroWorkMinutes = resolvedPomodoroMinutes,
        pomodoroBreakCount = resolvedBreakCount,
        pomodoroBreakMinutes = resolvedBreakMinutes,
        durationExplicit = manualPomodoro != null || baseParsed.durationExplicit,
        recurrenceType = resolvedRecurrenceType,
        recurrenceDaysMask = resolvedRecurrenceDaysMask,
        recurrenceIntervalDays = resolvedRecurrenceInterval,
        recurrenceMaxCount = if (suppressParsedRecurrence || manualRecurrence != null) 0L else baseParsed.recurrenceMaxCount,
        recurrenceEndAfterDays = if (suppressParsedRecurrence || manualRecurrence != null) 0L else baseParsed.recurrenceEndAfterDays,
        recurrenceEndAnchorMillis = if (suppressParsedRecurrence || manualRecurrence != null) 0L else baseParsed.recurrenceEndAnchorMillis
    )

    val titleLength = activeParsed.title.length
    val isTitleOverLimit = titleLength > MAX_QUICK_CAPTURE_TITLE_LENGTH
    val canSubmit = activeParsed.title.isNotBlank() && !isTitleOverLimit

    val submitTask: () -> Unit = {
        if (canSubmit) {
            haptics.confirm()
            onQuickCreate(activeParsed, notesText.trim())
            inputValue = TextFieldValue("")
            notesText = ""
            showNotesField = false
            aiEnhanced = null
        }
    }

    val hashtagQuery = remember(inputValue.text, inputValue.selection) {
        OfflineNlpTaskParser.detectHashtagQueryAtCursor(
            text = inputValue.text,
            cursorIndex = inputValue.selection.start
        )
    }

    val matchingProjects = remember(hashtagQuery, data.projects) {
        if (hashtagQuery == null) {
            emptyList()
        } else {
            val needle = hashtagQuery.query.trim().lowercase()
            data.projects.filter { proj ->
                needle.isEmpty() || proj.name.lowercase().contains(needle)
            }.take(6)
        }
    }

    fun applyHashtagProjectChoice(projectId: String?, suggestedName: String?) {
        val activeQuery = hashtagQuery ?: return
        val before = inputValue.text.substring(0, activeQuery.hashIndex)
        val after = inputValue.text.substring(activeQuery.endIndex)
        val joined = (before + after).replace(Regex("""\s{2,}"""), " ").trimStart()
        val newCursor = before.trimEnd().length.coerceIn(0, joined.length)
        inputValue = TextFieldValue(
            text = joined,
            selection = TextRange(newCursor)
        )
        manualProjectId = projectId
        manualSuggestedProjectName = suggestedName
        suppressParsedProject = false
        haptics.select()
    }

    BackHandler(enabled = isFocused) {
        focusManager.clearFocus(force = true)
        keyboardController?.hide()
        onRequestClose()
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .imePadding()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp)
            .padding(bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Lean Header Status Row (only when AI chip or Refine shortcut is helpful)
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
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "Quick Capture",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                aiStatusLabel?.let { statusText ->
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (aiStatusProminent) {
                            MaterialTheme.colorScheme.tertiaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHighest
                        },
                        contentColor = if (aiStatusProminent) {
                            MaterialTheme.colorScheme.onTertiaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.testTag("quick_capture_ai_status_chip")
                    ) {
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (rawInput.isNotEmpty() || isFocused) {
                    Text(
                        text = "$titleLength / $MAX_QUICK_CAPTURE_TITLE_LENGTH",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isTitleOverLimit) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier
                            .padding(end = 4.dp)
                            .testTag("quick_capture_char_counter")
                    )
                }
                IconButton(
                    onClick = {
                        haptics.select()
                        onRefine(
                            WorkItemDraft(
                                projectId = activeParsed.matchedProjectId,
                                suggestedProjectName = activeParsed.suggestedProjectName,
                                title = activeParsed.title,
                                notes = notesText.trim(),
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
                        )
                    },
                    modifier = Modifier
                        .size(40.dp)
                        .testTag("quick_capture_refine_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = "Open full editor",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        // Task Title Text Field + Anchored Cursor '#' Project Autocomplete Popup
        Box(modifier = Modifier.fillMaxWidth()) {
            BasicTextField(
                value = inputValue,
                onValueChange = { next ->
                    val cleaned = next.text.replace("\n", "")
                    inputValue = if (cleaned.length == next.text.length) {
                        next
                    } else {
                        next.copy(text = cleaned)
                    }
                },
                onTextLayout = { textLayoutResult = it },
                textStyle = MaterialTheme.typography.titleMedium.copy(
                    color = MaterialTheme.colorScheme.onSurface
                ),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { submitTask() }),
                maxLines = 3,
                decorationBox = { innerTextField ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(modifier = Modifier.weight(1f)) {
                            if (inputValue.text.isEmpty()) {
                                Text(
                                    text = "Task name",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
                                )
                            }
                            innerTextField()
                        }
                        if (inputValue.text.isNotEmpty()) {
                            IconButton(
                                onClick = { inputValue = TextFieldValue("") },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Clear input",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(titleFocusRequester)
                    .onFocusChanged { isFocused = it.isFocused }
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
                                    focusManager.clearFocus(force = true)
                                    keyboardController?.hide()
                                    onRequestClose()
                                }
                                true
                            }
                            isEnter && !keyEvent.isShiftPressed && !keyEvent.isCtrlPressed && !keyEvent.isAltPressed -> {
                                if (keyEvent.type == KeyEventType.KeyDown) {
                                    submitTask()
                                }
                                true
                            }
                            else -> false
                        }
                    }
                    .testTag("quick_capture_input")
            )

            // Cursor-anchored '#' Project Mention Popup (non-focusable so typing continues uninterrupted)
            if (hashtagQuery != null) {
                val layout = textLayoutResult
                val cursorRect = if (layout != null && layout.layoutInput.text.isNotEmpty()) {
                    val safeIndex = hashtagQuery.hashIndex.coerceIn(0, layout.layoutInput.text.length)
                    layout.getCursorRect(safeIndex)
                } else {
                    null
                }
                val offsetX = (cursorRect?.left?.roundToInt() ?: 0).coerceAtLeast(0)
                val offsetY = ((cursorRect?.bottom?.roundToInt() ?: with(density) { 28.dp.roundToPx() }) + with(density) { 4.dp.roundToPx() })
                val showInboxMatch = hashtagQuery.query.isBlank() ||
                    SharedRecurrenceEngine.INBOX_DISPLAY_NAME.lowercase().contains(hashtagQuery.query.lowercase())
                val exactProjectExists = data.projects.any {
                    it.name.equals(hashtagQuery.query.trim(), ignoreCase = true)
                } || hashtagQuery.query.equals("inbox", ignoreCase = true)

                Popup(
                    alignment = Alignment.TopStart,
                    offset = IntOffset(offsetX, offsetY),
                    properties = PopupProperties(focusable = false)
                ) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                        shadowElevation = 8.dp,
                        tonalElevation = 4.dp,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .widthIn(min = 190.dp, max = 270.dp)
                            .heightIn(max = 220.dp)
                            .testTag("quick_capture_hashtag_popup")
                    ) {
                        Column(
                            modifier = Modifier
                                .verticalScroll(rememberScrollState())
                                .padding(vertical = 4.dp)
                        ) {
                            if (showInboxMatch) {
                                HashtagProjectOptionRow(
                                    label = SharedRecurrenceEngine.INBOX_DISPLAY_NAME,
                                    dotColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    isInbox = true,
                                    onClick = {
                                        applyHashtagProjectChoice(
                                            projectId = SharedRecurrenceEngine.INBOX_PROJECT_ID,
                                            suggestedName = null
                                        )
                                    },
                                    modifier = Modifier.testTag("hashtag_option_inbox")
                                )
                            }
                            matchingProjects.forEach { proj ->
                                HashtagProjectOptionRow(
                                    label = proj.name,
                                    dotColor = proj.accent.vibrantColor(darkTheme),
                                    isInbox = false,
                                    onClick = {
                                        applyHashtagProjectChoice(
                                            projectId = proj.id,
                                            suggestedName = null
                                        )
                                    },
                                    modifier = Modifier.testTag("hashtag_option_${proj.id}")
                                )
                            }
                            if (hashtagQuery.query.isNotBlank() && !exactProjectExists) {
                                HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
                                HashtagProjectOptionRow(
                                    label = "Create #${hashtagQuery.query}",
                                    dotColor = MaterialTheme.colorScheme.primary,
                                    isInbox = false,
                                    onClick = {
                                        applyHashtagProjectChoice(
                                            projectId = null,
                                            suggestedName = hashtagQuery.query.trim()
                                        )
                                    },
                                    modifier = Modifier.testTag("hashtag_option_create")
                                )
                            }
                        }
                    }
                }
            }
        }

        // Optional Description / Notes box toggled by '+' chip
        AnimatedVisibility(visible = showNotesField) {
            BasicTextField(
                value = notesText,
                onValueChange = { if (it.length <= MAX_QUICK_CAPTURE_NOTES_LENGTH) notesText = it },
                textStyle = MaterialTheme.typography.bodyMedium.copy(
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                ),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                maxLines = 3,
                decorationBox = { inner ->
                    Box(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                        if (notesText.isEmpty()) {
                            Text(
                                text = "Description",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                            )
                        }
                        inner()
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("quick_capture_notes_input")
            )
        }

        if (isTitleOverLimit) {
            Text(
                text = "Title exceeds $MAX_QUICK_CAPTURE_TITLE_LENGTH characters",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.error
            )
        }

        // Todoist-inspired always-visible scrollable strip of chips + trailing Send action
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState())
                    .testTag("quick_capture_chips_row"),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // 1. '+' Description Toggle Chip
                InputChip(
                    selected = showNotesField || notesText.isNotBlank(),
                    onClick = {
                        haptics.select()
                        showNotesField = !showNotesField
                    },
                    label = {
                        Icon(
                            imageVector = if (notesText.isNotBlank()) Icons.AutoMirrored.Rounded.Notes else Icons.Rounded.Add,
                            contentDescription = "Add description",
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    modifier = Modifier.testTag("quick_capture_notes_chip")
                )

                // 2. Date ('When I Want to Work') Chip + Natural-Language Preset Menu + Custom DateTimePickerModal
                Box {
                    val hasSchedule = activeParsed.scheduledStartMillis > 0L
                    val scheduleLabel = if (hasSchedule) {
                        formatPresetFriendlyDate(
                            millis = activeParsed.scheduledStartMillis,
                            hasTime = activeParsed.scheduleHasTime,
                            nowMillis = nowMillis,
                            is24Hour = is24Hour
                        )
                    } else {
                        "Date"
                    }
                    InputChip(
                        selected = hasSchedule,
                        onClick = {
                            haptics.select()
                            showDateMenu = true
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.CalendarToday,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = { Text(scheduleLabel, maxLines = 1) },
                        modifier = Modifier.testTag("quick_capture_date_chip")
                    )
                    DropdownMenu(
                        expanded = showDateMenu,
                        onDismissRequest = { showDateMenu = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Today") },
                            onClick = {
                                showDateMenu = false
                                manualScheduleMillis = quickEndOfDayOffset(0, nowMillis)
                                manualScheduleHasTime = false
                                suppressParsedSchedule = false
                            },
                            modifier = Modifier.testTag("quick_capture_date_preset_today")
                        )
                        DropdownMenuItem(
                            text = { Text("Tomorrow") },
                            onClick = {
                                showDateMenu = false
                                manualScheduleMillis = quickEndOfDayOffset(1, nowMillis)
                                manualScheduleHasTime = false
                                suppressParsedSchedule = false
                            },
                            modifier = Modifier.testTag("quick_capture_date_preset_tomorrow")
                        )
                        DropdownMenuItem(
                            text = { Text("This weekend") },
                            onClick = {
                                showDateMenu = false
                                manualScheduleMillis = nextWeekendEndOfDay(nowMillis)
                                manualScheduleHasTime = false
                                suppressParsedSchedule = false
                            },
                            modifier = Modifier.testTag("quick_capture_date_preset_weekend")
                        )
                        DropdownMenuItem(
                            text = { Text("Next week") },
                            onClick = {
                                showDateMenu = false
                                manualScheduleMillis = nextWeekMondayEndOfDay(nowMillis)
                                manualScheduleHasTime = false
                                suppressParsedSchedule = false
                            },
                            modifier = Modifier.testTag("quick_capture_date_preset_next_week")
                        )
                        if (hasSchedule) {
                            DropdownMenuItem(
                                text = { Text("No date") },
                                onClick = {
                                    showDateMenu = false
                                    manualScheduleMillis = 0L
                                    manualScheduleHasTime = false
                                    suppressParsedSchedule = true
                                },
                                modifier = Modifier.testTag("quick_capture_date_preset_clear")
                            )
                        }
                        HorizontalDivider()
                        DropdownMenuItem(
                            text = { Text("Custom…") },
                            onClick = {
                                showDateMenu = false
                                customPickerTarget = "SCHEDULE"
                            },
                            modifier = Modifier.testTag("quick_capture_date_preset_custom")
                        )
                    }
                }

                // 3. Priority Chip
                Box {
                    val prioEnum = WorkPriority.safeValueOf(activeParsed.priority)
                    val prioColor = when (prioEnum) {
                        WorkPriority.HIGH -> MaterialTheme.colorScheme.error
                        WorkPriority.LOW -> MaterialTheme.colorScheme.tertiary
                        WorkPriority.MEDIUM -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    InputChip(
                        selected = activeParsed.priorityExplicit,
                        onClick = {
                            haptics.select()
                            showPriorityMenu = true
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Flag,
                                contentDescription = null,
                                tint = prioColor,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = {
                            Text(
                                text = if (activeParsed.priorityExplicit) prioEnum.label else "Priority",
                                maxLines = 1
                            )
                        },
                        modifier = Modifier.testTag("quick_capture_priority_chip")
                    )
                    DropdownMenu(
                        expanded = showPriorityMenu,
                        onDismissRequest = { showPriorityMenu = false }
                    ) {
                        WorkPriority.entries.forEach { p ->
                            DropdownMenuItem(
                                text = { Text(p.label) },
                                trailingIcon = if (activeParsed.priority == p.name) {
                                    { Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                } else null,
                                onClick = {
                                    showPriorityMenu = false
                                    manualPriority = p.name
                                }
                            )
                        }
                    }
                }

                // 4. Due Date (Firm Deadline) Chip
                Box {
                    val hasDue = activeParsed.deadlineMillis > 0L
                    val dueLabel = if (hasDue) {
                        "Due ${formatPresetFriendlyDate(activeParsed.deadlineMillis, activeParsed.deadlineHasTime, nowMillis, is24Hour)}"
                    } else {
                        "Due"
                    }
                    InputChip(
                        selected = hasDue,
                        onClick = {
                            haptics.select()
                            showDueMenu = true
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Event,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = { Text(dueLabel, maxLines = 1) },
                        modifier = Modifier.testTag("quick_capture_deadline_chip")
                    )
                    DropdownMenu(
                        expanded = showDueMenu,
                        onDismissRequest = { showDueMenu = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Due today") },
                            onClick = {
                                showDueMenu = false
                                manualDeadlineMillis = quickEndOfDayOffset(0, nowMillis)
                                manualDeadlineHasTime = false
                                suppressParsedDeadline = false
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Due tomorrow") },
                            onClick = {
                                showDueMenu = false
                                manualDeadlineMillis = quickEndOfDayOffset(1, nowMillis)
                                manualDeadlineHasTime = false
                                suppressParsedDeadline = false
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Due this weekend") },
                            onClick = {
                                showDueMenu = false
                                manualDeadlineMillis = nextWeekendEndOfDay(nowMillis)
                                manualDeadlineHasTime = false
                                suppressParsedDeadline = false
                            }
                        )
                        if (hasDue) {
                            DropdownMenuItem(
                                text = { Text("No due date") },
                                onClick = {
                                    showDueMenu = false
                                    manualDeadlineMillis = 0L
                                    manualDeadlineHasTime = false
                                    suppressParsedDeadline = true
                                }
                            )
                        }
                        HorizontalDivider()
                        DropdownMenuItem(
                            text = { Text("Custom…") },
                            onClick = {
                                showDueMenu = false
                                customPickerTarget = "DEADLINE"
                            }
                        )
                    }
                }

                // 5. Pomodoro Timing Chip
                Box {
                    InputChip(
                        selected = activeParsed.durationExplicit,
                        onClick = {
                            haptics.select()
                            showDurationMenu = true
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Timer,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = { Text("${activeParsed.pomodoroWorkPeriods}×${activeParsed.pomodoroWorkMinutes}m", maxLines = 1) },
                        modifier = Modifier.testTag("quick_capture_duration_chip")
                    )
                    DropdownMenu(
                        expanded = showDurationMenu,
                        onDismissRequest = { showDurationMenu = false }
                    ) {
                        listOf(1L to 25L, 2L to 25L, 3L to 25L, 1L to 45L, 4L to 25L).forEach { (p, m) ->
                            DropdownMenuItem(
                                text = { Text("${p}×${m}m") },
                                onClick = {
                                    showDurationMenu = false
                                    manualPomodoro = p to m
                                }
                            )
                        }
                        HorizontalDivider()
                        DropdownMenuItem(
                            text = { Text("Default (${defaultWorkPeriods}×${defaultWorkMinutes}m)") },
                            onClick = {
                                showDurationMenu = false
                                manualPomodoro = null
                            }
                        )
                    }
                }

                // 6. Project Chip
                Box {
                    val matchedProj = activeParsed.matchedProjectId?.takeIf { it.isNotBlank() }?.let { data.projectFor(it) }
                    val isInbox = activeParsed.matchedProjectId == SharedRecurrenceEngine.INBOX_PROJECT_ID
                    val projectLabel = when {
                        matchedProj != null -> "#${matchedProj.name}"
                        isInbox -> "#${SharedRecurrenceEngine.INBOX_DISPLAY_NAME}"
                        !activeParsed.suggestedProjectName.isNullOrBlank() -> "+#${activeParsed.suggestedProjectName}"
                        else -> "Project"
                    }
                    InputChip(
                        selected = matchedProj != null || isInbox || !activeParsed.suggestedProjectName.isNullOrBlank(),
                        onClick = {
                            haptics.select()
                            showProjectMenu = true
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = when {
                                    isInbox -> Icons.Rounded.Inbox
                                    matchedProj != null -> Icons.Rounded.Folder
                                    else -> Icons.Rounded.Tag
                                },
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = { Text(projectLabel, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        modifier = Modifier.testTag("quick_capture_project_chip")
                    )
                    DropdownMenu(
                        expanded = showProjectMenu,
                        onDismissRequest = { showProjectMenu = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text(SharedRecurrenceEngine.INBOX_DISPLAY_NAME) },
                            leadingIcon = { Icon(Icons.Rounded.Inbox, contentDescription = null, modifier = Modifier.size(18.dp)) },
                            onClick = {
                                showProjectMenu = false
                                manualProjectId = SharedRecurrenceEngine.INBOX_PROJECT_ID
                                manualSuggestedProjectName = null
                                suppressParsedProject = false
                            }
                        )
                        data.projects.forEach { proj ->
                            DropdownMenuItem(
                                text = { Text(proj.name) },
                                leadingIcon = {
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .clip(CircleShape)
                                            .background(proj.accent.vibrantColor(darkTheme))
                                    )
                                },
                                onClick = {
                                    showProjectMenu = false
                                    manualProjectId = proj.id
                                    manualSuggestedProjectName = null
                                    suppressParsedProject = false
                                }
                            )
                        }
                    }
                }

                // 7. Repeat Chip
                Box {
                    val isRecurring = SharedRecurrenceEngine.isRecurring(
                        activeParsed.recurrenceType,
                        activeParsed.recurrenceDaysMask,
                        activeParsed.recurrenceIntervalDays
                    )
                    val repeatLabel = if (isRecurring) {
                        SharedRecurrenceEngine.formatSummaryLabel(
                            activeParsed.recurrenceType,
                            activeParsed.recurrenceDaysMask,
                            activeParsed.recurrenceIntervalDays
                        )
                    } else {
                        "Repeat"
                    }
                    InputChip(
                        selected = isRecurring,
                        onClick = {
                            haptics.select()
                            showRepeatMenu = true
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Repeat,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = { Text(repeatLabel, maxLines = 1) },
                        modifier = Modifier.testTag("quick_capture_repeat_chip")
                    )
                    DropdownMenu(
                        expanded = showRepeatMenu,
                        onDismissRequest = { showRepeatMenu = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("No repeat") },
                            onClick = {
                                showRepeatMenu = false
                                manualRecurrence = null
                                suppressParsedRecurrence = true
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Every day") },
                            onClick = {
                                showRepeatMenu = false
                                manualRecurrence = Triple(SharedRecurrenceEngine.RECURRENCE_INTERVAL_DAYS, 0L, 1L)
                                suppressParsedRecurrence = false
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Weekdays") },
                            onClick = {
                                showRepeatMenu = false
                                manualRecurrence = Triple(SharedRecurrenceEngine.RECURRENCE_WEEKLY_DAYS, SharedRecurrenceEngine.WEEKDAYS_MASK, 1L)
                                suppressParsedRecurrence = false
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Weekly") },
                            onClick = {
                                showRepeatMenu = false
                                manualRecurrence = Triple(SharedRecurrenceEngine.RECURRENCE_INTERVAL_DAYS, 0L, 7L)
                                suppressParsedRecurrence = false
                            }
                        )
                    }
                }
            }

            // Pinned Submit Button matching Todoist's trailing send square
            FilledIconButton(
                onClick = submitTask,
                enabled = canSubmit,
                shape = RoundedCornerShape(14.dp),
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                ),
                modifier = Modifier
                    .size(44.dp)
                    .testTag("quick_capture_add_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Send,
                    contentDescription = "Add task",
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }

    if (customPickerTarget != null) {
        val initial = when (customPickerTarget) {
            "DEADLINE" -> activeParsed.deadlineMillis.takeIf { it > 0L } ?: quickEndOfDayOffset(1, nowMillis)
            else -> activeParsed.scheduledStartMillis.takeIf { it > 0L } ?: quickEndOfDayOffset(0, nowMillis)
        }
        DateTimePickerModal(
            initialMillis = initial,
            allowDateOnly = true,
            onDismiss = { customPickerTarget = null },
            onConfirm = { pickedMillis, hasTime ->
                if (customPickerTarget == "DEADLINE") {
                    manualDeadlineMillis = pickedMillis
                    manualDeadlineHasTime = hasTime
                    suppressParsedDeadline = false
                } else {
                    manualScheduleMillis = pickedMillis
                    manualScheduleHasTime = hasTime
                    suppressParsedSchedule = false
                }
                customPickerTarget = null
            }
        )
    }
}

@Composable
private fun HashtagProjectOptionRow(
    label: String,
    dotColor: androidx.compose.ui.graphics.Color,
    isInbox: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (isInbox) {
            Icon(
                imageVector = Icons.Rounded.Inbox,
                contentDescription = null,
                tint = dotColor,
                modifier = Modifier.size(16.dp)
            )
        } else {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private fun quickEndOfDayOffset(daysOffset: Int, nowMillis: Long): Long {
    val cal = Calendar.getInstance().apply {
        timeInMillis = nowMillis
        add(Calendar.DAY_OF_YEAR, daysOffset)
        set(Calendar.HOUR_OF_DAY, 23)
        set(Calendar.MINUTE, 59)
        set(Calendar.SECOND, 59)
        set(Calendar.MILLISECOND, 0)
    }
    return cal.timeInMillis
}

private fun nextWeekendEndOfDay(nowMillis: Long): Long {
    val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
    val dow = cal.get(Calendar.DAY_OF_WEEK)
    val daysUntilSat = when (dow) {
        Calendar.SATURDAY -> 7
        Calendar.SUNDAY -> 6
        else -> (Calendar.SATURDAY - dow + 7) % 7
    }
    return quickEndOfDayOffset(daysUntilSat, nowMillis)
}

private fun nextWeekMondayEndOfDay(nowMillis: Long): Long {
    val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
    val dow = cal.get(Calendar.DAY_OF_WEEK)
    var daysUntilMon = (Calendar.MONDAY - dow + 7) % 7
    if (daysUntilMon == 0) daysUntilMon = 7
    return quickEndOfDayOffset(daysUntilMon, nowMillis)
}

private fun formatPresetFriendlyDate(
    millis: Long,
    hasTime: Boolean,
    nowMillis: Long,
    is24Hour: Boolean
): String {
    val rel = TimeFormatting.formatRelativeDay(millis, nowMillis)
    if (rel == "Today" || rel == "Tomorrow") {
        return if (hasTime) {
            "$rel, ${TimeFormatting.formatTimeOnly(millis, is24Hour)}"
        } else {
            rel
        }
    }
    return TimeFormatting.formatDateTime(
        millis = millis,
        hasTime = hasTime,
        is24Hour = is24Hour
    )
}

package com.example.ui.sheets

import android.os.Build
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.core.view.WindowCompat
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
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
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
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import com.example.data.WorkPriority
import com.example.nlp.AiCoreEnhanceOutcome
import com.example.nlp.AiCoreEnhancementState
import com.example.nlp.AiCoreTaskEnhancer
import com.example.shared.NlpHighlightSpan
import com.example.shared.NlpParsedTask
import com.example.shared.NlpTokenCategory
import com.example.shared.OfflineNlpTaskParser
import com.example.shared.SharedRecurrenceEngine
import com.example.shared.SharedTimeFormatting
import com.example.ui.DashboardData
import com.example.ui.TimeFormatting
import com.example.ui.components.LocalSheetFocusTracker
import com.example.ui.components.RegisterWindowEscapeHandler
import com.example.ui.components.SheetFocusTracker
import com.example.ui.components.rememberExpressiveHaptics
import com.example.ui.components.trackSheetTextFocus
import com.example.ui.theme.LocalIsDarkTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private const val MAX_QUICK_CAPTURE_TITLE_LENGTH = 100
private const val MAX_QUICK_CAPTURE_NOTES_LENGTH = 500

internal fun shouldStartMouseChipDrag(totalDxPx: Float, touchSlopPx: Float): Boolean =
    kotlin.math.abs(totalDxPx) > touchSlopPx.coerceAtLeast(1f)

private enum class QuickCapturePopup {
    DATE,
    PRIORITY,
    DEADLINE,
    DURATION,
    PROJECT,
    REPEAT
}

@Composable
fun QuickCaptureFlyoutSheet(
    data: DashboardData,
    nowMillis: Long,
    smartCaptureAiEnabled: Boolean,
    defaultWorkMinutes: Int,
    defaultBreakMinutes: Int,
    defaultWorkPeriods: Int,
    defaultProjectId: String? = null,
    defaultDateIsToday: Boolean = false,
    onDismiss: () -> Unit,
    onQuickCreate: (parsed: NlpParsedTask, notes: String) -> Unit,
    onRefine: (WorkItemDraft) -> Unit
) {
    val backProgress = remember { Animatable(0f) }
    val handleDragY = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val dismissThresholdPx = with(density) { 96.dp.toPx() }
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusTracker = remember { SheetFocusTracker() }

    PredictiveBackHandler { progressFlow ->
        try {
            progressFlow.collect { event ->
                backProgress.snapTo(event.progress.coerceIn(0f, 1f))
            }
            backProgress.snapTo(0f)
            onDismiss()
        } catch (_: CancellationException) {
            try {
                backProgress.animateTo(0f, animationSpec = spring(dampingRatio = 0.85f, stiffness = 420f))
            } finally {
                backProgress.snapTo(0f)
            }
        }
    }

    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }

    val backdropInteraction = remember { MutableInteractionSource() }
    val progress = backProgress.value
    val dragOffset = handleDragY.value.coerceAtLeast(0f)
    val dragFraction = (dragOffset / (dismissThresholdPx * 2f)).coerceIn(0f, 1f)
    val combinedProgress = (progress + dragFraction).coerceIn(0f, 1f)

    // Hosted directly inside the main activity's edge-to-edge root window so the sheet surface
    // flows seamlessly behind the 3-button navigation bar in both light and dark modes when the
    // keyboard is minimized, and lifts flush above the keyboard via imePadding().
    CompositionLocalProvider(LocalSheetFocusTracker provides focusTracker) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.BottomCenter
        ) {
            val scrimAlpha = (0.36f * (1f - combinedProgress * 0.85f)).coerceIn(0f, 0.36f)
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(Color.Black.copy(alpha = scrimAlpha))
                    .clickable(
                        interactionSource = backdropInteraction,
                        indication = null,
                        onClickLabel = "Dismiss quick add",
                        onClick = onDismiss
                    )
            )
            AnimatedVisibility(
                visible = visible,
                enter = fadeIn(animationSpec = tween(durationMillis = 120)) +
                    slideInVertically(animationSpec = tween(durationMillis = 180)) { it / 3 },
                exit = fadeOut(animationSpec = tween(durationMillis = 90)) +
                    slideOutVertically(animationSpec = tween(durationMillis = 140)) { it / 3 },
                modifier = Modifier
                    .imePadding()
                    .consumeWindowInsets(WindowInsets.ime)
                    .graphicsLayer {
                        translationY = size.height * 0.42f * progress + dragOffset
                        val scale = 1f - 0.04f * progress
                        scaleX = scale
                        scaleY = scale
                    }
            ) {
                Surface(
                    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    tonalElevation = 6.dp,
                    shadowElevation = 16.dp,
                    modifier = Modifier
                        .widthIn(max = 680.dp)
                        .fillMaxWidth()
                        .testTag("quick_capture_sheet")
                ) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        // Sibling absorber behind the content column blocks empty-space taps from
                        // leaking to the backdrop without intercepting horizontal chip-row drags.
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .pointerInput(Unit) {
                                    awaitPointerEventScope {
                                        while (true) {
                                            awaitPointerEvent().changes.forEach { it.consume() }
                                        }
                                    }
                                }
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .navigationBarsPadding()
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .pointerHoverIcon(PointerIcon.Hand)
                                    .pointerInput(dismissThresholdPx) {
                                        detectVerticalDragGestures(
                                            onVerticalDrag = { change, dragAmount ->
                                                change.consume()
                                                scope.launch {
                                                    val next = (handleDragY.value + dragAmount).coerceAtLeast(0f)
                                                    handleDragY.snapTo(next)
                                                }
                                            },
                                            onDragEnd = {
                                                if (handleDragY.value > dismissThresholdPx) {
                                                    focusManager.clearFocus(force = true)
                                                    keyboardController?.hide()
                                                    onDismiss()
                                                } else {
                                                    scope.launch {
                                                        handleDragY.animateTo(
                                                            0f,
                                                            spring(dampingRatio = 0.78f, stiffness = 460f)
                                                        )
                                                    }
                                                }
                                            },
                                            onDragCancel = {
                                                scope.launch {
                                                    handleDragY.animateTo(
                                                        0f,
                                                        spring(dampingRatio = 0.78f, stiffness = 460f)
                                                    )
                                                }
                                            }
                                        )
                                    }
                                    .testTag("quick_capture_drag_handle"),
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(width = 36.dp, height = 4.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f))
                                )
                            }
                            QuickCaptureFlyoutContent(
                                data = data,
                                nowMillis = nowMillis,
                                autoFocus = true,
                                smartCaptureAiEnabled = smartCaptureAiEnabled,
                                defaultWorkMinutes = defaultWorkMinutes,
                                defaultBreakMinutes = defaultBreakMinutes,
                                defaultWorkPeriods = defaultWorkPeriods,
                                defaultProjectId = defaultProjectId,
                                defaultDateIsToday = defaultDateIsToday,
                                handleWindowEscape = true,
                                onQuickCreate = { parsed, notes ->
                                    onQuickCreate(parsed, notes)
                                },
                                onRefine = { draft ->
                                    focusManager.clearFocus(force = true)
                                    keyboardController?.hide()
                                    onDismiss()
                                    onRefine(draft)
                                },
                                onRequestClose = onDismiss
                            )
                        }
                    }
                }
            }
        }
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
    defaultDateIsToday: Boolean = false,
    handleWindowEscape: Boolean = false,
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

    var inputValue by androidx.compose.runtime.saveable.rememberSaveable(stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue(""))
    }
    var notesText by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("") }
    var showNotesField by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    var isFocused by remember { mutableStateOf(false) }
    var textLayoutResult by remember { mutableStateOf<TextLayoutResult?>(null) }

    var aiEnhanced by remember { mutableStateOf<NlpParsedTask?>(null) }
    var addedFeedbackNonce by remember { mutableIntStateOf(0) }
    var showAddedHint by remember { mutableStateOf(false) }

    // Fallback overrides only used when explicitly needed (e.g. caller defaultProjectId or >1y custom dates)
    var fallbackProjectId by androidx.compose.runtime.saveable.rememberSaveable(defaultProjectId) {
        mutableStateOf(defaultProjectId)
    }
    var manualScheduleFallbackMillis by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf<Long?>(null) }
    var manualScheduleFallbackHasTime by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    var manualDeadlineFallbackMillis by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf<Long?>(null) }
    var manualDeadlineFallbackHasTime by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }

    // Non-destructive NLP dismissal: keeps words like "today" intact in the text field when dismissed.
    var scheduleDismissed by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    var dismissedScheduleToken by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf<String?>(null) }
    var deadlineDismissed by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    var dismissedDeadlineToken by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf<String?>(null) }

    // Unified single floating popup state (chips OR '#' mention picker) anchored ABOVE the composer
    var activeChipPopup by remember { mutableStateOf<QuickCapturePopup?>(null) }
    var customPickerTarget by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf<String?>(null) } // "SCHEDULE" | "DEADLINE"

    LaunchedEffect(autoFocus) {
        if (autoFocus) {
            titleFocusRequester.requestFocus()
            keyboardController?.show()
        }
    }

    val rawInput = inputValue.text
    LaunchedEffect(addedFeedbackNonce) {
        if (addedFeedbackNonce > 0) {
            showAddedHint = true
            delay(1400L)
            showAddedHint = false
        }
    }

    LaunchedEffect(rawInput) {
        if (rawInput.isBlank()) {
            aiEnhanced = null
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
        val trimmed = rawInput.trim()
        if (trimmed.length >= 6 && smartCaptureAiEnabled) {
            delay(450L)
            val snapshotOffline = AiCoreTaskEnhancer.parseInstant(trimmed, data.projects, nowMillis)
            val outcome: AiCoreEnhanceOutcome = AiCoreTaskEnhancer.enhanceWithAiCoreOutcome(
                rawInput = trimmed,
                projects = data.projects,
                offlineResult = snapshotOffline,
                nowMillis = nowMillis,
                enabled = true
            )
            if (outcome.state == AiCoreEnhancementState.ENHANCED) {
                aiEnhanced = outcome.parsedTask
            }
        }
    }

    val baseParsed = aiEnhanced?.takeIf { smartCaptureAiEnabled && it.rawInput == rawInput.trim() } ?: offlineParsed

    val resolvedProjectId: String? = when {
        baseParsed.matchedProjectId != null -> baseParsed.matchedProjectId
        baseParsed.suggestedProjectName != null -> null
        fallbackProjectId != null -> fallbackProjectId
        else -> SharedRecurrenceEngine.INBOX_PROJECT_ID
    }
    val resolvedSuggestedProject: String? = when {
        baseParsed.matchedProjectId != null -> null
        baseParsed.suggestedProjectName != null -> baseParsed.suggestedProjectName
        else -> null
    }
    val isScheduleTokenSuppressed = remember(
        offlineParsed.highlightSpans,
        rawInput,
        scheduleDismissed,
        dismissedScheduleToken
    ) {
        if (!scheduleDismissed) return@remember false
        val token = dismissedScheduleToken ?: return@remember true
        val matched = offlineParsed.highlightSpans.firstOrNull { it.category == NlpTokenCategory.SCHEDULE }
            ?: return@remember true
        val safeStart = matched.start.coerceIn(0, rawInput.length)
        val safeEnd = matched.endExclusive.coerceIn(safeStart, rawInput.length)
        rawInput.substring(safeStart, safeEnd).equals(token, ignoreCase = true)
    }

    val isDeadlineTokenSuppressed = remember(
        offlineParsed.highlightSpans,
        rawInput,
        deadlineDismissed,
        dismissedDeadlineToken
    ) {
        if (!deadlineDismissed) return@remember false
        val token = dismissedDeadlineToken ?: return@remember true
        val matched = offlineParsed.highlightSpans.firstOrNull { it.category == NlpTokenCategory.DEADLINE }
            ?: return@remember true
        val safeStart = matched.start.coerceIn(0, rawInput.length)
        val safeEnd = matched.endExclusive.coerceIn(safeStart, rawInput.length)
        rawInput.substring(safeStart, safeEnd).equals(token, ignoreCase = true)
    }

    val defaultTodayMillis = remember(defaultDateIsToday, nowMillis / 60_000L) {
        if (defaultDateIsToday) SharedTimeFormatting.endOfDayForMillis(nowMillis) else 0L
    }

    val resolvedScheduleMillis: Long = when {
        manualScheduleFallbackMillis != null -> manualScheduleFallbackMillis ?: 0L
        isScheduleTokenSuppressed -> 0L
        baseParsed.scheduledStartMillis > 0L -> baseParsed.scheduledStartMillis
        else -> defaultTodayMillis
    }
    val resolvedScheduleHasTime: Boolean = when {
        manualScheduleFallbackMillis != null -> manualScheduleFallbackHasTime
        isScheduleTokenSuppressed -> false
        baseParsed.scheduledStartMillis > 0L -> baseParsed.scheduleHasTime
        else -> false
    }
    val resolvedDeadlineMillis: Long = when {
        manualDeadlineFallbackMillis != null -> manualDeadlineFallbackMillis ?: 0L
        isDeadlineTokenSuppressed -> 0L
        else -> baseParsed.deadlineMillis
    }
    val resolvedDeadlineHasTime: Boolean = when {
        manualDeadlineFallbackMillis != null -> manualDeadlineFallbackHasTime
        isDeadlineTokenSuppressed -> false
        else -> baseParsed.deadlineHasTime
    }
    val resolvedPomodoroPeriods: Long = if (baseParsed.durationExplicit) {
        baseParsed.pomodoroWorkPeriods
    } else {
        defaultWorkPeriods.toLong()
    }
    val resolvedPomodoroMinutes: Long = if (baseParsed.durationExplicit) {
        baseParsed.pomodoroWorkMinutes
    } else {
        defaultWorkMinutes.toLong()
    }
    val resolvedBreakMinutes: Long = if (baseParsed.durationExplicit) {
        baseParsed.pomodoroBreakMinutes
    } else {
        defaultBreakMinutes.toLong()
    }
    val resolvedBreakCount: Long = if (baseParsed.durationExplicit) {
        baseParsed.pomodoroBreakCount
    } else {
        (resolvedPomodoroPeriods - 1L).coerceAtLeast(0L)
    }

    val activeHighlightSpans = remember(
        offlineParsed.highlightSpans,
        isScheduleTokenSuppressed,
        isDeadlineTokenSuppressed
    ) {
        offlineParsed.highlightSpans.filterNot { span ->
            (span.category == NlpTokenCategory.SCHEDULE && isScheduleTokenSuppressed) ||
                (span.category == NlpTokenCategory.DEADLINE && isDeadlineTokenSuppressed)
        }
    }

    val resolvedTitle = remember(
        rawInput,
        baseParsed.title,
        activeHighlightSpans,
        isScheduleTokenSuppressed,
        isDeadlineTokenSuppressed
    ) {
        if (!isScheduleTokenSuppressed && !isDeadlineTokenSuppressed) {
            baseParsed.title
        } else {
            stripOnlyActiveHighlightSpans(rawInput, activeHighlightSpans).ifBlank { baseParsed.title }
        }
    }

    val activeParsed = baseParsed.copy(
        title = resolvedTitle,
        matchedProjectId = resolvedProjectId,
        suggestedProjectName = resolvedSuggestedProject,
        scheduledStartMillis = resolvedScheduleMillis,
        scheduleHasTime = resolvedScheduleHasTime,
        deadlineMillis = resolvedDeadlineMillis,
        deadlineHasTime = resolvedDeadlineHasTime,
        pomodoroWorkPeriods = resolvedPomodoroPeriods,
        pomodoroWorkMinutes = resolvedPomodoroMinutes,
        pomodoroBreakCount = resolvedBreakCount,
        pomodoroBreakMinutes = resolvedBreakMinutes
    )

    val titleLength = activeParsed.title.length
    val isTitleOverLimit = titleLength > MAX_QUICK_CAPTURE_TITLE_LENGTH
    val canSubmit = activeParsed.title.isNotBlank() && !isTitleOverLimit

    val submitTask: () -> Unit = {
        if (canSubmit) {
            haptics.confirm()
            activeChipPopup = null
            onQuickCreate(activeParsed, notesText.trim())
            inputValue = TextFieldValue("")
            notesText = ""
            showNotesField = false
            aiEnhanced = null
            manualScheduleFallbackMillis = null
            manualDeadlineFallbackMillis = null
            scheduleDismissed = false
            dismissedScheduleToken = null
            deadlineDismissed = false
            dismissedDeadlineToken = null
            fallbackProjectId = defaultProjectId
            addedFeedbackNonce++
            titleFocusRequester.requestFocus()
            keyboardController?.show()
        }
    }

    val hashtagQuery = remember(inputValue.text, inputValue.selection) {
        OfflineNlpTaskParser.detectHashtagQueryAtCursor(
            text = inputValue.text,
            cursorIndex = inputValue.selection.start
        )
    }

    fun applyCategoryToken(category: NlpTokenCategory, tokenText: String?) {
        // Non-destructive dismissal: suppress parsed date/deadline token without erasing user words.
        if (tokenText == null && (category == NlpTokenCategory.SCHEDULE || category == NlpTokenCategory.DEADLINE)) {
            val matched = offlineParsed.highlightSpans.firstOrNull { it.category == category }
            val capturedToken = matched?.let {
                val safeStart = it.start.coerceIn(0, inputValue.text.length)
                val safeEnd = it.endExclusive.coerceIn(safeStart, inputValue.text.length)
                inputValue.text.substring(safeStart, safeEnd)
            }
            if (category == NlpTokenCategory.SCHEDULE) {
                scheduleDismissed = true
                dismissedScheduleToken = capturedToken
                manualScheduleFallbackMillis = null
            } else {
                deadlineDismissed = true
                dismissedDeadlineToken = capturedToken
                manualDeadlineFallbackMillis = null
            }
            titleFocusRequester.requestFocus()
            keyboardController?.show()
            haptics.select()
            return
        }

        if (category == NlpTokenCategory.SCHEDULE) {
            scheduleDismissed = false
            dismissedScheduleToken = null
        } else if (category == NlpTokenCategory.DEADLINE) {
            deadlineDismissed = false
            dismissedDeadlineToken = null
        }
        inputValue = replaceOrInsertCategoryToken(
            currentText = inputValue.text,
            spans = activeHighlightSpans,
            category = category,
            replacementToken = tokenText
        )
        if (category == NlpTokenCategory.SCHEDULE) {
            manualScheduleFallbackMillis = null
        } else if (category == NlpTokenCategory.DEADLINE) {
            manualDeadlineFallbackMillis = null
        } else if (category == NlpTokenCategory.PROJECT) {
            fallbackProjectId = defaultProjectId
        }
        titleFocusRequester.requestFocus()
        keyboardController?.show()
        haptics.select()
    }

    fun applyHashtagProjectChoice(projectId: String?, suggestedName: String?, displayName: String?) {
        val activeQuery = hashtagQuery
        val replacement = when {
            projectId == SharedRecurrenceEngine.INBOX_PROJECT_ID -> "#inbox"
            displayName != null -> canonicalProjectHashtag(displayName)
            suggestedName != null -> "#${suggestedName.trim().replace(Regex("[^A-Za-z0-9_-]"), "")}"
            else -> null
        }
        if (activeQuery != null && replacement != null) {
            val before = inputValue.text.substring(0, activeQuery.hashIndex)
            val after = inputValue.text.substring(activeQuery.endIndex)
            val rawJoined = "$before$replacement ${after.trimStart()}"
            val normalized = rawJoined.replace(Regex("""\s{2,}"""), " ")
            val targetPos = (before.length + replacement.length + 1).coerceIn(0, normalized.length)
            inputValue = TextFieldValue(text = normalized, selection = TextRange(targetPos))
            fallbackProjectId = projectId
            titleFocusRequester.requestFocus()
            keyboardController?.show()
            haptics.select()
        } else {
            applyCategoryToken(NlpTokenCategory.PROJECT, replacement)
        }
        activeChipPopup = null
    }

    // Solid, borderless tonal highlight fills with crisp contrast
    val schedulePillBg = MaterialTheme.colorScheme.primaryContainer
    val schedulePillFg = MaterialTheme.colorScheme.onPrimaryContainer
    val deadlinePillBg = MaterialTheme.colorScheme.errorContainer
    val deadlinePillFg = MaterialTheme.colorScheme.onErrorContainer
    val projectPillBg = MaterialTheme.colorScheme.tertiaryContainer
    val projectPillFg = MaterialTheme.colorScheme.onTertiaryContainer
    val priorityPillBg = MaterialTheme.colorScheme.errorContainer
    val priorityPillFg = MaterialTheme.colorScheme.onErrorContainer
    val metaPillBg = MaterialTheme.colorScheme.secondaryContainer
    val metaPillFg = MaterialTheme.colorScheme.onSecondaryContainer

    fun pillColorsFor(category: NlpTokenCategory): Pair<Color, Color> = when (category) {
        NlpTokenCategory.SCHEDULE -> schedulePillBg to schedulePillFg
        NlpTokenCategory.DEADLINE -> deadlinePillBg to deadlinePillFg
        NlpTokenCategory.PROJECT -> projectPillBg to projectPillFg
        NlpTokenCategory.PRIORITY -> priorityPillBg to priorityPillFg
        NlpTokenCategory.DURATION,
        NlpTokenCategory.RECURRENCE -> metaPillBg to metaPillFg
    }

    val inlineHighlightVisualTransformation = remember(
        activeHighlightSpans,
        schedulePillFg,
        deadlinePillFg,
        projectPillFg,
        priorityPillFg,
        metaPillFg
    ) {
        VisualTransformation { text ->
            val len = text.length
            if (len == 0 || activeHighlightSpans.isEmpty()) {
                return@VisualTransformation TransformedText(text, OffsetMapping.Identity)
            }
            val builder = AnnotatedString.Builder(text)
            for (span in activeHighlightSpans) {
                val s = span.start.coerceIn(0, len)
                val e = span.endExclusive.coerceIn(s, len)
                if (s < e) {
                    val (_, fg) = pillColorsFor(span.category)
                    builder.addStyle(
                        SpanStyle(
                            color = fg,
                            fontWeight = FontWeight.SemiBold
                        ),
                        start = s,
                        end = e
                    )
                }
            }
            TransformedText(builder.toAnnotatedString(), OffsetMapping.Identity)
        }
    }

    val sheetFocusTracker = LocalSheetFocusTracker.current
    var notesFocused by remember { mutableStateOf(false) }

    RegisterWindowEscapeHandler(
        enabled = handleWindowEscape,
        hasInnerPopup = { activeChipPopup != null || customPickerTarget != null },
        hasFocusedTextInput = { sheetFocusTracker?.hasFocusedTextInput == true || isFocused || notesFocused },
        onCloseInnerPopup = {
            activeChipPopup = null
            customPickerTarget = null
        },
        onClearTextFocus = {
            focusManager.clearFocus(force = true)
            keyboardController?.hide()
        },
        onDismiss = onRequestClose
    )

    BackHandler(enabled = activeChipPopup != null || isFocused || notesFocused) {
        if (activeChipPopup != null) {
            activeChipPopup = null
        } else {
            focusManager.clearFocus(force = true)
            keyboardController?.hide()
            onRequestClose()
        }
    }

    // Outer composer Column; unified upward-anchored Popup attaches directly to this whole composer!
    Box(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Fixed-height Header Row (prevents vertical height jump when typing char #1)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 40.dp),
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
                        text = "Quick add",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    AnimatedVisibility(
                        visible = showAddedHint,
                        enter = fadeIn(tween(140)),
                        exit = fadeOut(tween(220))
                    ) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.tertiaryContainer,
                            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.testTag("quick_capture_added_hint")
                        ) {
                            Text(
                                text = "Added",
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
                            activeChipPopup = null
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

            // Task Title Text Field with Todoist-style inline highlighted token pills
            BasicTextField(
                value = inputValue,
                onValueChange = { next ->
                    val cleaned = next.text.replace("\n", "")
                    inputValue = if (cleaned.length == next.text.length) {
                        next
                    } else {
                        next.copy(text = cleaned)
                    }
                    if (cleaned.isEmpty()) {
                        manualScheduleFallbackMillis = null
                        manualDeadlineFallbackMillis = null
                    }
                },
                onTextLayout = { textLayoutResult = it },
                visualTransformation = inlineHighlightVisualTransformation,
                textStyle = MaterialTheme.typography.titleMedium.copy(
                    color = MaterialTheme.colorScheme.onSurface,
                    lineHeight = 28.sp,
                    lineHeightStyle = LineHeightStyle(
                        alignment = LineHeightStyle.Alignment.Center,
                        trim = LineHeightStyle.Trim.None
                    )
                ),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { submitTask() }),
                maxLines = 3,
                decorationBox = { innerTextField ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 46.dp)
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .padding(vertical = 2.dp)
                                .drawBehind {
                                    val layout = textLayoutResult ?: return@drawBehind
                                    val fullText = layout.layoutInput.text
                                    val len = fullText.length
                                    if (len == 0 || activeHighlightSpans.isEmpty()) return@drawBehind
                                    val desiredPadX = 2.5.dp.toPx()
                                    val minGapPx = 1.5.dp.toPx()
                                    val minLeftEdgePx = -1.dp.toPx()
                                    val insetY = 1.dp.toPx()
                                    val corner = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                                    val highlightedChar = BooleanArray(len)
                                    for (sp in activeHighlightSpans) {
                                        val hs = sp.start.coerceIn(0, len)
                                        val he = sp.endExclusive.coerceIn(hs, len)
                                        for (idx in hs until he) {
                                            if (!fullText[idx].isWhitespace()) {
                                                highlightedChar[idx] = true
                                            }
                                        }
                                    }
                                    for (span in activeHighlightSpans) {
                                        val s = span.start.coerceIn(0, len)
                                        val e = span.endExclusive.coerceIn(s, len)
                                        if (s >= e) continue
                                        val (pillBg, _) = pillColorsFor(span.category)
                                        val startLine = layout.getLineForOffset(s)
                                        val endLine = layout.getLineForOffset((e - 1).coerceAtLeast(s))
                                        for (line in startLine..endLine) {
                                            val rowStart = layout.getLineStart(line)
                                            val rowEnd = layout.getLineEnd(line, visibleEnd = true).coerceAtMost(len)
                                            var segStart = if (line == startLine) s else rowStart
                                            var segEnd = if (line == endLine) e else rowEnd
                                            while (segStart < segEnd && fullText[segStart].isWhitespace()) segStart++
                                            while (segEnd > segStart && fullText[segEnd - 1].isWhitespace()) segEnd--
                                            if (segStart >= segEnd) continue
                                            val firstBox = layout.getBoundingBox(segStart.coerceIn(0, len - 1))
                                            val lastBox = layout.getBoundingBox((segEnd - 1).coerceIn(segStart, len - 1))
                                            val rawLeft = minOf(firstBox.left, lastBox.left)
                                            val rawRight = maxOf(firstBox.right, lastBox.right)

                                            var prevIdx = segStart - 1
                                            while (prevIdx >= rowStart && fullText[prevIdx].isWhitespace()) prevIdx--
                                            val prevCharRight = if (prevIdx >= rowStart) layout.getBoundingBox(prevIdx).right else null
                                            val prevIsHighlighted = prevIdx >= rowStart && highlightedChar[prevIdx]

                                            var nextIdx = segEnd
                                            while (nextIdx < rowEnd && fullText[nextIdx].isWhitespace()) nextIdx++
                                            val nextCharLeft = if (nextIdx < rowEnd) layout.getBoundingBox(nextIdx).left else null
                                            val nextIsHighlighted = nextIdx < rowEnd && highlightedChar[nextIdx]

                                            val (left, right) = clampHighlightHorizontalPads(
                                                rawLeft = rawLeft,
                                                rawRight = rawRight,
                                                prevCharRight = prevCharRight,
                                                prevIsHighlighted = prevIsHighlighted,
                                                nextCharLeft = nextCharLeft,
                                                nextIsHighlighted = nextIsHighlighted,
                                                desiredPadPx = desiredPadX,
                                                minGapPx = minGapPx,
                                                minLeftEdgePx = minLeftEdgePx
                                            )
                                            val top = layout.getLineTop(line) + insetY
                                            val bottom = layout.getLineBottom(line) - insetY
                                            if (right > left && bottom > top) {
                                                drawRoundRect(
                                                    color = pillBg,
                                                    topLeft = Offset(left, top),
                                                    size = Size(right - left, bottom - top),
                                                    cornerRadius = corner
                                                )
                                            }
                                        }
                                    }
                                }
                        ) {
                            if (inputValue.text.isEmpty()) {
                                Text(
                                    text = "Task name",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        lineHeight = 28.sp,
                                        lineHeightStyle = LineHeightStyle(
                                            alignment = LineHeightStyle.Alignment.Center,
                                            trim = LineHeightStyle.Trim.None
                                        )
                                    ),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
                                )
                            }
                            innerTextField()
                        }
                        // Persistent 36dp trailing slot so height never jumps on character #1
                        Box(
                            modifier = Modifier.size(36.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            if (inputValue.text.isNotEmpty()) {
                                IconButton(
                                    onClick = {
                                        inputValue = TextFieldValue("")
                                        manualScheduleFallbackMillis = null
                                        manualDeadlineFallbackMillis = null
                                        fallbackProjectId = defaultProjectId
                                        activeChipPopup = null
                                    },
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
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(titleFocusRequester)
                    .trackSheetTextFocus()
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
                                if (keyEvent.type == KeyEventType.KeyDown &&
                                    keyEvent.nativeKeyEvent.repeatCount == 0
                                ) {
                                    if (activeChipPopup != null) {
                                        activeChipPopup = null
                                    } else {
                                        focusManager.clearFocus(force = true)
                                        keyboardController?.hide()
                                    }
                                }
                                keyEvent.type == KeyEventType.KeyDown || keyEvent.type == KeyEventType.KeyUp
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
                        .trackSheetTextFocus()
                        .onFocusChanged { notesFocused = it.isFocused }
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

            // Always-visible scrollable strip of chips + pinned Send button
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val chipsScrollState = rememberScrollState()
                val wheelStepPx = with(density) { 48.dp.toPx() }
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .pointerHoverIcon(PointerIcon.Hand)
                        .pointerInput(chipsScrollState, wheelStepPx) {
                            awaitPointerEventScope {
                                var activeMousePointerId: Long? = null
                                var startX = 0f
                                var dragging = false
                                while (true) {
                                    val event = awaitPointerEvent(PointerEventPass.Initial)
                                    when (event.type) {
                                        PointerEventType.Scroll -> {
                                            val change = event.changes.firstOrNull()
                                            if (change != null) {
                                                val delta = change.scrollDelta
                                                val raw = if (kotlin.math.abs(delta.x) > 0.001f) delta.x else delta.y
                                                if (kotlin.math.abs(raw) > 0.001f) {
                                                    val consumed = chipsScrollState.dispatchRawDelta(raw * wheelStepPx)
                                                    if (kotlin.math.abs(consumed) > 0.01f) {
                                                        change.consume()
                                                    }
                                                }
                                            }
                                        }
                                        PointerEventType.Press -> {
                                            val change = event.changes.firstOrNull { it.pressed && it.type == PointerType.Mouse }
                                            if (change != null && event.buttons.isPrimaryPressed) {
                                                activeMousePointerId = change.id.value
                                                startX = change.position.x
                                                dragging = false
                                            }
                                        }
                                        PointerEventType.Move -> {
                                            val pointerId = activeMousePointerId
                                            if (pointerId != null) {
                                                val change = event.changes.firstOrNull { it.id.value == pointerId }
                                                if (change == null || !change.pressed) {
                                                    activeMousePointerId = null
                                                    dragging = false
                                                } else {
                                                    val totalDx = change.position.x - startX
                                                    if (!dragging && shouldStartMouseChipDrag(totalDx, viewConfiguration.touchSlop)) {
                                                        dragging = true
                                                    }
                                                    if (dragging) {
                                                        val stepDx = change.position.x - change.previousPosition.x
                                                        if (kotlin.math.abs(stepDx) > 0.01f) {
                                                            chipsScrollState.dispatchRawDelta(-stepDx)
                                                        }
                                                        change.consume()
                                                    }
                                                }
                                            }
                                        }
                                        PointerEventType.Release -> {
                                            val pointerId = activeMousePointerId
                                            if (pointerId != null) {
                                                val change = event.changes.firstOrNull { it.id.value == pointerId }
                                                if (change == null || !change.pressed) {
                                                    if (dragging) {
                                                        change?.consume()
                                                    }
                                                    activeMousePointerId = null
                                                    dragging = false
                                                }
                                            }
                                        }
                                        else -> Unit
                                    }
                                }
                            }
                        }
                        .horizontalScroll(chipsScrollState)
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

                    // 2. Date ('When I Want to Work') Chip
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
                        selected = hasSchedule || activeChipPopup == QuickCapturePopup.DATE,
                        onClick = {
                            haptics.select()
                            activeChipPopup = if (activeChipPopup == QuickCapturePopup.DATE) null else QuickCapturePopup.DATE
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

                    // 3. Priority Chip
                    val prioEnum = WorkPriority.safeValueOf(activeParsed.priority)
                    val prioColor = when (prioEnum) {
                        WorkPriority.HIGH -> MaterialTheme.colorScheme.error
                        WorkPriority.LOW -> MaterialTheme.colorScheme.tertiary
                        WorkPriority.MEDIUM -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    InputChip(
                        selected = activeParsed.priorityExplicit || activeChipPopup == QuickCapturePopup.PRIORITY,
                        onClick = {
                            haptics.select()
                            activeChipPopup = if (activeChipPopup == QuickCapturePopup.PRIORITY) null else QuickCapturePopup.PRIORITY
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

                    // 4. Due Date (Firm Deadline) Chip
                    val hasDue = activeParsed.deadlineMillis > 0L
                    val dueLabel = if (hasDue) {
                        "Due ${formatPresetFriendlyDate(activeParsed.deadlineMillis, activeParsed.deadlineHasTime, nowMillis, is24Hour)}"
                    } else {
                        "Due"
                    }
                    InputChip(
                        selected = hasDue || activeChipPopup == QuickCapturePopup.DEADLINE,
                        onClick = {
                            haptics.select()
                            activeChipPopup = if (activeChipPopup == QuickCapturePopup.DEADLINE) null else QuickCapturePopup.DEADLINE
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

                    // 5. Pomodoro Timing Chip
                    InputChip(
                        selected = activeParsed.durationExplicit || activeChipPopup == QuickCapturePopup.DURATION,
                        onClick = {
                            haptics.select()
                            activeChipPopup = if (activeChipPopup == QuickCapturePopup.DURATION) null else QuickCapturePopup.DURATION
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

                    // 6. Project Chip (defaults to #Inbox)
                    val matchedProj = activeParsed.matchedProjectId?.takeIf { it.isNotBlank() }?.let { data.projectFor(it) }
                    val isInbox = activeParsed.matchedProjectId == SharedRecurrenceEngine.INBOX_PROJECT_ID ||
                        (matchedProj == null && activeParsed.suggestedProjectName.isNullOrBlank())
                    val projectLabel = when {
                        matchedProj != null -> "#${matchedProj.name}"
                        !activeParsed.suggestedProjectName.isNullOrBlank() -> "+#${activeParsed.suggestedProjectName}"
                        else -> "#${SharedRecurrenceEngine.INBOX_DISPLAY_NAME}"
                    }
                    InputChip(
                        selected = matchedProj != null || isInbox || !activeParsed.suggestedProjectName.isNullOrBlank() ||
                            activeChipPopup == QuickCapturePopup.PROJECT,
                        onClick = {
                            haptics.select()
                            activeChipPopup = if (activeChipPopup == QuickCapturePopup.PROJECT) null else QuickCapturePopup.PROJECT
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

                    // 7. Repeat Chip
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
                        selected = isRecurring || activeChipPopup == QuickCapturePopup.REPEAT,
                        onClick = {
                            haptics.select()
                            activeChipPopup = if (activeChipPopup == QuickCapturePopup.REPEAT) null else QuickCapturePopup.REPEAT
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

        // Single non-focusable upward-anchored floating popup shared across '#' mentions and ALL chips.
        // Never steals input focus or dismisses the keyboard, and never covers the text field!
        val showProjectFromHashtag = hashtagQuery != null && activeChipPopup == null
        val popupMode = when {
            activeChipPopup != null -> activeChipPopup
            showProjectFromHashtag -> QuickCapturePopup.PROJECT
            else -> null
        }

        if (popupMode != null) {
            val gapPx = with(density) { 8.dp.roundToPx() }
            val horizPx = with(density) { 16.dp.roundToPx() }
            val positionProvider = remember(gapPx, horizPx) {
                QuickCaptureFloatingMenuPositionProvider(
                    horizontalOffsetPx = horizPx,
                    verticalGapPx = gapPx
                )
            }
            Popup(
                popupPositionProvider = positionProvider,
                onDismissRequest = {
                    if (activeChipPopup != null) {
                        activeChipPopup = null
                    }
                },
                properties = PopupProperties(
                    focusable = false,
                    dismissOnBackPress = false,
                    dismissOnClickOutside = activeChipPopup != null
                )
            ) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    shadowElevation = 10.dp,
                    tonalElevation = 6.dp,
                    modifier = Modifier
                        .widthIn(min = 220.dp, max = 300.dp)
                        .heightIn(max = 280.dp)
                        .testTag(
                            if (popupMode == QuickCapturePopup.PROJECT) {
                                "quick_capture_hashtag_popup"
                            } else {
                                "quick_capture_chip_popup"
                            }
                        )
                ) {
                    when (popupMode) {
                        QuickCapturePopup.PROJECT -> {
                            val needle = hashtagQuery?.query?.trim()?.lowercase(Locale.US).orEmpty()
                            val showInbox = needle.isEmpty() ||
                                SharedRecurrenceEngine.INBOX_DISPLAY_NAME.lowercase(Locale.US).contains(needle)
                            val filteredProjects = remember(needle, data.projects) {
                                data.projects.filter { proj ->
                                    needle.isEmpty() || proj.name.lowercase(Locale.US).contains(needle)
                                }
                            }
                            val exactExists = data.projects.any {
                                it.name.equals(hashtagQuery?.query?.trim().orEmpty(), ignoreCase = true)
                            } || needle == "inbox"

                            Column(modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = "Projects",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                )
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                Column(
                                    modifier = Modifier
                                        .heightIn(max = 236.dp)
                                        .verticalScroll(rememberScrollState())
                                        .padding(vertical = 4.dp)
                                ) {
                                    if (showInbox) {
                                        val selectedInbox = activeParsed.matchedProjectId == SharedRecurrenceEngine.INBOX_PROJECT_ID
                                        QuickCapturePopupOptionRow(
                                            label = SharedRecurrenceEngine.INBOX_DISPLAY_NAME,
                                            isSelected = selectedInbox,
                                            leading = {
                                                Icon(
                                                    imageVector = Icons.Rounded.Inbox,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            },
                                            onClick = {
                                                applyHashtagProjectChoice(
                                                    projectId = SharedRecurrenceEngine.INBOX_PROJECT_ID,
                                                    suggestedName = null,
                                                    displayName = null
                                                )
                                            },
                                            modifier = Modifier.testTag("hashtag_option_inbox")
                                        )
                                    }
                                    filteredProjects.forEach { proj ->
                                        val isSelected = activeParsed.matchedProjectId == proj.id
                                        QuickCapturePopupOptionRow(
                                            label = proj.name,
                                            isSelected = isSelected,
                                            leading = {
                                                Box(
                                                    modifier = Modifier
                                                        .size(10.dp)
                                                        .clip(CircleShape)
                                                        .background(proj.accent.vibrantColor(darkTheme))
                                                )
                                            },
                                            onClick = {
                                                applyHashtagProjectChoice(
                                                    projectId = proj.id,
                                                    suggestedName = null,
                                                    displayName = proj.name
                                                )
                                            },
                                            modifier = Modifier.testTag("hashtag_option_${proj.id}")
                                        )
                                    }
                                    if (hashtagQuery != null && hashtagQuery.query.isNotBlank() && !exactExists) {
                                        HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
                                        QuickCapturePopupOptionRow(
                                            label = "Create #${hashtagQuery.query}",
                                            isSelected = false,
                                            leading = {
                                                Icon(
                                                    imageVector = Icons.Rounded.Add,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            },
                                            onClick = {
                                                applyHashtagProjectChoice(
                                                    projectId = null,
                                                    suggestedName = hashtagQuery.query.trim(),
                                                    displayName = null
                                                )
                                            },
                                            modifier = Modifier.testTag("hashtag_option_create")
                                        )
                                    }
                                }
                            }
                        }

                        QuickCapturePopup.DATE -> {
                            val hasSchedule = activeParsed.scheduledStartMillis > 0L
                            Column(
                                modifier = Modifier
                                    .verticalScroll(rememberScrollState())
                                    .padding(vertical = 6.dp)
                            ) {
                                Text(
                                    text = "Work date",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                                )
                                QuickCapturePopupOptionRow(
                                    label = "Today",
                                    onClick = {
                                        activeChipPopup = null
                                        applyCategoryToken(NlpTokenCategory.SCHEDULE, "today")
                                    },
                                    modifier = Modifier.testTag("quick_capture_date_preset_today")
                                )
                                QuickCapturePopupOptionRow(
                                    label = "Tomorrow",
                                    onClick = {
                                        activeChipPopup = null
                                        applyCategoryToken(NlpTokenCategory.SCHEDULE, "tomorrow")
                                    },
                                    modifier = Modifier.testTag("quick_capture_date_preset_tomorrow")
                                )
                                QuickCapturePopupOptionRow(
                                    label = "This weekend",
                                    onClick = {
                                        activeChipPopup = null
                                        applyCategoryToken(NlpTokenCategory.SCHEDULE, "this weekend")
                                    },
                                    modifier = Modifier.testTag("quick_capture_date_preset_weekend")
                                )
                                QuickCapturePopupOptionRow(
                                    label = "Next week",
                                    onClick = {
                                        activeChipPopup = null
                                        applyCategoryToken(NlpTokenCategory.SCHEDULE, "next week")
                                    },
                                    modifier = Modifier.testTag("quick_capture_date_preset_next_week")
                                )
                                if (hasSchedule) {
                                    QuickCapturePopupOptionRow(
                                        label = "No date",
                                        onClick = {
                                            activeChipPopup = null
                                            applyCategoryToken(NlpTokenCategory.SCHEDULE, null)
                                        },
                                        modifier = Modifier.testTag("quick_capture_date_preset_clear")
                                    )
                                }
                                HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
                                QuickCapturePopupOptionRow(
                                    label = "Custom…",
                                    onClick = {
                                        activeChipPopup = null
                                        customPickerTarget = "SCHEDULE"
                                    },
                                    modifier = Modifier.testTag("quick_capture_date_preset_custom")
                                )
                            }
                        }

                        QuickCapturePopup.PRIORITY -> {
                            Column(
                                modifier = Modifier
                                    .verticalScroll(rememberScrollState())
                                    .padding(vertical = 6.dp)
                            ) {
                                Text(
                                    text = "Priority",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                                )
                                WorkPriority.entries.forEach { p ->
                                    val token = when (p) {
                                        WorkPriority.HIGH -> "!high"
                                        WorkPriority.MEDIUM -> "!medium"
                                        WorkPriority.LOW -> "!low"
                                    }
                                    QuickCapturePopupOptionRow(
                                        label = p.label,
                                        isSelected = activeParsed.priorityExplicit && activeParsed.priority == p.name,
                                        onClick = {
                                            activeChipPopup = null
                                            applyCategoryToken(NlpTokenCategory.PRIORITY, token)
                                        },
                                        modifier = Modifier.testTag("quick_capture_priority_${p.name.lowercase(Locale.US)}")
                                    )
                                }
                            }
                        }

                        QuickCapturePopup.DEADLINE -> {
                            val hasDue = activeParsed.deadlineMillis > 0L
                            Column(
                                modifier = Modifier
                                    .verticalScroll(rememberScrollState())
                                    .padding(vertical = 6.dp)
                            ) {
                                Text(
                                    text = "Firm due date",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                                )
                                QuickCapturePopupOptionRow(
                                    label = "Due today",
                                    onClick = {
                                        activeChipPopup = null
                                        applyCategoryToken(NlpTokenCategory.DEADLINE, "due today")
                                    },
                                    modifier = Modifier.testTag("quick_capture_due_preset_today")
                                )
                                QuickCapturePopupOptionRow(
                                    label = "Due tomorrow",
                                    onClick = {
                                        activeChipPopup = null
                                        applyCategoryToken(NlpTokenCategory.DEADLINE, "due tomorrow")
                                    },
                                    modifier = Modifier.testTag("quick_capture_due_preset_tomorrow")
                                )
                                QuickCapturePopupOptionRow(
                                    label = "Due this weekend",
                                    onClick = {
                                        activeChipPopup = null
                                        applyCategoryToken(NlpTokenCategory.DEADLINE, "due this weekend")
                                    },
                                    modifier = Modifier.testTag("quick_capture_due_preset_weekend")
                                )
                                QuickCapturePopupOptionRow(
                                    label = "Due next week",
                                    onClick = {
                                        activeChipPopup = null
                                        applyCategoryToken(NlpTokenCategory.DEADLINE, "due next week")
                                    },
                                    modifier = Modifier.testTag("quick_capture_due_preset_next_week")
                                )
                                if (hasDue) {
                                    QuickCapturePopupOptionRow(
                                        label = "No due date",
                                        onClick = {
                                            activeChipPopup = null
                                            applyCategoryToken(NlpTokenCategory.DEADLINE, null)
                                        },
                                        modifier = Modifier.testTag("quick_capture_due_preset_clear")
                                    )
                                }
                                HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
                                QuickCapturePopupOptionRow(
                                    label = "Custom…",
                                    onClick = {
                                        activeChipPopup = null
                                        customPickerTarget = "DEADLINE"
                                    },
                                    modifier = Modifier.testTag("quick_capture_due_preset_custom")
                                )
                            }
                        }

                        QuickCapturePopup.DURATION -> {
                            Column(
                                modifier = Modifier
                                    .verticalScroll(rememberScrollState())
                                    .padding(vertical = 6.dp)
                            ) {
                                Text(
                                    text = "Pomodoro sessions",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                                )
                                listOf(1L to 25L, 2L to 25L, 3L to 25L, 1L to 45L, 4L to 25L).forEach { (p, m) ->
                                    val selected = activeParsed.durationExplicit &&
                                        activeParsed.pomodoroWorkPeriods == p &&
                                        activeParsed.pomodoroWorkMinutes == m
                                    QuickCapturePopupOptionRow(
                                        label = "${p}×${m}m",
                                        isSelected = selected,
                                        onClick = {
                                            activeChipPopup = null
                                            applyCategoryToken(NlpTokenCategory.DURATION, "${p}x${m}m")
                                        },
                                        modifier = Modifier.testTag("quick_capture_duration_${p}x${m}")
                                    )
                                }
                                HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
                                QuickCapturePopupOptionRow(
                                    label = "Default (${defaultWorkPeriods}×${defaultWorkMinutes}m)",
                                    isSelected = !activeParsed.durationExplicit,
                                    onClick = {
                                        activeChipPopup = null
                                        applyCategoryToken(NlpTokenCategory.DURATION, null)
                                    },
                                    modifier = Modifier.testTag("quick_capture_duration_default")
                                )
                            }
                        }

                        QuickCapturePopup.REPEAT -> {
                            Column(
                                modifier = Modifier
                                    .verticalScroll(rememberScrollState())
                                    .padding(vertical = 6.dp)
                            ) {
                                Text(
                                    text = "Repeat",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                                )
                                QuickCapturePopupOptionRow(
                                    label = "No repeat",
                                    onClick = {
                                        activeChipPopup = null
                                        applyCategoryToken(NlpTokenCategory.RECURRENCE, null)
                                    },
                                    modifier = Modifier.testTag("quick_capture_repeat_none")
                                )
                                QuickCapturePopupOptionRow(
                                    label = "Every day",
                                    onClick = {
                                        activeChipPopup = null
                                        applyCategoryToken(NlpTokenCategory.RECURRENCE, "every day")
                                    },
                                    modifier = Modifier.testTag("quick_capture_repeat_daily")
                                )
                                QuickCapturePopupOptionRow(
                                    label = "Weekdays",
                                    onClick = {
                                        activeChipPopup = null
                                        applyCategoryToken(NlpTokenCategory.RECURRENCE, "weekdays")
                                    },
                                    modifier = Modifier.testTag("quick_capture_repeat_weekdays")
                                )
                                QuickCapturePopupOptionRow(
                                    label = "Weekly",
                                    onClick = {
                                        activeChipPopup = null
                                        applyCategoryToken(NlpTokenCategory.RECURRENCE, "weekly")
                                    },
                                    modifier = Modifier.testTag("quick_capture_repeat_weekly")
                                )
                            }
                        }
                    }
                }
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
            onDismiss = {
                customPickerTarget = null
                titleFocusRequester.requestFocus()
            },
            onConfirm = { pickedMillis, hasTime ->
                val dateCore = formatCanonicalDateToken(pickedMillis, hasTime, nowMillis)
                if (customPickerTarget == "DEADLINE") {
                    applyCategoryToken(NlpTokenCategory.DEADLINE, "due $dateCore")
                    if (isMoreThan330DaysAway(pickedMillis, nowMillis)) {
                        manualDeadlineFallbackMillis = pickedMillis
                        manualDeadlineFallbackHasTime = hasTime
                    }
                } else {
                    applyCategoryToken(NlpTokenCategory.SCHEDULE, dateCore)
                    if (isMoreThan330DaysAway(pickedMillis, nowMillis)) {
                        manualScheduleFallbackMillis = pickedMillis
                        manualScheduleFallbackHasTime = hasTime
                    }
                }
                customPickerTarget = null
            }
        )
    }
}

private class QuickCaptureFloatingMenuPositionProvider(
    private val horizontalOffsetPx: Int,
    private val verticalGapPx: Int
) : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize
    ): IntOffset {
        val maxX = (windowSize.width - popupContentSize.width).coerceAtLeast(0)
        val x = (anchorBounds.left + horizontalOffsetPx).coerceIn(0, maxX)
        val roomAbove = anchorBounds.top - verticalGapPx
        val y = if (roomAbove >= popupContentSize.height) {
            anchorBounds.top - popupContentSize.height - verticalGapPx
        } else {
            val belowY = anchorBounds.bottom + verticalGapPx
            if (belowY + popupContentSize.height <= windowSize.height) {
                belowY
            } else {
                (anchorBounds.top - popupContentSize.height - verticalGapPx).coerceAtLeast(0)
            }
        }
        return IntOffset(x, y)
    }
}

@Composable
private fun QuickCapturePopupOptionRow(
    label: String,
    isSelected: Boolean = false,
    leading: (@Composable () -> Unit)? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (leading != null) {
            leading()
        }
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (isSelected) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

internal fun replaceOrInsertCategoryToken(
    currentText: String,
    spans: List<NlpHighlightSpan>,
    category: NlpTokenCategory,
    replacementToken: String?
): TextFieldValue {
    val cleanToken = replacementToken?.trim().orEmpty()
    val matching = spans
        .filter { it.category == category && it.start >= 0 && it.endExclusive <= currentText.length && it.start < it.endExclusive }
        .sortedByDescending { it.start }

    val updated = if (matching.isNotEmpty()) {
        val sb = StringBuilder(currentText)
        matching.forEachIndexed { idx, span ->
            if (idx < matching.lastIndex) {
                sb.replace(span.start, span.endExclusive, "")
            } else {
                sb.replace(span.start, span.endExclusive, cleanToken)
            }
        }
        sb.toString()
            .replace(Regex("""\s{2,}"""), " ")
            .trimStart()
            .let { if (cleanToken.isEmpty()) it.trimEnd() else it }
    } else if (cleanToken.isEmpty()) {
        currentText
    } else {
        val trimmed = currentText.trimEnd()
        if (trimmed.isEmpty()) {
            "$cleanToken "
        } else {
            "$trimmed $cleanToken "
        }
    }
    return TextFieldValue(
        text = updated,
        selection = TextRange(updated.length)
    )
}

private fun canonicalProjectHashtag(projectName: String): String {
    val sanitized = projectName.trim().replace(Regex("""\s+"""), "_").replace(Regex("""[^A-Za-z0-9_-]"""), "")
    return if (sanitized.isNotBlank()) "#$sanitized" else "#inbox"
}

private fun formatCanonicalDateToken(pickedMillis: Long, hasTime: Boolean, nowMillis: Long): String {
    val rel = TimeFormatting.formatRelativeDay(pickedMillis, nowMillis)
    val dayWord = when (rel) {
        "Today" -> "today"
        "Tomorrow" -> "tomorrow"
        else -> SimpleDateFormat("MMM d", Locale.US).format(Date(pickedMillis))
    }
    return if (hasTime) {
        val timePart = SimpleDateFormat("h:mma", Locale.US).format(Date(pickedMillis)).lowercase(Locale.US)
        "$dayWord at $timePart"
    } else {
        dayWord
    }
}

private fun isMoreThan330DaysAway(pickedMillis: Long, nowMillis: Long): Boolean {
    return (pickedMillis - nowMillis) > 330L * 86_400_000L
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

internal fun clampHighlightHorizontalPads(
    rawLeft: Float,
    rawRight: Float,
    prevCharRight: Float?,
    prevIsHighlighted: Boolean,
    nextCharLeft: Float?,
    nextIsHighlighted: Boolean,
    desiredPadPx: Float,
    minGapPx: Float,
    minLeftEdgePx: Float
): Pair<Float, Float> {
    val maxLeftFromPrev = if (prevCharRight != null) {
        val avail = (rawLeft - prevCharRight) - minGapPx
        if (prevIsHighlighted) avail / 2f else avail
    } else {
        desiredPadPx
    }
    val leftPad = minOf(desiredPadPx, maxLeftFromPrev).coerceAtLeast(0f)

    val maxRightFromNext = if (nextCharLeft != null) {
        val avail = (nextCharLeft - rawRight) - minGapPx
        if (nextIsHighlighted) avail / 2f else avail
    } else {
        desiredPadPx
    }
    val rightPad = minOf(desiredPadPx, maxRightFromNext).coerceAtLeast(0f)

    val clampedLeft = (rawLeft - leftPad).coerceAtLeast(minLeftEdgePx)
    val clampedRight = rawRight + rightPad
    return clampedLeft to clampedRight
}

internal fun stripOnlyActiveHighlightSpans(
    rawInput: String,
    activeSpans: List<NlpHighlightSpan>
): String {
    if (activeSpans.isEmpty()) return rawInput.trim().replace(Regex("""\s{2,}"""), " ")
    val sorted = activeSpans.sortedBy { it.start }
    val sb = StringBuilder()
    var cursor = 0
    for (span in sorted) {
        val s = span.start.coerceIn(cursor, rawInput.length)
        val e = span.endExclusive.coerceIn(s, rawInput.length)
        if (s > cursor) sb.append(rawInput.substring(cursor, s))
        cursor = e
    }
    if (cursor < rawInput.length) sb.append(rawInput.substring(cursor))
    return sb.toString().trim().replace(Regex("""\s{2,}"""), " ")
}


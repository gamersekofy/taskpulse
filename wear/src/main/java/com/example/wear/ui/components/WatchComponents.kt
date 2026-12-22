package com.example.wear.ui.components

import android.app.RemoteInput
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.PlayArrow
import com.example.wear.ui.LocalIs24HourFormat
import com.example.wear.ui.icons.WatchSyncAndEditorIcons
import com.example.wear.ui.icons.WatchTimerAndNotificationIcons
import com.example.wear.ui.theme.rememberWatchHaptics
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import android.text.format.DateFormat
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.layout.layout
import androidx.compose.ui.zIndex
import androidx.wear.compose.foundation.lazy.TransformingLazyColumnItemScope
import androidx.wear.compose.material3.AlertDialog
import androidx.wear.compose.material3.AlertDialogDefaults
import androidx.wear.compose.material3.Button
import androidx.wear.compose.material3.ButtonDefaults
import androidx.wear.compose.material3.ButtonGroup
import androidx.wear.compose.material3.Card
import androidx.wear.compose.material3.CardDefaults
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.IconButton
import androidx.wear.compose.material3.IconButtonDefaults
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.SurfaceTransformation
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.minimumInteractiveComponentSize
import androidx.wear.compose.material3.lazy.TransformationSpec
import androidx.wear.input.RemoteInputIntentHelper
import com.example.shared.SharedDeadlineUrgency
import com.example.shared.SharedPomodoroSlot
import com.example.shared.SharedProject
import com.example.shared.SharedRecurrenceEngine
import com.example.shared.SharedTimeFormatting
import com.example.shared.SharedWorkItem
import com.example.shared.SharedWorkspaceFilter
import com.example.wear.data.WatchProjectColor
import com.example.wear.data.WatchProjectIcon
import com.example.wear.data.WatchWorkStatus
import com.example.wear.data.accentColor
import com.example.wear.data.snapshot
import com.example.wear.data.statusEnum
import com.example.wear.ui.theme.WatchBreakMintColor
import com.example.wear.ui.theme.WatchUrgentCriticalColor
import com.example.wear.ui.theme.WatchUrgentSoonColor
import com.example.wear.ui.theme.rememberWatchHaptics
import com.example.wear.ui.rememberNow

private const val REMOTE_INPUT_KEY = "wear_text_input"

@Composable
fun TransformingLazyColumnItemScope.rememberSurfaceTransformation(
    transformationSpec: TransformationSpec
): SurfaceTransformation = remember(this, transformationSpec) {
    SurfaceTransformation(transformationSpec)
}

@Composable
fun rememberWatchTextInputLauncher(
    promptLabel: String,
    currentValue: String = "",
    onResult: (String) -> Unit
): () -> Unit {
    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val data = result.data ?: return@rememberLauncherForActivityResult
        val remoteText = RemoteInput.getResultsFromIntent(data)
            ?.getCharSequence(REMOTE_INPUT_KEY)
            ?.toString()
            ?.trim()
        if (!remoteText.isNullOrBlank()) {
            onResult(remoteText)
            return@rememberLauncherForActivityResult
        }
        val speechText = data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            ?.firstOrNull()
            ?.trim()
        if (!speechText.isNullOrBlank()) {
            onResult(speechText)
        }
    }

    return {
        try {
            val remoteInputs = listOf(
                RemoteInput.Builder(REMOTE_INPUT_KEY)
                    .setLabel(promptLabel)
                    .build()
            )
            val intent = RemoteInputIntentHelper.createActionRemoteInputIntent()
            RemoteInputIntentHelper.putTitleExtra(intent, promptLabel)
            RemoteInputIntentHelper.putRemoteInputsExtra(intent, remoteInputs)
            launcher.launch(intent)
        } catch (_: Exception) {
            val speechIntent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_PROMPT, if (currentValue.isBlank()) promptLabel else "$promptLabel ($currentValue)")
            }
            launcher.launch(speechIntent)
        }
    }
}

@Composable
fun WatchProjectBadge(
    color: WatchProjectColor,
    icon: WatchProjectIcon,
    size: Dp = 28.dp
) {
    WatchProjectBadge(
        color = color,
        vector = icon.vector,
        size = size
    )
}

@Composable
fun WatchProjectBadge(
    color: WatchProjectColor,
    vector: ImageVector,
    size: Dp = 28.dp
) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(color.badgeBg),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = vector,
            contentDescription = null,
            tint = color.badgeInk,
            modifier = Modifier.size(size * 0.58f)
        )
    }
}

@Composable
fun WatchDeadlineChip(
    deadlineMillis: Long,
    isDone: Boolean
) {
    if (deadlineMillis <= 0L && !isDone) return
    val is24Hour = LocalIs24HourFormat.current ?: DateFormat.is24HourFormat(LocalContext.current)

    val periodMillis = remember(deadlineMillis) {
        if (deadlineMillis <= 0L) 60_000L
        else if (deadlineMillis - System.currentTimeMillis() < 86_400_000L) 30_000L else 60_000L
    }
    val now by rememberNow(periodMillis = periodMillis)
    val info = SharedTimeFormatting.formatDeadlineCountdown(deadlineMillis, now, isDone, is24Hour = is24Hour)
    val (bg, fg) = deadlineChipColors(info.urgency)

    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(bg)
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(
            text = info.label,
            style = MaterialTheme.typography.labelSmall,
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun WatchOverdueChip(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(WatchUrgentCriticalColor.copy(alpha = 0.22f))
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(
            text = "Overdue",
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = WatchUrgentCriticalColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun WatchStepperDonePill(
    onClick: () -> Unit,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .padding(top = 2.dp)
            .defaultMinSize(minWidth = 84.dp, minHeight = 30.dp)
            .clip(CircleShape)
            .background(containerColor)
            .semantics { role = Role.Button }
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 5.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "Done",
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = contentColor,
            textAlign = TextAlign.Center,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
fun WatchLinearProgressBar(
    fraction: Float,
    fillColor: Color,
    trackColor: Color,
    modifier: Modifier = Modifier
) {
    val clamped = fraction.coerceIn(0.03f, 1f)
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(4.dp)
    ) {
        val radius = CornerRadius(size.height / 2f, size.height / 2f)
        drawRoundRect(
            color = trackColor,
            size = size,
            cornerRadius = radius
        )
        drawRoundRect(
            color = fillColor,
            size = Size(width = size.width * clamped, height = size.height),
            cornerRadius = radius
        )
    }
}

@Composable
private fun deadlineChipColors(urgency: SharedDeadlineUrgency): Pair<Color, Color> = when (urgency) {
    SharedDeadlineUrgency.OVERDUE, SharedDeadlineUrgency.CRITICAL ->
        WatchUrgentCriticalColor.copy(alpha = 0.22f) to WatchUrgentCriticalColor
    SharedDeadlineUrgency.SOON ->
        WatchUrgentSoonColor.copy(alpha = 0.2f) to WatchUrgentSoonColor
    SharedDeadlineUrgency.DONE ->
        WatchBreakMintColor.copy(alpha = 0.18f) to WatchBreakMintColor
    else ->
        MaterialTheme.colorScheme.surfaceContainerHigh to MaterialTheme.colorScheme.onSurfaceVariant
}

@Composable
fun WatchPomodoroSlotStrip(
    slots: List<SharedPomodoroSlot>,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    if (slots.isEmpty()) return
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        slots.forEach { slot ->
            val pillColor = when {
                slot.isBreak && slot.isActive -> WatchBreakMintColor
                slot.isBreak && slot.isCompleted -> WatchBreakMintColor.copy(alpha = 0.72f)
                slot.isBreak -> WatchBreakMintColor.copy(alpha = 0.28f)
                slot.isActive -> accentColor
                slot.isCompleted -> accentColor.copy(alpha = 0.72f)
                else -> MaterialTheme.colorScheme.outlineVariant
            }
            Box(
                modifier = Modifier
                    .weight(slot.durationMinutes.toFloat().coerceAtLeast(1f))
                    .height(if (slot.isActive) 6.dp else 4.dp)
                    .clip(CircleShape)
                    .background(pillColor)
            )
        }
    }
}

@Composable
fun WatchWorkItemCard(
    item: SharedWorkItem,
    project: SharedProject?,
    transformation: SurfaceTransformation,
    modifier: Modifier = Modifier,
    readOnly: Boolean = false,
    showPublicAliasSubtext: Boolean = false,
    onContinueToday: (() -> Unit)? = null,
    onMoveToTomorrow: (() -> Unit)? = null,
    onResetSession: (() -> Unit)? = null,
    onCompleteItem: (() -> Unit)? = null,
    onInspect: () -> Unit,
    onToggleFocus: () -> Unit
) {
    val accent = item.accentColor(project)
    val badgeVector = project?.let { WatchProjectIcon.safeValueOf(it.iconKey).vector } ?: WatchSyncAndEditorIcons.Inbox
    val workspaceLabel = project?.name ?: SharedRecurrenceEngine.INBOX_DISPLAY_NAME
    val isRecurring = SharedRecurrenceEngine.isRecurring(
        item.recurrenceType,
        item.recurrenceDaysMask,
        item.recurrenceIntervalDays
    )
    val status = item.statusEnum()
    val isRunning = status == WatchWorkStatus.IN_PROGRESS
    val isPaused = status == WatchWorkStatus.PAUSED
    val isDone = status == WatchWorkStatus.DONE
    val haptics = rememberWatchHaptics()
    var showPausedControls by rememberSaveable(item.id, item.status) { mutableStateOf(false) }
    val hasPausedControls = isPaused && !isDone && !readOnly && onResetSession != null
    val nowForOverdue by rememberNow(periodMillis = 60_000L)
    val isOverdue = !isDone && SharedWorkspaceFilter.isWorkItemOverdue(item, nowForOverdue)

    val cardContent: @Composable () -> Unit = {
        Card(
            onClick = onInspect,
            transformation = transformation,
            colors = CardDefaults.cardColors(
                // Opaque container avoids jagged alpha-blended edges under scaling transformations.
                containerColor = if (isRunning) {
                    lerp(MaterialTheme.colorScheme.surfaceContainer, accent.badgeBg, 0.42f)
                } else {
                    MaterialTheme.colorScheme.surfaceContainer
                }
            ),
            border = when {
                isRunning -> BorderStroke(1.5.dp, accent.accent)
                isOverdue -> BorderStroke(1.25.dp, WatchUrgentCriticalColor.copy(alpha = 0.72f))
                else -> null
            },
            modifier = (if (hasPausedControls) Modifier.zIndex(1f) else modifier).fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                when {
                    isDone -> {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = "Completed",
                            tint = WatchBreakMintColor,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    !readOnly && onCompleteItem != null -> {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(26.dp)
                                .clip(CircleShape)
                                .border(1.75.dp, accent.accent, CircleShape)
                                .background(accent.badgeBg.copy(alpha = 0.28f))
                                .clickable(role = Role.Button) {
                                    haptics.confirm()
                                    onCompleteItem()
                                }
                                .semantics {
                                    contentDescription = "Complete ${item.title}"
                                }
                                .testTag("watch_complete_${item.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = accent.accent.copy(alpha = 0.8f),
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                    else -> {
                        WatchProjectBadge(color = accent, vector = badgeVector, size = 24.dp)
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleSmall.copy(
                            textDecoration = if (isDone) TextDecoration.LineThrough else TextDecoration.None
                        ),
                        color = if (isDone) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (showPublicAliasSubtext && item.publicName.isNotBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                            modifier = Modifier.testTag("watch_work_item_alias_${item.id}")
                        ) {
                            Icon(
                                imageVector = WatchSyncAndEditorIcons.Lock,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                                modifier = Modifier.size(10.dp)
                            )
                            Text(
                                text = "Alias: ${item.publicName}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.82f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = workspaceLabel,
                            style = MaterialTheme.typography.bodySmall,
                            color = accent.accent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (isRecurring) {
                            Icon(
                                imageVector = WatchSyncAndEditorIcons.Repeat,
                                contentDescription = "Recurring",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(12.dp)
                            )
                        }
                    }
                }

                if (!isDone && !readOnly) {
                    IconButton(
                        onClick = onToggleFocus,
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = if (isRunning) accent.accent else MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = if (isRunning) Color.Black else MaterialTheme.colorScheme.onSurface
                        ),
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(
                            imageVector = if (isRunning) WatchTimerAndNotificationIcons.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (isRunning) "Pause" else "Start focus",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                when {
                    isRunning -> LiveWorkItemPeriodLabel(
                        item = item,
                        textColor = accent.accent
                    )
                    isPaused -> {
                        val snap = remember(item) { item.snapshot(0L) }
                        val phaseTag = if (snap.currentPhase == "BREAK") "Break" else "Work ${snap.currentPeriodIndex}/${snap.totalWorkPeriods}"
                        Text(
                            text = "$phaseTag • ${SharedTimeFormatting.formatDurationClock(snap.phaseRemainingSeconds)}",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                    else -> Text(
                        text = "${item.effectiveWorkPeriods}×${item.effectiveWorkMinutes}m",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }

                when {
                    item.deadlineMillis > 0L || isDone -> {
                        WatchDeadlineChip(item.deadlineMillis, isDone)
                    }
                    isOverdue -> {
                        WatchOverdueChip()
                    }
                }
            }

            val boundBadge = remember(item) { item.recurrenceBoundBadge() }
            if (boundBadge != null) {
                val badgeBg = if (item.recurrenceSeriesFinished || isDone) {
                    WatchBreakMintColor.copy(alpha = 0.2f)
                } else {
                    MaterialTheme.colorScheme.secondaryContainer
                }
                val badgeFg = if (item.recurrenceSeriesFinished || isDone) {
                    WatchBreakMintColor
                } else {
                    MaterialTheme.colorScheme.onSecondaryContainer
                }
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(badgeBg)
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                        .testTag("watch_work_item_bound_badge_${item.id}")
                ) {
                    Text(
                        text = boundBadge,
                        style = MaterialTheme.typography.labelSmall,
                        color = badgeFg,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            val fillColor = if (isDone) WatchBreakMintColor else accent.accent
            val trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
            if (isRunning) {
                LiveWorkItemProgressBar(
                    item = item,
                    fillColor = fillColor,
                    trackColor = trackColor
                )
            } else {
                val staticFraction = remember(item, isDone, isPaused) {
                    when {
                        isDone -> 1f
                        isPaused -> item.liveProgressFraction(0L)
                        else -> (item.progressPercent.coerceIn(0L, 100L) / 100f)
                    }
                }
                WatchLinearProgressBar(
                    fraction = staticFraction,
                    fillColor = fillColor,
                    trackColor = trackColor
                )
            }
            }
        }
    }

    if (!hasPausedControls) {
        cardContent()
    } else {
        Column(
            modifier = modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            cardContent()
            // Peeking strip tucked beneath the card bottom corners so titles keep full width.
            Box(
                contentAlignment = Alignment.BottomCenter,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
                    .zIndex(0f)
                    .layout { measurable, constraints ->
                        val tuckPx = 12.dp.roundToPx()
                        val placeable = measurable.measure(constraints)
                        val visibleHeight = (placeable.height - tuckPx).coerceAtLeast(1)
                        layout(placeable.width, visibleHeight) {
                            placeable.placeRelative(0, -tuckPx)
                        }
                    }
                    .clip(RoundedCornerShape(bottomStart = 18.dp, bottomEnd = 18.dp))
                    .background(
                        lerp(
                            MaterialTheme.colorScheme.surfaceContainerHigh,
                            accent.badgeBg,
                            if (showPausedControls) 0.48f else 0.24f
                        )
                    )
                    .border(
                        width = 1.dp,
                        color = accent.accent.copy(alpha = if (showPausedControls) 0.55f else 0.28f),
                        shape = RoundedCornerShape(bottomStart = 18.dp, bottomEnd = 18.dp)
                    )
                    .minimumInteractiveComponentSize()
                    .clickable(role = Role.Button) {
                        haptics.select()
                        showPausedControls = !showPausedControls
                    }
                    .semantics {
                        contentDescription = if (showPausedControls) "Hide reschedule options" else "Reschedule"
                    }
                    .testTag("watch_paused_${item.id}_options_toggle")
                    .padding(top = 15.dp, bottom = 6.dp, start = 12.dp, end = 12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = if (showPausedControls) "Hide" else "Reschedule",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = if (showPausedControls) accent.accent else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                    Spacer(modifier = Modifier.width(2.dp))
                    Icon(
                        imageVector = if (showPausedControls) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                        contentDescription = null,
                        tint = if (showPausedControls) accent.accent else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }

            AnimatedVisibility(
                visible = showPausedControls,
                enter = expandVertically(expandFrom = Alignment.Top) + fadeIn(),
                exit = shrinkVertically(shrinkTowards = Alignment.Top) + fadeOut()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp)
                ) {
                    WatchPausedContinueRow(
                        onContinueToday = {
                            showPausedControls = false
                            onContinueToday?.invoke()
                        },
                        onMoveToTomorrow = {
                            showPausedControls = false
                            onMoveToTomorrow?.invoke()
                        },
                        onResetSession = {
                            showPausedControls = false
                            onResetSession?.invoke()
                        },
                        showDateActions = onContinueToday != null && onMoveToTomorrow != null,
                        collapsible = false
                    )
                }
            }
        }
    }
}

@Composable
private fun LiveWorkItemPeriodLabel(
    item: SharedWorkItem,
    textColor: Color
) {
    val now by rememberNow(periodMillis = 1_000L)
    val snap = item.snapshot(now)
    val phaseTag = if (snap.currentPhase == "BREAK") "Break" else "Work ${snap.currentPeriodIndex}/${snap.totalWorkPeriods}"
    Text(
        text = "$phaseTag • ${SharedTimeFormatting.formatDurationClock(snap.phaseRemainingSeconds)}",
        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
        color = textColor,
        maxLines = 1
    )
}

@Composable
private fun LiveWorkItemProgressBar(
    item: SharedWorkItem,
    fillColor: Color,
    trackColor: Color
) {
    val now by rememberNow(periodMillis = 1_000L)
    WatchLinearProgressBar(
        fraction = item.liveProgressFraction(now),
        fillColor = fillColor,
        trackColor = trackColor
    )
}

@Composable
fun WatchDeleteConfirmDialog(
    visible: Boolean,
    title: String,
    message: String,
    transformationSpec: TransformationSpec,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        visible = visible,
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = WatchSyncAndEditorIcons.DeleteForever,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(28.dp)
            )
        },
        title = { Text(title, maxLines = 2, overflow = TextOverflow.Ellipsis) },
        text = { Text(message, style = MaterialTheme.typography.bodySmall) },
        confirmButton = {
            AlertDialogDefaults.ConfirmButton(onClick = onConfirm)
        },
        dismissButton = {
            AlertDialogDefaults.DismissButton(onClick = onDismiss)
        }
    )
}

@Composable
fun WatchFilterPillBar(
    options: List<Pair<String, String>>,
    selectedKey: String,
    testTagPrefix: String,
    activeContainerColor: Color = MaterialTheme.colorScheme.primary,
    activeContentColor: Color = MaterialTheme.colorScheme.onPrimary,
    onSelect: (String) -> Unit
) {
    val haptics = rememberWatchHaptics()
    val baseStyle = MaterialTheme.typography.labelSmall
    var fontShrinkSteps by remember(options, baseStyle.fontSize) { mutableIntStateOf(0) }
    val resolvedFontSize = (baseStyle.fontSize.value - fontShrinkSteps).coerceAtLeast(8.5f).sp

    ButtonGroup(modifier = Modifier.fillMaxWidth()) {
        options.forEach { (key, label) ->
            val interaction = remember(key) { MutableInteractionSource() }
            val selected = selectedKey == key
            val pillWeight = when {
                label.equals("All", ignoreCase = true) -> 0.78f
                label.equals("Active", ignoreCase = true) -> 1.32f
                label.equals("Done", ignoreCase = true) -> 0.90f
                else -> 1f
            }
            Button(
                onClick = {
                    haptics.select()
                    onSelect(key)
                },
                interactionSource = interaction,
                colors = if (selected) {
                    ButtonDefaults.buttonColors(
                        containerColor = activeContainerColor,
                        contentColor = activeContentColor
                    )
                } else {
                    ButtonDefaults.filledTonalButtonColors()
                },
                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp),
                modifier = Modifier
                    .weight(pillWeight)
                    .animateWidth(interaction)
                    .testTag("${testTagPrefix}${key.lowercase()}")
            ) {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Text(
                        text = label,
                        style = baseStyle.copy(fontSize = resolvedFontSize),
                        maxLines = 1,
                        softWrap = false,
                        onTextLayout = { result ->
                            if (result.hasVisualOverflow && fontShrinkSteps < 3) {
                                fontShrinkSteps++
                            }
                        }
                    )
                }
            }
        }
    }
}

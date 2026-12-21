package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Coffee
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EventRepeat
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreTime
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroup
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.data.PomodoroPhase
import com.example.data.PomodoroSlot
import com.example.data.PomodoroSlotState
import com.example.data.Project
import com.example.data.WorkItem
import com.example.data.WorkPriority
import com.example.data.WorkStatus
import com.example.shared.SharedDeadlineUrgency
import com.example.shared.SharedRecurrenceEngine
import com.example.shared.SharedTimeFormatting
import com.example.shared.SharedWorkspaceFilter
import com.example.ui.TimeFormatting
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.CardGroupPosition
import com.example.ui.theme.CountdownCondensedLargeStyle
import com.example.ui.theme.CountdownCondensedMediumStyle
import com.example.ui.theme.DarkAmberContainer
import com.example.ui.theme.DarkMintContainer
import com.example.ui.theme.DarkMintTertiary
import com.example.ui.theme.DarkOnAmberContainer
import com.example.ui.theme.DarkOnMintContainer
import com.example.ui.theme.LocalConnectedListCards
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.LocalPulseDensity
import com.example.ui.theme.LocalPulseFontScale
import com.example.ui.theme.MintContainer
import com.example.ui.theme.MintTertiary
import com.example.ui.theme.MonoBadgeStyle
import com.example.ui.theme.OnAmberContainer
import com.example.ui.theme.OnMintContainer
import com.example.ui.theme.SplitPillEndShape
import com.example.ui.theme.SplitPillStartShape
import com.example.ui.theme.cardShapeForGroup
import com.example.ui.theme.scaledBy

/**
 * Intercepts secondary (right-click) pointer events on [PointerEventPass.Initial] across Press, Move,
 * and Release so synthesized click/tap detectors (e.g., `combinedClickable`) do NOT also treat a
 * right-click (such as screen-cast Link to Windows mouse forwarding) as a primary card tap.
 */
fun Modifier.consumeSecondaryClickForContextMenu(
    onSecondaryClick: () -> Unit
): Modifier = composed {
    pointerInput(onSecondaryClick) {
        awaitPointerEventScope {
            var secondaryActive = false
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                when {
                    event.type == PointerEventType.Press && event.buttons.isSecondaryPressed -> {
                        secondaryActive = true
                        event.changes.forEach { it.consume() }
                        onSecondaryClick()
                    }
                    secondaryActive -> {
                        event.changes.forEach { it.consume() }
                        if (!event.changes.any { it.pressed }) {
                            secondaryActive = false
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun LiveSessionHeroCard(
    item: WorkItem,
    project: Project?,
    nowMillis: Long,
    hasNotificationPermission: Boolean,
    canPostPromotedLiveUpdates: Boolean,
    isAndroid16OrAbove: Boolean,
    onTogglePauseResume: () -> Unit,
    onAdvancePhase: () -> Unit,
    onComplete: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onOpenLiveUpdateSettings: () -> Unit,
    onInspectItem: () -> Unit,
    compactMode: Boolean = false,
    modifier: Modifier = Modifier
) {
    val haptics = rememberExpressiveHaptics()
    val density = LocalPulseDensity.current
    val darkTheme = LocalIsDarkTheme.current
    val fontScale = LocalPulseFontScale.current
    val isRunning = item.statusEnum == WorkStatus.IN_PROGRESS
    val snap = item.computePomodoroSnapshot(nowMillis)
    val isBreak = snap.currentPhase == PomodoroPhase.BREAK
    val elapsedWork = item.liveElapsedSeconds(nowMillis)

    val phaseProgress by animateFloatAsState(
        targetValue = snap.phaseFraction,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "live_phase_progress"
    )

    val mintTone = if (darkTheme) DarkMintTertiary else MintTertiary
    val workAccentColor = project?.accent?.vibrantColor(darkTheme) ?: MaterialTheme.colorScheme.primary
    val accentColor = if (isBreak) mintTone else workAccentColor
    val onAccentColor = if (isBreak) {
        if (darkTheme) Color(0xFF003823) else Color.White
    } else {
        project?.accent?.onVibrantColor(darkTheme) ?: MaterialTheme.colorScheme.onPrimary
    }

    val connectedCards = LocalConnectedListCards.current
    val heroContainerColor by animateColorAsState(
        targetValue = if (isRunning) {
            lerp(MaterialTheme.colorScheme.surfaceContainer, accentColor, if (darkTheme) 0.16f else 0.10f)
        } else {
            lerp(MaterialTheme.colorScheme.surfaceContainer, MaterialTheme.colorScheme.primaryContainer, if (darkTheme) 0.18f else 0.25f)
        },
        label = "live_hero_bg"
    )
    Card(
        shape = cardShapeForGroup(
            position = CardGroupPosition.SINGLE,
            connected = connectedCards,
            standardCornerRadius = density.cardCornerRadius
        ),
        colors = CardDefaults.cardColors(containerColor = heroContainerColor),
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onInspectItem)
            .testTag("live_session_hero_card")
    ) {
        Column(
            modifier = Modifier.padding(if (compactMode || density.isCompact) density.cardPadding else 20.dp),
            verticalArrangement = Arrangement.spacedBy(if (compactMode || density.isCompact) density.cardVerticalSpacing else 14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val phaseHeader = when {
                    !isRunning && isBreak -> "Break ${snap.currentPeriodIndex} • Paused"
                    !isRunning -> "Work ${snap.currentPeriodIndex}/${snap.totalWorkPeriods} • Paused"
                    isBreak -> "Break ${snap.currentPeriodIndex}/${snap.totalBreakCount.coerceAtLeast(1L)}"
                    else -> "Work ${snap.currentPeriodIndex}/${snap.totalWorkPeriods}"
                }
                Text(
                    text = phaseHeader,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (isRunning) accentColor else MaterialTheme.colorScheme.onSurfaceVariant
                )

                // Only shown when notification alerts or Android 16 Live Updates promotion is turned off
                if (!hasNotificationPermission || (isAndroid16OrAbove && !canPostPromotedLiveUpdates)) {
                    LiveUpdateStatusChip(
                        hasPermission = hasNotificationPermission,
                        canPostPromoted = canPostPromotedLiveUpdates,
                        isAndroid16OrAbove = isAndroid16OrAbove,
                        onRequestPermission = onRequestNotificationPermission,
                        onOpenSettings = onOpenLiveUpdateSettings
                    )
                }
            }

            if (compactMode) {
                // Compact phone landscape header: Title on left, tall condensed countdown on right
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (project != null) {
                            ProjectAccentBadge(project = project)
                        } else {
                            InboxAccentBadge()
                        }
                        if (item.isRecurring) {
                            MetaPill(icon = Icons.Rounded.Repeat, text = item.recurrenceSummary())
                            item.recurrenceBoundBadge()?.let { boundLabel ->
                                MetaPill(
                                    icon = if (item.recurrenceSeriesFinished) Icons.Rounded.CheckCircle else Icons.Rounded.EventRepeat,
                                    text = boundLabel,
                                    containerColor = if (item.recurrenceSeriesFinished) {
                                        MaterialTheme.colorScheme.tertiaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerHigh
                                    },
                                    contentColor = if (item.recurrenceSeriesFinished) {
                                        MaterialTheme.colorScheme.onTertiaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                        }
                    }
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.headlineSmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = if (snap.overtimeSeconds > 0L) "Overtime" else if (isBreak) "Break left" else "Left",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (snap.overtimeSeconds > 0L) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = if (snap.overtimeSeconds > 0L) {
                            "+${TimeFormatting.formatDurationClock(snap.overtimeSeconds)}"
                        } else {
                            TimeFormatting.formatDurationClock(snap.phaseRemainingSeconds)
                        },
                        style = CountdownCondensedMediumStyle.scaledBy(fontScale),
                        color = if (snap.overtimeSeconds > 0L) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (project != null) {
                        ProjectAccentBadge(project = project)
                    } else {
                        InboxAccentBadge()
                    }
                    if (item.isRecurring) {
                        MetaPill(icon = Icons.Rounded.Repeat, text = item.recurrenceSummary())
                        item.recurrenceBoundBadge()?.let { boundLabel ->
                            MetaPill(
                                icon = if (item.recurrenceSeriesFinished) Icons.Rounded.CheckCircle else Icons.Rounded.EventRepeat,
                                text = boundLabel,
                                containerColor = if (item.recurrenceSeriesFinished) {
                                    MaterialTheme.colorScheme.tertiaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                },
                                contentColor = if (item.recurrenceSeriesFinished) {
                                    MaterialTheme.colorScheme.onTertiaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                    }
                }
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.headlineSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Column {
                        Text(
                            text = when {
                                snap.overtimeSeconds > 0L -> "Overtime"
                                isBreak -> "Break left"
                                else -> "Left"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (snap.overtimeSeconds > 0L) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = if (snap.overtimeSeconds > 0L) {
                                "+${TimeFormatting.formatDurationClock(snap.overtimeSeconds)}"
                            } else {
                                TimeFormatting.formatDurationClock(snap.phaseRemainingSeconds)
                            },
                            style = CountdownCondensedLargeStyle.scaledBy(fontScale),
                            color = if (snap.overtimeSeconds > 0L) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                        )
                    }

                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "${TimeFormatting.formatDurationClock(elapsedWork)} done",
                            style = MonoBadgeStyle.scaledBy(fontScale),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = buildString {
                                append("${snap.totalWorkPeriods}×${item.effectiveWorkMinutes}m")
                                if (snap.totalBreakCount > 0L) {
                                    append(" • ${snap.totalBreakCount}×${item.effectiveBreakMinutes}m break")
                                }
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Pomodoro period timeline strip (Work blocks vs Rest blocks)
            PomodoroTimelineStrip(
                slots = snap.slots,
                workAccent = workAccentColor
            )

            LinearWavyProgressIndicator(
                progress = { phaseProgress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(14.dp),
                color = if (snap.overtimeSeconds > 0L) MaterialTheme.colorScheme.error else accentColor,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                amplitude = { p -> if (isRunning && p > 0f && p < 1f) 1f else 0f }
            )

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val hasNext = snap.nextSlot != null
                ButtonGroup(
                    expandedRatio = 0.12f,
                    horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
                    modifier = Modifier.weight(1f)
                ) {
                    val toggleInteraction = remember { MutableInteractionSource() }
                    Button(
                        onClick = {
                            haptics.confirm()
                            onTogglePauseResume()
                        },
                        shape = if (hasNext) SplitPillStartShape else CircleShape,
                        interactionSource = toggleInteraction,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = accentColor,
                            contentColor = onAccentColor
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp),
                        modifier = Modifier
                            .weight(if (hasNext) 1.25f else 1f)
                            .height(48.dp)
                            .animateWidth(toggleInteraction)
                            .bouncyPressScale(toggleInteraction)
                            .testTag("hero_toggle_pause_button")
                    ) {
                        Icon(
                            imageVector = if (isRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = if (isRunning) "Pause" else "Resume",
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Clip
                        )
                    }

                    if (hasNext) {
                        val nextInteraction = remember { MutableInteractionSource() }
                        FilledTonalButton(
                            onClick = {
                                haptics.select()
                                onAdvancePhase()
                            },
                            shape = SplitPillEndShape,
                            interactionSource = nextInteraction,
                            contentPadding = PaddingValues(horizontal = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .animateWidth(nextInteraction)
                                .bouncyPressScale(nextInteraction)
                                .testTag("hero_next_phase_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SkipNext,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = if (isBreak) "Skip" else "Next",
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Clip
                            )
                        }
                    }
                }

                val completeInteraction = remember { MutableInteractionSource() }
                FilledTonalButton(
                    onClick = {
                        haptics.confirm()
                        onComplete()
                    },
                    shapes = ButtonDefaults.shapes(),
                    interactionSource = completeInteraction,
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.onSurface
                    ),
                    modifier = Modifier
                        .height(48.dp)
                        .bouncyPressScale(completeInteraction)
                        .testTag("hero_complete_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Done", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
fun PomodoroTimelineStrip(
    slots: List<PomodoroSlot>,
    workAccent: Color,
    modifier: Modifier = Modifier,
    breakActiveColor: Color? = null,
    breakUpcomingColor: Color? = null,
    upcomingWorkColor: Color? = null
) {
    if (slots.isEmpty()) return
    val darkTheme = LocalIsDarkTheme.current
    val breakActive = breakActiveColor ?: if (darkTheme) DarkMintTertiary else MintTertiary
    val breakUpcoming = breakUpcomingColor ?: if (darkTheme) DarkMintContainer else MintContainer
    val upcomingWork = upcomingWorkColor ?: MaterialTheme.colorScheme.surfaceContainerHighest
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        slots.forEach { slot ->
            val weightVal = slot.durationMinutes.toFloat().coerceAtLeast(3f)
            val color = when {
                slot.isBreak && slot.state == PomodoroSlotState.COMPLETED -> breakActive.copy(alpha = 0.5f)
                slot.isBreak && slot.state == PomodoroSlotState.ACTIVE -> breakActive
                slot.isBreak -> breakUpcoming
                slot.state == PomodoroSlotState.COMPLETED -> workAccent.copy(alpha = 0.55f)
                slot.state == PomodoroSlotState.ACTIVE -> workAccent
                else -> upcomingWork
            }
            val height = if (slot.state == PomodoroSlotState.ACTIVE) 10.dp else 7.dp
            Box(
                modifier = Modifier
                    .weight(weightVal)
                    .height(height)
                    .clip(if (slot.isBreak) RoundedCornerShape(3.dp) else CircleShape)
                    .background(color)
            )
        }
    }
}

@Composable
fun LiveUpdateStatusChip(
    hasPermission: Boolean,
    canPostPromoted: Boolean,
    isAndroid16OrAbove: Boolean,
    onRequestPermission: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val darkTheme = LocalIsDarkTheme.current
    val (bg, fg, label, icon) = when {
        !hasPermission -> listOf(
            MaterialTheme.colorScheme.errorContainer,
            MaterialTheme.colorScheme.onErrorContainer,
            "Enable alerts",
            Icons.Rounded.NotificationsOff
        )
        isAndroid16OrAbove && !canPostPromoted -> listOf(
            if (darkTheme) DarkAmberContainer else AmberContainer,
            if (darkTheme) DarkOnAmberContainer else OnAmberContainer,
            "Allow live timer",
            Icons.Rounded.Settings
        )
        else -> return
    }

    Surface(
        shape = RoundedCornerShape(50),
        color = bg as Color,
        contentColor = fg as Color,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clickable {
                if (!hasPermission) onRequestPermission()
                else if (isAndroid16OrAbove && !canPostPromoted) onOpenSettings()
            }
            .testTag("live_update_status_chip")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon as androidx.compose.ui.graphics.vector.ImageVector,
                contentDescription = label as String,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall
            )
        }
    }
}

@OptIn(
    ExperimentalLayoutApi::class,
    ExperimentalFoundationApi::class,
    ExperimentalMaterial3ExpressiveApi::class
)
@Composable
fun WorkItemExpressiveCard(
    item: WorkItem,
    project: Project?,
    nowMillis: Long,
    onStartOrPause: () -> Unit,
    onToggleComplete: () -> Unit,
    onClick: () -> Unit,
    onEdit: (() -> Unit)? = null,
    onAdvancePhase: (() -> Unit)? = null,
    onPostpone: (() -> Unit)? = null,
    onDuplicate: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null,
    onContinueToday: (() -> Unit)? = null,
    onMoveToTomorrow: (() -> Unit)? = null,
    onResetSession: (() -> Unit)? = null,
    readOnly: Boolean = false,
    compactMetadata: Boolean = false,
    hideTodayAnytime: Boolean = false,
    showPublicAliasSubtext: Boolean = false,
    cardPosition: CardGroupPosition = CardGroupPosition.SINGLE,
    modifier: Modifier = Modifier
) {
    val haptics = rememberExpressiveHaptics()
    val density = LocalPulseDensity.current
    val darkTheme = LocalIsDarkTheme.current
    val connectedCards = LocalConnectedListCards.current
    val cardShape = cardShapeForGroup(
        position = cardPosition,
        connected = connectedCards,
        standardCornerRadius = density.cardCornerRadius
    )
    val isDone = item.statusEnum == WorkStatus.DONE
    val isRunning = item.statusEnum == WorkStatus.IN_PROGRESS
    val isOverdue = !isDone && SharedWorkspaceFilter.isWorkItemOverdue(
        status = item.status,
        scheduledStartMillis = item.scheduledStartMillis,
        deadlineMillis = item.deadlineMillis,
        nowMillis = nowMillis
    )
    val isDeadlineOverdue = !isDone && item.deadlineMillis in 1L until nowMillis
    val startOfTodayMillis = remember(nowMillis) {
        SharedTimeFormatting.startOfDayOffsetMillis(0, nowMillis)
    }
    val snap = item.computePomodoroSnapshot(nowMillis)
    val isBreak = snap.currentPhase == PomodoroPhase.BREAK
    val mintTone = if (darkTheme) DarkMintTertiary else MintTertiary
    val accent = if (isRunning && isBreak) {
        mintTone
    } else {
        project?.accent?.vibrantColor(darkTheme) ?: MaterialTheme.colorScheme.primary
    }

    val progress by animateFloatAsState(
        targetValue = item.liveProgressFraction(nowMillis),
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "item_progress"
    )
    val overdueContainerTint = lerp(
        MaterialTheme.colorScheme.surfaceContainer,
        MaterialTheme.colorScheme.errorContainer,
        if (darkTheme) 0.34f else 0.28f
    )
    val runningContainerTint = lerp(
        MaterialTheme.colorScheme.surfaceContainerHigh,
        accent,
        if (darkTheme) 0.16f else 0.10f
    )
    val cardColor by animateColorAsState(
        targetValue = when {
            isRunning -> runningContainerTint
            isDone -> MaterialTheme.colorScheme.surfaceContainerLow
            isOverdue -> overdueContainerTint
            else -> MaterialTheme.colorScheme.surfaceContainer
        },
        label = "card_bg"
    )
    val progressFillColor = accent.copy(alpha = if (darkTheme) 0.14f else 0.10f)
    val hasActiveProgress = isRunning || item.phaseElapsedSeconds > 0L || item.elapsedSeconds > 0L
    val context = LocalContext.current
    val is24Hour = TimeFormatting.is24Hour(context)
    val scheduleMissed = isOverdue && item.scheduledStartMillis > 0L && item.scheduledStartMillis < startOfTodayMillis
    val formattedSchedule = if (item.scheduledStartMillis > 0L) {
        TimeFormatting.formatScheduleWindow(
            startMillis = item.scheduledStartMillis,
            durationMinutes = item.totalPomodoroMinutes,
            nowMillis = nowMillis,
            scheduleHasTime = item.scheduleHasTime,
            is24Hour = is24Hour
        )
    } else {
        null
    }
    val isRedundantTodayAnytime = hideTodayAnytime &&
        item.scheduledStartMillis > 0L &&
        !item.scheduleHasTime &&
        SharedTimeFormatting.isSameDay(item.scheduledStartMillis, nowMillis)
    val inlineSubtitle = remember(
        project?.name,
        formattedSchedule,
        isRedundantTodayAnytime,
        scheduleMissed,
        snap.totalWorkPeriods,
        item.effectiveWorkMinutes,
        item.isRecurring,
        hasActiveProgress,
        isDone
    ) {
        buildList {
            add(project?.name ?: SharedRecurrenceEngine.INBOX_DISPLAY_NAME)
            if (formattedSchedule != null && !isRedundantTodayAnytime && !scheduleMissed) {
                add(formattedSchedule)
            }
            if (!hasActiveProgress || isDone) {
                val mins = snap.totalWorkPeriods * item.effectiveWorkMinutes
                if (snap.totalWorkPeriods > 1L) {
                    add("${snap.totalWorkPeriods}×${item.effectiveWorkMinutes}m")
                } else {
                    add("${mins}m")
                }
            }
            if (item.isRecurring) {
                add(item.recurrenceSummary())
            }
        }.joinToString(" • ")
    }

    var showContextMenu by remember { mutableStateOf(false) }
    var showPausedControls by remember(item.id, item.status) { mutableStateOf(false) }
    val showPausedTrigger = item.statusEnum == WorkStatus.PAUSED && onResetSession != null

    Card(
        shape = cardShape,
        colors = CardDefaults.cardColors(containerColor = cardColor),
        modifier = modifier
            .fillMaxWidth()
            .trackWorkItemBounds(item.id)
            .clip(cardShape)
            .consumeSecondaryClickForContextMenu {
                haptics.thud()
                showContextMenu = true
            }
            .combinedClickable(
                onClick = {
                    haptics.select()
                    onClick()
                },
                onLongClick = {
                    haptics.thud()
                    showContextMenu = true
                }
            )
            .testTag("work_item_card_${item.id}")
    ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .drawBehind {
                        if (!isDone && progress > 0.005f) {
                            drawRect(
                                color = progressFillColor,
                                size = Size(size.width * progress.coerceIn(0f, 1f), size.height)
                            )
                        }
                    }
                    .padding(density.cardPadding),
                verticalArrangement = Arrangement.spacedBy(density.cardVerticalSpacing)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        IconButton(
                            onClick = {
                                if (!readOnly) {
                                    haptics.confirm()
                                    onToggleComplete()
                                }
                            },
                            enabled = !readOnly,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("complete_toggle_${item.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = if (readOnly) {
                                    if (isDone) "Completed (read-only)" else "Task (read-only)"
                                } else if (isDone) "Reopen task" else "Mark task completed",
                                tint = if (isDone) MintTertiary else MaterialTheme.colorScheme.outline.copy(alpha = if (readOnly) 0.45f else 1f),
                                modifier = Modifier.size(28.dp)
                            )
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    textDecoration = if (isDone) TextDecoration.LineThrough else TextDecoration.None
                                ),
                                color = if (isDone) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (!compactMetadata) {
                                Text(
                                    text = inlineSubtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (isDone) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (showPublicAliasSubtext && item.publicName.isNotBlank()) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier.testTag("work_item_alias_${item.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Lock,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Text(
                                        text = "Alias: ${item.publicName}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        if (!isDone && !readOnly) {
                            val actionInteraction = remember { MutableInteractionSource() }
                            FilledTonalButton(
                                onClick = {
                                    haptics.confirm()
                                    onStartOrPause()
                                },
                                shapes = ButtonDefaults.shapes(),
                                interactionSource = actionInteraction,
                                modifier = Modifier
                                    .height(48.dp)
                                    .bouncyPressScale(actionInteraction)
                                    .testTag("session_action_${item.id}")
                            ) {
                                Icon(
                                    imageVector = if (isRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = if (isRunning) "Pause session" else "Start Pomodoro",
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = if (isRunning) "Pause" else "Focus",
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        }

                        if (showPausedTrigger) {
                            IconButton(
                                onClick = {
                                    haptics.select()
                                    showPausedControls = !showPausedControls
                                },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("paused_${item.id}_options_toggle")
                            ) {
                                Icon(
                                    imageVector = if (showPausedControls) Icons.Rounded.Close else Icons.Rounded.MoreTime,
                                    contentDescription = if (showPausedControls) "Hide paused options" else "Paused options",
                                    tint = if (showPausedControls) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        Box {
                            IconButton(
                                onClick = {
                                    haptics.select()
                                    showContextMenu = true
                                },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("work_item_menu_${item.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.MoreVert,
                                    contentDescription = "More options for ${item.title}",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            DropdownMenu(
                                expanded = showContextMenu,
                                onDismissRequest = { showContextMenu = false }
                            ) {
                                if (!readOnly && !isDone) {
                                    DropdownMenuItem(
                                        text = { Text(if (isRunning) "Pause timer" else "Start timer") },
                                        leadingIcon = {
                                            Icon(
                                                if (isRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                                contentDescription = null
                                            )
                                        },
                                        onClick = {
                                            showContextMenu = false
                                            haptics.confirm()
                                            onStartOrPause()
                                        }
                                    )
                                    if (onAdvancePhase != null && snap.nextSlot != null) {
                                        DropdownMenuItem(
                                            text = { Text(if (isBreak) "Skip break" else "Next period") },
                                            leadingIcon = { Icon(Icons.Rounded.SkipNext, contentDescription = null) },
                                            onClick = {
                                                showContextMenu = false
                                                haptics.select()
                                                onAdvancePhase()
                                            }
                                        )
                                    }
                                    DropdownMenuItem(
                                        text = { Text("Complete") },
                                        leadingIcon = { Icon(Icons.Rounded.CheckCircle, contentDescription = null) },
                                        onClick = {
                                            showContextMenu = false
                                            haptics.confirm()
                                            onToggleComplete()
                                        }
                                    )
                                } else if (!readOnly && isDone) {
                                    DropdownMenuItem(
                                        text = { Text("Reopen") },
                                        leadingIcon = { Icon(Icons.Rounded.Refresh, contentDescription = null) },
                                        onClick = {
                                            showContextMenu = false
                                            haptics.select()
                                            onToggleComplete()
                                        }
                                    )
                                }

                                DropdownMenuItem(
                                    text = { Text("Details") },
                                    leadingIcon = { Icon(Icons.Rounded.Info, contentDescription = null) },
                                    onClick = {
                                        showContextMenu = false
                                        onClick()
                                    }
                                )

                                if (!readOnly && onEdit != null && !isDone) {
                                    DropdownMenuItem(
                                        text = { Text("Edit") },
                                        leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                                        onClick = {
                                            showContextMenu = false
                                            onEdit()
                                        }
                                    )
                                }

                                if (!readOnly && onPostpone != null && !isDone) {
                                    DropdownMenuItem(
                                        text = { Text("Move to tomorrow") },
                                        leadingIcon = { Icon(Icons.Rounded.EventRepeat, contentDescription = null) },
                                        onClick = {
                                            showContextMenu = false
                                            haptics.select()
                                            onPostpone()
                                        }
                                    )
                                }

                                if (!readOnly && onDuplicate != null) {
                                    DropdownMenuItem(
                                        text = { Text("Duplicate") },
                                        leadingIcon = { Icon(Icons.Rounded.ContentCopy, contentDescription = null) },
                                        onClick = {
                                            showContextMenu = false
                                            haptics.select()
                                            onDuplicate()
                                        }
                                    )
                                }

                                if (!readOnly && onDelete != null) {
                                    HorizontalDivider()
                                    DropdownMenuItem(
                                        text = { Text("Delete", color = MaterialTheme.colorScheme.error) },
                                        leadingIcon = {
                                            Icon(
                                                Icons.Rounded.Delete,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.error
                                            )
                                        },
                                        onClick = {
                                            showContextMenu = false
                                            haptics.reject()
                                            onDelete()
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                if (showPausedTrigger) {
                    AnimatedVisibility(
                        visible = showPausedControls,
                        enter = expandVertically(expandFrom = Alignment.Top) + fadeIn(),
                        exit = shrinkVertically(shrinkTowards = Alignment.Top) + fadeOut()
                    ) {
                        PausedSessionContinueBar(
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
                            collapsible = false,
                            testTagPrefix = "paused_${item.id}"
                        )
                    }
                }

                val boundBadge = if (!compactMetadata && item.isRecurring) item.recurrenceBoundBadge() else null
                val showBadgeRow = compactMetadata ||
                    (isOverdue && !isDeadlineOverdue) ||
                    (formattedSchedule != null && scheduleMissed) ||
                    (hasActiveProgress && !isDone) ||
                    boundBadge != null ||
                    item.deadlineMillis > 0L ||
                    (item.priorityEnum == WorkPriority.HIGH && !isDone)

                if (showBadgeRow) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(density.chipHorizontalSpacing),
                        verticalArrangement = Arrangement.spacedBy(density.chipVerticalSpacing),
                        modifier = if (!compactMetadata) Modifier.padding(start = 48.dp) else Modifier
                    ) {
                        if (isOverdue && !isDeadlineOverdue) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.errorContainer,
                                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.testTag("overdue_badge_${item.id}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.WarningAmber,
                                        contentDescription = null,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = "Overdue",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
                                    )
                                }
                            }
                        }

                        if (formattedSchedule != null && (compactMetadata || scheduleMissed)) {
                            val scheduleBg = if (scheduleMissed) {
                                MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.78f)
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            }
                            val scheduleFg = if (scheduleMissed) {
                                MaterialTheme.colorScheme.onErrorContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                            if (compactMetadata) {
                                CompactIconMetaPill(
                                    icon = Icons.Rounded.Schedule,
                                    contentDescription = formattedSchedule,
                                    containerColor = scheduleBg,
                                    contentColor = scheduleFg,
                                    modifier = Modifier.testTag("compact_schedule_pill_${item.id}")
                                )
                            } else {
                                MetaPill(
                                    icon = Icons.Rounded.Schedule,
                                    text = formattedSchedule,
                                    containerColor = scheduleBg,
                                    contentColor = scheduleFg
                                )
                            }
                        }

                        if (compactMetadata || (hasActiveProgress && !isDone)) {
                            val timerBg = when {
                                isRunning && isBreak -> if (darkTheme) DarkMintContainer else MintContainer
                                isRunning -> MaterialTheme.colorScheme.primaryContainer
                                else -> MaterialTheme.colorScheme.surfaceContainerHigh
                            }
                            val timerFg = when {
                                isRunning && isBreak -> if (darkTheme) DarkOnMintContainer else OnMintContainer
                                isRunning -> MaterialTheme.colorScheme.onPrimaryContainer
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            }
                            MetaPill(
                                icon = if (isRunning && isBreak) Icons.Rounded.Coffee else Icons.Rounded.Timer,
                                text = when {
                                    compactMetadata && hasActiveProgress ->
                                        TimeFormatting.formatDurationClock(snap.phaseRemainingSeconds)
                                    compactMetadata ->
                                        "${snap.totalWorkPeriods}×${item.effectiveWorkMinutes}m"
                                    isRunning && isBreak ->
                                        "Break ${snap.currentPeriodIndex} • ${TimeFormatting.formatDurationClock(snap.phaseRemainingSeconds)}"
                                    else ->
                                        "${snap.currentPeriodIndex}/${snap.totalWorkPeriods} • ${TimeFormatting.formatDurationClock(snap.phaseRemainingSeconds)}"
                                },
                                containerColor = timerBg,
                                contentColor = timerFg
                            )
                        }

                        if (compactMetadata && item.isRecurring) {
                            CompactIconMetaPill(
                                icon = Icons.Rounded.Repeat,
                                contentDescription = item.recurrenceSummary(),
                                modifier = Modifier.testTag("compact_repeat_pill_${item.id}")
                            )
                        } else if (boundBadge != null) {
                            MetaPill(
                                icon = if (item.recurrenceSeriesFinished) Icons.Rounded.CheckCircle else Icons.Rounded.EventRepeat,
                                text = boundBadge,
                                containerColor = if (item.recurrenceSeriesFinished) {
                                    MaterialTheme.colorScheme.tertiaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                },
                                contentColor = if (item.recurrenceSeriesFinished) {
                                    MaterialTheme.colorScheme.onTertiaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.testTag("recurrence_bound_badge_${item.id}")
                            )
                        }

                        DeadlineBadge(
                            deadlineMillis = item.deadlineMillis,
                            nowMillis = nowMillis,
                            isDone = isDone,
                            modifier = if (isDeadlineOverdue) Modifier.testTag("overdue_badge_${item.id}") else Modifier
                        )

                        if (item.priorityEnum == WorkPriority.HIGH && !isDone) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.errorContainer,
                                contentColor = MaterialTheme.colorScheme.onErrorContainer
                            ) {
                                Text(
                                    text = "Urgent",
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
}

@Composable
fun ProjectAccentBadge(
    project: Project,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val darkTheme = LocalIsDarkTheme.current
    Surface(
        shape = RoundedCornerShape(50),
        color = project.accent.badgeContainerColor(darkTheme),
        contentColor = project.accent.badgeContentColor(darkTheme),
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .then(
                if (onClick != null) {
                    Modifier.clickable(role = Role.Button, onClick = onClick)
                } else {
                    Modifier
                }
            )
    ) {
        Row(
            modifier = Modifier.padding(
                start = 10.dp,
                end = if (onClick != null) 7.dp else 10.dp,
                top = if (onClick != null) 6.dp else 4.dp,
                bottom = if (onClick != null) 6.dp else 4.dp
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = project.icon.vector,
                contentDescription = null,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = project.name,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (onClick != null) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = "Open ${project.name}",
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}

@Composable
fun InboxAccentBadge(
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .then(
                if (onClick != null) {
                    Modifier.clickable(role = Role.Button, onClick = onClick)
                } else {
                    Modifier
                }
            )
    ) {
        Row(
            modifier = Modifier.padding(
                start = 10.dp,
                end = if (onClick != null) 7.dp else 10.dp,
                top = if (onClick != null) 6.dp else 4.dp,
                bottom = if (onClick != null) 6.dp else 4.dp
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Inbox,
                contentDescription = null,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = SharedRecurrenceEngine.INBOX_DISPLAY_NAME,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (onClick != null) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = "Open Inbox",
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}

@Composable
fun DeadlineBadge(
    deadlineMillis: Long,
    nowMillis: Long,
    isDone: Boolean,
    modifier: Modifier = Modifier
) {
    val is24Hour = TimeFormatting.is24Hour(LocalContext.current)
    val display = TimeFormatting.formatDeadlineCountdown(deadlineMillis, nowMillis, isDone, is24Hour = is24Hour)
    if (display.urgency == SharedDeadlineUrgency.NONE) return
    val darkTheme = LocalIsDarkTheme.current

    // The `when` is exhaustive over SharedDeadlineUrgency, so a future enum addition is a
    // compile error here instead of a silent fall-through.
    val (bg, fg) = when (display.urgency) {
        SharedDeadlineUrgency.OVERDUE -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
        SharedDeadlineUrgency.CRITICAL -> (if (darkTheme) DarkAmberContainer else AmberContainer) to (if (darkTheme) DarkOnAmberContainer else OnAmberContainer)
        SharedDeadlineUrgency.SOON -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
        SharedDeadlineUrgency.UPCOMING -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
        SharedDeadlineUrgency.COMFORTABLE -> MaterialTheme.colorScheme.surfaceContainerHigh to MaterialTheme.colorScheme.onSurfaceVariant
        SharedDeadlineUrgency.DONE -> (if (darkTheme) DarkMintContainer else MintContainer) to (if (darkTheme) DarkOnMintContainer else OnMintContainer)
        SharedDeadlineUrgency.NONE -> MaterialTheme.colorScheme.surfaceContainerHigh to MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        shape = RoundedCornerShape(50),
        color = bg,
        contentColor = fg,
        modifier = modifier
    ) {
        Text(
            text = display.label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun MetaPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    contentColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = containerColor,
        contentColor = contentColor,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall
            )
        }
    }
}

@Composable
fun CompactIconMetaPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    contentColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = containerColor,
        contentColor = contentColor,
        modifier = modifier
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                modifier = Modifier.size(13.dp)
            )
        }
    }
}

@Composable
fun GoogleProfileAvatar(
    photoUrl: String?,
    initials: String,
    size: Dp,
    containerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    contentColor: Color = MaterialTheme.colorScheme.onPrimaryContainer,
    textStyle: TextStyle = MaterialTheme.typography.titleSmall,
    contentDescription: String? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    Surface(
        shape = CircleShape,
        color = containerColor,
        contentColor = contentColor,
        modifier = modifier.size(size)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = initials,
                style = textStyle
            )
            val normalizedUrl = photoUrl?.trim().orEmpty()
            if (normalizedUrl.isNotEmpty()) {
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(normalizedUrl)
                        .crossfade(true)
                        .build(),
                    contentDescription = contentDescription,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(size)
                        .clip(CircleShape)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun EmptyStateCard(
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val haptics = rememberExpressiveHaptics()
    val actionInteraction = remember { MutableInteractionSource() }
    Card(
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_empty_tasks),
                contentDescription = title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth(0.72f)
                    .height(150.dp)
                    .clip(RoundedCornerShape(24.dp))
            )
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                textAlign = TextAlign.Center
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            if (!actionLabel.isNullOrBlank() && onAction != null) {
                FilledTonalButton(
                    onClick = {
                        haptics.select()
                        onAction()
                    },
                    shapes = ButtonDefaults.shapes(),
                    interactionSource = actionInteraction,
                    modifier = Modifier
                        .height(48.dp)
                        .bouncyPressScale(actionInteraction)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(actionLabel, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

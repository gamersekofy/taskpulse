package com.example.ui.sheets

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.PomodoroPhase
import com.example.data.PomodoroSnapshot
import com.example.data.Project
import com.example.data.WorkItem
import com.example.data.WorkStatus
import com.example.data.toShared
import com.example.shared.ProjectStatsCalculator
import com.example.shared.SharedRecurrenceEngine
import com.example.shared.SharedWorkspaceFilter
import com.example.ui.TimeFormatting
import com.example.ui.components.WalletBreakAccentInk
import com.example.ui.components.WalletBreakTintDark
import com.example.ui.components.WalletBreakTintLight
import com.example.ui.components.WalletExpiryPill
import com.example.ui.components.WalletOvertimeInk
import com.example.ui.components.WalletPomodoroBarsTray
import com.example.ui.components.bouncyPressScale
import com.example.ui.components.formatWalletExpiryTag
import com.example.ui.components.rememberExpressiveHaptics
import com.example.ui.components.walletCardStyleFor
import com.example.ui.theme.CountdownCondensedMediumStyle
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.MonoBadgeStyle

/**
 * Experimental wallet-card-tinted media player header for [WorkItemDetailSheet].
 *
 * Uses the task's deterministic cycling wallet color, expressive display-font watermark, frosted
 * [WalletPomodoroBarsTray] (with wavy active progress bar), and centered transport controls for
 * previous period, play/pause, and next period.
 */
@Composable
internal fun WorkItemMediaPlayerCard(
    item: WorkItem,
    project: Project?,
    walletCandidates: List<WorkItem>,
    nowMillis: Long,
    snap: PomodoroSnapshot,
    isDone: Boolean,
    isRunning: Boolean,
    readOnly: Boolean,
    onStartOrPause: () -> Unit,
    onRewindPhase: (() -> Unit)?,
    onAdvancePhase: () -> Unit,
    onOpenProject: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val haptics = rememberExpressiveHaptics()
    val darkTheme = LocalIsDarkTheme.current
    val isBreak = !isDone && snap.currentPhase == PomodoroPhase.BREAK
    val isOvertime = !isDone && snap.overtimeSeconds > 0L

    val baseStyle = remember(walletCandidates, item.id) {
        walletCardStyleFor(walletCandidates, item)
    }
    val targetBg = if (isBreak) {
        lerp(baseStyle.background, if (darkTheme) WalletBreakTintDark else WalletBreakTintLight, 0.34f)
    } else {
        baseStyle.background
    }
    val cardBg by animateColorAsState(
        targetValue = targetBg,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "detail_player_bg"
    )
    val cardInk by animateColorAsState(
        targetValue = baseStyle.ink,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "detail_player_ink"
    )
    val phaseProgress by animateFloatAsState(
        targetValue = if (isDone) 1f else snap.phaseFraction.coerceIn(0f, 1f),
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "detail_player_progress"
    )
    val playCornerRadius by animateDpAsState(
        targetValue = if (isRunning) 20.dp else 32.dp,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium),
        label = "detail_player_play_corner"
    )

    val accentInk = when {
        isOvertime -> WalletOvertimeInk
        isBreak -> WalletBreakAccentInk
        else -> cardInk
    }

    val projectIcon = project?.icon?.vector ?: Icons.Rounded.Inbox
    val projectLabel = (project?.name ?: SharedRecurrenceEngine.INBOX_DISPLAY_NAME).uppercase()
    val expiryTag = remember(item.id, item.deadlineMillis, item.scheduledStartMillis, nowMillis / 60_000L) {
        formatWalletExpiryTag(item, nowMillis)
    }
    val isOverdue = remember(item.id, item.deadlineMillis, item.scheduledStartMillis, item.status, nowMillis / 60_000L) {
        !isDone && SharedWorkspaceFilter.isWorkItemOverdue(item.toShared(), nowMillis)
    }

    val phaseLabel = when {
        isDone -> "Complete"
        isOvertime -> "Overtime"
        isBreak -> "Break ${snap.currentPeriodIndex}"
        isRunning -> "Work ${snap.currentPeriodIndex} of ${snap.totalWorkPeriods} • Playing"
        else -> "Work ${snap.currentPeriodIndex} of ${snap.totalWorkPeriods}"
    }
    val countdownText = when {
        isDone -> "Done"
        isOvertime -> "+${TimeFormatting.formatDurationClock(snap.overtimeSeconds)}"
        else -> TimeFormatting.formatDurationClock(snap.phaseRemainingSeconds)
    }
    val phaseDurationSeconds = (if (isBreak) item.effectiveBreakMinutes else item.effectiveWorkMinutes) * 60L
    val phaseElapsedSeconds = (phaseDurationSeconds - snap.phaseRemainingSeconds).coerceAtLeast(0L)
    val planSubtitle = "${item.effectiveWorkPeriods}×${item.effectiveWorkMinutes}m" +
        if (item.effectiveBreakCount > 0L) " • ${item.effectiveBreakCount}×${item.effectiveBreakMinutes}m break" else ""

    val cardShape = RoundedCornerShape(28.dp)
    Surface(
        shape = cardShape,
        color = cardBg,
        contentColor = cardInk,
        shadowElevation = 3.dp,
        border = BorderStroke(1.dp, cardInk.copy(alpha = 0.10f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("detail_media_player_card")
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            // Soft cut-off display-font watermark cleared from semantics.
            Text(
                text = item.title,
                style = TextStyle(
                    fontFamily = baseStyle.fontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = (baseStyle.expandedFontSizeSp * 0.96f).sp,
                    lineHeight = (baseStyle.expandedFontSizeSp * 1.0f).sp,
                    letterSpacing = baseStyle.expandedLetterSpacingSp.sp,
                    color = cardInk.copy(alpha = 0.08f)
                ),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Clip,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(start = 14.dp, bottom = 104.dp)
                    .offset(y = baseStyle.titleOffsetYDp.dp)
                    .clearAndSetSemantics {}
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val badgeModifier = if (onOpenProject != null) {
                        Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable(
                                role = Role.Button,
                                onClick = {
                                    haptics.select()
                                    onOpenProject()
                                }
                            )
                            .testTag("detail_project_badge")
                    } else {
                        Modifier.testTag("detail_project_badge")
                    }
                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Row(
                            modifier = badgeModifier,
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(baseStyle.badgeShape)
                                    .background(cardInk),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = projectIcon,
                                    contentDescription = null,
                                    tint = cardBg,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                            Text(
                                text = projectLabel,
                                style = MonoBadgeStyle.copy(
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.8.sp,
                                    color = cardInk.copy(alpha = 0.80f)
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                        }
                    }

                    if (readOnly) {
                        Surface(
                            shape = CircleShape,
                            color = cardInk.copy(alpha = 0.14f),
                            contentColor = cardInk
                        ) {
                            Text(
                                text = "READ-ONLY",
                                style = MonoBadgeStyle.copy(
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    } else {
                        WalletExpiryPill(
                            label = expiryTag,
                            ink = if (isOverdue) WalletOvertimeInk else cardInk,
                            emphasized = isOverdue
                        )
                    }
                }

                val titleStyle = when {
                    item.title.length <= 36 -> MaterialTheme.typography.headlineSmall.copy(
                        fontWeight = FontWeight.Bold
                    )
                    item.title.length <= 68 -> MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.Bold,
                        lineHeight = 27.sp
                    )
                    else -> MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp,
                        lineHeight = 23.sp
                    )
                }
                Text(
                    text = item.title,
                    style = titleStyle,
                    color = cardInk,
                    maxLines = Int.MAX_VALUE,
                    overflow = TextOverflow.Clip,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("detail_media_player_title")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = phaseLabel,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = accentInk.copy(alpha = if (isBreak || isOvertime) 1f else 0.78f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = planSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = cardInk.copy(alpha = 0.70f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Text(
                        text = countdownText,
                        style = CountdownCondensedMediumStyle,
                        color = accentInk,
                        maxLines = 1,
                        softWrap = false
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    WalletPomodoroBarsTray(
                        slots = snap.slots,
                        cardBg = cardBg,
                        cardInk = cardInk,
                        accentInk = accentInk,
                        showPhaseProgress = !isDone,
                        phaseProgress = phaseProgress,
                        isRunning = isRunning,
                        modifier = Modifier.testTag("detail_player_bars_tray")
                    )

                    if (!isDone) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = TimeFormatting.formatDurationClock(phaseElapsedSeconds),
                                style = MonoBadgeStyle.copy(
                                    fontSize = 11.sp,
                                    color = cardInk.copy(alpha = 0.72f)
                                )
                            )
                            Text(
                                text = TimeFormatting.formatDurationClock(phaseDurationSeconds),
                                style = MonoBadgeStyle.copy(
                                    fontSize = 11.sp,
                                    color = cardInk.copy(alpha = 0.72f)
                                )
                            )
                        }
                    }
                }

                if (!readOnly && !isDone) {
                    val canRewind = snap.previousSlot != null && onRewindPhase != null
                    val canAdvance = snap.nextSlot != null
                    val prevInteraction = remember { MutableInteractionSource() }
                    val playInteraction = remember { MutableInteractionSource() }
                    val nextInteraction = remember { MutableInteractionSource() }
                    val prevPressed by prevInteraction.collectIsPressedAsState()
                    val playPressed by playInteraction.collectIsPressedAsState()
                    val nextPressed by nextInteraction.collectIsPressedAsState()
                    val density = LocalDensity.current
                    val nudgePx = with(density) { 4.dp.toPx() }
                    val bounceSpring = remember {
                        spring<Float>(dampingRatio = 0.50f, stiffness = 480f)
                    }
                    // Post-layout graphicsLayer squash/stretch and neighbor nudge keep bounciness
                    // crisp while never shrinking measured width or truncating "Play" / "Pause".
                    val prevScale by animateFloatAsState(
                        targetValue = when {
                            prevPressed && canRewind -> 1.08f
                            playPressed -> 0.94f
                            else -> 1f
                        },
                        animationSpec = bounceSpring,
                        label = "detail_prev_scale"
                    )
                    val playScaleX by animateFloatAsState(
                        targetValue = when {
                            playPressed -> 1.035f
                            (prevPressed && canRewind) || (nextPressed && canAdvance) -> 0.97f
                            else -> 1f
                        },
                        animationSpec = bounceSpring,
                        label = "detail_play_scale_x"
                    )
                    val playScaleY by animateFloatAsState(
                        targetValue = if (playPressed) 0.94f else 1f,
                        animationSpec = bounceSpring,
                        label = "detail_play_scale_y"
                    )
                    val nextScale by animateFloatAsState(
                        targetValue = when {
                            nextPressed && canAdvance -> 1.08f
                            playPressed -> 0.94f
                            else -> 1f
                        },
                        animationSpec = bounceSpring,
                        label = "detail_next_scale"
                    )
                    val prevShift by animateFloatAsState(
                        targetValue = if (playPressed) -nudgePx else 0f,
                        animationSpec = bounceSpring,
                        label = "detail_prev_shift"
                    )
                    val nextShift by animateFloatAsState(
                        targetValue = if (playPressed) nudgePx else 0f,
                        animationSpec = bounceSpring,
                        label = "detail_next_shift"
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilledTonalIconButton(
                            onClick = {
                                if (canRewind) {
                                    haptics.select()
                                    onRewindPhase()
                                }
                            },
                            enabled = canRewind,
                            shape = CircleShape,
                            interactionSource = prevInteraction,
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = cardInk.copy(alpha = 0.14f),
                                contentColor = cardInk,
                                disabledContainerColor = cardInk.copy(alpha = 0.06f),
                                disabledContentColor = cardInk.copy(alpha = 0.30f)
                            ),
                            modifier = Modifier
                                .size(56.dp)
                                .graphicsLayer {
                                    scaleX = prevScale
                                    scaleY = prevScale
                                    translationX = prevShift
                                }
                                .testTag("detail_previous_period_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SkipPrevious,
                                contentDescription = snap.previousSlot?.let { "Previous period: ${it.label}" }
                                    ?: "No previous period",
                                modifier = Modifier.size(28.dp)
                            )
                        }

                        Button(
                            onClick = {
                                haptics.confirm()
                                onStartOrPause()
                            },
                            shape = RoundedCornerShape(playCornerRadius),
                            interactionSource = playInteraction,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = cardInk,
                                contentColor = cardBg
                            ),
                            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 0.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(64.dp)
                                .graphicsLayer {
                                    scaleX = playScaleX
                                    scaleY = playScaleY
                                }
                                .testTag("detail_media_play_pause_button")
                        ) {
                            Icon(
                                imageVector = if (isRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(28.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            val actionLabel = ProjectStatsCalculator.mediaPlayerPrimaryLabel(
                                isRunning = isRunning,
                                isPaused = item.statusEnum == WorkStatus.PAUSED
                            )
                            Text(
                                text = actionLabel,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 18.sp
                                ),
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Visible
                            )
                        }

                        FilledTonalIconButton(
                            onClick = {
                                if (canAdvance) {
                                    haptics.select()
                                    onAdvancePhase()
                                }
                            },
                            enabled = canAdvance,
                            shape = CircleShape,
                            interactionSource = nextInteraction,
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = cardInk.copy(alpha = 0.14f),
                                contentColor = cardInk,
                                disabledContainerColor = cardInk.copy(alpha = 0.06f),
                                disabledContentColor = cardInk.copy(alpha = 0.30f)
                            ),
                            modifier = Modifier
                                .size(56.dp)
                                .graphicsLayer {
                                    scaleX = nextScale
                                    scaleY = nextScale
                                    translationX = nextShift
                                }
                                .testTag("detail_media_next_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SkipNext,
                                contentDescription = if (isBreak) "Skip Break" else "Next Period",
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }
                } else if (isDone) {
                    Surface(
                        shape = CircleShape,
                        color = cardInk.copy(alpha = 0.12f),
                        contentColor = cardInk,
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Session complete",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                            )
                        }
                    }
                }
            }
        }
    }
}

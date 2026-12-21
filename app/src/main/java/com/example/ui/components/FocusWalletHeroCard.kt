package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material.icons.rounded.MoreTime
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroup
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.data.PomodoroPhase
import com.example.data.PomodoroSlot
import com.example.data.Project
import com.example.data.WorkItem
import com.example.data.WorkStatus
import com.example.data.toShared
import com.example.shared.SharedCardMaterial
import com.example.shared.SharedWorkspaceFilter
import com.example.ui.DashboardData
import com.example.ui.theme.CountdownCondensedLargeStyle
import com.example.ui.theme.CountdownCondensedMediumStyle
import com.example.ui.theme.ExpressiveCookieShape
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.LocalPulseDensity
import com.example.ui.theme.LocalPulseFontScale
import com.example.ui.theme.MonoBadgeStyle
import com.example.ui.theme.SplitPillEndShape
import com.example.ui.theme.SplitPillStartShape
import com.example.ui.theme.scaledBy
import com.example.ui.TimeFormatting

internal val WalletBreakTintLight = Color(0xFFC2F2DE)
internal val WalletBreakTintDark = Color(0xFFB5EBD5)
internal val WalletBreakAccentInk = Color(0xFF0A6847)
internal val WalletOvertimeInk = Color(0xFF9E1B1B)

internal const val FOCUS_PEEK_TUCK_OVERLAP_DP = 28f
private val FocusPeekTuckOverlap = FOCUS_PEEK_TUCK_OVERLAP_DP.dp

/**
 * Unified Focus Pomodoro hero styled in the exact wallet-card visual grammar across idle,
 * running, and paused states. When multiple queued tasks are available and no timer is running,
 * up to two compressed colored card edges peek beneath the hero; tapping them opens the
 * full-screen [FocusTaskWalletOverlay].
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun FocusWalletHeroCard(
    item: WorkItem,
    project: Project?,
    focusCandidates: List<WorkItem>,
    data: DashboardData,
    nowMillis: Long,
    isActiveOrPaused: Boolean,
    showSwitcherTrigger: Boolean,
    hasNotificationPermission: Boolean,
    canPostPromotedLiveUpdates: Boolean,
    isAndroid16OrAbove: Boolean,
    compactMode: Boolean,
    onTogglePauseResume: () -> Unit,
    onAdvancePhase: () -> Unit,
    onComplete: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onOpenLiveUpdateSettings: () -> Unit,
    onInspectItem: () -> Unit,
    onOpenSwitcher: () -> Unit,
    onContinueToday: (() -> Unit)? = null,
    onMoveToTomorrow: (() -> Unit)? = null,
    onResetSession: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val haptics = rememberExpressiveHaptics()
    var showPausedControls by rememberSaveable(item.id, item.status) { mutableStateOf(false) }
    val effects = LocalVisualEffectsConfig.current
    val foilEnabled = effects.iridescentFoil
    val foilTilt by rememberFoilTiltState(enabled = foilEnabled, reducedMotion = effects.reducedMotion)
    val darkTheme = LocalIsDarkTheme.current
    val density = LocalPulseDensity.current
    val fontScale = LocalPulseFontScale.current

    val isRunning = item.statusEnum == WorkStatus.IN_PROGRESS
    val snap = item.computePomodoroSnapshot(nowMillis)
    val isBreak = isActiveOrPaused && snap.currentPhase == PomodoroPhase.BREAK
    val isOvertime = isActiveOrPaused && snap.overtimeSeconds > 0L
    val elapsedWork = item.liveElapsedSeconds(nowMillis)

    val rawStyleIdx = remember(focusCandidates, item.id) {
        walletRawCardStyleIndexFor(focusCandidates, item)
    }
    val baseStyleIdx = remember(rawStyleIdx) { walletCardStyleIndex(rawStyleIdx) }
    val baseStyle = WalletCardStyles[baseStyleIdx]
    val heroMaterial = remember(item.cardFinishOverride, rawStyleIdx) {
        SharedCardMaterial.resolveForItem(item.cardFinishOverride, rawStyleIdx)
    }
    val targetBg = if (isBreak) {
        lerp(baseStyle.background, if (darkTheme) WalletBreakTintDark else WalletBreakTintLight, 0.34f)
    } else {
        baseStyle.background
    }
    val cardBg by animateColorAsState(
        targetValue = targetBg,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "wallet_hero_bg"
    )
    val cardInk by animateColorAsState(
        targetValue = baseStyle.ink,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "wallet_hero_ink"
    )
    val phaseProgress by animateFloatAsState(
        targetValue = if (isActiveOrPaused) snap.phaseFraction else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "wallet_hero_phase_progress"
    )

    val peekCandidates = remember(focusCandidates, item.id, showSwitcherTrigger) {
        if (!showSwitcherTrigger) {
            emptyList()
        } else {
            val others = focusCandidates.filter { it.id != item.id }
            (if (others.isNotEmpty()) others else focusCandidates).take(2)
        }
    }

    val cardShape = RoundedCornerShape(28.dp)
    val projectIcon = project?.icon?.vector ?: Icons.Rounded.Inbox
    val projectLabel = (project?.name ?: "Inbox").uppercase()
    val expiryTag = remember(item.id, item.deadlineMillis, item.scheduledStartMillis, nowMillis / 60_000L) {
        formatWalletExpiryTag(item, nowMillis)
    }
    val isOverdue = remember(item.id, item.deadlineMillis, item.scheduledStartMillis, item.status, nowMillis / 60_000L) {
        SharedWorkspaceFilter.isWorkItemOverdue(item.toShared(), nowMillis)
    }
    val innerPadding = if (compactMode || density.isCompact) 16.dp else 20.dp

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            shape = cardShape,
            color = cardBg,
            shadowElevation = if (peekCandidates.isNotEmpty()) 4.dp else 1.dp,
            border = BorderStroke(1.dp, cardInk.copy(alpha = 0.08f)),
            modifier = Modifier
                .fillMaxWidth()
                .zIndex(3f)
                .cardTilt3d(maxDegrees = 3.6f, shape = cardShape)
                .cardMaterialFinish(
                    material = heroMaterial,
                    enabled = foilEnabled,
                    tilt = foilTilt,
                    cornerRadius = 28.dp,
                    strength = if (isActiveOrPaused) 0.90f else 1.0f,
                    addHeroRimCatchlight = true
                )
                .clip(cardShape)
                .clickable(onClick = onInspectItem)
                .testTag(if (isActiveOrPaused) "live_session_hero_card" else "idle_focus_hero_card")
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .animateContentSize(
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        )
                    )
            ) {
                // Decorative cut-off display typography watermark matching FocusTaskWalletOverlay.
                // Cleared from semantics so TalkBack and onNodeWithText read the crisp title once.
                val watermarkAlpha = when {
                    foilEnabled && heroMaterial.hasChromaticLetters && isActiveOrPaused -> 0.54f
                    foilEnabled && heroMaterial.hasChromaticLetters -> 0.88f
                    foilEnabled && heroMaterial.hasSteelLetters && isActiveOrPaused -> 0.14f
                    foilEnabled && heroMaterial.hasSteelLetters -> 0.19f
                    foilEnabled && isActiveOrPaused -> 0.058f
                    foilEnabled -> 0.082f
                    isActiveOrPaused -> 0.065f
                    else -> 0.095f
                }
                val watermarkBaseStyle = TextStyle(
                    fontFamily = baseStyle.fontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = (baseStyle.expandedFontSizeSp * if (isActiveOrPaused) 0.92f else 1.0f).sp,
                    lineHeight = (baseStyle.expandedFontSizeSp * 0.98f).sp,
                    letterSpacing = baseStyle.expandedLetterSpacingSp.sp
                )
                Text(
                    text = item.title,
                    style = when {
                        foilEnabled && heroMaterial.hasChromaticLetters -> watermarkBaseStyle.copy(
                            brush = buildChromaticLetterBrush(
                                tilt = foilTilt,
                                widthPx = 920f,
                                heightPx = 260f
                            ),
                            alpha = watermarkAlpha
                        )
                        foilEnabled && heroMaterial.hasSteelLetters -> watermarkBaseStyle.copy(
                            brush = buildSteelLetterBrush(
                                baseColor = cardInk,
                                tilt = foilTilt,
                                widthPx = 920f,
                                heightPx = 260f
                            ),
                            alpha = watermarkAlpha
                        )
                        else -> watermarkBaseStyle.copy(color = cardInk.copy(alpha = watermarkAlpha))
                    },
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Clip,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .padding(start = 14.dp, bottom = if (isActiveOrPaused) 96.dp else 68.dp)
                        .offset(y = baseStyle.titleOffsetYDp.dp)
                        .clearAndSetSemantics {}
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(innerPadding),
                    verticalArrangement = Arrangement.spacedBy(if (compactMode || density.isCompact) 10.dp else 14.dp)
                ) {
                    // Header: shaped project emblem + uppercase project tag + phase or expiry badge.
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(baseStyle.badgeShape)
                                .background(cardInk),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = projectIcon,
                                contentDescription = null,
                                tint = cardBg,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        Text(
                            text = projectLabel,
                            style = MonoBadgeStyle.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp,
                                color = cardInk.copy(alpha = 0.78f)
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )

                        if (isActiveOrPaused) {
                            val phaseBadge = when {
                                isOvertime -> "OVERTIME"
                                !isRunning && isBreak -> "BREAK ${snap.currentPeriodIndex} • PAUSED"
                                !isRunning -> "WORK ${snap.currentPeriodIndex}/${snap.totalWorkPeriods} • PAUSED"
                                isBreak -> "BREAK ${snap.currentPeriodIndex}/${snap.totalBreakCount.coerceAtLeast(1L)}"
                                else -> "WORK ${snap.currentPeriodIndex}/${snap.totalWorkPeriods}"
                            }
                            Surface(
                                shape = CircleShape,
                                color = when {
                                    isOvertime -> WalletOvertimeInk.copy(alpha = 0.16f)
                                    isBreak -> WalletBreakAccentInk.copy(alpha = 0.16f)
                                    isRunning -> cardInk
                                    else -> cardInk.copy(alpha = 0.14f)
                                }
                            ) {
                                Text(
                                    text = phaseBadge,
                                    style = MonoBadgeStyle.copy(
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 0.5.sp,
                                        color = when {
                                            isOvertime -> WalletOvertimeInk
                                            isBreak -> WalletBreakAccentInk
                                            isRunning -> cardBg
                                            else -> cardInk
                                        }
                                    ),
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        } else {
                            WalletExpiryPill(
                                label = expiryTag,
                                ink = cardInk,
                                emphasized = isOverdue
                            )
                        }

                        if (item.statusEnum == WorkStatus.PAUSED && onResetSession != null) {
                            IconButton(
                                onClick = {
                                    haptics.select()
                                    showPausedControls = !showPausedControls
                                },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("paused_hero_${item.id}_options_toggle")
                            ) {
                                Icon(
                                    imageVector = if (showPausedControls) Icons.Rounded.Close else Icons.Rounded.MoreTime,
                                    contentDescription = if (showPausedControls) "Hide paused options" else "Paused options",
                                    tint = cardInk.copy(alpha = 0.88f),
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }

                    if (item.statusEnum == WorkStatus.PAUSED && onResetSession != null) {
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
                                    onResetSession()
                                },
                                showDateActions = onContinueToday != null && onMoveToTomorrow != null,
                                collapsible = false,
                                testTagPrefix = "paused_hero_${item.id}"
                            )
                        }
                    }

                    if (isActiveOrPaused) {
                        val accentInk = when {
                            isOvertime -> WalletOvertimeInk
                            isBreak -> WalletBreakAccentInk
                            else -> cardInk
                        }
                        val countdownText = if (isOvertime) {
                            "+${TimeFormatting.formatDurationClock(snap.overtimeSeconds)}"
                        } else {
                            TimeFormatting.formatDurationClock(snap.phaseRemainingSeconds)
                        }
                        val planSummary = buildString {
                            append("${snap.totalWorkPeriods}×${item.effectiveWorkMinutes}m")
                            if (snap.totalBreakCount > 0L) {
                                append(" • ${snap.totalBreakCount}×${item.effectiveBreakMinutes}m")
                            }
                        }

                        if (compactMode) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = cardInk,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(end = 12.dp)
                                )
                                Text(
                                    text = countdownText,
                                    style = CountdownCondensedMediumStyle.scaledBy(fontScale),
                                    color = accentInk,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        } else {
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = cardInk,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Bottom
                            ) {
                                Column {
                                    Text(
                                        text = when {
                                            isOvertime -> "Overtime"
                                            isBreak -> "Break left"
                                            else -> "Left"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = accentInk.copy(alpha = 0.78f)
                                    )
                                    Text(
                                        text = countdownText,
                                        style = CountdownCondensedLargeStyle.scaledBy(fontScale),
                                        color = accentInk,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }

                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = "${TimeFormatting.formatDurationClock(elapsedWork)} done",
                                        style = MonoBadgeStyle.scaledBy(fontScale),
                                        color = cardInk.copy(alpha = 0.80f),
                                        maxLines = 1
                                    )
                                    Text(
                                        text = planSummary,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = cardInk.copy(alpha = 0.72f),
                                        maxLines = 1
                                    )
                                }
                            }
                        }

                        if (!hasNotificationPermission || (isAndroid16OrAbove && !canPostPromotedLiveUpdates)) {
                            LiveUpdateStatusChip(
                                hasPermission = hasNotificationPermission,
                                canPostPromoted = canPostPromotedLiveUpdates,
                                isAndroid16OrAbove = isAndroid16OrAbove,
                                onRequestPermission = onRequestNotificationPermission,
                                onOpenSettings = onOpenLiveUpdateSettings
                            )
                        }

                        WalletPomodoroBarsTray(
                            slots = snap.slots,
                            cardBg = cardBg,
                            cardInk = cardInk,
                            accentInk = accentInk,
                            showPhaseProgress = true,
                            phaseProgress = phaseProgress,
                            isRunning = isRunning,
                            modifier = Modifier.testTag("hero_pomodoro_bars_tray")
                        )

                        // Bouncy non-wrapping controls: proportional weights + horizontal padding
                        // slack so pressing a button compresses padding instead of wrapping text.
                        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                            val showDoneLabel = maxWidth >= 296.dp && fontScale <= 1.12f
                            val hasNext = snap.nextSlot != null
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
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
                                            containerColor = cardInk,
                                            contentColor = cardBg
                                        ),
                                        contentPadding = PaddingValues(horizontal = 10.dp),
                                        modifier = Modifier
                                            .weight(if (hasNext) 1.26f else 1f)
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
                                            colors = ButtonDefaults.filledTonalButtonColors(
                                                containerColor = cardInk.copy(alpha = 0.14f),
                                                contentColor = cardInk
                                            ),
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
                                if (showDoneLabel) {
                                    FilledTonalButton(
                                        onClick = {
                                            haptics.confirm()
                                            onComplete()
                                        },
                                        shapes = ButtonDefaults.shapes(),
                                        interactionSource = completeInteraction,
                                        colors = ButtonDefaults.filledTonalButtonColors(
                                            containerColor = cardInk.copy(alpha = 0.14f),
                                            contentColor = cardInk
                                        ),
                                        contentPadding = PaddingValues(horizontal = 14.dp),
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
                                        Spacer(Modifier.width(5.dp))
                                        Text(
                                            text = "Done",
                                            style = MaterialTheme.typography.labelLarge,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Clip
                                        )
                                    }
                                } else {
                                    FilledTonalIconButton(
                                        onClick = {
                                            haptics.confirm()
                                            onComplete()
                                        },
                                        interactionSource = completeInteraction,
                                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                                            containerColor = cardInk.copy(alpha = 0.14f),
                                            contentColor = cardInk
                                        ),
                                        modifier = Modifier
                                            .size(48.dp)
                                            .bouncyPressScale(completeInteraction)
                                            .testTag("hero_complete_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.CheckCircle,
                                            contentDescription = "Mark complete",
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        // Idle selected task inside the exact same wallet card frame.
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                color = cardInk,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            val planLine = buildString {
                                append("${item.effectiveWorkPeriods}×${item.effectiveWorkMinutes}m focus")
                                if (item.effectiveBreakCount > 0L) {
                                    append(" • ${item.effectiveBreakCount}×${item.effectiveBreakMinutes}m break")
                                }
                            }
                            Text(
                                text = planLine,
                                style = MaterialTheme.typography.bodyMedium,
                                color = cardInk.copy(alpha = 0.76f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        WalletPomodoroBarsTray(
                            slots = snap.slots,
                            cardBg = cardBg,
                            cardInk = cardInk,
                            accentInk = cardInk,
                            showPhaseProgress = false,
                            phaseProgress = 0f,
                            isRunning = false,
                            isIdle = true,
                            modifier = Modifier.testTag("hero_pomodoro_bars_tray")
                        )

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val primaryInteraction = remember { MutableInteractionSource() }
                            Button(
                                onClick = {
                                    haptics.confirm()
                                    onTogglePauseResume()
                                },
                                shapes = ButtonDefaults.shapes(),
                                interactionSource = primaryInteraction,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = cardInk,
                                    contentColor = cardBg
                                ),
                                contentPadding = PaddingValues(horizontal = 20.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .bouncyPressScale(primaryInteraction)
                                    .testTag("idle_start_focus_button")
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "Start focus",
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }

                            if (!hasNotificationPermission) {
                                FilledTonalButton(
                                    onClick = onRequestNotificationPermission,
                                    shapes = ButtonDefaults.shapes(),
                                    colors = ButtonDefaults.filledTonalButtonColors(
                                        containerColor = cardInk.copy(alpha = 0.14f),
                                        contentColor = cardInk
                                    ),
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Text(
                                        text = "Enable alerts",
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Peeking stacked wallet card edge(s) directly under the hero card; tapping opens the
        // full-screen FocusTaskWalletOverlay.
        if (peekCandidates.isNotEmpty()) {
            val frontCandidate = peekCandidates.first()
            val frontRawStyleIdx = walletRawCardStyleIndexFor(focusCandidates, frontCandidate)
            val frontStyleIdx = walletCardStyleIndex(frontRawStyleIdx)
            val frontStyle = WalletCardStyles[frontStyleIdx]
            val frontProject = data.projectFor(frontCandidate.projectId)
            val backCandidate = peekCandidates.getOrNull(1)
            val backRawStyleIdx = backCandidate?.let { walletRawCardStyleIndexFor(focusCandidates, it) }
            val backStyleIdx = backRawStyleIdx?.let { walletCardStyleIndex(it) }
            val backStyle = backStyleIdx?.let { WalletCardStyles[it] }
            val stackInteraction = remember { MutableInteractionSource() }
            val isStackHovered by stackInteraction.collectIsHoveredAsState()
            val hoverPeekFactor by animateFloatAsState(
                targetValue = if (isStackHovered) 1f else 0f,
                animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                label = "focus_peek_hover"
            )

            val frontVisibleHeight = if (backStyle != null) 42.dp else 48.dp
            val backVisibleHeight = 12.dp
            val frontTotalHeight = FocusPeekTuckOverlap + frontVisibleHeight
            val backTotalHeight = FocusPeekTuckOverlap + backVisibleHeight
            val frontShape = RoundedCornerShape(
                topStart = 22.dp,
                topEnd = 22.dp,
                bottomStart = 26.dp,
                bottomEnd = 26.dp
            )
            val backShape = RoundedCornerShape(
                topStart = 20.dp,
                topEnd = 20.dp,
                bottomStart = 24.dp,
                bottomEnd = 24.dp
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .zIndex(1f)
                    .tuckUpward(FocusPeekTuckOverlap)
                    .pointerHoverIcon(PointerIcon.Hand)
                    .semantics(mergeDescendants = true) {
                        contentDescription = "Switch task, ${focusCandidates.size} in queue"
                    }
                    .clickable(
                        interactionSource = stackInteraction,
                        indication = null,
                        role = Role.Button,
                        onClick = {
                            haptics.select()
                            onOpenSwitcher()
                        }
                    )
                    .testTag("focus_switch_task_button"),
                contentAlignment = Alignment.TopCenter
            ) {
                if (backStyle != null && backStyleIdx != null) {
                    Surface(
                        shape = backShape,
                        color = backStyle.background,
                        border = BorderStroke(1.dp, backStyle.ink.copy(alpha = 0.10f)),
                        modifier = Modifier
                            .fillMaxWidth(0.84f)
                            .padding(top = frontVisibleHeight)
                            .height(backTotalHeight)
                            .graphicsLayer {
                                translationY = hoverPeekFactor * 4.dp.toPx()
                            }
                            .cardMaterialFinish(
                                material = SharedCardMaterial.resolveForItem(backCandidate?.cardFinishOverride, backRawStyleIdx ?: backStyleIdx),
                                enabled = foilEnabled,
                                tilt = foilTilt,
                                cornerRadius = 24.dp,
                                strength = 0.65f
                            )
                            .clip(backShape)
                            .indication(stackInteraction, ripple(bounded = true, color = backStyle.ink))
                            .zIndex(1f)
                    ) {}
                }

                Surface(
                    shape = frontShape,
                    color = frontStyle.background,
                    border = BorderStroke(1.dp, frontStyle.ink.copy(alpha = 0.12f)),
                    shadowElevation = 2.dp,
                    modifier = Modifier
                        .fillMaxWidth(0.93f)
                        .height(frontTotalHeight)
                        .graphicsLayer {
                            translationY = hoverPeekFactor * 2.5.dp.toPx()
                        }
                        .cardMaterialFinish(
                            material = SharedCardMaterial.resolveForItem(frontCandidate.cardFinishOverride, frontRawStyleIdx),
                            enabled = foilEnabled,
                            tilt = foilTilt,
                            cornerRadius = 26.dp,
                            strength = 0.78f
                        )
                        .clip(frontShape)
                        .indication(stackInteraction, ripple(bounded = true, color = frontStyle.ink))
                        .zIndex(2f)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .fillMaxHeight()
                            .padding(
                                top = FocusPeekTuckOverlap,
                                start = 14.dp,
                                end = 14.dp
                            ),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(frontStyle.badgeShape)
                                .background(frontStyle.ink),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = frontProject?.icon?.vector ?: Icons.Rounded.Inbox,
                                contentDescription = null,
                                tint = frontStyle.background,
                                modifier = Modifier.size(12.dp)
                            )
                        }
                        Text(
                            text = frontCandidate.title,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = frontStyle.ink.copy(alpha = 0.88f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SwapHoriz,
                                contentDescription = null,
                                tint = frontStyle.ink.copy(alpha = 0.78f),
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "${focusCandidates.size}",
                                style = MonoBadgeStyle.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = frontStyle.ink.copy(alpha = 0.82f)
                                ),
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Matching empty wallet-slot card displayed when there are no open tasks queued for focus. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun FocusWalletEmptyCard(
    hasNotificationPermission: Boolean,
    compactMode: Boolean,
    onRequestNotificationPermission: () -> Unit,
    onCreateWorkItem: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = rememberExpressiveHaptics()
    val density = LocalPulseDensity.current
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("idle_focus_hero_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(if (compactMode || density.isCompact) 16.dp else 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(ExpressiveCookieShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Timer,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "No tasks yet",
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Add a task to start focusing.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val primaryInteraction = remember { MutableInteractionSource() }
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
                    Text("Add task", maxLines = 1, softWrap = false)
                }
                if (!hasNotificationPermission) {
                    FilledTonalButton(
                        onClick = onRequestNotificationPermission,
                        shapes = ButtonDefaults.shapes(),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text("Enable alerts", maxLines = 1, softWrap = false)
                    }
                }
            }
        }
    }
}

/**
 * Translucent tonal pill tray holding the segmented Pomodoro overview strip and (optionally) the
 * wavy active-session progress bar so both stay crisp over decorative card-art watermarks across
 * all four wallet colors and the mint break tint.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun WalletPomodoroBarsTray(
    slots: List<PomodoroSlot>,
    cardBg: Color,
    cardInk: Color,
    accentInk: Color,
    showPhaseProgress: Boolean,
    phaseProgress: Float,
    isRunning: Boolean,
    isIdle: Boolean = false,
    modifier: Modifier = Modifier
) {
    val trayColor = lerp(cardBg, cardInk, 0.09f).copy(alpha = 0.88f)
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = trayColor,
        border = BorderStroke(1.dp, cardInk.copy(alpha = 0.14f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PomodoroTimelineStrip(
                slots = slots,
                workAccent = if (isIdle) cardInk.copy(alpha = 0.72f) else cardInk,
                breakActiveColor = if (isIdle) WalletBreakAccentInk.copy(alpha = 0.72f) else WalletBreakAccentInk,
                breakUpcomingColor = WalletBreakAccentInk.copy(alpha = 0.36f),
                upcomingWorkColor = cardInk.copy(alpha = 0.24f)
            )
            if (showPhaseProgress) {
                LinearWavyProgressIndicator(
                    progress = { phaseProgress.coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(12.dp),
                    color = accentInk,
                    trackColor = cardInk.copy(alpha = 0.24f),
                    amplitude = { p -> if (isRunning && p > 0f && p < 1f) 1f else 0f }
                )
            }
        }
    }
}

/**
 * Lays out the composable shifted upward by [overlap] while shrinking its reported height by the
 * same amount, so a peeking card tucks cleanly behind the rounded bottom corners of the card above
 * without leaving dead empty space below the stack.
 */
private fun Modifier.tuckUpward(overlap: Dp): Modifier = this.layout { measurable, constraints ->
    val overlapPx = overlap.roundToPx()
    val placeable = measurable.measure(constraints)
    val reportedHeight = (placeable.height - overlapPx).coerceAtLeast(0)
    layout(placeable.width, reportedHeight) {
        placeable.placeRelative(0, -overlapPx)
    }
}


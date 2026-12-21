package com.example.wear.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PlayArrow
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
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.wear.compose.material3.Card
import androidx.wear.compose.material3.CardDefaults
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.SurfaceTransformation
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.minimumInteractiveComponentSize
import androidx.wear.compose.material3.ripple
import com.example.shared.SharedCardMaterial
import com.example.shared.SharedPomodoroSlot
import com.example.shared.SharedProject
import com.example.shared.SharedRecurrenceEngine
import com.example.shared.SharedTimeFormatting
import com.example.shared.SharedWorkItem
import com.example.shared.SharedWorkspaceFilter
import com.example.wear.data.WatchProjectIcon
import com.example.wear.data.WatchWorkStatus
import com.example.wear.data.snapshot
import com.example.wear.data.statusEnum
import com.example.wear.ui.icons.WatchSyncAndEditorIcons
import com.example.wear.ui.icons.WatchTimerAndNotificationIcons
import com.example.wear.ui.rememberNow
import com.example.wear.ui.theme.WatchJetBrainsMonoFamily
import com.example.wear.ui.theme.watchCountdownLargeStyle

internal val WatchWalletBreakTint = Color(0xFFB5EBD5)
internal val WatchWalletBreakInk = Color(0xFF0A6847)
internal val WatchWalletOvertimeInk = Color(0xFF9E1B1B)

internal fun watchWalletRawStyleIndexFor(
    candidates: List<SharedWorkItem>,
    item: SharedWorkItem
): Int {
    val idx = candidates.indexOfFirst { it.id == item.id }
    return if (idx >= 0) idx else item.id.hashCode()
}

internal fun watchWalletCardStyleIndexFor(
    candidates: List<SharedWorkItem>,
    item: SharedWorkItem
): Int = watchWalletCardStyleIndex(watchWalletRawStyleIndexFor(candidates, item))

internal fun watchWalletCardStyleFor(
    candidates: List<SharedWorkItem>,
    item: SharedWorkItem
): WatchWalletCardStyle = WatchWalletCardStyles[watchWalletCardStyleIndexFor(candidates, item)]

/**
 * Unified compact wallet-styled Focus hero card for Wear OS covering idle, running, and paused
 * states. Uses the same 4-color cycling palette and expressive badge shapes as
 * [WatchWalletTaskCard] and tucks a peeking switch-task card edge beneath the rounded bottom
 * corners whenever multiple queued items exist and the timer is not actively running.
 */
@Composable
internal fun WatchWalletHeroCard(
    item: SharedWorkItem,
    project: SharedProject?,
    focusCandidates: List<SharedWorkItem>,
    transformation: SurfaceTransformation? = null,
    onStartOrResume: () -> Unit,
    onPause: () -> Unit,
    onNext: () -> Unit,
    onComplete: () -> Unit,
    onInspect: () -> Unit,
    onSwitchTask: () -> Unit,
    onContinueToday: (() -> Unit)? = null,
    onMoveToTomorrow: (() -> Unit)? = null,
    onResetSession: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val status = item.statusEnum()
    val isRunning = status == WatchWorkStatus.IN_PROGRESS
    val isPaused = status == WatchWorkStatus.PAUSED
    val isActiveOrPaused = isRunning || isPaused
    var showPausedControls by rememberSaveable(item.id, item.status) { mutableStateOf(false) }

    val staticSnap = remember(item) { item.snapshot(0L) }
    val isBreak = isActiveOrPaused && staticSnap.currentPhase == "BREAK"

    val effects = LocalWatchVisualEffectsConfig.current
    val foilTiltState = rememberWatchFoilTiltState(
        enabled = effects.iridescentFoil,
        reducedMotion = effects.reducedMotion,
        isAmbient = effects.isAmbient
    )
    val rawStyleIdx = remember(focusCandidates, item.id) {
        watchWalletRawStyleIndexFor(focusCandidates, item)
    }
    val baseStyleIdx = remember(rawStyleIdx) { watchWalletCardStyleIndex(rawStyleIdx) }
    val baseStyle = WatchWalletCardStyles[baseStyleIdx]
    val heroMaterial = remember(item.cardFinishOverride, rawStyleIdx) {
        SharedCardMaterial.resolveForItem(item.cardFinishOverride, rawStyleIdx)
    }
    val foilEnabled = effects.iridescentFoil && !effects.isAmbient
    val cardBg by animateColorAsState(
        targetValue = if (isBreak) lerp(baseStyle.background, WatchWalletBreakTint, 0.34f) else baseStyle.background,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "watch_wallet_hero_bg"
    )
    val cardInk by animateColorAsState(
        targetValue = baseStyle.ink,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "watch_wallet_hero_ink"
    )
    val badgeVector = project?.let { WatchProjectIcon.safeValueOf(it.iconKey).vector }
        ?: WatchSyncAndEditorIcons.Inbox
    val projectLabel = (project?.name ?: SharedRecurrenceEngine.INBOX_DISPLAY_NAME).uppercase()
    val cardShape = RoundedCornerShape(24.dp)

    val peekCandidates = remember(focusCandidates, item.id, isRunning) {
        if (isRunning || focusCandidates.size <= 1) {
            emptyList()
        } else {
            focusCandidates.filter { it.id != item.id }.take(2)
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("watch_wallet_hero_card"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Card(
            onClick = onInspect,
            shape = cardShape,
            transformation = transformation,
            border = BorderStroke(1.dp, cardInk.copy(alpha = 0.14f)),
            colors = CardDefaults.cardColors(
                containerColor = cardBg,
                contentColor = cardInk
            ),
            contentPadding = PaddingValues(0.dp),
            modifier = Modifier
                .fillMaxWidth()
                .zIndex(3f)
                .testTag(if (isActiveOrPaused) "watch_active_wallet_card" else "watch_idle_hero_card")
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(cardShape)
                    .watchCardMaterialFinish(
                        material = heroMaterial,
                        tiltProvider = { foilTiltState.value },
                        cornerRadius = 24.dp,
                        addHeroRimCatchlight = true
                    )
            ) {
                val watermarkAlpha = when {
                    foilEnabled && heroMaterial.hasChromaticLetters && isActiveOrPaused -> 0.56f
                    foilEnabled && heroMaterial.hasChromaticLetters -> 0.86f
                    foilEnabled && heroMaterial.hasSteelLetters && isActiveOrPaused -> 0.14f
                    foilEnabled && heroMaterial.hasSteelLetters -> 0.19f
                    foilEnabled && isActiveOrPaused -> 0.056f
                    foilEnabled -> 0.090f
                    isActiveOrPaused -> 0.065f
                    else -> 0.105f
                }
                val watermarkBaseStyle = TextStyle(
                    fontFamily = baseStyle.fontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = (baseStyle.watermarkSizeSp * 1.15f).sp,
                    lineHeight = (baseStyle.watermarkSizeSp * 1.18f).sp
                )
                Text(
                    text = item.title,
                    style = when {
                        foilEnabled && heroMaterial.hasChromaticLetters -> watermarkBaseStyle.copy(
                            brush = buildWatchChromaticLetterBrush(
                                widthPx = 460f,
                                heightPx = 160f
                            ),
                            alpha = watermarkAlpha
                        )
                        foilEnabled && heroMaterial.hasSteelLetters -> watermarkBaseStyle.copy(
                            brush = buildWatchSteelLetterBrush(
                                baseColor = cardInk,
                                tilt = androidx.compose.ui.geometry.Offset.Zero,
                                widthPx = 460f,
                                heightPx = 160f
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
                        .padding(start = 10.dp, bottom = 36.dp)
                        .offset(y = baseStyle.watermarkOffsetYDp.dp)
                        .clearAndSetSemantics {}
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 11.dp, end = 11.dp, top = 10.dp, bottom = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(baseStyle.badgeShape)
                                .background(cardInk),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = badgeVector,
                                contentDescription = null,
                                tint = cardBg,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                        Text(
                            text = projectLabel,
                            style = TextStyle(
                                fontFamily = WatchJetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.sp,
                                letterSpacing = 0.5.sp,
                                color = cardInk.copy(alpha = 0.78f)
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        WatchWalletHeaderPill(
                            item = item,
                            isRunning = isRunning,
                            isPaused = isPaused,
                            cardInk = cardInk,
                            cardBg = cardBg
                        )
                        if (isPaused && onResetSession != null) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(cardInk.copy(alpha = if (showPausedControls) 0.22f else 0.12f))
                                    .clickable(role = Role.Button) {
                                        showPausedControls = !showPausedControls
                                    }
                                    .testTag("watch_paused_options_toggle")
                            ) {
                                Icon(
                                    imageVector = if (showPausedControls) Icons.Rounded.Close else WatchTimerAndNotificationIcons.Schedule,
                                    contentDescription = if (showPausedControls) "Hide paused options" else "Paused options",
                                    tint = cardInk,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }
                    }

                    if (isPaused && onResetSession != null) {
                        AnimatedVisibility(
                            visible = showPausedControls,
                            enter = expandVertically(expandFrom = Alignment.Top) + fadeIn(),
                            exit = shrinkVertically(shrinkTowards = Alignment.Top) + fadeOut()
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
                                    onResetSession()
                                },
                                showDateActions = onContinueToday != null && onMoveToTomorrow != null,
                                collapsible = false
                            )
                        }
                    }

                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.Bold,
                            lineHeight = 17.sp
                        ),
                        color = cardInk,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    if (isActiveOrPaused) {
                        WatchWalletLiveCountdownBlock(
                            item = item,
                            isRunning = isRunning,
                            cardInk = cardInk
                        )
                    } else {
                        val summary = buildString {
                            append("${item.effectiveWorkPeriods}×${item.effectiveWorkMinutes}m")
                            if (item.effectiveBreakCount > 0L) {
                                append(" • ${item.effectiveBreakCount}×${item.effectiveBreakMinutes}m rest")
                            }
                        }
                        Text(
                            text = summary,
                            style = TextStyle(
                                fontFamily = WatchJetBrainsMonoFamily,
                                fontWeight = FontWeight.Medium,
                                fontSize = 9.5.sp,
                                color = cardInk.copy(alpha = 0.72f)
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        WatchWalletPomodoroTray(
                            slots = staticSnap.slots,
                            phaseFraction = null,
                            ink = cardInk,
                            isBreak = false,
                            isOvertime = false
                        )
                    }

                    if (isActiveOrPaused) {
                        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                            val showLabel = maxWidth >= 164.dp
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val primaryInteraction = remember { MutableInteractionSource() }
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .clickable(
                                            interactionSource = primaryInteraction,
                                            indication = ripple(bounded = false),
                                            role = Role.Button,
                                            onClick = if (isRunning) onPause else onStartOrResume
                                        )
                                        .semantics {
                                            contentDescription = if (isRunning) "Pause session" else "Resume focus"
                                        }
                                        .testTag(if (isRunning) "watch_active_pause_button" else "watch_hero_start_button"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(38.dp)
                                            .clip(CircleShape)
                                            .background(cardInk)
                                            .padding(horizontal = 8.dp),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = if (isRunning) WatchTimerAndNotificationIcons.Pause else Icons.Rounded.PlayArrow,
                                            contentDescription = null,
                                            tint = cardBg,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        if (showLabel) {
                                            Spacer(Modifier.width(4.dp))
                                            Text(
                                                text = if (isRunning) "Pause" else "Resume",
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                color = cardBg,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }
                                    }
                                }

                                WatchWalletCircleAction(
                                    icon = WatchTimerAndNotificationIcons.SkipNext,
                                    contentDescription = "Next Pomodoro period",
                                    containerColor = cardInk.copy(alpha = 0.14f),
                                    contentColor = cardInk,
                                    onClick = onNext,
                                    testTag = "watch_active_next_button"
                                )
                                WatchWalletCircleAction(
                                    icon = Icons.Rounded.Check,
                                    contentDescription = "Complete item",
                                    containerColor = WatchWalletBreakInk.copy(alpha = 0.20f),
                                    contentColor = WatchWalletBreakInk,
                                    onClick = onComplete,
                                    testTag = "watch_active_complete_button"
                                )
                            }
                        }
                    } else {
                        val startInteraction = remember { MutableInteractionSource() }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .clickable(
                                    interactionSource = startInteraction,
                                    indication = ripple(bounded = false),
                                    role = Role.Button,
                                    onClick = onStartOrResume
                                )
                                .testTag("watch_hero_start_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(38.dp)
                                    .clip(CircleShape)
                                    .background(cardInk)
                                    .padding(horizontal = 12.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = null,
                                    tint = cardBg,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = "Start Focus",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = cardBg,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }
            }
        }

        if (peekCandidates.isNotEmpty()) {
            val tuckOverlap = 16.dp
            val nextCandidate = peekCandidates.first()
            val nextRawStyleIdx = remember(focusCandidates, nextCandidate.id) {
                watchWalletRawStyleIndexFor(focusCandidates, nextCandidate)
            }
            val nextStyleIdx = remember(nextRawStyleIdx) { watchWalletCardStyleIndex(nextRawStyleIdx) }
            val nextStyle = WatchWalletCardStyles[nextStyleIdx]
            val backCandidate = peekCandidates.getOrNull(1)
            val backRawStyleIdx = backCandidate?.let { cand ->
                remember(focusCandidates, cand.id) { watchWalletRawStyleIndexFor(focusCandidates, cand) }
            }
            val backStyle = backRawStyleIdx?.let { WatchWalletCardStyles[watchWalletCardStyleIndex(it)] }

            val peekShape = RoundedCornerShape(
                topStart = 18.dp,
                topEnd = 18.dp,
                bottomStart = 22.dp,
                bottomEnd = 22.dp
            )
            val backShape = RoundedCornerShape(
                topStart = 16.dp,
                topEnd = 16.dp,
                bottomStart = 18.dp,
                bottomEnd = 18.dp
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .zIndex(1f)
                    .layout { measurable, constraints ->
                        val tuckPx = tuckOverlap.roundToPx()
                        val placeable = measurable.measure(constraints)
                        layout(placeable.width, (placeable.height - tuckPx).coerceAtLeast(0)) {
                            placeable.placeRelative(0, -tuckPx)
                        }
                    }
                    .clickable(
                        role = Role.Button,
                        onClick = onSwitchTask
                    )
                    .semantics(mergeDescendants = true) {
                        contentDescription = "Switch task, ${focusCandidates.size} available"
                    }
                    .testTag("watch_hero_switch_button"),
                contentAlignment = Alignment.TopCenter
            ) {
                if (backCandidate != null && backStyle != null && backRawStyleIdx != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.84f)
                            .padding(top = 34.dp)
                            .height(tuckOverlap + 10.dp)
                            .clip(backShape)
                            .background(backStyle.background)
                            .watchCardMaterialFinish(
                                material = SharedCardMaterial.resolveForItem(backCandidate.cardFinishOverride, backRawStyleIdx),
                                tiltProvider = { foilTiltState.value },
                                cornerRadius = 18.dp,
                                strength = 0.58f
                            )
                            .border(
                                width = 1.dp,
                                color = backStyle.ink.copy(alpha = 0.12f),
                                shape = backShape
                            )
                            .zIndex(1f)
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.93f)
                        .height(tuckOverlap + 30.dp)
                        .clip(peekShape)
                        .background(nextStyle.background)
                        .watchCardMaterialFinish(
                            material = SharedCardMaterial.resolveForItem(nextCandidate.cardFinishOverride, nextRawStyleIdx),
                            tiltProvider = { foilTiltState.value },
                            cornerRadius = 22.dp,
                            strength = 0.68f
                        )
                        .border(
                            width = 1.dp,
                            color = nextStyle.ink.copy(alpha = 0.14f),
                            shape = peekShape
                        )
                        .padding(top = tuckOverlap, start = 11.dp, end = 11.dp)
                        .zIndex(2f),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(15.dp)
                                .clip(nextStyle.badgeShape)
                                .background(nextStyle.ink)
                        )
                        Text(
                            text = nextCandidate.title,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = nextStyle.ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            imageVector = WatchSyncAndEditorIcons.SwapHoriz,
                            contentDescription = null,
                            tint = nextStyle.ink.copy(alpha = 0.8f),
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = focusCandidates.size.toString(),
                            style = TextStyle(
                                fontFamily = WatchJetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.5.sp,
                                color = nextStyle.ink
                            ),
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WatchWalletHeaderPill(
    item: SharedWorkItem,
    isRunning: Boolean,
    isPaused: Boolean,
    cardInk: Color,
    cardBg: Color
) {
    val now by rememberNow(periodMillis = 60_000L)
    val snap = item.snapshot(if (isRunning) now else 0L)
    val isOvertime = isRunning && snap.overtimeSeconds > 0L
    val isBreak = (isRunning || isPaused) && snap.currentPhase == "BREAK"
    val isOverdue = !isRunning && !isPaused && SharedWorkspaceFilter.isWorkItemOverdue(item, now)

    val label = when {
        isOvertime -> "OVER"
        isPaused -> "PAUSED"
        isRunning && isBreak -> "BRK ${snap.currentPeriodIndex}"
        isRunning -> "${snap.currentPeriodIndex}/${snap.totalWorkPeriods}"
        else -> formatWatchWalletExpiryTag(item, now)
    }
    val bg = when {
        isOvertime || isOverdue -> WatchWalletOvertimeInk.copy(alpha = 0.16f)
        isBreak -> WatchWalletBreakInk.copy(alpha = 0.16f)
        isRunning -> cardInk
        else -> cardInk.copy(alpha = 0.12f)
    }
    val fg = when {
        isOvertime || isOverdue -> WatchWalletOvertimeInk
        isBreak -> WatchWalletBreakInk
        isRunning -> cardBg
        else -> cardInk
    }
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(bg)
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(
            text = label,
            style = TextStyle(
                fontFamily = WatchJetBrainsMonoFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 8.5.sp,
                letterSpacing = 0.3.sp,
                color = fg
            ),
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
internal fun WatchWalletLiveCountdownBlock(
    item: SharedWorkItem,
    isRunning: Boolean,
    cardInk: Color
) {
    val now by rememberNow(periodMillis = if (isRunning) 1_000L else 60_000L)
    val snap = item.snapshot(if (isRunning) now else 0L)
    val isBreak = snap.currentPhase == "BREAK"
    val isOvertime = snap.overtimeSeconds > 0L
    val accent = when {
        isOvertime -> WatchWalletOvertimeInk
        isBreak -> WatchWalletBreakInk
        else -> cardInk
    }
    val clockText = if (isOvertime) {
        "+${SharedTimeFormatting.formatDurationClock(snap.overtimeSeconds)}"
    } else {
        SharedTimeFormatting.formatDurationClock(snap.phaseRemainingSeconds)
    }
    val phaseText = when {
        isOvertime -> "Overtime"
        isBreak -> "Break ${snap.currentPeriodIndex}"
        else -> "Work ${snap.currentPeriodIndex} of ${snap.totalWorkPeriods}"
    }
    val effects = LocalWatchVisualEffectsConfig.current

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            Text(
                text = clockText,
                style = watchCountdownLargeStyle().copy(
                    fontSize = 30.sp,
                    lineHeight = 32.sp
                ),
                color = accent,
                maxLines = 1
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.padding(bottom = 3.dp)
            ) {
                if (effects.glowProgressRings && isRunning) {
                    WatchGlowingProgressRing(
                        progress = snap.phaseFraction,
                        color = accent,
                        trackColor = cardInk.copy(alpha = 0.16f),
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Text(
                    text = phaseText,
                    style = TextStyle(
                        fontFamily = WatchJetBrainsMonoFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 9.sp,
                        color = cardInk.copy(alpha = 0.74f)
                    ),
                    maxLines = 1
                )
            }
        }

        WatchWalletPomodoroTray(
            slots = snap.slots,
            phaseFraction = snap.phaseFraction,
            ink = cardInk,
            isBreak = isBreak,
            isOvertime = isOvertime
        )
    }
}

@Composable
internal fun WatchWalletPomodoroTray(
    slots: List<SharedPomodoroSlot>,
    phaseFraction: Float?,
    ink: Color,
    isBreak: Boolean,
    isOvertime: Boolean,
    modifier: Modifier = Modifier
) {
    val activeFill = when {
        isOvertime -> WatchWalletOvertimeInk
        isBreak -> WatchWalletBreakInk
        else -> ink
    }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(ink.copy(alpha = 0.10f))
            .border(0.75.dp, ink.copy(alpha = 0.14f), RoundedCornerShape(10.dp))
            .padding(horizontal = 7.dp, vertical = 5.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (slots.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                slots.forEach { slot ->
                    val segColor = when {
                        slot.isBreak && slot.isActive -> WatchWalletBreakInk
                        slot.isBreak && slot.isCompleted -> WatchWalletBreakInk.copy(alpha = 0.65f)
                        slot.isBreak -> WatchWalletBreakInk.copy(alpha = 0.28f)
                        slot.isActive -> activeFill
                        slot.isCompleted -> ink.copy(alpha = 0.68f)
                        else -> ink.copy(alpha = 0.18f)
                    }
                    Box(
                        modifier = Modifier
                            .weight(slot.durationMinutes.toFloat().coerceAtLeast(1f))
                            .height(if (slot.isActive) 5.dp else 3.5.dp)
                            .clip(CircleShape)
                            .background(segColor)
                    )
                }
            }
        }
        if (phaseFraction != null) {
            val animated by animateFloatAsState(
                targetValue = phaseFraction.coerceIn(0f, 1f),
                animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
                label = "watch_wallet_phase_bar"
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.5.dp)
                    .clip(CircleShape)
                    .background(ink.copy(alpha = 0.16f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(animated)
                        .height(3.5.dp)
                        .clip(CircleShape)
                        .background(activeFill)
                )
            }
        }
    }
}

@Composable
internal fun WatchWalletCircleAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    containerColor: Color,
    contentColor: Color,
    onClick: () -> Unit,
    testTag: String,
    enabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .size(48.dp)
            .clickable(
                enabled = enabled,
                interactionSource = interaction,
                indication = ripple(bounded = false, radius = 22.dp),
                role = Role.Button,
                onClick = onClick
            )
            .semantics { this.contentDescription = contentDescription }
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(if (enabled) containerColor else containerColor.copy(alpha = 0.45f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (enabled) contentColor else contentColor.copy(alpha = 0.42f),
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

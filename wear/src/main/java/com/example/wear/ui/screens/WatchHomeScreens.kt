package com.example.wear.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import com.example.wear.ui.icons.WatchTimerAndNotificationIcons
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.items
import androidx.wear.compose.foundation.lazy.itemsIndexed
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.material3.Button
import androidx.wear.compose.material3.ButtonDefaults
import androidx.wear.compose.material3.ButtonGroup
import androidx.wear.compose.material3.Card
import androidx.wear.compose.material3.CardDefaults
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.rememberOverscrollEffect
import androidx.wear.compose.material3.CircularProgressIndicatorDefaults
import androidx.wear.compose.material3.CompactButton
import androidx.wear.compose.material3.EdgeButton
import androidx.wear.compose.material3.FilledTonalButton
import androidx.wear.compose.material3.FilledTonalIconButton
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.IconButton
import androidx.wear.compose.material3.IconButtonDefaults
import androidx.wear.compose.material3.MaterialTheme
import com.example.wear.ui.components.WatchScreenScaffold as ScreenScaffold
import androidx.wear.compose.material3.SurfaceTransformation
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.lazy.rememberTransformationSpec
import androidx.wear.compose.material3.lazy.transformedHeight
import com.example.wear.ui.icons.WatchSyncAndEditorIcons
import com.example.shared.ProjectStatsCalculator
import com.example.shared.SharedPomodoroSnapshot
import com.example.shared.SharedProject
import com.example.shared.SharedRecurrenceEngine
import com.example.shared.SharedTimeFormatting
import com.example.shared.SharedWorkItem
import com.example.shared.SharedWorkspaceFilter
import com.example.shared.TodayProgressCalculator
import com.example.wear.data.SyncConnectionMode
import com.example.wear.data.WatchDashboardData
import com.example.wear.data.WatchProjectColor
import com.example.wear.data.WatchProjectIcon
import com.example.wear.data.WatchProjectStats
import com.example.wear.data.WatchWorkPriority
import com.example.wear.data.WatchWorkStatus
import com.example.wear.data.accentColor
import com.example.wear.data.snapshot
import com.example.wear.data.statusEnum
import com.example.wear.ui.components.LocalWatchVisualEffectsConfig
import com.example.wear.ui.components.WatchDeadlineChip
import com.example.wear.ui.rememberNow
import com.example.wear.ui.WatchListDefaults
import com.example.wear.ui.rememberRotaryFocusRequester
import com.example.wear.ui.rotaryScrollableList
import com.example.shared.SharedOpticalSpecs
import com.example.wear.ui.components.WatchBreathingFocusOrbBackdrop
import com.example.wear.ui.components.WatchGlowingProgressRing
import com.example.wear.ui.components.WatchLinearProgressBar
import com.example.wear.ui.components.WatchOverdueChip
import com.example.wear.ui.components.WatchPausedContinueRow
import com.example.wear.ui.components.WatchPomodoroSlotStrip
import com.example.wear.ui.components.WatchProjectBadge
import com.example.wear.ui.components.WatchPullToRefreshContainer
import com.example.wear.ui.components.WatchShimmerSkeleton
import com.example.wear.ui.components.WatchWalletCardStyles
import com.example.wear.ui.components.WatchWalletHeroCard
import com.example.wear.ui.components.WatchWalletTaskCard
import com.example.wear.ui.components.rememberWatchFoilTiltState
import com.example.wear.ui.components.WatchWorkItemCard
import com.example.wear.ui.components.formatWatchWalletExpiryTag
import com.example.wear.ui.components.rememberSurfaceTransformation
import com.example.wear.ui.components.watchWalletCardStyleIndex
import com.example.wear.ui.theme.WatchBreakMintColor
import com.example.wear.ui.theme.WatchUrgentCriticalColor
import com.example.wear.ui.theme.rememberWatchHaptics
import com.example.wear.ui.theme.watchCountdownLargeStyle
import com.example.wear.ui.theme.watchHeroSerifStyle
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun WatchFocusPage(
    data: WatchDashboardData,
    isAmbient: Boolean,
    hasNotificationPermission: Boolean,
    selectedFocusCandidateId: String? = null,
    hideOverdueInFocusSwitcher: Boolean = false,
    onRequestNotificationPermission: () -> Unit,
    onStartSession: (SharedWorkItem) -> Unit,
    onPauseSession: (SharedWorkItem) -> Unit,
    onAdvancePhase: (SharedWorkItem) -> Unit,
    onCompleteSession: (SharedWorkItem) -> Unit,
    onInspectItem: (SharedWorkItem) -> Unit,
    onOpenAccount: () -> Unit,
    onOpenFocusSwitcher: () -> Unit = {},
    onContinueToday: ((SharedWorkItem) -> Unit)? = null,
    onMoveToTomorrow: ((SharedWorkItem) -> Unit)? = null,
    onResetSession: ((SharedWorkItem) -> Unit)? = null,
    isRefreshing: Boolean = false,
    onRefresh: (() -> Unit)? = null
) {
    val activeItem = data.activeRunningItem
    if (isAmbient && activeItem != null) {
        // Ambient reading is supplied by the host at minute granularity via AmbientTickEffect.
        val ambientNow by rememberNow(periodMillis = 60_000L)
        WatchAmbientFocusOverlay(
            item = activeItem,
            project = data.projectFor(activeItem.projectId),
            nowMillis = ambientNow
        )
        return
    }

    val haptics = rememberWatchHaptics()
    val listState = rememberTransformingLazyColumnState()
    val transformationSpec = rememberTransformationSpec()
    val rotaryFocusRequester = rememberRotaryFocusRequester()

    val nowForFocus by rememberNow(periodMillis = 60_000L)
    val focusCandidates = remember(data.workItems, nowForFocus / 60_000L, hideOverdueInFocusSwitcher) {
        ProjectStatsCalculator.selectFocusCandidates(
            workItems = data.workItems,
            nowMillis = nowForFocus,
            maxCount = 6,
            includeOverdue = !hideOverdueInFocusSwitcher
        )
    }
    val completedItems = remember(data.workItems) {
        data.workItems.filter { it.statusEnum() == WatchWorkStatus.DONE }
            .sortedByDescending { it.updatedAtMillis }
            .take(5)
    }
    val heroCandidate = remember(
        selectedFocusCandidateId,
        data.workItems,
        data.pausedItem,
        focusCandidates
    ) {
        val chosen = selectedFocusCandidateId?.let { id ->
            data.workItems.firstOrNull { it.id == id && it.statusEnum() != WatchWorkStatus.DONE }
        }
        chosen ?: data.pausedItem ?: focusCandidates.firstOrNull()
    }
    val displayHeroId = (activeItem ?: heroCandidate)?.id
    LaunchedEffect(displayHeroId) {
        if (displayHeroId != null) {
            listState.scrollToItem(0)
        }
    }

    WatchPullToRefreshContainer(
        isRefreshing = isRefreshing,
        listState = listState,
        onRefresh = onRefresh
    ) {
        ScreenScaffold(
            scrollState = listState,
        edgeButton = {
            EdgeButton(
                onClick = {
                    haptics.select()
                    onOpenAccount()
                },
                colors = ButtonDefaults.buttonColors(),
                modifier = Modifier
                    .testTag("watch_settings_button")
                    .scrollable(
                        listState,
                        orientation = Orientation.Vertical,
                        reverseDirection = true,
                        overscrollEffect = rememberOverscrollEffect()
                    )
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(1.dp)
                ) {
                    Text(
                        text = "Settings",
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        softWrap = false
                    )
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    ) { contentPadding ->
        val effects = LocalWatchVisualEffectsConfig.current
        val displayHero = activeItem ?: heroCandidate
        val secondaryItemHorizontalPad = 0.dp
        val orbItem = activeItem ?: data.pausedItem
        val orbSnap = orbItem?.snapshot(0L)
        val orbState = SharedOpticalSpecs.resolveOrbState(
            hasActiveOrPaused = orbItem != null,
            isRunning = orbItem?.statusEnum() == WatchWorkStatus.IN_PROGRESS,
            isBreakPhase = orbSnap?.currentPhase == "BREAK",
            isOvertime = (orbSnap?.overtimeSeconds ?: 0L) > 0L
        )
        Box(modifier = Modifier.fillMaxSize()) {
            WatchBreathingFocusOrbBackdrop(
                orbState = orbState,
                enabled = effects.breathingFocusOrb,
                isAmbient = effects.isAmbient,
                reducedMotion = effects.reducedMotion,
                modifier = Modifier.matchParentSize()
            )
            TransformingLazyColumn(
                state = listState,
                contentPadding = WatchListDefaults.edgeAwareContentPaddingForEdgeButton(contentPadding),
                modifier = Modifier
                    .fillMaxSize()
                    // Clip to scaffold bounds so scrolled-out items do not overlap elements above.
                    .clipToBounds()
                    .rotaryScrollableList(listState, rotaryFocusRequester)
            ) {
            if (activeItem == null && data.syncMode == SyncConnectionMode.NEEDS_SETUP && !data.isReady) {
                item(key = "setup_banner") {
                    WatchUnlinkedBannerCard(
                        transformation = rememberSurfaceTransformation(transformationSpec),
                        modifier = Modifier.transformedHeight(this, transformationSpec),
                        onOpenAccount = onOpenAccount
                    )
                }
            }

            if (displayHero != null) {
                item(key = "wallet_hero") {
                    WatchWalletHeroCard(
                        item = displayHero,
                        project = data.projectFor(displayHero.projectId),
                        focusCandidates = focusCandidates,
                        transformation = null,
                        onStartOrResume = {
                            haptics.confirm()
                            onStartSession(displayHero)
                        },
                        onPause = {
                            haptics.confirm()
                            onPauseSession(displayHero)
                        },
                        onNext = {
                            haptics.confirm()
                            onAdvancePhase(displayHero)
                        },
                        onComplete = {
                            haptics.confirm()
                            onCompleteSession(displayHero)
                        },
                        onInspect = {
                            haptics.select()
                            onInspectItem(displayHero)
                        },
                        onSwitchTask = {
                            haptics.select()
                            onOpenFocusSwitcher()
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                if (displayHero.statusEnum() == WatchWorkStatus.PAUSED && onResetSession != null) {
                    item(key = "wallet_hero_continue") {
                        WatchPausedContinueRow(
                            onContinueToday = { onContinueToday?.invoke(displayHero) },
                            onMoveToTomorrow = { onMoveToTomorrow?.invoke(displayHero) },
                            onResetSession = { onResetSession(displayHero) },
                            showDateActions = onContinueToday != null && onMoveToTomorrow != null
                        )
                    }
                }

                if (!hasNotificationPermission) {
                    item(key = "notif_warning") {
                        WatchNotificationAlertCard(
                            transformation = rememberSurfaceTransformation(transformationSpec),
                            modifier = Modifier.transformedHeight(this, transformationSpec),
                            onEnable = onRequestNotificationPermission
                        )
                    }
                }
            } else if (!data.isReady && data.syncMode != SyncConnectionMode.NEEDS_SETUP && effects.shimmerLoading) {
                item(key = "focus_shimmer") {
                    WatchShimmerSkeleton()
                }
            } else {
                if (!hasNotificationPermission) {
                    item(key = "notif_warning_idle") {
                        WatchNotificationAlertCard(
                            transformation = rememberSurfaceTransformation(transformationSpec),
                            modifier = Modifier.transformedHeight(this, transformationSpec),
                            onEnable = onRequestNotificationPermission
                        )
                    }
                }
                if (true) {
                    item(key = "empty_focus") {
                        Card(
                            onClick = {},
                            enabled = false,
                            transformation = rememberSurfaceTransformation(transformationSpec),
                            modifier = Modifier
                                .transformedHeight(this, transformationSpec)
                                .fillMaxWidth()
                                .testTag("watch_focus_empty_card")
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "Ready to Focus",
                                    style = watchHeroSerifStyle(),
                                    color = MaterialTheme.colorScheme.primary,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = "Add or pick a work item in Today to start a Pomodoro sprint.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
            }

            if (completedItems.isNotEmpty()) {
                item(key = "completed_header") {
                    Box(modifier = Modifier.padding(horizontal = secondaryItemHorizontalPad)) {
                        WatchSectionLabel("Recently Completed")
                    }
                }
                items(completedItems, key = { "done_${it.id}" }) { item ->
                    WatchWorkItemCard(
                        item = item,
                        project = data.projectFor(item.projectId),
                        transformation = rememberSurfaceTransformation(transformationSpec),
                        modifier = Modifier
                            .transformedHeight(this, transformationSpec)
                            .padding(horizontal = secondaryItemHorizontalPad),
                        onInspect = {
                            haptics.select()
                            onInspectItem(item)
                        },
                        onToggleFocus = {}
                    )
                }
            }
        }
        }
    }
    }
}

@Composable
private fun ActivePomodoroHeroRing(
    item: SharedWorkItem,
    project: SharedProject?,
    ringHeight: Dp,
    onPause: () -> Unit,
    onNext: () -> Unit,
    onComplete: () -> Unit,
    onInspect: () -> Unit
) {
    val accent = item.accentColor(project)
    val buttonColor = if (item.pomodoroPhase == "BREAK") WatchBreakMintColor else accent.accent

    val pauseInteraction = remember { MutableInteractionSource() }
    val nextInteraction = remember { MutableInteractionSource() }
    val doneInteraction = remember { MutableInteractionSource() }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(ringHeight)
            .testTag("watch_active_pomodoro_ring"),
        contentAlignment = Alignment.Center
    ) {
        ActivePomodoroProgressRing(
            item = item,
            activeAccent = accent.accent
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 22.dp, bottom = 48.dp, start = 22.dp, end = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(0.dp, Alignment.CenterVertically)
        ) {
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(accent.badgeBg)
                    .padding(horizontal = 8.dp, vertical = 2.dp)
            ) {
                Text(
                    text = project?.name ?: SharedRecurrenceEngine.INBOX_DISPLAY_NAME,
                    style = watchHeroSerifStyle().copy(fontSize = MaterialTheme.typography.labelMedium.fontSize),
                    color = accent.badgeInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            ActivePomodoroReadout(
                item = item,
                activeAccent = accent.accent
            )

            Text(
                text = item.title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .clip(CircleShape)
                    .padding(horizontal = 6.dp)
            )

            Spacer(modifier = Modifier.height(2.dp))

            ButtonGroup(modifier = Modifier.fillMaxWidth()) {
                IconButton(
                    onClick = onPause,
                    interactionSource = pauseInteraction,
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = buttonColor,
                        contentColor = Color.Black
                    ),
                    modifier = Modifier
                        .height(46.dp)
                        .animateWidth(pauseInteraction)
                        .testTag("watch_active_pause_button")
                ) {
                    Icon(
                        imageVector = WatchTimerAndNotificationIcons.Pause,
                        contentDescription = "Pause session"
                    )
                }

                IconButton(
                    onClick = onNext,
                    interactionSource = nextInteraction,
                    colors = IconButtonDefaults.filledTonalIconButtonColors(),
                    modifier = Modifier
                        .height(46.dp)
                        .animateWidth(nextInteraction)
                        .testTag("watch_active_next_button")
                ) {
                    Icon(
                        imageVector = WatchTimerAndNotificationIcons.SkipNext,
                        contentDescription = "Next Pomodoro period"
                    )
                }

                IconButton(
                    onClick = onComplete,
                    interactionSource = doneInteraction,
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = WatchBreakMintColor.copy(alpha = 0.25f),
                        contentColor = WatchBreakMintColor
                    ),
                    modifier = Modifier
                        .height(46.dp)
                        .animateWidth(doneInteraction)
                        .testTag("watch_active_complete_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = "Complete item"
                    )
                }
            }
        }

        // Anchored cleanly above HorizontalPageIndicator dots so it stays visible and unobstructed on round displays.
        IconButton(
            onClick = onInspect,
            colors = IconButtonDefaults.iconButtonColors(
                contentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f)
            ),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 20.dp)
                .size(28.dp)
                .testTag("watch_active_details_button")
        ) {
            Icon(
                imageVector = Icons.Rounded.MoreVert,
                contentDescription = "Session options and details",
                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f),
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

internal data class WatchPomodoroArcSegment(
    val slotIndex: Int,
    val isBreak: Boolean,
    val startAngle: Float,
    val sweepAngle: Float,
    val fillFraction: Float
)

internal fun computeWatchPomodoroArcSegments(
    snap: SharedPomodoroSnapshot,
    startAngle: Float = -62f,
    totalSweepDegrees: Float = 304f,
    gapDegrees: Float = 5f
): List<WatchPomodoroArcSegment> {
    val slots = snap.slots
    if (slots.isEmpty()) {
        return listOf(
            WatchPomodoroArcSegment(
                slotIndex = 0,
                isBreak = snap.currentPhase == "BREAK",
                startAngle = startAngle,
                sweepAngle = totalSweepDegrees,
                fillFraction = snap.overallFraction.coerceIn(0f, 1f)
            )
        )
    }
    val count = slots.size
    val effectiveGap = if (count > 1) gapDegrees.coerceAtMost((totalSweepDegrees * 0.4f) / (count - 1)) else 0f
    val usableSweep = (totalSweepDegrees - effectiveGap * (count - 1)).coerceAtLeast(count * 4f)
    val totalMinutes = slots.sumOf { it.durationMinutes.coerceAtLeast(1L) }.toFloat().coerceAtLeast(1f)
    var cursor = startAngle
    return slots.mapIndexed { idx, slot ->
        val share = slot.durationMinutes.coerceAtLeast(1L).toFloat() / totalMinutes
        val sweep = (usableSweep * share).coerceAtLeast(2f)
        val fill = when {
            slot.isCompleted -> 1f
            slot.isActive -> snap.phaseFraction.coerceIn(0f, 1f)
            else -> 0f
        }
        val segment = WatchPomodoroArcSegment(
            slotIndex = idx,
            isBreak = slot.isBreak,
            startAngle = cursor,
            sweepAngle = sweep,
            fillFraction = fill
        )
        cursor += sweep + effectiveGap
        segment
    }
}

@Composable
private fun WatchPomodoroCircularRing(
    snap: SharedPomodoroSnapshot,
    activeColor: Color,
    breakColor: Color,
    trackColor: Color,
    strokeWidth: Dp,
    modifier: Modifier = Modifier
) {
    val latestSnap by rememberUpdatedState(snap)
    val latestActiveColor by rememberUpdatedState(activeColor)
    val latestBreakColor by rememberUpdatedState(breakColor)
    val latestTrackColor by rememberUpdatedState(trackColor)

    Canvas(modifier = modifier) {
        val strokePx = strokeWidth.toPx()
        val inset = strokePx / 2f
        val arcSize = Size(
            width = (size.width - strokePx).coerceAtLeast(1f),
            height = (size.height - strokePx).coerceAtLeast(1f)
        )
        val topLeft = Offset(inset, inset)
        val stroke = Stroke(width = strokePx, cap = StrokeCap.Round)
        val segments = computeWatchPomodoroArcSegments(latestSnap)

        segments.forEach { segment ->
            val segColor = if (segment.isBreak) latestBreakColor else latestActiveColor
            drawArc(
                color = latestTrackColor,
                startAngle = segment.startAngle,
                sweepAngle = segment.sweepAngle,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = stroke
            )
            if (segment.fillFraction > 0.002f) {
                drawArc(
                    color = segColor,
                    startAngle = segment.startAngle,
                    sweepAngle = (segment.sweepAngle * segment.fillFraction).coerceAtLeast(1.5f),
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = stroke
                )
            }
        }
    }
}

@Composable
private fun ActivePomodoroProgressRing(
    item: SharedWorkItem,
    activeAccent: Color
) {
    val now by rememberNow(periodMillis = 1_000L)
    val snap = item.snapshot(now)
    WatchPomodoroCircularRing(
        snap = snap,
        activeColor = activeAccent,
        breakColor = WatchBreakMintColor,
        trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        strokeWidth = 7.dp,
        modifier = Modifier
            .fillMaxSize()
            .padding(CircularProgressIndicatorDefaults.FullScreenPadding)
    )
}

@Composable
private fun ActivePomodoroReadout(
    item: SharedWorkItem,
    activeAccent: Color
) {
    val now by rememberNow(periodMillis = 1_000L)
    val snap = item.snapshot(now)
    val isBreak = snap.currentPhase == "BREAK"
    val ringColor = if (isBreak) WatchBreakMintColor else activeAccent
    val clockText = if (snap.overtimeSeconds > 0L) {
        "+${SharedTimeFormatting.formatDurationClock(snap.overtimeSeconds)}"
    } else {
        SharedTimeFormatting.formatDurationClock(snap.phaseRemainingSeconds)
    }
    val phaseLabel = if (isBreak) {
        "BREAK ${snap.currentPeriodIndex}"
    } else {
        "WORK ${snap.currentPeriodIndex} OF ${snap.totalWorkPeriods}"
    }

    Text(
        text = phaseLabel,
        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
        color = ringColor,
        maxLines = 1
    )

    Text(
        text = clockText,
        style = watchCountdownLargeStyle(),
        color = if (snap.overtimeSeconds > 0L) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onBackground,
        maxLines = 1
    )
}

@Composable
fun WatchAmbientFocusOverlay(
    item: SharedWorkItem,
    project: SharedProject?,
    nowMillis: Long
) {
    val snap = item.snapshot(nowMillis)
    val isBreak = snap.currentPhase == "BREAK"
    val ringColor = Color.White.copy(alpha = 0.55f)
    val elapsedMinutes = (item.liveElapsedSeconds(nowMillis) / 60L).coerceAtLeast(0L)
    val phaseReadout = if (snap.overtimeSeconds > 0L) {
        val overMins = (snap.overtimeSeconds / 60L).coerceAtLeast(1L)
        "+${overMins}m over"
    } else {
        val remMins = ((snap.phaseRemainingSeconds + 59L) / 60L).coerceAtLeast(1L)
        "${remMins}m left"
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
        contentAlignment = Alignment.Center
    ) {
        WatchPomodoroCircularRing(
            snap = snap,
            activeColor = ringColor,
            breakColor = ringColor.copy(alpha = 0.7f),
            trackColor = Color.DarkGray.copy(alpha = 0.35f),
            strokeWidth = 2.5.dp,
            modifier = Modifier
                .fillMaxSize()
                .padding(CircularProgressIndicatorDefaults.FullScreenPadding)
        )

        Column(
            modifier = Modifier.padding(top = 30.dp, start = 24.dp, end = 24.dp, bottom = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (project != null) {
                Text(
                    text = project.name,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.LightGray,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = if (isBreak) "BREAK ${snap.currentPeriodIndex}" else "WORK ${snap.currentPeriodIndex}/${snap.totalWorkPeriods}",
                style = MaterialTheme.typography.labelMedium,
                color = Color.LightGray
            )
            Text(
                text = phaseReadout,
                style = watchCountdownLargeStyle(),
                color = Color.White,
                maxLines = 1
            )
            Text(
                text = "${elapsedMinutes}m elapsed • ${item.title}",
                style = MaterialTheme.typography.bodySmall,
                color = Color.LightGray,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun IdleHeroFocusCard(
    item: SharedWorkItem,
    project: SharedProject?,
    transformation: SurfaceTransformation,
    modifier: Modifier = Modifier,
    canSwitch: Boolean = false,
    candidateCount: Int = 0,
    onStart: () -> Unit,
    onInspect: () -> Unit,
    onSwitchTask: () -> Unit = {}
) {
    val accent = item.accentColor(project)
    val snap = remember(item) { item.snapshot(0L) }
    val isPaused = item.statusEnum() == WatchWorkStatus.PAUSED

    Card(
        onClick = onInspect,
        transformation = transformation,
        border = BorderStroke(1.2.dp, accent.accent.copy(alpha = 0.7f)),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = modifier
            .fillMaxWidth()
            .testTag("watch_idle_hero_card")
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isPaused) "PAUSED SPRINT" else "UP NEXT",
                    style = MaterialTheme.typography.labelSmall,
                    color = accent.accent
                )
                if (item.deadlineMillis > 0L) {
                    WatchDeadlineChip(item.deadlineMillis, isDone = false)
                }
            }

            Text(
                text = item.title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Text(
                text = buildString {
                    append("${project?.name ?: SharedRecurrenceEngine.INBOX_DISPLAY_NAME} • ")
                    append("${item.effectiveWorkPeriods}×${item.effectiveWorkMinutes}m")
                    if (item.effectiveBreakCount > 0L) append(" + ${item.effectiveBreakCount}×${item.effectiveBreakMinutes}m rest")
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            WatchPomodoroSlotStrip(slots = snap.slots, accentColor = accent.accent)

            val heroBoundBadge = remember(item) { item.recurrenceBoundBadge() }
            if (heroBoundBadge != null) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.secondaryContainer)
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = heroBoundBadge,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Button(
                onClick = onStart,
                colors = ButtonDefaults.buttonColors(
                    containerColor = accent.accent,
                    contentColor = Color.Black
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("watch_hero_start_button"),
                icon = {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                },
                label = {
                    Text(if (isPaused) "Resume Focus" else "Start Focus")
                }
            )

            if (canSwitch) {
                FilledTonalButton(
                    onClick = onSwitchTask,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("watch_hero_switch_button"),
                    icon = {
                        Icon(
                            imageVector = WatchSyncAndEditorIcons.SwapHoriz,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = {
                        Text(
                            text = if (candidateCount > 0) "Switch Task ($candidateCount)" else "Switch Task",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                )
            }
        }
    }
}

@Composable
fun WatchFocusSwitcherScreen(
    data: WatchDashboardData,
    selectedCandidateId: String?,
    hideOverdueInFocusSwitcher: Boolean = false,
    onSelectCandidate: (SharedWorkItem) -> Unit,
    onPickRandom: ((SharedWorkItem, List<SharedWorkItem>) -> Unit)? = null
) {
    val haptics = rememberWatchHaptics()
    val effects = LocalWatchVisualEffectsConfig.current
    val foilTiltState = rememberWatchFoilTiltState(
        enabled = effects.iridescentFoil,
        reducedMotion = effects.reducedMotion,
        isAmbient = effects.isAmbient
    )
    val listState = rememberTransformingLazyColumnState()
    val transformationSpec = rememberTransformationSpec()
    val rotaryFocusRequester = rememberRotaryFocusRequester()
    LaunchedEffect(Unit) {
        runCatching { rotaryFocusRequester.requestFocus() }
    }
    val now by rememberNow(periodMillis = 60_000L)
    val candidates = remember(data.workItems, now / 60_000L, hideOverdueInFocusSwitcher) {
        ProjectStatsCalculator.selectFocusCandidates(
            workItems = data.workItems,
            nowMillis = now,
            maxCount = 6,
            includeOverdue = !hideOverdueInFocusSwitcher
        )
    }

    ScreenScaffold(scrollState = listState) { contentPadding ->
        TransformingLazyColumn(
            state = listState,
            contentPadding = WatchListDefaults.edgeAwareContentPadding(contentPadding),
            modifier = Modifier
                .fillMaxSize()
                .clipToBounds()
                .rotaryScrollableList(listState, rotaryFocusRequester)
                .testTag("watch_focus_switcher_screen")
        ) {
            item(key = "fs_header") {
                Text(
                    text = "Switch Focus",
                    style = watchHeroSerifStyle(),
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }

            if (candidates.size >= 2 && onPickRandom != null) {
                item(key = "fs_random") {
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        FilledTonalIconButton(
                            onClick = {
                                val picked = ProjectStatsCalculator.pickRandomCandidate(
                                    candidates = candidates,
                                    currentId = selectedCandidateId,
                                    idSelector = { it.id }
                                )
                                if (picked != null) {
                                    haptics.confirm()
                                    onPickRandom(picked, candidates)
                                }
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("watch_focus_random_button")
                        ) {
                            Icon(
                                imageVector = WatchSyncAndEditorIcons.Shuffle,
                                contentDescription = "Pick random task",
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }

            if (candidates.isEmpty()) {
                item(key = "fs_empty") {
                    Card(
                        onClick = {},
                        enabled = false,
                        transformation = rememberSurfaceTransformation(transformationSpec),
                        modifier = Modifier
                            .transformedHeight(this, transformationSpec)
                            .fillMaxWidth()
                    ) {
                        Text(
                            text = "No open tasks to focus on.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            } else {
                itemsIndexed(candidates, key = { _, it -> "fs_cand_${it.id}" }) { index, item ->
                    val project = data.projectFor(item.projectId)
                    val selected = item.id == selectedCandidateId
                    val isPaused = item.statusEnum() == WatchWorkStatus.PAUSED
                    val isOverdue = SharedWorkspaceFilter.isWorkItemOverdue(item, now)
                    val isToday = !isOverdue && (
                        (item.deadlineMillis > 0L && SharedTimeFormatting.isSameDay(item.deadlineMillis, now)) ||
                            (item.scheduledStartMillis > 0L && SharedTimeFormatting.isSameDay(item.scheduledStartMillis, now))
                        )
                    val styleIdx = watchWalletCardStyleIndex(index)
                    val style = WatchWalletCardStyles[styleIdx]
                    val expiryTag = remember(
                        item.id,
                        item.deadlineMillis,
                        item.scheduledStartMillis,
                        item.effectiveWorkPeriods,
                        item.effectiveWorkMinutes,
                        now / 60_000L
                    ) {
                        formatWatchWalletExpiryTag(item, now)
                    }
                    WatchWalletTaskCard(
                        item = item,
                        project = project,
                        style = style,
                        styleIndex = styleIdx,
                        rawStyleIndex = index,
                        tiltProvider = { foilTiltState.value },
                        selected = selected,
                        isPaused = isPaused,
                        isOverdue = isOverdue,
                        isToday = isToday,
                        expiryTag = expiryTag,
                        transformation = rememberSurfaceTransformation(transformationSpec),
                        onClick = {
                            haptics.confirm()
                            onSelectCandidate(item)
                        },
                        modifier = Modifier
                            .transformedHeight(this, transformationSpec)
                            .fillMaxWidth()
                            .testTag("watch_focus_candidate_${item.id}")
                    )
                }
            }
        }
    }
}

@Composable
fun WatchTodayPage(
    data: WatchDashboardData,
    hideOverdue: Boolean,
    onToggleHideOverdue: () -> Unit,
    onInspectItem: (SharedWorkItem) -> Unit,
    onToggleFocus: (SharedWorkItem) -> Unit,
    onAddWorkItem: () -> Unit,
    onQuickAdd: () -> Unit,
    isRefreshing: Boolean = false,
    onRefresh: (() -> Unit)? = null
) {
    val haptics = rememberWatchHaptics()
    val todayEffects = LocalWatchVisualEffectsConfig.current
    val listState = rememberTransformingLazyColumnState()
    val transformationSpec = rememberTransformationSpec()
    val rotaryFocusRequester = rememberRotaryFocusRequester()

    val now by rememberNow(periodMillis = 60_000L)
    val todayBucket = remember(now) { now / 60_000L }

    val progressSummary = remember(data.workItems, todayBucket) {
        TodayProgressCalculator.compute(
            workItems = data.workItems,
            nowMillis = now
        )
    }
    val agenda = remember(data.workItems, todayBucket) {
        SharedWorkspaceFilter.buildTodayAgenda(
            activeWorkItems = data.workItems,
            nowMillis = now
        )
    }
    val todayDateLabel = remember(todayBucket) {
        SimpleDateFormat("EEE, MMM d", Locale.getDefault()).format(Date(now))
    }

    WatchPullToRefreshContainer(
        isRefreshing = isRefreshing,
        listState = listState,
        onRefresh = onRefresh
    ) {
        ScreenScaffold(scrollState = listState) { contentPadding ->
        TransformingLazyColumn(
            state = listState,
            contentPadding = WatchListDefaults.edgeAwareContentPadding(contentPadding),
            modifier = Modifier
                .fillMaxSize()
                .clipToBounds()
                .rotaryScrollableList(listState, rotaryFocusRequester)
        ) {
            item(key = "today_title") {
                Text(
                    text = "Today",
                    style = watchHeroSerifStyle(),
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }

            item(key = "today_actions") {
                WatchWorkItemActionsRow(
                    addTestTag = "watch_today_add_button",
                    quickAddTestTag = "watch_today_quick_add_button",
                    onAddItem = {
                        haptics.select()
                        onAddWorkItem()
                    },
                    onQuickAdd = {
                        haptics.select()
                        onQuickAdd()
                    }
                )
            }

            if (!data.isReady && data.workItems.isEmpty() && todayEffects.shimmerLoading) {
                item(key = "today_shimmer") {
                    WatchShimmerSkeleton()
                }
            } else item(key = "today_progress_card") {
                val pct = (progressSummary.completionRatio * 100f).toInt().coerceIn(0, 100)
                Card(
                    onClick = {},
                    enabled = false,
                    transformation = rememberSurfaceTransformation(transformationSpec),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    modifier = Modifier
                        .transformedHeight(this, transformationSpec)
                        .fillMaxWidth()
                        .testTag("watch_today_progress_card")
                ) {
                    if (todayEffects.glowProgressRings) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                WatchGlowingProgressRing(
                                    progress = progressSummary.completionRatio,
                                    color = WatchBreakMintColor,
                                    trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    strokeWidth = 4.5.dp,
                                    modifier = Modifier
                                        .size(46.dp)
                                        .testTag("watch_today_glow_ring")
                                )
                                Text(
                                    text = "$pct%",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = WatchBreakMintColor
                                )
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = "TODAY'S PROGRESS",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = WatchBreakMintColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${progressSummary.doneCount}/${progressSummary.totalCount} done",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1
                                )
                                Text(
                                    text = "${SharedTimeFormatting.formatMinutesCompact(progressSummary.plannedMinutesLeft)} left",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                        }
                    } else {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "TODAY'S PROGRESS",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = WatchBreakMintColor
                                )
                                Text(
                                    text = "$pct%",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = WatchBreakMintColor
                                )
                            }
                            WatchLinearProgressBar(
                                fraction = progressSummary.completionRatio,
                                fillColor = WatchBreakMintColor,
                                trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
                            )
                            Text(
                                text = "${progressSummary.doneCount}/${progressSummary.totalCount} today • ${SharedTimeFormatting.formatMinutesCompact(progressSummary.plannedMinutesLeft)} left",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            if (agenda.overdueItems.isNotEmpty()) {
                item(key = "today_overdue_header") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "OVERDUE (${agenda.overdueItems.size})",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = WatchUrgentCriticalColor
                        )
                        CompactButton(
                            onClick = {
                                haptics.select()
                                val layoutInfo = listState.layoutInfo
                                val viewportHeight = layoutInfo.viewportSize.height
                                val overdueHeaderInfo = layoutInfo.visibleItems.firstOrNull {
                                    it.key == "today_overdue_header"
                                }
                                if (overdueHeaderInfo != null && viewportHeight > 0) {
                                    val headerScrollOffset =
                                        (overdueHeaderInfo.offset + overdueHeaderInfo.transformedHeight / 2) -
                                            (viewportHeight / 2)
                                    listState.requestScrollToItem(
                                        index = overdueHeaderInfo.index,
                                        scrollOffset = headerScrollOffset
                                    )
                                }
                                onToggleHideOverdue()
                            },
                            colors = ButtonDefaults.filledTonalButtonColors(),
                            modifier = Modifier.testTag("watch_today_toggle_overdue")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = if (hideOverdue) WatchSyncAndEditorIcons.Visibility else WatchSyncAndEditorIcons.VisibilityOff,
                                    contentDescription = if (hideOverdue) "Show overdue" else "Hide overdue",
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = if (hideOverdue) "Show" else "Hide",
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                    }
                }

                if (!hideOverdue) {
                    items(agenda.overdueItems, key = { "td_od_${it.id}" }) { item ->
                        WatchWorkItemCard(
                            item = item,
                            project = data.projectFor(item.projectId),
                            transformation = rememberSurfaceTransformation(transformationSpec),
                            modifier = Modifier.transformedHeight(this, transformationSpec),
                            onInspect = {
                                haptics.select()
                                onInspectItem(item)
                            },
                            onToggleFocus = {
                                haptics.confirm()
                                onToggleFocus(item)
                            }
                        )
                    }
                }
            }

            item(key = "today_date_header") {
                WatchSectionLabel("$todayDateLabel • Today (${agenda.todayItems.size})")
            }

            if (agenda.todayItems.isEmpty()) {
                item(key = "today_empty") {
                    Card(
                        onClick = {
                            haptics.select()
                            onQuickAdd()
                        },
                        transformation = rememberSurfaceTransformation(transformationSpec),
                        modifier = Modifier
                            .transformedHeight(this, transformationSpec)
                            .fillMaxWidth()
                            .testTag("watch_today_empty_card")
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text("Nothing left for Today", style = MaterialTheme.typography.titleSmall, textAlign = TextAlign.Center)
                            Text(
                                text = "Use Quick Add or + Item to plan tasks for today.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            } else {
                items(agenda.todayItems, key = { "td_item_${it.id}" }) { item ->
                    WatchWorkItemCard(
                        item = item,
                        project = data.projectFor(item.projectId),
                        transformation = rememberSurfaceTransformation(transformationSpec),
                        modifier = Modifier.transformedHeight(this, transformationSpec),
                        onInspect = {
                            haptics.select()
                            onInspectItem(item)
                        },
                        onToggleFocus = {
                            haptics.confirm()
                            onToggleFocus(item)
                        }
                    )
                }
            }
        }
    }
    }
}

@Composable
fun WatchProjectsPage(
    data: WatchDashboardData,
    onOpenProject: (String) -> Unit,
    onOpenArchived: () -> Unit = {},
    onArchiveProject: (SharedProject) -> Unit = {},
    onAddProject: () -> Unit,
    isRefreshing: Boolean = false,
    onRefresh: (() -> Unit)? = null
) {
    val haptics = rememberWatchHaptics()
    val listState = rememberTransformingLazyColumnState()
    val transformationSpec = rememberTransformationSpec()
    val rotaryFocusRequester = rememberRotaryFocusRequester()

    WatchPullToRefreshContainer(
        isRefreshing = isRefreshing,
        listState = listState,
        onRefresh = onRefresh
    ) {
        ScreenScaffold(
            scrollState = listState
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
            item(key = "projects_title") {
                Text(
                    text = "Projects",
                    style = watchHeroSerifStyle(),
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }

            item(key = "projects_top_actions") {
                Button(
                    onClick = {
                        haptics.select()
                        onAddProject()
                    },
                    transformation = rememberSurfaceTransformation(transformationSpec),
                    modifier = Modifier
                        .transformedHeight(this, transformationSpec)
                        .fillMaxWidth()
                        .testTag("watch_projects_add_button"),
                    icon = {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null
                        )
                    },
                    label = {
                        Text(
                            text = "New Project",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                )
            }

            item(key = "projects_archived_entry") {
                val archivedCount = data.archivedProjectsWithStats.size
                FilledTonalButton(
                    onClick = {
                        haptics.select()
                        onOpenArchived()
                    },
                    transformation = rememberSurfaceTransformation(transformationSpec),
                    modifier = Modifier
                        .transformedHeight(this, transformationSpec)
                        .fillMaxWidth()
                        .testTag("watch_projects_archived_entry"),
                    icon = {
                        Icon(
                            imageVector = WatchSyncAndEditorIcons.Archive,
                            contentDescription = "Archived projects"
                        )
                    },
                    label = {
                        Text(
                            text = if (archivedCount > 0) "Archived ($archivedCount)" else "Archived",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                )
            }

            item(key = "projects_inbox_card") {
                val inboxItems = data.inboxItems
                val inboxDone = remember(inboxItems) {
                    inboxItems.count { it.statusEnum() == WatchWorkStatus.DONE }
                }
                val inboxMinutes = remember(inboxItems) {
                    inboxItems.sumOf { it.totalPomodoroMinutes }
                }
                val inboxFraction = if (inboxItems.isEmpty()) 0f else inboxDone.toFloat() / inboxItems.size.toFloat()
                val inboxPct = (inboxFraction * 100f).toInt()
                val inboxAccent = WatchProjectColor.SKY
                Card(
                    onClick = {
                        haptics.select()
                        onOpenProject(SharedRecurrenceEngine.INBOX_ROUTE_ID)
                    },
                    transformation = rememberSurfaceTransformation(transformationSpec),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    modifier = Modifier
                        .transformedHeight(this, transformationSpec)
                        .fillMaxWidth()
                        .testTag("watch_project_card_inbox")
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
                            WatchProjectBadge(
                                color = inboxAccent,
                                vector = WatchSyncAndEditorIcons.Inbox,
                                size = 28.dp
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = SharedRecurrenceEngine.INBOX_DISPLAY_NAME,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "$inboxDone/${inboxItems.size} items • ${SharedTimeFormatting.formatMinutesCompact(inboxMinutes)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = "$inboxPct%",
                                style = MaterialTheme.typography.labelMedium,
                                color = inboxAccent.accent
                            )
                        }
                        WatchLinearProgressBar(
                            fraction = inboxFraction,
                            fillColor = inboxAccent.accent,
                            trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
                        )
                    }
                }
            }

            if (data.projectsWithStats.isEmpty()) {
                item(key = "projects_empty") {
                    Card(
                        onClick = {
                            haptics.select()
                            onAddProject()
                        },
                        transformation = rememberSurfaceTransformation(transformationSpec),
                        modifier = Modifier
                            .transformedHeight(this, transformationSpec)
                            .fillMaxWidth()
                            .testTag("watch_projects_empty_card")
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "No Projects Yet",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = "Create a project on watch or sync from phone.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            } else {
                items(data.projectsWithStats, key = { it.project.id }) { stats ->
                    val canQuickArchive = !stats.project.archived &&
                        stats.totalCount > 0 &&
                        stats.doneCount == stats.totalCount
                    WatchProjectCard(
                        stats = stats,
                        transformation = rememberSurfaceTransformation(transformationSpec),
                        modifier = Modifier.transformedHeight(this, transformationSpec),
                        onClick = {
                            haptics.select()
                            onOpenProject(stats.project.id)
                        },
                        onArchive = if (canQuickArchive) {
                            {
                                haptics.confirm()
                                onArchiveProject(stats.project)
                            }
                        } else null
                    )
                }
            }
        }
    }
    }
}

@Composable
fun WatchArchivedProjectsScreen(
    data: WatchDashboardData,
    onOpenProject: (String) -> Unit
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
                .testTag("watch_archived_projects_screen")
        ) {
            item(key = "archived_header") {
                Text(
                    text = "Archived",
                    style = watchHeroSerifStyle(),
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }

            item(key = "archived_subtitle") {
                Text(
                    text = "Read-only archive • Hidden from workspace",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (data.archivedProjectsWithStats.isEmpty()) {
                item(key = "archived_empty") {
                    Card(
                        onClick = {},
                        enabled = false,
                        transformation = rememberSurfaceTransformation(transformationSpec),
                        modifier = Modifier
                            .transformedHeight(this, transformationSpec)
                            .fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text("No Archived Projects", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "Completed projects you archive appear here.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            } else {
                items(data.archivedProjectsWithStats, key = { it.project.id }) { stats ->
                    WatchProjectCard(
                        stats = stats,
                        transformation = rememberSurfaceTransformation(transformationSpec),
                        modifier = Modifier.transformedHeight(this, transformationSpec),
                        onClick = {
                            haptics.select()
                            onOpenProject(stats.project.id)
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun WatchProjectCard(
    stats: WatchProjectStats,
    transformation: SurfaceTransformation,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onArchive: (() -> Unit)? = null
) {
    val accent = stats.accent
    val pct = (stats.completionFraction * 100f).toInt()
    Card(
        onClick = onClick,
        transformation = transformation,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = modifier
            .fillMaxWidth()
            .testTag("watch_project_card_${stats.project.id}")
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
                WatchProjectBadge(color = accent, icon = stats.icon, size = 28.dp)
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (stats.project.protectedProject) {
                            Icon(
                                imageVector = com.example.wear.ui.icons.WatchSyncAndEditorIcons.Lock,
                                contentDescription = "Protected project",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                        Text(
                            text = stats.project.name,
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = if (stats.project.archived) {
                            "Archived • ${stats.doneCount}/${stats.totalCount} items"
                        } else {
                            "${stats.doneCount}/${stats.totalCount} items • ${SharedTimeFormatting.formatMinutesCompact(stats.totalProjectedMinutes)}"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = "$pct%",
                    style = MaterialTheme.typography.labelMedium,
                    color = accent.accent
                )
            }

            if (stats.project.deadlineMillis > 0L) {
                WatchDeadlineChip(stats.project.deadlineMillis, isDone = pct == 100 && stats.totalCount > 0)
            }

            WatchLinearProgressBar(
                fraction = stats.completionFraction,
                fillColor = accent.accent,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
            )

            if (onArchive != null) {
                FilledTonalButton(
                    onClick = onArchive,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("watch_archive_project_${stats.project.id}"),
                    icon = {
                        Icon(
                            imageVector = WatchSyncAndEditorIcons.Archive,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = { Text("Archive", maxLines = 1) }
                )
            }
        }
    }
}

@Composable
fun WatchSchedulePage(
    data: WatchDashboardData,
    keepOverdueOnOriginalDate: Boolean = false,
    pickedDateMillis: Long? = null,
    onConsumePickedDate: () -> Unit = {},
    onPickDateRequested: (Long) -> Unit = {},
    onInspectItem: (SharedWorkItem) -> Unit,
    onToggleFocus: (SharedWorkItem) -> Unit,
    onContinueToday: ((SharedWorkItem) -> Unit)? = null,
    onMoveToTomorrow: ((SharedWorkItem) -> Unit)? = null,
    onResetSession: ((SharedWorkItem) -> Unit)? = null,
    isRefreshing: Boolean = false,
    onRefresh: (() -> Unit)? = null
) {
    val haptics = rememberWatchHaptics()
    val listState = rememberTransformingLazyColumnState()
    val transformationSpec = rememberTransformationSpec()
    val rotaryFocusRequester = rememberRotaryFocusRequester()
    val coroutineScope = rememberCoroutineScope()

    val now by rememberNow(periodMillis = 60_000L)
    val todayBucket = remember(now) { now / 60_000L }

    val timeline = remember(data.workItems, todayBucket, keepOverdueOnOriginalDate) {
        SharedWorkspaceFilter.buildContinuousScheduleTimeline(
            activeWorkItems = data.workItems,
            nowMillis = now,
            horizonDays = 60,
            keepOverdueOnOriginalDate = keepOverdueOnOriginalDate
        )
    }
    val inProgressItems = remember(data.workItems, todayBucket) {
        SharedWorkspaceFilter.buildInProgressOutsideToday(
            activeWorkItems = data.workItems,
            nowMillis = now
        )
    }
    val headerPrefixCount = 2 + if (inProgressItems.isNotEmpty()) (1 + inProgressItems.size) else 0
    val dayStartIndices = remember(timeline, headerPrefixCount) {
        var cursor = headerPrefixCount // 0 = schedule_title, 1 = schedule_pick_date, plus optional in-progress shelf
        IntArray(timeline.days.size) { idx ->
            val start = cursor
            cursor += 1 + timeline.days[idx].items.size
            start
        }
    }
    val todayStartItemIndex = remember(dayStartIndices, timeline.todayIndex) {
        dayStartIndices.getOrElse(timeline.todayIndex) { 0 }
    }

    var selectedDateMillis by rememberSaveable { mutableLongStateOf(0L) }

    LaunchedEffect(keepOverdueOnOriginalDate, timeline.todayIndex) {
        if (keepOverdueOnOriginalDate && timeline.todayIndex > 0 && pickedDateMillis == null && selectedDateMillis <= 0L) {
            listState.scrollToItem(todayStartItemIndex)
        }
    }

    LaunchedEffect(pickedDateMillis, timeline, dayStartIndices) {
        val picked = pickedDateMillis ?: return@LaunchedEffect
        if (picked > 0L) {
            selectedDateMillis = picked
            val dayIdx = timeline.days.indexOfFirst { day ->
                SharedTimeFormatting.isSameDay(day.dayStartMillis, picked)
            }.let { if (it < 0) timeline.todayIndex else it }
            val target = dayStartIndices.getOrElse(dayIdx) { todayStartItemIndex }
            listState.scrollToItem(target)
        }
        onConsumePickedDate()
    }

    val showBackToToday by remember(todayStartItemIndex, headerPrefixCount) {
        derivedStateOf {
            if (todayStartItemIndex <= headerPrefixCount) {
                listState.anchorItemIndex > headerPrefixCount
            } else {
                kotlin.math.abs(listState.anchorItemIndex - todayStartItemIndex) > 1
            }
        }
    }
    val isScrolledAboveToday by remember(todayStartItemIndex) {
        derivedStateOf { listState.anchorItemIndex < todayStartItemIndex }
    }

    WatchPullToRefreshContainer(
        isRefreshing = isRefreshing,
        listState = listState,
        onRefresh = onRefresh
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            ScreenScaffold(
            scrollState = listState
        ) { contentPadding ->
            TransformingLazyColumn(
                state = listState,
                contentPadding = WatchListDefaults.edgeAwareContentPadding(contentPadding),
                modifier = Modifier
                    .fillMaxSize()
                    .clipToBounds()
                    .rotaryScrollableList(listState, rotaryFocusRequester)
                    .testTag("watch_schedule_list")
            ) {
                item(key = "schedule_title") {
                    Text(
                        text = "Schedule",
                        style = watchHeroSerifStyle(),
                        color = MaterialTheme.colorScheme.onBackground,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }

                item(key = "schedule_pick_date") {
                    val selectedLabel = if (selectedDateMillis > 0L) {
                        SimpleDateFormat("EEE, MMM d", Locale.getDefault()).format(Date(selectedDateMillis))
                    } else {
                        "Jump to date"
                    }
                    FilledTonalButton(
                        onClick = {
                            haptics.select()
                            onPickDateRequested(selectedDateMillis.takeIf { it > 0L } ?: now)
                        },
                        transformation = rememberSurfaceTransformation(transformationSpec),
                        modifier = Modifier
                            .transformedHeight(this, transformationSpec)
                            .fillMaxWidth()
                            .testTag("watch_schedule_pick_date_button"),
                        icon = {
                            Icon(
                                imageVector = WatchTimerAndNotificationIcons.Schedule,
                                contentDescription = null
                            )
                        },
                        label = {
                            Text(
                                text = "Pick Date",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        secondaryLabel = {
                            Text(
                                text = selectedLabel,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    )
                }

                if (inProgressItems.isNotEmpty()) {
                    item(key = "sec_in_progress") {
                        WatchSectionLabel("In progress (${inProgressItems.size})")
                    }
                    items(
                        items = inProgressItems,
                        key = { "sched_in_progress_${it.id}" }
                    ) { item ->
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            WatchWorkItemCard(
                                item = item,
                                project = data.projectFor(item.projectId),
                                transformation = rememberSurfaceTransformation(transformationSpec),
                                onInspect = {
                                    haptics.select()
                                    onInspectItem(item)
                                },
                                onToggleFocus = { onToggleFocus(item) }
                            )
                            if (onResetSession != null) {
                                WatchPausedContinueRow(
                                    onContinueToday = { onContinueToday?.invoke(item) },
                                    onMoveToTomorrow = { onMoveToTomorrow?.invoke(item) },
                                    onResetSession = { onResetSession(item) },
                                    showDateActions = onContinueToday != null && onMoveToTomorrow != null
                                )
                            }
                        }
                    }
                }

                timeline.days.forEach { day ->
                    val dayLabel = when (day.dayOffset) {
                        -1 -> "Yesterday"
                        0 -> "Today"
                        1 -> "Tomorrow"
                        else -> SimpleDateFormat("EEE, MMM d", Locale.getDefault()).format(Date(day.dayStartMillis))
                    }
                    item(key = "sec_day_${day.dayOffset}") {
                        if (day.items.isNotEmpty()) {
                            if (day.dayOffset < 0) {
                                Text(
                                    text = "$dayLabel (${day.items.size})".uppercase(),
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = WatchUrgentCriticalColor,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            } else {
                                WatchSectionLabel("$dayLabel (${day.items.size})")
                            }
                        } else {
                            Text(
                                text = dayLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 3.dp)
                            )
                        }
                    }
                    if (day.items.isNotEmpty()) {
                        items(day.items, key = { "sched_d${day.dayOffset}_${it.id}" }) { item ->
                            WatchWorkItemCard(
                                item = item,
                                project = data.projectFor(item.projectId),
                                transformation = rememberSurfaceTransformation(transformationSpec),
                                modifier = Modifier.transformedHeight(this, transformationSpec),
                                onInspect = { onInspectItem(item) },
                                onToggleFocus = { onToggleFocus(item) }
                            )
                        }
                    }
                }

                if (timeline.beyondHorizonItems.isNotEmpty()) {
                    item(key = "sec_beyond_60d") {
                        WatchSectionLabel("Beyond 60 Days (${timeline.beyondHorizonItems.size})")
                    }
                    items(timeline.beyondHorizonItems, key = { "beyond_${it.id}" }) { item ->
                        WatchWorkItemCard(
                            item = item,
                            project = data.projectFor(item.projectId),
                            transformation = rememberSurfaceTransformation(transformationSpec),
                            modifier = Modifier.transformedHeight(this, transformationSpec),
                            onInspect = { onInspectItem(item) },
                            onToggleFocus = { onToggleFocus(item) }
                        )
                    }
                }

                if (timeline.unscheduledBacklog.isNotEmpty()) {
                    item(key = "sec_unscheduled") {
                        WatchSectionLabel("Unscheduled Backlog (${timeline.unscheduledBacklog.size})")
                    }
                    items(timeline.unscheduledBacklog, key = { "un_${it.id}" }) { item ->
                        WatchWorkItemCard(
                            item = item,
                            project = data.projectFor(item.projectId),
                            transformation = rememberSurfaceTransformation(transformationSpec),
                            modifier = Modifier.transformedHeight(this, transformationSpec),
                            onInspect = { onInspectItem(item) },
                            onToggleFocus = { onToggleFocus(item) }
                        )
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = showBackToToday,
            enter = fadeIn() + scaleIn(initialScale = 0.85f),
            exit = fadeOut() + scaleOut(targetScale = 0.85f),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 14.dp)
        ) {
            CompactButton(
                onClick = {
                    haptics.select()
                    coroutineScope.launch { listState.animateScrollToItem(todayStartItemIndex) }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                ),
                modifier = Modifier.testTag("watch_schedule_back_to_today_button")
            ) {
                Text(
                    text = if (isScrolledAboveToday) "↓ Today" else "↑ Today",
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
    }
}

@Composable
private fun WatchSectionLabel(title: String) {
    Text(
        text = title.uppercase(),
        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 2.dp)
    )
}

@Composable
private fun WatchNotificationAlertCard(
    transformation: SurfaceTransformation,
    modifier: Modifier = Modifier,
    onEnable: () -> Unit
) {
    Card(
        onClick = onEnable,
        transformation = transformation,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
        modifier = modifier
            .fillMaxWidth()
            .testTag("watch_enable_notifications_card")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = WatchTimerAndNotificationIcons.NotificationsOff,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.size(20.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Enable Live Timer Alerts",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
                Text(
                    text = "Tap to allow watch-face countdowns.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
            }
        }
    }
}

@Composable
private fun WatchUnlinkedBannerCard(
    transformation: SurfaceTransformation,
    modifier: Modifier = Modifier,
    onOpenAccount: () -> Unit
) {
    Card(
        onClick = onOpenAccount,
        transformation = transformation,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
        modifier = modifier
            .fillMaxWidth()
            .testTag("watch_unlinked_banner")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = "Connect TaskPulse",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
            Text(
                text = "Sign in with Google on watch or sync from your paired phone.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
        }
    }
}

@Composable
private fun WatchWorkItemActionsRow(
    addTestTag: String,
    quickAddTestTag: String,
    onAddItem: () -> Unit,
    onQuickAdd: () -> Unit
) {
    val quickInteraction = remember { MutableInteractionSource() }
    val addInteraction = remember { MutableInteractionSource() }

    ButtonGroup(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
    ) {
        FilledTonalButton(
            onClick = onQuickAdd,
            interactionSource = quickInteraction,
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
            modifier = Modifier
                .weight(1.15f)
                .animateWidth(quickInteraction)
                .testTag(quickAddTestTag)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = WatchSyncAndEditorIcons.AutoAwesome,
                    contentDescription = "Quick Add",
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.size(4.dp))
                Text(
                    text = "Quick",
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Button(
            onClick = onAddItem,
            interactionSource = addInteraction,
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
            modifier = Modifier
                .weight(0.85f)
                .animateWidth(addInteraction)
                .testTag(addTestTag)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = "New work item",
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.size(3.dp))
                Text(
                    text = "Item",
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}


package com.example.wear.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.items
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
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.IconButton
import androidx.wear.compose.material3.IconButtonDefaults
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ProgressIndicatorDefaults
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.SegmentedCircularProgressIndicator
import androidx.wear.compose.material3.SurfaceTransformation
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.lazy.rememberTransformationSpec
import androidx.wear.compose.material3.lazy.transformedHeight
import com.example.wear.ui.icons.WatchSyncAndEditorIcons
import com.example.shared.SharedProject
import com.example.shared.SharedRecurrenceEngine
import com.example.shared.SharedTimeFormatting
import com.example.shared.SharedWorkItem
import com.example.wear.data.SyncConnectionMode
import com.example.wear.data.WatchDashboardData
import com.example.wear.data.WatchProjectColor
import com.example.wear.data.WatchProjectIcon
import com.example.wear.data.WatchProjectStats
import com.example.wear.data.WatchWorkPriority
import com.example.wear.data.WatchWorkStatus
import com.example.wear.data.accentColor
import com.example.wear.data.priorityEnum
import com.example.wear.data.snapshot
import com.example.wear.data.statusEnum
import com.example.wear.ui.components.WatchDeadlineChip
import com.example.wear.ui.rememberNow
import com.example.wear.ui.WatchListDefaults
import com.example.wear.ui.rememberRotaryFocusRequester
import com.example.wear.ui.rotaryScrollableList
import com.example.wear.ui.components.WatchLinearProgressBar
import com.example.wear.ui.components.WatchPomodoroSlotStrip
import com.example.wear.ui.components.WatchProjectBadge
import com.example.wear.ui.components.WatchWorkItemCard
import com.example.wear.ui.components.rememberSurfaceTransformation
import com.example.wear.ui.theme.WatchBreakMintColor
import com.example.wear.ui.theme.WatchCountdownLargeStyle
import com.example.wear.ui.theme.WatchHeroSerifStyle
import com.example.wear.ui.theme.rememberWatchHaptics

@Composable
fun WatchFocusPage(
    data: WatchDashboardData,
    isAmbient: Boolean,
    hasNotificationPermission: Boolean,
    onRequestNotificationPermission: () -> Unit,
    onStartSession: (SharedWorkItem) -> Unit,
    onPauseSession: (SharedWorkItem) -> Unit,
    onAdvancePhase: (SharedWorkItem) -> Unit,
    onCompleteSession: (SharedWorkItem) -> Unit,
    onInspectItem: (SharedWorkItem) -> Unit,
    onAddWorkItem: () -> Unit,
    onQuickAdd: () -> Unit,
    onOpenAccount: () -> Unit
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

    val openItems = remember(data.workItems) {
        data.workItems.filter { it.statusEnum() != WatchWorkStatus.DONE }
    }
    val completedItems = remember(data.workItems) {
        data.workItems.filter { it.statusEnum() == WatchWorkStatus.DONE }
            .sortedByDescending { it.updatedAtMillis }
            .take(5)
    }
    val deadlineRadar = remember(openItems) {
        openItems.filter { it.deadlineMillis > 0L }
            .sortedBy { it.deadlineMillis }
            .take(4)
    }
    val heroCandidate = remember(data.pausedItem, openItems) {
        data.pausedItem ?: openItems.sortedWith(
            compareBy<SharedWorkItem> {
                when (it.priorityEnum()) {
                    WatchWorkPriority.HIGH -> 0
                    WatchWorkPriority.MEDIUM -> 1
                    WatchWorkPriority.LOW -> 2
                }
            }.thenBy { if (it.deadlineMillis > 0L) it.deadlineMillis else Long.MAX_VALUE }
        ).firstOrNull()
    }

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
        TransformingLazyColumn(
            state = listState,
            contentPadding = if (activeItem != null) {
                // Keep top=0 so the active ring centers in the bezel, while using tight bottom
                // spacing right above the EdgeButton.
                WatchListDefaults.edgeAwareContentPaddingForEdgeButton(
                    base = PaddingValues(
                        start = 10.dp,
                        end = 10.dp,
                        top = 0.dp,
                        bottom = contentPadding.calculateBottomPadding()
                    ),
                    extraTop = 0.dp
                )
            } else {
                WatchListDefaults.edgeAwareContentPaddingForEdgeButton(contentPadding)
            },
            modifier = Modifier
                .fillMaxSize()
                // Clip to scaffold bounds so scrolled-out items do not overlap elements above.
                .clipToBounds()
                .rotaryScrollableList(listState, rotaryFocusRequester)
        ) {
            if (activeItem != null) {
                item(key = "active_ring_hero") {
                    ActivePomodoroHeroRing(
                        item = activeItem,
                        project = data.projectFor(activeItem.projectId),
                        onPause = {
                            haptics.confirm()
                            onPauseSession(activeItem)
                        },
                        onNext = {
                            haptics.confirm()
                            onAdvancePhase(activeItem)
                        },
                        onComplete = {
                            haptics.confirm()
                            onCompleteSession(activeItem)
                        },
                        onInspect = {
                            haptics.select()
                            onInspectItem(activeItem)
                        }
                    )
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

                item(key = "focus_active_actions") {
                    WatchWorkItemActionsRow(
                        addTestTag = "watch_focus_add_item_button",
                        quickAddTestTag = "watch_focus_quick_add_button",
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
            } else {
                item(key = "focus_top_actions") {
                    WatchWorkItemActionsRow(
                        addTestTag = "watch_focus_add_item_button",
                        quickAddTestTag = "watch_focus_quick_add_button",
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

                if (data.syncMode == SyncConnectionMode.NEEDS_SETUP && !data.isReady) {
                    item(key = "setup_banner") {
                        WatchUnlinkedBannerCard(
                            transformation = rememberSurfaceTransformation(transformationSpec),
                            modifier = Modifier.transformedHeight(this, transformationSpec),
                            onOpenAccount = onOpenAccount
                        )
                    }
                }

                if (!hasNotificationPermission) {
                    item(key = "notif_warning_idle") {
                        WatchNotificationAlertCard(
                            transformation = rememberSurfaceTransformation(transformationSpec),
                            modifier = Modifier.transformedHeight(this, transformationSpec),
                            onEnable = onRequestNotificationPermission
                        )
                    }
                }

                if (heroCandidate != null) {
                    item(key = "idle_hero_${heroCandidate.id}") {
                        IdleHeroFocusCard(
                            item = heroCandidate,
                            project = data.projectFor(heroCandidate.projectId),
                            transformation = rememberSurfaceTransformation(transformationSpec),
                            modifier = Modifier.transformedHeight(this, transformationSpec),
                            onStart = {
                                haptics.confirm()
                                onStartSession(heroCandidate)
                            },
                            onInspect = {
                                haptics.select()
                                onInspectItem(heroCandidate)
                            }
                        )
                    }
                } else {
                    item(key = "empty_focus") {
                        Card(
                            onClick = {
                                haptics.select()
                                onAddWorkItem()
                            },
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
                                    style = WatchHeroSerifStyle,
                                    color = MaterialTheme.colorScheme.primary,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = "Tap + above to plan your next Pomodoro sprint.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
            }

            if (deadlineRadar.isNotEmpty()) {
                item(key = "radar_header") {
                    WatchSectionLabel("Deadline Radar")
                }
                items(deadlineRadar, key = { "radar_${it.id}" }) { item ->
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
                            if (item.statusEnum() == WatchWorkStatus.IN_PROGRESS) {
                                onPauseSession(item)
                            } else {
                                onStartSession(item)
                            }
                        }
                    )
                }
            }

            if (completedItems.isNotEmpty()) {
                item(key = "completed_header") {
                    WatchSectionLabel("Recently Completed")
                }
                items(completedItems, key = { "done_${it.id}" }) { item ->
                    WatchWorkItemCard(
                        item = item,
                        project = data.projectFor(item.projectId),
                        transformation = rememberSurfaceTransformation(transformationSpec),
                        modifier = Modifier.transformedHeight(this, transformationSpec),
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

@Composable
private fun ActivePomodoroHeroRing(
    item: SharedWorkItem,
    project: SharedProject?,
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
            .height(214.dp)
            .testTag("watch_active_pomodoro_ring"),
        contentAlignment = Alignment.Center
    ) {
        ActivePomodoroProgressRing(
            item = item,
            activeAccent = accent.accent
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(accent.badgeBg)
                    .padding(horizontal = 8.dp, vertical = 2.dp)
            ) {
                Text(
                    text = project?.name ?: SharedRecurrenceEngine.INBOX_DISPLAY_NAME,
                    style = WatchHeroSerifStyle.copy(fontSize = MaterialTheme.typography.labelMedium.fontSize),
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
                        .animateWidth(doneInteraction)
                        .testTag("watch_active_complete_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = "Complete item"
                    )
                }
            }

            // Compact icon instead of a long "Options & Details" label, which dominated the
            // bottom of the ring on a round display.
            CompactButton(
                onClick = onInspect,
                colors = ButtonDefaults.childButtonColors(),
                modifier = Modifier
                    .testTag("watch_active_details_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.MoreVert,
                    contentDescription = "Session options and details",
                    modifier = Modifier.size(16.dp)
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
    val ringColor = if (snap.currentPhase == "BREAK") WatchBreakMintColor else activeAccent
    SegmentedCircularProgressIndicator(
        segmentCount = snap.slots.size.coerceAtLeast(1),
        progress = { snap.overallFraction },
        strokeWidth = 7.dp,
        colors = ProgressIndicatorDefaults.colors(
            indicatorColor = ringColor,
            trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
        ),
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
        style = WatchCountdownLargeStyle,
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
        SegmentedCircularProgressIndicator(
            segmentCount = snap.slots.size.coerceAtLeast(1),
            progress = { snap.overallFraction },
            strokeWidth = 2.5.dp,
            colors = ProgressIndicatorDefaults.colors(
                indicatorColor = ringColor,
                trackColor = Color.DarkGray.copy(alpha = 0.35f)
            ),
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
                style = WatchCountdownLargeStyle,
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
    onStart: () -> Unit,
    onInspect: () -> Unit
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
        }
    }
}

@Composable
fun WatchProjectsPage(
    data: WatchDashboardData,
    onOpenProject: (String) -> Unit,
    onAddProject: () -> Unit
) {
    val haptics = rememberWatchHaptics()
    val listState = rememberTransformingLazyColumnState()
    val transformationSpec = rememberTransformationSpec()
    val rotaryFocusRequester = rememberRotaryFocusRequester()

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
                    style = WatchHeroSerifStyle,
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
    onClick: () -> Unit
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
                    Text(
                        text = stats.project.name,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${stats.doneCount}/${stats.totalCount} items • ${SharedTimeFormatting.formatMinutesCompact(stats.totalProjectedMinutes)}",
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
        }
    }
}

private data class ScheduleBuckets(
    val openCount: Int,
    val activeItems: List<SharedWorkItem>,
    val todayItems: List<SharedWorkItem>,
    val tomorrowItems: List<SharedWorkItem>,
    val upcomingItems: List<SharedWorkItem>,
    val unscheduledItems: List<SharedWorkItem>
)

@Composable
fun WatchSchedulePage(
    data: WatchDashboardData,
    onInspectItem: (SharedWorkItem) -> Unit,
    onToggleFocus: (SharedWorkItem) -> Unit,
    onAddWorkItem: () -> Unit,
    onQuickAdd: () -> Unit
) {
    val haptics = rememberWatchHaptics()
    val listState = rememberTransformingLazyColumnState()
    val transformationSpec = rememberTransformationSpec()
    val rotaryFocusRequester = rememberRotaryFocusRequester()

    // Rebucket only when workItems change or when midnight rolls over.
    val now by rememberNow(periodMillis = 60_000L)
    val todayStartMillis = remember(now) { SharedTimeFormatting.startOfDayOffsetMillis(0, now) }

    val buckets = remember(data.workItems, todayStartMillis) {
        val tomorrowStartMillis = SharedTimeFormatting.startOfDayOffsetMillis(1, todayStartMillis)
        val afterTomorrowStartMillis = SharedTimeFormatting.startOfDayOffsetMillis(2, todayStartMillis)

        val active = mutableListOf<SharedWorkItem>()
        val today = mutableListOf<SharedWorkItem>()
        val tomorrow = mutableListOf<SharedWorkItem>()
        val upcoming = mutableListOf<SharedWorkItem>()
        val unscheduled = mutableListOf<SharedWorkItem>()

        for (item in data.workItems) {
            val status = item.statusEnum()
            if (status == WatchWorkStatus.DONE) continue
            if (status == WatchWorkStatus.IN_PROGRESS || status == WatchWorkStatus.PAUSED) {
                active += item
                continue
            }
            val start = item.scheduledStartMillis
            val due = item.deadlineMillis
            val isToday = (start in todayStartMillis until tomorrowStartMillis) ||
                (due in todayStartMillis until tomorrowStartMillis)
            if (isToday) {
                today += item
                continue
            }
            val isTomorrow = (start in tomorrowStartMillis until afterTomorrowStartMillis) ||
                (due in tomorrowStartMillis until afterTomorrowStartMillis)
            if (isTomorrow) {
                tomorrow += item
                continue
            }
            if (start > 0L || due > 0L) {
                upcoming += item
            } else {
                unscheduled += item
            }
        }

        val timeComparator = compareBy<SharedWorkItem> {
            if (it.scheduledStartMillis > 0L) it.scheduledStartMillis else it.deadlineMillis
        }
        today.sortWith(timeComparator)
        tomorrow.sortWith(timeComparator)
        upcoming.sortWith(timeComparator)

        ScheduleBuckets(
            openCount = active.size + today.size + tomorrow.size + upcoming.size + unscheduled.size,
            activeItems = active,
            todayItems = today,
            tomorrowItems = tomorrow,
            upcomingItems = upcoming,
            unscheduledItems = unscheduled
        )
    }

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
        ) {
            item(key = "schedule_title") {
                Text(
                    text = "Schedule",
                    style = WatchHeroSerifStyle,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }

            item(key = "schedule_top_actions") {
                WatchWorkItemActionsRow(
                    addTestTag = "watch_schedule_add_button",
                    quickAddTestTag = "watch_schedule_quick_add_button",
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

            if (buckets.openCount == 0) {
                item(key = "schedule_empty") {
                    Card(
                        onClick = {
                            haptics.select()
                            onAddWorkItem()
                        },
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
                            Text("All Clear", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "Schedule your next work period here.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }

            if (buckets.activeItems.isNotEmpty()) {
                item(key = "sec_active") { WatchSectionLabel("Active") }
                items(buckets.activeItems, key = { "act_${it.id}" }) { item ->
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

            if (buckets.todayItems.isNotEmpty()) {
                item(key = "sec_today") { WatchSectionLabel("Due / Planned Today") }
                items(buckets.todayItems, key = { "td_${it.id}" }) { item ->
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

            if (buckets.tomorrowItems.isNotEmpty()) {
                item(key = "sec_tomorrow") { WatchSectionLabel("Tomorrow") }
                items(buckets.tomorrowItems, key = { "tm_${it.id}" }) { item ->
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

            if (buckets.upcomingItems.isNotEmpty()) {
                item(key = "sec_upcoming") { WatchSectionLabel("Upcoming") }
                items(buckets.upcomingItems, key = { "up_${it.id}" }) { item ->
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

            if (buckets.unscheduledItems.isNotEmpty()) {
                item(key = "sec_unscheduled") { WatchSectionLabel("Unscheduled") }
                items(buckets.unscheduledItems, key = { "un_${it.id}" }) { item ->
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


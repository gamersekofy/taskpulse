package com.example.ui.components

import androidx.activity.BackEventCompat
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PriorityHigh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.Project
import com.example.data.WorkItem
import com.example.data.WorkPriority
import com.example.data.WorkStatus
import com.example.data.toShared
import com.example.shared.ProjectStatsCalculator
import com.example.shared.SharedCardMaterial
import com.example.shared.SharedRecurrenceEngine
import com.example.shared.SharedTimeFormatting
import com.example.shared.SharedWorkspaceFilter
import com.example.ui.DashboardData
import com.example.ui.theme.BungeeInlineFamily
import com.example.ui.theme.ExpressiveCloverShape
import com.example.ui.theme.ExpressiveCookieShape
import com.example.ui.theme.ExpressivePentagonShape
import com.example.ui.theme.ExpressiveSunburstShape
import com.example.ui.theme.FrauncesDisplayFamily
import com.example.ui.theme.InstrumentSerifFamily
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.MonoBadgeStyle
import com.example.ui.theme.PacificoScriptFamily
import com.example.ui.theme.WalletLimeBg
import com.example.ui.theme.WalletLimeInk
import com.example.ui.theme.WalletPeachBg
import com.example.ui.theme.WalletPeachInk
import com.example.ui.theme.WalletPeriwinkleBg
import com.example.ui.theme.WalletPeriwinkleInk
import com.example.ui.theme.WalletSkyBg
import com.example.ui.theme.WalletSkyInk
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.coroutines.cancellation.CancellationException

@Immutable
internal data class WalletCardStyle(
    val background: Color,
    val ink: Color,
    val fontFamily: FontFamily,
    val badgeShape: Shape,
    val expandedFontSizeSp: Float,
    val collapsedFontSizeSp: Float,
    val expandedLetterSpacingSp: Float,
    val expandedTitleAlpha: Float,
    val titleOffsetYDp: Float
)

internal val WalletCardStyles = listOf(
    WalletCardStyle(
        background = WalletLimeBg,
        ink = WalletLimeInk,
        fontFamily = BungeeInlineFamily,
        badgeShape = ExpressiveSunburstShape,
        expandedFontSizeSp = 60f,
        collapsedFontSizeSp = 18f,
        expandedLetterSpacingSp = 0f,
        expandedTitleAlpha = 0.56f,
        titleOffsetYDp = 8f
    ),
    WalletCardStyle(
        background = WalletPeriwinkleBg,
        ink = WalletPeriwinkleInk,
        fontFamily = PacificoScriptFamily,
        badgeShape = ExpressiveCloverShape,
        expandedFontSizeSp = 68f,
        collapsedFontSizeSp = 21f,
        expandedLetterSpacingSp = (-0.5f),
        expandedTitleAlpha = 0.36f,
        titleOffsetYDp = 2f
    ),
    WalletCardStyle(
        background = WalletSkyBg,
        ink = WalletSkyInk,
        fontFamily = InstrumentSerifFamily,
        badgeShape = ExpressivePentagonShape,
        expandedFontSizeSp = 74f,
        collapsedFontSizeSp = 23f,
        expandedLetterSpacingSp = (-1.0f),
        expandedTitleAlpha = 0.36f,
        titleOffsetYDp = 6f
    ),
    WalletCardStyle(
        background = WalletPeachBg,
        ink = WalletPeachInk,
        fontFamily = FrauncesDisplayFamily,
        badgeShape = ExpressiveCookieShape,
        expandedFontSizeSp = 62f,
        collapsedFontSizeSp = 19f,
        expandedLetterSpacingSp = (-1.2f),
        expandedTitleAlpha = 0.36f,
        titleOffsetYDp = 6f
    )
)

internal fun walletCardStyleIndex(position: Int): Int = ((position % 4) + 4) % 4

internal fun walletRawCardStyleIndexFor(candidates: List<WorkItem>, item: WorkItem): Int {
    val idx = candidates.indexOfFirst { it.id == item.id }
    return if (idx >= 0) idx else item.id.hashCode()
}

internal fun walletCardStyleIndexFor(candidates: List<WorkItem>, item: WorkItem): Int =
    walletCardStyleIndex(walletRawCardStyleIndexFor(candidates, item))

internal fun walletCardStyleFor(candidates: List<WorkItem>, item: WorkItem): WalletCardStyle =
    WalletCardStyles[walletCardStyleIndexFor(candidates, item)]

internal fun formatWalletExpiryTag(item: WorkItem, nowMillis: Long): String {
    val isOverdue = SharedWorkspaceFilter.isWorkItemOverdue(item.toShared(), nowMillis)
    if (item.deadlineMillis > 0L) {
        return when {
            isOverdue -> "LATE ${formatShortMonthDay(item.deadlineMillis)}"
            SharedTimeFormatting.isSameDay(item.deadlineMillis, nowMillis) -> "DUE TODAY"
            else -> "DUE ${formatShortMonthDay(item.deadlineMillis)}"
        }
    }
    if (item.scheduledStartMillis > 0L) {
        return when {
            isOverdue -> "LATE ${formatShortMonthDay(item.scheduledStartMillis)}"
            SharedTimeFormatting.isSameDay(item.scheduledStartMillis, nowMillis) -> "TODAY"
            else -> formatShortMonthDay(item.scheduledStartMillis)
        }
    }
    return "${item.effectiveWorkPeriods}×${item.effectiveWorkMinutes}M"
}

private fun formatShortMonthDay(millis: Long): String =
    SimpleDateFormat("MM/dd", Locale.US).format(Date(millis))

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun FocusTaskWalletOverlay(
    candidates: List<WorkItem>,
    selectedId: String?,
    data: DashboardData,
    nowMillis: Long,
    onSelectCandidate: (WorkItem) -> Unit,
    onDismiss: () -> Unit,
    onPickRandom: ((WorkItem, List<WorkItem>) -> Unit)? = null,
    focusedCandidateRequest: Pair<Long, String>? = null,
    onConsumeFocusedCandidateRequest: (() -> Unit)? = null
) {
    if (candidates.isEmpty()) {
        LaunchedEffect(Unit) { onDismiss() }
        return
    }

    val haptics = rememberExpressiveHaptics()
    val effects = LocalVisualEffectsConfig.current
    val foilEnabled = effects.iridescentFoil
    val foilTilt by rememberFoilTiltState(enabled = foilEnabled, reducedMotion = effects.reducedMotion)
    val density = LocalDensity.current
    var previewedId by rememberSaveable { mutableStateOf(selectedId ?: candidates.first().id) }
    val previewed = remember(candidates, previewedId) {
        candidates.firstOrNull { it.id == previewedId } ?: candidates.first()
    }
    LaunchedEffect(previewed.id) {
        if (previewedId != previewed.id) {
            previewedId = previewed.id
        }
    }

    val backProgress = remember { Animatable(0f) }
    var backEdge by remember { mutableIntStateOf(BackEventCompat.EDGE_LEFT) }
    RegisterWindowEscapeHandler(onDismiss = onDismiss)

    PredictiveBackHandler { progressFlow ->
        try {
            progressFlow.collect { event ->
                backEdge = event.swipeEdge
                backProgress.snapTo(event.progress.coerceIn(0f, 1f))
            }
            backProgress.snapTo(0f)
            onDismiss()
        } catch (_: CancellationException) {
            try {
                backProgress.animateTo(0f, spring(stiffness = Spring.StiffnessMediumLow))
            } finally {
                backProgress.snapTo(0f)
            }
        }
    }

    val isCurrent = previewed.id == selectedId
    val previewedProject = data.projectFor(previewed.projectId)

    val minuteBucket = nowMillis / 60_000L
    val bucketedNowMillis = minuteBucket * 60_000L
    val portraitScrollState = rememberScrollState()
    val landscapeListScrollState = rememberScrollState()
    val landscapeDetailScrollState = rememberScrollState()

    LaunchedEffect(focusedCandidateRequest?.first) {
        val request = focusedCandidateRequest ?: return@LaunchedEffect
        val targetIndex = candidates.indexOfFirst { it.id == request.second }
        if (targetIndex >= 0) {
            previewedId = request.second
            val rowStridePx = with(density) { 68.dp.toPx() }
            val leadMarginPx = with(density) { 24.dp.toPx() }
            val targetPx = ((targetIndex * rowStridePx) - leadMarginPx).toInt().coerceAtLeast(0)
            if (landscapeListScrollState.maxValue > 0) {
                landscapeListScrollState.animateScrollTo(targetPx.coerceAtMost(landscapeListScrollState.maxValue))
            } else if (portraitScrollState.maxValue > 0) {
                portraitScrollState.animateScrollTo(targetPx.coerceAtMost(portraitScrollState.maxValue))
            }
        }
        onConsumeFocusedCandidateRequest?.invoke()
    }

    // Rendered directly inside the main activity's edge-to-edge root window (instead of a
    // separate Dialog window) so the background flows seamlessly behind both status and
    // navigation bars in light and dark themes with matching system-bar icon contrast.
    // The touch-blocker sits on a sibling backdrop Box (NOT an ancestor of the scrollable Column)
    // so pass-through taps to the screen beneath are blocked without ever consuming pointer
    // events belonging to verticalScroll or TalkBack descendant semantics.
    val p = backProgress.value
    val overlayCorner = RoundedCornerShape((28f * p).dp)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                val scale = 1f - 0.10f * p
                scaleX = scale
                scaleY = scale
                val dir = if (backEdge == BackEventCompat.EDGE_LEFT) 1f else -1f
                translationX = dir * size.width * 0.05f * p
                alpha = 1f
                shape = overlayCorner
                clip = p > 0.001f
            }
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            event.changes.forEach { it.consume() }
                        }
                    }
                }
                .testTag("focus_wallet_backdrop")
        )
        Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .windowInsetsPadding(
                        WindowInsets.navigationBars
                            .union(WindowInsets.displayCutout)
                            .only(WindowInsetsSides.Horizontal)
                    )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 12.dp, top = 8.dp, bottom = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Switch task",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (candidates.size >= 2 && onPickRandom != null) {
                            FilledTonalIconButton(
                                onClick = {
                                    val picked = ProjectStatsCalculator.pickRandomCandidate(
                                        candidates = candidates,
                                        currentId = previewed.id,
                                        idSelector = { it.id }
                                    )
                                    if (picked != null) {
                                        haptics.confirm()
                                        onPickRandom(picked, candidates)
                                    }
                                },
                                colors = IconButtonDefaults.filledTonalIconButtonColors(
                                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                                ),
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("focus_wallet_random_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Shuffle,
                                    contentDescription = "Pick random task"
                                )
                            }
                        }
                        FilledTonalIconButton(
                            onClick = {
                                haptics.select()
                                onDismiss()
                            },
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                contentColor = MaterialTheme.colorScheme.onSurface
                            ),
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("focus_wallet_close_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Close"
                            )
                        }
                    }
                }

                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    if (maxWidth >= 720.dp) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 24.dp),
                            horizontalArrangement = Arrangement.spacedBy(24.dp)
                        ) {
                            Column(
                                modifier = Modifier
                                    .weight(1.05f)
                                    .fillMaxHeight()
                                    .verticalScroll(landscapeListScrollState)
                                    .padding(top = 8.dp, bottom = 28.dp)
                                    .navigationBarsPadding()
                                    .testTag("focus_candidate_switcher_list"),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                candidates.forEachIndexed { index, candidate ->
                                    key(candidate.id) {
                                        val styleIdx = walletCardStyleIndex(index)
                                        WalletTaskCard(
                                            candidate = candidate,
                                            project = data.projectFor(candidate.projectId),
                                            style = WalletCardStyles[styleIdx],
                                            styleIndex = styleIdx,
                                            rawStyleIndex = index,
                                            foilEnabled = foilEnabled,
                                            foilTilt = foilTilt,
                                            isExpanded = candidate.id == previewed.id,
                                            isCurrentSelected = candidate.id == selectedId,
                                            nowMillis = bucketedNowMillis,
                                            onClick = {
                                                val isFocused = candidate.id == previewed.id
                                                haptics.navTap(isReselect = isFocused)
                                                previewedId = candidate.id
                                            }
                                        )
                                    }
                                }
                            }

                            Column(
                                modifier = Modifier
                                    .weight(0.95f)
                                    .fillMaxHeight()
                                    .padding(top = 8.dp, bottom = 24.dp)
                                    .navigationBarsPadding(),
                                verticalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f, fill = false)
                                        .verticalScroll(landscapeDetailScrollState)
                                ) {
                                    WalletTaskDetailPanel(
                                        item = previewed,
                                        project = previewedProject,
                                        isCurrent = isCurrent,
                                        nowMillis = bucketedNowMillis
                                    )
                                }
                                WalletConfirmButton(
                                    isCurrent = isCurrent,
                                    onClick = {
                                        haptics.confirm()
                                        onSelectCandidate(previewed)
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    } else {
                        Column(modifier = Modifier.fillMaxSize()) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .verticalScroll(portraitScrollState)
                                    .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 16.dp)
                                    .testTag("focus_wallet_scroll_container"),
                                verticalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("focus_candidate_switcher_list"),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    candidates.forEachIndexed { index, candidate ->
                                        key(candidate.id) {
                                            val styleIdx = walletCardStyleIndex(index)
                                            WalletTaskCard(
                                                candidate = candidate,
                                                project = data.projectFor(candidate.projectId),
                                                style = WalletCardStyles[styleIdx],
                                                styleIndex = styleIdx,
                                                rawStyleIndex = index,
                                                foilEnabled = foilEnabled,
                                                foilTilt = foilTilt,
                                                isExpanded = candidate.id == previewed.id,
                                                isCurrentSelected = candidate.id == selectedId,
                                                nowMillis = bucketedNowMillis,
                                                onClick = {
                                                    val isFocused = candidate.id == previewed.id
                                                    haptics.navTap(isReselect = isFocused)
                                                    previewedId = candidate.id
                                                }
                                            )
                                        }
                                    }
                                }

                                WalletTaskDetailPanel(
                                    item = previewed,
                                    project = previewedProject,
                                    isCurrent = isCurrent,
                                    nowMillis = bucketedNowMillis
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .navigationBarsPadding()
                                    .padding(horizontal = 24.dp, vertical = 12.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                WalletConfirmButton(
                                    isCurrent = isCurrent,
                                    onClick = {
                                        haptics.confirm()
                                        onSelectCandidate(previewed)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
}

@Composable
private fun WalletTaskCard(
    candidate: WorkItem,
    project: Project?,
    style: WalletCardStyle,
    styleIndex: Int,
    rawStyleIndex: Int = styleIndex,
    foilEnabled: Boolean,
    foilTilt: androidx.compose.ui.geometry.Offset,
    isExpanded: Boolean,
    isCurrentSelected: Boolean,
    nowMillis: Long,
    onClick: () -> Unit
) {
    val cardMaterial = remember(candidate.cardFinishOverride, rawStyleIndex) {
        SharedCardMaterial.resolveForItem(candidate.cardFinishOverride, rawStyleIndex)
    }
    val cardHeight by animateDpAsState(
        targetValue = if (isExpanded) 200.dp else 58.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium,
            visibilityThreshold = 0.5.dp
        ),
        label = "wallet_card_height"
    )
    val shape = RoundedCornerShape(28.dp)
    val projectIcon = project?.icon?.vector ?: Icons.Rounded.Inbox
    val minuteBucket = nowMillis / 60_000L
    val expiryTag = remember(
        candidate.deadlineMillis,
        candidate.scheduledStartMillis,
        candidate.effectiveWorkPeriods,
        candidate.effectiveWorkMinutes,
        minuteBucket
    ) {
        formatWalletExpiryTag(candidate, nowMillis)
    }
    val isOverdue = remember(candidate.deadlineMillis, candidate.scheduledStartMillis, minuteBucket) {
        SharedWorkspaceFilter.isWorkItemOverdue(candidate.toShared(), nowMillis)
    }

    Surface(
        shape = shape,
        color = style.background,
        contentColor = style.ink,
        modifier = Modifier
            .fillMaxWidth()
            .height(cardHeight)
            .cardTilt3d(maxDegrees = 3.2f, shape = shape)
            .cardMaterialFinish(
                material = cardMaterial,
                enabled = foilEnabled,
                tilt = foilTilt,
                cornerRadius = 28.dp,
                strength = if (isExpanded) 1.0f else 0.72f
            )
            .clip(shape)
            .clickable(onClick = onClick)
            .testTag("focus_candidate_${candidate.id}")
    ) {
        Crossfade(
            targetState = isExpanded,
            animationSpec = tween(durationMillis = 170),
            label = "wallet_card_content"
        ) { expanded ->
            if (expanded) {
                Box(modifier = Modifier.fillMaxSize()) {
                    val expandedTitleAlpha = when {
                        foilEnabled && cardMaterial.hasChromaticLetters -> 0.90f
                        foilEnabled && cardMaterial.hasSteelLetters -> (style.expandedTitleAlpha * 1.45f).coerceAtMost(0.40f)
                        foilEnabled -> style.expandedTitleAlpha * 0.90f
                        else -> style.expandedTitleAlpha
                    }
                    val expandedBaseStyle = TextStyle(
                        fontFamily = style.fontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = style.expandedFontSizeSp.sp,
                        lineHeight = (style.expandedFontSizeSp * 1.02f).sp,
                        letterSpacing = style.expandedLetterSpacingSp.sp
                    )
                    Text(
                        text = candidate.title,
                        style = when {
                            foilEnabled && cardMaterial.hasChromaticLetters -> expandedBaseStyle.copy(
                                brush = buildChromaticLetterBrush(
                                    tilt = foilTilt,
                                    widthPx = 920f,
                                    heightPx = 280f
                                ),
                                alpha = expandedTitleAlpha
                            )
                            foilEnabled && cardMaterial.hasSteelLetters -> expandedBaseStyle.copy(
                                brush = buildSteelLetterBrush(
                                    baseColor = style.ink,
                                    tilt = foilTilt,
                                    widthPx = 920f,
                                    heightPx = 280f
                                ),
                                alpha = expandedTitleAlpha
                            )
                            else -> expandedBaseStyle.copy(color = style.ink.copy(alpha = expandedTitleAlpha))
                        },
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Clip,
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .padding(start = 18.dp, bottom = 14.dp)
                            .offset(y = style.titleOffsetYDp.dp)
                    )

                    Row(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(50.dp)
                                .clip(style.badgeShape)
                                .background(style.ink),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = projectIcon,
                                contentDescription = null,
                                tint = style.background,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Spacer(modifier = Modifier.weight(1f))
                        WalletExpiryPill(
                            label = expiryTag,
                            ink = style.ink,
                            emphasized = isOverdue
                        )
                    }

                    val sealIcon = when {
                        candidate.statusEnum == WorkStatus.PAUSED -> Icons.Rounded.Pause
                        isCurrentSelected -> Icons.Rounded.Check
                        candidate.priorityEnum == WorkPriority.HIGH -> Icons.Rounded.PriorityHigh
                        else -> Icons.Rounded.PlayArrow
                    }
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 16.dp, bottom = 16.dp)
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(style.ink),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = sealIcon,
                            contentDescription = null,
                            tint = style.background,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(start = 12.dp, end = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(style.badgeShape)
                            .background(style.ink),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = projectIcon,
                            contentDescription = null,
                            tint = style.background,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    val collapsedBaseStyle = TextStyle(
                        fontFamily = style.fontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = style.collapsedFontSizeSp.sp,
                        lineHeight = (style.collapsedFontSizeSp * 1.15f).sp
                    )
                    Text(
                        text = candidate.title,
                        style = when {
                            foilEnabled && cardMaterial.hasChromaticLetters -> collapsedBaseStyle.copy(
                                brush = buildChromaticLetterBrush(
                                    tilt = foilTilt,
                                    widthPx = 640f,
                                    heightPx = 80f
                                ),
                                alpha = 0.96f
                            )
                            foilEnabled && cardMaterial.hasSteelLetters -> collapsedBaseStyle.copy(
                                brush = buildSteelLetterBrush(
                                    baseColor = style.ink,
                                    tilt = foilTilt,
                                    widthPx = 640f,
                                    heightPx = 80f
                                ),
                                alpha = 0.94f
                            )
                            else -> collapsedBaseStyle.copy(color = style.ink.copy(alpha = 0.90f))
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    WalletExpiryPill(
                        label = expiryTag,
                        ink = style.ink,
                        emphasized = isOverdue
                    )
                }
            }
        }
    }
}

@Composable
internal fun WalletExpiryPill(
    label: String,
    ink: Color,
    emphasized: Boolean
) {
    val textModifier = if (emphasized) {
        Modifier
            .clip(CircleShape)
            .background(ink.copy(alpha = 0.14f))
            .padding(horizontal = 8.dp, vertical = 3.dp)
    } else {
        Modifier
    }
    Text(
        text = label,
        style = MonoBadgeStyle.copy(
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.5.sp,
            color = ink.copy(alpha = if (emphasized) 0.96f else 0.80f)
        ),
        maxLines = 1,
        softWrap = false,
        modifier = textModifier
    )
}

@Composable
private fun WalletTaskDetailPanel(
    item: WorkItem,
    project: Project?,
    isCurrent: Boolean,
    nowMillis: Long
) {
    val darkTheme = LocalIsDarkTheme.current
    val minuteBucket = nowMillis / 60_000L
    val snapshot = remember(item, minuteBucket) { item.computePomodoroSnapshot(nowMillis) }
    val remainingMinutes = remember(item, minuteBucket) { item.remainingPomodoroMinutes(nowMillis) }
    val isOverdue = remember(item.deadlineMillis, item.scheduledStartMillis, minuteBucket) {
        SharedWorkspaceFilter.isWorkItemOverdue(item.toShared(), nowMillis)
    }
    val projectName = project?.name ?: SharedRecurrenceEngine.INBOX_DISPLAY_NAME
    val projectIcon = project?.icon?.vector ?: Icons.Rounded.Inbox
    val projectTint = project?.accent?.vibrantColor(darkTheme) ?: MaterialTheme.colorScheme.primary
    val statusLabel = when {
        item.statusEnum == WorkStatus.PAUSED -> "Paused"
        isCurrent -> "Current"
        else -> item.priorityEnum.label
    }
    val planText = if (snapshot.overallFraction > 0f || item.statusEnum == WorkStatus.PAUSED) {
        "Work ${snapshot.currentPeriodIndex}/${snapshot.totalWorkPeriods} · ${SharedTimeFormatting.formatMinutesCompact(remainingMinutes)} left"
    } else {
        "${item.effectiveWorkPeriods}×${item.effectiveWorkMinutes}m · ${SharedTimeFormatting.formatMinutesCompact(item.totalWorkMinutes)} total"
    }

    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("focus_wallet_detail_panel")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = projectIcon,
                    contentDescription = null,
                    tint = projectTint,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "$projectName · $statusLabel",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Timer,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = planText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                if (snapshot.overallFraction > 0f) {
                    LinearProgressIndicator(
                        progress = { snapshot.overallFraction.coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(CircleShape)
                    )
                }
            }

            val dateSummary = remember(
                item.deadlineMillis,
                item.deadlineHasTime,
                item.scheduledStartMillis,
                item.scheduleHasTime,
                isOverdue
            ) {
                when {
                    item.deadlineMillis > 0L -> {
                        val prefix = if (isOverdue) "Overdue · " else "Due "
                        Icons.Rounded.Event to (prefix + SharedTimeFormatting.formatDateTime(item.deadlineMillis, item.deadlineHasTime))
                    }
                    item.scheduledStartMillis > 0L -> {
                        val prefix = if (isOverdue) "Overdue · " else "Scheduled "
                        Icons.Rounded.Schedule to (prefix + SharedTimeFormatting.formatDateTime(item.scheduledStartMillis, item.scheduleHasTime))
                    }
                    else -> null
                }
            }
            if (dateSummary != null) {
                val dateTint = if (isOverdue) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = dateSummary.first,
                        contentDescription = null,
                        tint = dateTint,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = dateSummary.second,
                        style = MaterialTheme.typography.bodyMedium,
                        color = dateTint
                    )
                }
            }

            val trimmedNotes = item.notes.trim()
            if (trimmedNotes.isNotEmpty()) {
                Text(
                    text = trimmedNotes,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun WalletConfirmButton(
    isCurrent: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Button(
        onClick = onClick,
        shapes = ButtonDefaults.shapes(),
        elevation = ButtonDefaults.buttonElevation(defaultElevation = 4.dp),
        modifier = modifier
            .height(56.dp)
            .testTag("focus_wallet_confirm_button")
    ) {
        Icon(
            imageVector = if (isCurrent) Icons.Rounded.Check else Icons.Rounded.SwapHoriz,
            contentDescription = null
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = if (isCurrent) "Current task" else "Select task",
            style = MaterialTheme.typography.titleMedium
        )
    }
}

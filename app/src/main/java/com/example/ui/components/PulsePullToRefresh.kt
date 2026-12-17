package com.example.ui.components

import android.os.SystemClock
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.material3.pulltorefresh.PullToRefreshState
import androidx.compose.material3.pulltorefresh.pullToRefresh
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.distinctUntilChanged

private val PullHapticMilestones = floatArrayOf(0.25f, 0.50f, 0.75f, 0.90f)

/**
 * Provides the active collapsing top-bar scroll behavior (or `null` when the screen uses a static
 * non-collapsing header) so [PulsePullToRefreshBox] expands a minimized header before allowing
 * pull-to-refresh to consume downward drag distance.
 */
@OptIn(ExperimentalMaterial3Api::class)
val LocalCollapsingTopBarScrollBehavior = compositionLocalOf<TopAppBarScrollBehavior?> { null }

/** Returns true only when no collapsing header is present or the header is fully expanded. */
internal fun canTriggerPullToRefresh(hasCollapsingHeader: Boolean, collapsedFraction: Float): Boolean =
    !hasCollapsingHeader || collapsedFraction <= 0.01f

/**
 * Prevents a single continuous upward scroll or mouse-wheel burst (including fling carryover) that
 * actually scrolled content or expanded the top bar from immediately bleeding into pull-to-refresh.
 * After [idleResetMs] without upward scroll events, or on a fresh touch press, a new pull can
 * trigger refresh normally.
 */
internal class PullToRefreshBurstGuard(
    private val idleResetMs: Long = 260L
) {
    private var lastEventMs: Long = Long.MIN_VALUE
    private var burstConsumedScroll: Boolean = false

    fun shouldAbsorbOverscroll(
        consumedY: Float,
        availableY: Float,
        nowMs: Long
    ): Boolean {
        val timedOut = lastEventMs == Long.MIN_VALUE || (nowMs - lastEventMs) >= idleResetMs
        if (timedOut) {
            burstConsumedScroll = false
        }
        if (consumedY > 0.5f) {
            burstConsumedScroll = true
            lastEventMs = nowMs
            return availableY > 0f
        }
        if (availableY > 0f) {
            if (burstConsumedScroll) {
                lastEventMs = nowMs
                return true
            }
            lastEventMs = nowMs
            return false
        }
        if (consumedY < -0.5f) {
            burstConsumedScroll = false
            lastEventMs = nowMs
        }
        return false
    }

    fun shouldAbsorbFling(availableY: Float, nowMs: Long): Boolean {
        if (availableY <= 0f) return false
        val active = lastEventMs != Long.MIN_VALUE && (nowMs - lastEventMs) < idleResetMs * 2L
        return burstConsumedScroll && active
    }

    fun onFlingFinished(nowMs: Long) {
        if (burstConsumedScroll) {
            lastEventMs = nowMs
        }
    }

    fun onNewTouchDown() {
        burstConsumedScroll = false
        lastEventMs = Long.MIN_VALUE
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PulsePullToRefreshBox(
    isRefreshing: Boolean,
    onRefresh: (() -> Unit)?,
    modifier: Modifier = Modifier,
    contentAlignment: Alignment = Alignment.TopStart,
    content: @Composable BoxScope.() -> Unit
) {
    if (onRefresh == null) {
        Box(
            modifier = modifier,
            contentAlignment = contentAlignment,
            content = content
        )
        return
    }
    val state = rememberPullToRefreshState()
    val haptics = rememberExpressiveHaptics()
    val topBarScrollBehavior = LocalCollapsingTopBarScrollBehavior.current
    val burstGuard = remember { PullToRefreshBurstGuard(idleResetMs = 260L) }
    val pullEnabled by remember(topBarScrollBehavior) {
        derivedStateOf {
            canTriggerPullToRefresh(
                hasCollapsingHeader = topBarScrollBehavior != null,
                collapsedFraction = topBarScrollBehavior?.state?.collapsedFraction ?: 0f
            )
        }
    }

    // `exitUntilCollapsedScrollBehavior` expands the header in `onPostScroll`, which would normally
    // run AFTER the inner `pullToRefresh` modifier consumes downward overscroll. Intercept unconsumed
    // downward scroll when the header is still collapsed and route it to the top bar first, then
    // guard against single-burst mouse-wheel/fling carryover into pull-to-refresh.
    val headerFirstConnection = remember(topBarScrollBehavior, burstGuard) {
        object : NestedScrollConnection {
            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset {
                val nowMs = SystemClock.uptimeMillis()
                var headerUsed = 0f
                val behavior = topBarScrollBehavior
                if (behavior != null && available.y > 0f && behavior.state.heightOffset < 0f) {
                    val prev = behavior.state.heightOffset
                    behavior.state.heightOffset =
                        (prev + available.y).coerceIn(behavior.state.heightOffsetLimit, 0f)
                    headerUsed = behavior.state.heightOffset - prev
                }
                val remainingY = (available.y - headerUsed).coerceAtLeast(0f)
                val totalConsumedY = consumed.y + headerUsed
                val absorbed = if (burstGuard.shouldAbsorbOverscroll(totalConsumedY, remainingY, nowMs)) {
                    remainingY
                } else {
                    0f
                }
                val totalHandled = headerUsed + absorbed
                return if (totalHandled != 0f) Offset(0f, totalHandled) else Offset.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                val nowMs = SystemClock.uptimeMillis()
                val behavior = topBarScrollBehavior
                var headerVelocity = Velocity.Zero
                if (behavior != null && available.y > 0f && behavior.state.heightOffset < 0f) {
                    headerVelocity = behavior.nestedScrollConnection.onPostFling(consumed, available)
                }
                val remainingY = (available.y - headerVelocity.y).coerceAtLeast(0f)
                val absorbY = if (burstGuard.shouldAbsorbFling(remainingY, nowMs)) {
                    remainingY
                } else {
                    0f
                }
                burstGuard.onFlingFinished(nowMs)
                return Velocity(headerVelocity.x, headerVelocity.y + absorbY)
            }
        }
    }

    var highestMilestone by remember { mutableIntStateOf(-1) }
    var crossedThreshold by remember { mutableStateOf(false) }

    LaunchedEffect(state, haptics, isRefreshing) {
        if (isRefreshing) {
            highestMilestone = -1
            crossedThreshold = false
            return@LaunchedEffect
        }
        snapshotFlow { state.distanceFraction }
            .distinctUntilChanged()
            .collect { fraction ->
                if (fraction <= 0.05f) {
                    highestMilestone = -1
                    crossedThreshold = false
                    return@collect
                }
                if (!crossedThreshold && fraction >= 1.0f) {
                    crossedThreshold = true
                    highestMilestone = PullHapticMilestones.lastIndex
                    haptics.pullThresholdCross()
                } else if (crossedThreshold && fraction < 0.85f) {
                    crossedThreshold = false
                    highestMilestone = PullHapticMilestones.indexOfLast { fraction >= it }
                } else if (!crossedThreshold) {
                    val reached = PullHapticMilestones.indexOfLast { fraction >= it }
                    if (reached > highestMilestone) {
                        highestMilestone = reached
                        haptics.pullTick(PullHapticMilestones[reached])
                    } else if (reached < highestMilestone - 1) {
                        highestMilestone = reached
                    }
                }
            }
    }

    Box(
        modifier = modifier
            .pointerInput(burstGuard) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        if (event.type == PointerEventType.Press &&
                            event.changes.any { it.type == PointerType.Touch }
                        ) {
                            burstGuard.onNewTouchDown()
                        }
                    }
                }
            }
            .pullToRefresh(
                isRefreshing = isRefreshing,
                state = state,
                enabled = pullEnabled || isRefreshing,
                onRefresh = {
                    haptics.pullRelease()
                    onRefresh()
                }
            )
            .nestedScroll(headerFirstConnection),
        contentAlignment = contentAlignment
    ) {
        content()
        PulseContainedRefreshIndicator(
            state = state,
            isRefreshing = isRefreshing,
            modifier = Modifier.align(Alignment.TopCenter)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PulseContainedRefreshIndicator(
    state: PullToRefreshState,
    isRefreshing: Boolean,
    modifier: Modifier = Modifier
) {
    val fraction = if (isRefreshing) 1f else state.distanceFraction.coerceIn(0f, 1.35f)
    if (!isRefreshing && fraction <= 0.02f) return
    val translationY = with(LocalDensity.current) {
        (fraction.coerceIn(0f, 1.2f) * 52.dp.toPx()) - 14.dp.toPx()
    }
    val scale = if (isRefreshing) 1f else fraction.coerceIn(0.35f, 1f)
    Box(
        modifier = modifier
            .graphicsLayer {
                this.translationY = translationY
                this.scaleX = scale
                this.scaleY = scale
                this.alpha = if (isRefreshing) 1f else (fraction * 1.5f).coerceIn(0f, 1f)
            }
            .padding(top = 6.dp)
            .testTag("mobile_pull_to_refresh_indicator"),
        contentAlignment = Alignment.Center
    ) {
        ContainedLoadingIndicator(
            modifier = Modifier.size(44.dp)
        )
    }
}

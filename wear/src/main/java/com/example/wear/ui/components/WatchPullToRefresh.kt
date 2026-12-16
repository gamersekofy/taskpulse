package com.example.wear.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.rotary.onPreRotaryScrollEvent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.TransformingLazyColumnState
import androidx.wear.compose.material3.MaterialTheme
import com.example.wear.ui.theme.rememberWatchHaptics
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Material 3 Expressive Contained Loading Indicator for Wear OS.
 * Renders a circular surface container (`primaryContainer`) enclosing an animated
 * morphing & rotating multi-lobe polygon (`onPrimaryContainer`), matching M3's
 * ContainedLoadingIndicator visual grammar without requiring mobile material3.
 */
@Composable
fun WatchContainedLoadingIndicator(
    isRefreshing: Boolean,
    pullFraction: Float = 1f,
    size: Dp = 44.dp,
    modifier: Modifier = Modifier
) {
    val containerColor = MaterialTheme.colorScheme.primaryContainer
    val indicatorColor = MaterialTheme.colorScheme.onPrimaryContainer

    val infiniteTransition = rememberInfiniteTransition(label = "watch_contained_loader")
    val spinDeg by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "loader_spin"
    )
    val morphPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 750, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "loader_morph"
    )

    val effectiveRotation = if (isRefreshing) spinDeg else (pullFraction.coerceIn(0f, 1.3f) * 220f)
    val effectiveAmplitude = if (isRefreshing) {
        0.13f + 0.08f * morphPhase
    } else {
        0.10f + 0.11f * pullFraction.coerceIn(0f, 1f)
    }
    val lobes = if (isRefreshing && morphPhase > 0.5f) 6 else 8

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(containerColor)
            .semantics { contentDescription = "Refreshing tasks" },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size * 0.56f)) {
            drawExpressiveLobeShape(
                color = indicatorColor,
                lobes = lobes,
                lobeAmplitude = effectiveAmplitude,
                rotationDegrees = effectiveRotation
            )
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawExpressiveLobeShape(
    color: Color,
    lobes: Int,
    lobeAmplitude: Float,
    rotationDegrees: Float
) {
    val cx = size.width / 2f
    val cy = size.height / 2f
    val baseRadius = (size.minDimension / 2f) * (1f - lobeAmplitude)
    val rotRad = rotationDegrees * (PI / 180.0)
    val steps = 48
    val path = Path()
    for (i in 0 until steps) {
        val theta = (i.toDouble() / steps.toDouble()) * 2.0 * PI
        val radius = baseRadius * (1f + lobeAmplitude * cos(lobes * theta).toFloat())
        val angle = theta + rotRad
        val x = cx + radius * cos(angle).toFloat()
        val y = cy + radius * sin(angle).toFloat()
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    drawPath(path = path, color = color)
}

/**
 * Wear OS pull-to-refresh wrapper supporting both touch pull-down and upward rotary crown spin
 * when the scrolling list is already at the top (`!listState.canScrollBackward`).
 */
@Composable
fun WatchPullToRefreshContainer(
    isRefreshing: Boolean,
    listState: TransformingLazyColumnState,
    onRefresh: (() -> Unit)?,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    if (onRefresh == null) {
        Box(modifier = modifier.fillMaxSize()) {
            content()
        }
        return
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val haptics = rememberWatchHaptics()
        val density = LocalDensity.current
        val scope = rememberCoroutineScope()
        val containerHeightPx = with(density) { maxHeight.toPx() }
        val indicatorSize = 44.dp
        val indicatorSizePx = with(density) { indicatorSize.toPx() }
        val triggerPx = (containerHeightPx * 0.57f).coerceAtLeast(with(density) { 96.dp.toPx() })
        val maxPullPx = triggerPx * 1.18f

        val pullOffset = remember { Animatable(0f) }
        var isTouchDragging by remember { mutableStateOf(false) }
        var lastRotaryEventMs by remember { mutableLongStateOf(0L) }
        var thresholdHapticPlayed by remember { mutableStateOf(false) }

        val latestRefreshing by rememberUpdatedState(isRefreshing)
        val latestOnRefresh by rememberUpdatedState(onRefresh)

        LaunchedEffect(lastRotaryEventMs, isTouchDragging, latestRefreshing) {
            if (!isTouchDragging && !latestRefreshing && pullOffset.value > 0f) {
                delay(360L)
                if (!isTouchDragging && !latestRefreshing && pullOffset.value > 0f) {
                    thresholdHapticPlayed = false
                    pullOffset.animateTo(0f, tween(220))
                }
            }
        }

        LaunchedEffect(isRefreshing) {
            if (isRefreshing) {
                thresholdHapticPlayed = false
                pullOffset.snapTo(0f)
            }
        }

        val nestedScrollConnection = remember(listState, triggerPx, maxPullPx) {
            object : NestedScrollConnection {
                override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                    if (latestRefreshing || source != NestedScrollSource.UserInput) return Offset.Zero
                    if (pullOffset.value > 0f && available.y < 0f) {
                        val consumedY = available.y.coerceAtLeast(-pullOffset.value)
                        val next = (pullOffset.value + consumedY).coerceAtLeast(0f)
                        if (next < triggerPx) thresholdHapticPlayed = false
                        scope.launch { pullOffset.snapTo(next) }
                        return Offset(0f, consumedY)
                    }
                    return Offset.Zero
                }

                override fun onPostScroll(
                    consumed: Offset,
                    available: Offset,
                    source: NestedScrollSource
                ): Offset {
                    if (latestRefreshing || source != NestedScrollSource.UserInput) return Offset.Zero
                    if (available.y > 0f && !listState.canScrollBackward) {
                        isTouchDragging = true
                        val next = (pullOffset.value + available.y * 0.85f).coerceIn(0f, maxPullPx)
                        if (next >= triggerPx && !thresholdHapticPlayed) {
                            thresholdHapticPlayed = true
                            haptics.select()
                        }
                        scope.launch { pullOffset.snapTo(next) }
                        return Offset(0f, available.y)
                    }
                    return Offset.Zero
                }

                override suspend fun onPreFling(available: Velocity): Velocity {
                    isTouchDragging = false
                    if (!latestRefreshing && pullOffset.value >= triggerPx) {
                        thresholdHapticPlayed = false
                        pullOffset.snapTo(0f)
                        haptics.confirm()
                        latestOnRefresh()
                    } else if (pullOffset.value > 0f) {
                        thresholdHapticPlayed = false
                        pullOffset.animateTo(0f, tween(200))
                    }
                    return Velocity.Zero
                }
            }
        }

        val pullFraction = (pullOffset.value / triggerPx).coerceIn(0f, 1.18f)
        val showIndicator = isRefreshing || pullFraction > 0.04f

        Box(
            modifier = Modifier
                .fillMaxSize()
                .nestedScroll(nestedScrollConnection)
                .onPreRotaryScrollEvent { event ->
                    if (latestRefreshing) return@onPreRotaryScrollEvent false
                    val delta = event.verticalScrollPixels
                    if (pullOffset.value > 0f && delta > 0f) {
                        val next = (pullOffset.value - delta * 0.55f).coerceAtLeast(0f)
                        if (next < triggerPx) thresholdHapticPlayed = false
                        lastRotaryEventMs = event.uptimeMillis
                        scope.launch { pullOffset.snapTo(next) }
                        return@onPreRotaryScrollEvent true
                    }
                    if (delta < 0f && !listState.canScrollBackward) {
                        val next = (pullOffset.value + (-delta) * 0.55f).coerceIn(0f, maxPullPx)
                        lastRotaryEventMs = event.uptimeMillis
                        if (next >= triggerPx) {
                            thresholdHapticPlayed = false
                            haptics.confirm()
                            scope.launch { pullOffset.snapTo(0f) }
                            latestOnRefresh()
                        } else {
                            scope.launch { pullOffset.snapTo(next) }
                        }
                        return@onPreRotaryScrollEvent true
                    }
                    false
                }
        ) {
            content()

            if (showIndicator) {
                val scale = if (isRefreshing) 1f else pullFraction.coerceIn(0.45f, 1f)
                val topPadPx = with(density) { 4.dp.toPx() }
                val centerY = (containerHeightPx * 0.50f - indicatorSizePx / 2f - topPadPx).coerceAtLeast(0f)
                val dockY = (containerHeightPx * 0.17f - topPadPx).coerceAtLeast(with(density) { 24.dp.toPx() })
                val translateY = if (isRefreshing) {
                    dockY
                } else {
                    centerY * pullFraction.coerceIn(0f, 1.08f)
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 4.dp)
                        .graphicsLayer {
                            translationY = translateY
                            scaleX = scale
                            scaleY = scale
                            alpha = if (isRefreshing) 1f else (pullFraction * 1.4f).coerceIn(0f, 1f)
                        }
                        .testTag("watch_pull_to_refresh_indicator")
                ) {
                    WatchContainedLoadingIndicator(
                        isRefreshing = isRefreshing,
                        pullFraction = pullFraction,
                        size = indicatorSize
                    )
                }
            }
        }
    }
}

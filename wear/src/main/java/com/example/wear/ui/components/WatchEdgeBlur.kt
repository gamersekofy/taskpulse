package com.example.wear.ui.components

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.TransformingLazyColumnState
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold

/**
 * Provides whether opt-in frosted top/bottom edge blur is actively enabled on this watch
 * (user opted in, device runs Wear OS 4+ / API 31+, and the watch is not in ambient mode).
 *
 * When `false`, blur host composables invoke their `content()` directly with zero extra
 * offscreen `GraphicsLayer` recording or GPU blur overhead.
 */
val LocalWatchEdgeBlurEnabled = compositionLocalOf { false }

fun isWatchEdgeBlurSupported(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

private val WatchBlurRadius = 13.dp

/**
 * Wraps the `AppScaffold` content (below `TimeText` in z-order) and adds a subtle frosted
 * rectangle-clamped blur band along the top edge so `TimeText` stays sharp and legible over
 * scrolling cards.
 */
@Composable
fun WatchTopEdgeBlurHost(
    showTopBlur: Boolean,
    modifier: Modifier = Modifier,
    bandHeight: Dp = 36.dp,
    content: @Composable BoxScope.() -> Unit
) {
    val effects = LocalWatchVisualEffectsConfig.current
    val useLiquidGlass = effects.liquidGlassEdges && !effects.isAmbient && isWatchOpticalShaderSupported()
    val active = (LocalWatchEdgeBlurEnabled.current || useLiquidGlass) && showTopBlur && isWatchEdgeBlurSupported()
    val backdropLayer = rememberGraphicsLayer()
    val backdropColor = MaterialTheme.colorScheme.background

    // Keep `content` at a single unconditional composition slot so toggling `showTopBlur`
    // (e.g. when a stepper hides `TimeText`) never unmounts the NavHost or resets editor state.
    Box(modifier = modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (active) {
                        Modifier.drawWithContent {
                            if (size.width > 0f && size.height > 0f) {
                                backdropLayer.record {
                                    drawRect(color = backdropColor)
                                    this@drawWithContent.drawContent()
                                }
                                drawLayer(backdropLayer)
                            } else {
                                drawContent()
                            }
                        }
                    } else {
                        Modifier
                    }
                ),
            content = content
        )
        if (active) {
            WatchFeatheredBlurBand(
                backdropLayer = backdropLayer,
                backdropColor = backdropColor,
                bandHeight = bandHeight,
                isTop = true,
                offsetYPx = 0f,
                modifier = Modifier.align(Alignment.TopCenter)
            )
        }
    }
}

/**
 * Wraps scrollable content inside a `ScreenScaffold` so the bottom frosted blur band sits
 * strictly behind `EdgeButton`, `PositionIndicator`, and `HorizontalPageIndicator` dots.
 */
@Composable
fun BoxScope.WatchBottomEdgeBlurBox(
    modifier: Modifier = Modifier,
    bandHeight: Dp = 34.dp,
    content: @Composable BoxScope.() -> Unit
) {
    val effects = LocalWatchVisualEffectsConfig.current
    val useLiquidGlass = effects.liquidGlassEdges && !effects.isAmbient && isWatchOpticalShaderSupported()
    val active = (LocalWatchEdgeBlurEnabled.current || useLiquidGlass) && isWatchEdgeBlurSupported()
    val backdropLayer = rememberGraphicsLayer()
    val backdropColor = MaterialTheme.colorScheme.background
    var containerHeightPx by remember { mutableIntStateOf(0) }
    var bandHeightPx by remember { mutableIntStateOf(0) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged { containerHeightPx = it.height }
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (active) {
                        Modifier.drawWithContent {
                            if (size.width > 0f && size.height > 0f) {
                                backdropLayer.record {
                                    drawRect(color = backdropColor)
                                    this@drawWithContent.drawContent()
                                }
                                drawLayer(backdropLayer)
                            } else {
                                drawContent()
                            }
                        }
                    } else {
                        Modifier
                    }
                ),
            content = content
        )
        if (active) {
            val offsetY = (containerHeightPx - bandHeightPx).coerceAtLeast(0).toFloat()
            WatchFeatheredBlurBand(
                backdropLayer = backdropLayer,
                backdropColor = backdropColor,
                bandHeight = bandHeight,
                isTop = false,
                offsetYPx = offsetY,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .onSizeChanged { bandHeightPx = it.height }
            )
        }
    }
}

/**
 * Drop-in replacement for Wear M3 [ScreenScaffold] that applies [WatchBottomEdgeBlurBox] strictly
 * behind `edgeButton`, `scrollIndicator`, and any parent `HorizontalPagerScaffold` page indicator.
 */
@Composable
fun WatchScreenScaffold(
    scrollState: TransformingLazyColumnState,
    modifier: Modifier = Modifier,
    edgeButton: (@Composable BoxScope.() -> Unit)? = null,
    content: @Composable BoxScope.(PaddingValues) -> Unit
) {
    val effects = LocalWatchVisualEffectsConfig.current
    if (edgeButton != null) {
        ScreenScaffold(
            scrollState = scrollState,
            modifier = modifier,
            edgeButton = edgeButton
        ) { contentPadding ->
            WatchBottomEdgeBlurBox(bandHeight = 52.dp) {
                WatchAuroraBackdrop(
                    enabled = effects.auroraBackdrop,
                    reducedMotion = effects.reducedMotion,
                    isAmbient = effects.isAmbient,
                    colorCycle = effects.auroraColorCycle,
                    modifier = Modifier.matchParentSize()
                )
                content(contentPadding)
            }
        }
    } else {
        ScreenScaffold(
            scrollState = scrollState,
            modifier = modifier
        ) { contentPadding ->
            WatchBottomEdgeBlurBox(bandHeight = 34.dp) {
                WatchAuroraBackdrop(
                    enabled = effects.auroraBackdrop,
                    reducedMotion = effects.reducedMotion,
                    isAmbient = effects.isAmbient,
                    colorCycle = effects.auroraColorCycle,
                    modifier = Modifier.matchParentSize()
                )
                content(contentPadding)
            }
        }
    }
}

@Composable
fun WatchScreenScaffold(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.(PaddingValues) -> Unit
) {
    ScreenScaffold(modifier = modifier, content = content)
}

@Composable
private fun WatchFeatheredBlurBand(
    backdropLayer: GraphicsLayer,
    backdropColor: Color,
    bandHeight: Dp,
    isTop: Boolean,
    offsetYPx: Float,
    modifier: Modifier = Modifier
) {
    val alphaMask = remember(isTop) {
        if (isTop) {
            Brush.verticalGradient(
                0f to Color.Black,
                0.50f to Color.Black,
                1f to Color.Transparent
            )
        } else {
            Brush.verticalGradient(
                0f to Color.Transparent,
                0.50f to Color.Black,
                1f to Color.Black
            )
        }
    }
    val tintBrush = remember(isTop, backdropColor) {
        if (isTop) {
            Brush.verticalGradient(
                0f to backdropColor.copy(alpha = 0.56f),
                0.60f to backdropColor.copy(alpha = 0.24f),
                1f to Color.Transparent
            )
        } else {
            Brush.verticalGradient(
                0f to Color.Transparent,
                0.40f to backdropColor.copy(alpha = 0.24f),
                1f to backdropColor.copy(alpha = 0.58f)
            )
        }
    }

    val effects = LocalWatchVisualEffectsConfig.current
    val useLiquidGlass = effects.liquidGlassEdges && !effects.isAmbient && isWatchOpticalShaderSupported()
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(bandHeight)
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .drawWithContent {
                    drawContent()
                    drawRect(brush = alphaMask, blendMode = BlendMode.DstIn)
                }
        ) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .clipToBounds()
                    .blur(radius = WatchBlurRadius, edgeTreatment = BlurredEdgeTreatment.Rectangle)
                    .watchLiquidGlassBandRefraction(enabled = useLiquidGlass)
                    .drawWithContent {
                        drawRect(color = backdropColor)
                        translate(top = -offsetYPx) {
                            drawLayer(backdropLayer)
                        }
                    }
            )
        }
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(tintBrush)
        )
    }
}

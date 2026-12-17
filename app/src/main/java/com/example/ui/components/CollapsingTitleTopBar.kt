package com.example.ui.components

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.DecayAnimationSpec
import androidx.compose.animation.core.animateDecay
import androidx.compose.animation.core.animateTo
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.material3.TopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import com.example.ui.theme.FrauncesDisplayFamily
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

private const val LAYOUT_ID_TITLE = "collapsing_title"
private const val LAYOUT_ID_ACTIONS = "collapsing_actions"

internal const val COLLAPSING_TITLE_EXPANDED_SP = 40f
internal const val COLLAPSING_TITLE_COLLAPSED_SP = 24f

/**
 * Computes the continuous scale and visual max-width constraint for the single-label collapsing
 * top bar so the title shrinks cleanly via GPU transform without duplicating text or colliding
 * with trailing action icons.
 */
internal fun computeCollapsingTitleTransform(
    collapsedFraction: Float,
    expandedFontSp: Float = COLLAPSING_TITLE_EXPANDED_SP,
    collapsedFontSp: Float = COLLAPSING_TITLE_COLLAPSED_SP,
    expandedVisualWidthPx: Float = 1000f,
    collapsedVisualWidthPx: Float = 600f
): CollapsingTitleTransform {
    val fraction = collapsedFraction.coerceIn(0f, 1f)
    val safeExpanded = expandedFontSp.coerceAtLeast(1f)
    val targetScale = (collapsedFontSp / safeExpanded).coerceIn(0.25f, 1f)
    val scale = lerp(1f, targetScale, fraction)
    // Begin reserving trailing action-row width slightly before the title glides upward into
    // the pinned row so long titles never briefly overlap the Search/Overflow/Avatar icons.
    val widthFraction = (fraction * 1.4f).coerceIn(0f, 1f)
    val visualWidth = lerp(expandedVisualWidthPx, collapsedVisualWidthPx, widthFraction).coerceAtLeast(0f)
    return CollapsingTitleTransform(
        fraction = fraction,
        scale = scale,
        visualWidthPx = visualWidth,
        unscaledMaxWidthPx = (visualWidth / scale).coerceAtLeast(0f)
    )
}

internal data class CollapsingTitleTransform(
    val fraction: Float,
    val scale: Float,
    val visualWidthPx: Float,
    val unscaledMaxWidthPx: Float
)

/**
 * Single-label collapsing top app bar backed by Material 3's [TopAppBarScrollBehavior].
 *
 * Unlike `MediumTopAppBar`, which composes and cross-fades two separate copies of `title` while
 * clipping mid-transition, this bar renders one [Text] and smoothly glides and scales it between
 * the expanded bottom-left slot and the pinned top-left row alongside [actions].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CollapsingTitleTopBar(
    title: String,
    scrollBehavior: TopAppBarScrollBehavior?,
    modifier: Modifier = Modifier,
    collapsedHeight: Dp = 64.dp,
    expandedHeight: Dp = 124.dp,
    windowInsets: WindowInsets = TopAppBarDefaults.windowInsets,
    containerColor: Color = MaterialTheme.colorScheme.background,
    titleColor: Color = MaterialTheme.colorScheme.onBackground,
    actions: @Composable RowScope.() -> Unit = {}
) {
    val density = LocalDensity.current
    val collapsedPx = with(density) { collapsedHeight.toPx() }
    val baseExpandedPx = with(density) { expandedHeight.toPx() }.coerceAtLeast(collapsedPx)
    val estimatedTitleHeightPx = with(density) { 46.sp.toPx() }
    val bottomPaddingPx = with(density) { 12.dp.toPx() }
    val startPaddingPx = with(density) { 16.dp.toPx() }
    val endPaddingPx = with(density) { 4.dp.toPx() }
    val actionGapPx = with(density) { 8.dp.toPx() }

    val effectiveExpandedPx = max(
        baseExpandedPx,
        collapsedPx + estimatedTitleHeightPx + bottomPaddingPx
    )
    val desiredOffsetLimit = -(effectiveExpandedPx - collapsedPx).coerceAtLeast(0f)

    SideEffect {
        val state = scrollBehavior?.state ?: return@SideEffect
        if (abs(state.heightOffsetLimit - desiredOffsetLimit) > 0.5f) {
            state.heightOffsetLimit = desiredOffsetLimit
        }
    }

    val dragModifier = if (scrollBehavior != null && !scrollBehavior.isPinned) {
        Modifier.draggable(
            orientation = Orientation.Vertical,
            state = rememberDraggableState { delta ->
                val state = scrollBehavior.state
                state.heightOffset = (state.heightOffset + delta).coerceIn(state.heightOffsetLimit, 0f)
            },
            onDragStopped = { velocity ->
                settleCollapsingTopBar(
                    state = scrollBehavior.state,
                    velocity = velocity,
                    flingAnimationSpec = scrollBehavior.flingAnimationSpec,
                    snapAnimationSpec = scrollBehavior.snapAnimationSpec
                )
            }
        )
    } else {
        Modifier
    }

    Surface(
        color = containerColor,
        contentColor = titleColor,
        modifier = modifier
            .fillMaxWidth()
            .then(dragModifier)
            .testTag("collapsing_top_bar")
    ) {
        Layout(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(windowInsets),
            content = {
                Box(modifier = Modifier.layoutId(LAYOUT_ID_TITLE)) {
                    Text(
                        text = title,
                        fontFamily = FrauncesDisplayFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = COLLAPSING_TITLE_EXPANDED_SP.sp,
                        lineHeight = 46.sp,
                        letterSpacing = (-0.6).sp,
                        color = titleColor,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .semantics { heading() }
                            .testTag("collapsing_top_bar_title")
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.layoutId(LAYOUT_ID_ACTIONS),
                    content = actions
                )
            }
        ) { measurables, constraints ->
            val actionsMeasurable = measurables.first { it.layoutId == LAYOUT_ID_ACTIONS }
            val titleMeasurable = measurables.first { it.layoutId == LAYOUT_ID_TITLE }

            val collapsedHeightInt = collapsedPx.roundToInt().coerceAtLeast(0)
            val actionsPlaceable = actionsMeasurable.measure(
                constraints.copy(
                    minWidth = 0,
                    minHeight = 0,
                    maxHeight = collapsedHeightInt
                )
            )

            val state = scrollBehavior?.state
            val limit = if (state != null && state.heightOffsetLimit < 0f) {
                state.heightOffsetLimit
            } else {
                desiredOffsetLimit
            }
            val heightOffset = (state?.heightOffset ?: 0f).coerceIn(limit, 0f)
            val fraction = if (limit < 0f) {
                (heightOffset / limit).coerceIn(0f, 1f)
            } else {
                0f
            }

            val totalWidth = constraints.maxWidth.toFloat()
            val expandedVisualWidth = (totalWidth - startPaddingPx - endPaddingPx - 12.dp.toPx()).coerceAtLeast(0f)
            val collapsedVisualWidth = (
                totalWidth - startPaddingPx - endPaddingPx - actionsPlaceable.width - actionGapPx
                ).coerceAtLeast(0f)

            val transform = computeCollapsingTitleTransform(
                collapsedFraction = fraction,
                expandedVisualWidthPx = expandedVisualWidth,
                collapsedVisualWidthPx = collapsedVisualWidth
            )
            val unscaledMaxWidth = transform.unscaledMaxWidthPx
                .roundToInt()
                .coerceIn(0, (constraints.maxWidth * 2).coerceAtLeast(0))

            val titlePlaceable = titleMeasurable.measure(
                constraints.copy(
                    minWidth = 0,
                    minHeight = 0,
                    maxWidth = unscaledMaxWidth
                )
            )
            val measuredHeightFloat = titlePlaceable.height.toFloat()
            val currentExpandedPx = max(effectiveExpandedPx, collapsedPx + measuredHeightFloat + bottomPaddingPx)
            val currentHeightPx = (currentExpandedPx + heightOffset).coerceIn(collapsedPx, currentExpandedPx)
            val layoutHeight = currentHeightPx.roundToInt()

            val expandedCenterY = currentExpandedPx - bottomPaddingPx - measuredHeightFloat / 2f
            val collapsedCenterY = collapsedPx / 2f
            val centerY = lerp(expandedCenterY, collapsedCenterY, fraction)
            val titleX = startPaddingPx.roundToInt()
            val titleY = (centerY - measuredHeightFloat / 2f).roundToInt()

            val actionsX = (constraints.maxWidth - endPaddingPx.roundToInt() - actionsPlaceable.width)
                .coerceAtLeast(0)
            val actionsY = ((collapsedHeightInt - actionsPlaceable.height) / 2).coerceAtLeast(0)

            layout(constraints.maxWidth, layoutHeight) {
                titlePlaceable.placeRelativeWithLayer(titleX, titleY) {
                    scaleX = transform.scale
                    scaleY = transform.scale
                    transformOrigin = TransformOrigin(0f, 0.5f)
                }
                actionsPlaceable.placeRelative(actionsX, actionsY)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
private suspend fun settleCollapsingTopBar(
    state: TopAppBarState,
    velocity: Float,
    flingAnimationSpec: DecayAnimationSpec<Float>?,
    snapAnimationSpec: AnimationSpec<Float>?
) {
    if (state.collapsedFraction < 0.01f || state.collapsedFraction > 0.99f) return
    if (flingAnimationSpec != null && abs(velocity) > 1f) {
        var lastValue = 0f
        AnimationState(initialValue = 0f, initialVelocity = velocity)
            .animateDecay(flingAnimationSpec) {
                val delta = value - lastValue
                val initial = state.heightOffset
                state.heightOffset = (initial + delta).coerceIn(state.heightOffsetLimit, 0f)
                val consumed = abs(initial - state.heightOffset)
                lastValue = value
                if (abs(delta - consumed) > 0.5f) cancelAnimation()
            }
    }
    if (snapAnimationSpec != null && state.heightOffset < 0f && state.heightOffset > state.heightOffsetLimit) {
        val target = if (state.collapsedFraction < 0.5f) 0f else state.heightOffsetLimit
        AnimationState(initialValue = state.heightOffset).animateTo(
            targetValue = target,
            animationSpec = snapAnimationSpec
        ) {
            state.heightOffset = value
        }
    }
}

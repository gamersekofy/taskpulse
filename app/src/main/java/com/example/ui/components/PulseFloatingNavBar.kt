package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.PulseDestination
import com.example.ui.theme.ExpressiveCookieShape
import com.example.ui.theme.FredokaPlayfulFamily
import kotlin.math.roundToInt

/**
 * Portrait floating navigation pill paired with a detached scalloped primary action button.
 *
 * Uses a single gliding filled capsule behind the four tabs and measures each tab's natural
 * label width plus smoothly animated active icon slot, guaranteeing zero label truncation on
 * every animation frame.
 */
@Composable
fun PulseFloatingNavBar(
    destinations: List<PulseDestination>,
    currentDestination: PulseDestination,
    onSelectDestination: (PulseDestination) -> Unit,
    showActionButton: Boolean,
    isQuickCaptureAction: Boolean,
    onActionClick: () -> Unit,
    useBlur: Boolean = false,
    modifier: Modifier = Modifier
) {
    val haptics = rememberExpressiveHaptics()
    val effects = LocalVisualEffectsConfig.current
    val liquidGlass = effects.liquidGlassEdges && isLiquidGlassSupported()
    val insets = WindowInsets.navigationBars
        .union(WindowInsets.displayCutout)
        .only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(insets)
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .widthIn(max = 520.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            shape = CircleShape,
            color = when {
                liquidGlass -> MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.78f)
                useBlur -> MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.88f)
                else -> MaterialTheme.colorScheme.surfaceContainerHigh
            },
            border = when {
                liquidGlass -> null
                useBlur -> BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.36f))
                else -> null
            },
            shadowElevation = if (useBlur || liquidGlass) 0.dp else 6.dp,
            tonalElevation = if (useBlur || liquidGlass) 0.dp else 2.dp,
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 60.dp)
                .liquidGlassRim(cornerRadius = 32.dp, enabled = liquidGlass, intensity = 1.05f)
                .testTag("floating_nav_bar")
        ) {
            Box(modifier = Modifier.fillMaxWidth()) {
                if (liquidGlass) {
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .liquidGlassBackingLayer(
                                cornerRadius = 32.dp,
                                enabled = true,
                                rimWidth = 16.dp,
                                refraction = 5.dp
                            )
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.28f))
                    )
                }
                SlidingNavTabsRow(
                    destinations = destinations,
                    currentDestination = currentDestination,
                    liquidGlass = liquidGlass,
                    onSelectDestination = { dest ->
                        haptics.navTap(isReselect = currentDestination == dest)
                        onSelectDestination(dest)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 6.dp)
                )
            }
        }

        if (showActionButton) {
            val fabInteraction = remember { MutableInteractionSource() }
            var clickCount by remember { mutableIntStateOf(0) }
            val (shellRotation, iconTilt) = rememberCookieFabRotation(fabInteraction, clickCount)
            val actionDescription = if (isQuickCaptureAction) "Quick Capture" else "Add task"
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(58.dp)
                    .bouncyPressScale(fabInteraction, pressedScale = 0.90f)
                    .clip(ExpressiveCookieShape)
                    .clickable(
                        interactionSource = fabInteraction,
                        indication = ripple(bounded = true),
                        role = Role.Button,
                        onClick = {
                            clickCount++
                            onActionClick()
                        }
                    )
                    .testTag("main_fab")
            ) {
                Surface(
                    shape = ExpressiveCookieShape,
                    color = if (liquidGlass) {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.90f)
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                    shadowElevation = if (useBlur || liquidGlass) 0.dp else 6.dp,
                    modifier = Modifier
                        .size(58.dp)
                        .graphicsLayer { rotationZ = shellRotation }
                        .liquidGlassRim(cornerRadius = 26.dp, enabled = liquidGlass, intensity = 1.15f)
                ) {}
                Icon(
                    imageVector = if (isQuickCaptureAction) Icons.Rounded.Bolt else Icons.Rounded.Add,
                    contentDescription = actionDescription,
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier
                        .size(26.dp)
                        .graphicsLayer { rotationZ = iconTilt }
                )
            }
        }
    }
}

private const val INDICATOR_LAYOUT_ID = "sliding_nav_indicator"

@Composable
private fun SlidingNavTabsRow(
    destinations: List<PulseDestination>,
    currentDestination: PulseDestination,
    liquidGlass: Boolean,
    onSelectDestination: (PulseDestination) -> Unit,
    modifier: Modifier = Modifier
) {
    if (destinations.isEmpty()) return
    val selectedIndex = destinations.indexOf(currentDestination).coerceAtLeast(0)
    val pillColor = if (liquidGlass) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.86f)
    } else {
        MaterialTheme.colorScheme.primaryContainer
    }
    val activeContentColor = MaterialTheme.colorScheme.onPrimaryContainer
    val inactiveContentColor = MaterialTheme.colorScheme.onSurfaceVariant

    // Single gliding spring position (in tab-index space) so one capsule glides smoothly across
    // all tabs without two pills ever overlapping or fading against each other.
    val animatedIndex by animateFloatAsState(
        targetValue = selectedIndex.toFloat(),
        animationSpec = spring(
            dampingRatio = 0.80f,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "sliding_nav_indicator_index"
    )

    // Per-tab selection progress drives icon expansion and padding slack in sync with the glide.
    val selectionFractions = destinations.mapIndexed { idx, dest ->
        val fraction by animateFloatAsState(
            targetValue = if (idx == selectedIndex) 1f else 0f,
            animationSpec = spring(
                dampingRatio = 0.84f,
                stiffness = Spring.StiffnessMediumLow
            ),
            label = "nav_tab_frac_${dest.name}"
        )
        fraction
    }

    Layout(
        modifier = modifier
            .height(48.dp)
            .testTag("floating_nav_tabs_row"),
        content = {
            Box(
                modifier = Modifier
                    .layoutId(INDICATOR_LAYOUT_ID)
                    .clip(CircleShape)
                    .background(pillColor)
                    .liquidGlassRim(cornerRadius = 24.dp, enabled = liquidGlass, intensity = 0.9f)
                    .testTag("floating_nav_sliding_pill")
            )
            destinations.forEachIndexed { idx, dest ->
                val isSelected = idx == selectedIndex
                val fraction = selectionFractions[idx]
                val label = stringResource(dest.labelRes)
                val contentColor by animateColorAsState(
                    targetValue = if (isSelected) activeContentColor else inactiveContentColor,
                    animationSpec = spring(stiffness = Spring.StiffnessMedium),
                    label = "nav_tab_fg_${dest.name}"
                )
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .clip(CircleShape)
                        .semantics { selected = isSelected }
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = ripple(bounded = true),
                            role = Role.Tab,
                            onClick = { onSelectDestination(dest) }
                        )
                        .testTag("nav_item_${dest.name.lowercase()}")
                ) {
                    SlidingNavTabLabel(
                        icon = dest.selectedIcon,
                        label = label,
                        contentColor = contentColor,
                        isSelected = isSelected,
                        iconFraction = fraction.coerceIn(0f, 1f)
                    )
                }
            }
        }
    ) { measurables, constraints ->
        val indicatorMeasurable = measurables.first { it.layoutId == INDICATOR_LAYOUT_ID }
        val tabMeasurables = measurables.filter { it.layoutId != INDICATOR_LAYOUT_ID }
        val count = tabMeasurables.size
        val heightPx = constraints.maxHeight
        val availableWidth = constraints.maxWidth.coerceAtLeast(0)
        val minPadPx = 6.dp.roundToPx()
        val activeExtraPadPx = 10.dp.roundToPx()

        // Measure every tab's natural width without clipping its text.
        val naturalWidths = IntArray(count) { i ->
            val intrinsic = tabMeasurables[i].maxIntrinsicWidth(heightPx)
            val pad = minPadPx * 2 + (activeExtraPadPx * selectionFractions[i].coerceIn(0f, 1f)).roundToInt()
            intrinsic + pad
        }

        val totalNatural = naturalWidths.sum()
        val tabWidths = IntArray(count)
        if (totalNatural <= availableWidth) {
            val extra = availableWidth - totalNatural
            val perTab = extra / count
            var remainder = extra % count
            for (i in 0 until count) {
                tabWidths[i] = naturalWidths[i] + perTab + if (remainder-- > 0) 1 else 0
            }
        } else {
            // Very narrow widths: shrink proportionally while keeping a safe floor.
            val scale = availableWidth.toFloat() / totalNatural.toFloat().coerceAtLeast(1f)
            var assigned = 0
            for (i in 0 until count) {
                val w = if (i == count - 1) {
                    (availableWidth - assigned).coerceAtLeast(0)
                } else {
                    (naturalWidths[i] * scale).roundToInt()
                }
                tabWidths[i] = w
                assigned += w
            }
        }

        val tabPlaceables = tabMeasurables.mapIndexed { i, m ->
            m.measure(Constraints.fixed(tabWidths[i], heightPx))
        }

        val tabLefts = IntArray(count)
        var cursorX = 0
        for (i in 0 until count) {
            tabLefts[i] = cursorX
            cursorX += tabWidths[i]
        }

        // Interpolate indicator left & width cleanly across the measured tab bounds (including
        // subtle spring overshoot clamped safely to the pill container bounds).
        val clampedIdx = animatedIndex.coerceIn(0f, (count - 1).toFloat())
        val low = clampedIdx.toInt().coerceIn(0, count - 1)
        val high = (low + 1).coerceIn(0, count - 1)
        val t = clampedIdx - low
        val rawLeft = tabLefts[low] + (tabLefts[high] - tabLefts[low]) * t
        val rawWidth = tabWidths[low] + (tabWidths[high] - tabWidths[low]) * t
        val overshoot = animatedIndex - clampedIdx
        val pillWidth = rawWidth.roundToInt().coerceIn(0, availableWidth)
        val pillLeft = (rawLeft + overshoot * 10f).roundToInt().coerceIn(0, (availableWidth - pillWidth).coerceAtLeast(0))

        val indicatorPlaceable = indicatorMeasurable.measure(Constraints.fixed(pillWidth, heightPx))

        layout(availableWidth, heightPx) {
            indicatorPlaceable.placeRelative(pillLeft, 0)
            for (i in 0 until count) {
                tabPlaceables[i].placeRelative(tabLefts[i], 0)
            }
        }
    }
}

@Composable
private fun SlidingNavTabLabel(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    contentColor: Color,
    isSelected: Boolean,
    iconFraction: Float
) {
    Layout(
        content = {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier
                    .size(18.dp)
                    .graphicsLayer {
                        val s = 0.72f + 0.28f * iconFraction
                        scaleX = s
                        scaleY = s
                        alpha = iconFraction
                    }
            )
            // Render with SemiBold consistently in measurement weight so width never jumps
            // between Medium and SemiBold mid-glide; visually swap tint and subtle weight.
            Text(
                text = label,
                color = contentColor,
                fontFamily = FredokaPlayfulFamily,
                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                fontSize = 12.5.sp,
                lineHeight = 16.sp,
                letterSpacing = 0.sp,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Clip
            )
        }
    ) { measurables, constraints ->
        val gapPx = 4.dp.roundToPx()
        val iconFullPx = 18.dp.roundToPx()
        val iconSlotPx = ((iconFullPx + gapPx) * iconFraction).roundToInt()
        val textPlaceable = measurables[1].measure(
            constraints.copy(minWidth = 0, minHeight = 0)
        )
        val iconPlaceable = if (iconFraction > 0.01f) {
            measurables[0].measure(Constraints.fixed(iconFullPx, iconFullPx))
        } else {
            null
        }
        val totalWidth = (iconSlotPx + textPlaceable.width).coerceAtMost(constraints.maxWidth.coerceAtLeast(0))
        val totalHeight = maxOf(textPlaceable.height, iconFullPx).coerceAtMost(constraints.maxHeight.coerceAtLeast(0))
        layout(totalWidth, totalHeight) {
            if (iconPlaceable != null) {
                val iconX = iconSlotPx - gapPx - iconFullPx
                val iconY = (totalHeight - iconPlaceable.height) / 2
                iconPlaceable.placeRelative(iconX, iconY)
            }
            val textY = (totalHeight - textPlaceable.height) / 2
            textPlaceable.placeRelative(iconSlotPx, textY)
        }
    }
}

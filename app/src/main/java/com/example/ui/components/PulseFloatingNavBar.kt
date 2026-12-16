package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.PulseDestination
import com.example.ui.theme.ExpressiveCookieShape
import com.example.ui.theme.FredokaPlayfulFamily

/**
 * Portrait floating navigation pill paired with a detached scalloped primary action button.
 * Only the active tab displays an icon inside a filled capsule; inactive tabs remain text-only.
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
            color = if (useBlur) {
                MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.88f)
            } else {
                MaterialTheme.colorScheme.surfaceContainerHigh
            },
            border = if (useBlur) {
                BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.36f))
            } else {
                null
            },
            shadowElevation = if (useBlur) 0.dp else 6.dp,
            tonalElevation = if (useBlur) 0.dp else 2.dp,
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 60.dp)
                .testTag("floating_nav_bar")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                destinations.forEach { dest ->
                    val isSelected = currentDestination == dest
                    val label = stringResource(dest.labelRes)
                    val isLongLabel = dest == PulseDestination.SCHEDULE || dest == PulseDestination.PROJECTS
                    val targetWeight = when {
                        isSelected && isLongLabel -> 1.48f
                        isSelected -> 1.24f
                        isLongLabel -> 1.0f
                        else -> 0.84f
                    }
                    val tabWeight by animateFloatAsState(
                        targetValue = targetWeight,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        ),
                        label = "nav_tab_weight_${dest.name}"
                    )
                    val pillColor by animateColorAsState(
                        targetValue = if (isSelected) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            Color.Transparent
                        },
                        label = "nav_tab_bg_${dest.name}"
                    )
                    val contentColor by animateColorAsState(
                        targetValue = if (isSelected) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        label = "nav_tab_fg_${dest.name}"
                    )

                    Surface(
                        shape = CircleShape,
                        color = pillColor,
                        contentColor = contentColor,
                        modifier = Modifier
                            .weight(tabWeight)
                            .height(48.dp)
                            .clip(CircleShape)
                            .semantics { selected = isSelected }
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = ripple(bounded = true),
                                role = Role.Tab,
                                onClick = {
                                    haptics.navTap(isReselect = isSelected)
                                    onSelectDestination(dest)
                                }
                            )
                            .testTag("nav_item_${dest.name.lowercase()}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = if (isSelected) 10.dp else 4.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AnimatedVisibility(
                                visible = isSelected,
                                enter = fadeIn() + expandHorizontally(
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioMediumBouncy,
                                        stiffness = Spring.StiffnessMedium
                                    ),
                                    expandFrom = Alignment.Start
                                ),
                                exit = fadeOut() + shrinkHorizontally(shrinkTowards = Alignment.Start)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = dest.selectedIcon,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                }
                            }
                            Text(
                                text = label,
                                fontFamily = FredokaPlayfulFamily,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                fontSize = 12.5.sp,
                                lineHeight = 16.sp,
                                letterSpacing = 0.sp,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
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
                    color = MaterialTheme.colorScheme.primary,
                    shadowElevation = if (useBlur) 0.dp else 6.dp,
                    modifier = Modifier
                        .size(58.dp)
                        .graphicsLayer { rotationZ = shellRotation }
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

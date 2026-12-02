package com.example.ui

import android.content.res.Configuration
import androidx.window.core.layout.WindowSizeClass

data class FocusAdaptiveMetrics(
    val isTabletSplit: Boolean,
    val isPhoneLandscape: Boolean
)

/**
 * Computes layout mode without reading IME-shrunk container heights.
 * Soft keyboards reduce Compose container `maxHeight`, which previously caused portrait phones
 * to flip into landscape split cards and landscape tablets to collapse into single-column phone mode.
 */
fun computeFocusAdaptiveMetrics(
    containerMaxWidthDp: Int,
    windowWidthAtLeastExpanded: Boolean,
    windowHeightAtLeastMedium: Boolean,
    screenHeightDp: Int,
    orientation: Int,
    smallestScreenWidthDp: Int = 0
): FocusAdaptiveMetrics {
    val hasTabletWidth = containerMaxWidthDp >= 720 || windowWidthAtLeastExpanded
    val isTabletDisplay = smallestScreenWidthDp >= 600 || (windowHeightAtLeastMedium && screenHeightDp >= 500)
    val isTabletSplit = hasTabletWidth && isTabletDisplay
    val isPhoneLandscape = !isTabletSplit &&
        orientation == Configuration.ORIENTATION_LANDSCAPE &&
        (screenHeightDp < 500 || smallestScreenWidthDp in 1..599)
    return FocusAdaptiveMetrics(
        isTabletSplit = isTabletSplit,
        isPhoneLandscape = isPhoneLandscape
    )
}

fun WindowSizeClass.isFocusHeightMediumOrLarger(): Boolean =
    isHeightAtLeastBreakpoint(WindowSizeClass.HEIGHT_DP_MEDIUM_LOWER_BOUND)

fun WindowSizeClass.isFocusWidthExpandedOrLarger(): Boolean =
    isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_EXPANDED_LOWER_BOUND)

package com.example.wear.ui

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.dp

/**
 * List geometry helpers for the Wear screens.
 *
 * On a round display the top and bottom of the screen are narrow. `ScreenScaffold` supplies
 * container padding for that, but it does not guarantee the first item clears the bezel —
 * screens where a card sat flush against the top of the display had their top corners clipped by
 * the circular edge.
 */
object WatchListDefaults {

    private val edgeExtraTop = 24.dp
    private val edgeExtraBottom = 12.dp

    /**
     * Extends the `contentPadding` that `ScreenScaffold` provides with extra top/bottom space,
     * so the first and last items clear the round bezel. Apply directly to
     * `TransformingLazyColumn(contentPadding = ...)`.
     */
    @Composable
    fun edgeAwareContentPadding(base: PaddingValues): PaddingValues {
        val layoutDirection = LocalLayoutDirection.current
        return PaddingValues(
            start = base.calculateStartPadding(layoutDirection),
            end = base.calculateEndPadding(layoutDirection),
            top = base.calculateTopPadding() + edgeExtraTop,
            bottom = base.calculateBottomPadding() + edgeExtraBottom
        )
    }
}

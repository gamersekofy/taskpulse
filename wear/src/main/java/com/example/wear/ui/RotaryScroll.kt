package com.example.wear.ui

import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.rememberOverscrollEffect
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.wear.compose.foundation.lazy.TransformingLazyColumnState
import androidx.wear.compose.foundation.requestFocusOnHierarchyActive
import androidx.wear.compose.foundation.rotary.RotaryScrollableDefaults
import androidx.wear.compose.foundation.rotary.rotaryScrollable

/**
 * Wires the rotating crown / bezel to a vertical list.
 *
 * `ScreenScaffold` only routes rotary input when it itself holds focus for a recognised list;
 * in practice our pages wrap a `TransformingLazyColumn` inside a pager, and the pager claims the
 * crown for horizontal swiping. The result was that the crown did nothing on any scrolling screen.
 *
 * Attaching this modifier makes the column itself the rotary target, so the crown scrolls the
 * list. The companion `HorizontalPager` keeps its own `rotaryScrollableBehavior` for page
 * swiping; because the column takes focus while a page is shown, crown input scrolls content
 * first and the pager still receives fling gestures from touch.
 */
@Composable
fun Modifier.rotaryScrollableList(
    state: TransformingLazyColumnState,
    focusRequester: FocusRequester
): Modifier = this
    .requestFocusOnHierarchyActive()
    .rotaryScrollable(
        behavior = RotaryScrollableDefaults.behavior(state as ScrollableState),
        focusRequester = focusRequester,
        overscrollEffect = rememberOverscrollEffect()
    )

/** Remembers a [FocusRequester] for use with [rotaryScrollableList]. */
@Composable
fun rememberRotaryFocusRequester(): FocusRequester = remember { FocusRequester() }

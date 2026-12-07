package com.example.wear.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.wear.compose.foundation.pager.PagerState
import kotlin.math.abs

/**
 * Defers building a pager page until it is the current page or immediately adjacent.
 *
 * `HorizontalPager` composes neighbouring pages, so every page's `TransformingLazyColumn` was
 * built during cold start.
 *
 * Implementation note: `PagerState.currentPage` is a snapshot-backed value that changes
 * continuously while the pager is dragged. Reading it directly in composition would recompose
 * every LazyPagerPage on every scroll frame, so it is observed with `snapshotFlow` and only
 * persisted once — after which the page is permanently composed and never re-evaluated.
 */
@Composable
fun LazyPagerPage(
    page: Int,
    pagerState: PagerState,
    content: @Composable () -> Unit
) {
    // Latch: once a page comes within one page of the viewport it stays composed, so paging
    // back and forth never rebuilds it.
    var hasBeenReachable by remember(page) {
        mutableStateOf(abs(pagerState.currentPage - page) <= 1)
    }

    LaunchedEffect(pagerState, page) {
        if (hasBeenReachable) return@LaunchedEffect
        snapshotFlow { abs(pagerState.currentPage - page) <= 1 }
            .collect { nearby -> if (nearby) hasBeenReachable = true }
    }

    if (hasBeenReachable) {
        content()
    } else {
        // Placeholder keeps the pager's measured size stable without building the list.
        Box(Modifier.fillMaxSize())
    }
}

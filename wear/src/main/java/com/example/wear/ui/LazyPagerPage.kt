package com.example.wear.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.wear.compose.foundation.pager.PagerState
import kotlin.math.abs

/**
 * Defers building a pager page until it is the current page or immediately adjacent.
 *
 * `HorizontalPager` composes neighbouring pages, so every page's `TransformingLazyColumn` was
 * built during cold start. On a watch that was ~1.5s of Compose time and ~1s of measuring for
 * content the user had not asked for yet.
 *
 * A page renders its real content once it has come within one page of the viewport, and keeps
 * rendering thereafter so paging back is instant.
 */
@Composable
fun LazyPagerPage(
    page: Int,
    pagerState: PagerState,
    content: @Composable () -> Unit
) {
    var hasBeenReachable by remember(page) { mutableStateOf(false) }

    val distance = abs(pagerState.currentPage - page)
    LaunchedEffect(distance) {
        if (distance <= 1) hasBeenReachable = true
    }

    if (hasBeenReachable || distance <= 1) {
        content()
    } else {
        // Placeholder keeps the pager's measured size stable without building the list.
        Box(Modifier.fillMaxSize())
    }
}

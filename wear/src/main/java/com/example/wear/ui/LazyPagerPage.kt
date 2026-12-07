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
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Defers building an off-screen pager page so Frame 1 only composes and lays out the visible
 * page (`pagerState.currentPage == page`).
 *
 * Neighboring pages pre-warm immediately when the user begins dragging toward them, or after a
 * brief idle settle delay once the initial screen has finished cold-start rendering.
 */
@Composable
fun LazyPagerPage(
    page: Int,
    pagerState: PagerState,
    content: @Composable () -> Unit
) {
    var hasBeenReachable by remember(page) {
        mutableStateOf(pagerState.currentPage == page)
    }

    LaunchedEffect(pagerState, page, hasBeenReachable) {
        if (hasBeenReachable) return@LaunchedEffect
        val prewarmJob = if (abs(pagerState.currentPage - page) <= 1) {
            launch {
                delay(600L)
                hasBeenReachable = true
            }
        } else {
            null
        }
        snapshotFlow {
            pagerState.currentPage == page ||
                (abs(pagerState.currentPage - page) <= 1 &&
                    (pagerState.isScrollInProgress || pagerState.currentPageOffsetFraction != 0f))
        }.first { it }
        prewarmJob?.cancel()
        hasBeenReachable = true
    }

    if (hasBeenReachable) {
        content()
    } else {
        // Placeholder keeps the pager's measured size stable without building the list.
        Box(Modifier.fillMaxSize())
    }
}

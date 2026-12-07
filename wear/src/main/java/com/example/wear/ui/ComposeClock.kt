package com.example.wear.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.produceState
import kotlinx.coroutines.delay

/**
 * A ticking "now" that is read only where the current time is genuinely needed.
 *
 * The Wear UI previously threaded a `nowMillis: Long` parameter from `WatchAppRoot` down
 * through every page and every card. Because a raw `Long` is a changed parameter, a 1 Hz
 * timer invalidated the entire composable tree once per second — each tick recomposing the
 * whole pager, every list, and every card (each of which also rebuilt a Pomodoro snapshot).
 *
 * These helpers invert that: callers pass stable values (the item, its config) and only the
 * smallest possible leaf reads the ticking clock. Everything above the read site is skipped.
 */
val LocalComposeClock = compositionLocalOf<State<Long>?> { null }

/**
 * Emits the current wall-clock time roughly once per [periodMillis].
 *
 * Kept internal to leaf composables (countdown text, deadline chips). Prefer [rememberNow]
 * over reading [System.currentTimeMillis] directly so the ticking is lifecycle-scoped and
 * pauses when the composition leaves the tree.
 */
@Composable
fun rememberNow(periodMillis: Long = 1_000L): State<Long> {
    // In ambient mode the host supplies minute-granularity updates instead of a 1 Hz tick.
    val ambientClock = LocalComposeClock.current
    if (ambientClock != null) return ambientClock
    return produceState(initialValue = System.currentTimeMillis(), periodMillis) {
        while (true) {
            kotlinx.coroutines.delay(periodMillis)
            value = System.currentTimeMillis()
        }
    }
}

package com.example.wear.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn

/**
 * Shared wall-clock tickers & UI locals read only by leaf composables that genuinely need them.
 */
val LocalComposeClock = compositionLocalOf<State<Long>?> { null }
val LocalIs24HourFormat = compositionLocalOf<Boolean?> { null }

private object SharedTickerRegistry {
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val lock = Any()
    private val flows = HashMap<Long, StateFlow<Long>>()

    fun flowFor(periodMillis: Long): StateFlow<Long> {
        val safePeriod = periodMillis.coerceAtLeast(100L)
        synchronized(lock) {
            return flows.getOrPut(safePeriod) {
                flow {
                    emit(System.currentTimeMillis())
                    while (true) {
                        delay(safePeriod)
                        emit(System.currentTimeMillis())
                    }
                }.stateIn(
                    scope = appScope,
                    started = SharingStarted.WhileSubscribed(stopTimeoutMillis = 0L),
                    initialValue = System.currentTimeMillis()
                )
            }
        }
    }
}

/**
 * Collects a shared wall-clock ticker roughly once per [periodMillis], lifecycle-scoped to
 * `STARTED` so ticking pauses automatically when backgrounded or off-screen.
 */
@Composable
fun rememberNow(periodMillis: Long = 1_000L): State<Long> {
    val ambientClock = LocalComposeClock.current
    if (ambientClock != null) return ambientClock
    val tickerFlow = remember(periodMillis) { SharedTickerRegistry.flowFor(periodMillis) }
    return tickerFlow.collectAsStateWithLifecycle()
}

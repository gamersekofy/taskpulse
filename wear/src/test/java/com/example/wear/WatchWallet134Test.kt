package com.example.wear

import android.content.Context
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.test.core.app.ApplicationProvider
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.Text
import com.example.shared.SharedWorkItem
import com.example.wear.data.WatchPreferencesStore
import com.example.wear.data.WatchUserPreferences
import com.example.wear.ui.components.LocalWatchEdgeBlurEnabled
import com.example.wear.ui.components.WatchTopEdgeBlurHost
import com.example.wear.ui.components.WatchVisualEffectsConfig
import com.example.wear.ui.components.WatchWalletCardStyles
import com.example.wear.ui.components.applyWatchPullDelta
import com.example.wear.ui.components.computeWatchAdaptiveTiltDegrees
import com.example.wear.ui.components.computeWatchPullToRefreshZone
import com.example.wear.ui.components.isWatchEdgeBlurSupported
import com.example.wear.ui.components.shouldTriggerWatchRefresh
import com.example.wear.ui.components.watchWalletCardStyleFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Duration

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class WatchWallet134Test {

    @Test
    fun pullToRefreshZone_triggersAcrossUpperToMidpointAndClampsAtMidpoint() {
        val zone = computeWatchPullToRefreshZone(
            containerHeightPx = 400f,
            minTriggerPx = 76f,
            minSpanPx = 48f
        )
        assertEquals(80f, zone.triggerMinPx, 0.5f)
        assertEquals(208f, zone.maxPullPx, 0.5f)

        assertFalse(shouldTriggerWatchRefresh(0f, zone))
        assertFalse(shouldTriggerWatchRefresh(79f, zone))
        assertTrue(shouldTriggerWatchRefresh(80f, zone))
        assertTrue(shouldTriggerWatchRefresh(140f, zone))
        assertTrue(shouldTriggerWatchRefresh(208f, zone))
        assertTrue(shouldTriggerWatchRefresh(320f, zone))

        // Small screen respects minTriggerPx floor.
        val tinyZone = computeWatchPullToRefreshZone(
            containerHeightPx = 150f,
            minTriggerPx = 60f,
            minSpanPx = 30f
        )
        assertEquals(60f, tinyZone.triggerMinPx, 0.5f)
        assertEquals(90f, tinyZone.maxPullPx, 0.5f)

        // Pulling far past the midpoint clamps cleanly at maxPullPx, and pulling back stops at 0.
        var offset = 0f
        repeat(40) {
            offset = applyWatchPullDelta(offset, deltaPx = 25f, zone = zone)
        }
        assertEquals(zone.maxPullPx, offset, 0.01f)
        assertTrue(shouldTriggerWatchRefresh(offset, zone))

        val retracted = applyWatchPullDelta(offset, deltaPx = -500f, zone = zone)
        assertEquals(0f, retracted, 0.01f)
    }

    @Test
    fun watchUserPreferences_defaultsAndStoreRoundTrip() {
        val defaults = WatchUserPreferences()
        assertFalse(defaults.mediaPlayerDetailView)
        assertFalse(defaults.auroraBackdropEnabled)
        assertFalse(defaults.auroraColorCycleEnabled)
        assertTrue(defaults.confettiAndSparksEnabled)
        assertTrue(defaults.glowProgressRingsEnabled)
        assertTrue(defaults.shimmerLoadingEnabled)
        assertFalse(defaults.cardTilt3dEnabled)

        val effectDefaults = WatchVisualEffectsConfig()
        assertFalse(effectDefaults.auroraBackdrop)
        assertFalse(effectDefaults.auroraColorCycle)
        assertTrue(effectDefaults.confettiAndSparks)
        assertTrue(effectDefaults.glowProgressRings)
        assertTrue(effectDefaults.shimmerLoading)
        assertFalse(effectDefaults.cardTilt3d)

        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = WatchPreferencesStore(context)
        store.setMediaPlayerDetailView(true)
        store.setAuroraBackdropEnabled(true)
        store.setAuroraColorCycleEnabled(true)
        store.setConfettiAndSparksEnabled(false)
        store.setGlowProgressRingsEnabled(false)
        store.setShimmerLoadingEnabled(false)
        store.setCardTilt3dEnabled(true)

        val reloaded = WatchPreferencesStore(context).preferences.value
        assertTrue(reloaded.mediaPlayerDetailView)
        assertTrue(reloaded.auroraBackdropEnabled)
        assertTrue(reloaded.auroraColorCycleEnabled)
        assertFalse(reloaded.confettiAndSparksEnabled)
        assertFalse(reloaded.glowProgressRingsEnabled)
        assertFalse(reloaded.shimmerLoadingEnabled)
        assertTrue(reloaded.cardTilt3dEnabled)

        val watchTilt = computeWatchAdaptiveTiltDegrees(widthDp = 180f)
        assertTrue("Expected noticeable watch tilt > 10°, got $watchTilt", watchTilt > 10f)
    }

    @Test
    fun watchWalletCardStyleFor_matchesCandidateIndexAndCycles() {
        val items = (0..4).map { i -> SharedWorkItem(id = "item_$i", title = "Task $i") }
        assertEquals(WatchWalletCardStyles[0], watchWalletCardStyleFor(items, items[0]))
        assertEquals(WatchWalletCardStyles[1], watchWalletCardStyleFor(items, items[1]))
        assertEquals(WatchWalletCardStyles[3], watchWalletCardStyleFor(items, items[3]))
        assertEquals(WatchWalletCardStyles[0], watchWalletCardStyleFor(items, items[4]))
    }

    @Test
    fun watchTopEdgeBlurHost_preservesChildRememberStateWhenTogglingTopBlur() {
        assertTrue(isWatchEdgeBlurSupported())
        var showTopBlur by mutableStateOf(true)
        var rememberedInitCount = 0
        val tokens = mutableListOf<Any>()

        val controller = Robolectric.buildActivity(ComponentActivity::class.java).setup()
        try {
            val activity = controller.get()
            activity.setContent {
                MaterialTheme {
                    CompositionLocalProvider(LocalWatchEdgeBlurEnabled provides true) {
                        WatchTopEdgeBlurHost(showTopBlur = showTopBlur) {
                            val token = remember {
                                rememberedInitCount++
                                Any()
                            }
                            if (tokens.lastOrNull() !== token) {
                                tokens.add(token)
                            }
                            Text("Stepper editor ${showTopBlur}")
                        }
                    }
                }
            }
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(32))
            assertEquals(1, rememberedInitCount)
            val firstToken = tokens.single()

            showTopBlur = false
            Snapshot.sendApplyNotifications()
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(32))

            showTopBlur = true
            Snapshot.sendApplyNotifications()
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(32))

            assertEquals("Toggling showTopBlur must not recreate child slot", 1, rememberedInitCount)
            assertSame(firstToken, tokens.single())
        } finally {
            controller.destroy()
        }
    }
}

package com.example.wear

import android.content.Context
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.test.core.app.ApplicationProvider
import com.example.wear.data.WatchPreferencesStore
import com.example.wear.data.WatchSpotlightBeamStyle
import com.example.wear.ui.components.watchSpotlightBeamUniformsFor
import com.example.wear.ui.theme.WatchHaptics
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class WatchUpdate1401Test {

    @Test
    fun watchPreferencesStore_defaultsSpotlightBeamStyleToBlindingAndPersistsSoft() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = WatchPreferencesStore(context)

        assertEquals(WatchSpotlightBeamStyle.BLINDING, store.preferences.value.spotlightBeamStyle)

        store.setSpotlightBeamStyle(WatchSpotlightBeamStyle.SOFT)
        assertEquals(WatchSpotlightBeamStyle.SOFT, store.preferences.value.spotlightBeamStyle)

        val reloaded = WatchPreferencesStore(context)
        assertEquals(WatchSpotlightBeamStyle.SOFT, reloaded.preferences.value.spotlightBeamStyle)
    }

    @Test
    fun watchSpotlightBeamUniformsFor_matchesBlindingAndSoftStyles() {
        val blinding = watchSpotlightBeamUniformsFor(WatchSpotlightBeamStyle.BLINDING)
        val soft = watchSpotlightBeamUniformsFor(WatchSpotlightBeamStyle.SOFT)

        assertEquals(0.0f, blinding.styleMix, 0.0001f)
        assertEquals(1.0f, soft.styleMix, 0.0001f)
        assertTrue(blinding.beamIntensity > soft.beamIntensity)
        assertTrue(soft.beamWidth > blinding.beamWidth)
        assertTrue(blinding.scrimStrength > soft.scrimStrength)
    }

    @Test
    fun watchHaptics_allEnvelopeMethodsExecuteSafelyWithoutCrashing() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val noopFeedback = object : HapticFeedback {
            override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) = Unit
        }
        val haptics = WatchHaptics(feedback = noopFeedback, context = context)

        haptics.spotlightSwell()
        haptics.spotlightReveal()
        haptics.focusStart()
        haptics.focusPause()
        haptics.celebration()
        haptics.deleteSparks()
    }
}

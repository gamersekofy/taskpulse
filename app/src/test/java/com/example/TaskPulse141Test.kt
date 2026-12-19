package com.example

import android.content.Intent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToNode
import androidx.datastore.preferences.core.emptyPreferences
import com.example.nfc.NfcHardwareStatus
import com.example.settings.AppPreferencesStore
import com.example.settings.SpotlightBeamStyle
import com.example.settings.UserPreferences
import com.example.shared.SharedTaskDeletionEffect
import com.example.ui.components.HdrDisplayCapability
import com.example.ui.components.computeNfcRippleDurationMs
import com.example.ui.components.computeSpotlightGeometry
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.TaskPulseTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class TaskPulse141Test {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun shouldIgnoreLaunchIntent_guardsRecreatedAndHistoryReplay() {
        val freshIntent = Intent(Intent.ACTION_VIEW)
        assertTrue(shouldIgnoreLaunchIntent(null, isActivityRecreated = false))
        assertTrue(shouldIgnoreLaunchIntent(freshIntent, isActivityRecreated = true))
        assertFalse(shouldIgnoreLaunchIntent(freshIntent, isActivityRecreated = false))

        val historyIntent = Intent(Intent.ACTION_VIEW).apply {
            addFlags(Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY)
        }
        assertTrue(shouldIgnoreLaunchIntent(historyIntent, isActivityRecreated = false))
    }

    @Test
    fun computeNfcRippleDurationMs_scalesTopEdgeSlowerToMatchCoilWaveSpeed() {
        val width = 1080f
        val height = 2400f
        val coilDuration = computeNfcRippleDurationMs(
            originUv = Offset(0.5f, 0.45f),
            widthPx = width,
            heightPx = height,
            reducedMotion = false
        )
        val topEdgeDuration = computeNfcRippleDurationMs(
            originUv = Offset(0.5f, 0.0f),
            widthPx = width,
            heightPx = height,
            reducedMotion = false
        )
        val reducedDuration = computeNfcRippleDurationMs(
            originUv = Offset(0.5f, 0.0f),
            widthPx = width,
            heightPx = height,
            reducedMotion = true
        )

        assertTrue(
            "Top edge ripple ($topEdgeDuration ms) should run longer than coil ripple ($coilDuration ms) to match wave speed",
            topEdgeDuration > coilDuration
        )
        assertTrue("Expected top edge duration >= 2700ms, got $topEdgeDuration", topEdgeDuration >= 2700)
        assertTrue("Reduced motion ripple should stay quick ($reducedDuration ms)", reducedDuration <= 500)
    }

    @Test
    fun computeSpotlightGeometry_anchorsPortraitSoftCornerToTopEdge() {
        val portraitSoft = computeSpotlightGeometry(1080f, 2400f, SpotlightBeamStyle.SOFT)
        assertEquals(0.0f, portraitSoft.originUvX, 0.0001f)
        assertEquals(0.0f, portraitSoft.originUvY, 0.0001f)
    }

    @Test
    fun appPreferencesStore_defaultsAllPhase2EffectsOffAndSparks() {
        val mapped = AppPreferencesStore.mapPreferences(emptyPreferences())
        assertFalse(mapped.liquidGlassEdgesEnabled)
        assertFalse(mapped.iridescentFoilEnabled)
        assertFalse(mapped.breathingFocusOrbEnabled)
        assertFalse(mapped.windowBackdropBlurEnabled)
        assertEquals(SharedTaskDeletionEffect.SPARKS, mapped.taskDeletionEffect)
    }

    @Test
    @Config(sdk = [35], qualifiers = "w900dp-h1000dp-land")
    fun settingsScreen_displaysAdvancedShadersAndGlassSectionWithPreviews() {
        composeRule.setContent {
            TaskPulseTheme {
                SettingsScreen(
                    userDisplayName = "Test",
                    userEmail = "test@example.com",
                    preferences = UserPreferences(),
                    hasNotificationPermission = true,
                    canPostPromotedLiveUpdates = true,
                    nfcStatusOverride = NfcHardwareStatus.Unsupported,
                    hdrCapabilityOverride = HdrDisplayCapability(isSupported = true, reportedHdrSdrRatio = 3f),
                    onClose = {},
                    onSetDefaultWorkMinutes = {},
                    onSetDefaultBreakMinutes = {},
                    onSetDefaultWorkPeriods = {},
                    onResetFocusDefaults = {},
                    onSetHapticsEnabled = {},
                    onSetSmartCaptureAiEnabled = {},
                    onSetLiveUpdateAlertsEnabled = {},
                    onRequestNotificationPermission = {},
                    onOpenLiveUpdateSettings = {},
                    onSignOut = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("settings_detail_list").performScrollToNode(
            hasTestTag("settings_advanced_shaders_section") or
                hasAnyDescendant(hasTestTag("settings_advanced_shaders_section"))
        )
        composeRule.onNodeWithText("Advanced Shaders & Glass").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_liquid_glass_switch").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_iridescent_foil_switch").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_breathing_orb_switch").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_window_blur_switch").assertIsDisplayed()
        composeRule.onNodeWithTag("deletion_effect_option_sparks").assertIsDisplayed()
        composeRule.onNodeWithTag("deletion_effect_option_ember_dissolve").assertIsDisplayed()
    }
}

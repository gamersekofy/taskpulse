package com.example

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.preferencesOf
import com.example.data.PomodoroPhase
import com.example.data.PomodoroSnapshot
import com.example.data.Project
import com.example.data.WorkItem
import com.example.data.WorkStatus
import com.example.settings.AppPreferencesStore
import com.example.settings.UserPreferences
import com.example.ui.DashboardData
import com.example.ui.components.sparkBlackbodyColor
import com.example.ui.components.stepConfettiParticle
import com.example.ui.screens.SettingsScreen
import com.example.ui.sheets.QuickCaptureFlyoutSheet
import com.example.ui.sheets.WorkItemMediaPlayerCard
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
class TaskPulse134UiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun userPreferences_defaultsAndFreshQuickAddMapping() {
        val defaults = UserPreferences()
        assertTrue(defaults.useQuickCaptureFab)
        assertTrue(defaults.auroraBackdropEnabled)
        assertTrue(defaults.confettiAndSparksEnabled)
        assertTrue(defaults.glowProgressRingsEnabled)
        assertTrue(defaults.shimmerLoadingEnabled)
        assertTrue(defaults.cardTilt3dEnabled)

        // Legacy `use_quick_capture_fab = false` is ignored so upgrading users get Quick Add by default.
        val legacyMapped = AppPreferencesStore.mapPreferences(
            preferencesOf(booleanPreferencesKey("use_quick_capture_fab") to false)
        )
        assertTrue(legacyMapped.useQuickCaptureFab)
        assertTrue(AppPreferencesStore.mapPreferences(emptyPreferences()).useQuickCaptureFab)

        val optedIntoFullEditor = AppPreferencesStore.mapPreferences(
            preferencesOf(booleanPreferencesKey("use_full_editor_fab") to true)
        )
        assertFalse(optedIntoFullEditor.useQuickCaptureFab)

        val disabledEffects = AppPreferencesStore.mapPreferences(
            preferencesOf(
                booleanPreferencesKey("aurora_backdrop_enabled") to false,
                booleanPreferencesKey("confetti_and_sparks_enabled") to false,
                booleanPreferencesKey("glow_progress_rings_enabled") to false,
                booleanPreferencesKey("shimmer_loading_enabled") to false,
                booleanPreferencesKey("card_tilt_3d_enabled") to false
            )
        )
        assertFalse(disabledEffects.auroraBackdropEnabled)
        assertFalse(disabledEffects.confettiAndSparksEnabled)
        assertFalse(disabledEffects.glowProgressRingsEnabled)
        assertFalse(disabledEffects.shimmerLoadingEnabled)
        assertFalse(disabledEffects.cardTilt3dEnabled)
    }

    @Test
    fun particleHelpers_confettiPhysicsAndSparkCoolingCurve() {
        val early = stepConfettiParticle(
            x = 0.5f,
            y = 0.2f,
            vx = 0.4f,
            vy = 0.0f,
            tilt = 0.1f,
            tiltSpeed = 4.0f,
            spin = 0.2f,
            spinSpeed = -3.0f,
            drag = 2.0f,
            gravity = 1.2f,
            flutterPhase = 0f,
            flutterAmplitude = 0f,
            ageSec = 0.2f,
            lifetimeSec = 2.0f,
            dtSec = 0.1f
        )
        assertTrue("Expected drag to slow horizontal velocity", early.vx < 0.4f)
        assertTrue("Expected gravity to pull particle downward", early.vy > 0f && early.y > 0.2f)
        assertTrue("Expected tilt to advance", early.tilt > 0.1f)
        assertTrue("Expected spin to advance", early.spin < 0.2f)
        assertEquals(1f, early.alpha, 0.001f)

        val late = stepConfettiParticle(
            x = early.x,
            y = early.y,
            vx = early.vx,
            vy = early.vy,
            tilt = early.tilt,
            tiltSpeed = 4.0f,
            spin = early.spin,
            spinSpeed = -3.0f,
            drag = 2.0f,
            gravity = 1.2f,
            flutterPhase = 0f,
            flutterAmplitude = 0f,
            ageSec = 1.86f,
            lifetimeSec = 2.0f,
            dtSec = 0.05f
        )
        assertTrue("Expected confetti alpha to fade near end of life", late.alpha in 0.01f..0.4f)

        val startSpark = sparkBlackbodyColor(0f)
        val midSpark = sparkBlackbodyColor(0.54f)
        val endSpark = sparkBlackbodyColor(1f)
        assertEquals(1f, startSpark.alpha, 0.001f)
        assertTrue("White-hot spark should have high RGB luminance", startSpark.red > 0.95f && startSpark.blue > 0.90f)
        assertTrue("Mid-life spark should shift warm amber", midSpark.red > midSpark.green && midSpark.green > midSpark.blue)
        assertEquals(0f, endSpark.alpha, 0.001f)
    }

    @Test
    @Config(sdk = [35], qualifiers = "w411dp-h891dp-port")
    fun workItemMediaPlayerCard_showsFullProjectFull100CharTitleAndPlayPill() {
        val fullTitle = "Finalize comprehensive distributed systems architecture review document with benchmark appendices v1"
        assertEquals(100, fullTitle.length)
        val project = Project(id = "p_exams", name = "Final Exams FA26")
        val item = WorkItem(
            id = "w_mp",
            projectId = project.id,
            title = fullTitle,
            status = WorkStatus.PAUSED.name,
            pomodoroWorkMinutes = 30L,
            pomodoroWorkPeriods = 2L,
            pomodoroBreakMinutes = 5L,
            pomodoroBreakCount = 1L
        )
        val snap = PomodoroSnapshot(
            currentPhase = PomodoroPhase.WORK,
            currentPeriodIndex = 1L,
            totalWorkPeriods = 2L,
            totalBreakCount = 1L,
            phaseDurationSeconds = 1800L,
            phaseElapsedSeconds = 900L,
            phaseRemainingSeconds = 900L,
            overtimeSeconds = 0L,
            phaseFraction = 0.5f,
            overallFraction = 0.25f,
            slots = emptyList(),
            activeSlotIndex = 0,
            nextSlot = null,
            previousSlot = null
        )
        var isRunning by mutableStateOf(false)

        composeRule.setContent {
            TaskPulseTheme {
                WorkItemMediaPlayerCard(
                    item = item,
                    project = project,
                    walletCandidates = listOf(item),
                    nowMillis = 1_800_000_000_000L,
                    snap = snap,
                    isDone = false,
                    isRunning = isRunning,
                    readOnly = false,
                    onStartOrPause = { isRunning = !isRunning },
                    onRewindPhase = {},
                    onAdvancePhase = {},
                    onOpenProject = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("detail_project_badge", useUnmergedTree = true)
            .assertIsDisplayed()
        composeRule.onNodeWithText("FINAL EXAMS FA26", substring = true, useUnmergedTree = true)
            .assertIsDisplayed()
        composeRule.onNodeWithTag("detail_media_player_title")
            .assertIsDisplayed()
            .assertTextContains(fullTitle)

        val playPill = composeRule.onNodeWithTag("detail_media_play_pause_button")
        val nextBtn = composeRule.onNodeWithTag("detail_media_next_button")
        val prevBtn = composeRule.onNodeWithTag("detail_previous_period_button")
        playPill.assertIsDisplayed()
        prevBtn.assertIsDisplayed()
        nextBtn.assertIsDisplayed()
        val playBounds = playPill.getUnclippedBoundsInRoot()
        val nextBounds = nextBtn.getUnclippedBoundsInRoot()
        assertTrue(
            "Expected wide Play pill (${playBounds.right - playBounds.left}) wider than Next button (${nextBounds.right - nextBounds.left})",
            (playBounds.right - playBounds.left) > (nextBounds.right - nextBounds.left)
        )
        composeRule.onNodeWithText("Resume", useUnmergedTree = true).assertIsDisplayed()
        playPill.performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Pause", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    @Config(sdk = [35], qualifiers = "w360dp-h780dp-port")
    fun workItemMediaPlayerCard_showsFocusLabelWhenIdleTodo() {
        val item = WorkItem(
            id = "w_idle",
            projectId = "p1",
            title = "Draft release notes",
            status = WorkStatus.TODO.name,
            pomodoroWorkMinutes = 25L,
            pomodoroWorkPeriods = 2L
        )
        val snap = PomodoroSnapshot(
            currentPhase = PomodoroPhase.WORK,
            currentPeriodIndex = 1L,
            totalWorkPeriods = 2L,
            totalBreakCount = 1L,
            phaseDurationSeconds = 1500L,
            phaseElapsedSeconds = 0L,
            phaseRemainingSeconds = 1500L,
            overtimeSeconds = 0L,
            phaseFraction = 0f,
            overallFraction = 0f,
            slots = emptyList(),
            activeSlotIndex = 0,
            nextSlot = null,
            previousSlot = null
        )
        composeRule.setContent {
            TaskPulseTheme {
                WorkItemMediaPlayerCard(
                    item = item,
                    project = null,
                    walletCandidates = listOf(item),
                    nowMillis = 1_800_000_000_000L,
                    snap = snap,
                    isDone = false,
                    isRunning = false,
                    readOnly = false,
                    onStartOrPause = {},
                    onRewindPhase = null,
                    onAdvancePhase = {},
                    onOpenProject = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Focus", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    @Config(sdk = [35], qualifiers = "w360dp-h780dp-port")
    fun quickCaptureFlyoutSheet_chipRowScrollsHorizontally() {
        val data = DashboardData(
            projects = listOf(Project(id = "p1", name = "Work")),
            workItems = emptyList(),
            projectsWithStats = emptyList(),
            activeRunningItem = null,
            pausedItem = null
        )
        composeRule.setContent {
            TaskPulseTheme {
                QuickCaptureFlyoutSheet(
                    data = data,
                    nowMillis = 1_800_000_000_000L,
                    smartCaptureAiEnabled = false,
                    defaultWorkMinutes = 25,
                    defaultBreakMinutes = 5,
                    defaultWorkPeriods = 2,
                    onDismiss = {},
                    onQuickCreate = { _, _ -> },
                    onRefine = {}
                )
            }
        }
        composeRule.waitForIdle()

        val repeatBefore = composeRule.onNodeWithTag("quick_capture_repeat_chip", useUnmergedTree = true)
            .getUnclippedBoundsInRoot().left
        composeRule.onNodeWithTag("quick_capture_chips_row").performTouchInput {
            swipeLeft()
        }
        composeRule.waitForIdle()
        val repeatAfter = composeRule.onNodeWithTag("quick_capture_repeat_chip", useUnmergedTree = true)
            .getUnclippedBoundsInRoot().left
        assertTrue(
            "Expected chip row swipeLeft to move Repeat chip left (before=$repeatBefore, after=$repeatAfter)",
            repeatAfter < repeatBefore
        )
    }

    @Test
    @Config(sdk = [35], qualifiers = "w900dp-h800dp-land")
    fun settingsScreen_visualEffectTogglesAndInvertedQuickAddToggle() {
        var prefs by mutableStateOf(UserPreferences())

        composeRule.setContent {
            TaskPulseTheme {
                SettingsScreen(
                    userDisplayName = "Test",
                    userEmail = "test@example.com",
                    userPhotoUrl = null,
                    preferences = prefs,
                    hasNotificationPermission = true,
                    canPostPromotedLiveUpdates = true,
                    onClose = {},
                    onSetDefaultWorkMinutes = {},
                    onSetDefaultBreakMinutes = {},
                    onSetDefaultWorkPeriods = {},
                    onResetFocusDefaults = {},
                    onSetHapticsEnabled = {},
                    onSetSmartCaptureAiEnabled = {},
                    onSetLiveUpdateAlertsEnabled = {},
                    onSetAuroraBackdropEnabled = { prefs = prefs.copy(auroraBackdropEnabled = it) },
                    onSetConfettiAndSparksEnabled = { prefs = prefs.copy(confettiAndSparksEnabled = it) },
                    onSetGlowProgressRingsEnabled = { prefs = prefs.copy(glowProgressRingsEnabled = it) },
                    onSetShimmerLoadingEnabled = { prefs = prefs.copy(shimmerLoadingEnabled = it) },
                    onSetCardTilt3dEnabled = { prefs = prefs.copy(cardTilt3dEnabled = it) },
                    onSetUseQuickCaptureFab = { prefs = prefs.copy(useQuickCaptureFab = it) },
                    onRequestNotificationPermission = {},
                    onOpenLiveUpdateSettings = {},
                    onSignOut = {}
                )
            }
        }
        composeRule.waitForIdle()

        val effectTags = listOf(
            "settings_aurora_backdrop_switch",
            "settings_confetti_sparks_switch",
            "settings_glow_rings_switch",
            "settings_shimmer_loading_switch",
            "settings_card_tilt_switch"
        )
        val detailList = composeRule.onNodeWithTag("settings_detail_list")
        effectTags.forEach { tag ->
            detailList.performScrollToNode(hasTestTag(tag) or hasAnyDescendant(hasTestTag(tag)))
            composeRule.onNodeWithTag(tag).assertIsDisplayed().assertIsOn().performClick()
        }
        composeRule.waitForIdle()
        assertFalse(prefs.auroraBackdropEnabled)
        assertFalse(prefs.confettiAndSparksEnabled)
        assertFalse(prefs.glowProgressRingsEnabled)
        assertFalse(prefs.shimmerLoadingEnabled)
        assertFalse(prefs.cardTilt3dEnabled)

        composeRule.onNodeWithTag("settings_category_smart_capture").performClick()
        composeRule.waitForIdle()
        detailList.performScrollToNode(hasText("Use full task form") or hasAnyDescendant(hasText("Use full task form")))
        composeRule.onNodeWithText("Use full task form").assertIsDisplayed()
        assertTrue(prefs.useQuickCaptureFab)
        detailList.performScrollToNode(
            hasTestTag("settings_quick_capture_fab_switch") or
                hasAnyDescendant(hasTestTag("settings_quick_capture_fab_switch"))
        )
        composeRule.onNodeWithTag("settings_quick_capture_fab_switch").assertIsOff().performClick()
        composeRule.waitForIdle()
        assertFalse(prefs.useQuickCaptureFab)
        composeRule.onNodeWithTag("settings_quick_capture_fab_switch").assertIsOn()
    }
}

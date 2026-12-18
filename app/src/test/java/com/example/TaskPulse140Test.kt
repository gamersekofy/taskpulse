package com.example

import android.net.Uri
import android.view.Surface
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.datastore.preferences.core.emptyPreferences
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.unit.dp
import com.example.data.NfcTagActionType
import com.example.data.Project
import com.example.data.ProjectWithStats
import com.example.data.WorkItem
import com.example.data.WorkStatus
import com.example.liveupdates.shouldActivateFocusDnd
import com.example.nfc.NfcHardwareStatus
import com.example.nfc.NfcPayload
import com.example.nfc.NfcUriCodec
import com.example.nfc.TOP_EDGE_ORIGIN
import com.example.nfc.mapAntennaMmToNormalizedUv
import com.example.nfc.resolveNfcRippleOrigin
import com.example.settings.AppPreferencesStore
import com.example.settings.NfcRippleOrigin
import com.example.settings.SpotlightBeamStyle
import com.example.settings.UserPreferences
import com.example.system.buildDynamicShortcutSpecs
import com.example.ui.DashboardData
import com.example.ui.components.ExpressiveHaptics
import com.example.ui.components.HdrDisplayCapability
import com.example.ui.components.HdrWindowController
import com.example.ui.components.NFC_REFRACTION_MAX_DISPLACEMENT_RATIO
import com.example.ui.components.NFC_RIPPLE_DURATION_MS
import com.example.ui.components.computeSpotlightEntryPulse
import com.example.ui.components.computeSpotlightGeometry
import com.example.ui.components.spotlightBeamUniformsFor
import com.example.ui.screens.ProjectsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.sheets.shouldStartMouseChipDrag
import com.example.ui.theme.TaskPulseTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class TaskPulse140Test {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun hdrWindowController_refCountsSelectsMaxHeadroomAndRestoresOnRelease() {
        val calls = mutableListOf<Pair<Boolean, Float>>()
        val controller = HdrWindowController(
            capabilityProvider = { HdrDisplayCapability(isSupported = true, reportedHdrSdrRatio = 4.0f) },
            isEnabledProvider = { true },
            isReducedMotionProvider = { false },
            isPowerSaveProvider = { false },
            applyMode = { active, headroom -> calls.add(active to headroom) }
        )

        controller.acquire("sparks", 1.8f)
        assertTrue(controller.isHdrActive)
        assertEquals(1.8f, controller.appliedHeadroom, 0.01f)
        assertEquals(1, controller.activeTokenCount)

        controller.acquire("spotlight", 3.4f)
        assertEquals(3.4f, controller.appliedHeadroom, 0.01f)
        assertEquals(2, controller.activeTokenCount)

        controller.release("spotlight")
        assertTrue(controller.isHdrActive)
        assertEquals(1.8f, controller.appliedHeadroom, 0.01f)
        assertEquals(1, controller.activeTokenCount)

        controller.release("sparks")
        assertFalse(controller.isHdrActive)
        assertEquals(1f, controller.appliedHeadroom, 0.01f)
        assertEquals(0, controller.activeTokenCount)
        assertEquals(false to 0f, calls.last())
    }

    @Test
    fun hdrWindowController_pausesResumesClearsAndRespectsGates() {
        var supported = true
        var ratio = 1.0f // Displays can report 1.0 until HDR is requested; should not prematurely clamp.
        var enabled = true
        var reducedMotion = false
        var powerSave = false
        val calls = mutableListOf<Pair<Boolean, Float>>()

        val controller = HdrWindowController(
            capabilityProvider = { HdrDisplayCapability(isSupported = supported, reportedHdrSdrRatio = ratio) },
            isEnabledProvider = { enabled },
            isReducedMotionProvider = { reducedMotion },
            isPowerSaveProvider = { powerSave },
            applyMode = { active, headroom -> calls.add(active to headroom) }
        )

        controller.acquire("spotlight", 3.6f)
        assertTrue(controller.isHdrActive)
        assertEquals(3.6f, controller.appliedHeadroom, 0.01f)

        // When ratio > 1.25f, clamp to reported display ratio.
        ratio = 2.2f
        controller.refresh()
        assertEquals(2.2f, controller.appliedHeadroom, 0.01f)

        // Lifecycle pause immediately restores SDR (false, 0f); resume restores HDR.
        controller.setLifecycleActive(false)
        assertFalse(controller.isHdrActive)
        assertEquals(false to 0f, calls.last())

        controller.setLifecycleActive(true)
        assertTrue(controller.isHdrActive)
        assertEquals(2.2f, controller.appliedHeadroom, 0.01f)

        // Gate checks: enabled, reducedMotion, powerSave, capability.
        enabled = false
        controller.refresh()
        assertFalse(controller.isHdrActive)
        enabled = true
        controller.refresh()
        assertTrue(controller.isHdrActive)

        reducedMotion = true
        controller.refresh()
        assertFalse(controller.isHdrActive)
        reducedMotion = false
        controller.refresh()
        assertTrue(controller.isHdrActive)

        powerSave = true
        controller.refresh()
        assertFalse(controller.isHdrActive)
        powerSave = false
        controller.refresh()
        assertTrue(controller.isHdrActive)

        supported = false
        controller.refresh()
        assertFalse(controller.isHdrActive)
        supported = true
        controller.refresh()
        assertTrue(controller.isHdrActive)

        // clearAll removes all tokens and resets to SDR.
        controller.acquire("nfc", 2.8f)
        controller.clearAll()
        assertEquals(0, controller.activeTokenCount)
        assertFalse(controller.isHdrActive)
        assertEquals(false to 0f, calls.last())
    }

    @Test
    fun spotlightBeamUniformsAndEntryPulse_matchBlindingVsSoftAndReducedMotion() {
        val blinding = spotlightBeamUniformsFor(SpotlightBeamStyle.BLINDING)
        val soft = spotlightBeamUniformsFor(SpotlightBeamStyle.SOFT)

        assertTrue(blinding.beamIntensity > soft.beamIntensity)
        assertTrue(blinding.beamWidth < soft.beamWidth)
        assertTrue(blinding.coreSharpness > soft.coreSharpness)
        assertTrue(blinding.peakHdrHeadroom > soft.peakHdrHeadroom)
        assertTrue(blinding.settledHdrHeadroom > soft.settledHdrHeadroom)

        val peak = computeSpotlightEntryPulse(0.22f, reducedMotion = false)
        val settled = computeSpotlightEntryPulse(1.40f, reducedMotion = false)
        assertEquals(1f, peak, 0.01f)
        assertTrue(settled in 0f..0.2f)
        assertEquals(0f, computeSpotlightEntryPulse(0f, reducedMotion = false), 0.0001f)
        assertEquals(0f, computeSpotlightEntryPulse(0.22f, reducedMotion = true), 0.0001f)
    }

    @Test
    fun shouldActivateFocusDnd_onlyTrueWhenAllConditionsMet() {
        val flags = listOf(false, true)
        for (running in flags) {
            for (workPhase in flags) {
                for (enabled in flags) {
                    for (hasAccess in flags) {
                        val expected = running && workPhase && enabled && hasAccess
                        assertEquals(
                            expected,
                            shouldActivateFocusDnd(running, workPhase, enabled, hasAccess)
                        )
                    }
                }
            }
        }
    }

    @Test
    fun mapAntennaMmToNormalizedUv_handlesRotationsInvalidDimensionsAndClamping() {
        assertNull(mapAntennaMmToNormalizedUv(10, 10, 0, 150, Surface.ROTATION_0))
        assertNull(mapAntennaMmToNormalizedUv(10, 10, 75, -1, Surface.ROTATION_0))

        // Upright portrait: x = 20/100 = 0.20, y = 1 - 120/200 = 0.40
        val r0 = mapAntennaMmToNormalizedUv(20, 120, 100, 200, Surface.ROTATION_0)
        val r90 = mapAntennaMmToNormalizedUv(20, 120, 100, 200, Surface.ROTATION_90)
        val r180 = mapAntennaMmToNormalizedUv(20, 120, 100, 200, Surface.ROTATION_180)
        val r270 = mapAntennaMmToNormalizedUv(20, 120, 100, 200, Surface.ROTATION_270)

        assertNotNull(r0)
        assertEquals(0.20f, r0!!.x, 0.001f)
        assertEquals(0.40f, r0.y, 0.001f)

        assertEquals(0.40f, r90!!.x, 0.001f)
        assertEquals(0.80f, r90.y, 0.001f)

        assertEquals(0.80f, r180!!.x, 0.001f)
        assertEquals(0.60f, r180.y, 0.001f)

        assertEquals(0.60f, r270!!.x, 0.001f)
        assertEquals(0.20f, r270.y, 0.001f)

        // Out-of-bounds values clamp safely within viewport margins.
        val clampedLow = mapAntennaMmToNormalizedUv(-50, 999, 100, 200, Surface.ROTATION_0)!!
        assertEquals(0.06f, clampedLow.x, 0.001f)
        assertEquals(0.04f, clampedLow.y, 0.001f)

        val clampedHigh = mapAntennaMmToNormalizedUv(999, -50, 100, 200, Surface.ROTATION_0)!!
        assertEquals(0.94f, clampedHigh.x, 0.001f)
        assertEquals(0.96f, clampedHigh.y, 0.001f)
    }

    @Test
    fun resolveNfcRippleOrigin_fallsBackToTopEdgeWhenCoilMissingOrTopEdgeSelected() {
        val withCoil = NfcHardwareStatus(
            hasHardware = true,
            isEnabled = true,
            antennaInfoSupported = true,
            rawCoilPortraitUv = Offset(0.5f, 0.3f)
        )
        val withoutCoil = NfcHardwareStatus(
            hasHardware = true,
            isEnabled = true,
            antennaInfoSupported = false,
            rawCoilPortraitUv = null
        )

        assertEquals(TOP_EDGE_ORIGIN, resolveNfcRippleOrigin(NfcRippleOrigin.TOP_EDGE, withCoil, Surface.ROTATION_0))
        assertEquals(TOP_EDGE_ORIGIN, resolveNfcRippleOrigin(NfcRippleOrigin.NFC_COIL, withoutCoil, Surface.ROTATION_0))

        val rotated = resolveNfcRippleOrigin(NfcRippleOrigin.NFC_COIL, withCoil, Surface.ROTATION_90)
        assertEquals(0.3f, rotated.x, 0.001f)
        assertEquals(0.5f, rotated.y, 0.001f)
    }

    @Test
    fun nfcUriCodec_roundTripsAllActionTypesAndRejectsMalformedUris() {
        for (action in NfcTagActionType.entries) {
            val payload = NfcPayload(
                action = action,
                targetId = if (action.requiresTarget) "target_123" else "",
                tagId = "nfc_abc99"
            )
            val encoded = NfcUriCodec.encode(payload)
            val decoded = NfcUriCodec.decode(encoded)
            assertEquals("Round-trip failed for $action", payload, decoded)
        }

        // Untargeted action drops spurious targetId on decode.
        val stripped = NfcUriCodec.decode(Uri.parse("taskpulse://nfc?action=TOGGLE_FOCUS&targetId=extra&tagId=t1"))
        assertEquals(NfcPayload(NfcTagActionType.TOGGLE_FOCUS, targetId = "", tagId = "t1"), stripped)

        assertNull(NfcUriCodec.decode(null))
        assertNull(NfcUriCodec.decode(Uri.parse("https://nfc?action=QUICK_ADD")))
        assertNull(NfcUriCodec.decode(Uri.parse("taskpulse://other?action=QUICK_ADD")))
        assertNull(NfcUriCodec.decode(Uri.parse("taskpulse://nfc?action=UNKNOWN")))
        assertNull(NfcUriCodec.decode(Uri.parse("taskpulse://nfc?action=FOCUS_AND_START")))
        assertNull(NfcUriCodec.decode(Uri.parse("taskpulse://nfc?action=OPEN_PROJECT&targetId=bad/id")))
    }

    @Test
    fun shouldStartMouseChipDrag_respectsTouchSlopBoundary() {
        assertFalse(shouldStartMouseChipDrag(0f, 8f))
        assertFalse(shouldStartMouseChipDrag(8f, 8f))
        assertFalse(shouldStartMouseChipDrag(-8f, 8f))
        assertTrue(shouldStartMouseChipDrag(8.1f, 8f))
        assertTrue(shouldStartMouseChipDrag(-8.1f, 8f))
        assertFalse(shouldStartMouseChipDrag(1f, 0f))
        assertTrue(shouldStartMouseChipDrag(1.1f, 0f))
    }

    @Test
    fun expressiveHaptics_allEnvelopesSatisfyApi36Invariants() {
        val envelopes = mapOf(
            "SpotlightSwell" to ExpressiveHaptics.SpotlightSwellEnvelope,
            "SpotlightReveal" to ExpressiveHaptics.SpotlightRevealEnvelope,
            "NfcRipple" to ExpressiveHaptics.NfcRippleEnvelope,
            "NfcWriteSuccess" to ExpressiveHaptics.NfcWriteSuccessEnvelope,
            "FocusStart" to ExpressiveHaptics.FocusStartEnvelope,
            "FocusPause" to ExpressiveHaptics.FocusPauseEnvelope,
            "Celebration" to ExpressiveHaptics.CelebrationEnvelope,
            "DeleteSparks" to ExpressiveHaptics.DeleteSparksEnvelope
        )
        assertEquals(8, envelopes.size)
        envelopes.forEach { (name, points) ->
            assertTrue("$name must be non-empty", points.isNotEmpty())
            points.forEachIndexed { idx, pt ->
                assertTrue("$name[$idx] durationMs must be > 0", pt.durationMs > 0L)
                assertTrue("$name[$idx] intensity out of range: ${pt.intensity}", pt.intensity in 0f..1f)
                assertTrue("$name[$idx] sharpness out of range: ${pt.sharpness}", pt.sharpness in 0f..1f)
            }
            assertEquals("$name must taper to 0f intensity", 0f, points.last().intensity, 0.0001f)
        }
    }

    @Test
    fun buildDynamicShortcutSpecs_prioritizesDeduplicatesFiltersDoneAndCaps() {
        val active = WorkItem(id = "a", title = "Active", status = WorkStatus.IN_PROGRESS.name)
        val paused = WorkItem(id = "p", title = "Paused", status = WorkStatus.PAUSED.name)
        val done = WorkItem(id = "d", title = "Done", status = WorkStatus.DONE.name)
        val q1 = WorkItem(id = "q1", title = "Queue 1", status = WorkStatus.TODO.name)
        val q2 = WorkItem(id = "q2", title = "Queue 2", status = WorkStatus.TODO.name)

        val specs = buildDynamicShortcutSpecs(
            activeItem = active,
            pausedItem = paused,
            queuedItems = listOf(active, done, q1, q2),
            maxCount = 3
        )
        assertEquals(listOf("a", "p", "q1"), specs.map { it.itemId })
        assertEquals(listOf(0, 1, 2), specs.map { it.rank })
        assertFalse(specs[0].autoStart)
        assertTrue(specs[1].autoStart)
        assertFalse(specs[2].autoStart)

        assertTrue(buildDynamicShortcutSpecs(active, paused, listOf(q1), maxCount = 0).isEmpty())
    }

    @Test
    fun appPreferencesStore_emptyPreferencesExpose140Defaults() {
        val mapped = AppPreferencesStore.mapPreferences(emptyPreferences())
        assertEquals(SpotlightBeamStyle.BLINDING, mapped.spotlightBeamStyle)
        assertTrue(mapped.hdrEffectsEnabled)
        assertEquals(NfcRippleOrigin.TOP_EDGE, mapped.nfcRippleOrigin)
    }

    @Test
    @Config(sdk = [35], qualifiers = "w900dp-h1000dp-land")
    fun settingsScreen_hidesNfcRowAndDisablesOriginCards_whenNfcUnsupported() {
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

        composeRule.onNodeWithTag("settings_nfc_tags_row").assertDoesNotExist()

        composeRule.onNodeWithTag("settings_detail_list").performScrollToNode(
            hasTestTag("settings_nfc_ripple_origin_section") or
                hasAnyDescendant(hasTestTag("settings_nfc_ripple_origin_section"))
        )
        composeRule.onNodeWithText("NFC is not supported on this device").assertIsDisplayed()
        composeRule.onNodeWithTag("nfc_origin_card_top_edge").assertIsDisplayed().assertIsNotEnabled()
        composeRule.onNodeWithTag("nfc_origin_card_nfc_coil").assertIsDisplayed().assertIsNotEnabled()
    }

    @Test
    @Config(sdk = [35], qualifiers = "w900dp-h1000dp-land")
    fun settingsScreen_showsNfcRowAndDisablesOnlyCoilCard_whenAntennaUnavailable() {
        var openedNfc = false
        composeRule.setContent {
            TaskPulseTheme {
                SettingsScreen(
                    userDisplayName = "Test",
                    userEmail = "test@example.com",
                    preferences = UserPreferences(),
                    hasNotificationPermission = true,
                    canPostPromotedLiveUpdates = true,
                    nfcStatusOverride = NfcHardwareStatus(
                        hasHardware = true,
                        isEnabled = true,
                        antennaInfoSupported = false,
                        rawCoilPortraitUv = null
                    ),
                    hdrCapabilityOverride = HdrDisplayCapability(isSupported = true, reportedHdrSdrRatio = 3f),
                    onOpenNfcTags = { openedNfc = true },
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

        composeRule.onNodeWithTag("settings_nfc_tags_row").assertIsDisplayed().performClick()
        assertTrue(openedNfc)

        composeRule.onNodeWithTag("settings_detail_list").performScrollToNode(
            hasTestTag("settings_nfc_ripple_origin_section") or
                hasAnyDescendant(hasTestTag("settings_nfc_ripple_origin_section"))
        )
        composeRule.onNodeWithTag("nfc_origin_card_top_edge").assertIsDisplayed().assertIsEnabled()
        composeRule.onNodeWithTag("nfc_origin_card_nfc_coil")
            .assertIsDisplayed()
            .assertIsNotEnabled()
            .assertTextContains("Coil location isn't reported by this device", substring = true)
    }

    @Test
    fun computeSpotlightGeometry_anchorsCornerAndWidensLandscapeBlindingBeam() {
        val portraitBlinding = computeSpotlightGeometry(1080f, 2400f, SpotlightBeamStyle.BLINDING)
        val squareBlinding = computeSpotlightGeometry(1000f, 1000f, SpotlightBeamStyle.BLINDING)
        val landPhoneBlinding = computeSpotlightGeometry(2400f, 1080f, SpotlightBeamStyle.BLINDING)
        val tabletBlinding = computeSpotlightGeometry(2560f, 1920f, SpotlightBeamStyle.BLINDING)

        listOf(
            Triple(1080f, 2400f, portraitBlinding),
            Triple(1000f, 1000f, squareBlinding),
            Triple(2400f, 1080f, landPhoneBlinding),
            Triple(2560f, 1920f, tabletBlinding)
        ).forEach { (w, h, geo) ->
            val aspect = w / h
            assertEquals(0.0f, geo.originUvX, 0.0001f)
            assertEquals(0.01f, geo.originUvY, 0.0001f)
            assertEquals(0.5f - aspect * 0.5f, geo.originAspectX, 0.0005f)
            assertEquals(0.01f, geo.originAspectY, 0.0001f)
        }

        assertTrue(
            "Landscape blinding beam should widen vs portrait (${landPhoneBlinding.effectiveBeamWidth} vs ${portraitBlinding.effectiveBeamWidth})",
            landPhoneBlinding.effectiveBeamWidth > portraitBlinding.effectiveBeamWidth * 1.35f
        )
        assertTrue(
            "Landscape falloffScale should normalize smaller than portrait (${landPhoneBlinding.falloffScale} vs ${portraitBlinding.falloffScale})",
            landPhoneBlinding.falloffScale < portraitBlinding.falloffScale
        )

        val portraitSoft = computeSpotlightGeometry(1080f, 2400f, SpotlightBeamStyle.SOFT)
        val landPhoneSoft = computeSpotlightGeometry(2400f, 1080f, SpotlightBeamStyle.SOFT)
        assertTrue(landPhoneSoft.effectiveBeamWidth > portraitSoft.effectiveBeamWidth)
        assertTrue(landPhoneSoft.falloffScale < portraitSoft.falloffScale)
    }

    @Test
    fun nfcRippleConstants_areSlowedWithSubstantialRefraction() {
        assertTrue("Expected NFC_RIPPLE_DURATION_MS >= 1700, got $NFC_RIPPLE_DURATION_MS", NFC_RIPPLE_DURATION_MS >= 1700)
        assertTrue(
            "Expected NFC_REFRACTION_MAX_DISPLACEMENT_RATIO > 0.04f, got $NFC_REFRACTION_MAX_DISPLACEMENT_RATIO",
            NFC_REFRACTION_MAX_DISPLACEMENT_RATIO > 0.04f
        )
    }

    @Test
    @Config(sdk = [35], qualifiers = "w360dp-h800dp-port")
    fun projectsScreen_rendersCompactActionIconToolbarOnSingleRowWithMinTouchTargets() {
        val project = Project(
            id = "p1",
            userId = "u1",
            name = "TaskPulse",
            description = "Compact toolbar regression check"
        )
        val stats = ProjectWithStats(
            project = project,
            items = emptyList(),
            doneCount = 0,
            totalCount = 0,
            totalProjectedMinutes = 0L,
            totalElapsedSeconds = 0L,
            completionFraction = 0f
        )
        val data = DashboardData(
            projects = listOf(project),
            workItems = emptyList(),
            projectsWithStats = listOf(stats),
            activeRunningItem = null,
            pausedItem = null
        )

        composeRule.setContent {
            TaskPulseTheme {
                ProjectsScreen(
                    data = data,
                    nowMillis = 1_000_000L,
                    selectedProjectId = "p1",
                    onSelectProject = {},
                    isProjectDetailOpen = true,
                    onSetProjectDetailOpen = {},
                    onCreateProject = {},
                    onEditProject = {},
                    onDeleteProject = { _, _ -> },
                    onAddWorkItemForProject = {},
                    onStartOrPauseItem = {},
                    onAdvancePhase = {},
                    onCompleteItem = {},
                    onReopenItem = {},
                    onInspectItem = {},
                    onEditItem = {},
                    onPostponeItem = {},
                    onDuplicateItem = {},
                    onDeleteItem = {},
                    onPinProjectToHomeScreen = {},
                    onWriteProjectNfcTag = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("project_detail_actions_row").assertIsDisplayed()
        val tags = listOf(
            "detail_edit_project_button",
            "detail_archive_project_icon",
            "detail_pin_project_button",
            "detail_write_project_nfc_button",
            "detail_delete_project_button"
        )
        val bounds = tags.map { tag ->
            val node = composeRule.onNodeWithTag(tag).assertIsDisplayed()
            Triple(tag, node.getUnclippedBoundsInRoot(), node.fetchSemanticsNode().touchBoundsInRoot)
        }
        val firstCenterY = bounds.first().second.let { (it.top + it.bottom) / 2f }
        bounds.forEach { (tag, visualRect, touchRectPx) ->
            val centerY = (visualRect.top + visualRect.bottom) / 2f
            val touchWidthDp = with(composeRule.density) { touchRectPx.width.toDp() }
            val touchHeightDp = with(composeRule.density) { touchRectPx.height.toDp() }
            assertEquals("$tag should sit on the same horizontal row", firstCenterY.value, centerY.value, 2.0f)
            assertTrue("$tag touch width should be >= 48.dp, got $touchWidthDp", touchWidthDp >= 47.9.dp)
            assertTrue("$tag touch height should be >= 48.dp, got $touchHeightDp", touchHeightDp >= 47.9.dp)
        }
        for (i in 0 until bounds.lastIndex) {
            assertTrue(
                "${bounds[i].first} should not overlap ${bounds[i + 1].first}",
                bounds[i].second.right <= bounds[i + 1].second.left
            )
        }
    }
}

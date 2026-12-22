package com.example

import android.view.Surface
import androidx.compose.ui.geometry.Offset
import com.example.data.NfcTagActionType
import com.example.data.NfcTagRecord
import com.example.nfc.NfcGuidanceZone
import com.example.nfc.NfcHardwareStatus
import com.example.nfc.NfcPayload
import com.example.nfc.TOP_EDGE_ORIGIN
import com.example.nfc.computeNfcGuidancePlacement
import com.example.nfc.findMatchingNfcRule
import com.example.nfc.resolveNfcRippleOrigins
import com.example.settings.NfcRippleOrigin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TaskPulse146Test {

    @Test
    fun resolveNfcRippleOrigins_returnsAllDiscoveredCoilsAndRotates() {
        val status = NfcHardwareStatus(
            hasHardware = true,
            isEnabled = true,
            antennaInfoSupported = true,
            rawCoilPortraitUv = Offset(0.5f, 0.25f),
            rawCoilPortraitUvs = listOf(Offset(0.5f, 0.25f), Offset(0.5f, 0.72f))
        )

        val portrait = resolveNfcRippleOrigins(NfcRippleOrigin.NFC_COIL, status, Surface.ROTATION_0)
        assertEquals(2, portrait.size)
        assertEquals(0.25f, portrait[0].y, 0.001f)
        assertEquals(0.72f, portrait[1].y, 0.001f)

        val landscape = resolveNfcRippleOrigins(NfcRippleOrigin.NFC_COIL, status, Surface.ROTATION_90)
        assertEquals(2, landscape.size)
        assertEquals(0.25f, landscape[0].x, 0.001f)
        assertEquals(0.72f, landscape[1].x, 0.001f)

        val topEdge = resolveNfcRippleOrigins(NfcRippleOrigin.TOP_EDGE, status, Surface.ROTATION_0)
        assertEquals(listOf(TOP_EDGE_ORIGIN), topEdge)
    }

    @Test
    fun resolveNfcRippleOrigins_preservesLegacySingleCoilField() {
        val legacy = NfcHardwareStatus(
            hasHardware = true,
            isEnabled = true,
            antennaInfoSupported = true,
            rawCoilPortraitUv = Offset(0.4f, 0.3f)
        )
        val origins = resolveNfcRippleOrigins(NfcRippleOrigin.NFC_COIL, legacy, Surface.ROTATION_0)
        assertEquals(listOf(Offset(0.4f, 0.3f)), origins)
    }

    @Test
    fun computeNfcGuidancePlacement_avoidsHighLowAndDualCoils() {
        val highCoil = computeNfcGuidancePlacement(
            coilOriginsUv = listOf(Offset(0.5f, 0.12f)),
            cardHeightFraction = 0.26f
        )
        assertEquals(NfcGuidanceZone.BOTTOM, highCoil.zone)
        assertTrue(highCoil.dockHeaderInCard)

        val lowCoil = computeNfcGuidancePlacement(
            coilOriginsUv = listOf(Offset(0.5f, 0.80f)),
            cardHeightFraction = 0.26f
        )
        assertEquals(NfcGuidanceZone.TOP, lowCoil.zone)
        assertFalse(lowCoil.dockHeaderInCard)

        val dualTopBottomCoils = computeNfcGuidancePlacement(
            coilOriginsUv = listOf(Offset(0.5f, 0.14f), Offset(0.5f, 0.84f)),
            cardHeightFraction = 0.26f
        )
        assertEquals(NfcGuidanceZone.CENTER, dualTopBottomCoils.zone)
        assertTrue(dualTopBottomCoils.dockHeaderInCard)
    }

    @Test
    fun findMatchingNfcRule_detectsOtherRuleAndIgnoresSelfRewrite() {
        val tags = listOf(
            NfcTagRecord(id = "nfc_a", label = "Quick add card", actionType = NfcTagActionType.QUICK_ADD.name),
            NfcTagRecord(id = "nfc_b", label = "Focus card", actionType = NfcTagActionType.TOGGLE_FOCUS.name)
        )
        val payloadA = NfcPayload(action = NfcTagActionType.QUICK_ADD, tagId = "nfc_a")

        val duplicateOnCreate = findMatchingNfcRule(tags, payloadA, editingTagId = null)
        assertNotNull(duplicateOnCreate)
        assertEquals("nfc_a", duplicateOnCreate?.id)

        val rewritingSelf = findMatchingNfcRule(tags, payloadA, editingTagId = "nfc_a")
        assertNull(rewritingSelf)

        val rewritingOtherCard = findMatchingNfcRule(tags, payloadA, editingTagId = "nfc_b")
        assertNotNull(rewritingOtherCard)
        assertEquals("nfc_a", rewritingOtherCard?.id)
    }
}

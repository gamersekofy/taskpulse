package com.example.shared

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SharedOpticalShadersTest {

    @Test
    fun cardMaterial_cyclesAcrossEightCardDeckAndWrapsNegatives() {
        assertEquals(SharedCardMaterial.STEEL_LETTERS, SharedCardMaterial.forCardStyleIndex(0))
        assertEquals(SharedCardMaterial.MEDALLION_DOME, SharedCardMaterial.forCardStyleIndex(1))
        assertEquals(SharedCardMaterial.PRISM_GLASS, SharedCardMaterial.forCardStyleIndex(2))
        assertEquals(SharedCardMaterial.PRISMATIC_STEEL, SharedCardMaterial.forCardStyleIndex(3))
        assertEquals(SharedCardMaterial.CHROMATIC_LETTERS, SharedCardMaterial.forCardStyleIndex(4))
        assertEquals(SharedCardMaterial.RADIAL_SUNBURST, SharedCardMaterial.forCardStyleIndex(5))
        assertEquals(SharedCardMaterial.AURORA_SILK, SharedCardMaterial.forCardStyleIndex(6))
        assertEquals(SharedCardMaterial.HALFTONE_SHIMMER, SharedCardMaterial.forCardStyleIndex(7))

        assertEquals(SharedCardMaterial.STEEL_LETTERS, SharedCardMaterial.forCardStyleIndex(8))
        assertEquals(SharedCardMaterial.HALFTONE_SHIMMER, SharedCardMaterial.forCardStyleIndex(-1))
        assertEquals(SharedCardMaterial.AURORA_SILK, SharedCardMaterial.forCardStyleIndex(-2))

        assertTrue(SharedCardMaterial.STEEL_LETTERS.hasSteelLetters)
        assertTrue(!SharedCardMaterial.MEDALLION_DOME.hasSteelLetters)
        assertTrue(!SharedCardMaterial.PRISM_GLASS.hasSteelLetters)
        assertTrue(SharedCardMaterial.PRISMATIC_STEEL.hasSteelLetters)
        assertTrue(SharedCardMaterial.CHROMATIC_LETTERS.hasChromaticLetters)
        assertTrue(!SharedCardMaterial.RADIAL_SUNBURST.hasChromaticLetters)
        assertTrue(!SharedCardMaterial.AURORA_SILK.hasSteelLetters)
        assertTrue(!SharedCardMaterial.HALFTONE_SHIMMER.hasSteelLetters)
    }

    @Test
    fun cardMaterial_resolveForItemHonorsValidOverrideAndFallsBackToDeck() {
        assertEquals(
            SharedCardMaterial.RADIAL_SUNBURST,
            SharedCardMaterial.resolveForItem("RADIAL_SUNBURST", styleIndex = 0)
        )
        assertEquals(
            SharedCardMaterial.CHROMATIC_LETTERS,
            SharedCardMaterial.resolveForItem(" CHROMATIC_LETTERS ", styleIndex = 2)
        )
        assertEquals(
            SharedCardMaterial.PRISM_GLASS,
            SharedCardMaterial.resolveForItem("", styleIndex = 2)
        )
        assertEquals(
            SharedCardMaterial.HALFTONE_SHIMMER,
            SharedCardMaterial.resolveForItem("INVALID_FINISH", styleIndex = 7)
        )
        assertEquals(
            null,
            SharedCardMaterial.fromOverrideOrNull("   ")
        )
        assertEquals(
            SharedCardMaterial.MEDALLION_DOME,
            SharedCardMaterial.fromOverrideOrNull("MEDALLION_DOME")
        )
    }

    @Test
    fun taskDeletionEffect_safeValueOfDefaultsToSparks() {
        assertEquals(SharedTaskDeletionEffect.SPARKS, SharedTaskDeletionEffect.safeValueOf(null))
        assertEquals(SharedTaskDeletionEffect.SPARKS, SharedTaskDeletionEffect.safeValueOf("UNKNOWN"))
        assertEquals(SharedTaskDeletionEffect.SPARKS, SharedTaskDeletionEffect.safeValueOf("SPARKS"))
        assertEquals(
            SharedTaskDeletionEffect.EMBER_DISSOLVE,
            SharedTaskDeletionEffect.safeValueOf("EMBER_DISSOLVE")
        )
    }

    @Test
    fun opticalSpecs_resolvesAllFiveOrbStatesWithValidParameters() {
        assertEquals(
            SharedFocusOrbState.IDLE,
            SharedOpticalSpecs.resolveOrbState(false, false, false, false)
        )
        assertEquals(
            SharedFocusOrbState.WORK,
            SharedOpticalSpecs.resolveOrbState(true, true, false, false)
        )
        assertEquals(
            SharedFocusOrbState.BREAK,
            SharedOpticalSpecs.resolveOrbState(true, true, true, false)
        )
        assertEquals(
            SharedFocusOrbState.PAUSED,
            SharedOpticalSpecs.resolveOrbState(true, false, false, false)
        )
        assertEquals(
            SharedFocusOrbState.PAUSED,
            SharedOpticalSpecs.resolveOrbState(true, false, false, true)
        )
        assertEquals(
            SharedFocusOrbState.OVERTIME,
            SharedOpticalSpecs.resolveOrbState(true, true, false, true)
        )

        SharedFocusOrbState.entries.forEach { state ->
            val spec = SharedOpticalSpecs.orbSpecFor(state)
            assertEquals(state, spec.state)
            assertTrue("${state} period must be positive", spec.breathPeriodSeconds > 0f)
            assertTrue("${state} intensity must be in (0, 1]", spec.intensityScale in 0.01f..1.0f)
            assertTrue("${state} calmHoldFactor must be in [0, 1]", spec.calmHoldFactor in 0f..1f)
        }
        assertEquals(1.0f, SharedOpticalSpecs.orbSpecFor(SharedFocusOrbState.BREAK).breakMix, 0.0001f)
        assertEquals(1.0f, SharedOpticalSpecs.orbSpecFor(SharedFocusOrbState.OVERTIME).overtimeMix, 0.0001f)
    }

    @Test
    fun emberDissolveEnvelope_satisfiesControlPointInvariants() {
        val points = SharedHapticEnvelopes.EmberDissolve
        assertTrue(points.isNotEmpty() && points.size <= 16)
        points.forEachIndexed { idx, pt ->
            assertTrue("point[$idx] duration must be > 0", pt.durationMs > 0L)
            assertTrue("point[$idx] intensity out of range", pt.intensity in 0f..1f)
            assertTrue("point[$idx] sharpness out of range", pt.sharpness in 0f..1f)
        }
        assertEquals(0f, points.last().intensity, 0.0001f)
        val total = SharedHapticEnvelopes.totalDurationMs(points)
        assertTrue("Expected EmberDissolve ~800-1200ms, got $total", total in 700L..1200L)
    }

    @Test
    fun agslShaderSources_areNonBlankAndContainMainEntry() {
        val shaders = listOf(
            SharedOpticalShaders.IRIDESCENT_FOIL_AGSL,
            SharedOpticalShaders.MEDALLION_DOME_AGSL,
            SharedOpticalShaders.PRISM_GLASS_AGSL,
            SharedOpticalShaders.SOFT_SATIN_AGSL,
            SharedOpticalShaders.RADIAL_SUNBURST_AGSL,
            SharedOpticalShaders.AURORA_SILK_AGSL,
            SharedOpticalShaders.HALFTONE_SHIMMER_AGSL,
            SharedOpticalShaders.PRISM_HALO_AGSL,
            SharedOpticalShaders.EMBER_DISSOLVE_AGSL,
            SharedOpticalShaders.BREATHING_FOCUS_ORB_AGSL
        )
        shaders.forEach { src ->
            assertTrue(src.isNotBlank())
            assertTrue(src.contains("half4 main(float2 fragCoord)"))
        }
        assertTrue(SharedOpticalShaders.MEDALLION_DOME_AGSL.contains("zero directional arrows"))
    }
}

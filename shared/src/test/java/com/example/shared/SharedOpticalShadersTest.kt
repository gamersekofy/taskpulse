package com.example.shared

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SharedOpticalShadersTest {

    @Test
    fun foilFinish_alternatesCorrectlyAcrossCardIndicesAndWrapsNegatives() {
        assertEquals(SharedFoilFinish.PEARLESCENT, SharedFoilFinish.forCardStyleIndex(0))
        assertEquals(SharedFoilFinish.PRISMATIC, SharedFoilFinish.forCardStyleIndex(1))
        assertEquals(SharedFoilFinish.PEARLESCENT, SharedFoilFinish.forCardStyleIndex(2))
        assertEquals(SharedFoilFinish.PRISMATIC, SharedFoilFinish.forCardStyleIndex(3))

        assertEquals(SharedFoilFinish.PEARLESCENT, SharedFoilFinish.forCardStyleIndex(4))
        assertEquals(SharedFoilFinish.PRISMATIC, SharedFoilFinish.forCardStyleIndex(5))
        assertEquals(SharedFoilFinish.PRISMATIC, SharedFoilFinish.forCardStyleIndex(-1))
        assertEquals(SharedFoilFinish.PEARLESCENT, SharedFoilFinish.forCardStyleIndex(-2))
        assertEquals(0.0f, SharedFoilFinish.PEARLESCENT.mixFactor, 0.0001f)
        assertEquals(1.0f, SharedFoilFinish.PRISMATIC.mixFactor, 0.0001f)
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
            SharedOpticalShaders.EMBER_DISSOLVE_AGSL,
            SharedOpticalShaders.BREATHING_FOCUS_ORB_AGSL,
            SharedOpticalShaders.LIQUID_GLASS_EDGE_AGSL
        )
        shaders.forEach { src ->
            assertTrue(src.isNotBlank())
            assertTrue(src.contains("half4 main(float2 fragCoord)"))
        }
    }
}

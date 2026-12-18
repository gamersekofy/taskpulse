package com.example.shared

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SharedHapticEnvelopesTest {

    private fun allEnvelopes(): Map<String, List<SharedHapticEnvelopePoint>> = mapOf(
        "SpotlightSwell" to SharedHapticEnvelopes.SpotlightSwell,
        "SpotlightReveal" to SharedHapticEnvelopes.SpotlightReveal,
        "NfcRipple" to SharedHapticEnvelopes.NfcRipple,
        "NfcWriteSuccess" to SharedHapticEnvelopes.NfcWriteSuccess,
        "FocusStart" to SharedHapticEnvelopes.FocusStart,
        "FocusPause" to SharedHapticEnvelopes.FocusPause,
        "Celebration" to SharedHapticEnvelopes.Celebration,
        "DeleteSparks" to SharedHapticEnvelopes.DeleteSparks
    )

    @Test
    fun allEnvelopes_satisfyRangeAndControlPointLimits() {
        val envelopes = allEnvelopes()
        assertEquals(8, envelopes.size)
        envelopes.forEach { (name, points) ->
            assertTrue("$name must be non-empty", points.isNotEmpty())
            assertTrue("$name exceeds 16 points: ${points.size}", points.size <= 16)
            assertTrue("$name total duration must be > 0", SharedHapticEnvelopes.totalDurationMs(points) > 0L)
            points.forEachIndexed { idx, pt ->
                assertTrue("$name[$idx] intensity out of [0, 1]: ${pt.intensity}", pt.intensity in 0f..1f)
                assertTrue("$name[$idx] sharpness out of [0, 1]: ${pt.sharpness}", pt.sharpness in 0f..1f)
                assertTrue("$name[$idx] durationMs must be > 0: ${pt.durationMs}", pt.durationMs > 0L)
            }
            assertEquals("$name must taper to 0f intensity", 0f, points.last().intensity, 0.0001f)
        }
    }

    @Test
    fun celebrationEnvelope_hasFallingConfettiDurationAndTaperingFlutterPeaks() {
        val celebration = SharedHapticEnvelopes.Celebration
        val totalMs = SharedHapticEnvelopes.totalDurationMs(celebration)
        assertTrue("Expected ~1.6s confetti envelope, got ${totalMs}ms", totalMs in 1500L..1750L)

        // Peak indices correspond to the pop (1) and each falling flutter burst (3, 5, 7, 9, 11, 13).
        val peaks = listOf(1, 3, 5, 7, 9, 11, 13).map { celebration[it].intensity }
        for (i in 0 until peaks.lastIndex) {
            assertTrue(
                "Expected tapering confetti peak at step $i: ${peaks[i]} > ${peaks[i + 1]}",
                peaks[i] > peaks[i + 1]
            )
        }
        assertTrue("Initial confetti pop should be strong", peaks.first() >= 0.90f)
        assertTrue("Final flutter should be delicate", peaks.last() <= 0.25f)
    }

    @Test
    fun celebrationFlutterTaps_taperDownwardAndStayValid() {
        val taps = SharedHapticEnvelopes.CelebrationFlutterTaps
        assertTrue(taps.size >= 4)
        taps.forEach { (scale, delayMs) ->
            assertTrue("Scale out of (0, 1]: $scale", scale > 0f && scale <= 1f)
            assertTrue("Delay must be positive: $delayMs", delayMs > 0)
        }
        for (i in 0 until taps.lastIndex) {
            assertTrue(
                "Expected tapering flutter tap scale at $i: ${taps[i].first} > ${taps[i + 1].first}",
                taps[i].first > taps[i + 1].first
            )
        }
    }

    @Test
    fun nfcRippleEnvelope_matchesLengthenedWaveFeel() {
        val totalMs = SharedHapticEnvelopes.totalDurationMs(SharedHapticEnvelopes.NfcRipple)
        assertTrue("Expected lengthened NFC ripple envelope (~820ms), got ${totalMs}ms", totalMs >= 750L)
    }
}

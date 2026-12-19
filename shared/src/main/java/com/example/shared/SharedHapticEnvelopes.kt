package com.example.shared

/**
 * Pure-Kotlin control point for Android 16+ BasicEnvelopeBuilder waveforms shared 1:1
 * between mobile (`:app`) and Wear OS (`:wear`) so tactile feel stays identical across devices.
 */
data class SharedHapticEnvelopePoint(
    val intensity: Float,
    val sharpness: Float,
    val durationMs: Long
)

/**
 * Named haptic envelope curves and matching composition fallback timings.
 * Every list stays within 16 control points to respect typical hardware envelope limits.
 */
object SharedHapticEnvelopes {

    val SpotlightSwell: List<SharedHapticEnvelopePoint> = listOf(
        SharedHapticEnvelopePoint(0.28f, 0.35f, 110L),
        SharedHapticEnvelopePoint(0.62f, 0.68f, 120L),
        SharedHapticEnvelopePoint(0.0f, 0.45f, 55L)
    )

    val SpotlightReveal: List<SharedHapticEnvelopePoint> = listOf(
        SharedHapticEnvelopePoint(0.95f, 0.90f, 24L),
        SharedHapticEnvelopePoint(0.38f, 0.42f, 65L),
        SharedHapticEnvelopePoint(0.0f, 0.25f, 70L)
    )

    val NfcRipple: List<SharedHapticEnvelopePoint> = listOf(
        SharedHapticEnvelopePoint(0.38f, 0.26f, 130L),
        SharedHapticEnvelopePoint(0.76f, 0.50f, 140L),
        SharedHapticEnvelopePoint(1.0f, 0.92f, 30L),
        SharedHapticEnvelopePoint(0.42f, 0.40f, 150L),
        SharedHapticEnvelopePoint(0.18f, 0.28f, 180L),
        SharedHapticEnvelopePoint(0.0f, 0.16f, 190L)
    )

    val NfcWriteSuccess: List<SharedHapticEnvelopePoint> = listOf(
        SharedHapticEnvelopePoint(0.70f, 0.72f, 30L),
        SharedHapticEnvelopePoint(0.10f, 0.30f, 55L),
        SharedHapticEnvelopePoint(0.98f, 0.90f, 34L),
        SharedHapticEnvelopePoint(0.0f, 0.35f, 65L)
    )

    val FocusStart: List<SharedHapticEnvelopePoint> = listOf(
        SharedHapticEnvelopePoint(0.84f, 0.78f, 32L),
        SharedHapticEnvelopePoint(0.26f, 0.32f, 52L),
        SharedHapticEnvelopePoint(0.0f, 0.20f, 45L)
    )

    val FocusPause: List<SharedHapticEnvelopePoint> = listOf(
        SharedHapticEnvelopePoint(0.56f, 0.38f, 28L),
        SharedHapticEnvelopePoint(0.0f, 0.16f, 75L)
    )

    /**
     * Samsung Health-inspired falling-confetti celebration (~1.6s, 16 points):
     * initial crisp celebratory pop + secondary sparkle burst + tapering irregular flutters
     * mimicking confetti tumbling down across the display.
     */
    val Celebration: List<SharedHapticEnvelopePoint> = listOf(
        SharedHapticEnvelopePoint(0.52f, 0.48f, 65L),
        SharedHapticEnvelopePoint(0.98f, 0.90f, 28L),
        SharedHapticEnvelopePoint(0.08f, 0.25f, 92L),
        SharedHapticEnvelopePoint(0.76f, 0.85f, 24L),
        SharedHapticEnvelopePoint(0.06f, 0.22f, 130L),
        SharedHapticEnvelopePoint(0.56f, 0.78f, 22L),
        SharedHapticEnvelopePoint(0.05f, 0.20f, 155L),
        SharedHapticEnvelopePoint(0.44f, 0.72f, 22L),
        SharedHapticEnvelopePoint(0.04f, 0.18f, 172L),
        SharedHapticEnvelopePoint(0.34f, 0.64f, 20L),
        SharedHapticEnvelopePoint(0.03f, 0.16f, 188L),
        SharedHapticEnvelopePoint(0.24f, 0.54f, 20L),
        SharedHapticEnvelopePoint(0.02f, 0.14f, 205L),
        SharedHapticEnvelopePoint(0.15f, 0.44f, 18L),
        SharedHapticEnvelopePoint(0.02f, 0.12f, 212L),
        SharedHapticEnvelopePoint(0.00f, 0.10f, 210L)
    )

    val DeleteSparks: List<SharedHapticEnvelopePoint> = listOf(
        SharedHapticEnvelopePoint(0.92f, 0.95f, 18L),
        SharedHapticEnvelopePoint(0.45f, 0.80f, 26L),
        SharedHapticEnvelopePoint(0.68f, 0.92f, 16L),
        SharedHapticEnvelopePoint(0.22f, 0.65f, 34L),
        SharedHapticEnvelopePoint(0.0f, 0.30f, 50L)
    )

    /** Longer, softer crackling fade matching the ~1.05s AGSL ember burn-front on mobile. */
    val EmberDissolve: List<SharedHapticEnvelopePoint> = listOf(
        SharedHapticEnvelopePoint(0.42f, 0.62f, 55L),
        SharedHapticEnvelopePoint(0.26f, 0.78f, 45L),
        SharedHapticEnvelopePoint(0.50f, 0.84f, 28L),
        SharedHapticEnvelopePoint(0.18f, 0.56f, 110L),
        SharedHapticEnvelopePoint(0.36f, 0.74f, 26L),
        SharedHapticEnvelopePoint(0.12f, 0.42f, 145L),
        SharedHapticEnvelopePoint(0.24f, 0.62f, 24L),
        SharedHapticEnvelopePoint(0.08f, 0.30f, 170L),
        SharedHapticEnvelopePoint(0.14f, 0.48f, 22L),
        SharedHapticEnvelopePoint(0.0f, 0.14f, 220L)
    )

    /** Staggered (scale, delayMs) flutters used by API 30+ Composition fallbacks for confetti. */
    val CelebrationFlutterTaps: List<Pair<Float, Int>> = listOf(
        0.58f to 140,
        0.46f to 165,
        0.38f to 185,
        0.29f to 200,
        0.21f to 215,
        0.14f to 220
    )

    fun totalDurationMs(points: List<SharedHapticEnvelopePoint>): Long =
        points.sumOf { it.durationMs }
}

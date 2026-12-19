package com.example.shared

/**
 * Pure-Kotlin task deletion visual style shared between mobile (`:app`) and Wear OS (`:wear`).
 */
enum class SharedTaskDeletionEffect(val label: String) {
    SPARKS("Sparks"),
    EMBER_DISSOLVE("Ember dissolve");

    companion object {
        fun safeValueOf(raw: String?): SharedTaskDeletionEffect =
            entries.firstOrNull { it.name == raw } ?: SPARKS
    }
}

/**
 * Alternating thin-film metallic sheen finish paired with the 4-card wallet style index:
 * - Cards 0 & 2 (Lime + Bungee Inline / Sky + Instrument Serif) -> [PEARLESCENT]
 * - Cards 1 & 3 (Periwinkle + Pacifico / Peach + Fraunces) -> [PRISMATIC]
 */
enum class SharedFoilFinish(val label: String, val mixFactor: Float) {
    PEARLESCENT("Pearlescent", 0.0f),
    PRISMATIC("Prismatic", 1.0f);

    companion object {
        fun forCardStyleIndex(styleIndex: Int): SharedFoilFinish {
            val normalized = ((styleIndex % 4) + 4) % 4
            return if (normalized == 0 || normalized == 2) PEARLESCENT else PRISMATIC
        }
    }
}

/**
 * Focus session state driving the Breathing Focus Orb palette and breathing tempo
 * on both mobile and Wear OS.
 */
enum class SharedFocusOrbState {
    IDLE,
    WORK,
    BREAK,
    PAUSED,
    OVERTIME
}

data class SharedFocusOrbSpec(
    val state: SharedFocusOrbState,
    val breathPeriodSeconds: Float,
    val intensityScale: Float,
    val warmthMix: Float,
    val breakMix: Float,
    val overtimeMix: Float,
    val calmHoldFactor: Float
)

object SharedOpticalSpecs {
    const val EMBER_DISSOLVE_DURATION_MS = 1050
    const val EMBER_DISSOLVE_REDUCED_MS = 220
    const val EMBER_DISSOLVE_HDR_HEADROOM = 2.4f

    fun orbSpecFor(state: SharedFocusOrbState): SharedFocusOrbSpec = when (state) {
        SharedFocusOrbState.IDLE -> SharedFocusOrbSpec(
            state = state,
            breathPeriodSeconds = 9.0f,
            intensityScale = 0.62f,
            warmthMix = 0.0f,
            breakMix = 0.0f,
            overtimeMix = 0.0f,
            calmHoldFactor = 0.25f
        )
        SharedFocusOrbState.WORK -> SharedFocusOrbSpec(
            state = state,
            breathPeriodSeconds = 6.0f,
            intensityScale = 0.92f,
            warmthMix = 0.18f,
            breakMix = 0.0f,
            overtimeMix = 0.0f,
            calmHoldFactor = 0.0f
        )
        SharedFocusOrbState.BREAK -> SharedFocusOrbSpec(
            state = state,
            breathPeriodSeconds = 8.0f,
            intensityScale = 0.78f,
            warmthMix = 0.0f,
            breakMix = 1.0f,
            overtimeMix = 0.0f,
            calmHoldFactor = 0.15f
        )
        SharedFocusOrbState.PAUSED -> SharedFocusOrbSpec(
            state = state,
            breathPeriodSeconds = 14.0f,
            intensityScale = 0.36f,
            warmthMix = 0.0f,
            breakMix = 0.0f,
            overtimeMix = 0.0f,
            calmHoldFactor = 0.85f
        )
        SharedFocusOrbState.OVERTIME -> SharedFocusOrbSpec(
            state = state,
            breathPeriodSeconds = 5.4f,
            intensityScale = 0.88f,
            warmthMix = 0.45f,
            breakMix = 0.0f,
            overtimeMix = 1.0f,
            calmHoldFactor = 0.0f
        )
    }

    /**
     * Resolves [SharedFocusOrbState] from core timer booleans shared between mobile and Wear.
     */
    fun resolveOrbState(
        hasActiveOrPaused: Boolean,
        isRunning: Boolean,
        isBreakPhase: Boolean,
        isOvertime: Boolean
    ): SharedFocusOrbState = when {
        !hasActiveOrPaused -> SharedFocusOrbState.IDLE
        isOvertime && isRunning -> SharedFocusOrbState.OVERTIME
        !isRunning -> SharedFocusOrbState.PAUSED
        isBreakPhase -> SharedFocusOrbState.BREAK
        else -> SharedFocusOrbState.WORK
    }
}

/**
 * Pure-Kotlin AGSL shader source strings shared by Android 13+ (API 33+) on mobile and Wear OS.
 * Zero film grain anywhere; only sub-LSB dithering against 8-bit OLED banding.
 */
object SharedOpticalShaders {

    /**
     * Dual-finish thin-film iridescent foil sheen:
     * - `uFinishMix = 0.0`: Subtle Pearlescent (Apple Card-inspired pearl / champagne / soft cyan)
     * - `uFinishMix = 1.0`: Vivid Prismatic (expressive cosine spectrum rainbow ribbon)
     */
    const val IRIDESCENT_FOIL_AGSL = """
        uniform float2 iResolution;
        uniform float2 iTilt;
        uniform float uFinishMix;
        uniform float uStrength;
        uniform float uIsDark;

        float3 cosinePalette(float t, float3 a, float3 b, float3 c, float3 d) {
            return a + b * cos(6.2831853 * (c * t + d));
        }

        half4 main(float2 fragCoord) {
            float2 res = max(iResolution, float2(1.0, 1.0));
            float2 uv = fragCoord / res;
            float2 p = uv - 0.5;
            float aspect = res.x / max(res.y, 1.0);
            p.x *= aspect;

            float2 tilt = clamp(iTilt, float2(-1.0), float2(1.0));
            float diag = dot(p, normalize(float2(0.76, 0.65) + tilt * 0.45));
            float angleShift = dot(tilt, float2(0.62, 0.44));
            float phase = diag * mix(1.25, 1.75, uFinishMix) + angleShift * 1.15;

            // Broad satin specular reflection ribbon tracking wrist/phone tilt & pointer hover.
            float bandDist = abs(diag - dot(tilt, float2(0.32, 0.24)));
            float broadBand = exp(-bandDist * bandDist * mix(5.8, 7.6, uFinishMix));
            float crispBand = exp(-pow(bandDist / mix(0.11, 0.085, uFinishMix), 2.0));

            // Finish 0: Apple Card subtle pearlescent champagne/pearl/ice-mint.
            float3 pearl = cosinePalette(
                phase * 0.48 + 0.14,
                float3(0.92, 0.91, 0.94),
                float3(0.08, 0.07, 0.09),
                float3(0.85, 0.90, 0.95),
                float3(0.04, 0.16, 0.34)
            );

            // Finish 1: Vivid prismatic lavender/rose-gold/mint/sky spectrum.
            float3 prism = cosinePalette(
                phase * 0.85 + 0.08,
                float3(0.76, 0.74, 0.84),
                float3(0.28, 0.25, 0.30),
                float3(1.0, 1.0, 1.0),
                float3(0.00, 0.33, 0.67)
            );

            float3 col = mix(pearl, prism, uFinishMix);
            // Hairline metallic inner bezel catch-light around card edge.
            float edgeX = min(uv.x, 1.0 - uv.x);
            float edgeY = min(uv.y, 1.0 - uv.y);
            float rim = smoothstep(0.065, 0.0, min(edgeX, edgeY));
            float rimTilt = 0.45 + 0.55 * clamp(dot(normalize(p + 0.0001), tilt + float2(-0.3, -0.5)), 0.0, 1.0);

            float spec = broadBand * mix(0.68, 0.82, uFinishMix) + crispBand * mix(0.36, 0.48, uFinishMix);
            float3 finalRgb = col * spec + mix(float3(1.0, 0.99, 0.97), col, 0.45 * uFinishMix) * rim * rimTilt * 0.55;

            // Gently restrained alpha so alternating card typography stays razor sharp.
            float baseAlpha = mix(0.22, 0.30, uFinishMix) * mix(1.0, 0.86, uIsDark);
            float alpha = clamp((spec * baseAlpha + rim * rimTilt * 0.24) * uStrength, 0.0, 0.48);
            finalRgb = clamp(finalRgb, 0.0, 1.0);
            return half4(half3(finalRgb * alpha), half(alpha));
        }
    """

    /**
     * Full-card organic ember dissolve shader operating on an optional card snapshot bitmap
     * or rounded silhouette (`shader cardContent`).
     * Consumes pixels inward with charcoal ash and a blackbody glowing lip.
     */
    const val EMBER_DISSOLVE_AGSL = """
        uniform shader cardContent;
        uniform float2 iResolution;
        uniform float uProgress;
        uniform float uSeed;
        uniform float uHdrGain;

        float hash21(float2 p) {
            p = fract(p * float2(127.1, 311.7) + uSeed * 13.37);
            p += dot(p, p + 34.53);
            return fract(p.x * p.y);
        }

        float valueNoise(float2 p) {
            float2 i = floor(p);
            float2 f = fract(p);
            float2 u = f * f * (3.0 - 2.0 * f);
            float a = hash21(i);
            float b = hash21(i + float2(1.0, 0.0));
            float c = hash21(i + float2(0.0, 1.0));
            float d = hash21(i + float2(1.0, 1.0));
            return mix(mix(a, b, u.x), mix(c, d, u.x), u.y);
        }

        float fbm(float2 p) {
            float v = 0.0;
            float a = 0.52;
            for (int i = 0; i < 4; i++) {
                v += a * valueNoise(p);
                p = p * 2.04 + float2(17.1, 31.7);
                a *= 0.48;
            }
            return v;
        }

        half4 main(float2 fragCoord) {
            float2 res = max(iResolution, float2(1.0, 1.0));
            float2 uv = fragCoord / res;
            half4 src = cardContent.eval(fragCoord);
            if (src.a <= 0.002) {
                return half4(0.0);
            }

            // Jagged organic burn field weighted slightly from corners/edges inward.
            float2 centered = (uv - 0.5) * 2.0;
            float edgeBias = length(centered * float2(0.92, 1.08)) * 0.42;
            float n = fbm(uv * float2(5.4, 3.2) + float2(uSeed * 2.7, uSeed * 1.3));
            float burnField = clamp(1.0 - (edgeBias + n * 0.72), 0.0, 1.0);

            float t = clamp(uProgress, 0.0, 1.0);
            float threshold = mix(-0.14, 1.16, t);
            float diff = burnField - threshold;

            if (diff < -0.025) {
                return half4(0.0);
            }

            // Molten blackbody lip: white-hot core -> gold -> ember orange -> deep crimson.
            float edgeBand = 0.095;
            float hot = smoothstep(edgeBand, 0.0, diff);
            float core = smoothstep(0.028, -0.006, diff);
            float ashMask = smoothstep(edgeBand * 1.9, edgeBand * 0.55, diff);

            float3 crimson = float3(0.58, 0.06, 0.02);
            float3 orange  = float3(1.00, 0.38, 0.04);
            float3 gold    = float3(1.00, 0.80, 0.24);
            float3 whiteHot = float3(1.00, 0.97, 0.86);

            float3 emberCol = mix(crimson, orange, smoothstep(0.10, 0.52, hot));
            emberCol = mix(emberCol, gold, smoothstep(0.52, 0.86, hot));
            emberCol = mix(emberCol, whiteHot, core);

            float3 baseRgb = float3(src.rgb) / max(float(src.a), 0.001);
            float3 charred = baseRgb * float3(0.22, 0.14, 0.12);
            float3 rgb = mix(baseRgb, charred, ashMask * 0.85);
            rgb = mix(rgb, emberCol * max(1.0, uHdrGain), clamp(hot * 1.12, 0.0, 1.0));

            float alpha = float(src.a) * smoothstep(-0.025, 0.018, diff);
            float maxOut = max(1.0, uHdrGain);
            rgb = clamp(rgb, 0.0, maxOut);
            return half4(half3(rgb * alpha), half(alpha));
        }
    """

    /**
     * Full-screen SDR Breathing Focus Orb nebula designed for both mobile Focus tab
     * and round OLED Wear OS Focus page. Blends harmoniously over Aurora backdrop.
     */
    const val BREATHING_FOCUS_ORB_AGSL = """
        uniform float2 iResolution;
        uniform float iTime;
        uniform float uBreath;
        uniform float3 uPrimaryCol;
        uniform float3 uSecondaryCol;
        uniform float3 uTertiaryCol;
        uniform float uIntensity;
        uniform float uOvertimeMix;
        uniform float uIsDark;

        float hash21(float2 p) {
            p = fract(p * float2(123.34, 456.21));
            p += dot(p, p + 45.32);
            return fract(p.x * p.y);
        }

        half4 main(float2 fragCoord) {
            float2 res = max(iResolution, float2(1.0, 1.0));
            float2 uv = fragCoord / res;
            float aspect = res.x / max(res.y, 1.0);
            float2 p = float2((uv.x - 0.5) * aspect, uv.y - 0.44);

            // Organic breathing lobes drifting gently with zero harsh flashing.
            float b = clamp(uBreath, 0.0, 1.0);
            float radius = mix(0.42, 0.62, b);
            float2 wobble1 = float2(sin(iTime * 0.34), cos(iTime * 0.27)) * 0.07;
            float2 wobble2 = float2(cos(iTime * 0.25 + 1.4), sin(iTime * 0.31 + 0.8)) * 0.085;

            float dMain = length(p - wobble1) / radius;
            float dSub  = length(p - wobble2) / (radius * 0.90);
            float dRing = abs(length(p) - mix(0.44, 0.56, b));

            float orbCore = exp(-dMain * dMain * 2.15);
            float orbFilament = exp(-dSub * dSub * 3.10) * 0.72;
            float haloRing = exp(-dRing * dRing * 18.0) * (0.28 + 0.45 * uOvertimeMix);

            float3 col = uPrimaryCol * orbCore * 0.78
                       + uSecondaryCol * orbFilament * 0.68
                       + uTertiaryCol * haloRing;

            // Gentle overtime amber-coral perimeter cue when timer runs past zero.
            if (uOvertimeMix > 0.01) {
                float2 edge = (uv - 0.5) * 2.0;
                float edgeGlow = smoothstep(0.35, 1.15, length(edge));
                float3 amberCoral = float3(0.98, 0.48, 0.26);
                col += amberCoral * edgeGlow * (0.18 + 0.14 * b) * uOvertimeMix;
            }

            // Radial outer edge falloff lets Aurora peek softly around outer corners.
            float2 edgeNorm = (uv - 0.5) * 2.0;
            float edgeFalloff = mix(1.0 - smoothstep(0.42, 1.38, length(edgeNorm)), 1.0, uOvertimeMix * 0.45);
            float baseGain = mix(0.34, 0.52, uIsDark) * uIntensity;
            float lum = max(col.r, max(col.g, col.b));
            float alpha = clamp((lum * 0.82 + haloRing * 0.32) * edgeFalloff * baseGain, 0.0, 0.72);

            float dither = (hash21(fragCoord + iTime * 11.0) - 0.5) / 255.0;
            col = clamp(col + dither, 0.0, 1.0);
            return half4(half3(col * alpha), half(alpha));
        }
    """

    /**
     * Lightweight SDF rounded-rect edge refraction shader chained after a subtle blur
     * for Liquid Glass pills, FABs, sheets, and Wear edge bands.
     */
    const val LIQUID_GLASS_EDGE_AGSL = """
        uniform shader content;
        uniform float2 iResolution;
        uniform float uCornerRadiusPx;
        uniform float uRimWidthPx;
        uniform float uRefractionPx;

        float roundedRectSdf(float2 p, float2 halfSize, float r) {
            float2 q = abs(p) - halfSize + r;
            return min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - r;
        }

        half4 main(float2 fragCoord) {
            float2 res = max(iResolution, float2(1.0, 1.0));
            float2 halfSize = res * 0.5;
            float2 p = fragCoord - halfSize;
            float r = clamp(uCornerRadiusPx, 1.0, min(halfSize.x, halfSize.y));
            float d = roundedRectSdf(p, halfSize, r);

            // Compute inward SDF normal using symmetric finite differences.
            float eps = 1.5;
            float dx = roundedRectSdf(p + float2(eps, 0.0), halfSize, r) - roundedRectSdf(p - float2(eps, 0.0), halfSize, r);
            float dy = roundedRectSdf(p + float2(0.0, eps), halfSize, r) - roundedRectSdf(p - float2(0.0, eps), halfSize, r);
            float2 n = normalize(float2(dx, dy) + float2(0.0001, 0.0));

            float rimMask = smoothstep(-uRimWidthPx, 0.0, d);
            float lensShift = rimMask * rimMask * uRefractionPx;
            float2 sampleCoord = clamp(fragCoord - n * lensShift, float2(0.5), res - float2(0.5));
            half4 refracted = content.eval(sampleCoord);

            // Subtle Fresnel top-edge catchlight.
            float topLight = clamp(1.0 - (fragCoord.y / res.y) * 1.45, 0.0, 1.0);
            float glint = smoothstep(-uRimWidthPx * 0.38, 0.0, d) * (0.14 + 0.20 * topLight);
            half3 outRgb = clamp(refracted.rgb + half3(glint * refracted.a), half3(0.0), half3(1.0));
            return half4(outRgb, refracted.a);
        }
    """
}

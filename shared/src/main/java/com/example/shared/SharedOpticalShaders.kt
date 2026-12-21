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
 * 8-card auto-assigned material deck paired deterministically across the 4-color/font wallet palette:
 * - 0 (Lime + Bungee Inline)       -> [STEEL_LETTERS]
 * - 1 (Periwinkle + Pacifico)      -> [MEDALLION_DOME] (arrow-free holographic polar discs)
 * - 2 (Sky + Instrument Serif)     -> [PRISM_GLASS]
 * - 3 (Peach + Fraunces)           -> [PRISMATIC_STEEL]
 * - 4 (Lime + Bungee Inline)       -> [CHROMATIC_LETTERS] (rainbow letters, calm soft card sheen)
 * - 5 (Periwinkle + Pacifico)      -> [RADIAL_SUNBURST] (brushed vinyl/CD conical reflection)
 * - 6 (Sky + Instrument Serif)     -> [AURORA_SILK] (flowing pastel silk ribbons + edge glint)
 * - 7 (Peach + Fraunces)           -> [HALFTONE_SHIMMER] (geometric micro-dot shimmer wave)
 */
enum class SharedCardMaterial(
    val label: String,
    val hasSteelLetters: Boolean = false,
    val hasChromaticLetters: Boolean = false
) {
    STEEL_LETTERS("Steel letters", hasSteelLetters = true),
    MEDALLION_DOME("Medallion dome"),
    PRISM_GLASS("Prism glass"),
    PRISMATIC_STEEL("Prismatic steel", hasSteelLetters = true),
    CHROMATIC_LETTERS("Chromatic letters", hasChromaticLetters = true),
    RADIAL_SUNBURST("Radial sunburst"),
    AURORA_SILK("Aurora silk"),
    HALFTONE_SHIMMER("Halftone shimmer");

    companion object {
        fun forCardStyleIndex(styleIndex: Int): SharedCardMaterial {
            val normalized = ((styleIndex % entries.size) + entries.size) % entries.size
            return entries[normalized]
        }

        fun fromOverrideOrNull(raw: String?): SharedCardMaterial? {
            if (raw.isNullOrBlank()) return null
            return entries.firstOrNull { it.name == raw.trim() }
        }

        fun resolveForItem(cardFinishOverride: String?, styleIndex: Int): SharedCardMaterial =
            fromOverrideOrNull(cardFinishOverride) ?: forCardStyleIndex(styleIndex)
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
    const val EMBER_DISSOLVE_DURATION_MS = 1150
    const val WATCH_EMBER_DISSOLVE_DURATION_MS = 1200
    const val EMBER_DISSOLVE_REDUCED_MS = 220
    const val EMBER_DISSOLVE_HDR_HEADROOM = 2.15f
    const val EMBER_DISSOLVE_FLAME_HEADROOM_RATIO = 0.56f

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
 * All shaders avoid high-magnitude hash blowups so they stay seam-free on mobile and watch GPUs.
 */
object SharedOpticalShaders {

    /**
     * Dual-finish thin-film iridescent foil sheen:
     * - `uFinishMix = 0.0`: Subtle Pearlescent
     * - `uFinishMix = 1.0`: Vivid Prismatic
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

            float bandDist = abs(diag - dot(tilt, float2(0.32, 0.24)));
            float broadBand = exp(-bandDist * bandDist * mix(5.8, 7.6, uFinishMix));
            float crispBand = exp(-pow(bandDist / mix(0.11, 0.085, uFinishMix), 2.0));

            float3 pearl = cosinePalette(
                phase * 0.48 + 0.14,
                float3(0.92, 0.91, 0.94),
                float3(0.08, 0.07, 0.09),
                float3(0.85, 0.90, 0.95),
                float3(0.04, 0.16, 0.34)
            );

            float3 prism = cosinePalette(
                phase * 0.85 + 0.08,
                float3(0.76, 0.74, 0.84),
                float3(0.28, 0.25, 0.30),
                float3(1.0, 1.0, 1.0),
                float3(0.00, 0.33, 0.67)
            );

            float3 col = mix(pearl, prism, uFinishMix);
            float edgeX = min(uv.x, 1.0 - uv.x);
            float edgeY = min(uv.y, 1.0 - uv.y);
            float rim = smoothstep(0.065, 0.0, min(edgeX, edgeY));
            float rimTilt = 0.45 + 0.55 * clamp(dot(normalize(p + 0.0001), tilt + float2(-0.3, -0.5)), 0.0, 1.0);

            float spec = broadBand * mix(0.68, 0.82, uFinishMix) + crispBand * mix(0.36, 0.48, uFinishMix);
            float3 finalRgb = col * spec + mix(float3(1.0, 0.99, 0.97), col, 0.45 * uFinishMix) * rim * rimTilt * 0.55;

            float baseAlpha = mix(0.22, 0.30, uFinishMix) * mix(1.0, 0.86, uIsDark);
            float alpha = clamp((spec * baseAlpha + rim * rimTilt * 0.24) * uStrength, 0.0, 0.48);
            finalRgb = clamp(finalRgb, 0.0, 1.0);
            return half4(half3(finalRgb * alpha), half(alpha));
        }
    """

    /**
     * Arrow-free holographic medallion dome: concentric polar arcs of clean glowing discs
     * with soft specular bevels shifting smoothly across mint, aqua, periwinkle, peach, and rose.
     */
    const val MEDALLION_DOME_AGSL = """
        uniform float2 iResolution;
        uniform float2 iTilt;
        uniform float uStrength;
        uniform float uIsDark;

        float3 domePalette(float t) {
            float3 a = float3(0.77, 0.81, 0.89);
            float3 b = float3(0.23, 0.21, 0.24);
            float3 c = float3(1.0, 1.0, 1.0);
            float3 d = float3(0.06, 0.35, 0.65);
            return a + b * cos(6.2831853 * (c * t + d));
        }

        half4 main(float2 fragCoord) {
            float2 res = max(iResolution, float2(1.0, 1.0));
            float2 uv = fragCoord / res;
            float aspect = res.x / max(res.y, 1.0);
            float2 tilt = clamp(iTilt, float2(-1.0), float2(1.0));

            float2 p = float2((uv.x - 0.68) * aspect, uv.y - 0.52);
            float r = length(p);
            float ang = atan(p.y, p.x);

            float ringFreq = 11.5;
            float ringId = floor(r * ringFreq);
            float ringFrac = fract(r * ringFreq) - 0.5;
            float segCount = max(10.0, floor(6.2831853 * max(ringId + 1.0, 1.0) * 1.15));
            float segAngle = (ang + 3.14159265) / 6.2831853 * segCount;
            float segFrac = fract(segAngle) - 0.5;

            float2 cellUv = float2(segFrac, ringFrac);
            float discDist = length(cellUv);
            // Clean tactile orb disc with subtle inner ring gleam — zero directional arrows.
            float discBody = smoothstep(0.37, 0.23, discDist);
            float innerHighlight = smoothstep(0.21, 0.0, length(cellUv - float2(-0.08, -0.09)));
            float discRim = smoothstep(0.34, 0.26, discDist) - smoothstep(0.25, 0.19, discDist);

            float phase = r * 1.35 + dot(tilt, float2(0.85, 0.55)) + ang * 0.22;
            float3 col = domePalette(phase);
            float domeMask = smoothstep(0.96, 0.08, r);
            float spec = smoothstep(0.56, 0.0, abs(dot(p, normalize(float2(0.7, 0.5) + tilt * 0.5)) - dot(tilt, float2(0.25, 0.2))));

            float detail = discBody * (0.58 + 0.34 * innerHighlight + 0.28 * discRim);
            float alpha = clamp((detail * (0.30 + 0.30 * spec) + spec * 0.10) * domeMask * mix(1.0, 0.88, uIsDark) * uStrength, 0.0, 0.50);
            float3 outRgb = clamp(col * (0.88 + 0.26 * innerHighlight + 0.20 * spec), 0.0, 1.0);
            return half4(half3(outRgb * alpha), half(alpha));
        }
    """

    /**
     * Translucent prism glass catchlight: narrow crisp white core beam with restrained
     * rainbow edge dispersion fringes.
     */
    const val PRISM_GLASS_AGSL = """
        uniform float2 iResolution;
        uniform float2 iTilt;
        uniform float uStrength;
        uniform float uIsDark;

        half4 main(float2 fragCoord) {
            float2 res = max(iResolution, float2(1.0, 1.0));
            float2 uv = fragCoord / res;
            float aspect = res.x / max(res.y, 1.0);
            float2 p = float2((uv.x - 0.5) * aspect, uv.y - 0.5);
            float2 tilt = clamp(iTilt, float2(-1.0), float2(1.0));

            float2 dir = normalize(float2(0.68, -0.73) + tilt * 0.35);
            float centerShift = dot(tilt, float2(0.32, 0.22));
            float d = dot(p, dir) - centerShift;

            float beamCore = exp(-pow(d / 0.055, 2.0));
            float fringeCool = exp(-pow((d + 0.055) / 0.048, 2.0));
            float fringeWarm = exp(-pow((d - 0.055) / 0.048, 2.0));

            float3 col = float3(1.0, 0.99, 0.98) * beamCore * 0.92
                       + float3(0.56, 0.84, 1.0) * fringeCool * 0.62
                       + float3(1.0, 0.72, 0.62) * fringeWarm * 0.54;

            float edgeX = min(uv.x, 1.0 - uv.x);
            float edgeY = min(uv.y, 1.0 - uv.y);
            float rim = smoothstep(0.055, 0.0, min(edgeX, edgeY));
            col += float3(0.92, 0.96, 1.0) * rim * 0.42;

            float alpha = clamp((beamCore * 0.26 + (fringeCool + fringeWarm) * 0.16 + rim * 0.22) * mix(1.0, 0.88, uIsDark) * uStrength, 0.0, 0.46);
            col = clamp(col, 0.0, 1.0);
            return half4(half3(col * alpha), half(alpha));
        }
    """

    /**
     * Ultra-calm whisper sheen for the CHROMATIC_LETTERS card so the rainbow watermark
     * typography steals the spotlight cleanly.
     */
    const val SOFT_SATIN_AGSL = """
        uniform float2 iResolution;
        uniform float2 iTilt;
        uniform float uStrength;
        uniform float uIsDark;

        half4 main(float2 fragCoord) {
            float2 res = max(iResolution, float2(1.0, 1.0));
            float2 uv = fragCoord / res;
            float2 tilt = clamp(iTilt, float2(-1.0), float2(1.0));

            float diag = (uv.x * 0.75 + uv.y * 0.55) - (0.65 + dot(tilt, float2(0.24, 0.18)));
            float sheen = exp(-diag * diag * 12.0);
            float edge = smoothstep(0.06, 0.0, min(min(uv.x, 1.0 - uv.x), min(uv.y, 1.0 - uv.y)));
            float3 col = mix(float3(1.0, 0.99, 0.97), float3(0.94, 0.96, 1.0), uv.x);
            float alpha = clamp((sheen * 0.13 + edge * 0.11) * mix(1.0, 0.85, uIsDark) * uStrength, 0.0, 0.24);
            return half4(half3(col * alpha), half(alpha));
        }
    """

    /**
     * Brushed radial sunburst vinyl/CD conical sheen rotating smoothly with tilt.
     */
    const val RADIAL_SUNBURST_AGSL = """
        uniform float2 iResolution;
        uniform float2 iTilt;
        uniform float uStrength;
        uniform float uIsDark;

        float3 cdPalette(float t) {
            return float3(0.84, 0.84, 0.88) + float3(0.16, 0.15, 0.18) * cos(6.2831853 * (t + float3(0.0, 0.33, 0.67)));
        }

        half4 main(float2 fragCoord) {
            float2 res = max(iResolution, float2(1.0, 1.0));
            float2 uv = fragCoord / res;
            float aspect = res.x / max(res.y, 1.0);
            float2 tilt = clamp(iTilt, float2(-1.0), float2(1.0));

            float2 center = float2(0.72 + tilt.x * 0.06, 0.54 + tilt.y * 0.06);
            float2 p = float2((uv.x - center.x) * aspect, uv.y - center.y);
            float r = length(p);
            float ang = atan(p.y, p.x);

            float tiltAngle = dot(tilt, float2(1.3, 0.9));
            // Classic brushed CD two-lobe opposing conical specular reflection.
            float lobe = pow(abs(cos(ang * 2.0 + tiltAngle)), 4.2);
            float microGroove = 0.82 + 0.18 * sin(r * 130.0);
            float softRing = smoothstep(0.06, 0.22, r) * (1.0 - smoothstep(0.82, 1.32, r) * 0.45);

            float3 col = cdPalette(ang * 0.3183 + tiltAngle * 0.18 + r * 0.35);
            float edge = smoothstep(0.055, 0.0, min(min(uv.x, 1.0 - uv.x), min(uv.y, 1.0 - uv.y)));
            float alpha = clamp((lobe * microGroove * softRing * 0.30 + edge * 0.14) * mix(1.0, 0.86, uIsDark) * uStrength, 0.0, 0.44);
            return half4(half3(clamp(col, 0.0, 1.0) * alpha), half(alpha));
        }
    """

    /**
     * Flowing translucent pastel aurora silk ribbons with delicate metallic edge glint.
     */
    const val AURORA_SILK_AGSL = """
        uniform float2 iResolution;
        uniform float2 iTilt;
        uniform float uStrength;
        uniform float uIsDark;

        half4 main(float2 fragCoord) {
            float2 res = max(iResolution, float2(1.0, 1.0));
            float2 uv = fragCoord / res;
            float2 tilt = clamp(iTilt, float2(-1.0), float2(1.0));

            float wave1 = sin(uv.x * 4.4 + tilt.x * 1.45 + 0.4) * 0.16 + 0.36;
            float wave2 = sin(uv.x * 3.6 - tilt.y * 1.25 + 2.1) * 0.18 + 0.64;
            float ribbon1 = exp(-pow((uv.y - wave1) / 0.15, 2.0));
            float ribbon2 = exp(-pow((uv.y - wave2) / 0.17, 2.0));

            float3 silkA = mix(float3(0.58, 0.90, 0.98), float3(0.84, 0.72, 1.0), uv.x);
            float3 silkB = mix(float3(1.0, 0.78, 0.86), float3(0.68, 0.96, 0.84), uv.x);
            float3 col = silkA * ribbon1 + silkB * ribbon2 * 0.85;

            float edge = smoothstep(0.05, 0.0, min(min(uv.x, 1.0 - uv.x), min(uv.y, 1.0 - uv.y)));
            col += float3(1.0, 0.99, 1.0) * edge * 0.40;
            float alpha = clamp((ribbon1 * 0.24 + ribbon2 * 0.20 + edge * 0.18) * mix(1.0, 0.88, uIsDark) * uStrength, 0.0, 0.42);
            return half4(half3(clamp(col, 0.0, 1.0) * alpha), half(alpha));
        }
    """

    /**
     * Subtle geometric halftone dot shimmer catching traveling diagonal sheen waves.
     */
    const val HALFTONE_SHIMMER_AGSL = """
        uniform float2 iResolution;
        uniform float2 iTilt;
        uniform float uStrength;
        uniform float uIsDark;

        half4 main(float2 fragCoord) {
            float2 res = max(iResolution, float2(1.0, 1.0));
            float2 uv = fragCoord / res;
            float aspect = res.x / max(res.y, 1.0);
            float2 tilt = clamp(iTilt, float2(-1.0), float2(1.0));

            // Rotated fine micro-dot lattice.
            float2 p = float2((uv.x - 0.5) * aspect, uv.y - 0.5);
            float cs = 0.7071;
            float2 rp = float2(p.x * cs - p.y * cs, p.x * cs + p.y * cs);
            float2 grid = fract(rp * 22.0) - 0.5;
            float wave = exp(-pow((uv.x * 0.82 + uv.y * 0.58 - (0.70 + dot(tilt, float2(0.32, 0.24)))) / 0.22, 2.0));
            float dotRadius = mix(0.14, 0.30, wave);
            float dotMask = smoothstep(dotRadius + 0.05, dotRadius - 0.05, length(grid));

            float3 col = mix(float3(0.95, 0.88, 0.99), float3(0.99, 0.97, 0.92), wave);
            float alpha = clamp(dotMask * (0.09 + wave * 0.26) * mix(1.0, 0.88, uIsDark) * uStrength, 0.0, 0.36);
            return half4(half3(col * alpha), half(alpha));
        }
    """

    /**
     * Subtle app-wide non-distorting prism halo/sweep shader:
     * - `uMode = 0.0`: Focus phase-shift halo ring expanding gently around center.
     * - `uMode = 1.0`: Top-edge sync/refresh completion shimmer sweep.
     */
    const val PRISM_HALO_AGSL = """
        uniform float2 iResolution;
        uniform float uProgress;
        uniform float uStrength;
        uniform float uMode;

        half4 main(float2 fragCoord) {
            float2 res = max(iResolution, float2(1.0, 1.0));
            float2 uv = fragCoord / res;
            float p = clamp(uProgress, 0.0, 1.0);
            float fade = sin(p * 3.14159265);

            if (uMode > 0.5) {
                float sweepX = mix(-0.22, 1.22, p);
                float dx = uv.x - sweepX;
                float topMask = exp(-uv.y * 8.5);
                float core = exp(-pow(dx / 0.065, 2.0));
                float cool = exp(-pow((dx + 0.055) / 0.055, 2.0));
                float warm = exp(-pow((dx - 0.055) / 0.055, 2.0));
                float3 col = float3(1.0) * core + float3(0.58, 0.84, 1.0) * cool * 0.65 + float3(1.0, 0.74, 0.66) * warm * 0.55;
                float alpha = clamp((core * 0.42 + (cool + warm) * 0.22) * topMask * fade * uStrength, 0.0, 0.55);
                return half4(half3(clamp(col, 0.0, 1.0) * alpha), half(alpha));
            } else {
                float aspect = res.x / max(res.y, 1.0);
                float2 q = float2((uv.x - 0.5) * aspect, uv.y - 0.5);
                float r = length(q);
                float targetR = mix(0.08, 0.88, p);
                float dr = r - targetR;
                float core = exp(-pow(dr / 0.042, 2.0));
                float cool = exp(-pow((dr + 0.032) / 0.036, 2.0));
                float warm = exp(-pow((dr - 0.032) / 0.036, 2.0));
                float3 col = float3(1.0) * core + float3(0.60, 0.86, 1.0) * cool * 0.60 + float3(1.0, 0.76, 0.66) * warm * 0.52;
                float alpha = clamp((core * 0.34 + (cool + warm) * 0.18) * fade * uStrength, 0.0, 0.46);
                return half4(half3(clamp(col, 0.0, 1.0) * alpha), half(alpha));
            }
        }
    """

    /**
     * Precision-safe, seam-free swirling ember & flame dissolve shader.
     * - Zero grid-based `floor`/`hash` discontinuities (smooth trigonometric turbulence works identically
     *   across Adreno, Mali, and PowerVR GPUs).
     * - 100% transparent background everywhere outside remaining card pixels and active flames.
     * - Natural soft taper on left, right, top, and bottom so flames never float with a flat bottom seam.
     */
    const val EMBER_DISSOLVE_AGSL = """
        uniform shader cardContent;
        uniform float2 iResolution;
        uniform float uProgress;
        uniform float uSeed;
        uniform float uHdrGain;
        uniform float uCardTopUv;

        float smoothTurb(float2 p, float phase) {
            float v = 0.0;
            v += 0.42 * sin(p.x * 1.15 + phase + 0.65 * sin(p.y * 1.35 - phase * 0.7));
            v += 0.28 * cos(p.y * 1.85 + phase * 1.25 + 0.55 * cos(p.x * 2.15 + phase * 0.6));
            v += 0.18 * sin((p.x + p.y) * 2.65 - phase * 1.45);
            v += 0.12 * cos((p.x * 1.9 - p.y * 2.4) + phase * 1.9);
            return clamp(v * 0.5 + 0.5, 0.0, 1.0);
        }

        half4 main(float2 fragCoord) {
            float2 res = max(iResolution, float2(1.0, 1.0));
            float2 uv = fragCoord / res;
            float t = clamp(uProgress, 0.0, 1.0);
            float cardTop = clamp(uCardTopUv, 0.0, 0.72);
            float cardSpan = max(1.0 - cardTop, 0.25);
            float cardV = (uv.y - cardTop) / cardSpan;

            float seedPhase = fract(uSeed * 0.017) * 6.2831853;
            float rise = t * 3.8;

            // Smooth swirling flame field advecting upward with zero blocky artifacts.
            float2 p = float2((uv.x - 0.5) * 6.2, uv.y * 5.2 + rise * 0.85);
            float warpX = smoothTurb(p * 0.85 + float2(1.7, 0.4), seedPhase + rise * 0.9);
            float warpY = smoothTurb(p * 0.92 + float2(-2.1, 1.3), seedPhase + rise * 1.1);
            float2 q = p + float2((warpX - 0.5) * 1.75, (warpY - 0.5) * 1.25);
            float flameNoise = smoothTurb(q * 1.28, seedPhase + rise * 1.35);
            float detail = smoothTurb(q * 2.45 + float2(warpY, -warpX), seedPhase + rise * 2.1);

            half4 src = cardContent.eval(fragCoord);

            // Organic inward-and-upward burn front curving smoothly across card width.
            float edgeX = abs(uv.x - 0.5) * 2.0;
            float edgeTaper = 1.0 - smoothstep(0.55, 1.0, edgeX);
            float burnLine = mix(1.08, -0.22, smoothstep(0.0, 0.90, t));
            float distort = (flameNoise - 0.5) * 0.34 + (detail - 0.5) * 0.14;
            float burnCoord = cardV + distort - edgeX * edgeX * 0.16;
            float distFromFront = burnCoord - burnLine;

            // Tapered flame ribbon that narrows cleanly upward & disappears gracefully at bottom and sides.
            float activeWindow = smoothstep(0.0, 0.14, t) * (1.0 - smoothstep(0.70, 1.0, t));
            float topMask = smoothstep(0.02, 0.28, uv.y);
            float sideMask = smoothstep(0.0, 0.14, uv.x) * smoothstep(1.0, 0.86, uv.x);
            float belowFade = smoothstep(0.18, -0.02, distFromFront);
            float aboveFade = smoothstep(-0.56, -0.02, distFromFront);
            float ribbonEnv = belowFade * aboveFade * edgeTaper * 0.92 + exp(-pow(distFromFront / 0.13, 2.0)) * 0.65;

            float tongueMask = smoothstep(0.30, 0.86, flameNoise * 0.68 + detail * 0.44);
            float flameAlpha = clamp(ribbonEnv * tongueMask * activeWindow * topMask * sideMask, 0.0, 0.95);

            // Warm blackbody palette: ember crimson -> tangerine -> gold -> soft white core.
            float heat = clamp(flameAlpha * 0.95 + exp(-pow(distFromFront / 0.07, 2.0)) * 0.35, 0.0, 1.0);
            float3 crimson  = float3(0.68, 0.10, 0.02);
            float3 orange   = float3(1.00, 0.40, 0.05);
            float3 gold     = float3(1.00, 0.80, 0.22);
            float3 whiteHot = float3(1.00, 0.96, 0.84);
            float3 fireCol = mix(crimson, orange, smoothstep(0.06, 0.42, heat));
            fireCol = mix(fireCol, gold, smoothstep(0.42, 0.76, heat));
            fireCol = mix(fireCol, whiteHot, smoothstep(0.76, 0.98, heat));

            float maxOut = max(1.0, uHdrGain);
            float3 fireOut = fireCol * maxOut;

            // Outside the card silhouette: emit pure flame only, zero dark background box!
            if (src.a <= 0.004) {
                if (flameAlpha <= 0.008) return half4(0.0);
                float3 outF = clamp(fireOut * flameAlpha, 0.0, maxOut);
                return half4(half3(outF), half(flameAlpha));
            }

            // Remaining card pixels dissolve cleanly with a thin warm singed lip (no smoky dark slab).
            float cardStay = smoothstep(0.05, -0.09, distFromFront);
            float cardAlpha = float(src.a) * cardStay * (1.0 - smoothstep(0.76, 0.96, t));
            float3 baseRgb = float3(src.rgb) / max(float(src.a), 0.001);
            float singeMask = smoothstep(-0.10, 0.03, distFromFront) * activeWindow;
            float3 singed = mix(baseRgb, float3(0.95, 0.42, 0.10), singeMask * 0.55);

            float lipGlow = exp(-pow(distFromFront / 0.055, 2.0)) * activeWindow * float(src.a) * sideMask;
            float3 outRgb = singed * cardAlpha + fireOut * clamp(flameAlpha + lipGlow * 0.65, 0.0, 1.0);
            float outA = clamp(max(cardAlpha, max(flameAlpha, lipGlow * 0.65)), 0.0, 1.0);
            outRgb = clamp(outRgb, 0.0, maxOut * max(outA, 0.001));
            return half4(half3(outRgb), half(outA));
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

        half4 main(float2 fragCoord) {
            float2 res = max(iResolution, float2(1.0, 1.0));
            float2 uv = fragCoord / res;
            float aspect = res.x / max(res.y, 1.0);
            float2 p = float2((uv.x - 0.5) * aspect, uv.y - 0.44);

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

            if (uOvertimeMix > 0.01) {
                float2 edge = (uv - 0.5) * 2.0;
                float edgeGlow = smoothstep(0.35, 1.15, length(edge));
                float3 amberCoral = float3(0.98, 0.48, 0.26);
                col += amberCoral * edgeGlow * (0.18 + 0.14 * b) * uOvertimeMix;
            }

            float2 edgeNorm = (uv - 0.5) * 2.0;
            float edgeFalloff = mix(1.0 - smoothstep(0.42, 1.38, length(edgeNorm)), 1.0, uOvertimeMix * 0.45);
            float baseGain = mix(0.34, 0.52, uIsDark) * uIntensity;
            float lum = max(col.r, max(col.g, col.b));
            float alpha = clamp((lum * 0.82 + haloRing * 0.32) * edgeFalloff * baseGain, 0.0, 0.72);
            return half4(half3(clamp(col, 0.0, 1.0) * alpha), half(alpha));
        }
    """
}

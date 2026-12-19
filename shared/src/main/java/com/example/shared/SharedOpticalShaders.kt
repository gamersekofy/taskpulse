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
 * 4-card auto-assigned material deck paired with the 4-card wallet style index:
 * - Card 0 (Lime + Bungee Inline)       -> [STEEL_LETTERS]
 * - Card 1 (Periwinkle + Pacifico)      -> [MEDALLION_DOME]
 * - Card 2 (Sky + Instrument Serif)     -> [PRISM_GLASS]
 * - Card 3 (Peach + Fraunces)           -> [PRISMATIC_STEEL]
 */
enum class SharedCardMaterial(val label: String, val hasSteelLetters: Boolean) {
    STEEL_LETTERS("Steel letters", true),
    MEDALLION_DOME("Medallion dome", false),
    PRISM_GLASS("Prism glass", false),
    PRISMATIC_STEEL("Prismatic steel", true);

    companion object {
        fun forCardStyleIndex(styleIndex: Int): SharedCardMaterial {
            val normalized = ((styleIndex % 4) + 4) % 4
            return when (normalized) {
                0 -> STEEL_LETTERS
                1 -> MEDALLION_DOME
                2 -> PRISM_GLASS
                else -> PRISMATIC_STEEL
            }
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
    const val EMBER_DISSOLVE_DURATION_MS = 1450
    const val WATCH_EMBER_DISSOLVE_DURATION_MS = 1750
    const val EMBER_DISSOLVE_REDUCED_MS = 220
    const val EMBER_DISSOLVE_HDR_HEADROOM = 2.4f
    const val EMBER_DISSOLVE_FLAME_HEADROOM_RATIO = 0.48f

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
     * Apple Cash-inspired holographic medallion dome:
     * concentric polar arcs of circular discs with tiny directional micro-arrows (`↗`)
     * shifting across mint / aqua / periwinkle / lavender / peach / rose-gold on tilt.
     */
    const val MEDALLION_DOME_AGSL = """
        uniform float2 iResolution;
        uniform float2 iTilt;
        uniform float uStrength;
        uniform float uIsDark;

        float3 domePalette(float t) {
            float3 a = float3(0.76, 0.80, 0.88);
            float3 b = float3(0.24, 0.22, 0.24);
            float3 c = float3(1.0, 1.0, 1.0);
            float3 d = float3(0.08, 0.36, 0.64);
            return a + b * cos(6.2831853 * (c * t + d));
        }

        half4 main(float2 fragCoord) {
            float2 res = max(iResolution, float2(1.0, 1.0));
            float2 uv = fragCoord / res;
            float aspect = res.x / max(res.y, 1.0);
            float2 tilt = clamp(iTilt, float2(-1.0), float2(1.0));

            // Dome origin tucked cleanly toward the right-center with soft radial falloff.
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
            float disc = smoothstep(0.38, 0.24, discDist);

            // Micro directional arrow/chevron inside each disc pointing diagonally outward.
            float rot = ang + 0.785;
            float cs = cos(rot);
            float sn = sin(rot);
            float2 ap = float2(cellUv.x * cs + cellUv.y * sn, -cellUv.x * sn + cellUv.y * cs);
            float arrowShaft = smoothstep(0.06, 0.015, abs(ap.y)) * smoothstep(0.20, 0.05, abs(ap.x));
            float arrowHead = smoothstep(0.06, 0.015, abs(abs(ap.y) - (0.14 - ap.x) * 0.85)) *
                              step(0.0, ap.x) * step(ap.x, 0.16);
            float microArrow = max(arrowShaft * 0.45, arrowHead);

            float phase = r * 1.35 + dot(tilt, float2(0.85, 0.55)) + ang * 0.22;
            float3 col = domePalette(phase);
            float domeMask = smoothstep(0.95, 0.08, r);
            float spec = smoothstep(0.55, 0.0, abs(dot(p, normalize(float2(0.7, 0.5) + tilt * 0.5)) - dot(tilt, float2(0.25, 0.2))));

            float detail = disc * (0.42 + 0.58 * microArrow);
            float alpha = clamp((detail * (0.28 + 0.34 * spec) + spec * 0.12) * domeMask * mix(1.0, 0.88, uIsDark) * uStrength, 0.0, 0.52);
            float3 outRgb = clamp(col * (0.88 + 0.24 * microArrow + 0.22 * spec), 0.0, 1.0);
            return half4(half3(outRgb * alpha), half(alpha));
        }
    """

    /**
     * Translucent prism glass catchlight: narrow crisp white core beam with restrained
     * rainbow edge dispersion fringes echoing the NFC ripple aesthetic.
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
     * Domain-warped swirling upward-advecting flame dissolve shader.
     * Supports expanded top headroom via `uCardTopUv` so licking flames rise naturally
     * above the card bounds without flat clipping.
     */
    const val EMBER_DISSOLVE_AGSL = """
        uniform shader cardContent;
        uniform float2 iResolution;
        uniform float uProgress;
        uniform float uSeed;
        uniform float uHdrGain;
        uniform float uCardTopUv;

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
                p = p * 2.06 + float2(13.7, 29.3);
                a *= 0.48;
            }
            return v;
        }

        half4 main(float2 fragCoord) {
            float2 res = max(iResolution, float2(1.0, 1.0));
            float2 uv = fragCoord / res;
            float t = clamp(uProgress, 0.0, 1.0);
            float cardTop = clamp(uCardTopUv, 0.0, 0.72);
            float cardSpan = max(1.0 - cardTop, 0.25);
            float cardV = (uv.y - cardTop) / cardSpan;

            // Domain-warped upward swirl field.
            float rise = t * 2.6;
            float2 warpQ = float2(
                fbm(float2(uv.x * 4.5 + uSeed, uv.y * 3.8 + rise * 1.15)),
                fbm(float2(uv.x * 4.2 + 5.1, uv.y * 3.6 + rise * 1.35))
            );
            float2 swirlUv = float2(
                uv.x + (warpQ.x - 0.5) * 0.16,
                uv.y + (warpQ.y - 0.5) * 0.12 + rise * 0.24
            );
            float turb = fbm(swirlUv * float2(6.4, 4.8) + float2(0.0, rise * 1.8));
            float fineTurb = valueNoise(swirlUv * float2(14.0, 11.0) + float2(warpQ.x * 3.0, rise * 3.1));

            half4 src = cardContent.eval(fragCoord);

            // Card burn front sweeps organically upward from bottom & outer edges.
            float edgeX = abs(uv.x - 0.5) * 2.0;
            float burnHeight = mix(1.22, -0.28, smoothstep(0.0, 0.94, t));
            float burnCoord = cardV + (turb - 0.5) * 0.42 - edgeX * 0.12;
            float burnDiff = burnCoord - burnHeight;

            // Rising volumetric flame tongues above the active burn front (into headroom!).
            float flameEnv = exp(-pow((burnCoord - (burnHeight - 0.08)) / 0.24, 2.0)) *
                             smoothstep(0.02, 0.18, t) * (1.0 - smoothstep(0.76, 1.0, t));
            float tongue = smoothstep(0.32, 0.84, turb * 0.72 + fineTurb * 0.44);
            float xMargin = smoothstep(0.0, 0.08, uv.x) * smoothstep(1.0, 0.92, uv.x);
            float flameAlpha = clamp(flameEnv * tongue * xMargin * 1.25, 0.0, 1.0);

            // Blackbody fire palette: deep crimson -> blazing orange -> gold -> white-hot core.
            float heat = clamp(flameAlpha * 0.92 + smoothstep(0.08, -0.02, abs(burnDiff)) * 0.42, 0.0, 1.0);
            float3 crimson  = float3(0.64, 0.07, 0.01);
            float3 orange   = float3(1.00, 0.39, 0.05);
            float3 gold     = float3(1.00, 0.82, 0.24);
            float3 whiteHot = float3(1.00, 0.97, 0.88);
            float3 fireCol = mix(crimson, orange, smoothstep(0.08, 0.45, heat));
            fireCol = mix(fireCol, gold, smoothstep(0.45, 0.78, heat));
            fireCol = mix(fireCol, whiteHot, smoothstep(0.78, 0.98, heat));

            float maxOut = max(1.0, uHdrGain);
            float3 fireOut = fireCol * maxOut;

            if (src.a <= 0.002) {
                if (flameAlpha <= 0.005) return half4(0.0);
                float3 outF = clamp(fireOut * flameAlpha, 0.0, maxOut);
                return half4(half3(outF), half(flameAlpha));
            }

            float cardAlpha = float(src.a) * smoothstep(0.04, -0.09, burnDiff);
            float3 baseRgb = float3(src.rgb) / max(float(src.a), 0.001);
            float charMask = smoothstep(-0.14, 0.01, burnDiff);
            float3 charred = baseRgb * float3(0.28, 0.14, 0.10);
            float3 cardCol = mix(baseRgb, charred, charMask * 0.80);

            float lipGlow = smoothstep(0.10, 0.0, abs(burnDiff)) * (1.0 - smoothstep(0.84, 1.0, t));
            float3 compRgb = cardCol * cardAlpha + fireOut * clamp(flameAlpha * 0.95 + lipGlow * 0.85, 0.0, 1.0);
            float outA = clamp(max(cardAlpha, flameAlpha), 0.0, 1.0);
            compRgb = clamp(compRgb, 0.0, maxOut * max(outA, 0.001));
            return half4(half3(compRgb), half(outA));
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
}

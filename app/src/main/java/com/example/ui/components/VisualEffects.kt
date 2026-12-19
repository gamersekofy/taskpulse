package com.example.ui.components

import android.database.ContentObserver
import android.graphics.RuntimeShader
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.settings.NfcRippleOrigin
import com.example.settings.SpotlightBeamStyle
import com.example.shared.SharedTaskDeletionEffect
import com.example.ui.theme.LocalIsDarkTheme
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

@Immutable
data class VisualEffectsConfig(
    val auroraBackdrop: Boolean = true,
    val confettiAndSparks: Boolean = true,
    val glowProgressRings: Boolean = true,
    val shimmerLoading: Boolean = true,
    val cardTilt3d: Boolean = true,
    val reducedMotion: Boolean = false,
    val spotlightBeamStyle: SpotlightBeamStyle = SpotlightBeamStyle.BLINDING,
    val hdrEffectsEnabled: Boolean = true,
    val nfcRippleOrigin: NfcRippleOrigin = NfcRippleOrigin.TOP_EDGE,
    val liquidGlassEdges: Boolean = false,
    val iridescentFoil: Boolean = false,
    val taskDeletionEffect: SharedTaskDeletionEffect = SharedTaskDeletionEffect.SPARKS,
    val breathingFocusOrb: Boolean = false,
    val windowBackdropBlur: Boolean = false
)

val LocalVisualEffectsConfig = compositionLocalOf { VisualEffectsConfig() }

class WorkItemBoundsRegistry {
    private val boundsById = mutableMapOf<String, Rect>()

    fun record(id: String, rect: Rect) {
        if (id.isNotBlank() && !rect.isEmpty) {
            boundsById[id] = rect
        }
    }

    fun remove(id: String) {
        boundsById.remove(id)
    }

    fun get(id: String): Rect? = boundsById[id]
}

val LocalWorkItemBoundsRegistry = staticCompositionLocalOf<WorkItemBoundsRegistry?> { null }

@Composable
fun Modifier.trackWorkItemBounds(itemId: String): Modifier {
    val registry = LocalWorkItemBoundsRegistry.current ?: return this
    DisposableEffect(registry, itemId) {
        onDispose { registry.remove(itemId) }
    }
    return this.onGloballyPositioned { coords ->
        if (coords.isAttached) {
            registry.record(itemId, coords.boundsInRoot())
        }
    }
}

@Composable
fun rememberReducedMotion(): Boolean {
    val context = LocalContext.current
    fun readScale(): Boolean = runCatching {
        Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f
        ) == 0f
    }.getOrDefault(false)

    var reduced by remember(context) { mutableStateOf(readScale()) }
    DisposableEffect(context) {
        val resolver = context.contentResolver
        val uri = Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE)
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                reduced = readScale()
            }
        }
        val registered = runCatching {
            if (uri != null) {
                resolver.registerContentObserver(uri, false, observer)
                true
            } else {
                false
            }
        }.getOrDefault(false)
        onDispose {
            if (registered) {
                runCatching { resolver.unregisterContentObserver(observer) }
            }
        }
    }
    return reduced
}

/**
 * Enhances a theme color so flowing aurora ribbons stay unmistakably visible and harmonious in
 * both light mode (where muted Material You accents otherwise vanish into a pale background) and
 * dark mode, without breaking foreground text contrast.
 */
internal fun tuneAuroraTone(
    color: Color,
    darkTheme: Boolean,
    hueShiftDegrees: Float = 0f
): Color {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(color.toArgb(), hsv)
    hsv[0] = ((hsv[0] + hueShiftDegrees) % 360f + 360f) % 360f
    if (darkTheme) {
        hsv[1] = (hsv[1] * 1.28f + 0.14f).coerceIn(0.38f, 0.88f)
        hsv[2] = (hsv[2] * 1.12f + 0.12f).coerceIn(0.62f, 0.96f)
    } else {
        hsv[1] = (hsv[1] * 1.38f + 0.18f).coerceIn(0.46f, 0.84f)
        hsv[2] = hsv[2].coerceIn(0.58f, 0.92f)
    }
    return Color(android.graphics.Color.HSVToColor(255, hsv))
}

internal fun hueDistanceDegrees(a: Color, b: Color): Float {
    val ha = FloatArray(3)
    val hb = FloatArray(3)
    android.graphics.Color.colorToHSV(a.toArgb(), ha)
    android.graphics.Color.colorToHSV(b.toArgb(), hb)
    val diff = abs(ha[0] - hb[0]) % 360f
    return if (diff > 180f) 360f - diff else diff
}

private const val AURORA_AGSL_SOURCE = """
    uniform float2 iResolution;
    uniform float iPhase;
    uniform float uIsDark;
    uniform float4 uBase;
    uniform float4 uColorA;
    uniform float4 uColorB;
    uniform float4 uColorC;

    float hash21(float2 p) {
        p = fract(p * float2(127.1, 311.7));
        p += dot(p, p + 34.53);
        return fract(p.x * p.y);
    }

    float vnoise(float2 p) {
        float2 i = floor(p);
        float2 f = fract(p);
        float2 u = f * f * (3.0 - 2.0 * f);
        return mix(
            mix(hash21(i), hash21(i + float2(1.0, 0.0)), u.x),
            mix(hash21(i + float2(0.0, 1.0)), hash21(i + float2(1.0, 1.0)), u.x),
            u.y
        );
    }

    float fbm3(float2 p) {
        float v = 0.0;
        float a = 0.54;
        float2x2 rot = float2x2(0.80, -0.60, 0.60, 0.80);
        for (int i = 0; i < 3; i++) {
            v += a * vnoise(p);
            p = rot * p * 2.04 + float2(7.13, -4.27);
            a *= 0.48;
        }
        return v;
    }

    half4 main(float2 fragCoord) {
        float2 res = max(iResolution, float2(1.0, 1.0));
        float2 uv = fragCoord / res;
        float aspect = res.x / res.y;
        float2 p = float2((uv.x - 0.5) * aspect, uv.y - 0.5);

        // Integer harmonics guarantee a 100% seamless loop across iPhase in [0, 2*PI).
        float c1 = cos(iPhase);
        float s1 = sin(iPhase);
        float c2 = cos(iPhase * 2.0 + 1.05);
        float s2 = sin(iPhase * 2.0 + 1.05);

        // Two-stage domain warp for silky, organic northern-lights curtains.
        float2 w1 = float2(
            fbm3(p * 1.15 + float2(c1 * 0.62, s1 * 0.50)),
            fbm3(p * 1.08 + float2(-s1 * 0.56 + 3.7, c1 * 0.52 - 2.3))
        ) - 0.5;
        float2 w2 = float2(
            fbm3(p * 2.05 + w1 * 1.35 + float2(c2 * 0.42, -s2 * 0.36)),
            fbm3(p * 1.92 + w1 * 1.25 + float2(s2 * 0.38 - 1.8, c2 * 0.44 + 4.1))
        ) - 0.5;
        float2 q = p + w1 * 0.48 + w2 * 0.20;

        // Three sweeping angled aurora ribbons.
        float waveA = -0.26 + 0.19 * sin(q.x * 1.95 + iPhase) + 0.08 * cos(q.x * 3.1 - iPhase * 2.0);
        float ribA = exp(-pow((q.y - waveA) * 3.05, 2.0));
        float maskA = 0.68 + 0.32 * sin(q.x * 1.4 - iPhase + 0.4);

        float waveB = 0.03 + 0.21 * cos(q.x * 1.65 - iPhase + 0.85) + 0.07 * sin(q.x * 2.8 + iPhase * 2.0);
        float ribB = exp(-pow((q.y - waveB) * 2.75, 2.0));
        float maskB = 0.65 + 0.35 * cos(q.x * 1.3 + iPhase - 0.7);

        float waveC = 0.30 + 0.20 * sin(q.x * 2.15 + iPhase * 2.0 - 0.55) + 0.08 * cos(q.x * 1.5 - iPhase);
        float ribC = exp(-pow((q.y - waveC) * 2.85, 2.0));
        float maskC = 0.66 + 0.34 * sin(q.x * 1.5 - iPhase * 2.0 + 1.8);

        // Soft drifting atmospheric lobes anchor fullness behind the ribbons.
        float2 cenA = float2(-0.30 * aspect + 0.22 * c1, -0.32 + 0.16 * s1);
        float2 cenB = float2(0.32 * aspect + 0.19 * s2, -0.02 + 0.19 * c1);
        float2 cenC = float2(-0.04 * aspect - 0.24 * s1, 0.34 + 0.14 * c2);
        float lobeA = exp(-dot(q - cenA, q - cenA) * 2.3);
        float lobeB = exp(-dot(q - cenB, q - cenB) * 2.5);
        float lobeC = exp(-dot(q - cenC, q - cenC) * 2.2);

        float bandA = clamp(ribA * maskA * 0.78 + lobeA * 0.46, 0.0, 1.0);
        float bandB = clamp(ribB * maskB * 0.78 + lobeB * 0.44, 0.0, 1.0);
        float bandC = clamp(ribC * maskC * 0.76 + lobeC * 0.42, 0.0, 1.0);

        float3 col = uBase.rgb;
        col = mix(col, uColorA.rgb, clamp(bandA * uColorA.a, 0.0, 0.46));
        col = mix(col, uColorB.rgb, clamp(bandB * uColorB.a, 0.0, 0.42));
        col = mix(col, uColorC.rgb, clamp(bandC * uColorC.a, 0.0, 0.38));

        // Delicate silky crest highlight along the brightest ribbon ridges.
        float shimmer = fbm3(q * 2.6 + float2(c2 * 0.5, s2 * 0.5));
        float crest = (pow(ribA, 2.2) + pow(ribB, 2.4) * 0.85 + pow(ribC, 2.3) * 0.70) * smoothstep(0.35, 0.82, shimmer);
        float3 crestTint = mix(uColorA.rgb, uColorC.rgb, clamp(uv.x, 0.0, 1.0));
        col += crestTint * crest * mix(0.085, 0.14, uIsDark);

        // Gentle margin calming so extreme corners settle cleanly without washing out ribbons.
        float dist = length(uv - float2(0.5, 0.42));
        float calm = smoothstep(0.76, 1.32, dist) * mix(0.24, 0.36, uIsDark);
        col = mix(col, uBase.rgb, calm);

        // Triangular-PDF micro-dither (±0.6/255) to eliminate 8-bit OLED banding.
        float n1 = hash21(fragCoord + float2(iPhase * 13.7, 1.7));
        float n2 = hash21(fragCoord + float2(7.3, iPhase * 17.3));
        col = clamp(col + (n1 - n2) * (0.6 / 255.0), 0.0, 1.0);

        return half4(col, 1.0);
    }
"""

/**
 * Multi-layer domain-warped AGSL aurora curtain backdrop on Android 13+ with vivid, contrast-safe
 * tuning for both light and dark modes, plus a smooth animated radial-mesh fallback on older APIs.
 * Freezes cleanly when [reducedMotion] is active.
 */
@Composable
fun AuroraBackdropHost(
    enabled: Boolean,
    reducedMotion: Boolean,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val darkTheme = LocalIsDarkTheme.current
    val base = scheme.background
    if (!enabled) {
        Box(modifier = modifier.fillMaxSize().background(base))
        return
    }

    val (colorA, colorB, colorC) = remember(scheme.primary, scheme.secondary, scheme.tertiary, darkTheme) {
        val a = tuneAuroraTone(scheme.primary, darkTheme)
        val bShift = if (hueDistanceDegrees(scheme.primary, scheme.secondary) < 28f) 42f else 0f
        val b = tuneAuroraTone(scheme.secondary, darkTheme, hueShiftDegrees = bShift)
        val cShift = if (hueDistanceDegrees(scheme.primary, scheme.tertiary) < 28f) -46f else 0f
        val c = tuneAuroraTone(scheme.tertiary, darkTheme, hueShiftDegrees = cShift)
        Triple(a, b, c)
    }
    val alphaA = if (darkTheme) 0.34f else 0.30f
    val alphaB = if (darkTheme) 0.27f else 0.25f
    val alphaC = if (darkTheme) 0.25f else 0.23f

    val phase = if (reducedMotion) {
        0.65f
    } else {
        val transition = rememberInfiniteTransition(label = "aurora_backdrop")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = (2.0 * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 14_000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "aurora_phase"
        ).value
    }

    val supportsAgsl = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
    if (supportsAgsl) {
        val shader = remember {
            runCatching { RuntimeShader(AURORA_AGSL_SOURCE) }.getOrNull()
        }
        if (shader != null) {
            val brush = remember(shader) { ShaderBrush(shader) }
            Spacer(
                modifier = modifier
                    .fillMaxSize()
                    .drawBehind {
                        if (size.width > 0f && size.height > 0f) {
                            shader.setFloatUniform("iResolution", size.width, size.height)
                            shader.setFloatUniform("iPhase", phase)
                            shader.setFloatUniform("uIsDark", if (darkTheme) 1f else 0f)
                            shader.setFloatUniform("uBase", base.red, base.green, base.blue, 1f)
                            shader.setFloatUniform("uColorA", colorA.red, colorA.green, colorA.blue, alphaA)
                            shader.setFloatUniform("uColorB", colorB.red, colorB.green, colorB.blue, alphaB)
                            shader.setFloatUniform("uColorC", colorC.red, colorC.green, colorC.blue, alphaC)
                            drawRect(brush = brush)
                        }
                    }
                    .testTag("aurora_backdrop_layer")
            )
            return
        }
    }

    // Animated 3-lobe radial mesh fallback (API < 33 or non-AGSL runtime; static under reduced motion).
    Spacer(
        modifier = modifier
            .fillMaxSize()
            .drawBehind {
                val w = size.width
                val h = size.height
                if (w <= 0f || h <= 0f) return@drawBehind
                val minDim = min(w, h).coerceAtLeast(1f)
                val c1 = cos(phase)
                val s1 = sin(phase)
                val c2 = cos(phase * 2f + 1.0f)
                val s2 = sin(phase * 2f + 1.0f)
                drawRect(color = base)
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(colorA.copy(alpha = alphaA * 0.95f), Color.Transparent),
                        center = Offset(w * (0.22f + 0.16f * c1), h * (0.18f + 0.12f * s1)),
                        radius = minDim * 0.92f
                    )
                )
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(colorB.copy(alpha = alphaB * 0.95f), Color.Transparent),
                        center = Offset(w * (0.78f + 0.14f * s2), h * (0.42f + 0.14f * c1)),
                        radius = minDim * 0.86f
                    )
                )
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(colorC.copy(alpha = alphaC * 0.92f), Color.Transparent),
                        center = Offset(w * (0.44f - 0.18f * s1), h * (0.80f + 0.10f * c2)),
                        radius = minDim * 0.95f
                    )
                )
            }
            .testTag("aurora_backdrop_layer")
    )
}

private const val GLOW_RING_AGSL_SOURCE = """
    uniform float2 iResolution;
    uniform float2 uCenter;
    uniform float uRadius;
    uniform float uHalfStroke;
    uniform float uProgress;
    uniform float uPulsePhase;
    uniform float uShowGlow;
    uniform float uIsDark;
    uniform float uBleed;
    uniform float4 uColor;
    uniform float4 uTailColor;
    uniform float4 uHeadColor;
    uniform float4 uHaloColor;
    uniform float4 uTrackColor;

    const float TWO_PI = 6.28318530718;

    half4 main(float2 fragCoord) {
        float2 d = fragCoord - uCenter;
        float r = length(d);

        // Smooth edge fade inside the bleed apron so outer bloom never clips into a square box.
        float edgeDist = min(min(fragCoord.x, iResolution.x - fragCoord.x),
                             min(fragCoord.y, iResolution.y - fragCoord.y));
        float bleedFade = smoothstep(0.0, max(uBleed * 0.55, 1.0), edgeDist);

        // Track ring SDF (premultiplied source-over accumulator).
        float trackDist = abs(r - uRadius) - uHalfStroke;
        float trackCov = 1.0 - smoothstep(-0.75, 0.75, trackDist);
        float outA = uTrackColor.a * trackCov;
        float3 outRgb = uTrackColor.rgb * outA;

        float progress = clamp(uProgress, 0.0, 1.0);
        if (progress > 0.001) {
            float sweep = progress * TWO_PI;
            float angle = atan(d.x, -d.y);
            if (angle < 0.0) angle += TWO_PI;

            float2 pStart = float2(0.0, -uRadius);
            float2 pEnd = float2(sin(sweep) * uRadius, -cos(sweep) * uRadius);

            float arcDist;
            if (progress >= 0.998 || angle <= sweep) {
                arcDist = abs(r - uRadius) - uHalfStroke;
            } else {
                arcDist = min(length(d - pStart), length(d - pEnd)) - uHalfStroke;
            }

            float presence = smoothstep(0.0, 0.045, progress);
            float fullBlend = smoothstep(0.90, 0.996, progress);
            float frac = clamp(angle / max(sweep, 0.001), 0.0, 1.0);

            // Smooth sweep on partial arcs, morphing seamlessly into a periodic wave at 100%
            // so there is zero 12-o'clock seam.
            float3 partialCol = mix(
                mix(uTailColor.rgb, uColor.rgb, smoothstep(0.0, 0.62, frac)),
                uHeadColor.rgb,
                smoothstep(0.58, 1.0, frac)
            );
            float periodic = 0.5 + 0.5 * sin(angle - uPulsePhase);
            float3 fullCol = mix(
                mix(uColor.rgb, uTailColor.rgb, 0.22 * (1.0 - periodic)),
                uHeadColor.rgb,
                0.38 * periodic
            );
            float3 arcRgb = mix(partialCol, fullCol, fullBlend);

            // Broad velvety cylindrical fullness (NO thin center hairline).
            float radialNorm = clamp(1.0 - abs(r - uRadius) / max(uHalfStroke, 1.0), 0.0, 1.0);
            float dome = pow(radialNorm, 0.65);
            arcRgb = mix(arcRgb * mix(0.94, 0.90, uIsDark), mix(arcRgb, float3(1.0), mix(0.14, 0.18, uIsDark)), dome * 0.55);

            // Calm travelling luminance shimmer along the active arc when glow is on.
            float wave = exp(-pow(sin((angle - uPulsePhase) * 0.5), 2.0) * 12.0);
            arcRgb = mix(arcRgb, mix(uHeadColor.rgb, float3(1.0), 0.45), wave * 0.18 * uShowGlow * presence);

            // Volumetric multi-band optical bloom radiating smoothly around the arc.
            if (uShowGlow > 0.5) {
                float outNorm = max(arcDist, 0.0) / max(uHalfStroke, 1.0);
                float tight = exp(-outNorm * 1.45) * 0.46;
                float mid = exp(-outNorm * 0.58) * 0.22;
                float wide = exp(-outNorm * 0.25) * 0.085;
                float invSq = 0.10 / (1.0 + outNorm * outNorm * 1.35);
                float glowStrength = mix(0.56, 0.96, uIsDark);
                float bloomA = clamp((tight + mid + wide + invSq) * glowStrength * presence * bleedFade, 0.0, 0.88);
                // Slightly brighter halo on the outside edge for natural optical lift.
                float3 bloomRgb = mix(uHaloColor.rgb, uHeadColor.rgb, tight * 0.55 + wave * 0.25);
                outRgb = bloomRgb * bloomA + outRgb * (1.0 - bloomA);
                outA = bloomA + outA * (1.0 - bloomA);
            }

            // Crisp anti-aliased ring core (premultiplied source-over).
            float coreCov = (1.0 - smoothstep(-0.70, 0.70, arcDist)) * presence;
            outRgb = arcRgb * coreCov + outRgb * (1.0 - coreCov);
            outA = coreCov + outA * (1.0 - coreCov);

            // Soft volumetric leading-tip flare while partial; dissolves cleanly before 100%.
            float tipFade = (1.0 - smoothstep(0.92, 0.995, progress)) * presence * uShowGlow;
            if (tipFade > 0.005) {
                float2 tipD = d - pEnd;
                float sigma = max(uHalfStroke * 1.45, 2.0);
                float flare = exp(-dot(tipD, tipD) / (sigma * sigma * 2.0));
                float flareA = clamp(flare * mix(0.28, 0.44, uIsDark) * tipFade * bleedFade, 0.0, 0.6);
                float3 flareRgb = mix(uHeadColor.rgb, float3(1.0), 0.55);
                outRgb = flareRgb * flareA + outRgb * (1.0 - flareA);
                outA = flareA + outA * (1.0 - flareA);
            }
        }

        return half4(clamp(outRgb, 0.0, 1.0), clamp(outA, 0.0, 1.0));
    }
"""

/**
 * Analytic SDF luminous progress ring rendered via AGSL on Android 13+. Features seamless wrap at
 * 100% (no 12-o'clock seam or dot), smooth broad cylindrical shading (no thin center hairline),
 * volumetric multi-band bloom with unclipped bleed apron, and a clean layered-gradient fallback on
 * older APIs.
 */
@Composable
fun GlowingProgressRing(
    progress: Float,
    color: Color,
    trackColor: Color,
    modifier: Modifier = Modifier,
    strokeWidth: Dp = 7.dp,
    glowEnabled: Boolean = true
) {
    val effects = LocalVisualEffectsConfig.current
    val darkTheme = LocalIsDarkTheme.current
    val clamped = progress.coerceIn(0f, 1f)
    val animatedProgress by animateFloatAsState(
        targetValue = clamped,
        animationSpec = if (effects.reducedMotion) {
            tween(durationMillis = 0)
        } else {
            spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow)
        },
        label = "glowing_ring_progress"
    )
    val showGlow = glowEnabled && effects.glowProgressRings

    val tailColor = remember(color, darkTheme) {
        lerp(color, Color.Black, if (darkTheme) 0.22f else 0.14f)
    }
    val headColor = remember(color, darkTheme) {
        lerp(color, Color.White, if (darkTheme) 0.30f else 0.24f)
    }
    val haloColor = remember(color, darkTheme) {
        tuneAuroraTone(color, darkTheme = darkTheme)
    }

    val pulsePhase = if (showGlow && !effects.reducedMotion && animatedProgress > 0.02f) {
        val transition = rememberInfiniteTransition(label = "glow_ring_pulse")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = (2.0 * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 4_200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "glow_ring_pulse_phase"
        ).value
    } else {
        0.9f
    }

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        val shader = remember { runCatching { RuntimeShader(GLOW_RING_AGSL_SOURCE) }.getOrNull() }
        if (shader != null) {
            val brush = remember(shader) { ShaderBrush(shader) }
            Spacer(
                modifier = modifier.drawBehind {
                    val w = size.width
                    val h = size.height
                    if (w <= 0f || h <= 0f) return@drawBehind
                    val strokePx = strokeWidth.toPx().coerceAtLeast(2f)
                    val halfStroke = strokePx * 0.5f
                    val radius = ((min(w, h) - strokePx * 1.35f) * 0.5f).coerceAtLeast(2f)
                    val bleed = if (showGlow) strokePx * 2.6f else strokePx * 0.6f
                    val totalW = w + bleed * 2f
                    val totalH = h + bleed * 2f
                    shader.setFloatUniform("iResolution", totalW, totalH)
                    shader.setFloatUniform("uCenter", w * 0.5f + bleed, h * 0.5f + bleed)
                    shader.setFloatUniform("uRadius", radius)
                    shader.setFloatUniform("uHalfStroke", halfStroke)
                    shader.setFloatUniform("uProgress", animatedProgress)
                    shader.setFloatUniform("uPulsePhase", pulsePhase)
                    shader.setFloatUniform("uShowGlow", if (showGlow) 1f else 0f)
                    shader.setFloatUniform("uIsDark", if (darkTheme) 1f else 0f)
                    shader.setFloatUniform("uBleed", bleed)
                    shader.setFloatUniform("uColor", color.red, color.green, color.blue, 1f)
                    shader.setFloatUniform("uTailColor", tailColor.red, tailColor.green, tailColor.blue, 1f)
                    shader.setFloatUniform("uHeadColor", headColor.red, headColor.green, headColor.blue, 1f)
                    shader.setFloatUniform("uHaloColor", haloColor.red, haloColor.green, haloColor.blue, 1f)
                    shader.setFloatUniform("uTrackColor", trackColor.red, trackColor.green, trackColor.blue, trackColor.alpha)
                    translate(left = -bleed, top = -bleed) {
                        drawRect(brush = brush, size = Size(totalW, totalH))
                    }
                }
            )
            return
        }
    }

    // Hairline-free, seam-free fallback for API < 33 or non-AGSL runtime.
    Spacer(
        modifier = modifier.drawWithCache {
            val strokePx = strokeWidth.toPx().coerceAtLeast(2f)
            val inset = strokePx * 0.7f
            val diameter = (min(size.width, size.height) - inset * 2f).coerceAtLeast(4f)
            val radius = diameter * 0.5f
            val center = Offset(size.width * 0.5f, size.height * 0.5f)
            val topLeft = Offset(center.x - radius, center.y - radius)
            val arcSize = Size(diameter, diameter)

            val trackStroke = Stroke(width = strokePx, cap = StrokeCap.Round)
            val mainStroke = Stroke(width = strokePx, cap = StrokeCap.Round)
            val haloScale = if (darkTheme) 0.9f else 0.52f
            val halo1 = Stroke(width = strokePx * 1.6f, cap = StrokeCap.Round)
            val halo2 = Stroke(width = strokePx * 2.5f, cap = StrokeCap.Round)
            val halo3 = Stroke(width = strokePx * 3.5f, cap = StrokeCap.Round)
            val sweepBrush = Brush.sweepGradient(
                0.0f to tailColor,
                0.62f to color,
                1.0f to headColor,
                center = center
            )

            onDrawBehind {
                drawArc(trackColor, 0f, 360f, false, topLeft, arcSize, style = trackStroke)
                val sweep = animatedProgress * 360f
                if (sweep > 0.4f) {
                    val presence = (sweep / 24f).coerceIn(0f, 1f)
                    if (showGlow) {
                        drawArc(haloColor.copy(alpha = 0.055f * haloScale * presence), -90f, sweep, false, topLeft, arcSize, style = halo3)
                        drawArc(haloColor.copy(alpha = 0.12f * haloScale * presence), -90f, sweep, false, topLeft, arcSize, style = halo2)
                        drawArc(haloColor.copy(alpha = 0.22f * haloScale * presence), -90f, sweep, false, topLeft, arcSize, style = halo1)
                    }
                    if (animatedProgress >= 0.985f) {
                        drawCircle(color = color, radius = radius, center = center, style = mainStroke)
                    } else {
                        withTransform({ rotate(degrees = -90f, pivot = center) }) {
                            drawArc(sweepBrush, 0f, sweep, false, topLeft, arcSize, style = mainStroke)
                        }
                    }
                }
            }
        }
    )
}

@Composable
fun Modifier.shimmerEffect(enabled: Boolean = true): Modifier {
    val effects = LocalVisualEffectsConfig.current
    if (!enabled || !effects.shimmerLoading || effects.reducedMotion) return this
    val darkTheme = LocalIsDarkTheme.current
    val pearl = if (darkTheme) MaterialTheme.colorScheme.onSurface else Color.White
    val peakAlpha = if (darkTheme) 0.10f else 0.52f
    val shoulderAlpha = peakAlpha * 0.28f

    val transition = rememberInfiniteTransition(label = "shimmer_sheen")
    val progress by transition.animateFloat(
        initialValue = -0.55f,
        targetValue = 1.55f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1_450, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmer_phase"
    )

    return this.drawWithContent {
        drawContent()
        val w = size.width
        val h = size.height
        if (w > 0f && h > 0f) {
            val band = (w * 0.62f).coerceAtLeast(120f)
            val centerX = w * progress
            val slant = h * 0.36f
            drawRect(
                brush = Brush.linearGradient(
                    0.0f to Color.Transparent,
                    0.26f to pearl.copy(alpha = shoulderAlpha),
                    0.50f to pearl.copy(alpha = peakAlpha),
                    0.74f to pearl.copy(alpha = shoulderAlpha),
                    1.0f to Color.Transparent,
                    start = Offset(centerX - band * 0.5f, 0f),
                    end = Offset(centerX + band * 0.5f + slant, h)
                )
            )
        }
    }
}

@Composable
fun TaskPulseLoadingSkeleton(modifier: Modifier = Modifier) {
    val container = MaterialTheme.colorScheme.surfaceContainerHigh
    val subtle = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.65f)
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .semantics { contentDescription = "Loading workspace" }
            .testTag("loading_shimmer_skeleton"),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(210.dp)
                .clip(RoundedCornerShape(28.dp))
                .background(container)
                .shimmerEffect()
                .padding(20.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(Modifier.size(40.dp).clip(CircleShape).background(subtle))
                    Box(Modifier.width(120.dp).height(14.dp).clip(CircleShape).background(subtle))
                }
                Box(Modifier.fillMaxWidth(0.72f).height(26.dp).clip(RoundedCornerShape(10.dp)).background(subtle))
                Box(Modifier.fillMaxWidth(0.45f).height(14.dp).clip(CircleShape).background(subtle))
                Spacer(Modifier.weight(1f))
                Box(Modifier.fillMaxWidth().height(42.dp).clip(CircleShape).background(subtle))
            }
        }
        repeat(3) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(74.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(container)
                    .shimmerEffect()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(Modifier.size(32.dp).clip(CircleShape).background(subtle))
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth(if (it == 1) 0.58f else 0.78f)
                            .height(14.dp)
                            .clip(CircleShape)
                            .background(subtle)
                    )
                    Box(
                        Modifier
                            .fillMaxWidth(0.42f)
                            .height(10.dp)
                            .clip(CircleShape)
                            .background(subtle)
                    )
                }
            }
        }
    }
}

@Composable
fun BriefingShimmerPlaceholder(modifier: Modifier = Modifier) {
    val barColor = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.8f)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .semantics { contentDescription = "Checking today…" }
            .testTag("briefing_shimmer_placeholder"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            Modifier
                .fillMaxWidth(0.48f)
                .height(13.dp)
                .clip(CircleShape)
                .background(barColor)
                .shimmerEffect()
        )
        Box(
            Modifier
                .fillMaxWidth(0.86f)
                .height(11.dp)
                .clip(CircleShape)
                .background(barColor)
                .shimmerEffect()
        )
    }
}

@Immutable
data class AdaptiveTiltParams(
    val maxDegrees: Float,
    val cameraDistanceFactor: Float,
    val pressScale: Float,
    val sheenAlpha: Float
)

/**
 * Scales 3D tilt angle and camera distance from the card's measured width in dp so narrow portrait
 * phones and Wear OS watches produce the same unmistakable tactile perspective depth as wide
 * tablet cards.
 */
fun computeAdaptiveTiltParams(
    widthDp: Float,
    baseMaxDegrees: Float = 3.8f
): AdaptiveTiltParams {
    val safeWidth = widthDp.coerceAtLeast(120f)
    val scale = (500f / safeWidth).coerceIn(1.0f, 3.2f)
    // Gentle boost curve: ~1.0x at 500dp+ tablet, ~1.85-2.1x on portrait phone, ~2.8-3.2x on watch.
    val effectiveDegrees = (baseMaxDegrees * (1f + (scale - 1f) * 1.15f)).coerceIn(baseMaxDegrees, 13.5f)
    val cameraFactor = (13.5f - (scale - 1f) * 2.2f).coerceIn(8.5f, 13.5f)
    return AdaptiveTiltParams(
        maxDegrees = effectiveDegrees,
        cameraDistanceFactor = cameraFactor,
        pressScale = 0.985f,
        sheenAlpha = 0.16f
    )
}

/**
 * Width-adaptive damped 3D perspective tilt paired with a subtle press-in scale and crisp moving
 * specular sheen on pointer press. Observes `PointerEventPass.Initial` without consuming pointer
 * changes so scrolling, taps, and long-presses behave identically.
 */
@Composable
fun Modifier.cardTilt3d(
    enabled: Boolean = true,
    maxDegrees: Float = 3.8f,
    shape: Shape = RoundedCornerShape(28.dp)
): Modifier {
    val effects = LocalVisualEffectsConfig.current
    if (!enabled || !effects.cardTilt3d || effects.reducedMotion) return this

    var cardSize by remember { mutableStateOf(IntSize.Zero) }
    var targetTiltX by remember { mutableFloatStateOf(0f) }
    var targetTiltY by remember { mutableFloatStateOf(0f) }
    var targetPress by remember { mutableFloatStateOf(0f) }
    var targetNormX by remember { mutableFloatStateOf(0f) }
    var targetNormY by remember { mutableFloatStateOf(0f) }
    var activeCameraFactor by remember { mutableFloatStateOf(12f) }

    val tiltSpec = remember { spring<Float>(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow) }
    val tiltX by animateFloatAsState(targetValue = targetTiltX, animationSpec = tiltSpec, label = "card_tilt_x")
    val tiltY by animateFloatAsState(targetValue = targetTiltY, animationSpec = tiltSpec, label = "card_tilt_y")
    val press by animateFloatAsState(targetValue = targetPress, animationSpec = tiltSpec, label = "card_tilt_press")
    val normX by animateFloatAsState(targetValue = targetNormX, animationSpec = tiltSpec, label = "card_sheen_x")
    val normY by animateFloatAsState(targetValue = targetNormY, animationSpec = tiltSpec, label = "card_sheen_y")

    return this
        .onSizeChanged { cardSize = it }
        .pointerInput(maxDegrees) {
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val active = event.changes.firstOrNull { it.pressed }
                    if (active != null && cardSize.width > 0 && cardSize.height > 0) {
                        val widthDp = cardSize.width / density.coerceAtLeast(0.5f)
                        val params = computeAdaptiveTiltParams(widthDp, maxDegrees)
                        activeCameraFactor = params.cameraDistanceFactor
                        val nx = ((active.position.x / cardSize.width) * 2f - 1f).coerceIn(-1f, 1f)
                        val ny = ((active.position.y / cardSize.height) * 2f - 1f).coerceIn(-1f, 1f)
                        targetNormX = nx
                        targetNormY = ny
                        targetTiltY = nx * params.maxDegrees
                        targetTiltX = -ny * params.maxDegrees
                        targetPress = 1f
                    } else {
                        targetTiltX = 0f
                        targetTiltY = 0f
                        targetPress = 0f
                    }
                }
            }
        }
        .graphicsLayer {
            val widthDp = if (cardSize.width > 0) cardSize.width / density.coerceAtLeast(0.5f) else 360f
            val params = computeAdaptiveTiltParams(widthDp, maxDegrees)
            val s = 1f - (1f - params.pressScale) * press
            scaleX = s
            scaleY = s
            rotationX = tiltX
            rotationY = tiltY
            cameraDistance = activeCameraFactor * density
        }
        .clip(shape)
        .drawWithContent {
            drawContent()
            if (press > 0.01f && size.width > 0f && size.height > 0f) {
                val cx = size.width * (0.5f + normX * 0.34f)
                val cy = size.height * (0.5f + normY * 0.34f)
                val radius = size.maxDimension * 0.90f
                drawRect(
                    brush = Brush.radialGradient(
                        0.0f to Color.White.copy(alpha = 0.16f * press),
                        0.45f to Color.White.copy(alpha = 0.055f * press),
                        1.0f to Color.Transparent,
                        center = Offset(cx, cy),
                        radius = radius
                    )
                )
            }
        }
}

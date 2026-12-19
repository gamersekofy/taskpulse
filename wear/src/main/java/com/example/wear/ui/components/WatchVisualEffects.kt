package com.example.wear.ui.components

import android.database.ContentObserver
import android.graphics.RuntimeShader
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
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
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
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
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.wear.compose.material3.MaterialTheme
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

@Immutable
data class WatchVisualEffectsConfig(
    val auroraBackdrop: Boolean = false,
    val auroraColorCycle: Boolean = false,
    val confettiAndSparks: Boolean = true,
    val glowProgressRings: Boolean = true,
    val shimmerLoading: Boolean = true,
    val cardTilt3d: Boolean = false,
    val reducedMotion: Boolean = false,
    val isAmbient: Boolean = false,
    val liquidGlassEdges: Boolean = false,
    val iridescentFoil: Boolean = false,
    val taskDeletionEffect: com.example.shared.SharedTaskDeletionEffect = com.example.shared.SharedTaskDeletionEffect.SPARKS,
    val breathingFocusOrb: Boolean = false
)

val LocalWatchVisualEffectsConfig = compositionLocalOf { WatchVisualEffectsConfig() }

enum class WatchParticleKind {
    CONFETTI,
    DELETE_SPARKS
}

@Immutable
data class WatchParticleEvent(
    val id: Long,
    val kind: WatchParticleKind,
    val seed: Long
)

class WatchParticleController {
    private var nextId = 1L
    private val _events = MutableSharedFlow<WatchParticleEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<WatchParticleEvent> = _events.asSharedFlow()

    fun emit(kind: WatchParticleKind) {
        val id = nextId++
        _events.tryEmit(WatchParticleEvent(id = id, kind = kind, seed = System.nanoTime() xor (id * 0x9E3779B9L)))
    }
}

@Composable
fun rememberWatchParticleController(): WatchParticleController = remember { WatchParticleController() }

@Composable
fun rememberWatchReducedMotion(): Boolean {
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

internal object WatchAuroraClock {
    const val WAVE_PERIOD_MS = 12_000L
    const val HUE_CYCLE_PERIOD_MS = 22_000L
    private const val TWO_PI = (2.0 * PI).toFloat()

    fun wavePhaseRad(uptimeMillis: Long): Float {
        val wrapped = ((uptimeMillis % WAVE_PERIOD_MS) + WAVE_PERIOD_MS) % WAVE_PERIOD_MS
        return (wrapped.toFloat() / WAVE_PERIOD_MS.toFloat()) * TWO_PI
    }

    fun hueShiftRad(uptimeMillis: Long): Float {
        val wrapped = ((uptimeMillis % HUE_CYCLE_PERIOD_MS) + HUE_CYCLE_PERIOD_MS) % HUE_CYCLE_PERIOD_MS
        return (wrapped.toFloat() / HUE_CYCLE_PERIOD_MS.toFloat()) * TWO_PI
    }
}

private fun tuneWatchAuroraTone(color: Color, hueShiftDeg: Float = 0f): Color {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(color.toArgb(), hsv)
    hsv[0] = ((hsv[0] + hueShiftDeg) % 360f + 360f) % 360f
    hsv[1] = (hsv[1] * 1.24f + 0.14f).coerceIn(0.38f, 0.84f)
    hsv[2] = (hsv[2] * 1.04f + 0.10f).coerceIn(0.56f, 0.86f)
    return Color(android.graphics.Color.HSVToColor(255, hsv))
}

private const val WATCH_AURORA_AGSL = """
    uniform float2 iResolution;
    uniform float iPhase;
    uniform float uHueShift;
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

    float fbm2(float2 p) {
        float2x2 rot = float2x2(0.80, -0.60, 0.60, 0.80);
        return 0.60 * vnoise(p) + 0.40 * vnoise(rot * p * 2.05 + float2(5.1, -3.4));
    }

    // Luma-preserving Rodrigues RGB hue rotation around the neutral (1,1,1) axis.
    float3 rotateHue(float3 c, float angle) {
        float ca = cos(angle);
        float sa = sin(angle);
        float3 k = float3(0.57735);
        return c * ca + cross(k, c) * sa + k * dot(k, c) * (1.0 - ca);
    }

    half4 main(float2 fragCoord) {
        float2 res = max(iResolution, float2(1.0, 1.0));
        float2 uv = fragCoord / res;
        float2 p = uv - 0.5;

        float c1 = cos(iPhase);
        float s1 = sin(iPhase);
        float c2 = cos(iPhase * 2.0 + 1.1);
        float s2 = sin(iPhase * 2.0 + 1.1);

        float2 warp = float2(
            fbm2(p * 2.4 + float2(c1 * 0.65, s1 * 0.55)),
            fbm2(p * 2.2 + float2(-s1 * 0.58 + 3.4, c1 * 0.60 - 2.1))
        ) - 0.5;
        float2 q = p + warp * 0.34;

        float ribA = exp(-pow((q.y + 0.18 - 0.16 * sin(q.x * 4.2 + iPhase)) * 4.6, 2.0));
        float ribB = exp(-pow((q.y - 0.04 - 0.18 * cos(q.x * 3.8 - iPhase + 0.8)) * 4.2, 2.0));
        float ribC = exp(-pow((q.y - 0.22 - 0.15 * sin(q.x * 4.5 + iPhase * 2.0 - 0.6)) * 4.5, 2.0));

        float lobeA = exp(-dot(q - float2(-0.18 + 0.16 * c1, -0.20 + 0.14 * s1), q - float2(-0.18 + 0.16 * c1, -0.20 + 0.14 * s1)) * 5.2);
        float lobeB = exp(-dot(q - float2(0.18 - 0.15 * s2, 0.14 + 0.15 * c1), q - float2(0.18 - 0.15 * s2, 0.14 + 0.15 * c1)) * 5.6);

        float3 colA = clamp(rotateHue(uColorA.rgb, uHueShift), 0.0, 1.0);
        float3 colB = clamp(rotateHue(uColorB.rgb, uHueShift), 0.0, 1.0);
        float3 colC = clamp(rotateHue(uColorC.rgb, uHueShift), 0.0, 1.0);

        float3 col = uBase.rgb;
        col = mix(col, colA, clamp((ribA * 0.72 + lobeA * 0.50) * uColorA.a, 0.0, 0.29));
        col = mix(col, colB, clamp((ribB * 0.72 + lobeB * 0.48) * uColorB.a, 0.0, 0.25));
        col = mix(col, colC, clamp(ribC * 0.68 * uColorC.a, 0.0, 0.21));

        float crest = (pow(ribA, 2.2) + pow(ribB, 2.3) * 0.85) * 0.072;
        col += mix(colA, colC, uv.x) * crest;

        // Smooth OLED circular vignette so the round watch bezel stays pure black.
        float r = length(p) * 2.0;
        float vig = 1.0 - smoothstep(0.66, 1.03, r);
        col = mix(uBase.rgb, col, vig);

        float dither = (hash21(fragCoord + float2(iPhase * 11.3, 2.3)) - hash21(fragCoord + float2(5.1, iPhase * 13.7))) * (0.6 / 255.0);
        return half4(clamp(col + dither, 0.0, 1.0), 1.0);
    }
"""

@Composable
fun WatchAuroraBackdrop(
    enabled: Boolean,
    reducedMotion: Boolean,
    isAmbient: Boolean,
    colorCycle: Boolean = false,
    modifier: Modifier = Modifier
) {
    if (!enabled || isAmbient) return
    val scheme = MaterialTheme.colorScheme
    val base = Color.Black
    val (colorA, colorB, colorC) = remember(scheme.primary, scheme.secondary, scheme.tertiary) {
        Triple(
            tuneWatchAuroraTone(scheme.primary),
            tuneWatchAuroraTone(scheme.tertiary, hueShiftDeg = 18f),
            tuneWatchAuroraTone(scheme.secondary, hueShiftDeg = -28f)
        )
    }
    val alphaA = 0.25f
    val alphaB = 0.20f
    val alphaC = 0.17f

    var uptimeMs by remember { mutableLongStateOf(SystemClock.uptimeMillis()) }
    LaunchedEffect(reducedMotion, isAmbient, enabled) {
        if (reducedMotion || isAmbient || !enabled) return@LaunchedEffect
        while (true) {
            withFrameNanos {
                uptimeMs = SystemClock.uptimeMillis()
            }
        }
    }

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        val shader = remember { runCatching { RuntimeShader(WATCH_AURORA_AGSL) }.getOrNull() }
        if (shader != null) {
            val brush = remember(shader) { ShaderBrush(shader) }
            Spacer(
                modifier = modifier
                    .fillMaxSize()
                    .drawBehind {
                        if (size.width > 0f && size.height > 0f) {
                            val nowMs = uptimeMs
                            val phase = if (reducedMotion) 0.55f else WatchAuroraClock.wavePhaseRad(nowMs)
                            val hueShiftRad = if (colorCycle && !reducedMotion) WatchAuroraClock.hueShiftRad(nowMs) else 0f
                            shader.setFloatUniform("iResolution", size.width, size.height)
                            shader.setFloatUniform("iPhase", phase)
                            shader.setFloatUniform("uHueShift", hueShiftRad)
                            shader.setFloatUniform("uBase", base.red, base.green, base.blue, 1f)
                            shader.setFloatUniform("uColorA", colorA.red, colorA.green, colorA.blue, alphaA)
                            shader.setFloatUniform("uColorB", colorB.red, colorB.green, colorB.blue, alphaB)
                            shader.setFloatUniform("uColorC", colorC.red, colorC.green, colorC.blue, alphaC)
                            drawRect(brush = brush)
                        }
                    }
                    .testTag("watch_aurora_backdrop")
            )
            return
        }
    }

    Spacer(
        modifier = modifier
            .fillMaxSize()
            .drawBehind {
                val nowMs = uptimeMs
                val phase = if (reducedMotion) 0.55f else WatchAuroraClock.wavePhaseRad(nowMs)
                val hueDeg = if (colorCycle && !reducedMotion) {
                    WatchAuroraClock.hueShiftRad(nowMs) * 180f / PI.toFloat()
                } else {
                    0f
                }
                val activeA = if (hueDeg != 0f) tuneWatchAuroraTone(colorA, hueDeg) else colorA
                val activeB = if (hueDeg != 0f) tuneWatchAuroraTone(colorB, hueDeg) else colorB
                val minDim = min(size.width, size.height).coerceAtLeast(1f)
                val c = cos(phase)
                val s = sin(phase)
                drawRect(color = base)
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(activeA.copy(alpha = alphaA), Color.Transparent),
                        center = Offset(size.width * (0.36f + 0.16f * c), size.height * (0.32f + 0.14f * s)),
                        radius = minDim * 0.56f
                    )
                )
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(activeB.copy(alpha = alphaB), Color.Transparent),
                        center = Offset(size.width * (0.64f - 0.15f * s), size.height * (0.66f + 0.14f * c)),
                        radius = minDim * 0.54f
                    )
                )
            }
            .testTag("watch_aurora_backdrop")
    )
}

private const val WATCH_GLOW_RING_AGSL = """
    uniform float2 iResolution;
    uniform float2 uCenter;
    uniform float uRadius;
    uniform float uHalfStroke;
    uniform float uProgress;
    uniform float uPulsePhase;
    uniform float uShowGlow;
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
        float edgeDist = min(min(fragCoord.x, iResolution.x - fragCoord.x),
                             min(fragCoord.y, iResolution.y - fragCoord.y));
        float bleedFade = smoothstep(0.0, max(uBleed * 0.55, 1.0), edgeDist);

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
            float arcDist = (progress >= 0.998 || angle <= sweep)
                ? (abs(r - uRadius) - uHalfStroke)
                : (min(length(d - pStart), length(d - pEnd)) - uHalfStroke);

            float presence = smoothstep(0.0, 0.045, progress);
            float fullBlend = smoothstep(0.90, 0.996, progress);
            float frac = clamp(angle / max(sweep, 0.001), 0.0, 1.0);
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

            float radialNorm = clamp(1.0 - abs(r - uRadius) / max(uHalfStroke, 1.0), 0.0, 1.0);
            float dome = pow(radialNorm, 0.65);
            arcRgb = mix(arcRgb * 0.90, mix(arcRgb, float3(1.0), 0.18), dome * 0.55);

            float wave = exp(-pow(sin((angle - uPulsePhase) * 0.5), 2.0) * 12.0);
            arcRgb = mix(arcRgb, mix(uHeadColor.rgb, float3(1.0), 0.45), wave * 0.18 * uShowGlow * presence);

            if (uShowGlow > 0.5) {
                float outNorm = max(arcDist, 0.0) / max(uHalfStroke, 1.0);
                float tight = exp(-outNorm * 1.40) * 0.48;
                float mid = exp(-outNorm * 0.56) * 0.24;
                float wide = exp(-outNorm * 0.24) * 0.09;
                float invSq = 0.11 / (1.0 + outNorm * outNorm * 1.3);
                float bloomA = clamp((tight + mid + wide + invSq) * presence * bleedFade, 0.0, 0.90);
                float3 bloomRgb = mix(uHaloColor.rgb, uHeadColor.rgb, tight * 0.55 + wave * 0.25);
                outRgb = bloomRgb * bloomA + outRgb * (1.0 - bloomA);
                outA = bloomA + outA * (1.0 - bloomA);
            }

            float coreCov = (1.0 - smoothstep(-0.70, 0.70, arcDist)) * presence;
            outRgb = arcRgb * coreCov + outRgb * (1.0 - coreCov);
            outA = coreCov + outA * (1.0 - coreCov);

            float tipFade = (1.0 - smoothstep(0.92, 0.995, progress)) * presence * uShowGlow;
            if (tipFade > 0.005) {
                float2 tipD = d - pEnd;
                float sigma = max(uHalfStroke * 1.45, 2.0);
                float flare = exp(-dot(tipD, tipD) / (sigma * sigma * 2.0));
                float flareA = clamp(flare * 0.46 * tipFade * bleedFade, 0.0, 0.62);
                float3 flareRgb = mix(uHeadColor.rgb, float3(1.0), 0.55);
                outRgb = flareRgb * flareA + outRgb * (1.0 - flareA);
                outA = flareA + outA * (1.0 - flareA);
            }
        }
        return half4(clamp(outRgb, 0.0, 1.0), clamp(outA, 0.0, 1.0));
    }
"""

@Composable
fun WatchGlowingProgressRing(
    progress: Float,
    color: Color,
    trackColor: Color,
    modifier: Modifier = Modifier,
    strokeWidth: Dp = 5.dp,
    glowEnabled: Boolean = true
) {
    val effects = LocalWatchVisualEffectsConfig.current
    val clamped = progress.coerceIn(0f, 1f)
    val animated by animateFloatAsState(
        targetValue = clamped,
        animationSpec = if (effects.reducedMotion || effects.isAmbient) {
            tween(durationMillis = 0)
        } else {
            spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow)
        },
        label = "watch_glow_ring"
    )
    val showGlow = glowEnabled && effects.glowProgressRings && !effects.isAmbient
    val tailColor = remember(color) { lerp(color, Color.Black, 0.24f) }
    val headColor = remember(color) { lerp(color, Color.White, 0.30f) }
    val haloColor = remember(color) { tuneWatchAuroraTone(color) }

    val pulsePhase = if (showGlow && !effects.reducedMotion && animated > 0.02f) {
        val transition = rememberInfiniteTransition(label = "watch_ring_pulse")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = (2.0 * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 4_200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "watch_ring_pulse_phase"
        ).value
    } else {
        0.9f
    }

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        val shader = remember { runCatching { RuntimeShader(WATCH_GLOW_RING_AGSL) }.getOrNull() }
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
                    shader.setFloatUniform("uProgress", animated)
                    shader.setFloatUniform("uPulsePhase", pulsePhase)
                    shader.setFloatUniform("uShowGlow", if (showGlow) 1f else 0f)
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
                val sweep = animated * 360f
                if (sweep > 0.4f) {
                    val presence = (sweep / 24f).coerceIn(0f, 1f)
                    if (showGlow) {
                        drawArc(haloColor.copy(alpha = 0.06f * presence), -90f, sweep, false, topLeft, arcSize, style = halo3)
                        drawArc(haloColor.copy(alpha = 0.13f * presence), -90f, sweep, false, topLeft, arcSize, style = halo2)
                        drawArc(haloColor.copy(alpha = 0.24f * presence), -90f, sweep, false, topLeft, arcSize, style = halo1)
                    }
                    if (animated >= 0.985f) {
                        drawCircle(color = color, radius = radius, center = center, style = mainStroke)
                    } else {
                        withTransform({ rotate(-90f, center) }) {
                            drawArc(sweepBrush, 0f, sweep, false, topLeft, arcSize, style = mainStroke)
                        }
                    }
                }
            }
        }
    )
}

@Composable
fun Modifier.watchShimmerEffect(enabled: Boolean = true): Modifier {
    val effects = LocalWatchVisualEffectsConfig.current
    if (!enabled || !effects.shimmerLoading || effects.reducedMotion || effects.isAmbient) return this
    val pearl = MaterialTheme.colorScheme.onSurface
    val transition = rememberInfiniteTransition(label = "watch_shimmer")
    val phase by transition.animateFloat(
        initialValue = -0.55f,
        targetValue = 1.55f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1_450, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "watch_shimmer_phase"
    )
    return this.drawWithContent {
        drawContent()
        val w = size.width
        val h = size.height
        if (w > 0f && h > 0f) {
            val band = (w * 0.65f).coerceAtLeast(80f)
            val cx = w * phase
            drawRect(
                brush = Brush.linearGradient(
                    0.0f to Color.Transparent,
                    0.28f to pearl.copy(alpha = 0.03f),
                    0.50f to pearl.copy(alpha = 0.11f),
                    0.72f to pearl.copy(alpha = 0.03f),
                    1.0f to Color.Transparent,
                    start = Offset(cx - band * 0.5f, 0f),
                    end = Offset(cx + band * 0.5f + h * 0.35f, h)
                )
            )
        }
    }
}

@Composable
fun WatchShimmerSkeleton(modifier: Modifier = Modifier) {
    val container = MaterialTheme.colorScheme.surfaceContainer
    val bar = MaterialTheme.colorScheme.surfaceContainerHigh
    Column(
        modifier = modifier
            .fillMaxWidth()
            .semantics { contentDescription = "Syncing tasks" }
            .testTag("watch_shimmer_skeleton"),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(82.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(container)
                .watchShimmerEffect()
                .padding(12.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(Modifier.size(20.dp).clip(CircleShape).background(bar))
                    Box(Modifier.fillMaxWidth(0.45f).height(9.dp).clip(CircleShape).background(bar))
                }
                Box(Modifier.fillMaxWidth(0.82f).height(14.dp).clip(CircleShape).background(bar))
                Box(Modifier.fillMaxWidth(0.54f).height(9.dp).clip(CircleShape).background(bar))
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(container)
                .watchShimmerEffect()
        )
    }
}

internal fun computeWatchAdaptiveTiltDegrees(widthDp: Float, baseMaxDegrees: Float = 3.6f): Float {
    val safeWidth = widthDp.coerceAtLeast(110f)
    val scale = (500f / safeWidth).coerceIn(1.0f, 3.4f)
    return (baseMaxDegrees * (1f + (scale - 1f) * 1.15f)).coerceIn(baseMaxDegrees, 13.5f)
}

@Composable
fun Modifier.watchCardTilt3d(
    enabled: Boolean = true,
    maxDegrees: Float = 3.6f,
    shape: Shape = RoundedCornerShape(22.dp)
): Modifier {
    val effects = LocalWatchVisualEffectsConfig.current
    if (!enabled || !effects.cardTilt3d || effects.reducedMotion || effects.isAmbient) return this

    var cardSize by remember { mutableStateOf(IntSize.Zero) }
    var targetX by remember { mutableFloatStateOf(0f) }
    var targetY by remember { mutableFloatStateOf(0f) }
    var targetPress by remember { mutableFloatStateOf(0f) }
    var targetNormX by remember { mutableFloatStateOf(0f) }
    var targetNormY by remember { mutableFloatStateOf(0f) }

    val spec = remember { spring<Float>(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow) }
    val tiltX by animateFloatAsState(targetValue = targetX, animationSpec = spec, label = "wt_x")
    val tiltY by animateFloatAsState(targetValue = targetY, animationSpec = spec, label = "wt_y")
    val press by animateFloatAsState(targetValue = targetPress, animationSpec = spec, label = "wt_p")
    val normX by animateFloatAsState(targetValue = targetNormX, animationSpec = spec, label = "wt_nx")
    val normY by animateFloatAsState(targetValue = targetNormY, animationSpec = spec, label = "wt_ny")

    return this
        .onSizeChanged { cardSize = it }
        .pointerInput(maxDegrees) {
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val active = event.changes.firstOrNull { it.pressed }
                    if (active != null && cardSize.width > 0 && cardSize.height > 0) {
                        val widthDp = cardSize.width / density.coerceAtLeast(0.5f)
                        val effDeg = computeWatchAdaptiveTiltDegrees(widthDp, maxDegrees)
                        val nx = ((active.position.x / cardSize.width) * 2f - 1f).coerceIn(-1f, 1f)
                        val ny = ((active.position.y / cardSize.height) * 2f - 1f).coerceIn(-1f, 1f)
                        targetNormX = nx
                        targetNormY = ny
                        targetY = nx * effDeg
                        targetX = -ny * effDeg
                        targetPress = 1f
                    } else {
                        targetX = 0f
                        targetY = 0f
                        targetPress = 0f
                    }
                }
            }
        }
        .graphicsLayer {
            val s = 1f - 0.018f * press
            scaleX = s
            scaleY = s
            rotationX = tiltX
            rotationY = tiltY
            cameraDistance = 8.8f * density
        }
        .clip(shape)
        .drawWithContent {
            drawContent()
            if (press > 0.01f && size.width > 0f && size.height > 0f) {
                drawRect(
                    brush = Brush.radialGradient(
                        0f to Color.White.copy(alpha = 0.16f * press),
                        0.48f to Color.White.copy(alpha = 0.05f * press),
                        1f to Color.Transparent,
                        center = Offset(size.width * (0.5f + normX * 0.34f), size.height * (0.5f + normY * 0.34f)),
                        radius = size.maxDimension * 0.88f
                    )
                )
            }
        }
}

private const val W_SHAPE_RECT = 0
private const val W_SHAPE_TRIANGLE = 1
private const val W_SHAPE_CIRCLE = 2
private const val W_SHAPE_DIAMOND = 3
private const val W_SHAPE_STREAK = 4
private const val W_SHAPE_EMBER = 5
private const val W_STREAMER_POINTS = 16

internal const val WATCH_CONFETTI_COUNT = 72
internal const val WATCH_CONFETTI_STREAMER_COUNT = 11
internal const val WATCH_CONFETTI_MAX_SPAWN_Y = 0.08f
internal const val WATCH_SPARK_PARTICLE_COUNT = 96
internal const val WATCH_SPARK_STREAK_COUNT = 62
internal const val WATCH_SPARK_FLASH_DURATION_SEC = 0.62f
internal const val WATCH_SPARK_DELAY_MS = 160L

private class WatchLiveParticle {
    var kind = W_SHAPE_RECT
    var isConfetti = true
    var x = 0f
    var y = 0f
    var vx = 0f
    var vy = 0f
    var wDp = 6f
    var hDp = 4f
    var depth = 1f
    var tilt = 0f
    var tiltSpeed = 0f
    var spin = 0f
    var spinSpeed = 0f
    var drag = 1.2f
    var gravity = 0.24f
    var flutterPhase = 0f
    var flutterAmp = 0.2f
    var age = 0f
    var lifetime = 3.0f
    var front = Color.White
    var back = Color.Gray
    var foil = false
    var flickerFreq = 20f
    var flickerPhase = 0f
}

private class WatchLiveStreamer {
    var active = false
    var age = 0f
    var lifetime = 2.4f
    var x = 0f
    var y = 0f
    var vx = 0f
    var vy = 0f
    var curl = 0f
    var drag = 0.85f
    var gravity = 0.14f
    var widthDp = 3.0f
    var wavePhase = 0f
    var color = Color.White
    var accent = Color.White
    val trailX = FloatArray(W_STREAMER_POINTS)
    val trailY = FloatArray(W_STREAMER_POINTS)
    var trailCount = 0
    var sampleAccum = 0f
}

private val WatchFestivePalette = listOf(
    Color(0xFF2EE59D),
    Color(0xFF29B6F6),
    Color(0xFF4D7CFF),
    Color(0xFFFF3D9A),
    Color(0xFFFFD93D),
    Color(0xFFFF6B35),
    Color(0xFFB36BFF),
    Color(0xFF00E5FF),
    Color(0xFFFFFFFF)
)

private val WatchGoldFoil = Color(0xFFFFE074)
private val WatchGoldBack = Color(0xFFC49222)
private val WatchSilverFoil = Color(0xFFECF4FF)
private val WatchSilverBack = Color(0xFF9EB4CC)
private val WatchSparkHot = Color(0xFFFFFDF7)
private val WatchSparkChampagne = Color(0xFFFFE5A3)
private val WatchSparkGold = Color(0xFFFFB732)
private val WatchSparkAmber = Color(0xFFFF7A1A)
private val WatchSparkCrimson = Color(0xFFD92B2B)
private val WatchSparkEmberEnd = Color(0xFF6B1014)

private const val WATCH_SPARK_FLASH_AGSL_SOURCE = """
    uniform float2 iResolution;
    uniform float4 uOrigin;
    uniform float uProgress;
    uniform float uSeed;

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

    float fbm2(float2 p) {
        return 0.62 * vnoise(p) + 0.38 * vnoise(p * 2.13 + float2(5.2, -3.7));
    }

    half4 main(float2 fragCoord) {
        float2 res = max(iResolution, float2(1.0, 1.0));
        float2 uv = fragCoord / res;
        float2 center = 0.5 * (uOrigin.xy + uOrigin.zw);
        float2 halfExt = max(0.5 * (uOrigin.zw - uOrigin.xy), float2(0.05, 0.03));
        float2 rel = (uv - center) / halfExt;
        float aspect = (halfExt.x * res.x) / max(halfExt.y * res.y, 1.0);
        float2 p = float2(rel.x * aspect, rel.y);

        float2 q = abs(p) - float2(max(aspect - 0.55, 0.1), 0.45);
        float boxDist = length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - 0.55;

        float t = clamp(uProgress, 0.0, 1.0);
        float inv = 1.0 - t;
        float n = fbm2(p * 3.4 + float2(uSeed * 11.3, -t * 4.5));

        float waveR = t * 2.25;
        float ring = exp(-pow((boxDist - waveR + (n - 0.5) * 0.42) * 3.2, 2.0)) * inv * inv;
        float core = exp(-max(boxDist + 0.15, 0.0) * 1.9) * pow(inv, 2.4) * (0.65 + 0.55 * n);

        float3 hotCol = float3(1.0, 0.96, 0.84);
        float3 goldCol = float3(1.0, 0.68, 0.16);
        float3 emberCol = float3(0.92, 0.24, 0.12);

        float3 rgb = mix(emberCol, goldCol, clamp(ring + core * 0.7, 0.0, 1.0));
        rgb = mix(rgb, hotCol, clamp(core * 1.15, 0.0, 1.0));

        float r = length(uv - 0.5) * 2.0;
        float vig = 1.0 - smoothstep(0.74, 1.02, r);
        float a = clamp((core * 0.52 + ring * 0.42) * 0.95 * vig, 0.0, 0.78);
        return half4(rgb * a, a);
    }
"""

internal fun watchSparkColor(t: Float): Color {
    val c = t.coerceIn(0f, 1f)
    val rgb = when {
        c < 0.16f -> lerp(WatchSparkHot, WatchSparkChampagne, c / 0.16f)
        c < 0.36f -> lerp(WatchSparkChampagne, WatchSparkGold, (c - 0.16f) / 0.20f)
        c < 0.60f -> lerp(WatchSparkGold, WatchSparkAmber, (c - 0.36f) / 0.24f)
        c < 0.84f -> lerp(WatchSparkAmber, WatchSparkCrimson, (c - 0.60f) / 0.24f)
        else -> lerp(WatchSparkCrimson, WatchSparkEmberEnd, (c - 0.84f) / 0.16f)
    }
    val alpha = if (c < 0.56f) 1f else ((1f - c) / 0.44f).let { it * it }
    return rgb.copy(alpha = alpha.coerceIn(0f, 1f))
}

internal data class WatchConfettiSpawn(
    val x: Float,
    val y: Float,
    val vx: Float,
    val vy: Float,
    val delaySec: Float
)

internal fun sampleWatchConfettiSpawn(index: Int, depth: Float, rng: Random): WatchConfettiSpawn {
    return when (index % 4) {
        0, 1 -> { // Wide cascading top shower matching mobile
            WatchConfettiSpawn(
                x = 0.08f + rng.nextFloat() * 0.84f,
                y = -0.09f + rng.nextFloat() * 0.10f,
                vx = (rng.nextFloat() - 0.5f) * 0.40f,
                vy = 0.14f + rng.nextFloat() * 0.26f,
                delaySec = rng.nextFloat() * 0.70f
            )
        }
        2 -> { // Upper-left top-arc burst fanning inward & downward
            val ang = (22f + rng.nextFloat() * 58f) * PI / 180.0
            val speed = (0.34f + rng.nextFloat() * 0.48f) * (0.82f + depth * 0.22f)
            WatchConfettiSpawn(
                x = 0.08f + rng.nextFloat() * 0.22f,
                y = -0.05f + rng.nextFloat() * 0.10f,
                vx = (cos(ang) * speed).toFloat(),
                vy = (sin(ang) * speed).toFloat(),
                delaySec = rng.nextFloat() * 0.28f
            )
        }
        else -> { // Upper-right top-arc burst fanning inward & downward
            val ang = (100f + rng.nextFloat() * 58f) * PI / 180.0
            val speed = (0.34f + rng.nextFloat() * 0.48f) * (0.82f + depth * 0.22f)
            WatchConfettiSpawn(
                x = 0.70f + rng.nextFloat() * 0.22f,
                y = -0.05f + rng.nextFloat() * 0.10f,
                vx = (cos(ang) * speed).toFloat(),
                vy = (sin(ang) * speed).toFloat(),
                delaySec = rng.nextFloat() * 0.28f
            )
        }
    }
}

@Composable
fun WatchParticleOverlay(
    controller: WatchParticleController,
    enabled: Boolean,
    modifier: Modifier = Modifier
) {
    val pool = remember { Array(200) { WatchLiveParticle() } }
    val streamers = remember { Array(20) { WatchLiveStreamer() } }
    var liveCount by remember { mutableIntStateOf(0) }
    var liveStreamers by remember { mutableIntStateOf(0) }
    var flashAge by remember { mutableFloatStateOf(-1f) }
    var flashSeed by remember { mutableFloatStateOf(0f) }
    var generation by remember { mutableIntStateOf(0) }
    var frameTick by remember { mutableLongStateOf(0L) }
    val shapePath = remember { Path() }
    val ribbonPath = remember { Path() }
    val flashShader = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching { RuntimeShader(WATCH_SPARK_FLASH_AGSL_SOURCE) }.getOrNull()
        } else {
            null
        }
    }
    val flashBrush = remember(flashShader) { flashShader?.let { ShaderBrush(it) } }

    LaunchedEffect(enabled) {
        if (!enabled) {
            liveCount = 0
            liveStreamers = 0
            flashAge = -1f
            for (s in streamers) s.active = false
            frameTick++
        }
    }

    LaunchedEffect(controller, enabled) {
        if (!enabled) return@LaunchedEffect
        controller.events.collect { event ->
            val rng = Random(event.seed)
            when (event.kind) {
                WatchParticleKind.CONFETTI -> {
                    for (i in 0 until WATCH_CONFETTI_COUNT) {
                        val p = if (liveCount < pool.size) pool[liveCount++] else pool[i % pool.size]
                        val depth = 0.65f + rng.nextFloat() * 0.78f
                        val foil = rng.nextFloat() < 0.24f
                        val silver = foil && rng.nextFloat() < 0.38f
                        val base = when {
                            silver -> WatchSilverFoil
                            foil -> WatchGoldFoil
                            else -> WatchFestivePalette[rng.nextInt(WatchFestivePalette.size)]
                        }
                        p.isConfetti = true
                        p.foil = foil
                        p.depth = depth
                        p.kind = when (rng.nextFloat()) {
                            in 0f..0.34f -> W_SHAPE_RECT
                            in 0.34f..0.64f -> W_SHAPE_TRIANGLE
                            in 0.64f..0.84f -> W_SHAPE_CIRCLE
                            else -> W_SHAPE_DIAMOND
                        }
                        val spawn = sampleWatchConfettiSpawn(i, depth, rng)
                        p.x = spawn.x
                        p.y = spawn.y
                        p.vx = spawn.vx
                        p.vy = spawn.vy
                        p.age = -spawn.delaySec
                        p.wDp = (5.8f + rng.nextFloat() * 3.8f) * depth
                        p.hDp = (3.8f + rng.nextFloat() * 3.0f) * depth
                        p.tilt = rng.nextFloat() * 6.283f
                        p.tiltSpeed = (5.2f + rng.nextFloat() * 8.0f) * if (rng.nextBoolean()) 1f else -1f
                        p.spin = rng.nextFloat() * 360f
                        p.spinSpeed = (80f + rng.nextFloat() * 200f) * if (rng.nextBoolean()) 1f else -1f
                        p.drag = 1.00f + rng.nextFloat() * 0.62f
                        p.gravity = (0.20f + rng.nextFloat() * 0.14f) * (0.78f + depth * 0.28f)
                        p.flutterPhase = rng.nextFloat() * 6.283f
                        p.flutterAmp = 0.26f + rng.nextFloat() * 0.32f
                        p.lifetime = 3.05f + rng.nextFloat() * 1.45f
                        p.front = base
                        p.back = when {
                            silver -> WatchSilverBack
                            foil -> WatchGoldBack
                            else -> lerp(base, Color.Black, 0.28f)
                        }
                    }

                    for (k in 0 until WATCH_CONFETTI_STREAMER_COUNT) {
                        val s = streamers.firstOrNull { !it.active } ?: streamers[k % streamers.size]
                        s.active = true
                        s.age = -rng.nextFloat() * 0.34f
                        s.lifetime = 2.55f + rng.nextFloat() * 1.20f
                        val lane = k % 3
                        when (lane) {
                            0 -> { // Top-left cascade
                                s.x = 0.14f + rng.nextFloat() * 0.20f
                                s.y = -0.05f + rng.nextFloat() * 0.06f
                                val ang = (36f + rng.nextFloat() * 38f) * PI / 180.0
                                val spd = 0.48f + rng.nextFloat() * 0.36f
                                s.vx = (cos(ang) * spd).toFloat()
                                s.vy = (sin(ang) * spd).toFloat()
                            }
                            1 -> { // Top-right cascade
                                s.x = 0.66f + rng.nextFloat() * 0.20f
                                s.y = -0.05f + rng.nextFloat() * 0.06f
                                val ang = (106f + rng.nextFloat() * 38f) * PI / 180.0
                                val spd = 0.48f + rng.nextFloat() * 0.36f
                                s.vx = (cos(ang) * spd).toFloat()
                                s.vy = (sin(ang) * spd).toFloat()
                            }
                            else -> { // Top-center cascade
                                s.x = 0.28f + rng.nextFloat() * 0.44f
                                s.y = -0.06f + rng.nextFloat() * 0.05f
                                s.vx = (rng.nextFloat() - 0.5f) * 0.56f
                                s.vy = 0.40f + rng.nextFloat() * 0.32f
                            }
                        }
                        s.curl = (1.3f + rng.nextFloat() * 1.8f) * if (rng.nextBoolean()) 1f else -1f
                        s.drag = 0.80f + rng.nextFloat() * 0.38f
                        s.gravity = 0.14f + rng.nextFloat() * 0.11f
                        s.widthDp = 2.8f + rng.nextFloat() * 1.7f
                        s.wavePhase = rng.nextFloat() * 6.283f
                        val c = WatchFestivePalette[rng.nextInt(WatchFestivePalette.size - 1)]
                        s.color = c
                        s.accent = lerp(c, Color.White, 0.48f)
                        s.trailCount = 0
                        s.sampleAccum = 1f
                    }
                    liveStreamers = streamers.count { it.active }
                }

                WatchParticleKind.DELETE_SPARKS -> {
                    flashAge = 0f
                    flashSeed = rng.nextFloat()
                    val oLeft = 0.14f
                    val oTop = 0.39f
                    val oWidth = 0.72f
                    val oHeight = 0.18f
                    val oCx = oLeft + oWidth * 0.5f
                    val oCy = oTop + oHeight * 0.5f
                    for (i in 0 until WATCH_SPARK_PARTICLE_COUNT) {
                        val p = if (liveCount < pool.size) pool[liveCount++] else pool[i % pool.size]
                        val isStreak = i < WATCH_SPARK_STREAK_COUNT
                        val px = oLeft + rng.nextFloat() * oWidth
                        val py = oTop + rng.nextFloat() * oHeight
                        val dx = (px - oCx) / (oWidth * 0.5f)
                        val dy = (py - oCy) / (oHeight * 0.5f)
                        val radialAng = rng.nextFloat() * 2.0 * PI
                        p.isConfetti = false
                        p.kind = if (isStreak) W_SHAPE_STREAK else W_SHAPE_EMBER
                        p.x = px
                        p.y = py
                        if (isStreak) {
                            val burst = 0.34f + rng.nextFloat() * 0.62f
                            p.vx = dx * burst + (cos(radialAng) * 0.24).toFloat()
                            p.vy = dy * (0.24f + rng.nextFloat() * 0.36f) +
                                (sin(radialAng) * 0.22).toFloat() - (0.14f + rng.nextFloat() * 0.28f)
                            p.wDp = 1.5f + rng.nextFloat() * 1.6f
                            p.hDp = 0.055f + rng.nextFloat() * 0.050f
                            p.drag = 1.35f + rng.nextFloat() * 0.90f
                            p.gravity = 0.34f + rng.nextFloat() * 0.28f
                            p.flutterAmp = 0.06f + rng.nextFloat() * 0.08f
                            p.age = -rng.nextFloat() * 0.09f
                            p.lifetime = 1.15f + rng.nextFloat() * 0.95f
                            p.flickerFreq = 22f + rng.nextFloat() * 26f
                        } else {
                            val rising = rng.nextFloat() < 0.72f
                            p.vx = dx * (0.11f + rng.nextFloat() * 0.20f) + (rng.nextFloat() - 0.5f) * 0.24f
                            p.vy = if (rising) -(0.14f + rng.nextFloat() * 0.26f) else 0.06f + rng.nextFloat() * 0.15f
                            p.wDp = 1.15f + rng.nextFloat() * 1.85f
                            p.hDp = p.wDp
                            p.drag = 0.92f + rng.nextFloat() * 0.65f
                            p.gravity = if (rising) -(0.10f + rng.nextFloat() * 0.12f) else 0.10f + rng.nextFloat() * 0.10f
                            p.flutterAmp = 0.28f + rng.nextFloat() * 0.32f
                            p.age = -rng.nextFloat() * 0.18f
                            p.lifetime = 1.65f + rng.nextFloat() * 1.00f
                            p.flickerFreq = 16f + rng.nextFloat() * 20f
                        }
                        p.flutterPhase = rng.nextFloat() * 6.283f
                        p.flickerPhase = rng.nextFloat() * 6.283f
                        p.depth = 0.75f + rng.nextFloat() * 0.60f
                    }
                }
            }
            generation++
        }
    }

    LaunchedEffect(generation, enabled) {
        if (!enabled || (liveCount == 0 && liveStreamers == 0 && flashAge < 0f)) return@LaunchedEffect
        var prev = 0L
        while (liveCount > 0 || liveStreamers > 0 || flashAge >= 0f) {
            withFrameNanos { now ->
                val dt = if (prev == 0L) 0.016f else ((now - prev) / 1_000_000_000f).coerceIn(0.001f, 0.04f)
                prev = now
                if (flashAge >= 0f) {
                    flashAge += dt
                    if (flashAge >= WATCH_SPARK_FLASH_DURATION_SEC) flashAge = -1f
                }
                var i = 0
                while (i < liveCount) {
                    val p = pool[i]
                    p.age += dt
                    if (p.age < 0f) {
                        i++
                        continue
                    }
                    if (p.age >= p.lifetime || p.y > 1.22f || (!p.isConfetti && p.y < -0.25f)) {
                        val last = liveCount - 1
                        if (i != last) {
                            val tmp = pool[i]
                            pool[i] = pool[last]
                            pool[last] = tmp
                        }
                        liveCount--
                        continue
                    }
                    val damp = exp(-p.drag * dt)
                    p.vx = (p.vx + sin(p.age * 6.4f + p.flutterPhase) * p.flutterAmp * dt) * damp
                    p.vy = (p.vy + p.gravity * dt) * damp
                    p.x += p.vx * dt
                    p.y += p.vy * dt
                    p.tilt += p.tiltSpeed * dt
                    p.spin += p.spinSpeed * dt
                    i++
                }
                var activeStreams = 0
                for (s in streamers) {
                    if (!s.active) continue
                    s.age += dt
                    if (s.age < 0f) {
                        activeStreams++
                        continue
                    }
                    if (s.age >= s.lifetime) {
                        s.active = false
                        continue
                    }
                    val rot = (s.curl * (1f - s.age / s.lifetime) + sin(s.age * 5.2f + s.wavePhase) * 0.9f) * dt
                    val cr = cos(rot)
                    val sr = sin(rot)
                    val damp = exp(-s.drag * dt)
                    val rvx = (s.vx * cr - s.vy * sr) * damp
                    val rvy = ((s.vx * sr + s.vy * cr) + s.gravity * dt) * damp
                    s.vx = rvx
                    s.vy = rvy
                    s.x += s.vx * dt
                    s.y += s.vy * dt
                    s.sampleAccum += dt
                    if (s.sampleAccum >= 0.020f || s.trailCount == 0) {
                        s.sampleAccum = 0f
                        val cap = minOf(s.trailCount, W_STREAMER_POINTS - 1)
                        for (t in cap downTo 1) {
                            s.trailX[t] = s.trailX[t - 1]
                            s.trailY[t] = s.trailY[t - 1]
                        }
                        s.trailX[0] = s.x
                        s.trailY[0] = s.y
                        if (s.trailCount < W_STREAMER_POINTS) s.trailCount++
                    }
                    activeStreams++
                }
                liveStreamers = activeStreams
                frameTick++
            }
        }
    }

    if (!enabled || (liveCount == 0 && liveStreamers == 0 && flashAge < 0f)) return

    Canvas(modifier = modifier.fillMaxSize().testTag("watch_particle_overlay")) {
        @Suppress("UNUSED_VARIABLE")
        val tick = frameTick
        val w = size.width
        val h = size.height
        val d = density

        if (flashAge >= 0f && w > 0f && h > 0f) {
            val t = (flashAge / WATCH_SPARK_FLASH_DURATION_SEC).coerceIn(0f, 1f)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && flashShader != null && flashBrush != null) {
                flashShader.setFloatUniform("iResolution", w, h)
                flashShader.setFloatUniform("uOrigin", 0.14f, 0.39f, 0.86f, 0.57f)
                flashShader.setFloatUniform("uProgress", t)
                flashShader.setFloatUniform("uSeed", flashSeed)
                drawRect(brush = flashBrush)
            } else {
                val a = (1f - t) * (1f - t) * 0.46f
                val r = min(w, h) * (0.30f + t * 0.46f)
                drawCircle(
                    brush = Brush.radialGradient(
                        0f to WatchSparkChampagne.copy(alpha = a),
                        0.45f to WatchSparkAmber.copy(alpha = a * 0.58f),
                        1f to Color.Transparent,
                        center = Offset(w * 0.5f, h * 0.48f),
                        radius = r.coerceAtLeast(16f)
                    ),
                    radius = r.coerceAtLeast(16f),
                    center = Offset(w * 0.5f, h * 0.48f)
                )
            }
        }

        for (s in streamers) {
            if (!s.active || s.age < 0f || s.trailCount < 3) continue
            val life = (s.age / s.lifetime).coerceIn(0f, 1f)
            val alpha = if (life < 0.62f) 0.94f else 0.94f * ((1f - life) / 0.38f).let { it * it }
            if (alpha <= 0.01f) continue
            val n = s.trailCount
            val halfMax = s.widthDp * d * 0.5f
            ribbonPath.rewind()
            for (j in 0 until n) {
                val frac = j.toFloat() / (n - 1).toFloat()
                val hw = halfMax * sin((1f - frac) * (PI * 0.5)).toFloat() * (1f - frac * 0.45f)
                val px = s.trailX[j] * w
                val py = s.trailY[j] * h
                val tx = if (j < n - 1) s.trailX[j + 1] * w - px else px - s.trailX[j - 1] * w
                val ty = if (j < n - 1) s.trailY[j + 1] * h - py else py - s.trailY[j - 1] * h
                val len = hypot(tx, ty).coerceAtLeast(0.001f)
                val nx = -ty / len
                val ny = tx / len
                if (j == 0) ribbonPath.moveTo(px + nx * hw, py + ny * hw) else ribbonPath.lineTo(px + nx * hw, py + ny * hw)
            }
            for (j in n - 1 downTo 0) {
                val frac = j.toFloat() / (n - 1).toFloat()
                val hw = halfMax * sin((1f - frac) * (PI * 0.5)).toFloat() * (1f - frac * 0.45f)
                val px = s.trailX[j] * w
                val py = s.trailY[j] * h
                val tx = if (j < n - 1) s.trailX[j + 1] * w - px else px - s.trailX[j - 1] * w
                val ty = if (j < n - 1) s.trailY[j + 1] * h - py else py - s.trailY[j - 1] * h
                val len = hypot(tx, ty).coerceAtLeast(0.001f)
                val nx = -ty / len
                val ny = tx / len
                ribbonPath.lineTo(px - nx * hw, py - ny * hw)
            }
            ribbonPath.close()
            drawPath(
                path = ribbonPath,
                brush = Brush.linearGradient(
                    0f to s.accent.copy(alpha = alpha),
                    0.5f to s.color.copy(alpha = alpha),
                    1f to s.color.copy(alpha = alpha * 0.14f),
                    start = Offset(s.trailX[0] * w, s.trailY[0] * h),
                    end = Offset(s.trailX[n - 1] * w, s.trailY[n - 1] * h)
                )
            )
        }

        for (i in 0 until liveCount) {
            val p = pool[i]
            if (p.age < 0f) continue
            val px = p.x * w
            val py = p.y * h
            val life = (p.age / p.lifetime).coerceIn(0f, 1f)
            if (p.isConfetti) {
                val alpha = if (life < 0.70f) 1f else ((1f - life) / 0.30f).let { it * it }
                val c = cos(p.tilt)
                val glint = p.foil && abs(c) < 0.22f
                val baseColor = when {
                    glint -> Color.White
                    c >= 0f -> p.front
                    else -> p.back
                }
                val color = baseColor.copy(alpha = alpha * if (glint) 0.98f else 0.94f)
                val pw = p.wDp * d
                val ph = p.hDp * d * abs(c).coerceAtLeast(0.12f)
                if (p.depth > 1.16f || glint) {
                    val bokehR = maxOf(pw, ph) * 1.25f
                    drawCircle(
                        brush = Brush.radialGradient(
                            0f to baseColor.copy(alpha = (alpha * if (glint) 0.42f else 0.20f)),
                            1f to Color.Transparent,
                            center = Offset(px, py),
                            radius = bokehR.coerceAtLeast(2f)
                        ),
                        radius = bokehR.coerceAtLeast(2f),
                        center = Offset(px, py)
                    )
                }
                withTransform({
                    translate(px, py)
                    rotate(p.spin, Offset.Zero)
                }) {
                    when (p.kind) {
                        W_SHAPE_TRIANGLE -> {
                            shapePath.rewind()
                            shapePath.moveTo(0f, -ph * 0.65f)
                            shapePath.lineTo(pw * 0.58f, ph * 0.52f)
                            shapePath.lineTo(-pw * 0.58f, ph * 0.52f)
                            shapePath.close()
                            drawPath(shapePath, color)
                        }
                        W_SHAPE_CIRCLE -> drawOval(color, Offset(-pw * 0.45f, -ph * 0.45f), Size(pw * 0.9f, ph * 0.9f))
                        W_SHAPE_DIAMOND -> {
                            shapePath.rewind()
                            shapePath.moveTo(0f, -ph * 0.62f)
                            shapePath.lineTo(pw * 0.50f, 0f)
                            shapePath.lineTo(0f, ph * 0.62f)
                            shapePath.lineTo(-pw * 0.50f, 0f)
                            shapePath.close()
                            drawPath(shapePath, color)
                        }
                        else -> drawRect(color, Offset(-pw * 0.5f, -ph * 0.5f), Size(pw, ph))
                    }
                    if (glint) {
                        val arm = pw * 0.92f
                        drawLine(Color.White.copy(alpha = alpha * 0.85f), Offset(-arm, 0f), Offset(arm, 0f), strokeWidth = 1.1f * d, cap = StrokeCap.Round)
                        drawLine(Color.White.copy(alpha = alpha * 0.85f), Offset(0f, -arm), Offset(0f, arm), strokeWidth = 1.1f * d, cap = StrokeCap.Round)
                    }
                }
            } else {
                val base = watchSparkColor(life)
                val flicker = 0.72f + 0.28f * sin(p.age * p.flickerFreq + p.flickerPhase)
                val alpha = (base.alpha * flicker).coerceIn(0f, 1f)
                if (alpha <= 0.01f) continue
                if (p.kind == W_SHAPE_STREAK) {
                    val trailSec = p.hDp * (0.55f + 0.55f * (1f - life))
                    val tx = (p.x - p.vx * trailSec) * w
                    val ty = (p.y - p.vy * trailSec) * h
                    val dx = px - tx
                    val dy = py - ty
                    val len = hypot(dx, dy).coerceAtLeast(2.8f * d)
                    val ux = dx / len
                    val uy = dy / len
                    val nx = -uy
                    val ny = ux
                    val hw = (p.wDp * d * 0.52f * (1f - life * 0.5f)).coerceAtLeast(0.65f)
                    val tipX = px + ux * hw * 2.0f
                    val tipY = py + uy * hw * 2.0f
                    val shX = px - ux * len * 0.14f
                    val shY = py - uy * len * 0.14f
                    val tailX = px - ux * len
                    val tailY = py - uy * len
                    val haloColor = lerp(WatchSparkGold, WatchSparkAmber, life)
                    shapePath.rewind()
                    shapePath.moveTo(tipX, tipY)
                    shapePath.lineTo(shX + nx * hw * 3.1f, shY + ny * hw * 3.1f)
                    shapePath.lineTo(tailX, tailY)
                    shapePath.lineTo(shX - nx * hw * 3.1f, shY - ny * hw * 3.1f)
                    shapePath.close()
                    drawPath(
                        path = shapePath,
                        brush = Brush.linearGradient(
                            0f to haloColor.copy(alpha = alpha * 0.50f),
                            0.45f to WatchSparkCrimson.copy(alpha = alpha * 0.24f),
                            1f to Color.Transparent,
                            start = Offset(tipX, tipY),
                            end = Offset(tailX, tailY)
                        )
                    )
                    shapePath.rewind()
                    shapePath.moveTo(tipX, tipY)
                    shapePath.lineTo(shX + nx * hw, shY + ny * hw)
                    shapePath.lineTo(tailX, tailY)
                    shapePath.lineTo(shX - nx * hw, shY - ny * hw)
                    shapePath.close()
                    drawPath(
                        path = shapePath,
                        brush = Brush.linearGradient(
                            0f to WatchSparkHot.copy(alpha = alpha),
                            0.28f to base.copy(alpha = alpha),
                            1f to base.copy(alpha = 0f),
                            start = Offset(tipX, tipY),
                            end = Offset(tailX, tailY)
                        )
                    )
                } else {
                    val r = (p.wDp * d * 0.52f * (1f - life * 0.45f)).coerceAtLeast(0.65f)
                    drawCircle(
                        brush = Brush.radialGradient(
                            0f to WatchSparkAmber.copy(alpha = alpha * 0.55f),
                            1f to Color.Transparent,
                            center = Offset(px, py),
                            radius = (r * 3.2f).coerceAtLeast(1.8f)
                        ),
                        radius = (r * 3.2f).coerceAtLeast(1.8f),
                        center = Offset(px, py)
                    )
                    drawCircle(
                        color = lerp(WatchSparkHot, base, (life * 1.4f).coerceIn(0f, 1f)).copy(alpha = alpha),
                        radius = r,
                        center = Offset(px, py)
                    )
                }
            }
        }
    }
}

package com.example.ui.components

import android.graphics.RuntimeShader
import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.testTag
import com.example.ui.theme.LocalIsDarkTheme
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

enum class ParticleBurstKind {
    CONFETTI,
    DELETE_SPARKS
}

@Immutable
data class NormalizedRect(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float
) {
    val width: Float get() = (right - left).coerceAtLeast(0.04f)
    val height: Float get() = (bottom - top).coerceAtLeast(0.03f)
    val centerX: Float get() = (left + right) * 0.5f
    val centerY: Float get() = (top + bottom) * 0.5f

    companion object {
        val CenterCard = NormalizedRect(0.10f, 0.38f, 0.90f, 0.52f)
    }
}

@Immutable
data class ParticleBurstEvent(
    val id: Long,
    val kind: ParticleBurstKind,
    val origin: NormalizedRect,
    val seed: Long
)

class ParticleBurstController {
    private var nextId = 1L
    private val _events = MutableSharedFlow<ParticleBurstEvent>(extraBufferCapacity = 12)
    val events: SharedFlow<ParticleBurstEvent> = _events.asSharedFlow()

    fun emitConfetti() {
        val id = nextId++
        _events.tryEmit(
            ParticleBurstEvent(
                id = id,
                kind = ParticleBurstKind.CONFETTI,
                origin = NormalizedRect(0.0f, 0.0f, 1.0f, 0.72f),
                seed = System.nanoTime() xor (id * 0x9E3779B9L)
            )
        )
    }

    fun emitDeleteSparks(origin: NormalizedRect = NormalizedRect.CenterCard) {
        val id = nextId++
        val clamped = NormalizedRect(
            left = origin.left.coerceIn(0.02f, 0.92f),
            top = origin.top.coerceIn(0.04f, 0.90f),
            right = origin.right.coerceIn(0.08f, 0.98f),
            bottom = origin.bottom.coerceIn(0.10f, 0.96f)
        )
        _events.tryEmit(
            ParticleBurstEvent(
                id = id,
                kind = ParticleBurstKind.DELETE_SPARKS,
                origin = clamped,
                seed = System.nanoTime() xor (id * 0x517CC1B7L)
            )
        )
    }
}

@Composable
fun rememberParticleBurstController(): ParticleBurstController = remember { ParticleBurstController() }

data class ConfettiStepResult(
    val x: Float,
    val y: Float,
    val vx: Float,
    val vy: Float,
    val tilt: Float,
    val spin: Float,
    val alpha: Float
)

/**
 * Pure integration step for a single tumbling paper confetti piece using exponential air drag,
 * gravity, subtle sinusoidal flutter, and a soft fade over the final 28% of its lifetime.
 */
fun stepConfettiParticle(
    x: Float,
    y: Float,
    vx: Float,
    vy: Float,
    tilt: Float,
    tiltSpeed: Float,
    spin: Float,
    spinSpeed: Float,
    drag: Float,
    gravity: Float,
    flutterPhase: Float,
    flutterAmplitude: Float,
    ageSec: Float,
    lifetimeSec: Float,
    dtSec: Float
): ConfettiStepResult {
    val damping = exp(-drag * dtSec)
    val nextVx = vx * damping + sin((ageSec * 5.6f) + flutterPhase) * flutterAmplitude * dtSec
    val nextVy = (vy + gravity * dtSec) * damping
    val nextX = x + nextVx * dtSec
    val nextY = y + nextVy * dtSec
    val nextTilt = tilt + tiltSpeed * dtSec
    val nextSpin = spin + spinSpeed * dtSec
    val lifeFrac = (ageSec / lifetimeSec.coerceAtLeast(0.001f)).coerceIn(0f, 1f)
    val alpha = if (lifeFrac < 0.72f) 1f else ((1f - lifeFrac) / 0.28f).let { it * it }
    return ConfettiStepResult(
        x = nextX,
        y = nextY,
        vx = nextVx,
        vy = nextVy,
        tilt = nextTilt,
        spin = nextSpin,
        alpha = alpha.coerceIn(0f, 1f)
    )
}

private val SparkWhiteHot = Color(0xFFFFFDF7)
private val SparkChampagne = Color(0xFFFFE5A3)
private val SparkMoltenGold = Color(0xFFFFB732)
private val SparkAmber = Color(0xFFFF7A1A)
private val SparkCrimson = Color(0xFFD92B2B)
private val SparkEmberEnd = Color(0xFF6B1014)

/**
 * Blackbody-inspired cooling curve for incandescent deletion sparks:
 * white-hot -> champagne gold -> molten gold -> rich amber -> crimson -> transparent ember.
 */
fun sparkBlackbodyColor(lifeFraction: Float): Color {
    val t = lifeFraction.coerceIn(0f, 1f)
    val rgb = when {
        t < 0.16f -> lerp(SparkWhiteHot, SparkChampagne, t / 0.16f)
        t < 0.36f -> lerp(SparkChampagne, SparkMoltenGold, (t - 0.16f) / 0.20f)
        t < 0.60f -> lerp(SparkMoltenGold, SparkAmber, (t - 0.36f) / 0.24f)
        t < 0.84f -> lerp(SparkAmber, SparkCrimson, (t - 0.60f) / 0.24f)
        else -> lerp(SparkCrimson, SparkEmberEnd, (t - 0.84f) / 0.16f)
    }
    val alpha = if (t < 0.56f) 1f else ((1f - t) / 0.44f).let { it * it }
    return rgb.copy(alpha = alpha.coerceIn(0f, 1f))
}

internal val FestiveConfettiPalette = listOf(
    Color(0xFF2EE59D), // Mint green
    Color(0xFF29B6F6), // Electric sky blue
    Color(0xFF4D7CFF), // Vivid cobalt
    Color(0xFFFF3D9A), // Hot pink / magenta
    Color(0xFFFFD93D), // Sunny yellow
    Color(0xFFFF6B35), // Coral orange
    Color(0xFFB36BFF), // Vivid violet
    Color(0xFF00E5FF), // Neon cyan
    Color(0xFFFFFFFF)  // Crisp white
)

private val GoldFoilFront = Color(0xFFFFE074)
private val GoldFoilBack = Color(0xFFC49222)
private val SilverFoilFront = Color(0xFFECF4FF)
private val SilverFoilBack = Color(0xFF9EB4CC)

private const val SHAPE_RECT = 0
private const val SHAPE_RIBBON = 1
private const val SHAPE_TRIANGLE = 2
private const val SHAPE_CIRCLE = 3
private const val SHAPE_DIAMOND = 4
private const val SHAPE_SPARK_STREAK = 5
private const val SHAPE_EMBER = 6

private const val STREAMER_POINTS = 18

private class LiveParticle {
    var kind: Int = SHAPE_RECT
    var isConfetti: Boolean = true
    var x: Float = 0f
    var y: Float = 0f
    var vx: Float = 0f
    var vy: Float = 0f
    var widthDp: Float = 8f
    var heightDp: Float = 5f
    var depth: Float = 1f
    var tilt: Float = 0f
    var tiltSpeed: Float = 0f
    var spin: Float = 0f
    var spinSpeed: Float = 0f
    var drag: Float = 1.1f
    var gravity: Float = 0.24f
    var flutterPhase: Float = 0f
    var flutterAmp: Float = 0.22f
    var age: Float = 0f
    var lifetime: Float = 3.8f
    var alpha: Float = 1f
    var frontColor: Color = Color.White
    var backColor: Color = Color.LightGray
    var isFoil: Boolean = false
    var flickerFreq: Float = 0f
    var flickerPhase: Float = 0f
}

private class LiveStreamer {
    var active: Boolean = false
    var age: Float = 0f
    var lifetime: Float = 3.0f
    var x: Float = 0f
    var y: Float = 0f
    var vx: Float = 0f
    var vy: Float = 0f
    var curl: Float = 0f
    var drag: Float = 1.0f
    var gravity: Float = 0.16f
    var widthDp: Float = 4.2f
    var wavePhase: Float = 0f
    var color: Color = Color.White
    var accent: Color = Color.White
    val trailX = FloatArray(STREAMER_POINTS)
    val trailY = FloatArray(STREAMER_POINTS)
    var trailCount: Int = 0
    var sampleAccum: Float = 0f
}

private class DissolveFlash {
    var origin: NormalizedRect = NormalizedRect.CenterCard
    var age: Float = 0f
    var duration: Float = 0.62f
    var seed: Float = 0f
    var active: Boolean = false
}

private const val SPARK_FLASH_AGSL_SOURCE = """
    uniform float2 iResolution;
    uniform float4 uOrigin; // left, top, right, bottom in [0,1]
    uniform float uProgress;
    uniform float uIsDark;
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
        float2 halfExt = max(0.5 * (uOrigin.zw - uOrigin.xy), float2(0.04, 0.02));
        float2 rel = (uv - center) / halfExt;
        float aspect = (halfExt.x * res.x) / max(halfExt.y * res.y, 1.0);
        float2 p = float2(rel.x * aspect, rel.y);

        // Rounded-box SDF around the deleted card region.
        float2 q = abs(p) - float2(max(aspect - 0.55, 0.1), 0.45);
        float boxDist = length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - 0.55;

        float t = clamp(uProgress, 0.0, 1.0);
        float inv = 1.0 - t;
        float n = fbm2(p * 3.4 + float2(uSeed * 11.3, -t * 4.5));

        // Organic expanding burn-ring shockwave.
        float waveR = t * 2.25;
        float ring = exp(-pow((boxDist - waveR + (n - 0.5) * 0.42) * 3.2, 2.0)) * inv * inv;

        // Incandescent core flash right inside the dissolving card.
        float core = exp(-max(boxDist + 0.15, 0.0) * 1.9) * pow(inv, 2.4) * (0.65 + 0.55 * n);

        float3 hotCol = float3(1.0, 0.96, 0.84);
        float3 goldCol = float3(1.0, 0.68, 0.16);
        float3 emberCol = float3(0.92, 0.24, 0.12);

        float3 rgb = mix(emberCol, goldCol, clamp(ring + core * 0.7, 0.0, 1.0));
        rgb = mix(rgb, hotCol, clamp(core * 1.15, 0.0, 1.0));

        // In light mode shift slightly deeper amber-crimson so the flash pops over pale surfaces.
        float3 lightTint = mix(emberCol, goldCol, 0.45);
        rgb = mix(lightTint, rgb, mix(0.45, 1.0, uIsDark));

        float a = clamp((core * 0.52 + ring * 0.42) * mix(0.72, 0.95, uIsDark), 0.0, 0.78);
        return half4(rgb * a, a);
    }
"""

private const val MAX_PARTICLES = 320
private const val MAX_STREAMERS = 36

/**
 * Full-screen non-intercepting particle overlay rendering dense vibrant multicolor confetti with
 * sweeping curved tapered streamers, subtle optical bokeh, metallic foil glints, and razor-sharp
 * incandescent deletion sparks with an AGSL heat-dissolve shockwave. The frame loop exits
 * immediately when all effects settle (zero idle cost).
 */
@Composable
fun ParticleOverlay(
    controller: ParticleBurstController,
    enabled: Boolean,
    modifier: Modifier = Modifier
) {
    val darkTheme = LocalIsDarkTheme.current
    val hdrController = LocalHdrWindowController.current
    val pool = remember { Array(MAX_PARTICLES) { LiveParticle() } }
    val streamers = remember { Array(MAX_STREAMERS) { LiveStreamer() } }
    var liveCount by remember { mutableIntStateOf(0) }
    var liveStreamers by remember { mutableIntStateOf(0) }
    var hasLiveSparks by remember { mutableStateOf(false) }
    var flashActiveState by remember { mutableStateOf(false) }
    var loopGeneration by remember { mutableIntStateOf(0) }
    var frameTick by remember { mutableLongStateOf(0L) }
    val flash = remember { DissolveFlash() }
    val shapePath = remember { Path() }
    val ribbonPath = remember { Path() }
    val hdrSparkBloom = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            HdrGainmapSprites.createRadialBloom(sizePx = 96, maxRatio = 3.2f)
        } else {
            null
        }
    }
    val hdrAdditivePaint = remember { HdrGainmapSprites.newAdditivePaint() }
    val flashShader = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching { RuntimeShader(SPARK_FLASH_AGSL_SOURCE) }.getOrNull()
        } else {
            null
        }
    }
    val flashBrush = remember(flashShader) { flashShader?.let { ShaderBrush(it) } }

    HdrHeadroomEffect(
        tokenId = "delete_sparks",
        active = enabled && hasLiveSparks,
        desiredHeadroom = if (flashActiveState) 2.55f else 1.85f
    )

    fun allocParticle(fallbackIdx: Int): LiveParticle =
        if (liveCount < pool.size) pool[liveCount++] else pool[fallbackIdx % pool.size]

    LaunchedEffect(enabled) {
        if (!enabled) {
            liveCount = 0
            liveStreamers = 0
            hasLiveSparks = false
            flashActiveState = false
            for (s in streamers) s.active = false
            flash.active = false
            frameTick++
        }
    }

    LaunchedEffect(controller, enabled) {
        if (!enabled) return@LaunchedEffect
        controller.events.collect { event ->
            val rng = Random(event.seed)
            when (event.kind) {
                ParticleBurstKind.CONFETTI -> {
                    val count = 128
                    for (i in 0 until count) {
                        val slot = allocParticle(i)
                        val mode = i % 5
                        val depth = 0.62f + rng.nextFloat() * 0.82f
                        val isFoil = rng.nextFloat() < 0.24f
                        val useSilver = isFoil && rng.nextFloat() < 0.38f
                        val base = when {
                            useSilver -> SilverFoilFront
                            isFoil -> GoldFoilFront
                            else -> FestiveConfettiPalette[rng.nextInt(FestiveConfettiPalette.size)]
                        }
                        slot.isConfetti = true
                        slot.isFoil = isFoil
                        slot.depth = depth
                        slot.kind = when (val r = rng.nextFloat()) {
                            in 0f..0.28f -> SHAPE_RECT
                            in 0.28f..0.54f -> SHAPE_TRIANGLE
                            in 0.54f..0.72f -> SHAPE_CIRCLE
                            in 0.72f..0.88f -> SHAPE_RIBBON
                            else -> SHAPE_DIAMOND
                        }
                        when (mode) {
                            0 -> { // Left side cannon sweeping across the viewport
                                slot.x = -0.02f + rng.nextFloat() * 0.08f
                                slot.y = 0.28f + rng.nextFloat() * 0.42f
                                val ang = (-72f + rng.nextFloat() * 64f) * PI / 180.0
                                val spd = (0.58f + rng.nextFloat() * 0.78f) * (0.85f + depth * 0.22f)
                                slot.vx = (cos(ang) * spd).toFloat()
                                slot.vy = (sin(ang) * spd * 0.92f).toFloat() - 0.14f
                                slot.age = -rng.nextFloat() * 0.22f
                            }
                            1 -> { // Right side cannon sweeping across the viewport
                                slot.x = 0.94f + rng.nextFloat() * 0.08f
                                slot.y = 0.28f + rng.nextFloat() * 0.42f
                                val ang = (-172f + rng.nextFloat() * 64f) * PI / 180.0
                                val spd = (0.58f + rng.nextFloat() * 0.78f) * (0.85f + depth * 0.22f)
                                slot.vx = (cos(ang) * spd).toFloat()
                                slot.vy = (sin(ang) * spd * 0.92f).toFloat() - 0.14f
                                slot.age = -rng.nextFloat() * 0.22f
                            }
                            2 -> { // Upper-left burst
                                slot.x = 0.10f + rng.nextFloat() * 0.28f
                                slot.y = 0.04f + rng.nextFloat() * 0.14f
                                val ang = (-60f + rng.nextFloat() * 95f) * PI / 180.0
                                val spd = (0.34f + rng.nextFloat() * 0.56f) * (0.82f + depth * 0.24f)
                                slot.vx = (cos(ang) * spd).toFloat()
                                slot.vy = (sin(ang) * spd * 0.72f).toFloat() - 0.10f
                                slot.age = -rng.nextFloat() * 0.30f
                            }
                            3 -> { // Upper-right burst
                                slot.x = 0.62f + rng.nextFloat() * 0.28f
                                slot.y = 0.04f + rng.nextFloat() * 0.14f
                                val ang = (-215f + rng.nextFloat() * 95f) * PI / 180.0
                                val spd = (0.34f + rng.nextFloat() * 0.56f) * (0.82f + depth * 0.24f)
                                slot.vx = (cos(ang) * spd).toFloat()
                                slot.vy = (sin(ang) * spd * 0.72f).toFloat() - 0.10f
                                slot.age = -rng.nextFloat() * 0.30f
                            }
                            else -> { // Wide cascading top shower for sustained full-screen richness
                                slot.x = 0.02f + rng.nextFloat() * 0.96f
                                slot.y = -0.06f - rng.nextFloat() * 0.10f
                                slot.vx = (rng.nextFloat() - 0.5f) * 0.38f
                                slot.vy = 0.10f + rng.nextFloat() * 0.28f
                                slot.age = -rng.nextFloat() * 0.72f
                            }
                        }
                        slot.widthDp = when (slot.kind) {
                            SHAPE_RIBBON -> 14f + rng.nextFloat() * 8f
                            SHAPE_CIRCLE -> 6.5f + rng.nextFloat() * 5.0f
                            SHAPE_TRIANGLE -> 10.5f + rng.nextFloat() * 6.5f
                            SHAPE_DIAMOND -> 9.0f + rng.nextFloat() * 5.0f
                            else -> 8.5f + rng.nextFloat() * 5.5f
                        } * depth
                        slot.heightDp = when (slot.kind) {
                            SHAPE_RIBBON -> 3.8f + rng.nextFloat() * 2.2f
                            SHAPE_CIRCLE -> slot.widthDp / depth
                            else -> 6.5f + rng.nextFloat() * 4.5f
                        } * depth
                        slot.tilt = rng.nextFloat() * 6.283f
                        slot.tiltSpeed = (4.8f + rng.nextFloat() * 8.2f) * if (rng.nextBoolean()) 1f else -1f
                        slot.spin = rng.nextFloat() * 360f
                        slot.spinSpeed = (75f + rng.nextFloat() * 210f) * if (rng.nextBoolean()) 1f else -1f
                        slot.drag = 0.95f + rng.nextFloat() * 0.65f
                        slot.gravity = (0.20f + rng.nextFloat() * 0.14f) * (0.78f + depth * 0.30f)
                        slot.flutterPhase = rng.nextFloat() * 6.283f
                        slot.flutterAmp = 0.26f + rng.nextFloat() * 0.34f
                        slot.lifetime = 3.25f + rng.nextFloat() * 1.75f
                        slot.alpha = 1f
                        slot.frontColor = base
                        slot.backColor = when {
                            useSilver -> SilverFoilBack
                            isFoil -> GoldFoilBack
                            else -> lerp(base, Color.Black, 0.28f)
                        }
                    }

                    // Sweeping curved tapered streamers (serpentines).
                    val streamerCount = 16
                    for (k in 0 until streamerCount) {
                        val s = streamers.firstOrNull { !it.active } ?: streamers[k % streamers.size]
                        val fromLeft = k % 3 == 0
                        val fromRight = k % 3 == 1
                        s.active = true
                        s.age = -rng.nextFloat() * 0.32f
                        s.lifetime = 2.65f + rng.nextFloat() * 1.35f
                        if (fromLeft) {
                            s.x = -0.02f
                            s.y = 0.22f + rng.nextFloat() * 0.44f
                            val ang = (-58f + rng.nextFloat() * 48f) * PI / 180.0
                            val spd = 0.82f + rng.nextFloat() * 0.56f
                            s.vx = (cos(ang) * spd).toFloat()
                            s.vy = (sin(ang) * spd * 0.85f).toFloat() - 0.12f
                            s.curl = (1.1f + rng.nextFloat() * 1.8f) * if (rng.nextBoolean()) 1f else -1f
                        } else if (fromRight) {
                            s.x = 1.02f
                            s.y = 0.22f + rng.nextFloat() * 0.44f
                            val ang = (-170f + rng.nextFloat() * 48f) * PI / 180.0
                            val spd = 0.82f + rng.nextFloat() * 0.56f
                            s.vx = (cos(ang) * spd).toFloat()
                            s.vy = (sin(ang) * spd * 0.85f).toFloat() - 0.12f
                            s.curl = (1.1f + rng.nextFloat() * 1.8f) * if (rng.nextBoolean()) 1f else -1f
                        } else {
                            s.x = 0.12f + rng.nextFloat() * 0.76f
                            s.y = -0.03f
                            s.vx = (rng.nextFloat() - 0.5f) * 0.65f
                            s.vy = 0.42f + rng.nextFloat() * 0.36f
                            s.curl = (1.4f + rng.nextFloat() * 2.1f) * if (rng.nextBoolean()) 1f else -1f
                        }
                        s.drag = 0.78f + rng.nextFloat() * 0.42f
                        s.gravity = 0.14f + rng.nextFloat() * 0.12f
                        s.widthDp = 3.8f + rng.nextFloat() * 2.4f
                        s.wavePhase = rng.nextFloat() * 6.283f
                        val c = FestiveConfettiPalette[rng.nextInt(FestiveConfettiPalette.size - 1)]
                        s.color = c
                        s.accent = lerp(c, Color.White, 0.48f)
                        s.trailCount = 0
                        s.sampleAccum = 1f
                    }
                    liveStreamers = streamers.count { it.active }
                }

                ParticleBurstKind.DELETE_SPARKS -> {
                    val o = event.origin
                    flash.origin = o
                    flash.age = 0f
                    flash.duration = 0.62f
                    flash.seed = rng.nextFloat()
                    flash.active = true
                    hasLiveSparks = true
                    flashActiveState = true
                    val count = 118
                    for (i in 0 until count) {
                        val slot = allocParticle(i)
                        val isStreak = i < 76
                        val px = o.left + rng.nextFloat() * o.width
                        val py = o.top + rng.nextFloat() * o.height
                        val dx = (px - o.centerX) / (o.width * 0.5f)
                        val dy = (py - o.centerY) / (o.height * 0.5f)
                        val radialAng = rng.nextFloat() * 2.0 * PI
                        slot.isConfetti = false
                        slot.isFoil = false
                        slot.kind = if (isStreak) SHAPE_SPARK_STREAK else SHAPE_EMBER
                        slot.x = px
                        slot.y = py
                        if (isStreak) {
                            val burst = 0.46f + rng.nextFloat() * 0.92f
                            slot.vx = dx * burst + (cos(radialAng) * 0.28).toFloat()
                            slot.vy = dy * (0.28f + rng.nextFloat() * 0.42f) +
                                (sin(radialAng) * 0.24).toFloat() - (0.16f + rng.nextFloat() * 0.34f)
                            slot.widthDp = 1.6f + rng.nextFloat() * 1.9f
                            slot.heightDp = 0.055f + rng.nextFloat() * 0.050f // trail duration in seconds
                            slot.drag = 1.25f + rng.nextFloat() * 0.95f
                            slot.gravity = 0.34f + rng.nextFloat() * 0.30f
                            slot.flutterAmp = 0.06f + rng.nextFloat() * 0.08f
                            slot.age = -rng.nextFloat() * 0.09f
                            slot.lifetime = 1.15f + rng.nextFloat() * 0.95f
                            slot.flickerFreq = 22f + rng.nextFloat() * 26f
                        } else {
                            // Slow-drifting hot crackle embers that swirl and float upward like fire ash.
                            val rising = rng.nextFloat() < 0.72f
                            slot.vx = dx * (0.12f + rng.nextFloat() * 0.22f) + (rng.nextFloat() - 0.5f) * 0.26f
                            slot.vy = if (rising) {
                                -(0.14f + rng.nextFloat() * 0.28f)
                            } else {
                                0.06f + rng.nextFloat() * 0.16f
                            }
                            slot.widthDp = 1.2f + rng.nextFloat() * 2.1f
                            slot.heightDp = slot.widthDp
                            slot.drag = 0.90f + rng.nextFloat() * 0.65f
                            slot.gravity = if (rising) -(0.10f + rng.nextFloat() * 0.12f) else 0.10f + rng.nextFloat() * 0.10f
                            slot.flutterAmp = 0.28f + rng.nextFloat() * 0.32f
                            slot.age = -rng.nextFloat() * 0.18f
                            slot.lifetime = 1.65f + rng.nextFloat() * 1.00f
                            slot.flickerFreq = 16f + rng.nextFloat() * 20f
                        }
                        slot.flutterPhase = rng.nextFloat() * 6.283f
                        slot.flickerPhase = rng.nextFloat() * 6.283f
                        slot.depth = 0.75f + rng.nextFloat() * 0.60f
                        slot.alpha = 1f
                    }
                }
            }
            loopGeneration++
        }
    }

    LaunchedEffect(loopGeneration, enabled) {
        if (!enabled || (liveCount == 0 && liveStreamers == 0 && !flash.active)) return@LaunchedEffect
        var prevNanos = 0L
        while (liveCount > 0 || liveStreamers > 0 || flash.active) {
            withFrameNanos { nowNanos ->
                val dt = if (prevNanos == 0L) 0.016f else ((nowNanos - prevNanos) / 1_000_000_000f).coerceIn(0.001f, 0.04f)
                prevNanos = nowNanos

                if (flash.active) {
                    flash.age += dt
                    if (flash.age >= flash.duration) flash.active = false
                }

                var anySpark = flash.active
                var i = 0
                while (i < liveCount) {
                    val p = pool[i]
                    p.age += dt
                    if (p.age < 0f) {
                        if (!p.isConfetti) anySpark = true
                        i++
                        continue
                    }
                    if (p.age >= p.lifetime || p.y > 1.22f || (p.y < -0.28f && !p.isConfetti)) {
                        val last = liveCount - 1
                        if (i != last) {
                            val swap = pool[i]
                            pool[i] = pool[last]
                            pool[last] = swap
                        }
                        liveCount--
                        continue
                    }
                    if (p.isConfetti) {
                        val next = stepConfettiParticle(
                            x = p.x,
                            y = p.y,
                            vx = p.vx,
                            vy = p.vy,
                            tilt = p.tilt,
                            tiltSpeed = p.tiltSpeed,
                            spin = p.spin,
                            spinSpeed = p.spinSpeed,
                            drag = p.drag,
                            gravity = p.gravity,
                            flutterPhase = p.flutterPhase,
                            flutterAmplitude = p.flutterAmp,
                            ageSec = p.age,
                            lifetimeSec = p.lifetime,
                            dtSec = dt
                        )
                        p.x = next.x
                        p.y = next.y
                        p.vx = next.vx
                        p.vy = next.vy
                        p.tilt = next.tilt
                        p.spin = next.spin
                        p.alpha = next.alpha
                    } else {
                        anySpark = true
                        val damping = exp(-p.drag * dt)
                        val turb = sin(p.age * 7.5f + p.flutterPhase) * p.flutterAmp
                        p.vx = (p.vx + turb * dt) * damping
                        p.vy = (p.vy + p.gravity * dt) * damping
                        p.x += p.vx * dt
                        p.y += p.vy * dt
                    }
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
                    // Gentle swirling velocity rotation creates graceful curling serpentine arcs.
                    val rot = (s.curl * (1f - s.age / s.lifetime) + sin(s.age * 5.2f + s.wavePhase) * 0.9f) * dt
                    val cr = cos(rot)
                    val sr = sin(rot)
                    val rvx = s.vx * cr - s.vy * sr
                    val rvy = s.vx * sr + s.vy * cr
                    val damp = exp(-s.drag * dt)
                    s.vx = rvx * damp
                    s.vy = (rvy + s.gravity * dt) * damp
                    s.x += s.vx * dt
                    s.y += s.vy * dt
                    s.sampleAccum += dt
                    if (s.sampleAccum >= 0.018f || s.trailCount == 0) {
                        s.sampleAccum = 0f
                        val cap = minOf(s.trailCount, STREAMER_POINTS - 1)
                        for (t in cap downTo 1) {
                            s.trailX[t] = s.trailX[t - 1]
                            s.trailY[t] = s.trailY[t - 1]
                        }
                        s.trailX[0] = s.x
                        s.trailY[0] = s.y
                        if (s.trailCount < STREAMER_POINTS) s.trailCount++
                    }
                    activeStreams++
                }
                liveStreamers = activeStreams
                if (hasLiveSparks != anySpark) hasLiveSparks = anySpark
                if (flashActiveState != flash.active) flashActiveState = flash.active
                frameTick++
            }
        }
        hasLiveSparks = false
        flashActiveState = false
    }

    if (!enabled || (liveCount == 0 && liveStreamers == 0 && !flash.active)) return

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .testTag("particle_overlay_canvas")
    ) {
        @Suppress("UNUSED_VARIABLE")
        val tick = frameTick
        val w = size.width
        val h = size.height
        val dpScale = density

        // 1. AGSL incandescent heat-dissolve flash & expanding shockwave (or radial fallback).
        if (flash.active && w > 0f && h > 0f) {
            val t = (flash.age / flash.duration).coerceIn(0f, 1f)
            val o = flash.origin
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && flashShader != null && flashBrush != null) {
                flashShader.setFloatUniform("iResolution", w, h)
                flashShader.setFloatUniform("uOrigin", o.left, o.top, o.right, o.bottom)
                flashShader.setFloatUniform("uProgress", t)
                flashShader.setFloatUniform("uIsDark", if (darkTheme) 1f else 0f)
                flashShader.setFloatUniform("uSeed", flash.seed)
                drawRect(brush = flashBrush)
            } else {
                val a = (1f - t) * (1f - t) * if (darkTheme) 0.42f else 0.30f
                val cx = o.centerX * w
                val cy = o.centerY * h
                val rx = (o.width * w * (0.65f + t * 0.55f)).coerceAtLeast(36f)
                drawCircle(
                    brush = Brush.radialGradient(
                        0.0f to SparkChampagne.copy(alpha = a),
                        0.45f to SparkAmber.copy(alpha = a * 0.58f),
                        1.0f to Color.Transparent,
                        center = Offset(cx, cy),
                        radius = rx
                    ),
                    radius = rx,
                    center = Offset(cx, cy)
                )
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE &&
                hdrController.isHdrActive &&
                hdrSparkBloom != null
            ) {
                val bloomAlpha = (1f - t) * (1f - t) * if (darkTheme) 0.65f else 0.38f
                val rx = (o.width * w * (0.48f + t * 0.35f)).coerceAtLeast(36f)
                val ry = (o.height * h * (0.95f + t * 0.55f)).coerceAtLeast(28f)
                drawIntoCanvas { canvas ->
                    HdrGainmapSprites.drawCentered(
                        canvas = canvas.nativeCanvas,
                        bitmap = hdrSparkBloom,
                        paint = hdrAdditivePaint,
                        cx = o.centerX * w,
                        cy = o.centerY * h,
                        radiusX = rx,
                        radiusY = ry,
                        alpha = bloomAlpha
                    )
                }
            }
        }

        // 2. Sweeping curved tapered streamers (drawn as smooth variable-width ribbon polygons).
        if (liveStreamers > 0) {
            for (s in streamers) {
                if (!s.active || s.age < 0f || s.trailCount < 3) continue
                val life = (s.age / s.lifetime).coerceIn(0f, 1f)
                val alpha = if (life < 0.65f) 0.94f else 0.94f * ((1f - life) / 0.35f).let { it * it }
                if (alpha <= 0.01f) continue
                val n = s.trailCount
                val halfMax = s.widthDp * dpScale * 0.5f
                ribbonPath.rewind()
                for (j in 0 until n) {
                    val frac = j.toFloat() / (n - 1).toFloat()
                    // Taper gracefully: slightly rounded tip, full body, razor-fine trailing tail.
                    val taper = sin((1f - frac) * (PI * 0.5)).toFloat() * (1f - frac * 0.45f)
                    val hw = halfMax * taper
                    val px = s.trailX[j] * w
                    val py = s.trailY[j] * h
                    val nx: Float
                    val ny: Float
                    if (j < n - 1) {
                        val tx = s.trailX[j + 1] * w - px
                        val ty = s.trailY[j + 1] * h - py
                        val len = hypot(tx, ty).coerceAtLeast(0.001f)
                        nx = -ty / len
                        ny = tx / len
                    } else {
                        val tx = px - s.trailX[j - 1] * w
                        val ty = py - s.trailY[j - 1] * h
                        val len = hypot(tx, ty).coerceAtLeast(0.001f)
                        nx = -ty / len
                        ny = tx / len
                    }
                    if (j == 0) {
                        ribbonPath.moveTo(px + nx * hw, py + ny * hw)
                    } else {
                        ribbonPath.lineTo(px + nx * hw, py + ny * hw)
                    }
                }
                for (j in n - 1 downTo 0) {
                    val frac = j.toFloat() / (n - 1).toFloat()
                    val taper = sin((1f - frac) * (PI * 0.5)).toFloat() * (1f - frac * 0.45f)
                    val hw = halfMax * taper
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
                val head = Offset(s.trailX[0] * w, s.trailY[0] * h)
                val tail = Offset(s.trailX[n - 1] * w, s.trailY[n - 1] * h)
                drawPath(
                    path = ribbonPath,
                    brush = Brush.linearGradient(
                        0f to s.accent.copy(alpha = alpha),
                        0.45f to s.color.copy(alpha = alpha),
                        1f to s.color.copy(alpha = alpha * 0.15f),
                        start = head,
                        end = tail
                    )
                )
            }
        }

        // 3. Confetti pieces & razor-sharp incandescent sparks.
        for (i in 0 until liveCount) {
            val p = pool[i]
            if (p.age < 0f) continue
            val px = p.x * w
            val py = p.y * h
            if (p.isConfetti) {
                val cosTilt = cos(p.tilt)
                val absCos = abs(cosTilt).coerceAtLeast(0.10f)
                val isGlint = p.isFoil && abs(cosTilt) < 0.22f
                val baseColor = when {
                    isGlint -> Color.White
                    cosTilt >= 0f -> p.frontColor
                    else -> p.backColor
                }
                val color = baseColor.copy(alpha = (p.alpha * if (isGlint) 0.98f else 0.94f).coerceIn(0f, 1f))
                val pw = p.widthDp * dpScale
                val ph = p.heightDp * dpScale * absCos

                // Subtle soft optical bokeh halo on near-plane foreground pieces (and foil glints).
                if (p.depth > 1.18f || isGlint) {
                    val bokehA = if (isGlint) 0.42f * p.alpha else 0.18f * p.alpha * ((p.depth - 1.18f) / 0.26f)
                    val bokehR = maxOf(pw, ph) * if (isGlint) 1.35f else 1.15f
                    drawCircle(
                        brush = Brush.radialGradient(
                            0f to baseColor.copy(alpha = bokehA.coerceIn(0f, 0.5f)),
                            1f to Color.Transparent,
                            center = Offset(px, py),
                            radius = bokehR.coerceAtLeast(2f)
                        ),
                        radius = bokehR.coerceAtLeast(2f),
                        center = Offset(px, py)
                    )
                }

                withTransform({
                    translate(left = px, top = py)
                    rotate(degrees = p.spin, pivot = Offset.Zero)
                }) {
                    when (p.kind) {
                        SHAPE_TRIANGLE -> {
                            shapePath.rewind()
                            shapePath.moveTo(0f, -ph * 0.68f)
                            shapePath.lineTo(pw * 0.60f, ph * 0.54f)
                            shapePath.lineTo(-pw * 0.60f, ph * 0.54f)
                            shapePath.close()
                            drawPath(shapePath, color = color)
                        }
                        SHAPE_CIRCLE -> {
                            drawOval(
                                color = color,
                                topLeft = Offset(-pw * 0.46f, -ph * 0.46f),
                                size = Size(pw * 0.92f, ph * 0.92f)
                            )
                        }
                        SHAPE_DIAMOND -> {
                            shapePath.rewind()
                            shapePath.moveTo(0f, -ph * 0.65f)
                            shapePath.lineTo(pw * 0.52f, 0f)
                            shapePath.lineTo(0f, ph * 0.65f)
                            shapePath.lineTo(-pw * 0.52f, 0f)
                            shapePath.close()
                            drawPath(shapePath, color = color)
                        }
                        else -> {
                            drawRect(
                                color = color,
                                topLeft = Offset(-pw * 0.5f, -ph * 0.5f),
                                size = Size(pw, ph)
                            )
                        }
                    }
                    // Crisp specular star glint on flashing foil pieces.
                    if (isGlint) {
                        val arm = pw * 0.95f
                        drawLine(Color.White.copy(alpha = p.alpha * 0.85f), Offset(-arm, 0f), Offset(arm, 0f), strokeWidth = 1.2f * dpScale, cap = StrokeCap.Round)
                        drawLine(Color.White.copy(alpha = p.alpha * 0.85f), Offset(0f, -arm), Offset(0f, arm), strokeWidth = 1.2f * dpScale, cap = StrokeCap.Round)
                    }
                }
            } else {
                val lifeFrac = (p.age / p.lifetime).coerceIn(0f, 1f)
                val baseSpark = sparkBlackbodyColor(lifeFrac)
                val flicker = 0.72f + 0.28f * sin(p.age * p.flickerFreq + p.flickerPhase)
                val alpha = (baseSpark.alpha * flicker).coerceIn(0f, 1f)
                if (alpha <= 0.01f) continue

                if (p.kind == SHAPE_SPARK_STREAK) {
                    val trailSec = p.heightDp * (0.55f + 0.55f * (1f - lifeFrac))
                    val tailX = (p.x - p.vx * trailSec) * w
                    val tailY = (p.y - p.vy * trailSec) * h
                    val dx = px - tailX
                    val dy = py - tailY
                    val len = hypot(dx, dy).coerceAtLeast(3.5f * dpScale)
                    val ux = dx / len
                    val uy = dy / len
                    val nx = -uy
                    val ny = ux
                    val halfW = (p.widthDp * dpScale * 0.55f * (1f - lifeFrac * 0.55f)).coerceAtLeast(0.75f)
                    val tipX = px + ux * halfW * 2.2f
                    val tipY = py + uy * halfW * 2.2f
                    val shoulderX = px - ux * len * 0.14f
                    val shoulderY = py - uy * len * 0.14f
                    val realTailX = px - ux * len
                    val realTailY = py - uy * len

                    // Contrast-tuned incandescent halo sheath (deeper molten amber in light mode).
                    val haloColor = if (darkTheme) {
                        lerp(SparkMoltenGold, SparkAmber, lifeFrac)
                    } else {
                        lerp(SparkAmber, SparkCrimson, lifeFrac)
                    }
                    val haloW = halfW * if (darkTheme) 3.1f else 2.6f
                    shapePath.rewind()
                    shapePath.moveTo(tipX, tipY)
                    shapePath.lineTo(shoulderX + nx * haloW, shoulderY + ny * haloW)
                    shapePath.lineTo(realTailX, realTailY)
                    shapePath.lineTo(shoulderX - nx * haloW, shoulderY - ny * haloW)
                    shapePath.close()
                    drawPath(
                        path = shapePath,
                        brush = Brush.linearGradient(
                            0f to haloColor.copy(alpha = alpha * if (darkTheme) 0.48f else 0.62f),
                            0.45f to SparkCrimson.copy(alpha = alpha * if (darkTheme) 0.22f else 0.34f),
                            1f to Color.Transparent,
                            start = Offset(tipX, tipY),
                            end = Offset(realTailX, realTailY)
                        )
                    )

                    // Razor-sharp tapered incandescent needle core.
                    shapePath.rewind()
                    shapePath.moveTo(tipX, tipY)
                    shapePath.lineTo(shoulderX + nx * halfW, shoulderY + ny * halfW)
                    shapePath.lineTo(realTailX, realTailY)
                    shapePath.lineTo(shoulderX - nx * halfW, shoulderY - ny * halfW)
                    shapePath.close()
                    drawPath(
                        path = shapePath,
                        brush = Brush.linearGradient(
                            0f to SparkWhiteHot.copy(alpha = alpha),
                            0.28f to baseSpark.copy(alpha = alpha),
                            1f to baseSpark.copy(alpha = 0f),
                            start = Offset(tipX, tipY),
                            end = Offset(realTailX, realTailY)
                        )
                    )
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE &&
                        hdrController.isHdrActive &&
                        hdrSparkBloom != null &&
                        lifeFrac < 0.35f
                    ) {
                        val tipAlpha = (1f - lifeFrac / 0.35f) * alpha * if (darkTheme) 0.85f else 0.48f
                        val tipRadius = (halfW * 3.8f).coerceAtLeast(4f)
                        drawIntoCanvas { canvas ->
                            HdrGainmapSprites.drawCentered(
                                canvas = canvas.nativeCanvas,
                                bitmap = hdrSparkBloom,
                                paint = hdrAdditivePaint,
                                cx = tipX,
                                cy = tipY,
                                radiusX = tipRadius,
                                alpha = tipAlpha
                            )
                        }
                    }
                } else {
                    // Drifting hot crackle ember with crisp core and soft warm aura.
                    val r = (p.widthDp * dpScale * 0.55f * (1f - lifeFrac * 0.45f)).coerceAtLeast(0.75f)
                    val auraColor = if (darkTheme) SparkAmber else SparkCrimson
                    drawCircle(
                        brush = Brush.radialGradient(
                            0f to auraColor.copy(alpha = alpha * if (darkTheme) 0.52f else 0.58f),
                            1f to Color.Transparent,
                            center = Offset(px, py),
                            radius = (r * 3.4f).coerceAtLeast(2f)
                        ),
                        radius = (r * 3.4f).coerceAtLeast(2f),
                        center = Offset(px, py)
                    )
                    drawCircle(
                        color = lerp(SparkWhiteHot, baseSpark, (lifeFrac * 1.4f).coerceIn(0f, 1f)).copy(alpha = alpha),
                        radius = r,
                        center = Offset(px, py)
                    )
                }
            }
        }
    }
}

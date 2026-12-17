package com.example.wear.ui.components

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
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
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
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

@Immutable
data class WatchVisualEffectsConfig(
    val auroraBackdrop: Boolean = false,
    val confettiAndSparks: Boolean = true,
    val glowProgressRings: Boolean = true,
    val shimmerLoading: Boolean = true,
    val cardTilt3d: Boolean = false,
    val reducedMotion: Boolean = false,
    val isAmbient: Boolean = false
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

private const val WATCH_AURORA_AGSL = """
    uniform float2 iResolution;
    uniform float iPhase;
    uniform float4 uBase;
    uniform float4 uColorA;
    uniform float4 uColorB;

    float hash21(float2 p) {
        p = fract(p * float2(123.34, 456.21));
        p += dot(p, p + 45.32);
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

    half4 main(float2 fragCoord) {
        float2 res = max(iResolution, float2(1.0, 1.0));
        float2 uv = fragCoord / res;
        float2 p = uv - 0.5;

        float c = cos(iPhase);
        float s = sin(iPhase);
        float2 warp = float2(
            vnoise(p * 3.0 + float2(c * 0.45, s * 0.35)),
            vnoise(p * 2.8 + float2(-s * 0.40 + 3.2, c * 0.42 - 1.9))
        ) - 0.5;
        float2 q = p + warp * 0.22;

        float lobeA = exp(-dot(q - float2(-0.18 + 0.10 * c, -0.20 + 0.08 * s), q - float2(-0.18 + 0.10 * c, -0.20 + 0.08 * s)) * 7.5);
        float lobeB = exp(-dot(q - float2(0.18 - 0.09 * s, 0.16 + 0.09 * c), q - float2(0.18 - 0.09 * s, 0.16 + 0.09 * c)) * 8.0);

        float3 col = uBase.rgb;
        col = mix(col, uColorA.rgb, clamp(lobeA * uColorA.a, 0.0, 0.18));
        col = mix(col, uColorB.rgb, clamp(lobeB * uColorB.a, 0.0, 0.15));

        // Strong OLED-friendly circular vignette keeping round bezel pure black.
        float r = length(p) * 2.0;
        float vig = 1.0 - smoothstep(0.62, 1.02, r);
        col = mix(uBase.rgb, col, vig);

        float dither = (hash21(fragCoord + float2(iPhase * 11.0, 2.3)) - hash21(fragCoord + float2(5.1, iPhase * 13.0))) * (0.5 / 255.0);
        return half4(clamp(col + dither, 0.0, 1.0), 1.0);
    }
"""

@Composable
fun WatchAuroraBackdrop(
    enabled: Boolean,
    reducedMotion: Boolean,
    isAmbient: Boolean,
    modifier: Modifier = Modifier
) {
    if (!enabled || isAmbient) return
    val scheme = MaterialTheme.colorScheme
    val base = Color.Black
    val colorA = scheme.primary
    val colorB = scheme.tertiary
    val alphaA = 0.13f
    val alphaB = 0.10f

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !reducedMotion) {
        val shader = remember { runCatching { RuntimeShader(WATCH_AURORA_AGSL) }.getOrNull() }
        if (shader != null) {
            val brush = remember(shader) { ShaderBrush(shader) }
            val transition = rememberInfiniteTransition(label = "watch_aurora")
            val phase by transition.animateFloat(
                initialValue = 0f,
                targetValue = (2.0 * PI).toFloat(),
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 26_000, easing = LinearEasing),
                    repeatMode = RepeatMode.Restart
                ),
                label = "watch_aurora_phase"
            )
            Spacer(
                modifier = modifier
                    .fillMaxSize()
                    .drawBehind {
                        if (size.width > 0f && size.height > 0f) {
                            shader.setFloatUniform("iResolution", size.width, size.height)
                            shader.setFloatUniform("iPhase", phase)
                            shader.setFloatUniform("uBase", base.red, base.green, base.blue, 1f)
                            shader.setFloatUniform("uColorA", colorA.red, colorA.green, colorA.blue, alphaA)
                            shader.setFloatUniform("uColorB", colorB.red, colorB.green, colorB.blue, alphaB)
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
            .drawWithCache {
                val minDim = min(size.width, size.height).coerceAtLeast(1f)
                val bA = Brush.radialGradient(
                    colors = listOf(colorA.copy(alpha = alphaA), Color.Transparent),
                    center = Offset(size.width * 0.34f, size.height * 0.30f),
                    radius = minDim * 0.56f
                )
                val bB = Brush.radialGradient(
                    colors = listOf(colorB.copy(alpha = alphaB), Color.Transparent),
                    center = Offset(size.width * 0.68f, size.height * 0.68f),
                    radius = minDim * 0.52f
                )
                onDrawBehind {
                    drawRect(color = base)
                    drawRect(brush = bA)
                    drawRect(brush = bB)
                }
            }
            .testTag("watch_aurora_backdrop")
    )
}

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

    Spacer(
        modifier = modifier.drawWithCache {
            val strokePx = strokeWidth.toPx().coerceAtLeast(2f)
            val inset = strokePx * 1.1f
            val diameter = (min(size.width, size.height) - inset * 2f).coerceAtLeast(4f)
            val radius = diameter / 2f
            val center = Offset(size.width / 2f, size.height / 2f)
            val topLeft = Offset(center.x - radius, center.y - radius)
            val arcSize = Size(diameter, diameter)

            val trackStroke = Stroke(width = strokePx, cap = StrokeCap.Round)
            val mainStroke = Stroke(width = strokePx, cap = StrokeCap.Round)
            val halo1 = Stroke(width = strokePx * 1.45f, cap = StrokeCap.Round)
            val halo2 = Stroke(width = strokePx * 2.15f, cap = StrokeCap.Round)
            val halo3 = Stroke(width = strokePx * 2.85f, cap = StrokeCap.Round)
            val crestInset = strokePx * 0.16f
            val crestD = (diameter - crestInset * 2f).coerceAtLeast(2f)
            val crestTopLeft = Offset(center.x - crestD / 2f, center.y - crestD / 2f)
            val crestSize = Size(crestD, crestD)
            val crestStroke = Stroke(width = (strokePx * 0.24f).coerceAtLeast(0.9f), cap = StrokeCap.Round)

            val tailColor = lerp(color, Color.Black, 0.28f)
            val headColor = lerp(color, Color.White, 0.28f)
            val sweepBrush = Brush.sweepGradient(
                0.0f to tailColor,
                0.68f to color,
                1.0f to headColor,
                center = center
            )
            val tipRadius = (strokePx * 0.26f).coerceAtLeast(1.1f)

            onDrawBehind {
                drawArc(trackColor, 0f, 360f, false, topLeft, arcSize, style = trackStroke)
                val sweep = animated * 360f
                if (sweep > 0.4f) {
                    val presence = (sweep / 36f).coerceIn(0f, 1f)
                    if (showGlow) {
                        drawArc(color.copy(alpha = 0.05f * presence), -90f, sweep, false, topLeft, arcSize, style = halo3)
                        drawArc(color.copy(alpha = 0.11f * presence), -90f, sweep, false, topLeft, arcSize, style = halo2)
                        drawArc(color.copy(alpha = 0.20f * presence), -90f, sweep, false, topLeft, arcSize, style = halo1)
                    }
                    withTransform({ rotate(-90f, center) }) {
                        drawArc(sweepBrush, 0f, sweep, false, topLeft, arcSize, style = mainStroke)
                    }
                    if (sweep > 10f) {
                        drawArc(Color.White.copy(alpha = 0.30f), -90f, sweep, false, crestTopLeft, crestSize, style = crestStroke)
                    }
                    if (showGlow && sweep > 4f) {
                        val rad = (sweep - 90f) * PI / 180.0
                        drawCircle(
                            color = Color.White.copy(alpha = 0.85f * presence),
                            radius = tipRadius,
                            center = Offset(center.x + (cos(rad) * radius).toFloat(), center.y + (sin(rad) * radius).toFloat())
                        )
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

@Composable
fun Modifier.watchCardTilt3d(
    enabled: Boolean = true,
    maxDegrees: Float = 3.2f,
    shape: Shape = RoundedCornerShape(22.dp)
): Modifier {
    val effects = LocalWatchVisualEffectsConfig.current
    if (!enabled || !effects.cardTilt3d || effects.reducedMotion || effects.isAmbient) return this

    var cardSize by remember { mutableStateOf(IntSize.Zero) }
    var targetX by remember { mutableFloatStateOf(0f) }
    var targetY by remember { mutableFloatStateOf(0f) }
    var targetPress by remember { mutableFloatStateOf(0f) }

    val spec = remember { spring<Float>(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow) }
    val tiltX by animateFloatAsState(targetValue = targetX, animationSpec = spec, label = "wt_x")
    val tiltY by animateFloatAsState(targetValue = targetY, animationSpec = spec, label = "wt_y")
    val press by animateFloatAsState(targetValue = targetPress, animationSpec = spec, label = "wt_p")

    return this
        .onSizeChanged { cardSize = it }
        .pointerInput(maxDegrees) {
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val active = event.changes.firstOrNull { it.pressed }
                    if (active != null && cardSize.width > 0 && cardSize.height > 0) {
                        val nx = ((active.position.x / cardSize.width) * 2f - 1f).coerceIn(-1f, 1f)
                        val ny = ((active.position.y / cardSize.height) * 2f - 1f).coerceIn(-1f, 1f)
                        targetY = nx * maxDegrees
                        targetX = -ny * maxDegrees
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
            rotationX = tiltX
            rotationY = tiltY
            cameraDistance = 12f * density
        }
        .clip(shape)
        .drawWithContent {
            drawContent()
            if (press > 0.01f && size.width > 0f && size.height > 0f) {
                drawRect(
                    brush = Brush.radialGradient(
                        0f to Color.White.copy(alpha = 0.075f * press),
                        1f to Color.Transparent,
                        center = Offset(size.width * 0.5f, size.height * 0.42f),
                        radius = size.maxDimension * 0.8f
                    )
                )
            }
        }
}

private class WatchLiveParticle {
    var isConfetti = true
    var isTriangle = false
    var x = 0f
    var y = 0f
    var vx = 0f
    var vy = 0f
    var wDp = 6f
    var hDp = 4f
    var tilt = 0f
    var tiltSpeed = 0f
    var spin = 0f
    var spinSpeed = 0f
    var drag = 1.6f
    var gravity = 0.5f
    var age = 0f
    var lifetime = 1.8f
    var front = Color.White
    var back = Color.Gray
    var foil = false
}

private val WatchGoldFoil = Color(0xFFE9C97E)
private val WatchGoldBack = Color(0xFFB39148)
private val WatchSparkHot = Color(0xFFFFFBF2)
private val WatchSparkGold = Color(0xFFFFDF9B)
private val WatchSparkAmber = Color(0xFFFF963D)
private val WatchSparkCoral = Color(0xFFE55B48)

private fun watchSparkColor(t: Float): Color {
    val c = t.coerceIn(0f, 1f)
    val rgb = when {
        c < 0.24f -> lerp(WatchSparkHot, WatchSparkGold, c / 0.24f)
        c < 0.58f -> lerp(WatchSparkGold, WatchSparkAmber, (c - 0.24f) / 0.34f)
        else -> lerp(WatchSparkAmber, WatchSparkCoral, (c - 0.58f) / 0.42f)
    }
    val alpha = if (c < 0.55f) 1f else ((1f - c) / 0.45f).let { it * it }
    return rgb.copy(alpha = alpha.coerceIn(0f, 1f))
}

@Composable
fun WatchParticleOverlay(
    controller: WatchParticleController,
    enabled: Boolean,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val palette = remember(scheme.primary, scheme.secondary, scheme.tertiary) {
        listOf(scheme.primary, scheme.secondary, scheme.tertiary, Color(0xFFF6F1E7))
    }
    val pool = remember { Array(80) { WatchLiveParticle() } }
    var liveCount by remember { mutableIntStateOf(0) }
    var generation by remember { mutableIntStateOf(0) }
    var frameTick by remember { mutableLongStateOf(0L) }
    val triPath = remember { Path() }

    LaunchedEffect(enabled) {
        if (!enabled) {
            liveCount = 0
            frameTick++
        }
    }

    LaunchedEffect(controller, enabled, palette) {
        if (!enabled) return@LaunchedEffect
        controller.events.collect { event ->
            val rng = Random(event.seed)
            when (event.kind) {
                WatchParticleKind.CONFETTI -> {
                    for (i in 0 until 26) {
                        val p = if (liveCount < pool.size) pool[liveCount++] else pool[i % pool.size]
                        val angle = (-150f + rng.nextFloat() * 120f) * PI / 180.0
                        val speed = 0.48f + rng.nextFloat() * 0.52f
                        val foil = rng.nextFloat() < 0.22f
                        val base = if (foil) WatchGoldFoil else palette[rng.nextInt(palette.size)]
                        p.isConfetti = true
                        p.isTriangle = rng.nextFloat() < 0.28f
                        p.foil = foil
                        p.x = 0.36f + rng.nextFloat() * 0.28f
                        p.y = 0.26f + rng.nextFloat() * 0.12f
                        p.vx = (cos(angle) * speed).toFloat()
                        p.vy = (sin(angle) * speed * 0.85f).toFloat() - 0.08f
                        p.wDp = 5.5f + rng.nextFloat() * 3.5f
                        p.hDp = 3.2f + rng.nextFloat() * 2.4f
                        p.tilt = rng.nextFloat() * 6.283f
                        p.tiltSpeed = (6f + rng.nextFloat() * 7f) * if (rng.nextBoolean()) 1f else -1f
                        p.spin = rng.nextFloat() * 360f
                        p.spinSpeed = (100f + rng.nextFloat() * 180f) * if (rng.nextBoolean()) 1f else -1f
                        p.drag = 1.45f + rng.nextFloat() * 0.7f
                        p.gravity = 0.58f + rng.nextFloat() * 0.22f
                        p.age = 0f
                        p.lifetime = 1.45f + rng.nextFloat() * 0.75f
                        p.front = base
                        p.back = if (foil) WatchGoldBack else lerp(base, Color.Black, 0.30f)
                    }
                }
                WatchParticleKind.DELETE_SPARKS -> {
                    for (i in 0 until 24) {
                        val p = if (liveCount < pool.size) pool[liveCount++] else pool[i % pool.size]
                        val angle = rng.nextFloat() * 2.0 * PI
                        val isStreak = i < 15
                        val speed = if (isStreak) 0.32f + rng.nextFloat() * 0.42f else 0.14f + rng.nextFloat() * 0.22f
                        p.isConfetti = false
                        p.isTriangle = !isStreak
                        p.x = 0.36f + rng.nextFloat() * 0.28f
                        p.y = 0.40f + rng.nextFloat() * 0.20f
                        p.vx = (cos(angle) * speed).toFloat()
                        p.vy = (sin(angle) * speed).toFloat() - 0.12f
                        p.wDp = if (isStreak) 1.8f + rng.nextFloat() * 1.2f else 1.8f + rng.nextFloat() * 1.6f
                        p.hDp = 0.045f + rng.nextFloat() * 0.025f
                        p.drag = 2.4f + rng.nextFloat() * 1.2f
                        p.gravity = if (isStreak) 0.42f else 0.14f
                        p.age = 0f
                        p.lifetime = if (isStreak) 0.44f + rng.nextFloat() * 0.28f else 0.58f + rng.nextFloat() * 0.30f
                    }
                }
            }
            generation++
        }
    }

    LaunchedEffect(generation, enabled) {
        if (!enabled || liveCount == 0) return@LaunchedEffect
        var prev = 0L
        while (liveCount > 0) {
            withFrameNanos { now ->
                val dt = if (prev == 0L) 0.016f else ((now - prev) / 1_000_000_000f).coerceIn(0.001f, 0.04f)
                prev = now
                var i = 0
                while (i < liveCount) {
                    val p = pool[i]
                    p.age += dt
                    if (p.age >= p.lifetime || p.y > 1.15f) {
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
                    p.vx *= damp
                    p.vy = (p.vy + p.gravity * dt) * damp
                    p.x += p.vx * dt
                    p.y += p.vy * dt
                    p.tilt += p.tiltSpeed * dt
                    p.spin += p.spinSpeed * dt
                    i++
                }
                frameTick++
            }
        }
    }

    if (!enabled || liveCount == 0) return

    Canvas(modifier = modifier.fillMaxSize().testTag("watch_particle_overlay")) {
        @Suppress("UNUSED_VARIABLE")
        val tick = frameTick
        val w = size.width
        val h = size.height
        val d = density
        for (i in 0 until liveCount) {
            val p = pool[i]
            val px = p.x * w
            val py = p.y * h
            val life = (p.age / p.lifetime).coerceIn(0f, 1f)
            if (p.isConfetti) {
                val alpha = if (life < 0.7f) 1f else ((1f - life) / 0.3f).let { it * it }
                val c = cos(p.tilt)
                val glint = p.foil && abs(c) < 0.22f
                val color = (when {
                    glint -> Color.White
                    c >= 0f -> p.front
                    else -> p.back
                }).copy(alpha = alpha * 0.92f)
                val pw = p.wDp * d
                val ph = p.hDp * d * abs(c).coerceAtLeast(0.12f)
                withTransform({
                    translate(px, py)
                    rotate(p.spin, Offset.Zero)
                }) {
                    if (p.isTriangle) {
                        triPath.rewind()
                        triPath.moveTo(0f, -ph * 0.6f)
                        triPath.lineTo(pw * 0.55f, ph * 0.5f)
                        triPath.lineTo(-pw * 0.55f, ph * 0.5f)
                        triPath.close()
                        drawPath(triPath, color)
                    } else {
                        drawRect(color, Offset(-pw * 0.5f, -ph * 0.5f), Size(pw, ph))
                    }
                }
            } else {
                val color = watchSparkColor(life)
                if (color.alpha <= 0.01f) continue
                if (!p.isTriangle) {
                    val tx = (p.x - p.vx * p.hDp) * w
                    val ty = (p.y - p.vy * p.hDp) * h
                    val cw = (p.wDp * d * (1f - life * 0.4f)).coerceAtLeast(0.9f)
                    drawLine(WatchSparkAmber.copy(alpha = color.alpha * 0.28f), Offset(tx, ty), Offset(px, py), cw * 2.6f, StrokeCap.Round)
                    drawLine(color, Offset(tx, ty), Offset(px, py), cw, StrokeCap.Round)
                } else {
                    val r = (p.wDp * d * 0.5f * (1f - life * 0.3f)).coerceAtLeast(0.8f)
                    drawCircle(color, r, Offset(px, py))
                }
            }
        }
    }
}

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
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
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
import com.example.ui.theme.LocalIsDarkTheme
import kotlin.math.PI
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
    val reducedMotion: Boolean = false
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

private const val AURORA_AGSL_SOURCE = """
    uniform float2 iResolution;
    uniform float iPhase;
    uniform float4 uBase;
    uniform float4 uColorA;
    uniform float4 uColorB;
    uniform float4 uColorC;

    float hash21(float2 p) {
        p = fract(p * float2(123.34, 456.21));
        p += dot(p, p + 45.32);
        return fract(p.x * p.y);
    }

    float vnoise(float2 p) {
        float2 i = floor(p);
        float2 f = fract(p);
        float2 u = f * f * (3.0 - 2.0 * f);
        float a = hash21(i);
        float b = hash21(i + float2(1.0, 0.0));
        float c = hash21(i + float2(0.0, 1.0));
        float d = hash21(i + float2(1.0, 1.0));
        return mix(mix(a, b, u.x), mix(c, d, u.x), u.y);
    }

    float fbm2(float2 p) {
        float v = 0.0;
        v += 0.62 * vnoise(p);
        v += 0.38 * vnoise(p * 2.03 + float2(11.7, 7.3));
        return v;
    }

    half4 main(float2 fragCoord) {
        float2 res = max(iResolution, float2(1.0, 1.0));
        float2 uv = fragCoord / res;
        float aspect = res.x / res.y;
        float2 p = float2((uv.x - 0.5) * aspect, uv.y - 0.5);

        float c1 = cos(iPhase);
        float s1 = sin(iPhase);
        float c2 = cos(iPhase * 2.0 + 1.1);
        float s2 = sin(iPhase * 2.0 + 1.1);

        float2 warp = float2(
            fbm2(p * 1.45 + float2(c1 * 0.42, s1 * 0.36)),
            fbm2(p * 1.35 + float2(-s1 * 0.38 + 4.1, c1 * 0.40 - 2.4))
        ) - 0.5;
        float2 q = p + warp * 0.28;

        float2 centerA = float2(-0.28 * aspect + 0.14 * c1, -0.34 + 0.09 * s1);
        float2 centerB = float2(0.30 * aspect + 0.11 * s2, -0.10 + 0.12 * c1);
        float2 centerC = float2(-0.04 * aspect - 0.15 * s1, 0.34 + 0.08 * c2);

        float lobeA = exp(-dot(q - centerA, q - centerA) * 3.1);
        float lobeB = exp(-dot(q - centerB, q - centerB) * 3.4);
        float lobeC = exp(-dot(q - centerC, q - centerC) * 2.9);

        float3 col = uBase.rgb;
        col = mix(col, uColorA.rgb, clamp(lobeA * uColorA.a, 0.0, 0.28));
        col = mix(col, uColorB.rgb, clamp(lobeB * uColorB.a, 0.0, 0.24));
        col = mix(col, uColorC.rgb, clamp(lobeC * uColorC.a, 0.0, 0.22));

        // Gentle radial calming near bottom/outer margins so typography stays effortless.
        float dist = length(uv - float2(0.5, 0.38));
        float calm = smoothstep(0.62, 1.18, dist) * 0.45;
        col = mix(col, uBase.rgb, calm);

        // Triangular-PDF micro-dither (±0.5/255) to eliminate 8-bit OLED gradient banding.
        float n1 = hash21(fragCoord + float2(iPhase * 13.0, 1.7));
        float n2 = hash21(fragCoord + float2(7.3, iPhase * 17.0));
        float dither = (n1 - n2) * (0.5 / 255.0);
        col = clamp(col + dither, 0.0, 1.0);

        return half4(col, 1.0);
    }
"""

/**
 * Restrained, Apple-grade atmospheric mesh backdrop. Uses a domain-warped 2-octave AGSL shader
 * with triangular micro-dither on API 33+ when motion is allowed, and gracefully falls back to a
 * cached 3-lobe static radial mesh on older APIs, under reduced motion, or if shader compilation
 * is unavailable.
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

    val colorA = scheme.primary
    val colorB = scheme.secondary
    val colorC = scheme.tertiary
    val alphaA = if (darkTheme) 0.16f else 0.105f
    val alphaB = if (darkTheme) 0.125f else 0.085f
    val alphaC = if (darkTheme) 0.115f else 0.075f

    val supportsAgsl = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !reducedMotion
    if (supportsAgsl) {
        val shader = remember {
            runCatching { RuntimeShader(AURORA_AGSL_SOURCE) }.getOrNull()
        }
        if (shader != null) {
            val brush = remember(shader) { ShaderBrush(shader) }
            val transition = rememberInfiniteTransition(label = "aurora_backdrop")
            val phase by transition.animateFloat(
                initialValue = 0f,
                targetValue = (2.0 * PI).toFloat(),
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 24_000, easing = LinearEasing),
                    repeatMode = RepeatMode.Restart
                ),
                label = "aurora_phase"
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
                            shader.setFloatUniform("uColorC", colorC.red, colorC.green, colorC.blue, alphaC)
                            drawRect(brush = brush)
                        }
                    }
                    .testTag("aurora_backdrop_layer")
            )
            return
        }
    }

    // Cached static 3-lobe radial mesh fallback (API < 33, reduced motion, or non-AGSL runtime).
    Spacer(
        modifier = modifier
            .fillMaxSize()
            .drawWithCache {
                val minDim = min(size.width, size.height).coerceAtLeast(1f)
                val brushA = Brush.radialGradient(
                    colors = listOf(colorA.copy(alpha = alphaA), Color.Transparent),
                    center = Offset(size.width * 0.20f, size.height * 0.14f),
                    radius = minDim * 0.85f
                )
                val brushB = Brush.radialGradient(
                    colors = listOf(colorB.copy(alpha = alphaB), Color.Transparent),
                    center = Offset(size.width * 0.82f, size.height * 0.34f),
                    radius = minDim * 0.78f
                )
                val brushC = Brush.radialGradient(
                    colors = listOf(colorC.copy(alpha = alphaC), Color.Transparent),
                    center = Offset(size.width * 0.44f, size.height * 0.82f),
                    radius = minDim * 0.88f
                )
                onDrawBehind {
                    drawRect(color = base)
                    drawRect(brush = brushA)
                    drawRect(brush = brushB)
                    drawRect(brush = brushC)
                }
            }
            .testTag("aurora_backdrop_layer")
    )
}

/**
 * Activity-ring-inspired progress ring built from 3 concentric cached draw passes (no
 * `BlurMaskFilter` or `Modifier.blur`): widening low-alpha optical halo strokes, a sculpted
 * `sweepGradient` arc with a soft contact shadow near full circle, and a hairline specular crest
 * with a pinpoint tip gleam. All strokes and brushes are allocated once per size/color change.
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
            val haloScale = if (darkTheme) 1f else 0.62f
            val halo1Stroke = Stroke(width = strokePx * 1.40f, cap = StrokeCap.Round)
            val halo2Stroke = Stroke(width = strokePx * 1.95f, cap = StrokeCap.Round)
            val halo3Stroke = Stroke(width = strokePx * 2.65f, cap = StrokeCap.Round)
            val crestInset = strokePx * 0.16f
            val crestDiameter = (diameter - crestInset * 2f).coerceAtLeast(2f)
            val crestTopLeft = Offset(center.x - crestDiameter / 2f, center.y - crestDiameter / 2f)
            val crestSize = Size(crestDiameter, crestDiameter)
            val crestStroke = Stroke(width = (strokePx * 0.24f).coerceAtLeast(1f), cap = StrokeCap.Round)

            val tailColor = lerp(color, Color.Black, if (darkTheme) 0.26f else 0.16f)
            val headColor = lerp(color, Color.White, if (darkTheme) 0.28f else 0.22f)
            val sweepBrush = Brush.sweepGradient(
                0.0f to tailColor,
                0.68f to color,
                1.0f to headColor,
                center = center
            )
            val shadowStroke = Stroke(width = strokePx * 1.18f, cap = StrokeCap.Round)
            val crestColor = Color.White.copy(alpha = if (darkTheme) 0.30f else 0.42f)
            val tipColor = Color.White.copy(alpha = if (darkTheme) 0.82f else 0.90f)
            val tipRadius = (strokePx * 0.24f).coerceAtLeast(1.2f)

            onDrawBehind {
                drawArc(
                    color = trackColor,
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = trackStroke
                )
                val sweep = animatedProgress * 360f
                if (sweep > 0.4f) {
                    val presence = (sweep / 36f).coerceIn(0f, 1f)
                    if (showGlow) {
                        drawArc(
                            color = color.copy(alpha = 0.045f * haloScale * presence),
                            startAngle = -90f,
                            sweepAngle = sweep,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = halo3Stroke
                        )
                        drawArc(
                            color = color.copy(alpha = 0.095f * haloScale * presence),
                            startAngle = -90f,
                            sweepAngle = sweep,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = halo2Stroke
                        )
                        drawArc(
                            color = color.copy(alpha = 0.18f * haloScale * presence),
                            startAngle = -90f,
                            sweepAngle = sweep,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = halo1Stroke
                        )
                    }

                    if (sweep > 310f) {
                        val shadowAlpha = ((sweep - 310f) / 50f).coerceIn(0f, 1f) * if (darkTheme) 0.34f else 0.18f
                        drawArc(
                            color = Color.Black.copy(alpha = shadowAlpha),
                            startAngle = -90f + sweep - 12f,
                            sweepAngle = 14f,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = shadowStroke
                        )
                    }

                    withTransform({ rotate(degrees = -90f, pivot = center) }) {
                        drawArc(
                            brush = sweepBrush,
                            startAngle = 0f,
                            sweepAngle = sweep,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = mainStroke
                        )
                    }

                    if (sweep > 8f) {
                        drawArc(
                            color = crestColor,
                            startAngle = -90f,
                            sweepAngle = sweep,
                            useCenter = false,
                            topLeft = crestTopLeft,
                            size = crestSize,
                            style = crestStroke
                        )
                    }

                    if (showGlow && sweep > 4f) {
                        val rad = ((sweep - 90f) * PI / 180.0)
                        val tipX = center.x + (cos(rad) * radius).toFloat()
                        val tipY = center.y + (sin(rad) * radius).toFloat()
                        drawCircle(
                            color = tipColor.copy(alpha = tipColor.alpha * presence),
                            radius = tipRadius,
                            center = Offset(tipX, tipY)
                        )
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
            val slant = h * 0.36f // ~20-degree gentle optical diagonal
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

/**
 * Heavy-damped 3D perspective tilt (`±maxDegrees`) paired with a whisper-soft moving specular sheen
 * on pointer press. Observes `PointerEventPass.Initial` without consuming any pointer change so
 * scrolling, taps, and long-presses behave identically.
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

    val tiltSpec = remember { spring<Float>(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow) }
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
                        val nx = ((active.position.x / cardSize.width) * 2f - 1f).coerceIn(-1f, 1f)
                        val ny = ((active.position.y / cardSize.height) * 2f - 1f).coerceIn(-1f, 1f)
                        targetNormX = nx
                        targetNormY = ny
                        targetTiltY = nx * maxDegrees
                        targetTiltX = -ny * maxDegrees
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
            rotationX = tiltX
            rotationY = tiltY
            cameraDistance = 14f * density
        }
        .clip(shape)
        .drawWithContent {
            drawContent()
            if (press > 0.01f && size.width > 0f && size.height > 0f) {
                val cx = size.width * (0.5f + normX * 0.28f)
                val cy = size.height * (0.5f + normY * 0.28f)
                val radius = size.maxDimension * 0.85f
                drawRect(
                    brush = Brush.radialGradient(
                        0.0f to Color.White.copy(alpha = 0.08f * press),
                        0.55f to Color.White.copy(alpha = 0.025f * press),
                        1.0f to Color.Transparent,
                        center = Offset(cx, cy),
                        radius = radius
                    )
                )
            }
        }
}

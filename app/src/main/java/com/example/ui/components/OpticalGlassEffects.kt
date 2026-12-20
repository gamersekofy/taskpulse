package com.example.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.PowerManager
import android.view.Surface
import android.view.WindowManager
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.shared.SharedCardMaterial
import com.example.shared.SharedFocusOrbState
import com.example.shared.SharedOpticalShaders
import com.example.shared.SharedOpticalSpecs
import com.example.ui.theme.LocalIsDarkTheme
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

fun isOpticalShaderSupported(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

/**
 * Permissionless gyroscope / game rotation vector tilt state normalized to [-1, 1] for driving
 * the 4-card material deck finishes. Auto-recenters neutral posture and pauses cleanly in
 * background or Battery Saver.
 */
@Composable
fun rememberFoilTiltState(
    enabled: Boolean,
    reducedMotion: Boolean = false
): State<Offset> {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val targetState = remember { mutableStateOf(Offset.Zero) }
    var isResumed by remember {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            isResumed = when (event) {
                Lifecycle.Event.ON_RESUME -> true
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> false
                else -> lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    DisposableEffect(context, enabled, reducedMotion, isResumed) {
        val powerManager = context.getSystemService(PowerManager::class.java)
        val sensorManager = context.getSystemService(SensorManager::class.java)
        val active = enabled && !reducedMotion && isResumed && (powerManager?.isPowerSaveMode != true)
        if (!active || sensorManager == null) {
            targetState.value = Offset.Zero
            return@DisposableEffect onDispose {}
        }

        val sensor = sensorManager.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR)
            ?: sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        if (sensor == null) {
            return@DisposableEffect onDispose {}
        }

        val rotMatrix = FloatArray(9)
        val orient = FloatArray(3)
        var hasBaseline = false
        var basePitch = 0f
        var baseRoll = 0f

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                SensorManager.getRotationMatrixFromVector(rotMatrix, event.values)
                SensorManager.getOrientation(rotMatrix, orient)
                val pitch = orient[1]
                val roll = orient[2]
                if (!hasBaseline) {
                    basePitch = pitch
                    baseRoll = roll
                    hasBaseline = true
                } else {
                    basePitch += (pitch - basePitch) * 0.008f
                    baseRoll += (roll - baseRoll) * 0.008f
                }

                val dx = (roll - baseRoll) / 0.42f
                val dy = (pitch - basePitch) / 0.42f
                val displayRot = runCatching {
                    @Suppress("DEPRECATION")
                    val wm = context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        context.display?.rotation ?: wm?.defaultDisplay?.rotation ?: Surface.ROTATION_0
                    } else {
                        wm?.defaultDisplay?.rotation ?: Surface.ROTATION_0
                    }
                }.getOrDefault(Surface.ROTATION_0)

                val mappedX: Float
                val mappedY: Float
                when (displayRot) {
                    Surface.ROTATION_90 -> {
                        mappedX = -dy
                        mappedY = dx
                    }
                    Surface.ROTATION_180 -> {
                        mappedX = -dx
                        mappedY = -dy
                    }
                    Surface.ROTATION_270 -> {
                        mappedX = dy
                        mappedY = -dx
                    }
                    else -> {
                        mappedX = dx
                        mappedY = dy
                    }
                }
                targetState.value = Offset(
                    x = mappedX.coerceIn(-1f, 1f),
                    y = mappedY.coerceIn(-1f, 1f)
                )
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        val registered = runCatching {
            sensorManager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_GAME)
        }.getOrDefault(false)

        onDispose {
            if (registered) {
                runCatching { sensorManager.unregisterListener(listener) }
            }
        }
    }

    val smoothX by animateFloatAsState(
        targetValue = targetState.value.x,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessLow),
        label = "foil_tilt_x"
    )
    val smoothY by animateFloatAsState(
        targetValue = targetState.value.y,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessLow),
        label = "foil_tilt_y"
    )
    return rememberUpdatedState(Offset(smoothX, smoothY))
}

/**
 * Brushed stainless-steel metallic sheen brush for background typography on cards where
 * [SharedCardMaterial.hasSteelLetters] is true (Cards 0 & 3).
 */
fun buildSteelLetterBrush(
    baseColor: Color,
    tilt: Offset,
    widthPx: Float = 800f,
    heightPx: Float = 260f
): Brush {
    val shift = (tilt.x * 0.42f + tilt.y * 0.24f).coerceIn(-0.45f, 0.45f)
    val w = widthPx.coerceAtLeast(120f)
    val h = heightPx.coerceAtLeast(60f)
    val shadow = lerp(baseColor, Color(0xFF1F242C), 0.34f)
    val mid = lerp(baseColor, Color(0xFFDDE3EC), 0.42f)
    val glint = lerp(baseColor, Color.White, 0.84f)
    val cool = lerp(baseColor, Color(0xFFC5D5EA), 0.48f)
    return Brush.linearGradient(
        0.0f to shadow,
        (0.24f + shift * 0.5f).coerceIn(0.05f, 0.50f) to mid,
        (0.46f + shift * 0.7f).coerceIn(0.18f, 0.72f) to glint,
        (0.62f + shift * 0.6f).coerceIn(0.32f, 0.85f) to cool,
        1.0f to shadow,
        start = Offset(0f, h * 0.1f),
        end = Offset(w, h * 0.9f)
    )
}

/**
 * Shiny chromatic rainbow-chrome watermark typography brush for [SharedCardMaterial.CHROMATIC_LETTERS].
 * Paired with the whisper-soft [SharedOpticalShaders.SOFT_SATIN_AGSL] card sheen so the letters shine.
 */
fun buildChromaticLetterBrush(
    tilt: Offset = Offset.Zero,
    widthPx: Float = 800f,
    heightPx: Float = 260f
): Brush {
    val shift = (tilt.x * 0.34f + tilt.y * 0.20f).coerceIn(-0.38f, 0.38f)
    val w = widthPx.coerceAtLeast(120f)
    val h = heightPx.coerceAtLeast(60f)
    return Brush.linearGradient(
        0.00f to Color(0xFF47C5F6),
        (0.20f + shift * 0.4f).coerceIn(0.06f, 0.36f) to Color(0xFF8B6BFF),
        (0.42f + shift * 0.5f).coerceIn(0.24f, 0.58f) to Color(0xFFFF6FB1),
        (0.64f + shift * 0.5f).coerceIn(0.46f, 0.78f) to Color(0xFFFFBC5E),
        (0.84f + shift * 0.4f).coerceIn(0.68f, 0.94f) to Color(0xFF69E2AC),
        1.00f to Color(0xFF47C5F6),
        start = Offset(0f, h * 0.08f),
        end = Offset(w, h * 0.92f)
    )
}

/**
 * 8-card auto-assigned optical material deck driven by the single `Card finishes` toggle.
 */
@Composable
fun Modifier.cardMaterialFinish(
    material: SharedCardMaterial,
    enabled: Boolean,
    tilt: Offset,
    cornerRadius: Dp = 28.dp,
    strength: Float = 1f,
    addHeroRimCatchlight: Boolean = false
): Modifier {
    if (!enabled) return this
    val isDark = LocalIsDarkTheme.current
    var pointerTarget by remember { mutableStateOf(Offset.Zero) }
    val pointerX by animateFloatAsState(
        targetValue = pointerTarget.x,
        animationSpec = spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow),
        label = "mat_ptr_x"
    )
    val pointerY by animateFloatAsState(
        targetValue = pointerTarget.y,
        animationSpec = spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow),
        label = "mat_ptr_y"
    )

    val combinedX = (tilt.x + pointerX * 0.55f).coerceIn(-1f, 1f)
    val combinedY = (tilt.y + pointerY * 0.55f).coerceIn(-1f, 1f)

    val shaderSource = when (material) {
        SharedCardMaterial.MEDALLION_DOME -> SharedOpticalShaders.MEDALLION_DOME_AGSL
        SharedCardMaterial.PRISM_GLASS -> SharedOpticalShaders.PRISM_GLASS_AGSL
        SharedCardMaterial.CHROMATIC_LETTERS -> SharedOpticalShaders.SOFT_SATIN_AGSL
        SharedCardMaterial.RADIAL_SUNBURST -> SharedOpticalShaders.RADIAL_SUNBURST_AGSL
        SharedCardMaterial.AURORA_SILK -> SharedOpticalShaders.AURORA_SILK_AGSL
        SharedCardMaterial.HALFTONE_SHIMMER -> SharedOpticalShaders.HALFTONE_SHIMMER_AGSL
        SharedCardMaterial.STEEL_LETTERS, SharedCardMaterial.PRISMATIC_STEEL -> SharedOpticalShaders.IRIDESCENT_FOIL_AGSL
    }
    val shader = remember(material) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching { RuntimeShader(shaderSource) }.getOrNull()
        } else {
            null
        }
    }
    val brush = remember(shader) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && shader != null) {
            ShaderBrush(shader)
        } else {
            null
        }
    }

    return this
        .pointerInput(enabled) {
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val change = event.changes.firstOrNull()
                    val w = size.width.coerceAtLeast(1)
                    val h = size.height.coerceAtLeast(1)
                    if (change != null && (event.type == PointerEventType.Move || change.pressed)) {
                        pointerTarget = Offset(
                            x = ((change.position.x / w) * 2f - 1f).coerceIn(-1f, 1f),
                            y = ((change.position.y / h) * 2f - 1f).coerceIn(-1f, 1f)
                        )
                    } else if (event.type == PointerEventType.Exit || event.type == PointerEventType.Release) {
                        pointerTarget = Offset.Zero
                    }
                }
            }
        }
        .drawWithContent {
            drawContent()
            val w = size.width
            val h = size.height
            if (w <= 1f || h <= 1f) return@drawWithContent
            val r = cornerRadius.toPx().coerceAtMost(min(w, h) * 0.5f)
            val corner = CornerRadius(r, r)

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && shader != null && brush != null) {
                shader.setFloatUniform("iResolution", w, h)
                shader.setFloatUniform("iTilt", combinedX, combinedY)
                shader.setFloatUniform("uStrength", strength.coerceIn(0f, 1.3f))
                shader.setFloatUniform("uIsDark", if (isDark) 1f else 0f)
                if (material == SharedCardMaterial.STEEL_LETTERS) {
                    shader.setFloatUniform("uFinishMix", 0.0f)
                } else if (material == SharedCardMaterial.PRISMATIC_STEEL) {
                    shader.setFloatUniform("uFinishMix", 1.0f)
                }
                drawRoundRect(brush = brush, cornerRadius = corner)
            } else {
                val shift = (combinedX * 0.35f + combinedY * 0.25f)
                when (material) {
                    SharedCardMaterial.STEEL_LETTERS -> {
                        drawRoundRect(
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    Color(0xFFFDF7EC).copy(alpha = 0.24f * strength),
                                    Color(0xFFDCEFF8).copy(alpha = 0.28f * strength),
                                    Color(0xFFF2E6F7).copy(alpha = 0.16f * strength),
                                    Color.Transparent
                                ),
                                start = Offset(w * (0.05f + shift), 0f),
                                end = Offset(w * (0.95f + shift), h)
                            ),
                            cornerRadius = corner
                        )
                    }
                    SharedCardMaterial.MEDALLION_DOME -> {
                        val cx = w * (0.68f + combinedX * 0.06f)
                        val cy = h * (0.52f + combinedY * 0.06f)
                        val maxR = min(w, h) * 0.85f
                        val ringStep = (maxR / 6f).coerceAtLeast(10f)
                        for (ring in 1..6) {
                            val rr = ring * ringStep
                            val count = (floor(2f * PI.toFloat() * ring * 1.4f).toInt()).coerceAtLeast(6)
                            for (i in 0 until count) {
                                val a = (i.toFloat() / count) * 2f * PI.toFloat()
                                val dx = cx + cos(a) * rr
                                val dy = cy + sin(a) * rr
                                if (dx in -6f..(w + 6f) && dy in -6f..(h + 6f)) {
                                    val hue = ((ring * 32f + i * 14f + combinedX * 60f) % 360f + 360f) % 360f
                                    val col = Color.hsv(hue, 0.34f, 0.96f).copy(alpha = 0.20f * strength)
                                    drawCircle(color = col, radius = ringStep * 0.24f, center = Offset(dx, dy))
                                }
                            }
                        }
                    }
                    SharedCardMaterial.PRISM_GLASS -> {
                        drawRoundRect(
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    Color(0xFF90D5FF).copy(alpha = 0.18f * strength),
                                    Color.White.copy(alpha = 0.34f * strength),
                                    Color(0xFFFFB8A2).copy(alpha = 0.18f * strength),
                                    Color.Transparent
                                ),
                                start = Offset(w * (0.12f + shift), h * 0.08f),
                                end = Offset(w * (0.88f + shift), h * 0.92f)
                            ),
                            cornerRadius = corner
                        )
                    }
                    SharedCardMaterial.PRISMATIC_STEEL -> {
                        drawRoundRect(
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    Color(0xFFB39DFF).copy(alpha = 0.28f * strength),
                                    Color(0xFFFFB2CF).copy(alpha = 0.26f * strength),
                                    Color(0xFFA0F0DF).copy(alpha = 0.26f * strength),
                                    Color(0xFF9EC7FF).copy(alpha = 0.22f * strength),
                                    Color.Transparent
                                ),
                                start = Offset(w * (0.05f + shift), 0f),
                                end = Offset(w * (0.95f + shift), h)
                            ),
                            cornerRadius = corner
                        )
                    }
                    SharedCardMaterial.CHROMATIC_LETTERS -> {
                        drawRoundRect(
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    Color.White.copy(alpha = 0.14f * strength),
                                    Color.Transparent
                                ),
                                start = Offset(w * (0.12f + shift), 0f),
                                end = Offset(w * (0.88f + shift), h)
                            ),
                            cornerRadius = corner
                        )
                    }
                    SharedCardMaterial.RADIAL_SUNBURST -> {
                        drawRoundRect(
                            brush = Brush.sweepGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = 0.04f * strength),
                                    Color(0xFFD6CEFF).copy(alpha = 0.26f * strength),
                                    Color.White.copy(alpha = 0.04f * strength),
                                    Color(0xFFFFD8C8).copy(alpha = 0.26f * strength),
                                    Color.White.copy(alpha = 0.04f * strength)
                                ),
                                center = Offset(w * (0.72f + combinedX * 0.05f), h * (0.54f + combinedY * 0.05f))
                            ),
                            cornerRadius = corner
                        )
                    }
                    SharedCardMaterial.AURORA_SILK -> {
                        drawRoundRect(
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    Color(0xFF94E6FA).copy(alpha = 0.20f * strength),
                                    Color(0xFFD6B8FF).copy(alpha = 0.22f * strength),
                                    Color(0xFFFFC8DC).copy(alpha = 0.20f * strength),
                                    Color(0xFFAEF5D6).copy(alpha = 0.20f * strength)
                                ),
                                start = Offset(0f, h * (0.25f + combinedY * 0.2f)),
                                end = Offset(w, h * (0.75f - combinedY * 0.2f))
                            ),
                            cornerRadius = corner
                        )
                    }
                    SharedCardMaterial.HALFTONE_SHIMMER -> {
                        val step = 14.dp.toPx().coerceAtLeast(10f)
                        val waveCenter = 0.5f + shift * 0.4f
                        var y = step * 0.5f
                        while (y < h) {
                            var x = step * 0.5f
                            while (x < w) {
                                val t = ((x / w) * 0.72f + (y / h) * 0.28f) - waveCenter
                                val wave = (1f - (t * t * 6.5f).coerceIn(0f, 1f))
                                if (wave > 0.1f) {
                                    drawCircle(
                                        color = Color.White.copy(alpha = 0.24f * wave * strength),
                                        radius = (1.5f + wave * 1.8f).dp.toPx(),
                                        center = Offset(x, y)
                                    )
                                }
                                x += step
                            }
                            y += step
                        }
                    }
                }
            }

            // Hairline metallic inner bevel ring (subtly prismatic on hero, prism glass, & aurora silk).
            val bevelColors = if (addHeroRimCatchlight || material == SharedCardMaterial.PRISM_GLASS || material == SharedCardMaterial.AURORA_SILK) {
                listOf(
                    Color(0xFF9CD8FF).copy(alpha = 0.42f),
                    Color.White.copy(alpha = 0.48f),
                    Color(0xFFFFC1B0).copy(alpha = 0.30f),
                    Color.White.copy(alpha = 0.08f),
                    Color.Black.copy(alpha = 0.08f)
                )
            } else {
                listOf(
                    Color.White.copy(alpha = if (material == SharedCardMaterial.PRISMATIC_STEEL) 0.44f else 0.34f),
                    Color.White.copy(alpha = 0.06f),
                    Color.Black.copy(alpha = 0.08f)
                )
            }
            drawRoundRect(
                brush = Brush.linearGradient(
                    colors = bevelColors,
                    start = Offset(0f, 0f),
                    end = Offset(w, h)
                ),
                cornerRadius = corner,
                style = Stroke(width = 1.dp.toPx())
            )
        }
}

/**
 * Subtle app-wide non-distorting prism accent overlay echoing the NFC ripple aesthetic:
 * - `mode = 0f`: Focus timer phase-shift halo expanding cleanly from center.
 * - `mode = 1f`: Top-edge sync/refresh completion shimmer sweep.
 */
@Composable
fun PrismHaloOverlay(
    triggerKey: Long,
    mode: Float,
    modifier: Modifier = Modifier,
    durationMs: Int = if (mode > 0.5f) 850 else 950,
    strength: Float = 0.85f
) {
    if (triggerKey <= 0L) return
    val effects = LocalVisualEffectsConfig.current
    if (effects.reducedMotion) return

    val progress = remember(triggerKey) { Animatable(0f) }
    LaunchedEffect(triggerKey) {
        progress.snapTo(0f)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = durationMs, easing = FastOutSlowInEasing)
        )
    }

    val p = progress.value
    if (p <= 0.001f || p >= 0.999f) return

    val shader = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching { RuntimeShader(SharedOpticalShaders.PRISM_HALO_AGSL) }.getOrNull()
        } else {
            null
        }
    }
    val brush = remember(shader) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && shader != null) ShaderBrush(shader) else null
    }

    Canvas(modifier = modifier.fillMaxSize().testTag("prism_halo_overlay")) {
        val w = size.width
        val h = size.height
        if (w <= 1f || h <= 1f) return@Canvas
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && shader != null && brush != null) {
            shader.setFloatUniform("iResolution", w, h)
            shader.setFloatUniform("uProgress", p)
            shader.setFloatUniform("uStrength", strength.coerceIn(0f, 1.2f))
            shader.setFloatUniform("uMode", mode)
            drawRect(brush = brush)
        } else {
            val fade = sin(p * PI).toFloat().coerceIn(0f, 1f)
            if (mode > 0.5f) {
                val sx = w * (-0.2f + 1.4f * p)
                drawRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color(0xFF94D7FF).copy(alpha = 0.22f * fade * strength),
                            Color.White.copy(alpha = 0.34f * fade * strength),
                            Color(0xFFFFBDB0).copy(alpha = 0.20f * fade * strength),
                            Color.Transparent
                        ),
                        startX = sx - w * 0.22f,
                        endX = sx + w * 0.22f
                    ),
                    size = Size(w, 24.dp.toPx())
                )
            } else {
                val radius = min(w, h) * (0.14f + 0.72f * p)
                drawCircle(
                    color = Color.White.copy(alpha = 0.22f * fade * strength),
                    radius = radius,
                    center = Offset(w * 0.5f, h * 0.5f),
                    style = Stroke(width = 8.dp.toPx())
                )
            }
        }
    }
}

/**
 * Full-screen strictly SDR Breathing Focus Orb backdrop rendered behind the Focus tab only.
 * Crossfades smoothly (~400ms) when navigating away from Focus and adapts tempo & palette across
 * Idle, Work, Break, Paused, and Overtime timer phases.
 */
@Composable
fun BreathingFocusOrbBackdrop(
    orbState: SharedFocusOrbState,
    visible: Boolean,
    enabled: Boolean,
    projectAccent: Color?,
    reducedMotion: Boolean,
    modifier: Modifier = Modifier
) {
    val alpha by animateFloatAsState(
        targetValue = if (enabled && visible) 1f else 0f,
        animationSpec = tween(durationMillis = 400, easing = FastOutSlowInEasing),
        label = "breathing_orb_visibility"
    )
    if (alpha <= 0.005f) return

    val isDark = LocalIsDarkTheme.current
    val spec = remember(orbState) { SharedOpticalSpecs.orbSpecFor(orbState) }
    val basePrimary = projectAccent ?: androidx.compose.material3.MaterialTheme.colorScheme.primary
    val baseSecondary = androidx.compose.material3.MaterialTheme.colorScheme.tertiary
    val baseTertiary = androidx.compose.material3.MaterialTheme.colorScheme.secondary

    val targetPrimary = when (orbState) {
        SharedFocusOrbState.BREAK -> lerp(basePrimary, Color(0xFF4CC9B0), 0.65f)
        SharedFocusOrbState.OVERTIME -> lerp(basePrimary, Color(0xFFF58A4B), 0.55f)
        SharedFocusOrbState.PAUSED -> lerp(basePrimary, Color(0xFF8E95A8), 0.45f)
        else -> basePrimary
    }
    val targetSecondary = when (orbState) {
        SharedFocusOrbState.BREAK -> Color(0xFF6BB7FF)
        SharedFocusOrbState.OVERTIME -> Color(0xFFF26457)
        else -> baseSecondary
    }
    val targetTertiary = when (orbState) {
        SharedFocusOrbState.OVERTIME -> Color(0xFFFFB454)
        else -> baseTertiary
    }

    val colorSpec = spring<Color>(dampingRatio = 0.9f, stiffness = Spring.StiffnessVeryLow)
    val primaryCol by animateColorAsState(targetPrimary, colorSpec, label = "orb_primary")
    val secondaryCol by animateColorAsState(targetSecondary, colorSpec, label = "orb_secondary")
    val tertiaryCol by animateColorAsState(targetTertiary, colorSpec, label = "orb_tertiary")
    val intensity by animateFloatAsState(spec.intensityScale, spring(stiffness = Spring.StiffnessLow), label = "orb_int")
    val overtimeMix by animateFloatAsState(spec.overtimeMix, spring(stiffness = Spring.StiffnessLow), label = "orb_ot")

    val clock = if (reducedMotion) {
        0.5f
    } else {
        val transition = rememberInfiniteTransition(label = "breathing_orb_clock")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = (2.0 * PI * 10.0).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = (spec.breathPeriodSeconds * 10_000f).toInt().coerceAtLeast(18_000), easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "breathing_orb_time"
        ).value
    }
    val breath = if (reducedMotion) 0.5f else (0.5f + 0.5f * sin(clock)).coerceIn(0f, 1f)

    val shader = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching { RuntimeShader(SharedOpticalShaders.BREATHING_FOCUS_ORB_AGSL) }.getOrNull()
        } else {
            null
        }
    }
    val brush = remember(shader) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && shader != null) ShaderBrush(shader) else null
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer { this.alpha = alpha }
            .drawBehind {
                val w = size.width
                val h = size.height
                if (w <= 1f || h <= 1f) return@drawBehind
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && shader != null && brush != null) {
                    shader.setFloatUniform("iResolution", w, h)
                    shader.setFloatUniform("iTime", clock)
                    shader.setFloatUniform("uBreath", breath)
                    shader.setFloatUniform("uPrimaryCol", primaryCol.red, primaryCol.green, primaryCol.blue)
                    shader.setFloatUniform("uSecondaryCol", secondaryCol.red, secondaryCol.green, secondaryCol.blue)
                    shader.setFloatUniform("uTertiaryCol", tertiaryCol.red, tertiaryCol.green, tertiaryCol.blue)
                    shader.setFloatUniform("uIntensity", intensity)
                    shader.setFloatUniform("uOvertimeMix", overtimeMix)
                    shader.setFloatUniform("uIsDark", if (isDark) 1f else 0f)
                    drawRect(brush = brush)
                } else {
                    val radius = min(w, h) * (0.48f + 0.16f * breath)
                    val center = Offset(w * 0.5f, h * 0.44f)
                    val gain = (if (isDark) 0.42f else 0.26f) * intensity
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                primaryCol.copy(alpha = gain),
                                secondaryCol.copy(alpha = gain * 0.55f),
                                Color.Transparent
                            ),
                            center = center,
                            radius = radius * 1.45f
                        )
                    )
                }
            }
            .testTag("breathing_focus_orb_backdrop")
    )
}

data class EmberDissolveEvent(
    val id: Long,
    val boundsInRoot: Rect,
    val cardColor: Color,
    val cornerRadiusPx: Float,
    val snapshot: ImageBitmap? = null,
    val seed: Float = Random.nextFloat() * 100f
)

@Stable
class EmberDissolveController {
    internal val activeEvents = mutableStateListOf<EmberDissolveEvent>()
    private var nextId = 1L

    fun trigger(
        boundsInRoot: Rect,
        cardColor: Color,
        cornerRadiusPx: Float = 48f,
        snapshot: ImageBitmap? = null
    ) {
        if (boundsInRoot.width <= 4f || boundsInRoot.height <= 4f) return
        if (activeEvents.size >= 4) {
            activeEvents.removeAt(0)
        }
        activeEvents.add(
            EmberDissolveEvent(
                id = nextId++,
                boundsInRoot = boundsInRoot,
                cardColor = cardColor,
                cornerRadiusPx = cornerRadiusPx,
                snapshot = snapshot
            )
        )
    }

    internal fun dismiss(id: Long) {
        activeEvents.removeAll { it.id == id }
    }
}

val LocalEmberDissolveController = staticCompositionLocalOf<EmberDissolveController?> { null }

@Composable
fun rememberEmberDissolveController(): EmberDissolveController = remember { EmberDissolveController() }

private fun buildPaddedSilhouetteBitmap(
    widthPx: Int,
    heightPx: Int,
    topHeadroomPx: Int,
    cornerRadiusPx: Float,
    fillColorArgb: Int
): Bitmap {
    val w = widthPx.coerceIn(16, 1024)
    val cardH = heightPx.coerceIn(16, 512)
    val head = topHeadroomPx.coerceIn(0, 384)
    val bmp = Bitmap.createBitmap(w, cardH + head, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = fillColorArgb
        style = Paint.Style.FILL
    }
    val r = cornerRadiusPx.coerceAtMost(min(w, cardH) * 0.5f)
    canvas.drawRoundRect(RectF(0f, head.toFloat(), w.toFloat(), (head + cardH).toFloat()), r, r, paint)
    return bmp
}

private fun padSnapshotWithTopHeadroom(snapshot: Bitmap, topHeadroomPx: Int): Bitmap {
    val head = topHeadroomPx.coerceAtLeast(0)
    if (head == 0) return snapshot
    val bmp = Bitmap.createBitmap(snapshot.width.coerceAtLeast(1), snapshot.height + head, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    canvas.drawBitmap(snapshot, 0f, head.toFloat(), null)
    return bmp
}

private data class EmberMote(
    val xFrac: Float,
    val yFrac: Float,
    val driftX: Float,
    val risePx: Float,
    val radiusDp: Float,
    val delay: Float
)

@Composable
fun EmberDissolveOverlay(
    controller: EmberDissolveController,
    modifier: Modifier = Modifier
) {
    val effects = LocalVisualEffectsConfig.current
    val hasActive = controller.activeEvents.isNotEmpty()
    HdrHeadroomEffect(
        tokenId = "ember_dissolve_overlay",
        active = hasActive && effects.hdrEffectsEnabled && !effects.reducedMotion,
        desiredHeadroom = SharedOpticalSpecs.EMBER_DISSOLVE_HDR_HEADROOM
    )

    Box(modifier = modifier.fillMaxSize()) {
        controller.activeEvents.forEach { event ->
            androidx.compose.runtime.key(event.id) {
                SingleEmberDissolve(
                    event = event,
                    reducedMotion = effects.reducedMotion,
                    hdrGain = if (effects.hdrEffectsEnabled && !effects.reducedMotion) {
                        SharedOpticalSpecs.EMBER_DISSOLVE_HDR_HEADROOM
                    } else {
                        1f
                    },
                    onFinished = { controller.dismiss(event.id) }
                )
            }
        }
    }
}

@Composable
private fun SingleEmberDissolve(
    event: EmberDissolveEvent,
    reducedMotion: Boolean,
    hdrGain: Float,
    onFinished: () -> Unit
) {
    val progress = remember(event.id) { Animatable(0f) }
    val motes = remember(event.id) {
        val rng = Random(event.id.hashCode())
        List(30) {
            EmberMote(
                xFrac = rng.nextFloat(),
                yFrac = 0.08f + rng.nextFloat() * 0.86f,
                driftX = (rng.nextFloat() - 0.5f) * 105f,
                risePx = 85f + rng.nextFloat() * 175f,
                radiusDp = 1.6f + rng.nextFloat() * 2.9f,
                delay = rng.nextFloat() * 0.45f
            )
        }
    }

    LaunchedEffect(event.id, reducedMotion) {
        val duration = if (reducedMotion) {
            SharedOpticalSpecs.EMBER_DISSOLVE_REDUCED_MS
        } else {
            SharedOpticalSpecs.EMBER_DISSOLVE_DURATION_MS
        }
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = duration, easing = LinearEasing)
        )
        onFinished()
    }

    val p = progress.value
    val rect = event.boundsInRoot
    val w = rect.width.coerceAtLeast(1f)
    val h = rect.height.coerceAtLeast(1f)
    val headroomPx = (h * SharedOpticalSpecs.EMBER_DISSOLVE_FLAME_HEADROOM_RATIO).coerceAtLeast(48f)
    val totalH = h + headroomPx
    val cardTopUv = headroomPx / totalH

    if (!reducedMotion && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        val shader = remember(event.id) {
            runCatching { RuntimeShader(SharedOpticalShaders.EMBER_DISSOLVE_AGSL) }.getOrNull()
        }
        val contentBitmap = remember(event.id) {
            val snap = event.snapshot?.asAndroidBitmap()
            if (snap != null) {
                val snapHead = (snap.height * SharedOpticalSpecs.EMBER_DISSOLVE_FLAME_HEADROOM_RATIO).toInt()
                padSnapshotWithTopHeadroom(snap, snapHead)
            } else {
                buildPaddedSilhouetteBitmap(
                    widthPx = w.toInt(),
                    heightPx = h.toInt(),
                    topHeadroomPx = headroomPx.toInt(),
                    cornerRadiusPx = event.cornerRadiusPx,
                    fillColorArgb = event.cardColor.toArgb()
                )
            }
        }
        val cardShader = remember(contentBitmap) {
            BitmapShader(contentBitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        }
        val localMatrix = remember { Matrix() }
        val brush = remember(shader) { shader?.let { ShaderBrush(it) } }

        Canvas(modifier = Modifier.fillMaxSize().testTag("ember_dissolve_overlay")) {
            if (shader != null && brush != null) {
                localMatrix.reset()
                localMatrix.setScale(
                    w / contentBitmap.width.toFloat().coerceAtLeast(1f),
                    totalH / contentBitmap.height.toFloat().coerceAtLeast(1f)
                )
                cardShader.setLocalMatrix(localMatrix)
                shader.setInputShader("cardContent", cardShader)
                shader.setFloatUniform("iResolution", w, totalH)
                shader.setFloatUniform("uProgress", p)
                shader.setFloatUniform("uSeed", event.seed)
                shader.setFloatUniform("uHdrGain", hdrGain)
                shader.setFloatUniform("uCardTopUv", cardTopUv)
                drawContext.canvas.save()
                drawContext.canvas.translate(rect.left, rect.top - headroomPx)
                clipRect(0f, 0f, w, totalH) {
                    drawRect(brush = brush, topLeft = Offset.Zero, size = Size(w, totalH))
                }
                drawContext.canvas.restore()
            }
            motes.forEach { m ->
                val localT = ((p - m.delay) / (1f - m.delay).coerceAtLeast(0.1f)).coerceIn(0f, 1f)
                if (localT > 0.01f && localT < 0.99f) {
                    val mx = rect.left + w * m.xFrac + m.driftX * localT
                    val my = rect.top + h * m.yFrac - m.risePx * localT
                    val alpha = sin(localT * PI).toFloat().coerceIn(0f, 1f)
                    val emberCol = if (localT < 0.35f) Color(0xFFFFE066) else Color(0xFFFF6B1A)
                    drawCircle(
                        color = emberCol.copy(alpha = alpha * 0.92f),
                        radius = m.radiusDp.dp.toPx() * (1f - localT * 0.45f),
                        center = Offset(mx, my)
                    )
                }
            }
        }
        return
    }

    // Reduced-motion or API < 33 fallback: smooth glowing amber fade with collapsing card silhouette.
    Canvas(modifier = Modifier.fillMaxSize().testTag("ember_dissolve_overlay")) {
        val alpha = (1f - p).coerceIn(0f, 1f)
        val r = event.cornerRadiusPx.coerceAtMost(min(w, h) * 0.5f)
        val inset = if (reducedMotion) 0f else p * min(w, h) * 0.08f
        drawRoundRect(
            color = lerp(event.cardColor, Color(0xFFFF6B1A), p * 0.72f).copy(alpha = alpha),
            topLeft = Offset(rect.left + inset, rect.top + inset),
            size = Size((w - inset * 2f).coerceAtLeast(1f), (h - inset * 2f).coerceAtLeast(1f)),
            cornerRadius = CornerRadius(r, r)
        )
        if (!reducedMotion) {
            motes.forEach { m ->
                val localT = ((p - m.delay) / (1f - m.delay).coerceAtLeast(0.1f)).coerceIn(0f, 1f)
                if (localT > 0.01f && localT < 0.99f) {
                    val mx = rect.left + w * m.xFrac + m.driftX * localT
                    val my = rect.top + h * m.yFrac - m.risePx * localT
                    drawCircle(
                        color = Color(0xFFFF8C2B).copy(alpha = sin(localT * PI).toFloat() * 0.85f),
                        radius = m.radiusDp.dp.toPx(),
                        center = Offset(mx, my)
                    )
                }
            }
        }
    }
}

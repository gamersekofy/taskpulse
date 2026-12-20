package com.example.wear.ui.components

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
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.wear.compose.material3.MaterialTheme
import com.example.shared.SharedCardMaterial
import com.example.shared.SharedFocusOrbState
import com.example.shared.SharedOpticalShaders
import com.example.shared.SharedOpticalSpecs
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

fun isWatchOpticalShaderSupported(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

/**
 * Wrist-tilt sensor state (`TYPE_GAME_ROTATION_VECTOR` fallback `TYPE_ROTATION_VECTOR`) driving
 * the 4-card material deck finishes on Wear OS wallet cards. Automatically paused in ambient
 * mode, backgrounded, or Battery Saver.
 */
@Composable
fun rememberWatchFoilTiltState(
    enabled: Boolean,
    reducedMotion: Boolean,
    isAmbient: Boolean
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

    DisposableEffect(context, enabled, reducedMotion, isAmbient, isResumed) {
        val powerManager = context.getSystemService(PowerManager::class.java)
        val sensorManager = context.getSystemService(SensorManager::class.java)
        val active = enabled && !reducedMotion && !isAmbient && isResumed && (powerManager?.isPowerSaveMode != true)
        if (!active || sensorManager == null) {
            targetState.value = Offset.Zero
            return@DisposableEffect onDispose {}
        }

        val sensor = sensorManager.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR)
            ?: sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
            ?: return@DisposableEffect onDispose {}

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
                    basePitch += (pitch - basePitch) * 0.012f
                    baseRoll += (roll - baseRoll) * 0.012f
                }

                val dx = (roll - baseRoll) / 0.36f
                val dy = (pitch - basePitch) / 0.36f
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
                        mappedX = -dy; mappedY = dx
                    }
                    Surface.ROTATION_180 -> {
                        mappedX = -dx; mappedY = -dy
                    }
                    Surface.ROTATION_270 -> {
                        mappedX = dy; mappedY = -dx
                    }
                    else -> {
                        mappedX = dx; mappedY = dy
                    }
                }
                targetState.value = Offset(mappedX.coerceIn(-1f, 1f), mappedY.coerceIn(-1f, 1f))
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        val registered = runCatching {
            sensorManager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
        }.getOrDefault(false)

        onDispose {
            if (registered) runCatching { sensorManager.unregisterListener(listener) }
        }
    }

    val sx by animateFloatAsState(
        targetValue = targetState.value.x,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessLow),
        label = "watch_foil_x"
    )
    val sy by animateFloatAsState(
        targetValue = targetState.value.y,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessLow),
        label = "watch_foil_y"
    )
    return rememberUpdatedState(Offset(sx, sy))
}

/**
 * Brushed stainless-steel metallic sheen brush for Wear OS card background typography on
 * [SharedCardMaterial.STEEL_LETTERS] and [SharedCardMaterial.PRISMATIC_STEEL].
 */
fun buildWatchSteelLetterBrush(
    baseColor: Color,
    tilt: Offset,
    widthPx: Float = 420f,
    heightPx: Float = 150f
): Brush {
    val shift = (tilt.x * 0.42f + tilt.y * 0.24f).coerceIn(-0.45f, 0.45f)
    val w = widthPx.coerceAtLeast(80f)
    val h = heightPx.coerceAtLeast(40f)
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
 * Shiny chromatic rainbow-chrome watermark letter brush for [SharedCardMaterial.CHROMATIC_LETTERS].
 */
fun buildWatchChromaticLetterBrush(
    tilt: Offset = Offset.Zero,
    widthPx: Float = 420f,
    heightPx: Float = 150f
): Brush {
    val shift = (tilt.x * 0.32f + tilt.y * 0.18f).coerceIn(-0.35f, 0.35f)
    val w = widthPx.coerceAtLeast(80f)
    val h = heightPx.coerceAtLeast(40f)
    return Brush.linearGradient(
        0.00f to Color(0xFF56CCF2),
        (0.22f + shift * 0.4f).coerceIn(0.08f, 0.36f) to Color(0xFF9B7BFF),
        (0.44f + shift * 0.5f).coerceIn(0.26f, 0.60f) to Color(0xFFFF7EB3),
        (0.66f + shift * 0.5f).coerceIn(0.48f, 0.80f) to Color(0xFFFFC16B),
        (0.84f + shift * 0.4f).coerceIn(0.68f, 0.94f) to Color(0xFF7BE8B7),
        1.00f to Color(0xFF56CCF2),
        start = Offset(0f, h * 0.08f),
        end = Offset(w, h * 0.92f)
    )
}

/**
 * 8-card auto-assigned material deck adapted strictly SDR for round Wear OS OLED cards.
 * Reads [tiltProvider] strictly in the draw phase so sensor ticks never recompose scrolling lists.
 */
@Composable
fun Modifier.watchCardMaterialFinish(
    material: SharedCardMaterial,
    tilt: Offset = Offset.Zero,
    tiltProvider: (() -> Offset)? = null,
    cornerRadius: Dp = 22.dp,
    strength: Float = 0.92f,
    addHeroRimCatchlight: Boolean = false
): Modifier {
    val effects = LocalWatchVisualEffectsConfig.current
    if (!effects.iridescentFoil || effects.isAmbient) return this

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
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && shader != null) ShaderBrush(shader) else null
    }
    val latestTiltProvider by rememberUpdatedState(tiltProvider)
    val latestStaticTilt by rememberUpdatedState(tilt)

    return this.drawWithContent {
        drawContent()
        val w = size.width
        val h = size.height
        if (w <= 1f || h <= 1f) return@drawWithContent
        val currentTilt = latestTiltProvider?.invoke() ?: latestStaticTilt
        val r = cornerRadius.toPx().coerceAtMost(min(w, h) * 0.5f)
        val corner = CornerRadius(r, r)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && shader != null && brush != null) {
            shader.setFloatUniform("iResolution", w, h)
            shader.setFloatUniform("iTilt", currentTilt.x.coerceIn(-1f, 1f), currentTilt.y.coerceIn(-1f, 1f))
            shader.setFloatUniform("uStrength", strength.coerceIn(0f, 1.2f))
            shader.setFloatUniform("uIsDark", 1f)
            if (material == SharedCardMaterial.STEEL_LETTERS) {
                shader.setFloatUniform("uFinishMix", 0.0f)
            } else if (material == SharedCardMaterial.PRISMATIC_STEEL) {
                shader.setFloatUniform("uFinishMix", 1.0f)
            }
            drawRoundRect(brush = brush, cornerRadius = corner)
        } else {
            val shift = currentTilt.x * 0.35f + currentTilt.y * 0.25f
            when (material) {
                SharedCardMaterial.STEEL_LETTERS -> {
                    drawRoundRect(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color(0xFFFDF7EC).copy(alpha = 0.20f * strength),
                                Color(0xFFDCEFF8).copy(alpha = 0.24f * strength),
                                Color.Transparent
                            ),
                            start = Offset(w * (0.05f + shift), 0f),
                            end = Offset(w * (0.95f + shift), h)
                        ),
                        cornerRadius = corner
                    )
                }
                SharedCardMaterial.MEDALLION_DOME -> {
                    val cx = w * (0.68f + currentTilt.x * 0.06f)
                    val cy = h * (0.52f + currentTilt.y * 0.06f)
                    val maxR = min(w, h) * 0.85f
                    val ringStep = (maxR / 4f).coerceAtLeast(8f)
                    for (ring in 1..4) {
                        val rr = ring * ringStep
                        val count = (floor(2f * PI.toFloat() * ring * 1.25f).toInt()).coerceAtLeast(6)
                        for (i in 0 until count) {
                            val a = (i.toFloat() / count) * 2f * PI.toFloat()
                            val dx = cx + cos(a) * rr
                            val dy = cy + sin(a) * rr
                            if (dx in -4f..(w + 4f) && dy in -4f..(h + 4f)) {
                                val hue = ((ring * 34f + i * 16f + currentTilt.x * 60f) % 360f + 360f) % 360f
                                val col = Color.hsv(hue, 0.34f, 0.96f).copy(alpha = 0.18f * strength)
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
                                Color(0xFF90D5FF).copy(alpha = 0.16f * strength),
                                Color.White.copy(alpha = 0.30f * strength),
                                Color(0xFFFFB8A2).copy(alpha = 0.16f * strength),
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
                                Color(0xFFB39DFF).copy(alpha = 0.26f * strength),
                                Color(0xFFFFB2CF).copy(alpha = 0.24f * strength),
                                Color(0xFFA0F0DF).copy(alpha = 0.24f * strength),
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
                                Color.White.copy(alpha = 0.13f * strength),
                                Color.Transparent
                            ),
                            start = Offset(w * (0.10f + shift), 0f),
                            end = Offset(w * (0.90f + shift), h)
                        ),
                        cornerRadius = corner
                    )
                }
                SharedCardMaterial.RADIAL_SUNBURST -> {
                    drawRoundRect(
                        brush = Brush.sweepGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.04f * strength),
                                Color(0xFFD8D0FF).copy(alpha = 0.24f * strength),
                                Color.White.copy(alpha = 0.04f * strength),
                                Color(0xFFFFD8C8).copy(alpha = 0.24f * strength),
                                Color.White.copy(alpha = 0.04f * strength)
                            ),
                            center = Offset(w * (0.68f + currentTilt.x * 0.05f), h * (0.52f + currentTilt.y * 0.05f))
                        ),
                        cornerRadius = corner
                    )
                }
                SharedCardMaterial.AURORA_SILK -> {
                    drawRoundRect(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color(0xFF94E6FA).copy(alpha = 0.18f * strength),
                                Color(0xFFD6B8FF).copy(alpha = 0.20f * strength),
                                Color(0xFFFFC8DC).copy(alpha = 0.18f * strength),
                                Color(0xFFAEF5D6).copy(alpha = 0.18f * strength)
                            ),
                            start = Offset(0f, h * (0.25f + currentTilt.y * 0.2f)),
                            end = Offset(w, h * (0.75f - currentTilt.y * 0.2f))
                        ),
                        cornerRadius = corner
                    )
                }
                SharedCardMaterial.HALFTONE_SHIMMER -> {
                    val step = 12.dp.toPx().coerceAtLeast(8f)
                    val waveCenter = 0.5f + shift * 0.4f
                    var y = step * 0.5f
                    while (y < h) {
                        var x = step * 0.5f
                        while (x < w) {
                            val t = ((x / w) * 0.7f + (y / h) * 0.3f) - waveCenter
                            val wave = (1f - (t * t * 6f).coerceIn(0f, 1f))
                            if (wave > 0.1f) {
                                drawCircle(
                                    color = Color.White.copy(alpha = 0.22f * wave * strength),
                                    radius = (1.3f + wave * 1.4f).dp.toPx(),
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
        val bevelColors = if (addHeroRimCatchlight || material == SharedCardMaterial.PRISM_GLASS || material == SharedCardMaterial.AURORA_SILK) {
            listOf(
                Color(0xFF9CD8FF).copy(alpha = 0.34f),
                Color.White.copy(alpha = 0.40f),
                Color(0xFFFFC1B0).copy(alpha = 0.24f),
                Color.Transparent
            )
        } else {
            listOf(
                Color.White.copy(alpha = 0.32f),
                Color.White.copy(alpha = 0.04f),
                Color.Transparent
            )
        }
        drawRoundRect(
            brush = Brush.linearGradient(
                bevelColors,
                start = Offset.Zero,
                end = Offset(w, h)
            ),
            cornerRadius = corner,
            style = Stroke(width = 0.85.dp.toPx())
        )
    }
}

/**
 * Strictly SDR subtle prism halo/sweep overlay for Wear OS (skipped in ambient & reduced motion).
 */
@Composable
fun WatchPrismHaloOverlay(
    triggerKey: Long,
    mode: Float,
    modifier: Modifier = Modifier,
    durationMs: Int = if (mode > 0.5f) 780 else 860,
    strength: Float = 0.78f
) {
    if (triggerKey <= 0L) return
    val effects = LocalWatchVisualEffectsConfig.current
    if (effects.isAmbient || effects.reducedMotion) return

    val progress = remember(triggerKey) { Animatable(0f) }
    LaunchedEffect(triggerKey) {
        progress.snapTo(0f)
        progress.animateTo(1f, tween(durationMillis = durationMs, easing = FastOutSlowInEasing))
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

    Canvas(modifier = modifier.fillMaxSize().testTag("watch_prism_halo_overlay")) {
        val w = size.width
        val h = size.height
        if (w <= 1f || h <= 1f) return@Canvas
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && shader != null && brush != null) {
            shader.setFloatUniform("iResolution", w, h)
            shader.setFloatUniform("uProgress", p)
            shader.setFloatUniform("uStrength", strength.coerceIn(0f, 1.0f))
            shader.setFloatUniform("uMode", mode)
            drawRect(brush = brush)
        } else {
            val fade = sin(p * PI).toFloat().coerceIn(0f, 1f)
            val radius = min(w, h) * (0.16f + 0.34f * p)
            drawCircle(
                color = Color.White.copy(alpha = 0.18f * fade * strength),
                radius = radius,
                center = Offset(w * 0.5f, h * 0.5f),
                style = Stroke(width = 5.dp.toPx())
            )
        }
    }
}

/**
 * Full-screen strictly SDR Breathing Focus Orb nebula behind the Wear OS Focus page only.
 * Hidden completely in ambient mode to preserve OLED battery and avoid burn-in.
 */
@Composable
fun WatchBreathingFocusOrbBackdrop(
    orbState: SharedFocusOrbState,
    enabled: Boolean,
    isAmbient: Boolean,
    reducedMotion: Boolean,
    modifier: Modifier = Modifier
) {
    val alpha by animateFloatAsState(
        targetValue = if (enabled && !isAmbient) 1f else 0f,
        animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing),
        label = "watch_breathing_orb_alpha"
    )
    if (alpha <= 0.005f) return

    val spec = remember(orbState) { SharedOpticalSpecs.orbSpecFor(orbState) }
    val primaryBase = MaterialTheme.colorScheme.primary
    val secondaryBase = MaterialTheme.colorScheme.tertiary
    val tertiaryBase = MaterialTheme.colorScheme.secondary

    val targetPrimary = when (orbState) {
        SharedFocusOrbState.BREAK -> lerp(primaryBase, Color(0xFF4CC9B0), 0.65f)
        SharedFocusOrbState.OVERTIME -> lerp(primaryBase, Color(0xFFF58A4B), 0.55f)
        SharedFocusOrbState.PAUSED -> lerp(primaryBase, Color(0xFF8E95A8), 0.45f)
        else -> primaryBase
    }
    val targetSecondary = when (orbState) {
        SharedFocusOrbState.BREAK -> Color(0xFF6BB7FF)
        SharedFocusOrbState.OVERTIME -> Color(0xFFF26457)
        else -> secondaryBase
    }
    val targetTertiary = if (orbState == SharedFocusOrbState.OVERTIME) Color(0xFFFFB454) else tertiaryBase

    val primaryCol by animateColorAsState(targetPrimary, spring(stiffness = Spring.StiffnessVeryLow), label = "wo_p")
    val secondaryCol by animateColorAsState(targetSecondary, spring(stiffness = Spring.StiffnessVeryLow), label = "wo_s")
    val tertiaryCol by animateColorAsState(targetTertiary, spring(stiffness = Spring.StiffnessVeryLow), label = "wo_t")
    val intensity by animateFloatAsState(spec.intensityScale, spring(stiffness = Spring.StiffnessLow), label = "wo_i")
    val overtimeMix by animateFloatAsState(spec.overtimeMix, spring(stiffness = Spring.StiffnessLow), label = "wo_o")

    val clock = if (reducedMotion) {
        0.5f
    } else {
        val transition = rememberInfiniteTransition(label = "watch_orb_clock")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = (2.0 * PI * 10.0).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = (spec.breathPeriodSeconds * 10_000f).toInt().coerceAtLeast(18_000), easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "watch_orb_time"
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
                    shader.setFloatUniform("uIntensity", intensity * 0.92f)
                    shader.setFloatUniform("uOvertimeMix", overtimeMix)
                    shader.setFloatUniform("uIsDark", 1f)
                    drawRect(brush = brush)
                } else {
                    val r = min(w, h) * (0.44f + 0.14f * breath)
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                primaryCol.copy(alpha = 0.34f * intensity),
                                secondaryCol.copy(alpha = 0.18f * intensity),
                                Color.Transparent
                            ),
                            center = Offset(w * 0.5f, h * 0.48f),
                            radius = r * 1.35f
                        )
                    )
                }
            }
            .testTag("watch_breathing_focus_orb")
    )
}

internal data class WatchEmberEvent(
    val id: Long,
    val cardColor: Color,
    val seed: Float
)

@Stable
class WatchEmberDissolveController {
    internal val activeEvents = mutableStateListOf<WatchEmberEvent>()
    private var nextId = 1L

    fun trigger(cardColor: Color) {
        if (activeEvents.size >= 2) activeEvents.removeAt(0)
        activeEvents.add(
            WatchEmberEvent(
                id = nextId++,
                cardColor = cardColor,
                seed = Random.nextFloat() * 100f
            )
        )
    }

    internal fun dismiss(id: Long) {
        activeEvents.removeAll { it.id == id }
    }
}

@Composable
fun rememberWatchEmberDissolveController(): WatchEmberDissolveController =
    remember { WatchEmberDissolveController() }

/**
 * Strictly SDR swirling-flame Ember Dissolve task deletion overlay for Wear OS.
 * Skipped automatically in ambient mode; fades gently over 220ms when reduced motion is active.
 */
@Composable
fun WatchEmberDissolveOverlay(
    controller: WatchEmberDissolveController,
    enabled: Boolean,
    modifier: Modifier = Modifier
) {
    val effects = LocalWatchVisualEffectsConfig.current
    if (!enabled || effects.isAmbient) return

    Box(modifier = modifier.fillMaxSize()) {
        controller.activeEvents.forEach { event ->
            androidx.compose.runtime.key(event.id) {
                SingleWatchEmberDissolve(
                    event = event,
                    reducedMotion = effects.reducedMotion,
                    onFinished = { controller.dismiss(event.id) }
                )
            }
        }
    }
}

private fun buildPaddedWatchSilhouette(wPx: Int, cardHPx: Int, headPx: Int, rPx: Float, argb: Int): Bitmap {
    val w = wPx.coerceIn(24, 512)
    val h = cardHPx.coerceIn(24, 256)
    val head = headPx.coerceIn(0, 192)
    val bmp = Bitmap.createBitmap(w, h + head, Bitmap.Config.ARGB_8888)
    // Purely transparent bitmap except the softly rounded card silhouette (no dark slab around it).
    val canvas = Canvas(bmp)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = argb }
    val r = rPx.coerceAtMost(min(w, h) * 0.5f)
    canvas.drawRoundRect(RectF(0f, head.toFloat(), w.toFloat(), (head + h).toFloat()), r, r, paint)
    return bmp
}

@Composable
private fun SingleWatchEmberDissolve(
    event: WatchEmberEvent,
    reducedMotion: Boolean,
    onFinished: () -> Unit
) {
    val progress = remember(event.id) { Animatable(0f) }
    val motes = remember(event.id) {
        val rng = Random(event.id.hashCode())
        List(18) {
            Triple(
                rng.nextFloat(),
                0.14f + rng.nextFloat() * 0.78f,
                rng.nextFloat() * 0.42f
            )
        }
    }

    LaunchedEffect(event.id, reducedMotion) {
        val ms = if (reducedMotion) {
            SharedOpticalSpecs.EMBER_DISSOLVE_REDUCED_MS
        } else {
            SharedOpticalSpecs.WATCH_EMBER_DISSOLVE_DURATION_MS
        }
        progress.animateTo(1f, tween(durationMillis = ms, easing = LinearEasing))
        onFinished()
    }

    val p = progress.value
    val shader = remember(event.id) {
        if (!reducedMotion && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching { RuntimeShader(SharedOpticalShaders.EMBER_DISSOLVE_AGSL) }.getOrNull()
        } else {
            null
        }
    }
    val brush = remember(shader) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && shader != null) ShaderBrush(shader) else null
    }
    val bmp = remember(event.id) {
        val cardH = 88
        val headH = (cardH * SharedOpticalSpecs.EMBER_DISSOLVE_FLAME_HEADROOM_RATIO).toInt()
        buildPaddedWatchSilhouette(260, cardH, headH, 36f, event.cardColor.toArgb())
    }
    val cardShader = remember(bmp) {
        BitmapShader(bmp, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
    }
    val localMatrix = remember { Matrix() }

    Canvas(modifier = Modifier.fillMaxSize().testTag("watch_ember_dissolve_overlay")) {
        val cw = size.width * 0.78f
        val ch = size.height * 0.25f
        val headroom = ch * SharedOpticalSpecs.EMBER_DISSOLVE_FLAME_HEADROOM_RATIO
        val totalH = ch + headroom
        val cardTopUv = headroom / totalH
        val left = (size.width - cw) * 0.5f
        val top = (size.height - ch) * 0.46f

        if (!reducedMotion && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && shader != null && brush != null) {
            localMatrix.reset()
            localMatrix.setScale(
                cw / bmp.width.toFloat().coerceAtLeast(1f),
                totalH / bmp.height.toFloat().coerceAtLeast(1f)
            )
            cardShader.setLocalMatrix(localMatrix)
            shader.setInputShader("cardContent", cardShader)
            shader.setFloatUniform("iResolution", cw, totalH)
            shader.setFloatUniform("uProgress", p)
            shader.setFloatUniform("uSeed", event.seed)
            shader.setFloatUniform("uHdrGain", 1.0f) // Strictly SDR on Wear OS
            shader.setFloatUniform("uCardTopUv", cardTopUv)
            drawContext.canvas.save()
            drawContext.canvas.translate(left, top - headroom)
            clipRect(0f, 0f, cw, totalH) {
                drawRect(brush = brush, topLeft = Offset.Zero, size = Size(cw, totalH))
            }
            drawContext.canvas.restore()
        } else {
            val alpha = (1f - p).coerceIn(0f, 1f)
            drawRoundRect(
                color = lerp(event.cardColor, Color(0xFFFF6B1A), p * 0.7f).copy(alpha = alpha),
                topLeft = Offset(left, top),
                size = Size(cw, ch),
                cornerRadius = CornerRadius(22.dp.toPx(), 22.dp.toPx())
            )
        }

        if (!reducedMotion) {
            motes.forEachIndexed { idx, (xf, yf, delay) ->
                val lt = ((p - delay) / (1f - delay).coerceAtLeast(0.1f)).coerceIn(0f, 1f)
                if (lt > 0.01f && lt < 0.99f) {
                    val mx = left + cw * xf + (if (idx % 2 == 0) 1f else -1f) * 18.dp.toPx() * lt
                    val my = top + ch * yf - 56.dp.toPx() * lt
                    val a = sin(lt * PI).toFloat().coerceIn(0f, 1f)
                    val col = if (lt < 0.35f) Color(0xFFFFE066) else Color(0xFFFF6B1A)
                    drawCircle(col.copy(alpha = a * 0.9f), 2.2.dp.toPx() * (1f - lt * 0.4f), Offset(mx, my))
                }
            }
        }
    }
}

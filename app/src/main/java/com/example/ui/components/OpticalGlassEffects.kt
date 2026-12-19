package com.example.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.RenderEffect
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
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogWindowProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.shared.SharedFocusOrbState
import com.example.shared.SharedFoilFinish
import com.example.shared.SharedOpticalShaders
import com.example.shared.SharedOpticalSpecs
import com.example.ui.theme.LocalIsDarkTheme
import java.util.function.Consumer
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

fun isLiquidGlassSupported(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

fun isWindowBlurSupported(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

fun isOpticalShaderSupported(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

/**
 * Observes OS cross-window blur availability on Android 12+ and disables gracefully under
 * Battery Saver or when the OEM/system turns cross-window blur off.
 */
@Composable
fun rememberCrossWindowBlurEnabled(): Boolean {
    val context = LocalContext.current
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return false

    val windowManager = remember(context) {
        context.getSystemService(WindowManager::class.java)
    }
    val powerManager = remember(context) {
        context.getSystemService(PowerManager::class.java)
    }
    var enabled by remember(context) {
        mutableStateOf(
            runCatching {
                (windowManager?.isCrossWindowBlurEnabled == true) &&
                    (powerManager?.isPowerSaveMode != true)
            }.getOrDefault(false)
        )
    }

    DisposableEffect(windowManager, powerManager) {
        if (windowManager == null) {
            return@DisposableEffect onDispose {}
        }
        val listener = Consumer<Boolean> { available ->
            enabled = available && (powerManager?.isPowerSaveMode != true)
        }
        val registered = runCatching {
            windowManager.addCrossWindowBlurEnabledListener(listener)
            true
        }.getOrDefault(false)
        onDispose {
            if (registered) {
                runCatching { windowManager.removeCrossWindowBlurEnabledListener(listener) }
            }
        }
    }
    return enabled
}

/**
 * Applies native SurfaceFlinger cross-window backdrop blur (`FLAG_BLUR_BEHIND` +
 * `blurBehindRadius`) to a modal bottom sheet or dialog window when supported and enabled.
 * Restores previous window flags and radius cleanly on disposal.
 */
@Composable
fun WindowBackdropBlurEffect(
    enabled: Boolean,
    blurRadiusDp: Dp = 28.dp
) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
    val liveSupported = rememberCrossWindowBlurEnabled()
    val view = LocalView.current
    val density = LocalDensity.current
    val radiusPx = with(density) { blurRadiusDp.roundToPx() }.coerceIn(0, 120)

    DisposableEffect(view, enabled, liveSupported, radiusPx) {
        val window = (view.parent as? DialogWindowProvider)?.window
        if (window == null || !enabled || !liveSupported || radiusPx <= 0) {
            return@DisposableEffect onDispose {}
        }
        val originalFlags = window.attributes.flags
        val originalBlurBehind = window.attributes.blurBehindRadius
        runCatching {
            window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
            window.attributes = window.attributes.apply {
                blurBehindRadius = radiusPx
            }
            window.setBackgroundBlurRadius(radiusPx)
        }
        onDispose {
            runCatching {
                window.setBackgroundBlurRadius(0)
                val nextAttrs = window.attributes
                nextAttrs.blurBehindRadius = originalBlurBehind
                if ((originalFlags and WindowManager.LayoutParams.FLAG_BLUR_BEHIND) == 0) {
                    nextAttrs.flags = nextAttrs.flags and WindowManager.LayoutParams.FLAG_BLUR_BEHIND.inv()
                }
                window.attributes = nextAttrs
            }
        }
    }
}

/**
 * Applies the Liquid Glass edge-refraction AGSL shader to a **background backing layer only**
 * so foreground text and icons remain 100% razor sharp.
 */
@Composable
fun Modifier.liquidGlassBackingLayer(
    cornerRadius: Dp,
    enabled: Boolean,
    blurRadius: Dp = 0.dp,
    rimWidth: Dp = 14.dp,
    refraction: Dp = 4.5.dp
): Modifier {
    if (!enabled || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return this
    val shader = remember {
        runCatching { RuntimeShader(SharedOpticalShaders.LIQUID_GLASS_EDGE_AGSL) }.getOrNull()
    } ?: return this
    val density = LocalDensity.current
    return this.graphicsLayer {
        val w = size.width.coerceAtLeast(1f)
        val h = size.height.coerceAtLeast(1f)
        val cornerPx = with(density) { cornerRadius.toPx() }.coerceAtLeast(1f)
        val rimPx = with(density) { rimWidth.toPx() }.coerceAtLeast(2f)
        val refractPx = with(density) { refraction.toPx() }.coerceAtLeast(0f)
        shader.setFloatUniform("iResolution", w, h)
        shader.setFloatUniform("uCornerRadiusPx", cornerPx)
        shader.setFloatUniform("uRimWidthPx", rimPx)
        shader.setFloatUniform("uRefractionPx", refractPx)
        val refractionEffect = RenderEffect.createRuntimeShaderEffect(shader, "content")
        val blurPx = with(density) { blurRadius.toPx() }
        val finalEffect = if (blurPx > 0.5f) {
            val blurEffect = RenderEffect.createBlurEffect(blurPx, blurPx, Shader.TileMode.CLAMP)
            RenderEffect.createChainEffect(refractionEffect, blurEffect)
        } else {
            refractionEffect
        }
        renderEffect = finalEffect.asComposeRenderEffect()
        clip = true
    }
}

/**
 * Crisp Fresnel top-edge catchlight and specular bevel overlay for Liquid Glass pills, FABs,
 * and sheets. Draws cleanly without touching foreground legibility.
 */
@Composable
fun Modifier.liquidGlassRim(
    cornerRadius: Dp,
    enabled: Boolean,
    topOnly: Boolean = false,
    intensity: Float = 1f
): Modifier {
    if (!enabled) return this
    val isDark = LocalIsDarkTheme.current
    val strength = intensity.coerceIn(0f, 1.4f)
    return this.drawWithContent {
        drawContent()
        val w = size.width
        val h = size.height
        if (w <= 2f || h <= 2f) return@drawWithContent
        val r = cornerRadius.toPx().coerceAtMost(min(w, h) * 0.5f)
        val strokePx = 1.15.dp.toPx()
        val topHighlight = if (isDark) Color.White.copy(alpha = 0.34f * strength) else Color.White.copy(alpha = 0.68f * strength)
        val midRim = if (isDark) Color.White.copy(alpha = 0.08f * strength) else Color.White.copy(alpha = 0.22f * strength)
        val botRim = if (isDark) Color.Black.copy(alpha = 0.16f * strength) else Color.Black.copy(alpha = 0.06f * strength)

        if (topOnly) {
            val topBrush = Brush.horizontalGradient(
                0f to Color.Transparent,
                0.2f to topHighlight,
                0.5f to topHighlight.copy(alpha = topHighlight.alpha * 1.15f),
                0.8f to topHighlight,
                1f to Color.Transparent
            )
            drawRoundRect(
                brush = Brush.verticalGradient(
                    0f to topHighlight,
                    0.06f to midRim,
                    0.18f to Color.Transparent
                ),
                topLeft = Offset(strokePx * 0.5f, strokePx * 0.5f),
                size = Size(w - strokePx, h - strokePx),
                cornerRadius = CornerRadius(r, r),
                style = Stroke(width = strokePx)
            )
            drawLine(
                brush = topBrush,
                start = Offset(r * 0.8f, strokePx),
                end = Offset(w - r * 0.8f, strokePx),
                strokeWidth = strokePx * 1.1f
            )
        } else {
            // Subtle inner glass edge shine around full contour.
            drawRoundRect(
                brush = Brush.verticalGradient(
                    0.0f to topHighlight,
                    0.35f to midRim,
                    0.78f to Color.Transparent,
                    1.0f to botRim
                ),
                topLeft = Offset(strokePx * 0.5f, strokePx * 0.5f),
                size = Size(w - strokePx, h - strokePx),
                cornerRadius = CornerRadius(r, r),
                style = Stroke(width = strokePx)
            )
        }
    }
}

/**
 * Permissionless gyroscope / game rotation vector tilt state normalized to [-1, 1] for driving
 * thin-film metallic foil sheen. Auto-recenters neutral posture and pauses cleanly in background
 * or Battery Saver.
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
                    // Gently recenter so prolonged tilted holding stays responsive.
                    basePitch += (pitch - basePitch) * 0.008f
                    baseRoll += (roll - baseRoll) * 0.008f
                }

                var dx = (roll - baseRoll) / 0.42f
                var dy = (pitch - basePitch) / 0.42f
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
 * Dual alternating thin-film iridescent foil sheen for Focus hero and wallet task cards.
 * - `PEARLESCENT` (cards 0 & 2): subtle Apple Card–style champagne/pearl/ice-mint gleam.
 * - `PRISMATIC` (cards 1 & 3): expressive cosine spectrum lavender/rose-gold/mint ribbon.
 * Combines live gyroscope tilt with mouse hover / touch press spring offset.
 */
@Composable
fun Modifier.iridescentFoilSheen(
    finish: SharedFoilFinish,
    enabled: Boolean,
    tilt: Offset,
    cornerRadius: Dp = 28.dp,
    strength: Float = 1f
): Modifier {
    if (!enabled) return this
    val isDark = LocalIsDarkTheme.current
    var pointerTarget by remember { mutableStateOf(Offset.Zero) }
    val pointerX by animateFloatAsState(
        targetValue = pointerTarget.x,
        animationSpec = spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow),
        label = "foil_ptr_x"
    )
    val pointerY by animateFloatAsState(
        targetValue = pointerTarget.y,
        animationSpec = spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow),
        label = "foil_ptr_y"
    )

    val combinedX = (tilt.x + pointerX * 0.55f).coerceIn(-1f, 1f)
    val combinedY = (tilt.y + pointerY * 0.55f).coerceIn(-1f, 1f)
    val shader = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching { RuntimeShader(SharedOpticalShaders.IRIDESCENT_FOIL_AGSL) }.getOrNull()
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
                shader.setFloatUniform("uFinishMix", finish.mixFactor)
                shader.setFloatUniform("uStrength", strength.coerceIn(0f, 1.3f))
                shader.setFloatUniform("uIsDark", if (isDark) 1f else 0f)
                drawRoundRect(brush = brush, cornerRadius = corner)
            } else {
                // Smooth multi-stop gradient fallback for API 24–32.
                val shift = (combinedX * 0.35f + combinedY * 0.25f)
                val colors = if (finish == SharedFoilFinish.PEARLESCENT) {
                    listOf(
                        Color.Transparent,
                        Color(0xFFFDF7EC).copy(alpha = 0.22f * strength),
                        Color(0xFFDCEFF8).copy(alpha = 0.26f * strength),
                        Color(0xFFF2E6F7).copy(alpha = 0.16f * strength),
                        Color.Transparent
                    )
                } else {
                    listOf(
                        Color.Transparent,
                        Color(0xFFB39DFF).copy(alpha = 0.28f * strength),
                        Color(0xFFFFB2CF).copy(alpha = 0.26f * strength),
                        Color(0xFFA0F0DF).copy(alpha = 0.26f * strength),
                        Color(0xFF9EC7FF).copy(alpha = 0.22f * strength),
                        Color.Transparent
                    )
                }
                drawRoundRect(
                    brush = Brush.linearGradient(
                        colors = colors,
                        start = Offset(w * (0.05f + shift), 0f),
                        end = Offset(w * (0.95f + shift), h)
                    ),
                    cornerRadius = corner
                )
            }

            // Hairline metallic inner bevel ring.
            drawRoundRect(
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = if (finish == SharedFoilFinish.PRISMATIC) 0.44f else 0.36f),
                        Color.White.copy(alpha = 0.06f),
                        Color.Black.copy(alpha = 0.08f)
                    ),
                    start = Offset(0f, 0f),
                    end = Offset(w, h)
                ),
                cornerRadius = corner,
                style = Stroke(width = 1.dp.toPx())
            )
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

private fun buildSilhouetteBitmap(
    widthPx: Int,
    heightPx: Int,
    cornerRadiusPx: Float,
    fillColorArgb: Int
): Bitmap {
    val w = widthPx.coerceIn(16, 1024)
    val h = heightPx.coerceIn(16, 512)
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = fillColorArgb
        style = Paint.Style.FILL
    }
    val r = cornerRadiusPx.coerceAtMost(min(w, h) * 0.5f)
    canvas.drawRoundRect(RectF(0f, 0f, w.toFloat(), h.toFloat()), r, r, paint)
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
        List(26) {
            EmberMote(
                xFrac = rng.nextFloat(),
                yFrac = 0.15f + rng.nextFloat() * 0.78f,
                driftX = (rng.nextFloat() - 0.5f) * 90f,
                risePx = 65f + rng.nextFloat() * 140f,
                radiusDp = 1.6f + rng.nextFloat() * 2.8f,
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

    if (!reducedMotion && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        val shader = remember(event.id) {
            runCatching { RuntimeShader(SharedOpticalShaders.EMBER_DISSOLVE_AGSL) }.getOrNull()
        }
        val contentBitmap = remember(event.id) {
            event.snapshot?.asAndroidBitmap() ?: buildSilhouetteBitmap(
                widthPx = w.toInt(),
                heightPx = h.toInt(),
                cornerRadiusPx = event.cornerRadiusPx,
                fillColorArgb = event.cardColor.toArgb()
            )
        }
        val cardShader = remember(contentBitmap) {
            BitmapShader(contentBitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        }
        val brush = remember(shader) { shader?.let { ShaderBrush(it) } }

        Canvas(modifier = Modifier.fillMaxSize().testTag("ember_dissolve_overlay")) {
            if (shader != null && brush != null) {
                shader.setInputShader("cardContent", cardShader)
                shader.setFloatUniform("iResolution", w, h)
                shader.setFloatUniform("uProgress", p)
                shader.setFloatUniform("uSeed", event.seed)
                shader.setFloatUniform("uHdrGain", hdrGain)
                drawContext.canvas.save()
                drawContext.canvas.translate(rect.left, rect.top)
                drawRect(brush = brush, topLeft = Offset.Zero, size = Size(w, h))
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

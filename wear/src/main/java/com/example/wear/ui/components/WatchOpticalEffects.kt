package com.example.wear.ui.components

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
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.wear.compose.material3.MaterialTheme
import com.example.shared.SharedFocusOrbState
import com.example.shared.SharedFoilFinish
import com.example.shared.SharedOpticalShaders
import com.example.shared.SharedOpticalSpecs
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

fun isWatchOpticalShaderSupported(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

/**
 * Adapted Liquid Glass specular Fresnel rim for round Wear OS EdgeButtons and pill accents.
 * Strictly skipped in ambient mode and keeps inner icons/labels razor sharp.
 */
@Composable
fun Modifier.watchLiquidGlassRim(
    cornerRadius: Dp = 24.dp,
    enabled: Boolean = true,
    intensity: Float = 1.0f
): Modifier {
    val effects = LocalWatchVisualEffectsConfig.current
    if (!enabled || !effects.liquidGlassEdges || effects.isAmbient || !isWatchOpticalShaderSupported()) {
        return this
    }
    val strength = intensity.coerceIn(0f, 1.3f)
    return this.drawWithContent {
        drawContent()
        val w = size.width
        val h = size.height
        if (w <= 2f || h <= 2f) return@drawWithContent
        val r = cornerRadius.toPx().coerceAtMost(min(w, h) * 0.5f)
        val strokePx = 1.0.dp.toPx()
        drawRoundRect(
            brush = Brush.verticalGradient(
                0f to Color.White.copy(alpha = 0.42f * strength),
                0.38f to Color.White.copy(alpha = 0.10f * strength),
                0.85f to Color.Transparent,
                1f to Color.White.copy(alpha = 0.08f * strength)
            ),
            topLeft = Offset(strokePx * 0.5f, strokePx * 0.5f),
            size = Size(w - strokePx, h - strokePx),
            cornerRadius = CornerRadius(r, r),
            style = Stroke(width = strokePx)
        )
    }
}

/**
 * Lightweight edge-refraction shader chained on top/bottom frosted blur bands when the user
 * opts into Liquid Glass edges on Wear OS 4+ / API 33+.
 */
@Composable
fun Modifier.watchLiquidGlassBandRefraction(
    enabled: Boolean,
    rimWidth: Dp = 12.dp,
    refraction: Dp = 3.0.dp
): Modifier {
    if (!enabled || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return this
    val shader = remember {
        runCatching { RuntimeShader(SharedOpticalShaders.LIQUID_GLASS_EDGE_AGSL) }.getOrNull()
    } ?: return this
    val density = LocalDensity.current
    return this.graphicsLayer {
        val w = size.width.coerceAtLeast(1f)
        val h = size.height.coerceAtLeast(1f)
        shader.setFloatUniform("iResolution", w, h)
        shader.setFloatUniform("uCornerRadiusPx", min(w, h) * 0.4f)
        shader.setFloatUniform("uRimWidthPx", with(density) { rimWidth.toPx() }.coerceAtLeast(2f))
        shader.setFloatUniform("uRefractionPx", with(density) { refraction.toPx() }.coerceAtLeast(0f))
        renderEffect = RenderEffect.createRuntimeShaderEffect(shader, "content").asComposeRenderEffect()
        clip = true
    }
}

/**
 * Wrist-tilt sensor state (`TYPE_GAME_ROTATION_VECTOR` fallback `TYPE_ROTATION_VECTOR`) driving
 * alternating pearlescent / prismatic foil sheen on Wear OS wallet cards. Automatically paused
 * when in ambient mode, backgrounded, or Battery Saver.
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

                var dx = (roll - baseRoll) / 0.36f
                var dy = (pitch - basePitch) / 0.36f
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
 * Dual alternating thin-film iridescent foil sheen adapted for round Wear OS OLED cards.
 * - Cards 0 & 2 -> [SharedFoilFinish.PEARLESCENT]
 * - Cards 1 & 3 -> [SharedFoilFinish.PRISMATIC]
 */
@Composable
fun Modifier.watchIridescentFoilSheen(
    finish: SharedFoilFinish,
    tilt: Offset,
    cornerRadius: Dp = 22.dp,
    strength: Float = 0.92f
): Modifier {
    val effects = LocalWatchVisualEffectsConfig.current
    if (!effects.iridescentFoil || effects.isAmbient) return this

    val shader = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching { RuntimeShader(SharedOpticalShaders.IRIDESCENT_FOIL_AGSL) }.getOrNull()
        } else {
            null
        }
    }
    val brush = remember(shader) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && shader != null) ShaderBrush(shader) else null
    }

    return this.drawWithContent {
        drawContent()
        val w = size.width
        val h = size.height
        if (w <= 1f || h <= 1f) return@drawWithContent
        val r = cornerRadius.toPx().coerceAtMost(min(w, h) * 0.5f)
        val corner = CornerRadius(r, r)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && shader != null && brush != null) {
            shader.setFloatUniform("iResolution", w, h)
            shader.setFloatUniform("iTilt", tilt.x.coerceIn(-1f, 1f), tilt.y.coerceIn(-1f, 1f))
            shader.setFloatUniform("uFinishMix", finish.mixFactor)
            shader.setFloatUniform("uStrength", strength.coerceIn(0f, 1.2f))
            shader.setFloatUniform("uIsDark", 1f)
            drawRoundRect(brush = brush, cornerRadius = corner)
        } else {
            val shift = tilt.x * 0.35f + tilt.y * 0.25f
            val colors = if (finish == SharedFoilFinish.PEARLESCENT) {
                listOf(
                    Color.Transparent,
                    Color(0xFFFDF7EC).copy(alpha = 0.20f * strength),
                    Color(0xFFDCEFF8).copy(alpha = 0.24f * strength),
                    Color.Transparent
                )
            } else {
                listOf(
                    Color.Transparent,
                    Color(0xFFB39DFF).copy(alpha = 0.26f * strength),
                    Color(0xFFFFB2CF).copy(alpha = 0.24f * strength),
                    Color(0xFFA0F0DF).copy(alpha = 0.24f * strength),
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
        drawRoundRect(
            brush = Brush.linearGradient(
                listOf(
                    Color.White.copy(alpha = 0.38f),
                    Color.White.copy(alpha = 0.05f),
                    Color.Transparent
                ),
                start = Offset.Zero,
                end = Offset(w, h)
            ),
            cornerRadius = corner,
            style = Stroke(width = 0.9.dp.toPx())
        )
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
 * Silhouette-based strictly SDR Ember Dissolve task deletion overlay for Wear OS.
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

private fun buildWatchSilhouette(wPx: Int, hPx: Int, rPx: Float, argb: Int): Bitmap {
    val w = wPx.coerceIn(24, 512)
    val h = hPx.coerceIn(24, 256)
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = argb }
    val r = rPx.coerceAtMost(min(w, h) * 0.5f)
    canvas.drawRoundRect(RectF(0f, 0f, w.toFloat(), h.toFloat()), r, r, paint)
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
        List(16) {
            Triple(
                rng.nextFloat(),
                0.2f + rng.nextFloat() * 0.7f,
                rng.nextFloat() * 0.42f
            )
        }
    }

    LaunchedEffect(event.id, reducedMotion) {
        val ms = if (reducedMotion) SharedOpticalSpecs.EMBER_DISSOLVE_REDUCED_MS else SharedOpticalSpecs.EMBER_DISSOLVE_DURATION_MS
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
        buildWatchSilhouette(260, 88, 36f, event.cardColor.toArgb())
    }
    val cardShader = remember(bmp) {
        BitmapShader(bmp, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
    }

    Canvas(modifier = Modifier.fillMaxSize().testTag("watch_ember_dissolve_overlay")) {
        val cw = size.width * 0.76f
        val ch = size.height * 0.25f
        val left = (size.width - cw) * 0.5f
        val top = (size.height - ch) * 0.46f

        if (!reducedMotion && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && shader != null && brush != null) {
            shader.setInputShader("cardContent", cardShader)
            shader.setFloatUniform("iResolution", cw, ch)
            shader.setFloatUniform("uProgress", p)
            shader.setFloatUniform("uSeed", event.seed)
            shader.setFloatUniform("uHdrGain", 1.0f) // Strictly SDR on Wear OS
            drawContext.canvas.save()
            drawContext.canvas.translate(left, top)
            drawRect(brush = brush, topLeft = Offset.Zero, size = Size(cw, ch))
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
                    val my = top + ch * yf - 46.dp.toPx() * lt
                    val a = sin(lt * PI).toFloat().coerceIn(0f, 1f)
                    val col = if (lt < 0.35f) Color(0xFFFFE066) else Color(0xFFFF6B1A)
                    drawCircle(col.copy(alpha = a * 0.9f), 2.2.dp.toPx() * (1f - lt * 0.4f), Offset(mx, my))
                }
            }
        }
    }
}

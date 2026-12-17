package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.testTag
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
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
                origin = NormalizedRect(0.12f, 0.08f, 0.88f, 0.22f),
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
    val nextVx = vx * damping + sin((ageSec * 6.2f) + flutterPhase) * flutterAmplitude * dtSec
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

private val SparkWhiteHot = Color(0xFFFFFBF2)
private val SparkChampagne = Color(0xFFFFDF9B)
private val SparkAmber = Color(0xFFFF963D)
private val SparkRoseCoral = Color(0xFFE55B48)
private val SparkEmberEnd = Color(0xFF7D2520)

/**
 * Blackbody-inspired cooling curve for incandescent deletion sparks:
 * white-hot -> champagne gold -> warm amber -> rose-coral -> transparent ember.
 */
fun sparkBlackbodyColor(lifeFraction: Float): Color {
    val t = lifeFraction.coerceIn(0f, 1f)
    val rgb = when {
        t < 0.22f -> lerp(SparkWhiteHot, SparkChampagne, t / 0.22f)
        t < 0.54f -> lerp(SparkChampagne, SparkAmber, (t - 0.22f) / 0.32f)
        t < 0.82f -> lerp(SparkAmber, SparkRoseCoral, (t - 0.54f) / 0.28f)
        else -> lerp(SparkRoseCoral, SparkEmberEnd, (t - 0.82f) / 0.18f)
    }
    val alpha = if (t < 0.58f) 1f else ((1f - t) / 0.42f).let { it * it }
    return rgb.copy(alpha = alpha.coerceIn(0f, 1f))
}

private const val SHAPE_RECT = 0
private const val SHAPE_RIBBON = 1
private const val SHAPE_TRIANGLE = 2
private const val SHAPE_SPARK_STREAK = 3
private const val SHAPE_EMBER = 4

private class LiveParticle {
    var kind: Int = SHAPE_RECT
    var isConfetti: Boolean = true
    var x: Float = 0f
    var y: Float = 0f
    var vx: Float = 0f
    var vy: Float = 0f
    var widthPx: Float = 8f
    var heightPx: Float = 5f
    var tilt: Float = 0f
    var tiltSpeed: Float = 0f
    var spin: Float = 0f
    var spinSpeed: Float = 0f
    var drag: Float = 1.6f
    var gravity: Float = 0.55f
    var flutterPhase: Float = 0f
    var flutterAmp: Float = 0.18f
    var age: Float = 0f
    var lifetime: Float = 2f
    var alpha: Float = 1f
    var frontColor: Color = Color.White
    var backColor: Color = Color.LightGray
    var isFoil: Boolean = false
}

private class DissolveFlash {
    var origin: NormalizedRect = NormalizedRect.CenterCard
    var age: Float = 0f
    var duration: Float = 0.24f
    var active: Boolean = false
}

private val ChampagneGoldFoil = Color(0xFFE9C97E)
private val ChampagneGoldBack = Color(0xFFB39148)
private val SoftIvoryPaper = Color(0xFFF6F1E7)

/**
 * Non-intercepting overlay rendering single-shot celebratory 3D paper confetti and incandescent
 * spark-and-ember deletion dissolves. Coordinates are stored in normalized viewport units so the
 * overlay reacts cleanly to size changes, and the frame loop terminates immediately once all
 * particles finish (zero idle cost).
 */
@Composable
fun ParticleOverlay(
    controller: ParticleBurstController,
    enabled: Boolean,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val palette = remember(scheme.primary, scheme.secondary, scheme.tertiary) {
        listOf(
            scheme.primary,
            scheme.secondary,
            scheme.tertiary,
            lerp(scheme.primary, Color.White, 0.34f),
            SoftIvoryPaper
        )
    }

    val pool = remember { Array(140) { LiveParticle() } }
    var liveCount by remember { mutableIntStateOf(0) }
    var loopGeneration by remember { mutableIntStateOf(0) }
    var frameTick by remember { mutableLongStateOf(0L) }
    val flash = remember { DissolveFlash() }
    val trianglePath = remember { Path() }

    LaunchedEffect(enabled) {
        if (!enabled) {
            liveCount = 0
            flash.active = false
            frameTick++
        }
    }

    LaunchedEffect(controller, enabled, palette) {
        if (!enabled) return@LaunchedEffect
        controller.events.collect { event ->
            val rng = Random(event.seed)
            when (event.kind) {
                ParticleBurstKind.CONFETTI -> {
                    val count = 38
                    for (i in 0 until count) {
                        val slot = if (liveCount < pool.size) pool[liveCount++] else pool[i % pool.size]
                        val fromLeft = i % 2 == 0
                        val emitterX = if (fromLeft) 0.22f + rng.nextFloat() * 0.14f else 0.64f + rng.nextFloat() * 0.14f
                        val emitterY = 0.14f + rng.nextFloat() * 0.08f
                        val angleDeg = if (fromLeft) {
                            -82f + rng.nextFloat() * 58f
                        } else {
                            -156f + rng.nextFloat() * 58f
                        }
                        val rad = angleDeg * Math.PI / 180.0
                        val speed = 0.42f + rng.nextFloat() * 0.52f
                        val foil = rng.nextFloat() < 0.22f
                        val base = if (foil) ChampagneGoldFoil else palette[rng.nextInt(palette.size)]
                        slot.isConfetti = true
                        slot.isFoil = foil
                        slot.kind = when {
                            rng.nextFloat() < 0.52f -> SHAPE_RECT
                            rng.nextFloat() < 0.78f -> SHAPE_RIBBON
                            else -> SHAPE_TRIANGLE
                        }
                        slot.x = emitterX
                        slot.y = emitterY
                        slot.vx = (cos(rad) * speed).toFloat()
                        slot.vy = (sin(rad) * speed * 0.85f).toFloat() - 0.08f
                        slot.widthPx = when (slot.kind) {
                            SHAPE_RIBBON -> 12f + rng.nextFloat() * 6f
                            else -> 8f + rng.nextFloat() * 5f
                        }
                        slot.heightPx = when (slot.kind) {
                            SHAPE_RIBBON -> 3.6f + rng.nextFloat() * 1.8f
                            else -> 6f + rng.nextFloat() * 4f
                        }
                        slot.tilt = rng.nextFloat() * 6.283f
                        slot.tiltSpeed = (5.5f + rng.nextFloat() * 7.5f) * if (rng.nextBoolean()) 1f else -1f
                        slot.spin = rng.nextFloat() * 360f
                        slot.spinSpeed = (90f + rng.nextFloat() * 190f) * if (rng.nextBoolean()) 1f else -1f
                        slot.drag = 1.35f + rng.nextFloat() * 0.85f
                        slot.gravity = 0.46f + rng.nextFloat() * 0.22f
                        slot.flutterPhase = rng.nextFloat() * 6.283f
                        slot.flutterAmp = 0.24f + rng.nextFloat() * 0.28f
                        slot.age = 0f
                        slot.lifetime = 1.85f + rng.nextFloat() * 1.05f
                        slot.alpha = 1f
                        slot.frontColor = base
                        slot.backColor = if (foil) ChampagneGoldBack else lerp(base, Color.Black, 0.30f)
                    }
                }

                ParticleBurstKind.DELETE_SPARKS -> {
                    val o = event.origin
                    flash.origin = o
                    flash.age = 0f
                    flash.duration = 0.22f
                    flash.active = true
                    val count = 36
                    for (i in 0 until count) {
                        val slot = if (liveCount < pool.size) pool[liveCount++] else pool[i % pool.size]
                        val isStreak = i < 22
                        val px = o.left + rng.nextFloat() * o.width
                        val py = o.top + rng.nextFloat() * o.height
                        val dx = (px - o.centerX) / (o.width * 0.5f)
                        val dy = (py - o.centerY) / (o.height * 0.5f)
                        slot.isConfetti = false
                        slot.isFoil = false
                        slot.kind = if (isStreak) SHAPE_SPARK_STREAK else SHAPE_EMBER
                        slot.x = px
                        slot.y = py
                        slot.vx = dx * (if (isStreak) 0.34f + rng.nextFloat() * 0.38f else 0.12f + rng.nextFloat() * 0.18f) +
                            (rng.nextFloat() - 0.5f) * 0.16f
                        slot.vy = dy * (if (isStreak) 0.18f + rng.nextFloat() * 0.22f else 0.08f + rng.nextFloat() * 0.12f) -
                            (if (isStreak) 0.10f + rng.nextFloat() * 0.22f else 0.14f + rng.nextFloat() * 0.18f)
                        slot.widthPx = if (isStreak) 2.2f + rng.nextFloat() * 1.6f else 2.0f + rng.nextFloat() * 2.4f
                        slot.heightPx = if (isStreak) 0.042f + rng.nextFloat() * 0.028f else slot.widthPx
                        slot.drag = if (isStreak) 2.6f + rng.nextFloat() * 1.4f else 1.8f + rng.nextFloat() * 1.1f
                        slot.gravity = if (isStreak) 0.42f + rng.nextFloat() * 0.28f else 0.12f + rng.nextFloat() * 0.14f
                        slot.flutterPhase = rng.nextFloat() * 6.283f
                        slot.flutterAmp = if (isStreak) 0f else 0.22f
                        slot.age = rng.nextFloat() * 0.04f
                        slot.lifetime = if (isStreak) 0.48f + rng.nextFloat() * 0.34f else 0.68f + rng.nextFloat() * 0.38f
                        slot.alpha = 1f
                    }
                }
            }
            loopGeneration++
        }
    }

    LaunchedEffect(loopGeneration, enabled) {
        if (!enabled || (liveCount == 0 && !flash.active)) return@LaunchedEffect
        var prevNanos = 0L
        while (liveCount > 0 || flash.active) {
            withFrameNanos { nowNanos ->
                val dt = if (prevNanos == 0L) 0.016f else ((nowNanos - prevNanos) / 1_000_000_000f).coerceIn(0.001f, 0.04f)
                prevNanos = nowNanos

                if (flash.active) {
                    flash.age += dt
                    if (flash.age >= flash.duration) flash.active = false
                }

                var i = 0
                while (i < liveCount) {
                    val p = pool[i]
                    p.age += dt
                    if (p.age >= p.lifetime || p.y > 1.18f) {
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
                        val damping = exp(-p.drag * dt)
                        p.vx = p.vx * damping + if (p.flutterAmp > 0f) sin(p.age * 9f + p.flutterPhase) * p.flutterAmp * dt else 0f
                        p.vy = (p.vy + p.gravity * dt) * damping
                        p.x += p.vx * dt
                        p.y += p.vy * dt
                    }
                    i++
                }
                frameTick++
            }
        }
    }

    if (!enabled || (liveCount == 0 && !flash.active)) return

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

        if (flash.active) {
            val t = (flash.age / flash.duration).coerceIn(0f, 1f)
            val a = (1f - t) * (1f - t) * 0.28f
            val o = flash.origin
            val cx = o.centerX * w
            val cy = o.centerY * h
            val rx = (o.width * w * 0.68f).coerceAtLeast(32f)
            drawCircle(
                brush = Brush.radialGradient(
                    0.0f to SparkChampagne.copy(alpha = a),
                    0.55f to SparkAmber.copy(alpha = a * 0.42f),
                    1.0f to Color.Transparent,
                    center = Offset(cx, cy),
                    radius = rx
                ),
                radius = rx,
                center = Offset(cx, cy)
            )
        }

        for (i in 0 until liveCount) {
            val p = pool[i]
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
                val color = baseColor.copy(alpha = (p.alpha * if (isGlint) 0.96f else 0.92f).coerceIn(0f, 1f))
                val pw = p.widthPx * dpScale
                val ph = p.heightPx * dpScale * absCos
                withTransform({
                    translate(left = px, top = py)
                    rotate(degrees = p.spin, pivot = Offset.Zero)
                }) {
                    when (p.kind) {
                        SHAPE_TRIANGLE -> {
                            trianglePath.rewind()
                            trianglePath.moveTo(0f, -ph * 0.62f)
                            trianglePath.lineTo(pw * 0.56f, ph * 0.52f)
                            trianglePath.lineTo(-pw * 0.56f, ph * 0.52f)
                            trianglePath.close()
                            drawPath(trianglePath, color = color)
                        }
                        else -> {
                            drawRect(
                                color = color,
                                topLeft = Offset(-pw * 0.5f, -ph * 0.5f),
                                size = Size(pw, ph)
                            )
                        }
                    }
                }
            } else {
                val lifeFrac = (p.age / p.lifetime).coerceIn(0f, 1f)
                val color = sparkBlackbodyColor(lifeFrac)
                if (color.alpha <= 0.01f) continue
                if (p.kind == SHAPE_SPARK_STREAK) {
                    val trailSec = p.heightPx
                    val tailX = (p.x - p.vx * trailSec) * w
                    val tailY = (p.y - p.vy * trailSec) * h
                    val coreW = (p.widthPx * dpScale * (1f - lifeFrac * 0.45f)).coerceAtLeast(1f)
                    drawLine(
                        color = SparkAmber.copy(alpha = color.alpha * 0.28f),
                        start = Offset(tailX, tailY),
                        end = Offset(px, py),
                        strokeWidth = coreW * 2.8f,
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = color,
                        start = Offset(tailX, tailY),
                        end = Offset(px, py),
                        strokeWidth = coreW,
                        cap = StrokeCap.Round
                    )
                } else {
                    val r = (p.widthPx * dpScale * 0.5f * (1f - lifeFrac * 0.35f)).coerceAtLeast(0.8f)
                    drawCircle(
                        color = SparkRoseCoral.copy(alpha = color.alpha * 0.26f),
                        radius = r * 2.4f,
                        center = Offset(px, py)
                    )
                    drawCircle(
                        color = color,
                        radius = r,
                        center = Offset(px, py)
                    )
                }
            }
        }
    }
}

package com.example.ui.components

import android.content.Context
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import com.example.shared.SharedHapticEnvelopePoint
import com.example.shared.SharedHapticEnvelopes

val LocalHapticsEnabled = compositionLocalOf { true }

@Immutable
class ExpressiveHaptics(
    private val view: View,
    private val enabled: Boolean = true
) {
    private fun resolveVibrator(): Vibrator? = runCatching {
        val ctx = view.context ?: return null
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ctx.getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            ctx.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }.getOrNull()

    fun sliderStep() {
        if (!enabled) return
        val code = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            HapticFeedbackConstants.SEGMENT_FREQUENT_TICK
        } else {
            HapticFeedbackConstants.CLOCK_TICK
        }
        view.performHapticFeedback(code)
    }

    fun select() {
        if (!enabled) return
        val code = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            HapticFeedbackConstants.SEGMENT_TICK
        } else {
            HapticFeedbackConstants.CONTEXT_CLICK
        }
        view.performHapticFeedback(code)
    }

    /** Crisp switch detent using Android 14+ TOGGLE_ON/TOGGLE_OFF with fallback. */
    fun toggle(isOn: Boolean, forceWhenEnabling: Boolean = false) {
        if (!enabled && !(forceWhenEnabling && isOn)) return
        val code = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            if (isOn) HapticFeedbackConstants.TOGGLE_ON else HapticFeedbackConstants.TOGGLE_OFF
        } else {
            HapticFeedbackConstants.CONTEXT_CLICK
        }
        view.performHapticFeedback(code)
    }

    fun confirm() {
        if (!enabled) return
        val code = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            HapticFeedbackConstants.CONFIRM
        } else {
            HapticFeedbackConstants.LONG_PRESS
        }
        view.performHapticFeedback(code)
    }

    fun thud() {
        if (!enabled) return
        view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
    }

    fun reject() {
        if (!enabled) return
        val code = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            HapticFeedbackConstants.REJECT
        } else {
            HapticFeedbackConstants.LONG_PRESS
        }
        view.performHapticFeedback(code)
    }

    private fun vibrateTouch(vibrator: Vibrator, effect: VibrationEffect) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            vibrator.vibrate(effect, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_TOUCH))
        } else {
            @Suppress("DEPRECATION")
            vibrator.vibrate(effect)
        }
    }

    /** Crisp tactile tap for floating navigation tabs and wallet deck cards. */
    fun navTap(isReselect: Boolean = false) {
        if (!enabled) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val vibrator = resolveVibrator()
            if (vibrator != null && vibrator.hasVibrator()) {
                val played = runCatching {
                    val click = VibrationEffect.Composition.PRIMITIVE_CLICK
                    if (vibrator.areAllPrimitivesSupported(click)) {
                        val scale = if (isReselect) 0.48f else 0.82f
                        val effect = VibrationEffect.startComposition()
                            .addPrimitive(click, scale)
                            .compose()
                        vibrateTouch(vibrator, effect)
                        true
                    } else {
                        false
                    }
                }.getOrDefault(false)
                if (played) return
            }
        }
        if (isReselect) sliderStep() else select()
    }

    /** Progressive crisp tick while dragging down toward the pull-to-refresh detent. */
    fun pullTick(progress: Float) {
        if (!enabled) return
        val clamped = progress.coerceIn(0f, 1f)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val vibrator = resolveVibrator()
            if (vibrator != null && vibrator.hasVibrator()) {
                val played = runCatching {
                    val tick = VibrationEffect.Composition.PRIMITIVE_TICK
                    if (vibrator.areAllPrimitivesSupported(tick)) {
                        val scale = (0.60f + clamped * 0.40f).coerceIn(0f, 1f)
                        val effect = VibrationEffect.startComposition()
                            .addPrimitive(tick, scale)
                            .compose()
                        vibrateTouch(vibrator, effect)
                        true
                    } else {
                        false
                    }
                }.getOrDefault(false)
                if (played) return
            }
        }
        sliderStep()
    }

    /** Punchy two-stage detent pulse when crossing the pull-to-refresh threshold. */
    fun pullThresholdCross() {
        if (!enabled) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val vibrator = resolveVibrator()
            if (vibrator != null && vibrator.hasVibrator()) {
                val played = runCatching {
                    val click = VibrationEffect.Composition.PRIMITIVE_CLICK
                    if (vibrator.areAllPrimitivesSupported(click)) {
                        val builder = VibrationEffect.startComposition()
                            .addPrimitive(click, 0.90f)
                        val hasThud = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                            vibrator.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_THUD)
                        if (hasThud) {
                            builder.addPrimitive(VibrationEffect.Composition.PRIMITIVE_THUD, 1.0f, 24)
                        } else {
                            builder.addPrimitive(click, 1.0f, 26)
                        }
                        vibrateTouch(vibrator, builder.compose())
                        true
                    } else {
                        false
                    }
                }.getOrDefault(false)
                if (played) return
            }
            view.performHapticFeedback(HapticFeedbackConstants.GESTURE_START)
            return
        }
        view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
    }

    /** Decisive release confirmation when a pull-to-refresh begins syncing. */
    fun pullRelease() {
        if (!enabled) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val vibrator = resolveVibrator()
            if (vibrator != null && vibrator.hasVibrator()) {
                val played = runCatching {
                    val click = VibrationEffect.Composition.PRIMITIVE_CLICK
                    if (vibrator.areAllPrimitivesSupported(click)) {
                        val builder = VibrationEffect.startComposition()
                            .addPrimitive(click, 0.95f)
                        val tick = VibrationEffect.Composition.PRIMITIVE_TICK
                        if (vibrator.areAllPrimitivesSupported(tick)) {
                            builder.addPrimitive(tick, 0.78f, 22)
                        }
                        vibrateTouch(vibrator, builder.compose())
                        true
                    } else {
                        false
                    }
                }.getOrDefault(false)
                if (played) return
            }
        }
        confirm()
    }

    private fun playEnvelope(
        initialSharpness: Float,
        points: List<SharedHapticEnvelopePoint>,
        fallbackComposition: (Vibrator) -> VibrationEffect?,
        legacyFallback: () -> Unit
    ) {
        if (!enabled) return
        val vibrator = resolveVibrator()
        if (vibrator != null && vibrator.hasVibrator()) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA) {
                val played = runCatching {
                    if (vibrator.areEnvelopeEffectsSupported() && points.isNotEmpty()) {
                        val builder = VibrationEffect.BasicEnvelopeBuilder()
                            .setInitialSharpness(initialSharpness.coerceIn(0f, 1f))
                        points.forEach { pt ->
                            builder.addControlPoint(
                                pt.intensity.coerceIn(0f, 1f),
                                pt.sharpness.coerceIn(0f, 1f),
                                pt.durationMs.coerceAtLeast(1L)
                            )
                        }
                        vibrateTouch(vibrator, builder.build())
                        true
                    } else {
                        false
                    }
                }.getOrDefault(false)
                if (played) return
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val played = runCatching {
                    val effect = fallbackComposition(vibrator) ?: return@runCatching false
                    vibrateTouch(vibrator, effect)
                    true
                }.getOrDefault(false)
                if (played) return
            }
        }
        legacyFallback()
    }

    /** Gentle rising optical swell when the random-task spotlight cone opens. */
    fun spotlightSwell() = playEnvelope(
        initialSharpness = 0.20f,
        points = SpotlightSwellEnvelope,
        fallbackComposition = { v ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
                v.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_QUICK_RISE)
            ) {
                VibrationEffect.startComposition()
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_QUICK_RISE, 0.52f)
                    .compose()
            } else null
        },
        legacyFallback = { select() }
    )

    /** Crisp peak detent as the chosen spotlight card lands in view. */
    fun spotlightReveal() = playEnvelope(
        initialSharpness = 0.55f,
        points = SpotlightRevealEnvelope,
        fallbackComposition = { v ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
                v.areAllPrimitivesSupported(
                    VibrationEffect.Composition.PRIMITIVE_CLICK,
                    VibrationEffect.Composition.PRIMITIVE_TICK
                )
            ) {
                val b = VibrationEffect.startComposition()
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 0.92f)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                    v.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_THUD)
                ) {
                    b.addPrimitive(VibrationEffect.Composition.PRIMITIVE_THUD, 0.65f, 36)
                }
                b.addPrimitive(VibrationEffect.Composition.PRIMITIVE_TICK, 0.55f, 52)
                b.compose()
            } else null
        },
        legacyFallback = { confirm() }
    )

    /** Resonant AirDrop-inspired swell settling into a crisp lock-in click on NFC tap. */
    fun nfcRipple() = playEnvelope(
        initialSharpness = 0.18f,
        points = NfcRippleEnvelope,
        fallbackComposition = { v ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
                v.areAllPrimitivesSupported(
                    VibrationEffect.Composition.PRIMITIVE_QUICK_RISE,
                    VibrationEffect.Composition.PRIMITIVE_CLICK
                )
            ) {
                VibrationEffect.startComposition()
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_QUICK_RISE, 0.72f)
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 1.0f, 38)
                    .compose()
            } else null
        },
        legacyFallback = { confirm() }
    )

    /** Crisp double-rise confirmation when an NFC tag finishes writing. */
    fun nfcWriteSuccess() = playEnvelope(
        initialSharpness = 0.35f,
        points = NfcWriteSuccessEnvelope,
        fallbackComposition = { v ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
                v.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_CLICK)
            ) {
                VibrationEffect.startComposition()
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 0.72f)
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 1.0f, 75)
                    .compose()
            } else null
        },
        legacyFallback = { confirm() }
    )

    /** Grounded rising pulse when launching a Pomodoro focus session. */
    fun focusStart() = playEnvelope(
        initialSharpness = 0.30f,
        points = FocusStartEnvelope,
        fallbackComposition = { v ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
                v.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_CLICK)
            ) {
                VibrationEffect.startComposition()
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 0.90f)
                    .compose()
            } else null
        },
        legacyFallback = { confirm() }
    )

    /** Soft downward settle when pausing a focus session. */
    fun focusPause() = playEnvelope(
        initialSharpness = 0.45f,
        points = FocusPauseEnvelope,
        fallbackComposition = { v ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
                v.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_QUICK_FALL)
            ) {
                VibrationEffect.startComposition()
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_QUICK_FALL, 0.58f)
                    .compose()
            } else null
        },
        legacyFallback = { select() }
    )

    /** Falling-confetti celebration (~1.6s): pop + sparkle burst + tapering flutter ticks. */
    fun celebration() = playEnvelope(
        initialSharpness = 0.44f,
        points = CelebrationEnvelope,
        fallbackComposition = { v ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
                v.areAllPrimitivesSupported(
                    VibrationEffect.Composition.PRIMITIVE_QUICK_RISE,
                    VibrationEffect.Composition.PRIMITIVE_CLICK,
                    VibrationEffect.Composition.PRIMITIVE_TICK
                )
            ) {
                val hasLowTick = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                    v.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_LOW_TICK)
                val builder = VibrationEffect.startComposition()
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_QUICK_RISE, 0.56f)
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 0.96f, 40)
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_TICK, 0.74f, 105)
                SharedHapticEnvelopes.CelebrationFlutterTaps.forEachIndexed { idx, (scale, delayMs) ->
                    val primitive = if (hasLowTick && idx >= 3) {
                        VibrationEffect.Composition.PRIMITIVE_LOW_TICK
                    } else {
                        VibrationEffect.Composition.PRIMITIVE_TICK
                    }
                    builder.addPrimitive(primitive, scale.coerceIn(0f, 1f), delayMs)
                }
                builder.compose()
            } else null
        },
        legacyFallback = { confirm() }
    )

    /** Sharp crackling burst-decay matching deletion sparks. */
    fun deleteSparks() = playEnvelope(
        initialSharpness = 0.85f,
        points = DeleteSparksEnvelope,
        fallbackComposition = { v ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
                v.areAllPrimitivesSupported(
                    VibrationEffect.Composition.PRIMITIVE_CLICK,
                    VibrationEffect.Composition.PRIMITIVE_LOW_TICK
                )
            ) {
                VibrationEffect.startComposition()
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 0.88f)
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_LOW_TICK, 0.52f, 28)
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_LOW_TICK, 0.30f, 34)
                    .compose()
            } else null
        },
        legacyFallback = { thud() }
    )

    /** Longer, softer crackling fade matching the ~1.05s AGSL ember dissolve burn front. */
    fun emberDissolve() = playEnvelope(
        initialSharpness = 0.50f,
        points = EmberDissolveEnvelope,
        fallbackComposition = { v ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
                v.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_TICK)
            ) {
                val hasLowTick = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                    v.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_LOW_TICK)
                val p = if (hasLowTick) {
                    VibrationEffect.Composition.PRIMITIVE_LOW_TICK
                } else {
                    VibrationEffect.Composition.PRIMITIVE_TICK
                }
                VibrationEffect.startComposition()
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_TICK, 0.45f)
                    .addPrimitive(p, 0.36f, 110)
                    .addPrimitive(p, 0.28f, 165)
                    .addPrimitive(p, 0.20f, 190)
                    .addPrimitive(p, 0.14f, 220)
                    .compose()
            } else null
        },
        legacyFallback = { thud() }
    )

    companion object {
        internal val SpotlightSwellEnvelope = SharedHapticEnvelopes.SpotlightSwell
        internal val SpotlightRevealEnvelope = SharedHapticEnvelopes.SpotlightReveal
        internal val NfcRippleEnvelope = SharedHapticEnvelopes.NfcRipple
        internal val NfcWriteSuccessEnvelope = SharedHapticEnvelopes.NfcWriteSuccess
        internal val FocusStartEnvelope = SharedHapticEnvelopes.FocusStart
        internal val FocusPauseEnvelope = SharedHapticEnvelopes.FocusPause
        internal val CelebrationEnvelope = SharedHapticEnvelopes.Celebration
        internal val DeleteSparksEnvelope = SharedHapticEnvelopes.DeleteSparks
        internal val EmberDissolveEnvelope = SharedHapticEnvelopes.EmberDissolve
    }
}

@Composable
fun rememberExpressiveHaptics(): ExpressiveHaptics {
    val view = LocalView.current
    val enabled = LocalHapticsEnabled.current
    return remember(view, enabled) { ExpressiveHaptics(view, enabled) }
}

@Composable
fun Modifier.bouncyPressScale(
    interactionSource: InteractionSource,
    pressedScale: Float = 0.94f
): Modifier {
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) pressedScale else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "bouncy_press_scale"
    )
    return graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/**
 * Springy press twist plus symmetric 40° (360° / 9 lobes) spin impulse on each tap
 * for the scalloped cookie FAB shell.
 */
@Composable
fun rememberCookieFabRotation(
    interactionSource: InteractionSource,
    clickCount: Int
): Pair<Float, Float> {
    val isPressed by interactionSource.collectIsPressedAsState()
    val shellRotation by animateFloatAsState(
        targetValue = (clickCount * 40f) + if (isPressed) 22f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "cookie_fab_shell_rotation"
    )
    val iconTilt by animateFloatAsState(
        targetValue = if (isPressed) -12f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "cookie_fab_icon_tilt"
    )
    return shellRotation to iconTilt
}

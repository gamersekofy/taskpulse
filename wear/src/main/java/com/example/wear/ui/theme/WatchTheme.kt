package com.example.wear.ui.theme

import android.content.Context
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import com.example.shared.SharedHapticEnvelopePoint
import com.example.shared.SharedHapticEnvelopes
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.wear.compose.material3.ColorScheme
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.MotionScheme
import androidx.wear.compose.material3.Typography
import androidx.wear.compose.material3.dynamicColorScheme
import com.example.wear.R
import com.example.wear.data.WatchFontSizePreset
import com.example.wear.data.WatchThemeColorPreset
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

val WatchAntonioFamily = FontFamily(
    Font(R.font.antonio, FontWeight.Medium),
    Font(R.font.antonio, FontWeight.Bold)
)

val WatchEditorialItalicFamily = FontFamily(
    Font(R.font.fraunces, FontWeight.SemiBold, FontStyle.Italic),
    Font(R.font.fraunces, FontWeight.Bold, FontStyle.Italic)
)

val WatchFredokaFamily = FontFamily(
    Font(R.font.fredoka, FontWeight.Medium),
    Font(R.font.fredoka, FontWeight.SemiBold),
    Font(R.font.fredoka, FontWeight.Bold)
)

val WatchJakartaFamily = FontFamily(
    Font(R.font.plus_jakarta_sans, FontWeight.Normal),
    Font(R.font.plus_jakarta_sans, FontWeight.Medium),
    Font(R.font.plus_jakarta_sans, FontWeight.SemiBold),
    Font(R.font.plus_jakarta_sans, FontWeight.Bold)
)

val WatchCountdownLargeStyle = TextStyle(
    fontFamily = WatchAntonioFamily,
    fontWeight = FontWeight.Bold,
    fontSize = 38.sp,
    lineHeight = 40.sp,
    letterSpacing = (-0.5).sp,
    fontFeatureSettings = "tnum"
)

val WatchHeroSerifStyle = TextStyle(
    fontFamily = WatchEditorialItalicFamily,
    fontWeight = FontWeight.Bold,
    fontStyle = FontStyle.Italic,
    fontSize = 19.sp,
    lineHeight = 23.sp
)

val WatchFrauncesDisplayFamily = FontFamily(
    Font(R.font.fraunces, FontWeight.Bold)
)

val WatchBungeeInlineFamily = FontFamily(
    Font(R.font.bungee_inline, FontWeight.Normal)
)

val WatchPacificoScriptFamily = FontFamily(
    Font(R.font.pacifico, FontWeight.Normal)
)

val WatchInstrumentSerifFamily = FontFamily(
    Font(R.font.instrument_serif, FontWeight.Normal)
)

val WatchJetBrainsMonoFamily = FontFamily(
    Font(R.font.jetbrains_mono, FontWeight.Medium),
    Font(R.font.jetbrains_mono, FontWeight.Bold)
)

val WatchUrgentCriticalColor = Color(0xFFFF6B5B)
val WatchUrgentSoonColor = Color(0xFFFBBF24)
val WatchBreakMintColor = Color(0xFF6EE7B7)

// Wallet Task Switcher — mirrors the mobile 4-card vibrant pastel & deep-ink palette
val WatchWalletLimeBg = Color(0xFFE9F8A4)
val WatchWalletLimeInk = Color(0xFF1D2804)
val WatchWalletPeriwinkleBg = Color(0xFF9C9BF0)
val WatchWalletPeriwinkleInk = Color(0xFF110F4B)
val WatchWalletSkyBg = Color(0xFFC9DBFA)
val WatchWalletSkyInk = Color(0xFF152445)
val WatchWalletPeachBg = Color(0xFFF9C6A8)
val WatchWalletPeachInk = Color(0xFF3C1707)

fun watchScallopedCookieShape(lobes: Int = 9, depthFraction: Float = 0.065f): GenericShape =
    GenericShape { size, _ ->
        val cx = size.width / 2f
        val cy = size.height / 2f
        val maxR = min(cx, cy)
        val steps = (lobes * 16).coerceAtLeast(96)
        for (i in 0..steps) {
            val theta = (2.0 * PI * i / steps) - (PI / 2.0)
            val r = maxR * (1f - depthFraction + depthFraction * cos(lobes * theta).toFloat())
            val x = cx + r * cos(theta).toFloat()
            val y = cy + r * sin(theta).toFloat()
            if (i == 0) moveTo(x, y) else lineTo(x, y)
        }
        close()
    }

val WatchExpressiveSunburstShape = watchScallopedCookieShape(lobes = 12, depthFraction = 0.10f)
val WatchExpressiveCloverShape = watchScallopedCookieShape(lobes = 4, depthFraction = 0.09f)
val WatchExpressivePentagonShape = watchScallopedCookieShape(lobes = 5, depthFraction = 0.045f)
val WatchExpressiveCookieShape = watchScallopedCookieShape(lobes = 9, depthFraction = 0.06f)

val LocalWatchFontScale = staticCompositionLocalOf { WatchFontSizePreset.MEDIUM.scale }
val LocalWatchStepperVisibilityReporter = staticCompositionLocalOf<(Boolean) -> Unit> { {} }

private val CoralWatchColorScheme = ColorScheme(
    primary = Color(0xFFFF896F),
    primaryDim = Color(0xFFE0694E),
    primaryContainer = Color(0xFF7B240E),
    onPrimary = Color(0xFF4A1100),
    onPrimaryContainer = Color(0xFFFFDAD2),
    secondary = Color(0xFFBEC2FF),
    secondaryDim = Color(0xFF9399EE),
    secondaryContainer = Color(0xFF282A8E),
    onSecondary = Color(0xFF15176E),
    onSecondaryContainer = Color(0xFFE0E0FF),
    tertiary = Color(0xFF6EE7B7),
    tertiaryDim = Color(0xFF34D399),
    tertiaryContainer = Color(0xFF005235),
    onTertiary = Color(0xFF003823),
    onTertiaryContainer = Color(0xFFBFF5DF),
    surfaceContainerLow = Color(0xFF161113),
    surfaceContainer = Color(0xFF211A1D),
    surfaceContainerHigh = Color(0xFF2D2327),
    onSurface = Color(0xFFF7EEF0),
    onSurfaceVariant = Color(0xFFC8B6BA),
    outline = Color(0xFF6E5C61),
    outlineVariant = Color(0xFF3D3135),
    background = Color.Black,
    onBackground = Color.White,
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6)
)

private val IndigoWatchColorScheme = ColorScheme(
    primary = Color(0xFFBEC2FF),
    primaryDim = Color(0xFF9399EE),
    primaryContainer = Color(0xFF282A8E),
    onPrimary = Color(0xFF15176E),
    onPrimaryContainer = Color(0xFFE0E0FF),
    secondary = Color(0xFFC5C0FF),
    secondaryDim = Color(0xFF9D96EC),
    secondaryContainer = Color(0xFF3B3675),
    onSecondary = Color(0xFF1E1952),
    onSecondaryContainer = Color(0xFFE6E2FF),
    tertiary = Color(0xFF6EE7B7),
    tertiaryDim = Color(0xFF34D399),
    tertiaryContainer = Color(0xFF005235),
    onTertiary = Color(0xFF003823),
    onTertiaryContainer = Color(0xFFBFF5DF),
    surfaceContainerLow = Color(0xFF13111C),
    surfaceContainer = Color(0xFF1C1928),
    surfaceContainerHigh = Color(0xFF272336),
    onSurface = Color(0xFFF4EFFA),
    onSurfaceVariant = Color(0xFFB5ADC8),
    outline = Color(0xFF5D5670),
    outlineVariant = Color(0xFF332E42),
    background = Color.Black,
    onBackground = Color.White,
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6)
)

private val EmeraldWatchColorScheme = ColorScheme(
    primary = Color(0xFF6EE7B7),
    primaryDim = Color(0xFF34D399),
    primaryContainer = Color(0xFF005235),
    onPrimary = Color(0xFF003823),
    onPrimaryContainer = Color(0xFFBFF5DF),
    secondary = Color(0xFFA7F3D0),
    secondaryDim = Color(0xFF6EE7B7),
    secondaryContainer = Color(0xFF144233),
    onSecondary = Color(0xFF003823),
    onSecondaryContainer = Color(0xFFD1FAE5),
    tertiary = Color(0xFF38BDF8),
    tertiaryDim = Color(0xFF0EA5E9),
    tertiaryContainer = Color(0xFF0B3B59),
    onTertiary = Color(0xFF002D46),
    onTertiaryContainer = Color(0xFFCAEAFF),
    surfaceContainerLow = Color(0xFF0E1613),
    surfaceContainer = Color(0xFF15211C),
    surfaceContainerHigh = Color(0xFF1F2D27),
    onSurface = Color(0xFFECF7F2),
    onSurfaceVariant = Color(0xFFADC4B9),
    outline = Color(0xFF536A60),
    outlineVariant = Color(0xFF2D3E37),
    background = Color.Black,
    onBackground = Color.White,
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6)
)

private val OceanWatchColorScheme = ColorScheme(
    primary = Color(0xFF38BDF8),
    primaryDim = Color(0xFF0EA5E9),
    primaryContainer = Color(0xFF0B3B59),
    onPrimary = Color(0xFF002D46),
    onPrimaryContainer = Color(0xFFCAEAFF),
    secondary = Color(0xFF7DD3FC),
    secondaryDim = Color(0xFF38BDF8),
    secondaryContainer = Color(0xFF163C52),
    onSecondary = Color(0xFF002A3E),
    onSecondaryContainer = Color(0xFFE0F2FE),
    tertiary = Color(0xFF6EE7B7),
    tertiaryDim = Color(0xFF34D399),
    tertiaryContainer = Color(0xFF005235),
    onTertiary = Color(0xFF003823),
    onTertiaryContainer = Color(0xFFBFF5DF),
    surfaceContainerLow = Color(0xFF0E151B),
    surfaceContainer = Color(0xFF151F28),
    surfaceContainerHigh = Color(0xFF1E2B37),
    onSurface = Color(0xFFEDF5FB),
    onSurfaceVariant = Color(0xFFABC0CF),
    outline = Color(0xFF526675),
    outlineVariant = Color(0xFF2B3B47),
    background = Color.Black,
    onBackground = Color.White,
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6)
)

private val AmberWatchColorScheme = ColorScheme(
    primary = Color(0xFFFBBF24),
    primaryDim = Color(0xFFF59E0B),
    primaryContainer = Color(0xFF5A3B00),
    onPrimary = Color(0xFF3A2400),
    onPrimaryContainer = Color(0xFFFFE59E),
    secondary = Color(0xFFFDE68A),
    secondaryDim = Color(0xFFFBBF24),
    secondaryContainer = Color(0xFF473714),
    onSecondary = Color(0xFF332300),
    onSecondaryContainer = Color(0xFFFEF3C7),
    tertiary = Color(0xFF6EE7B7),
    tertiaryDim = Color(0xFF34D399),
    tertiaryContainer = Color(0xFF005235),
    onTertiary = Color(0xFF003823),
    onTertiaryContainer = Color(0xFFBFF5DF),
    surfaceContainerLow = Color(0xFF18140D),
    surfaceContainer = Color(0xFF231D13),
    surfaceContainerHigh = Color(0xFF30281B),
    onSurface = Color(0xFFF8F2E7),
    onSurfaceVariant = Color(0xFFC9BEAA),
    outline = Color(0xFF6D624F),
    outlineVariant = Color(0xFF3D3629),
    background = Color.Black,
    onBackground = Color.White,
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6)
)

internal fun watchColorSchemeForPreset(
    preset: WatchThemeColorPreset,
    dynamicScheme: ColorScheme?
): ColorScheme {
    val base = when (preset) {
        WatchThemeColorPreset.DYNAMIC -> dynamicScheme ?: CoralWatchColorScheme
        WatchThemeColorPreset.CORAL -> CoralWatchColorScheme
        WatchThemeColorPreset.INDIGO -> IndigoWatchColorScheme
        WatchThemeColorPreset.EMERALD -> EmeraldWatchColorScheme
        WatchThemeColorPreset.TEAL -> OceanWatchColorScheme
        WatchThemeColorPreset.AMBER -> AmberWatchColorScheme
    }
    return base.copy(
        background = Color.Black,
        onBackground = Color.White
    )
}

internal val WatchTypography = Typography(
    defaultFontFamily = WatchJakartaFamily,
    numeralExtraLarge = WatchCountdownLargeStyle,
    numeralLarge = WatchCountdownLargeStyle.copy(fontSize = 32.sp, lineHeight = 34.sp),
    displaySmall = TextStyle(
        fontFamily = WatchEditorialItalicFamily,
        fontWeight = FontWeight.Bold,
        fontStyle = FontStyle.Italic,
        fontSize = 23.sp,
        lineHeight = 27.sp
    ),
    titleLarge = TextStyle(
        fontFamily = WatchFredokaFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 19.sp,
        lineHeight = 23.sp
    ),
    titleMedium = TextStyle(
        fontFamily = WatchFredokaFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 20.sp
    ),
    titleSmall = TextStyle(
        fontFamily = WatchJakartaFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 14.5.sp,
        lineHeight = 18.5.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = WatchJakartaFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 18.sp
    ),
    bodySmall = TextStyle(
        fontFamily = WatchJakartaFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.5.sp,
        lineHeight = 16.sp
    ),
    labelLarge = TextStyle(
        fontFamily = WatchFredokaFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 19.sp
    ),
    labelMedium = TextStyle(
        fontFamily = WatchJakartaFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 17.sp
    ),
    labelSmall = TextStyle(
        fontFamily = WatchJakartaFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.sp,
        lineHeight = 14.sp
    )
)

fun TextStyle.watchScaledBy(scale: Float): TextStyle {
    if (scale == 1f) return this
    return copy(
        fontSize = (fontSize.value * scale).sp,
        lineHeight = if (lineHeight.isSp) (lineHeight.value * scale).sp else lineHeight
    )
}

fun watchScaledTypography(scale: Float): Typography {
    if (scale == 1f) return WatchTypography
    val numeralScale = 1f + (scale - 1f) * 0.4f
    return WatchTypography.copy(
        numeralExtraLarge = WatchTypography.numeralExtraLarge.watchScaledBy(numeralScale),
        numeralLarge = WatchTypography.numeralLarge.watchScaledBy(numeralScale),
        numeralMedium = WatchTypography.numeralMedium.watchScaledBy(numeralScale),
        numeralSmall = WatchTypography.numeralSmall.watchScaledBy(numeralScale),
        numeralExtraSmall = WatchTypography.numeralExtraSmall.watchScaledBy(numeralScale),
        displayLarge = WatchTypography.displayLarge.watchScaledBy(scale),
        displayMedium = WatchTypography.displayMedium.watchScaledBy(scale),
        displaySmall = WatchTypography.displaySmall.watchScaledBy(scale),
        titleLarge = WatchTypography.titleLarge.watchScaledBy(scale),
        titleMedium = WatchTypography.titleMedium.watchScaledBy(scale),
        titleSmall = WatchTypography.titleSmall.watchScaledBy(scale),
        bodyExtraSmall = WatchTypography.bodyExtraSmall.watchScaledBy(scale),
        bodySmall = WatchTypography.bodySmall.watchScaledBy(scale),
        bodyMedium = WatchTypography.bodyMedium.watchScaledBy(scale),
        bodyLarge = WatchTypography.bodyLarge.watchScaledBy(scale),
        labelSmall = WatchTypography.labelSmall.watchScaledBy(scale),
        labelMedium = WatchTypography.labelMedium.watchScaledBy(scale),
        labelLarge = WatchTypography.labelLarge.watchScaledBy(scale)
    )
}

@Composable
fun watchHeroSerifStyle(): TextStyle = WatchHeroSerifStyle.watchScaledBy(LocalWatchFontScale.current)

@Composable
fun watchCountdownLargeStyle(): TextStyle {
    val scale = 1f + (LocalWatchFontScale.current - 1f) * 0.4f
    return WatchCountdownLargeStyle.watchScaledBy(scale)
}

class WatchHaptics(
    private val feedback: HapticFeedback,
    private val context: Context? = null
) {
    private fun resolveVibrator(): Vibrator? = runCatching {
        val ctx = context ?: return null
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ctx.getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            ctx.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }.getOrNull()

    private fun vibrateTouch(vibrator: Vibrator, effect: VibrationEffect) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            vibrator.vibrate(effect, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_TOUCH))
        } else {
            @Suppress("DEPRECATION")
            vibrator.vibrate(effect)
        }
    }

    private fun playEnvelope(
        initialSharpness: Float,
        points: List<SharedHapticEnvelopePoint>,
        fallbackComposition: (Vibrator) -> VibrationEffect?,
        legacyFallback: () -> Unit
    ) {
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

    fun select() {
        feedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }

    fun confirm() {
        feedback.performHapticFeedback(HapticFeedbackType.LongPress)
    }

    /** Gentle rising optical swell when the random-task spotlight cone opens. */
    fun spotlightSwell() = playEnvelope(
        initialSharpness = 0.20f,
        points = SharedHapticEnvelopes.SpotlightSwell,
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
        points = SharedHapticEnvelopes.SpotlightReveal,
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

    /** Grounded rising pulse when launching a Pomodoro focus session. */
    fun focusStart() = playEnvelope(
        initialSharpness = 0.30f,
        points = SharedHapticEnvelopes.FocusStart,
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
        points = SharedHapticEnvelopes.FocusPause,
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
        points = SharedHapticEnvelopes.Celebration,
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
        points = SharedHapticEnvelopes.DeleteSparks,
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
        legacyFallback = { confirm() }
    )
}

@Composable
fun rememberWatchHaptics(): WatchHaptics {
    val haptic = LocalHapticFeedback.current
    val context = LocalContext.current
    return remember(haptic, context) { WatchHaptics(haptic, context) }
}

@Composable
fun TaskPulseWearTheme(
    fontSizePreset: WatchFontSizePreset = WatchFontSizePreset.MEDIUM,
    colorPreset: WatchThemeColorPreset = WatchThemeColorPreset.DYNAMIC,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val dynamicScheme = remember(context) { dynamicColorScheme(context) }
    val colorScheme = watchColorSchemeForPreset(
        preset = colorPreset,
        dynamicScheme = dynamicScheme
    )

    CompositionLocalProvider(LocalWatchFontScale provides fontSizePreset.scale) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = watchScaledTypography(fontSizePreset.scale),
            motionScheme = MotionScheme.expressive(),
            content = content
        )
    }
}

package com.example.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.example.settings.AppFontSizePreset
import com.example.settings.UiDensityMode

enum class CardGroupPosition {
    SINGLE,
    TOP,
    MIDDLE,
    BOTTOM;

    companion object {
        fun forIndex(index: Int, totalCount: Int): CardGroupPosition = when {
            totalCount <= 1 -> SINGLE
            index <= 0 -> TOP
            index >= totalCount - 1 -> BOTTOM
            else -> MIDDLE
        }
    }
}

fun cardShapeForGroup(
    position: CardGroupPosition,
    connected: Boolean,
    standardCornerRadius: Dp
): RoundedCornerShape {
    if (!connected || position == CardGroupPosition.SINGLE) {
        val outer = if (connected) standardCornerRadius.coerceAtMost(18.dp) else standardCornerRadius
        return RoundedCornerShape(outer)
    }
    val outer = standardCornerRadius.coerceAtMost(18.dp)
    val inner = 4.dp
    return when (position) {
        CardGroupPosition.SINGLE -> RoundedCornerShape(outer)
        CardGroupPosition.TOP -> RoundedCornerShape(topStart = outer, topEnd = outer, bottomStart = inner, bottomEnd = inner)
        CardGroupPosition.MIDDLE -> RoundedCornerShape(inner)
        CardGroupPosition.BOTTOM -> RoundedCornerShape(topStart = inner, topEnd = inner, bottomStart = outer, bottomEnd = outer)
    }
}

@Immutable
data class PulseDensityTokens(
    val isCompact: Boolean = false,
    val screenHorizontalPadding: Dp = 16.dp,
    val screenTopPadding: Dp = 12.dp,
    val listSpacing: Dp = 12.dp,
    val cardPadding: Dp = 16.dp,
    val cardVerticalSpacing: Dp = 10.dp,
    val cardCornerRadius: Dp = 26.dp,
    val pillCornerRadius: Dp = 18.dp,
    val chipHorizontalSpacing: Dp = 8.dp,
    val chipVerticalSpacing: Dp = 6.dp,
    val sectionTopPadding: Dp = 6.dp
) {
    companion object {
        val Relaxed = PulseDensityTokens()
        val Compact = PulseDensityTokens(
            isCompact = true,
            screenHorizontalPadding = 12.dp,
            screenTopPadding = 8.dp,
            listSpacing = 8.dp,
            cardPadding = 11.dp,
            cardVerticalSpacing = 6.dp,
            cardCornerRadius = 16.dp,
            pillCornerRadius = 10.dp,
            chipHorizontalSpacing = 6.dp,
            chipVerticalSpacing = 4.dp,
            sectionTopPadding = 2.dp
        )
    }
}

val LocalPulseDensity = staticCompositionLocalOf { PulseDensityTokens.Relaxed }
val LocalIsDarkTheme = staticCompositionLocalOf { false }
val LocalConnectedListCards = staticCompositionLocalOf { false }
val LocalPulseFontScale = staticCompositionLocalOf { AppFontSizePreset.MEDIUM.scale }

internal val ExpressiveDarkColorScheme = darkColorScheme(
    primary = DarkCoralPrimary,
    onPrimary = DarkOnCoralPrimary,
    primaryContainer = DarkCoralContainer,
    onPrimaryContainer = DarkOnCoralContainer,
    secondary = DarkIndigoSecondary,
    onSecondary = DarkOnIndigoSecondary,
    secondaryContainer = DarkIndigoContainer,
    onSecondaryContainer = DarkOnIndigoContainer,
    tertiary = DarkMintTertiary,
    onTertiary = DarkOnMintTertiary,
    tertiaryContainer = DarkMintContainer,
    onTertiaryContainer = DarkOnMintContainer,
    background = DarkBackground,
    onBackground = DarkOnSurface,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceContainer,
    onSurfaceVariant = DarkMuted,
    surfaceContainerLowest = DarkBackground,
    surfaceContainerLow = DarkSurfaceLow,
    surfaceContainer = DarkSurfaceContainer,
    surfaceContainerHigh = DarkSurfaceHigh,
    outline = DarkOutline,
    error = ErrorRed
)

internal val ExpressiveLightColorScheme = lightColorScheme(
    primary = CoralPrimary,
    onPrimary = OnCoralPrimary,
    primaryContainer = CoralContainer,
    onPrimaryContainer = OnCoralContainer,
    secondary = IndigoSecondary,
    onSecondary = OnIndigoSecondary,
    secondaryContainer = IndigoContainer,
    onSecondaryContainer = OnIndigoContainer,
    tertiary = MintTertiary,
    onTertiary = OnMintTertiary,
    tertiaryContainer = MintContainer,
    onTertiaryContainer = OnMintContainer,
    background = CreamBackground,
    onBackground = InkOnSurface,
    surface = CreamSurface,
    onSurface = InkOnSurface,
    surfaceVariant = CreamSurfaceContainer,
    onSurfaceVariant = InkMuted,
    surfaceContainerLowest = CreamBackground,
    surfaceContainerLow = CreamSurfaceLow,
    surfaceContainer = CreamSurfaceContainer,
    surfaceContainerHigh = CreamSurfaceHigh,
    outline = WarmOutline,
    error = ErrorRed,
    errorContainer = ErrorContainerLight,
    onErrorContainer = OnErrorContainerLight
)

val TaskPulseShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(22.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(36.dp)
)

val CompactTaskPulseShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun TaskPulseTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    densityMode: UiDensityMode = UiDensityMode.RELAXED,
    fontSizePreset: AppFontSizePreset = AppFontSizePreset.MEDIUM,
    connectedListCards: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> ExpressiveDarkColorScheme
        else -> ExpressiveLightColorScheme
    }
    val densityTokens = if (densityMode == UiDensityMode.COMPACT) {
        PulseDensityTokens.Compact
    } else {
        PulseDensityTokens.Relaxed
    }
    val shapes = if (densityMode == UiDensityMode.COMPACT) {
        CompactTaskPulseShapes
    } else {
        TaskPulseShapes
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !darkTheme
                controller.isAppearanceLightNavigationBars = !darkTheme
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    window.isNavigationBarContrastEnforced = false
                }
            }
        }
    }

    CompositionLocalProvider(
        LocalPulseDensity provides densityTokens,
        LocalIsDarkTheme provides darkTheme,
        LocalConnectedListCards provides connectedListCards,
        LocalPulseFontScale provides fontSizePreset.scale
    ) {
        MaterialExpressiveTheme(
            colorScheme = colorScheme,
            motionScheme = MotionScheme.expressive(),
            shapes = shapes,
            typography = scaledTaskPulseTypography(fontSizePreset.scale),
            content = content
        )
    }
}

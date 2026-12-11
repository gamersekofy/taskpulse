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
import androidx.compose.ui.graphics.Color
import com.example.settings.AppFontSizePreset
import com.example.settings.AppThemeColorPreset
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

internal fun colorSchemeForPreset(
    preset: AppThemeColorPreset,
    darkTheme: Boolean
) = when (preset) {
    AppThemeColorPreset.DYNAMIC, AppThemeColorPreset.CORAL ->
        if (darkTheme) ExpressiveDarkColorScheme else ExpressiveLightColorScheme

    AppThemeColorPreset.INDIGO -> if (darkTheme) {
        darkColorScheme(
            primary = DarkIndigoSecondary,
            onPrimary = DarkOnIndigoSecondary,
            primaryContainer = DarkIndigoContainer,
            onPrimaryContainer = DarkOnIndigoContainer,
            secondary = DarkSkyAccent,
            onSecondary = Color(0xFF003351),
            secondaryContainer = DarkSkyContainer,
            onSecondaryContainer = DarkOnSkyContainer,
            tertiary = DarkMintTertiary,
            onTertiary = DarkOnMintTertiary,
            tertiaryContainer = DarkMintContainer,
            onTertiaryContainer = DarkOnMintContainer,
            background = Color(0xFF10121E),
            onBackground = Color(0xFFECEEFE),
            surface = Color(0xFF10121E),
            onSurface = Color(0xFFECEEFE),
            surfaceVariant = Color(0xFF202337),
            onSurfaceVariant = Color(0xFFAAB0CB),
            surfaceContainerLowest = Color(0xFF0B0D16),
            surfaceContainerLow = Color(0xFF171A2A),
            surfaceContainer = Color(0xFF202337),
            surfaceContainerHigh = Color(0xFF2A2E47),
            outline = Color(0xFF454B6B),
            error = DarkErrorRed
        )
    } else {
        lightColorScheme(
            primary = IndigoSecondary,
            onPrimary = OnIndigoSecondary,
            primaryContainer = IndigoContainer,
            onPrimaryContainer = OnIndigoContainer,
            secondary = SkyAccent,
            onSecondary = Color.White,
            secondaryContainer = SkyContainer,
            onSecondaryContainer = OnSkyContainer,
            tertiary = MintTertiary,
            onTertiary = OnMintTertiary,
            tertiaryContainer = MintContainer,
            onTertiaryContainer = OnMintContainer,
            background = Color(0xFFF8F9FF),
            onBackground = Color(0xFF181A28),
            surface = Color(0xFFF8F9FF),
            onSurface = Color(0xFF181A28),
            surfaceVariant = Color(0xFFEBEEFC),
            onSurfaceVariant = Color(0xFF535872),
            surfaceContainerLowest = Color.White,
            surfaceContainerLow = Color(0xFFF2F4FF),
            surfaceContainer = Color(0xFFEBEEFC),
            surfaceContainerHigh = Color(0xFFE1E5F8),
            outline = Color(0xFFC5CAE3),
            error = ErrorRed,
            errorContainer = ErrorContainerLight,
            onErrorContainer = OnErrorContainerLight
        )
    }

    AppThemeColorPreset.EMERALD -> if (darkTheme) {
        darkColorScheme(
            primary = DarkMintTertiary,
            onPrimary = DarkOnMintTertiary,
            primaryContainer = DarkMintContainer,
            onPrimaryContainer = DarkOnMintContainer,
            secondary = DarkSkyAccent,
            onSecondary = Color(0xFF003351),
            secondaryContainer = DarkSkyContainer,
            onSecondaryContainer = DarkOnSkyContainer,
            tertiary = DarkAmberUrgent,
            onTertiary = Color(0xFF451A03),
            tertiaryContainer = DarkAmberContainer,
            onTertiaryContainer = DarkOnAmberContainer,
            background = Color(0xFF0D1714),
            onBackground = Color(0xFFE7F5EF),
            surface = Color(0xFF0D1714),
            onSurface = Color(0xFFE7F5EF),
            surfaceVariant = Color(0xFF1A2924),
            onSurfaceVariant = Color(0xFFA0BFB4),
            surfaceContainerLowest = Color(0xFF08100D),
            surfaceContainerLow = Color(0xFF13201C),
            surfaceContainer = Color(0xFF1A2924),
            surfaceContainerHigh = Color(0xFF23352F),
            outline = Color(0xFF3E5950),
            error = DarkErrorRed
        )
    } else {
        lightColorScheme(
            primary = MintTertiary,
            onPrimary = OnMintTertiary,
            primaryContainer = MintContainer,
            onPrimaryContainer = OnMintContainer,
            secondary = SkyAccent,
            onSecondary = Color.White,
            secondaryContainer = SkyContainer,
            onSecondaryContainer = OnSkyContainer,
            tertiary = AmberUrgent,
            onTertiary = Color.White,
            tertiaryContainer = AmberContainer,
            onTertiaryContainer = OnAmberContainer,
            background = Color(0xFFF6FCF9),
            onBackground = Color(0xFF13221D),
            surface = Color(0xFFF6FCF9),
            onSurface = Color(0xFF13221D),
            surfaceVariant = Color(0xFFE4F4ED),
            onSurfaceVariant = Color(0xFF49645A),
            surfaceContainerLowest = Color.White,
            surfaceContainerLow = Color(0xFFEEF9F4),
            surfaceContainer = Color(0xFFE4F4ED),
            surfaceContainerHigh = Color(0xFFD7EDE3),
            outline = Color(0xFFB5D6C8),
            error = ErrorRed,
            errorContainer = ErrorContainerLight,
            onErrorContainer = OnErrorContainerLight
        )
    }

    AppThemeColorPreset.TEAL -> if (darkTheme) {
        darkColorScheme(
            primary = DarkSkyAccent,
            onPrimary = Color(0xFF003351),
            primaryContainer = DarkSkyContainer,
            onPrimaryContainer = DarkOnSkyContainer,
            secondary = DarkCoralPrimary,
            onSecondary = DarkOnCoralPrimary,
            secondaryContainer = DarkCoralContainer,
            onSecondaryContainer = DarkOnCoralContainer,
            tertiary = DarkMintTertiary,
            onTertiary = DarkOnMintTertiary,
            tertiaryContainer = DarkMintContainer,
            onTertiaryContainer = DarkOnMintContainer,
            background = Color(0xFF0C151D),
            onBackground = Color(0xFFEAF3FA),
            surface = Color(0xFF0C151D),
            onSurface = Color(0xFFEAF3FA),
            surfaceVariant = Color(0xFF192633),
            onSurfaceVariant = Color(0xFF9FB4C7),
            surfaceContainerLowest = Color(0xFF070E14),
            surfaceContainerLow = Color(0xFF131E29),
            surfaceContainer = Color(0xFF192633),
            surfaceContainerHigh = Color(0xFF223344),
            outline = Color(0xFF3E5368),
            error = DarkErrorRed
        )
    } else {
        lightColorScheme(
            primary = SkyAccent,
            onPrimary = Color.White,
            primaryContainer = SkyContainer,
            onPrimaryContainer = OnSkyContainer,
            secondary = CoralPrimary,
            onSecondary = OnCoralPrimary,
            secondaryContainer = CoralContainer,
            onSecondaryContainer = OnCoralContainer,
            tertiary = MintTertiary,
            onTertiary = OnMintTertiary,
            tertiaryContainer = MintContainer,
            onTertiaryContainer = OnMintContainer,
            background = Color(0xFFF6FAFE),
            onBackground = Color(0xFF121F2B),
            surface = Color(0xFFF6FAFE),
            onSurface = Color(0xFF121F2B),
            surfaceVariant = Color(0xFFE5F0FA),
            onSurfaceVariant = Color(0xFF4A6073),
            surfaceContainerLowest = Color.White,
            surfaceContainerLow = Color(0xFFEEF5FC),
            surfaceContainer = Color(0xFFE5F0FA),
            surfaceContainerHigh = Color(0xFFD9E9F7),
            outline = Color(0xFFB7CDE0),
            error = ErrorRed,
            errorContainer = ErrorContainerLight,
            onErrorContainer = OnErrorContainerLight
        )
    }

    AppThemeColorPreset.AMBER -> if (darkTheme) {
        darkColorScheme(
            primary = DarkAmberUrgent,
            onPrimary = Color(0xFF451A03),
            primaryContainer = DarkAmberContainer,
            onPrimaryContainer = DarkOnAmberContainer,
            secondary = DarkIndigoSecondary,
            onSecondary = DarkOnIndigoSecondary,
            secondaryContainer = DarkIndigoContainer,
            onSecondaryContainer = DarkOnIndigoContainer,
            tertiary = DarkMintTertiary,
            onTertiary = DarkOnMintTertiary,
            tertiaryContainer = DarkMintContainer,
            onTertiaryContainer = DarkOnMintContainer,
            background = Color(0xFF19140E),
            onBackground = Color(0xFFF9F1E4),
            surface = Color(0xFF19140E),
            onSurface = Color(0xFFF9F1E4),
            surfaceVariant = Color(0xFF2A2218),
            onSurfaceVariant = Color(0xFFC8BA9F),
            surfaceContainerLowest = Color(0xFF110D08),
            surfaceContainerLow = Color(0xFF221B12),
            surfaceContainer = Color(0xFF2A2218),
            surfaceContainerHigh = Color(0xFF362C1F),
            outline = Color(0xFF594B37),
            error = DarkErrorRed
        )
    } else {
        lightColorScheme(
            primary = AmberUrgent,
            onPrimary = Color.White,
            primaryContainer = AmberContainer,
            onPrimaryContainer = OnAmberContainer,
            secondary = IndigoSecondary,
            onSecondary = OnIndigoSecondary,
            secondaryContainer = IndigoContainer,
            onSecondaryContainer = OnIndigoContainer,
            tertiary = MintTertiary,
            onTertiary = OnMintTertiary,
            tertiaryContainer = MintContainer,
            onTertiaryContainer = OnMintContainer,
            background = Color(0xFFFFFCF6),
            onBackground = Color(0xFF241B0F),
            surface = Color(0xFFFFFCF6),
            onSurface = Color(0xFF241B0F),
            surfaceVariant = Color(0xFFFBF0DA),
            onSurfaceVariant = Color(0xFF6A583E),
            surfaceContainerLowest = Color.White,
            surfaceContainerLow = Color(0xFFFFF7E8),
            surfaceContainer = Color(0xFFFBF0DA),
            surfaceContainerHigh = Color(0xFFF5E6C9),
            outline = Color(0xFFDECBA8),
            error = ErrorRed,
            errorContainer = ErrorContainerLight,
            onErrorContainer = OnErrorContainerLight
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun TaskPulseTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    colorPreset: AppThemeColorPreset = AppThemeColorPreset.DYNAMIC,
    densityMode: UiDensityMode = UiDensityMode.RELAXED,
    fontSizePreset: AppFontSizePreset = AppFontSizePreset.MEDIUM,
    connectedListCards: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        colorPreset == AppThemeColorPreset.DYNAMIC && dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        else -> colorSchemeForPreset(colorPreset, darkTheme)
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

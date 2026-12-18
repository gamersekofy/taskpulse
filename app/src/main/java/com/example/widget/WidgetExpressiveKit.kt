package com.example.widget

import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.util.LruCache
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.ColorUtils
import androidx.glance.ColorFilter
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.action.Action
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.LinearProgressIndicator
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.background
import androidx.glance.color.ColorProvider as DayNightColorProvider
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.example.MainActivity
import com.example.R
import com.example.data.WorkPriority
import kotlin.math.roundToInt

/**
 * Shared Material 3 Expressive visual tokens and primitives for TaskPulse mobile widgets,
 * aligned with the Wear OS tiles (soft tonal layering, full-stadium task pills, hollow
 * priority completion rings, and the 270° open-bottom Today arc gauge).
 */
internal data class ExpressiveWidgetPalette(
    val canvas: ColorProvider,
    val pillRowSurface: ColorProvider,
    val pillRowDoneSurface: ColorProvider,
    val pillRowOverdueSurface: ColorProvider,
    val focusHeroWorkSurface: ColorProvider,
    val focusHeroBreakSurface: ColorProvider,
    val emptyCardSurface: ColorProvider,
    val iconButtonSurface: ColorProvider,
    val countBadgeSurface: ColorProvider,
    val workPhasePillSurface: ColorProvider,
    val breakPhasePillSurface: ColorProvider,
    val workTrackSurface: ColorProvider,
    val breakTrackSurface: ColorProvider,
    val priorityLowRing: ColorProvider,
    val primary: ColorProvider,
    val onPrimary: ColorProvider,
    val primaryContainer: ColorProvider,
    val onPrimaryContainer: ColorProvider,
    val tertiary: ColorProvider,
    val onTertiary: ColorProvider,
    val tertiaryContainer: ColorProvider,
    val onTertiaryContainer: ColorProvider,
    val error: ColorProvider,
    val onErrorContainer: ColorProvider,
    val onSurface: ColorProvider,
    val onSurfaceVariant: ColorProvider
)

internal const val TODAY_ARC_SWEEP_DEGREES = 270f
internal const val TODAY_ARC_START_DEGREES = 135f
private const val ARC_MIN_VISIBLE_SWEEP_DEGREES = 14f
private const val MAX_ARC_RENDER_DENSITY = 2.5f

private val arcGaugeBitmapCache = object : LruCache<String, Bitmap>(12) {}

private fun Context.withNightMode(isNight: Boolean): Context {
    val config = Configuration(resources.configuration)
    config.uiMode = (config.uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or
        if (isNight) Configuration.UI_MODE_NIGHT_YES else Configuration.UI_MODE_NIGHT_NO
    return createConfigurationContext(config)
}

@Composable
internal fun rememberExpressiveWidgetPalette(): ExpressiveWidgetPalette {
    val context = LocalContext.current
    val colors = GlanceTheme.colors
    val dayCtx = runCatching { context.withNightMode(false) }.getOrDefault(context)
    val nightCtx = runCatching { context.withNightMode(true) }.getOrDefault(context)

    fun tonal(
        resolve: (
            canvas: Int,
            surface: Int,
            onSurface: Int,
            onSurfaceVariant: Int,
            primary: Int,
            primaryContainer: Int,
            tertiary: Int,
            tertiaryContainer: Int,
            errorContainer: Int,
            isDark: Boolean
        ) -> Int
    ): ColorProvider {
        fun sample(ctx: Context, isDark: Boolean): Color = Color(
            resolve(
                colors.widgetBackground.getColor(ctx).toArgb(),
                colors.surface.getColor(ctx).toArgb(),
                colors.onSurface.getColor(ctx).toArgb(),
                colors.onSurfaceVariant.getColor(ctx).toArgb(),
                colors.primary.getColor(ctx).toArgb(),
                colors.primaryContainer.getColor(ctx).toArgb(),
                colors.tertiary.getColor(ctx).toArgb(),
                colors.tertiaryContainer.getColor(ctx).toArgb(),
                colors.errorContainer.getColor(ctx).toArgb(),
                isDark
            )
        )
        return DayNightColorProvider(
            day = sample(dayCtx, false),
            night = sample(nightCtx, true)
        )
    }

    fun computePill(canvas: Int, surface: Int, onSurface: Int, primary: Int, isDark: Boolean): Int {
        return if (isDark) {
            val lifted = ColorUtils.blendARGB(canvas, onSurface, 0.11f)
            ColorUtils.blendARGB(lifted, primary, 0.04f)
        } else {
            val surfaceLum = ColorUtils.calculateLuminance(surface)
            val canvasLum = ColorUtils.calculateLuminance(canvas)
            if (surfaceLum > canvasLum + 0.015) {
                ColorUtils.blendARGB(canvas, surface, 0.80f)
            } else {
                val shaded = ColorUtils.blendARGB(canvas, onSurface, 0.055f)
                ColorUtils.blendARGB(shaded, primary, 0.03f)
            }
        }
    }

    return ExpressiveWidgetPalette(
        canvas = colors.widgetBackground,
        pillRowSurface = tonal { canvas, surface, onSurface, _, primary, _, _, _, _, isDark ->
            computePill(canvas, surface, onSurface, primary, isDark)
        },
        pillRowDoneSurface = tonal { canvas, _, onSurface, _, _, _, _, _, _, isDark ->
            ColorUtils.blendARGB(canvas, onSurface, if (isDark) 0.055f else 0.03f)
        },
        pillRowOverdueSurface = tonal { canvas, surface, onSurface, _, primary, _, _, _, errorContainer, isDark ->
            val base = computePill(canvas, surface, onSurface, primary, isDark)
            ColorUtils.blendARGB(base, errorContainer, if (isDark) 0.62f else 0.72f)
        },
        focusHeroWorkSurface = tonal { canvas, surface, onSurface, _, primary, primaryContainer, _, _, _, isDark ->
            val base = computePill(canvas, surface, onSurface, primary, isDark)
            ColorUtils.blendARGB(base, primaryContainer, if (isDark) 0.36f else 0.42f)
        },
        focusHeroBreakSurface = tonal { canvas, surface, onSurface, _, primary, _, _, tertiaryContainer, _, isDark ->
            val base = computePill(canvas, surface, onSurface, primary, isDark)
            ColorUtils.blendARGB(base, tertiaryContainer, if (isDark) 0.36f else 0.42f)
        },
        emptyCardSurface = tonal { canvas, surface, onSurface, _, primary, _, _, _, _, isDark ->
            val base = computePill(canvas, surface, onSurface, primary, isDark)
            ColorUtils.blendARGB(canvas, base, 0.82f)
        },
        iconButtonSurface = tonal { canvas, _, onSurface, _, _, _, _, _, _, isDark ->
            ColorUtils.blendARGB(canvas, onSurface, if (isDark) 0.14f else 0.08f)
        },
        countBadgeSurface = tonal { canvas, _, _, _, _, primaryContainer, _, _, _, isDark ->
            ColorUtils.blendARGB(canvas, primaryContainer, if (isDark) 0.60f else 0.72f)
        },
        workPhasePillSurface = tonal { _, _, _, _, primary, primaryContainer, _, _, _, isDark ->
            ColorUtils.blendARGB(primaryContainer, primary, if (isDark) 0.14f else 0.10f)
        },
        breakPhasePillSurface = tonal { _, _, _, _, _, _, tertiary, tertiaryContainer, _, isDark ->
            ColorUtils.blendARGB(tertiaryContainer, tertiary, if (isDark) 0.14f else 0.10f)
        },
        workTrackSurface = tonal { canvas, surface, onSurface, _, primary, primaryContainer, _, _, _, isDark ->
            val hero = ColorUtils.blendARGB(
                computePill(canvas, surface, onSurface, primary, isDark),
                primaryContainer,
                if (isDark) 0.36f else 0.42f
            )
            ColorUtils.blendARGB(hero, onSurface, if (isDark) 0.20f else 0.14f)
        },
        breakTrackSurface = tonal { canvas, surface, onSurface, _, primary, _, _, tertiaryContainer, _, isDark ->
            val hero = ColorUtils.blendARGB(
                computePill(canvas, surface, onSurface, primary, isDark),
                tertiaryContainer,
                if (isDark) 0.36f else 0.42f
            )
            ColorUtils.blendARGB(hero, onSurface, if (isDark) 0.20f else 0.14f)
        },
        priorityLowRing = tonal { _, _, _, onSurfaceVariant, primary, _, _, _, _, _ ->
            ColorUtils.blendARGB(onSurfaceVariant, primary, 0.30f)
        },
        primary = colors.primary,
        onPrimary = colors.onPrimary,
        primaryContainer = colors.primaryContainer,
        onPrimaryContainer = colors.onPrimaryContainer,
        tertiary = colors.tertiary,
        onTertiary = colors.onTertiary,
        tertiaryContainer = colors.tertiaryContainer,
        onTertiaryContainer = colors.onTertiaryContainer,
        error = colors.error,
        onErrorContainer = colors.onErrorContainer,
        onSurface = colors.onSurface,
        onSurfaceVariant = colors.onSurfaceVariant
    )
}

internal fun resolveExpressiveRingColor(
    priority: WorkPriority,
    isOverdue: Boolean,
    palette: ExpressiveWidgetPalette
): ColorProvider = when {
    isOverdue -> palette.error
    priority == WorkPriority.HIGH -> palette.error
    priority == WorkPriority.MEDIUM -> palette.primary
    else -> palette.priorityLowRing
}

/**
 * Renders the 270° open-bottom rounded-cap circular progress arc with a centered solid circle,
 * matching [com.example.wear.tiles.TodayAgendaTileService].
 */
internal fun renderExpressiveArcGaugeBitmap(
    sizePx: Int,
    strokePx: Float,
    progress: Float,
    trackColorArgb: Int,
    activeColorArgb: Int,
    centerFillArgb: Int,
    centerCirclePx: Float
): Bitmap {
    val safeSize = sizePx.coerceAtLeast(1)
    val clampedProgress = progress.coerceIn(0f, 1f)
    val progressBucket = (clampedProgress * 200f).roundToInt()
    val safeStroke = strokePx.coerceIn(1f, safeSize * 0.28f)
    val safeCenter = centerCirclePx.coerceIn(0f, safeSize * 0.72f)
    val cacheKey = "$safeSize:${safeStroke.roundToInt()}:$progressBucket:$trackColorArgb:$activeColorArgb:$centerFillArgb:${safeCenter.roundToInt()}"
    synchronized(arcGaugeBitmapCache) {
        arcGaugeBitmapCache.get(cacheKey)?.let { cached ->
            if (!cached.isRecycled) return cached
        }
    }

    val bitmap = Bitmap.createBitmap(safeSize, safeSize, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val inset = (safeStroke * 0.5f) + 1f
    val arcBounds = RectF(inset, inset, safeSize - inset, safeSize - inset)

    val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = safeStroke
        strokeCap = Paint.Cap.ROUND
    }
    arcPaint.color = trackColorArgb
    canvas.drawArc(arcBounds, TODAY_ARC_START_DEGREES, TODAY_ARC_SWEEP_DEGREES, false, arcPaint)

    if (clampedProgress > 0f) {
        val sweep = (TODAY_ARC_SWEEP_DEGREES * clampedProgress)
            .coerceIn(ARC_MIN_VISIBLE_SWEEP_DEGREES, TODAY_ARC_SWEEP_DEGREES)
        arcPaint.color = activeColorArgb
        canvas.drawArc(arcBounds, TODAY_ARC_START_DEGREES, sweep, false, arcPaint)
    }

    if (safeCenter > 0f) {
        val centerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = centerFillArgb
        }
        val half = safeSize * 0.5f
        canvas.drawCircle(half, half, safeCenter * 0.5f, centerPaint)
    }

    synchronized(arcGaugeBitmapCache) {
        arcGaugeBitmapCache.put(cacheKey, bitmap)
    }
    return bitmap
}

@Composable
internal fun ExpressiveArcGauge(
    progress: Float,
    hasTasks: Boolean,
    palette: ExpressiveWidgetPalette,
    size: Dp = 62.dp,
    stroke: Dp = 6.5.dp,
    iconRes: Int = R.drawable.ic_widget_check
) {
    val context = LocalContext.current
    val density = context.resources.displayMetrics.density.coerceIn(1f, MAX_ARC_RENDER_DENSITY)
    val sizePx = (size.value * density).roundToInt().coerceAtLeast(24)
    val strokePx = stroke.value * density
    val centerCircleDp = size * 0.45f
    val iconDp = size * 0.23f

    val trackBase = if (hasTasks) {
        palette.onPrimaryContainer.getColor(context).toArgb()
    } else {
        palette.onSurfaceVariant.getColor(context).toArgb()
    }
    val trackArgb = ColorUtils.setAlphaComponent(trackBase, 0x3D)
    val activeArgb = palette.primary.getColor(context).toArgb()
    val centerFillArgb = if (hasTasks) {
        activeArgb
    } else {
        ColorUtils.blendARGB(
            palette.emptyCardSurface.getColor(context).toArgb(),
            palette.onSurface.getColor(context).toArgb(),
            0.14f
        )
    }
    val iconTint = if (hasTasks) palette.onPrimary else palette.onSurfaceVariant

    val bitmap = renderExpressiveArcGaugeBitmap(
        sizePx = sizePx,
        strokePx = strokePx,
        progress = progress,
        trackColorArgb = trackArgb,
        activeColorArgb = activeArgb,
        centerFillArgb = centerFillArgb,
        centerCirclePx = centerCircleDp.value * density
    )

    Box(
        modifier = GlanceModifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Image(
            provider = ImageProvider(bitmap),
            contentDescription = null,
            modifier = GlanceModifier.size(size)
        )
        Image(
            provider = ImageProvider(iconRes),
            contentDescription = null,
            colorFilter = ColorFilter.tint(iconTint),
            modifier = GlanceModifier.size(iconDp)
        )
    }
}

@Composable
internal fun ExpressiveProgressBar(
    progress: Float,
    fillColor: ColorProvider,
    trackColor: ColorProvider,
    height: Dp = 6.dp
) {
    LinearProgressIndicator(
        progress = progress.coerceIn(0f, 1f),
        modifier = GlanceModifier
            .fillMaxWidth()
            .height(height)
            .cornerRadius(100.dp),
        color = fillColor,
        backgroundColor = trackColor
    )
}

@Composable
internal fun ExpressiveWidgetHeader(
    title: String,
    iconRes: Int,
    palette: ExpressiveWidgetPalette,
    badgeText: String? = null,
    showRefresh: Boolean = false,
    refreshContentDescription: String = "Refresh widget",
    leadingAction: (@Composable () -> Unit)? = null,
    trailingAction: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = GlanceModifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = GlanceModifier
                .defaultWeight()
                .clickable(actionStartActivity<MainActivity>()),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = GlanceModifier
                    .size(26.dp)
                    .background(palette.primaryContainer)
                    .cornerRadius(100.dp),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    provider = ImageProvider(iconRes),
                    contentDescription = null,
                    colorFilter = ColorFilter.tint(palette.onPrimaryContainer),
                    modifier = GlanceModifier.size(15.dp)
                )
            }
            Spacer(modifier = GlanceModifier.width(7.dp))
            Text(
                text = title,
                style = TextStyle(
                    color = palette.onSurface,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                ),
                maxLines = 1
            )
            if (!badgeText.isNullOrBlank()) {
                Spacer(modifier = GlanceModifier.width(6.dp))
                Box(
                    modifier = GlanceModifier
                        .background(palette.countBadgeSurface)
                        .cornerRadius(100.dp)
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = badgeText,
                        style = TextStyle(
                            color = palette.onPrimaryContainer,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        maxLines = 1
                    )
                }
            }
        }
        if (leadingAction != null) {
            leadingAction()
            Spacer(modifier = GlanceModifier.width(5.dp))
        }
        if (showRefresh) {
            ExpressiveIconCircle(
                iconRes = R.drawable.ic_widget_refresh,
                contentDescription = refreshContentDescription,
                onClick = actionRunCallback<RefreshWidgetAction>(),
                backgroundColor = palette.iconButtonSurface,
                iconColor = palette.onSurfaceVariant,
                visualSize = 28.dp,
                iconSize = 15.dp
            )
            if (trailingAction != null) {
                Spacer(modifier = GlanceModifier.width(5.dp))
            }
        }
        if (trailingAction != null) {
            trailingAction()
        }
    }
}

@Composable
internal fun ExpressiveIconCircle(
    iconRes: Int,
    contentDescription: String,
    onClick: Action,
    backgroundColor: ColorProvider,
    iconColor: ColorProvider,
    visualSize: Dp = 32.dp,
    iconSize: Dp = 17.dp
) {
    Box(
        modifier = GlanceModifier
            .size(visualSize)
            .background(backgroundColor)
            .cornerRadius(100.dp)
            .semantics { this.contentDescription = contentDescription }
            .clickable(onClick),
        contentAlignment = Alignment.Center
    ) {
        Image(
            provider = ImageProvider(iconRes),
            contentDescription = null,
            colorFilter = ColorFilter.tint(iconColor),
            modifier = GlanceModifier.size(iconSize)
        )
    }
}

@Composable
internal fun ExpressiveQuickAddButton(
    palette: ExpressiveWidgetPalette,
    onClick: Action?,
    size: Dp = 32.dp,
    cornerRadius: Dp = 11.dp
) {
    Box(
        modifier = GlanceModifier
            .size(size)
            .background(palette.primary)
            .cornerRadius(cornerRadius)
            .semantics { this.contentDescription = "Quick add task" }
            .then(if (onClick != null) GlanceModifier.clickable(onClick) else GlanceModifier),
        contentAlignment = Alignment.Center
    ) {
        Image(
            provider = ImageProvider(R.drawable.ic_widget_add),
            contentDescription = null,
            colorFilter = ColorFilter.tint(palette.onPrimary),
            modifier = GlanceModifier.size(18.dp)
        )
    }
}

@Composable
internal fun ExpressiveTaskPillRow(
    item: WidgetFocusItemSnapshot,
    subline: String,
    isOverdue: Boolean,
    showCompleteRing: Boolean,
    showPlayButton: Boolean,
    palette: ExpressiveWidgetPalette,
    tintOverdueSurface: Boolean = true
) {
    val rowBg = when {
        item.isDone -> palette.pillRowDoneSurface
        isOverdue && tintOverdueSurface -> palette.pillRowOverdueSurface
        else -> palette.pillRowSurface
    }
    val titleColor = when {
        item.isDone -> palette.onSurfaceVariant
        isOverdue && tintOverdueSurface -> palette.onErrorContainer
        else -> palette.onSurface
    }
    val subColor = when {
        isOverdue && !item.isDone -> palette.error
        else -> palette.onSurfaceVariant
    }

    Column(modifier = GlanceModifier.fillMaxWidth()) {
        Row(
            modifier = GlanceModifier
                .fillMaxWidth()
                .background(rowBg)
                .cornerRadius(100.dp)
                .clickable(actionStartActivity<MainActivity>())
                .padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (item.isDone) {
                Box(
                    modifier = GlanceModifier
                        .size(28.dp)
                        .background(palette.tertiaryContainer)
                        .cornerRadius(100.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        provider = ImageProvider(R.drawable.ic_widget_check),
                        contentDescription = "Completed",
                        colorFilter = ColorFilter.tint(palette.onTertiaryContainer),
                        modifier = GlanceModifier.size(15.dp)
                    )
                }
                Spacer(modifier = GlanceModifier.width(8.dp))
            } else if (showCompleteRing) {
                val ringColor = resolveExpressiveRingColor(
                    priority = item.priority,
                    isOverdue = isOverdue,
                    palette = palette
                )
                Box(
                    modifier = GlanceModifier
                        .size(30.dp)
                        .cornerRadius(100.dp)
                        .semantics { this.contentDescription = "Complete ${item.title}" }
                        .clickable(
                            actionRunCallback<CompleteItemWidgetAction>(
                                actionParametersOf(KEY_WIDGET_ITEM_ID to item.id)
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        provider = ImageProvider(R.drawable.ic_widget_check_ring),
                        contentDescription = null,
                        colorFilter = ColorFilter.tint(ringColor),
                        modifier = GlanceModifier.size(20.dp)
                    )
                }
                Spacer(modifier = GlanceModifier.width(7.dp))
            } else {
                Spacer(modifier = GlanceModifier.width(4.dp))
            }

            Column(modifier = GlanceModifier.defaultWeight()) {
                Text(
                    text = item.title,
                    style = TextStyle(
                        color = titleColor,
                        fontSize = 13.sp,
                        fontWeight = if (item.isDone) FontWeight.Medium else FontWeight.Bold
                    ),
                    maxLines = 1
                )
                Text(
                    text = subline,
                    style = TextStyle(
                        color = subColor,
                        fontSize = 11.sp,
                        fontWeight = if (isOverdue && !item.isDone) FontWeight.Bold else FontWeight.Medium
                    ),
                    maxLines = 1
                )
            }

            if (!item.isDone && showPlayButton) {
                Spacer(modifier = GlanceModifier.width(6.dp))
                ExpressiveIconCircle(
                    iconRes = if (item.isRunning) R.drawable.ic_widget_pause else R.drawable.ic_widget_play,
                    contentDescription = if (item.isRunning) "Pause ${item.title}" else "Focus ${item.title}",
                    onClick = actionRunCallback<StartOrPauseWidgetAction>(
                        actionParametersOf(KEY_WIDGET_ITEM_ID to item.id)
                    ),
                    backgroundColor = if (item.isRunning) palette.primary else palette.primaryContainer,
                    iconColor = if (item.isRunning) palette.onPrimary else palette.onPrimaryContainer,
                    visualSize = 30.dp,
                    iconSize = 16.dp
                )
            }
        }
        Spacer(modifier = GlanceModifier.height(6.dp))
    }
}

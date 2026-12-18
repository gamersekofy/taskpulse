package com.example.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.os.Bundle
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.LocalAppWidgetOptions
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.text.FontFamily
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.example.MainActivity
import com.example.R
import com.example.ui.TimeFormatting
import kotlin.math.roundToInt

enum class WidgetLayoutBucket {
    TINY_LOCK,
    SMALL_LOCK,
    HOME_REGULAR
}

data class WidgetSurfaceConfig(
    val isLockOrAod: Boolean,
    val isMonotone: Boolean,
    val bucket: WidgetLayoutBucket
)

object WidgetLockOptionsParser {
    val TINY_LOCK_SIZE = DpSize(56.dp, 56.dp)
    val SMALL_LOCK_SIZE = DpSize(160.dp, 56.dp)

    fun resolve(
        options: Bundle?,
        size: DpSize,
        previewWidgetCategory: Int? = null
    ): WidgetSurfaceConfig {
        val map = mutableMapOf<String, Any?>()
        if (options != null) {
            for (key in options.keySet()) {
                @Suppress("DEPRECATION")
                map[key] = runCatching { options.get(key) }.getOrNull()
            }
        }
        return resolveFromMap(
            options = map,
            widthDp = size.width.value,
            heightDp = size.height.value,
            previewWidgetCategory = previewWidgetCategory
        )
    }

    fun resolveFromMap(
        options: Map<String, Any?>,
        widthDp: Float,
        heightDp: Float,
        previewWidgetCategory: Int? = null
    ): WidgetSurfaceConfig {
        val hostCategory = previewWidgetCategory
            ?: asInt(options[AppWidgetManager.OPTION_APPWIDGET_HOST_CATEGORY])
            ?: asInt(options["appWidgetCategory"])

        val isKeyguardCategory = hostCategory != null &&
            (hostCategory and AppWidgetProviderInfo.WIDGET_CATEGORY_KEYGUARD) != 0 &&
            (hostCategory and AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN) == 0

        val samsungLockHint = hasSamsungLockHostHint(options)
        val isMonotone = hasMonotoneHint(options)
        val isLockOrAod = isKeyguardCategory || samsungLockHint || isMonotone || heightDp < 105f

        val bucket = when {
            widthDp < 120f && heightDp < 110f -> WidgetLayoutBucket.TINY_LOCK
            heightDp < 105f -> if (widthDp < 120f) WidgetLayoutBucket.TINY_LOCK else WidgetLayoutBucket.SMALL_LOCK
            isLockOrAod && widthDp < 200f && heightDp < 125f -> WidgetLayoutBucket.SMALL_LOCK
            else -> WidgetLayoutBucket.HOME_REGULAR
        }

        return WidgetSurfaceConfig(
            isLockOrAod = isLockOrAod,
            isMonotone = isMonotone,
            bucket = bucket
        )
    }

    private fun hasSamsungLockHostHint(options: Map<String, Any?>): Boolean {
        val lockBooleanKeys = listOf("isLockScreen", "sem_is_lockscreen", "isAod", "sem_is_aod")
        if (lockBooleanKeys.any { options[it] == true }) return true

        val hostKeys = listOf("sem_appwidget_host_category", "hostCategory", "targetHost")
        for (key in hostKeys) {
            val value = options[key] ?: continue
            when (value) {
                is Number -> if (value.toInt() == 2) return true
                is String -> {
                    val lower = value.lowercase()
                    if ("lock" in lower || "aod" in lower || "keyguard" in lower) return true
                }
            }
        }
        return false
    }

    private fun hasMonotoneHint(options: Map<String, Any?>): Boolean {
        val boolKeys = listOf("monotone", "isMonotone", "sem_is_monotone", "isAod", "sem_is_aod")
        if (boolKeys.any { options[it] == true }) return true

        val styleKeys = listOf("widgetStyle", "sem_widget_style", "style")
        for (key in styleKeys) {
            val value = options[key] ?: continue
            when (value) {
                is Number -> if (value.toInt() == 2) return true
                is String -> {
                    val lower = value.lowercase()
                    if ("monotone" in lower || "aod" in lower) return true
                }
            }
        }
        return false
    }

    private fun asInt(value: Any?): Int? = when (value) {
        is Int -> value
        is Number -> value.toInt()
        is String -> value.toIntOrNull()
        else -> null
    }

    fun formatTinyDeadlineBadge(countdownLabel: String?, urgentCount: Int): String {
        if (countdownLabel.isNullOrBlank()) return "Clear"
        val lower = countdownLabel.lowercase()
        if ("overdue" in lower || "late" in lower) return "Late"
        if ("now" in lower) return "Now"
        val match = Regex("(\\d+[mhdw])").find(lower)
        if (match != null) return match.groupValues[1]
        if ("today" in lower) return "Today"
        if ("tomorrow" in lower) return "1d"
        return if (urgentCount > 0) "${urgentCount} due" else "Due"
    }
}

@Composable
internal fun rememberWidgetSurfaceConfig(previewWidgetCategory: Int? = null): WidgetSurfaceConfig {
    val options = LocalAppWidgetOptions.current
    val size = LocalSize.current
    return WidgetLockOptionsParser.resolve(
        options = options,
        size = size,
        previewWidgetCategory = previewWidgetCategory
    )
}

private data class LockWidgetPalette(
    val isMonotone: Boolean,
    val containerBg: ColorProvider,
    val outlineColor: ColorProvider?,
    val primaryText: ColorProvider,
    val secondaryText: ColorProvider,
    val accentTint: ColorProvider,
    val progressTrack: ColorProvider
)

@Composable
private fun lockWidgetPalette(
    isMonotone: Boolean,
    colorfulAccent: ColorProvider = GlanceTheme.colors.primary
): LockWidgetPalette {
    return if (isMonotone) {
        val white = ColorProvider(Color.White)
        LockWidgetPalette(
            isMonotone = true,
            containerBg = ColorProvider(Color.Transparent),
            outlineColor = ColorProvider(Color(0x88FFFFFF)),
            primaryText = white,
            secondaryText = ColorProvider(Color(0xCCFFFFFF)),
            accentTint = white,
            progressTrack = ColorProvider(Color.Transparent)
        )
    } else {
        LockWidgetPalette(
            isMonotone = false,
            containerBg = ColorProvider(Color(0xC2221E2F)),
            outlineColor = ColorProvider(Color(0x40FFFFFF)),
            primaryText = ColorProvider(Color.White),
            secondaryText = ColorProvider(Color(0xD9E6E0F5)),
            accentTint = colorfulAccent,
            progressTrack = ColorProvider(Color(0x44FFFFFF))
        )
    }
}

@Composable
private fun LockSurfaceContainer(
    palette: LockWidgetPalette,
    isTiny: Boolean,
    onClick: androidx.glance.action.Action = actionStartActivity<MainActivity>(),
    content: @Composable () -> Unit
) {
    val modifier = GlanceModifier
        .fillMaxSize()
        .cornerRadius(22.dp)
        .clickable(onClick)

    if (palette.outlineColor != null && (!isTiny || !palette.isMonotone)) {
        Box(
            modifier = modifier
                .background(palette.outlineColor)
                .padding(1.dp)
        ) {
            Box(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .background(palette.containerBg)
                    .cornerRadius(21.dp)
                    .padding(horizontal = if (isTiny) 6.dp else 10.dp, vertical = if (isTiny) 4.dp else 6.dp),
                contentAlignment = Alignment.Center
            ) {
                content()
            }
        }
    } else {
        Box(
            modifier = modifier
                .background(palette.containerBg)
                .padding(horizontal = if (isTiny) 4.dp else 10.dp, vertical = if (isTiny) 4.dp else 6.dp),
            contentAlignment = Alignment.Center
        ) {
            content()
        }
    }
}

@Composable
internal fun FocusLockWidgetContent(
    state: TaskPulseWidgetState,
    config: WidgetSurfaceConfig,
    isPreview: Boolean
) {
    val hero = state.heroItem
    val nowMillis = System.currentTimeMillis()
    val palette = lockWidgetPalette(
        isMonotone = config.isMonotone,
        colorfulAccent = if (hero?.isBreak == true) GlanceTheme.colors.tertiary else GlanceTheme.colors.primary
    )

    if (config.bucket == WidgetLayoutBucket.TINY_LOCK) {
        val metric = when {
            !state.isSignedIn -> "Sign in"
            hero == null -> "Clear"
            else -> {
                val remaining = hero.livePhaseRemainingSeconds(nowMillis)
                val overtime = hero.liveOvertimeSeconds(nowMillis)
                TimeFormatting.formatLiveChipText(
                    remainingSeconds = remaining,
                    overtimeSeconds = overtime,
                    isPaused = hero.isPaused,
                    isBreak = hero.isBreak
                )
            }
        }
        LockSurfaceContainer(palette = palette, isTiny = true) {
            Column(
                modifier = GlanceModifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Image(
                    provider = ImageProvider(
                        if (hero == null && state.isSignedIn) R.drawable.ic_widget_check else R.drawable.ic_widget_bolt
                    ),
                    contentDescription = "Focus timer",
                    colorFilter = ColorFilter.tint(palette.accentTint),
                    modifier = GlanceModifier.size(18.dp)
                )
                Spacer(modifier = GlanceModifier.height(2.dp))
                Text(
                    text = metric,
                    style = TextStyle(
                        color = palette.primaryText,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    ),
                    maxLines = 1
                )
            }
        }
        return
    }

    LockSurfaceContainer(palette = palette, isTiny = false) {
        when {
            !state.isSignedIn -> {
                Row(
                    modifier = GlanceModifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Image(
                        provider = ImageProvider(R.drawable.ic_widget_bolt),
                        contentDescription = null,
                        colorFilter = ColorFilter.tint(palette.accentTint),
                        modifier = GlanceModifier.size(16.dp)
                    )
                    Spacer(modifier = GlanceModifier.width(8.dp))
                    Text(
                        text = "Sign in to Focus",
                        style = TextStyle(
                            color = palette.primaryText,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        maxLines = 1
                    )
                }
            }
            hero == null -> {
                Row(
                    modifier = GlanceModifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Image(
                        provider = ImageProvider(R.drawable.ic_widget_check),
                        contentDescription = null,
                        colorFilter = ColorFilter.tint(palette.accentTint),
                        modifier = GlanceModifier.size(16.dp)
                    )
                    Spacer(modifier = GlanceModifier.width(8.dp))
                    Text(
                        text = "All caught up",
                        style = TextStyle(
                            color = palette.primaryText,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        maxLines = 1,
                        modifier = GlanceModifier.defaultWeight()
                    )
                    if (state.todayDoneCount > 0) {
                        Text(
                            text = "${state.todayDoneCount} done",
                            style = TextStyle(
                                color = palette.secondaryText,
                                fontSize = 11.sp
                            ),
                            maxLines = 1
                        )
                    }
                }
            }
            else -> {
                val remaining = hero.livePhaseRemainingSeconds(nowMillis)
                val overtime = hero.liveOvertimeSeconds(nowMillis)
                val fraction = if (hero.isRunning || hero.isPaused) {
                    hero.livePhaseFraction(nowMillis)
                } else {
                    hero.overallFraction
                }
                val timeLabel = when {
                    overtime > 0L -> "+${TimeFormatting.formatDurationClock(overtime)}"
                    hero.isRunning || hero.isPaused || isPreview -> TimeFormatting.formatDurationClock(remaining)
                    else -> TimeFormatting.formatDurationClock(hero.phaseDurationSeconds)
                }

                Column(
                    modifier = GlanceModifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = GlanceModifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Image(
                            provider = ImageProvider(R.drawable.ic_widget_bolt),
                            contentDescription = null,
                            colorFilter = ColorFilter.tint(palette.accentTint),
                            modifier = GlanceModifier.size(15.dp)
                        )
                        Spacer(modifier = GlanceModifier.width(6.dp))
                        Text(
                            text = hero.title,
                            style = TextStyle(
                                color = palette.primaryText,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            maxLines = 1,
                            modifier = GlanceModifier.defaultWeight()
                        )
                        Spacer(modifier = GlanceModifier.width(6.dp))
                        Text(
                            text = timeLabel,
                            style = TextStyle(
                                color = palette.primaryText,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace
                            ),
                            maxLines = 1
                        )
                        if (!config.isMonotone) {
                            Spacer(modifier = GlanceModifier.width(6.dp))
                            Box(
                                modifier = GlanceModifier
                                    .size(24.dp)
                                    .background(palette.accentTint)
                                    .cornerRadius(12.dp)
                                    .semantics {
                                        this.contentDescription = if (hero.isRunning) "Pause focus" else "Start focus"
                                    }
                                    .clickable(
                                        actionRunCallback<StartOrPauseWidgetAction>(
                                            actionParametersOf(KEY_WIDGET_ITEM_ID to hero.id)
                                        )
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Image(
                                    provider = ImageProvider(
                                        if (hero.isRunning) R.drawable.ic_widget_pause else R.drawable.ic_widget_play
                                    ),
                                    contentDescription = null,
                                    colorFilter = ColorFilter.tint(GlanceTheme.colors.onPrimary),
                                    modifier = GlanceModifier.size(13.dp)
                                )
                            }
                        }
                    }
                    Spacer(modifier = GlanceModifier.height(4.dp))
                    if (config.isMonotone) {
                        WidgetOutlinedProgressBar(
                            progress = fraction,
                            accentColor = palette.accentTint,
                            outlineColor = palette.accentTint,
                            trackColor = palette.progressTrack,
                            innerHeight = 3.dp
                        )
                    } else {
                        ExpressiveProgressBar(
                            progress = fraction,
                            fillColor = palette.accentTint,
                            trackColor = palette.progressTrack,
                            height = 4.dp
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun TodayLockWidgetContent(
    state: TaskPulseWidgetState,
    config: WidgetSurfaceConfig
) {
    val palette = lockWidgetPalette(
        isMonotone = config.isMonotone,
        colorfulAccent = GlanceTheme.colors.tertiary
    )
    val ratio = if (state.todayTotalCount > 0) {
        (state.todayDoneCount.toFloat() / state.todayTotalCount.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    val pct = (ratio * 100f).roundToInt()

    if (config.bucket == WidgetLayoutBucket.TINY_LOCK) {
        val metric = if (!state.isSignedIn) {
            "Sign in"
        } else {
            "${state.todayDoneCount}/${state.todayTotalCount}"
        }
        LockSurfaceContainer(palette = palette, isTiny = true) {
            Column(
                modifier = GlanceModifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Image(
                    provider = ImageProvider(R.drawable.ic_widget_check),
                    contentDescription = "Today progress",
                    colorFilter = ColorFilter.tint(palette.accentTint),
                    modifier = GlanceModifier.size(18.dp)
                )
                Spacer(modifier = GlanceModifier.height(2.dp))
                Text(
                    text = metric,
                    style = TextStyle(
                        color = palette.primaryText,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    maxLines = 1
                )
            }
        }
        return
    }

    LockSurfaceContainer(palette = palette, isTiny = false) {
        if (!state.isSignedIn) {
            Row(
                modifier = GlanceModifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Image(
                    provider = ImageProvider(R.drawable.ic_widget_check),
                    contentDescription = null,
                    colorFilter = ColorFilter.tint(palette.accentTint),
                    modifier = GlanceModifier.size(16.dp)
                )
                Spacer(modifier = GlanceModifier.width(8.dp))
                Text(
                    text = "Sign in • Today",
                    style = TextStyle(
                        color = palette.primaryText,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    maxLines = 1
                )
            }
        } else {
            val rightText = if (state.todayTotalCount > 0) "$pct%" else "0%"
            Column(
                modifier = GlanceModifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Image(
                        provider = ImageProvider(R.drawable.ic_widget_check),
                        contentDescription = null,
                        colorFilter = ColorFilter.tint(palette.accentTint),
                        modifier = GlanceModifier.size(15.dp)
                    )
                    Spacer(modifier = GlanceModifier.width(6.dp))
                    Text(
                        text = if (state.todayTotalCount > 0) {
                            "Today ${state.todayDoneCount}/${state.todayTotalCount}"
                        } else {
                            "No tasks today"
                        },
                        style = TextStyle(
                            color = palette.primaryText,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        maxLines = 1,
                        modifier = GlanceModifier.defaultWeight()
                    )
                    Spacer(modifier = GlanceModifier.width(6.dp))
                    Text(
                        text = rightText,
                        style = TextStyle(
                            color = palette.secondaryText,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        maxLines = 1
                    )
                }
                Spacer(modifier = GlanceModifier.height(4.dp))
                if (config.isMonotone) {
                    WidgetOutlinedProgressBar(
                        progress = ratio,
                        accentColor = palette.accentTint,
                        outlineColor = palette.accentTint,
                        trackColor = palette.progressTrack,
                        innerHeight = 3.dp
                    )
                } else {
                    ExpressiveProgressBar(
                        progress = ratio,
                        fillColor = palette.accentTint,
                        trackColor = palette.progressTrack,
                        height = 4.dp
                    )
                }
            }
        }
    }
}

@Composable
internal fun TaskListLockWidgetContent(
    state: TaskPulseWidgetState,
    filter: TaskListWidgetFilter,
    config: WidgetSurfaceConfig
) {
    val nowMillis = System.currentTimeMillis()
    val items = when (filter) {
        TaskListWidgetFilter.INBOX -> state.inboxItems
        TaskListWidgetFilter.TODAY -> if (state.hideOverdueInToday) {
            state.todayAgendaItems.filterNot {
                com.example.shared.SharedWorkspaceFilter.isWorkItemOverdue(
                    status = it.status,
                    scheduledStartMillis = it.scheduledStartMillis,
                    deadlineMillis = it.deadlineMillis,
                    nowMillis = nowMillis
                )
            }
        } else {
            state.todayAgendaItems
        }
        TaskListWidgetFilter.SCHEDULE -> state.scheduleItems
    }.filterNot { it.isDone }

    val firstItem = items.firstOrNull()
    val palette = lockWidgetPalette(
        isMonotone = config.isMonotone,
        colorfulAccent = GlanceTheme.colors.primary
    )

    if (config.bucket == WidgetLayoutBucket.TINY_LOCK) {
        val badge = if (!state.isSignedIn) {
            "Sign in"
        } else if (items.isEmpty()) {
            "Clear"
        } else {
            "${items.size} open"
        }
        LockSurfaceContainer(palette = palette, isTiny = true) {
            Column(
                modifier = GlanceModifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Image(
                    provider = ImageProvider(R.drawable.ic_widget_check),
                    contentDescription = filter.title,
                    colorFilter = ColorFilter.tint(palette.accentTint),
                    modifier = GlanceModifier.size(18.dp)
                )
                Spacer(modifier = GlanceModifier.height(2.dp))
                Text(
                    text = badge,
                    style = TextStyle(
                        color = palette.primaryText,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    maxLines = 1
                )
            }
        }
        return
    }

    LockSurfaceContainer(palette = palette, isTiny = false) {
        Row(
            modifier = GlanceModifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Image(
                provider = ImageProvider(R.drawable.ic_widget_check),
                contentDescription = null,
                colorFilter = ColorFilter.tint(palette.accentTint),
                modifier = GlanceModifier.size(16.dp)
            )
            Spacer(modifier = GlanceModifier.width(8.dp))
            Column(modifier = GlanceModifier.defaultWeight()) {
                when {
                    !state.isSignedIn -> {
                        Text(
                            text = "Sign in • ${filter.title}",
                            style = TextStyle(
                                color = palette.primaryText,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            maxLines = 1
                        )
                    }
                    firstItem == null -> {
                        Text(
                            text = "${filter.title} clear",
                            style = TextStyle(
                                color = palette.primaryText,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            maxLines = 1
                        )
                        Text(
                            text = "Tap to capture a task",
                            style = TextStyle(
                                color = palette.secondaryText,
                                fontSize = 10.sp
                            ),
                            maxLines = 1
                        )
                    }
                    else -> {
                        Text(
                            text = firstItem.title,
                            style = TextStyle(
                                color = palette.primaryText,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            maxLines = 1
                        )
                        Text(
                            text = "${filter.title} • ${items.size} open",
                            style = TextStyle(
                                color = palette.secondaryText,
                                fontSize = 10.sp
                            ),
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

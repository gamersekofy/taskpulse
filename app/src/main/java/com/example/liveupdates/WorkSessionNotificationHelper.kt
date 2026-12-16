package com.example.liveupdates

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.drawable.Icon
import android.os.Build
import android.provider.Settings
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.ui.graphics.toArgb
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import com.example.MainActivity
import com.example.R
import com.example.data.PomodoroPhase
import com.example.data.PomodoroSlot
import com.example.data.PomodoroSlotState
import com.example.data.WorkItem
import com.example.ui.TimeFormatting
import com.example.ui.theme.ExpressiveDarkColorScheme
import com.example.ui.theme.ExpressiveLightColorScheme

object WorkSessionNotificationHelper {

    const val CHANNEL_ID = "work_session_live"
    const val ALERT_CHANNEL_ID = "pomodoro_alerts"
    const val NOTIFICATION_ID = 4107
    const val ENDING_SOON_ALERT_ID = 4108
    const val PHASE_TRANSITION_ALERT_ID = 4109

    const val ACTION_PAUSE_SESSION = "com.example.liveupdates.ACTION_PAUSE"
    const val ACTION_NEXT_PHASE = "com.example.liveupdates.ACTION_NEXT_PHASE"
    const val ACTION_COMPLETE_SESSION = "com.example.liveupdates.ACTION_COMPLETE"

    internal fun shouldSetShortCriticalText(
        remainingSeconds: Long,
        overtimeSeconds: Long,
        isPaused: Boolean
    ): Boolean = isPaused || overtimeSeconds > 0L

    internal fun formatChronometerTitle(rawTitle: String, usesChronometer: Boolean): String {
        if (!usesChronometer) return rawTitle
        val clean = rawTitle.trimEnd()
        return "$clean\u00A0\u2002"
    }

    internal fun displayedCountdownSeconds(targetEpochWhen: Long, nowMillis: Long): Long =
        ((targetEpochWhen - nowMillis).coerceAtLeast(0L)) / 1000L

    internal fun displayedOvertimeSeconds(targetEpochWhen: Long, nowMillis: Long): Long =
        ((nowMillis - targetEpochWhen).coerceAtLeast(0L)) / 1000L

    fun ensureChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return

        val liveExisting = manager.getNotificationChannel(CHANNEL_ID)
        if (liveExisting == null || liveExisting.importance < NotificationManager.IMPORTANCE_DEFAULT) {
            val liveChannel = NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.live_update_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = context.getString(R.string.live_update_channel_description)
                setSound(null, null)
                enableVibration(false)
                setShowBadge(false)
            }
            manager.createNotificationChannel(liveChannel)
        }

        val alertExisting = manager.getNotificationChannel(ALERT_CHANNEL_ID)
        if (alertExisting == null || alertExisting.importance < NotificationManager.IMPORTANCE_HIGH) {
            val alertChannel = NotificationChannel(
                ALERT_CHANNEL_ID,
                context.getString(R.string.pomodoro_alert_channel_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = context.getString(R.string.pomodoro_alert_channel_description)
                enableVibration(true)
            }
            manager.createNotificationChannel(alertChannel)
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun canPostPromotedLiveUpdates(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < 36) return false
        val manager = context.getSystemService(NotificationManager::class.java) ?: return false
        return manager.canPostPromotedNotifications()
    }

    fun createLiveUpdatesSettingsIntent(context: Context): Intent {
        return if (Build.VERSION.SDK_INT >= 36) {
            Intent(Settings.ACTION_APP_NOTIFICATION_PROMOTION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            }
        } else {
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            }
        }
    }

    fun buildSessionNotification(
        context: Context,
        item: WorkItem,
        projectName: String,
        nowMillis: Long
    ): Notification {
        ensureChannel(context)
        // Refresh the cached watch-presence answer so the duplicate-suppression decision below
        // reflects reality. The cache is read synchronously right after this call.
        WatchPresenceCache.refresh(context)

        val snap = item.computePomodoroSnapshot(nowMillis)
        val isBreak = snap.currentPhase == PomodoroPhase.BREAK
        val remainingSeconds = snap.phaseRemainingSeconds
        val overtimeSeconds = snap.overtimeSeconds
        val deadlineInfo = TimeFormatting.formatDeadlineCountdown(
            deadlineMillis = item.deadlineMillis,
            nowMillis = nowMillis,
            isDone = false,
            is24Hour = TimeFormatting.is24Hour(context)
        )
        val targetEpochWhen = if (remainingSeconds > 0L) {
            if (item.sessionStartedAtMillis > 0L) {
                (item.sessionStartedAtMillis + (snap.phaseDurationSeconds - item.phaseElapsedSeconds) * 1000L)
                    .coerceAtLeast(nowMillis)
            } else {
                nowMillis + remainingSeconds * 1000L
            }
        } else {
            nowMillis - overtimeSeconds * 1000L
        }
        val syncedRemainingSeconds = if (remainingSeconds > 0L) {
            displayedCountdownSeconds(targetEpochWhen, nowMillis)
        } else {
            0L
        }
        val syncedOvertimeSeconds = if (remainingSeconds <= 0L) {
            displayedOvertimeSeconds(targetEpochWhen, nowMillis)
        } else {
            0L
        }

        val timerSummary = when {
            syncedOvertimeSeconds > 0L -> "+${TimeFormatting.formatDurationClock(syncedOvertimeSeconds)} overtime"
            else -> "${TimeFormatting.formatDurationClock(syncedRemainingSeconds)} left"
        }

        val subHeader = buildString {
            append(timerSummary)
            if (projectName.isNotBlank()) {
                append(" • ")
                append(projectName)
            }
        }

        val statusBody = buildString {
            if (isBreak) {
                append("Break ${snap.currentPeriodIndex}")
            } else {
                append("Work ${snap.currentPeriodIndex} of ${snap.totalWorkPeriods}")
            }
            if (item.deadlineMillis > 0L) {
                append(" • ${deadlineInfo.label}")
            }
        }

        val contentIntent = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra("focus_item_id", item.id)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val pausePendingIntent = PendingIntent.getService(
            context,
            101,
            Intent(context, WorkSessionForegroundService::class.java).apply {
                action = ACTION_PAUSE_SESSION
                putExtra(WorkSessionForegroundService.EXTRA_ITEM_ID, item.id)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val nextPendingIntent = PendingIntent.getService(
            context,
            103,
            Intent(context, WorkSessionForegroundService::class.java).apply {
                action = ACTION_NEXT_PHASE
                putExtra(WorkSessionForegroundService.EXTRA_ITEM_ID, item.id)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val completePendingIntent = PendingIntent.getService(
            context,
            102,
            Intent(context, WorkSessionForegroundService::class.java).apply {
                action = ACTION_COMPLETE_SESSION
                putExtra(WorkSessionForegroundService.EXTRA_ITEM_ID, item.id)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val overallThousand = (snap.overallFraction * 1000f).toInt().coerceIn(0, 1000)
        val smallIconRes = if (isBreak) R.drawable.ic_notification_break else R.drawable.ic_notification_pulse
        val useShortCriticalText = shouldSetShortCriticalText(
            remainingSeconds = syncedRemainingSeconds,
            overtimeSeconds = syncedOvertimeSeconds,
            isPaused = false
        )

        if (Build.VERSION.SDK_INT >= 36) {
            val palette = resolveSegmentPalette(context)
            val segments = buildPomodoroSegments(snap.slots, palette)
            val restPoints = buildRestBoundaryPoints(snap.slots, palette)

            val progressStyle = Notification.ProgressStyle()
                .setStyledByProgress(false)
                .setProgress(overallThousand)
                .setProgressTrackerIcon(Icon.createWithResource(context, R.drawable.ic_tracker_pulse))
                .setProgressSegments(segments)
                .apply {
                    if (restPoints.isNotEmpty()) {
                        setProgressPoints(restPoints)
                    }
                }

            val pauseAction = Notification.Action.Builder(
                Icon.createWithResource(context, R.drawable.ic_notification_pulse),
                context.getString(R.string.notif_action_pause),
                pausePendingIntent
            ).build()

            val nextLabel = if (isBreak) {
                "Skip Break"
            } else if (snap.nextSlot != null) {
                context.getString(R.string.notif_action_next)
            } else {
                context.getString(R.string.notif_action_done)
            }
            val nextTargetIntent = if (snap.nextSlot != null) nextPendingIntent else completePendingIntent
            val secondaryAction = Notification.Action.Builder(
                Icon.createWithResource(context, R.drawable.ic_tracker_pulse),
                nextLabel,
                nextTargetIntent
            ).build()

            val builder = Notification.Builder(context, CHANNEL_ID)
                .setSmallIcon(smallIconRes)
                .setContentTitle(formatChronometerTitle(item.title, usesChronometer = true))
                .setSubText(subHeader)
                .setContentText(statusBody)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setShowWhen(true)
                .setUsesChronometer(true)
                .setChronometerCountDown(remainingSeconds > 0L)
                .setWhen(targetEpochWhen)
                .setContentIntent(contentIntent)
                // The Wear companion posts its own richer, Wear-native Live Update for the same
                // session. Mirroring this phone notification onto the watch too is what produced
                // a duplicate. Suppress bridging only when the watch app is actually present —
                // otherwise the user would lose the watch notification entirely.
                .setLocalOnly(WatchPresenceCache.isWatchAppReachable())
                .setRequestPromotedOngoing(true)
                .setStyle(progressStyle)
                .addAction(pauseAction)
                .addAction(secondaryAction)

            if (useShortCriticalText) {
                val shortChip = TimeFormatting.formatLiveChipText(
                    remainingSeconds = syncedRemainingSeconds,
                    overtimeSeconds = syncedOvertimeSeconds,
                    isPaused = false,
                    isBreak = isBreak
                )
                builder.setShortCriticalText(shortChip)
            }

            return builder.build()
        }

        val compatBuilder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(smallIconRes)
            .setContentTitle(item.title)
            .setSubText(subHeader)
            .setContentText(statusBody)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setShowWhen(true)
            .setUsesChronometer(true)
            .setChronometerCountDown(remainingSeconds > 0L)
            .setWhen(targetEpochWhen)
            .setContentIntent(contentIntent)
            .setProgress(1000, overallThousand, false)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            // See the API 36 branch above: the watch posts its own native notification.
            .setLocalOnly(WatchPresenceCache.isWatchAppReachable())
            .addAction(0, context.getString(R.string.notif_action_pause), pausePendingIntent)
            .addAction(0, context.getString(R.string.notif_action_done), completePendingIntent)

        return compatBuilder.build()
    }

    internal data class SegmentPalette(
        val workActiveColor: Int,
        val workCompletedColor: Int,
        val workUpcomingColor: Int,
        val breakActiveColor: Int,
        val breakCompletedColor: Int,
        val breakUpcomingColor: Int
    )

    internal fun resolveSegmentPalette(context: Context): SegmentPalette {
        val isDark = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
        val scheme: ColorScheme = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        } else {
            if (isDark) ExpressiveDarkColorScheme else ExpressiveLightColorScheme
        }
        return segmentPaletteFromColorScheme(scheme)
    }

    internal fun segmentPaletteFromColorScheme(scheme: ColorScheme): SegmentPalette {
        val primary = scheme.primary.toArgb()
        val tertiary = scheme.tertiary.toArgb()
        val tertiaryContainer = scheme.tertiaryContainer.toArgb()
        val track = scheme.surfaceContainerHighest.toArgb()
        return SegmentPalette(
            workActiveColor = primary,
            workCompletedColor = ColorUtils.blendARGB(track, primary, 0.55f),
            workUpcomingColor = track,
            breakActiveColor = tertiary,
            breakCompletedColor = ColorUtils.blendARGB(track, tertiary, 0.50f),
            breakUpcomingColor = tertiaryContainer
        )
    }

    internal fun segmentColorForSlot(slot: PomodoroSlot, palette: SegmentPalette): Int {
        return when {
            slot.isBreak && slot.state == PomodoroSlotState.COMPLETED -> palette.breakCompletedColor
            slot.isBreak && slot.state == PomodoroSlotState.ACTIVE -> palette.breakActiveColor
            slot.isBreak -> palette.breakUpcomingColor
            slot.state == PomodoroSlotState.COMPLETED -> palette.workCompletedColor
            slot.state == PomodoroSlotState.ACTIVE -> palette.workActiveColor
            else -> palette.workUpcomingColor
        }
    }

    /**
     * Maps each Pomodoro work period & break slot to proportional Segment boxes on Android 16 ProgressStyle
     * using dynamic Material You tones for active/completed/break blocks and muted surface tracks for upcoming blocks.
     */
    private fun buildPomodoroSegments(
        slots: List<PomodoroSlot>,
        palette: SegmentPalette
    ): List<Notification.ProgressStyle.Segment> {
        if (slots.isEmpty()) {
            return listOf(
                Notification.ProgressStyle.Segment(1000).setColor(palette.workActiveColor)
            )
        }
        val totalMinutes = slots.sumOf { it.durationMinutes }.coerceAtLeast(1L)
        val rawLengths = slots.map { slot ->
            ((slot.durationMinutes.toFloat() / totalMinutes.toFloat()) * 1000f).toInt().coerceAtLeast(12)
        }.toMutableList()
        val sum = rawLengths.sum()
        if (sum != 1000 && rawLengths.isNotEmpty()) {
            val diff = 1000 - sum
            rawLengths[rawLengths.lastIndex] = (rawLengths.last() + diff).coerceAtLeast(10)
        }

        return slots.mapIndexed { index, slot ->
            val segmentColor = segmentColorForSlot(slot, palette)
            Notification.ProgressStyle.Segment(rawLengths[index]).setColor(segmentColor)
        }
    }

    /**
     * Places clear Point markers at the start of every Break (rest box) along the Pomodoro bar.
     */
    private fun buildRestBoundaryPoints(
        slots: List<PomodoroSlot>,
        palette: SegmentPalette
    ): List<Notification.ProgressStyle.Point> {
        if (slots.size <= 1) return emptyList()
        val totalMinutes = slots.sumOf { it.durationMinutes }.coerceAtLeast(1L)
        val points = mutableListOf<Notification.ProgressStyle.Point>()
        var accumulatedMinutes = 0L
        slots.forEach { slot ->
            if (slot.isBreak) {
                val pos = ((accumulatedMinutes.toFloat() / totalMinutes.toFloat()) * 1000f)
                    .toInt()
                    .coerceIn(1, 999)
                points += Notification.ProgressStyle.Point(pos).setColor(palette.breakActiveColor)
            }
            accumulatedMinutes += slot.durationMinutes
        }
        return points
    }

    fun sendEndingSoonAlert(
        context: Context,
        itemId: String,
        title: String,
        isBreak: Boolean,
        remainingSeconds: Long
    ) {
        if (!hasNotificationPermission(context)) return
        ensureChannel(context)
        val manager = context.getSystemService(NotificationManager::class.java) ?: return

        val contentIntent = PendingIntent.getActivity(
            context,
            10,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra("focus_item_id", itemId)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val alertTitle = if (isBreak) "Break ending soon" else "Work period almost done"
        val timeText = TimeFormatting.formatDurationClock(remainingSeconds)
        val body = "\"$title\" has $timeText left in this ${if (isBreak) "break" else "work period"}."

        val notif = NotificationCompat.Builder(context, ALERT_CHANNEL_ID)
            .setSmallIcon(if (isBreak) R.drawable.ic_notification_break else R.drawable.ic_notification_pulse)
            .setContentTitle(alertTitle)
            .setContentText(body)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setContentIntent(contentIntent)
            // The watch emits its own phase alerts; don't mirror this one onto it too.
            .setLocalOnly(WatchPresenceCache.isWatchAppReachable())
            .build()

        manager.notify(ENDING_SOON_ALERT_ID, notif)
    }

    fun sendPhaseTransitionAlert(
        context: Context,
        itemId: String,
        title: String,
        nextSlot: PomodoroSlot?
    ) {
        if (!hasNotificationPermission(context)) return
        ensureChannel(context)
        val manager = context.getSystemService(NotificationManager::class.java) ?: return

        val contentIntent = PendingIntent.getActivity(
            context,
            11,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra("focus_item_id", itemId)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val (alertTitle, body) = when {
            nextSlot == null -> "Done" to "Finished \"$title\"."
            nextSlot.isBreak -> "Break (${nextSlot.durationMinutes}m)" to "Take a break after \"$title\"."
            else -> "Back to focus" to "Work ${nextSlot.index} (${nextSlot.durationMinutes}m) — \"$title\"."
        }

        val notif = NotificationCompat.Builder(context, ALERT_CHANNEL_ID)
            .setSmallIcon(if (nextSlot?.isBreak == true) R.drawable.ic_notification_break else R.drawable.ic_notification_pulse)
            .setContentTitle(alertTitle)
            .setContentText(body)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setContentIntent(contentIntent)
            // The watch emits its own phase alerts; don't mirror this one onto it too.
            .setLocalOnly(WatchPresenceCache.isWatchAppReachable())
            .build()

        manager.notify(PHASE_TRANSITION_ALERT_ID, notif)
    }
}

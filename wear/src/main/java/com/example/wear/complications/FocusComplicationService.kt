package com.example.wear.complications

import android.app.PendingIntent
import android.graphics.drawable.Icon
import androidx.wear.watchface.complications.data.ComplicationData
import androidx.wear.watchface.complications.data.ComplicationText
import androidx.wear.watchface.complications.data.ComplicationType
import androidx.wear.watchface.complications.data.CountDownTimeReference
import androidx.wear.watchface.complications.data.LongTextComplicationData
import androidx.wear.watchface.complications.data.MonochromaticImage
import androidx.wear.watchface.complications.data.MonochromaticImageComplicationData
import androidx.wear.watchface.complications.data.PlainComplicationText
import androidx.wear.watchface.complications.data.RangedValueComplicationData
import androidx.wear.watchface.complications.data.ShortTextComplicationData
import androidx.wear.watchface.complications.data.TimeDifferenceComplicationText
import androidx.wear.watchface.complications.data.TimeDifferenceStyle
import androidx.wear.watchface.complications.datasource.ComplicationRequest
import androidx.wear.watchface.complications.datasource.SuspendingComplicationDataSourceService
import com.example.wear.R
import com.example.wear.data.WatchSyncCoordinator
import com.example.wear.data.WatchWorkStatus
import com.example.wear.data.snapshot
import com.example.wear.data.statusEnum
import com.example.wear.surfaces.WatchSurfaceDataSelector
import com.example.wear.surfaces.WatchSurfaceUpdater
import java.time.Instant

class FocusComplicationService : SuspendingComplicationDataSourceService() {

    override suspend fun onComplicationRequest(request: ComplicationRequest): ComplicationData? {
        val data = WatchSyncCoordinator.getInstance(applicationContext).getFreshDashboardForSurface()
        val now = System.currentTimeMillis()
        val target = WatchSurfaceDataSelector.selectFocusTarget(data)
        val icon = MonochromaticImage.Builder(
            Icon.createWithResource(applicationContext, R.drawable.ic_complication_focus)
        ).build()

        val tapAction = WatchSurfaceUpdater.launchAppPendingIntent(
            context = applicationContext,
            requestCode = 8100,
            openItemId = target?.id,
            openTab = 0
        )

        if (target == null) {
            return buildComplication(
                type = request.complicationType,
                shortText = PlainComplicationText.Builder("Ready").build(),
                shortTitle = PlainComplicationText.Builder("Focus").build(),
                longText = PlainComplicationText.Builder("Tap to start a Pomodoro session").build(),
                longTitle = PlainComplicationText.Builder("TaskPulse").build(),
                progress = 0f,
                icon = icon,
                tapAction = tapAction
            )
        }

        val snap = target.snapshot(now)
        val isRunning = target.statusEnum() == WatchWorkStatus.IN_PROGRESS
        val isPaused = target.statusEnum() == WatchWorkStatus.PAUSED
        val isBreak = snap.currentPhase == "BREAK"
        val phaseWord = if (isBreak) "Break" else "Work"

        val mainText: ComplicationText = when {
            isRunning && snap.overtimeSeconds <= 0L && snap.phaseRemainingSeconds > 0L -> {
                val targetEnd = Instant.ofEpochMilli(now + snap.phaseRemainingSeconds * 1_000L)
                TimeDifferenceComplicationText.Builder(
                    TimeDifferenceStyle.SHORT_SINGLE_UNIT,
                    CountDownTimeReference(targetEnd)
                ).build()
            }
            isRunning -> PlainComplicationText.Builder("Over").build()
            isPaused -> PlainComplicationText.Builder("Paused").build()
            else -> PlainComplicationText.Builder("${target.effectiveWorkMinutes}m").build()
        }

        val titleText = PlainComplicationText.Builder(
            when {
                isRunning -> phaseWord
                isPaused -> "Paused"
                else -> "Next"
            }
        ).build()

        val longBodyText = if (isRunning && snap.overtimeSeconds <= 0L && snap.phaseRemainingSeconds > 0L) {
            PlainComplicationText.Builder("$phaseWord ${snap.currentPeriodIndex}/${snap.totalWorkPeriods} • ${target.title}").build()
        } else {
            PlainComplicationText.Builder(target.title).build()
        }

        return buildComplication(
            type = request.complicationType,
            shortText = mainText,
            shortTitle = titleText,
            longText = longBodyText,
            longTitle = PlainComplicationText.Builder(data.projectNameFor(target.projectId)).build(),
            progress = snap.overallFraction.coerceIn(0f, 1f),
            icon = icon,
            tapAction = tapAction
        )
    }

    override fun getPreviewData(type: ComplicationType): ComplicationData? {
        val icon = MonochromaticImage.Builder(
            Icon.createWithResource(applicationContext, R.drawable.ic_complication_focus)
        ).build()
        return buildComplication(
            type = type,
            shortText = PlainComplicationText.Builder("24m").build(),
            shortTitle = PlainComplicationText.Builder("Work").build(),
            longText = PlainComplicationText.Builder("24m left • Deep Focus").build(),
            longTitle = PlainComplicationText.Builder("TaskPulse").build(),
            progress = 0.45f,
            icon = icon,
            tapAction = null
        )
    }

    private fun buildComplication(
        type: ComplicationType,
        shortText: ComplicationText,
        shortTitle: ComplicationText,
        longText: ComplicationText,
        longTitle: ComplicationText,
        progress: Float,
        icon: MonochromaticImage,
        tapAction: PendingIntent?
    ): ComplicationData? {
        val desc = PlainComplicationText.Builder("TaskPulse Focus Timer").build()
        return when (type) {
            ComplicationType.SHORT_TEXT -> ShortTextComplicationData.Builder(shortText, desc)
                .setTitle(shortTitle)
                .setMonochromaticImage(icon)
                .setTapAction(tapAction)
                .build()
            ComplicationType.LONG_TEXT -> LongTextComplicationData.Builder(longText, desc)
                .setTitle(longTitle)
                .setMonochromaticImage(icon)
                .setTapAction(tapAction)
                .build()
            ComplicationType.RANGED_VALUE -> RangedValueComplicationData.Builder(
                value = progress * 100f,
                min = 0f,
                max = 100f,
                contentDescription = desc
            )
                .setText(shortText)
                .setTitle(shortTitle)
                .setMonochromaticImage(icon)
                .setTapAction(tapAction)
                .build()
            ComplicationType.MONOCHROMATIC_IMAGE -> MonochromaticImageComplicationData.Builder(icon, desc)
                .setTapAction(tapAction)
                .build()
            else -> null
        }
    }
}

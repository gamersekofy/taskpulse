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
import androidx.wear.watchface.complications.data.ShortTextComplicationData
import androidx.wear.watchface.complications.data.TimeDifferenceComplicationText
import androidx.wear.watchface.complications.data.TimeDifferenceStyle
import androidx.wear.watchface.complications.datasource.ComplicationRequest
import androidx.wear.watchface.complications.datasource.SuspendingComplicationDataSourceService
import com.example.shared.SharedTimeFormatting
import com.example.wear.R
import com.example.wear.data.WatchSyncCoordinator
import com.example.wear.surfaces.WatchSurfaceDataSelector
import com.example.wear.surfaces.WatchSurfaceUpdater
import java.time.Instant

class NextDeadlineComplicationService : SuspendingComplicationDataSourceService() {

    override suspend fun onComplicationRequest(request: ComplicationRequest): ComplicationData? {
        val data = WatchSyncCoordinator.getInstance(applicationContext).getFreshDashboardForSurface()
        val now = System.currentTimeMillis()
        val nextItem = WatchSurfaceDataSelector.selectDeadlineRadar(data, maxItems = 1).firstOrNull()
        val icon = MonochromaticImage.Builder(
            Icon.createWithResource(applicationContext, R.drawable.ic_complication_deadline)
        ).build()

        val tapAction = WatchSurfaceUpdater.launchAppPendingIntent(
            context = applicationContext,
            requestCode = 8300,
            openItemId = nextItem?.id,
            openTab = 0
        )

        if (nextItem == null) {
            return buildComplication(
                type = request.complicationType,
                shortText = PlainComplicationText.Builder("Clear").build(),
                shortTitle = PlainComplicationText.Builder("Due").build(),
                longText = PlainComplicationText.Builder("No upcoming deadlines").build(),
                longTitle = PlainComplicationText.Builder("Deadline Radar").build(),
                icon = icon,
                tapAction = tapAction
            )
        }

        val info = SharedTimeFormatting.formatDeadlineCountdown(nextItem.deadlineMillis, now, false)
        val remainingMillis = nextItem.deadlineMillis - now
        val shortMain: ComplicationText = if (remainingMillis in 1L..86_400_000L) {
            TimeDifferenceComplicationText.Builder(
                TimeDifferenceStyle.SHORT_SINGLE_UNIT,
                CountDownTimeReference(Instant.ofEpochMilli(nextItem.deadlineMillis))
            ).build()
        } else {
            PlainComplicationText.Builder(info.label.removePrefix("Due ").removePrefix("Overdue ")).build()
        }

        return buildComplication(
            type = request.complicationType,
            shortText = shortMain,
            shortTitle = PlainComplicationText.Builder(nextItem.title.take(12)).build(),
            longText = PlainComplicationText.Builder("${nextItem.title} • ${info.label}").build(),
            longTitle = PlainComplicationText.Builder(data.projectNameFor(nextItem.projectId)).build(),
            icon = icon,
            tapAction = tapAction
        )
    }

    override fun getPreviewData(type: ComplicationType): ComplicationData? {
        val icon = MonochromaticImage.Builder(
            Icon.createWithResource(applicationContext, R.drawable.ic_complication_deadline)
        ).build()
        return buildComplication(
            type = type,
            shortText = PlainComplicationText.Builder("3h").build(),
            shortTitle = PlainComplicationText.Builder("Lab 4").build(),
            longText = PlainComplicationText.Builder("Lab 4 • Due in 3h").build(),
            longTitle = PlainComplicationText.Builder("Coursework").build(),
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
        icon: MonochromaticImage,
        tapAction: PendingIntent?
    ): ComplicationData? {
        val desc = PlainComplicationText.Builder("Nearest TaskPulse deadline").build()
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
            ComplicationType.MONOCHROMATIC_IMAGE -> MonochromaticImageComplicationData.Builder(icon, desc)
                .setTapAction(tapAction)
                .build()
            else -> null
        }
    }
}

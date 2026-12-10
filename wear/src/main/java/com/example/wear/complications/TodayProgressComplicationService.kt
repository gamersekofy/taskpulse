package com.example.wear.complications

import android.app.PendingIntent
import android.graphics.drawable.Icon
import androidx.wear.watchface.complications.data.ComplicationData
import androidx.wear.watchface.complications.data.ComplicationText
import androidx.wear.watchface.complications.data.ComplicationType
import androidx.wear.watchface.complications.data.LongTextComplicationData
import androidx.wear.watchface.complications.data.MonochromaticImage
import androidx.wear.watchface.complications.data.MonochromaticImageComplicationData
import androidx.wear.watchface.complications.data.PlainComplicationText
import androidx.wear.watchface.complications.data.RangedValueComplicationData
import androidx.wear.watchface.complications.data.ShortTextComplicationData
import androidx.wear.watchface.complications.datasource.ComplicationRequest
import androidx.wear.watchface.complications.datasource.SuspendingComplicationDataSourceService
import com.example.wear.R
import com.example.wear.data.WatchSyncCoordinator
import com.example.wear.surfaces.WatchSurfaceDataSelector
import com.example.wear.surfaces.WatchSurfaceUpdater

class TodayProgressComplicationService : SuspendingComplicationDataSourceService() {

    override suspend fun onComplicationRequest(request: ComplicationRequest): ComplicationData? {
        val data = WatchSyncCoordinator.getInstance(applicationContext).getFreshDashboardForSurface()
        val now = System.currentTimeMillis()
        val summary = WatchSurfaceDataSelector.selectTodayAgenda(data, now)
        val icon = MonochromaticImage.Builder(
            Icon.createWithResource(applicationContext, R.drawable.ic_complication_today)
        ).build()

        val tapAction = WatchSurfaceUpdater.launchAppPendingIntent(
            context = applicationContext,
            requestCode = 8200,
            openTab = 1
        )

        val shortLabel = if (summary.totalTodayCount > 0) {
            "${summary.completedTodayCount}/${summary.totalTodayCount}"
        } else {
            "0/0"
        }
        val nextTitle = summary.openTodayItems.firstOrNull()?.title
        val longLabel = when {
            summary.totalTodayCount == 0 -> "No tasks due today"
            nextTitle != null -> "$shortLabel done • Next: $nextTitle"
            else -> "All $shortLabel today done!"
        }

        return buildComplication(
            type = request.complicationType,
            shortText = PlainComplicationText.Builder(shortLabel).build(),
            shortTitle = PlainComplicationText.Builder("Today").build(),
            longText = PlainComplicationText.Builder(longLabel).build(),
            longTitle = PlainComplicationText.Builder("Today's Plan").build(),
            done = summary.completedTodayCount.toFloat(),
            total = summary.totalTodayCount.coerceAtLeast(1).toFloat(),
            icon = icon,
            tapAction = tapAction
        )
    }

    override fun getPreviewData(type: ComplicationType): ComplicationData? {
        val icon = MonochromaticImage.Builder(
            Icon.createWithResource(applicationContext, R.drawable.ic_complication_today)
        ).build()
        return buildComplication(
            type = type,
            shortText = PlainComplicationText.Builder("3/5").build(),
            shortTitle = PlainComplicationText.Builder("Today").build(),
            longText = PlainComplicationText.Builder("3/5 done • Next: Lab report").build(),
            longTitle = PlainComplicationText.Builder("Today's Plan").build(),
            done = 3f,
            total = 5f,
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
        done: Float,
        total: Float,
        icon: MonochromaticImage,
        tapAction: PendingIntent?
    ): ComplicationData? {
        val desc = PlainComplicationText.Builder("Today's task completion progress").build()
        return when (type) {
            ComplicationType.RANGED_VALUE -> RangedValueComplicationData.Builder(
                value = done.coerceIn(0f, total),
                min = 0f,
                max = total.coerceAtLeast(1f),
                contentDescription = desc
            )
                .setText(shortText)
                .setTitle(shortTitle)
                .setMonochromaticImage(icon)
                .setTapAction(tapAction)
                .build()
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

package com.example.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.PreviewSizeMode
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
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
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.example.MainActivity
import com.example.R

class QuickCaptureWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = QuickCaptureGlanceWidget()
}

class QuickCaptureGlanceWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Responsive(RESPONSIVE_BUCKETS)
    override val previewSizeMode: PreviewSizeMode = SizeMode.Responsive(RESPONSIVE_BUCKETS)

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        provideContent {
            GlanceTheme(colors = TaskPulseWidgetColors.activeThemeColors()) {
                QuickCaptureWidgetRoot()
            }
        }
    }

    override suspend fun providePreview(context: Context, widgetCategory: Int) {
        provideContent {
            GlanceTheme(colors = TaskPulseWidgetColors.activeThemeColors()) {
                QuickCaptureWidgetRoot()
            }
        }
    }

    companion object {
        private val STRIP_SIZE = DpSize(250.dp, 56.dp)
        private val CARD_SIZE = DpSize(250.dp, 110.dp)
        private val RESPONSIVE_BUCKETS = setOf(STRIP_SIZE, CARD_SIZE)
    }
}

@Composable
private fun QuickCaptureWidgetRoot() {
    val palette = rememberExpressiveWidgetPalette()
    val context = LocalContext.current
    val size = LocalSize.current
    val isTall = size.height >= 96.dp

    val quickCaptureIntent = Intent(context, MainActivity::class.java).apply {
        action = MainActivity.ACTION_QUICK_CAPTURE
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
    }
    val newWorkItemIntent = Intent(context, MainActivity::class.java).apply {
        action = MainActivity.ACTION_NEW_WORK_ITEM
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
    }

    Box(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(palette.canvas)
            .cornerRadius(R.dimen.widget_corner_radius)
            .padding(horizontal = 12.dp, vertical = if (isTall) 12.dp else 7.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isTall) {
                ExpressiveWidgetHeader(
                    title = "Quick add",
                    iconRes = R.drawable.ic_widget_sparkle,
                    palette = palette,
                    showRefresh = false
                )
                Spacer(modifier = GlanceModifier.height(10.dp))
            }

            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = GlanceModifier
                        .defaultWeight()
                        .height(42.dp)
                        .background(palette.pillRowSurface)
                        .cornerRadius(100.dp)
                        .clickable(actionStartActivity(quickCaptureIntent))
                        .padding(start = 8.dp, end = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = GlanceModifier
                            .size(28.dp)
                            .background(palette.primaryContainer)
                            .cornerRadius(100.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            provider = ImageProvider(R.drawable.ic_widget_sparkle),
                            contentDescription = null,
                            colorFilter = ColorFilter.tint(palette.onPrimaryContainer),
                            modifier = GlanceModifier.size(16.dp)
                        )
                    }
                    Spacer(modifier = GlanceModifier.width(8.dp))
                    Text(
                        text = "Add a task…",
                        style = TextStyle(
                            color = palette.onSurfaceVariant,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        maxLines = 1
                    )
                }

                Spacer(modifier = GlanceModifier.width(8.dp))
                WidgetPrimaryPillButton(
                    label = "New",
                    iconRes = R.drawable.ic_widget_add,
                    onClick = actionStartActivity(newWorkItemIntent),
                    backgroundColor = palette.primary,
                    contentColor = palette.onPrimary,
                    height = 42.dp
                )
            }

            if (isTall) {
                Spacer(modifier = GlanceModifier.height(8.dp))
                Text(
                    text = "Tap to capture quickly, or New for details",
                    style = TextStyle(
                        color = palette.onSurfaceVariant,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    maxLines = 1,
                    modifier = GlanceModifier.padding(horizontal = 4.dp)
                )
            }
        }
    }
}

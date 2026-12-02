package com.example.widget

import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.os.Build
import android.os.SystemClock
import android.util.Log
import androidx.collection.intSetOf
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.glance.appwidget.GlanceAppWidgetManager
import java.util.Locale

private val Context.widgetPreviewPrefs: DataStore<Preferences> by preferencesDataStore(
    name = "taskpulse_widget_previews"
)

object WidgetPreviewCoordinator {
    private const val TAG = "WidgetPreviewCoord"
    private const val PREVIEW_SCHEMA_VERSION = 3
    private const val PUBLISH_COOLDOWN_MS = 45L * 60L * 1000L

    private val KEY_SCHEMA_VERSION = intPreferencesKey("preview_schema_version")
    private val KEY_LOCALE_TAG = stringPreferencesKey("preview_locale_tag")
    private val KEY_PUBLISHED_AT = longPreferencesKey("preview_published_at")

    suspend fun publishAllPreviewsIfNeeded(context: Context, force: Boolean = false) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) {
            return
        }
        val appContext = context.applicationContext
        val currentLocale = Locale.getDefault().toLanguageTag()
        val now = SystemClock.elapsedRealtime()

        var shouldPublish = force
        if (!shouldPublish) {
            try {
                appContext.widgetPreviewPrefs.edit { prefs ->
                    val savedVersion = prefs[KEY_SCHEMA_VERSION] ?: 0
                    val savedLocale = prefs[KEY_LOCALE_TAG].orEmpty()
                    val lastAt = prefs[KEY_PUBLISHED_AT] ?: 0L
                    val elapsed = if (lastAt > 0L) (now - lastAt).coerceAtLeast(0L) else Long.MAX_VALUE
                    if (savedVersion != PREVIEW_SCHEMA_VERSION ||
                        savedLocale != currentLocale ||
                        elapsed >= PUBLISH_COOLDOWN_MS
                    ) {
                        shouldPublish = true
                    }
                }
            } catch (_: Exception) {
                shouldPublish = true
            }
        }

        if (!shouldPublish) return

        val manager = GlanceAppWidgetManager(appContext)
        val homeCategories = intSetOf(AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN)
        val dualCategories = intSetOf(
            AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN,
            AppWidgetProviderInfo.WIDGET_CATEGORY_KEYGUARD
        )
        val receivers = listOf(
            TaskPulseWidgetReceiver::class to dualCategories,
            TodayAgendaWidgetReceiver::class to dualCategories,
            QuickCaptureWidgetReceiver::class to homeCategories,
            DeadlineRadarWidgetReceiver::class to dualCategories
        )

        var anyPublished = false
        receivers.forEach { (receiverClass, categories) ->
            try {
                manager.setWidgetPreviews(receiverClass, categories)
                anyPublished = true
            } catch (e: Exception) {
                Log.w(TAG, "Preview registration deferred for ${receiverClass.simpleName}: ${e.message}")
            }
        }

        if (anyPublished) {
            runCatching {
                appContext.widgetPreviewPrefs.edit { prefs ->
                    prefs[KEY_SCHEMA_VERSION] = PREVIEW_SCHEMA_VERSION
                    prefs[KEY_LOCALE_TAG] = currentLocale
                    prefs[KEY_PUBLISHED_AT] = SystemClock.elapsedRealtime()
                }
            }
        }
    }
}

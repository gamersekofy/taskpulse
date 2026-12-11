package com.example.wear.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class WatchFontSizePreset(val label: String, val scale: Float) {
    SMALL("Small", 0.88f),
    MEDIUM("Medium", 1.0f),
    LARGE("Large", 1.14f);

    companion object {
        fun safeValueOf(raw: String?): WatchFontSizePreset =
            entries.firstOrNull { it.name == raw } ?: MEDIUM
    }
}

enum class WatchThemeColorPreset(val label: String, val swatchHex: Long) {
    DYNAMIC("Dynamic", 0xFFD0BCFF),
    CORAL("Coral", 0xFFFF896F),
    INDIGO("Indigo", 0xFFBEC2FF),
    EMERALD("Emerald", 0xFF6EE7B7),
    TEAL("Ocean", 0xFF38BDF8),
    AMBER("Amber", 0xFFFBBF24);

    companion object {
        fun safeValueOf(raw: String?): WatchThemeColorPreset =
            entries.firstOrNull { it.name == raw } ?: DYNAMIC
    }
}

data class WatchUserPreferences(
    val fontSizePreset: WatchFontSizePreset = WatchFontSizePreset.MEDIUM,
    val themeColorPreset: WatchThemeColorPreset = WatchThemeColorPreset.DYNAMIC
)

class WatchPreferencesStore(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _preferences = MutableStateFlow(readPreferences())
    val preferences: StateFlow<WatchUserPreferences> = _preferences.asStateFlow()

    private fun readPreferences(): WatchUserPreferences {
        val rawFont = prefs.getString(KEY_FONT_SIZE_PRESET, WatchFontSizePreset.MEDIUM.name)
        val rawThemeColor = prefs.getString(KEY_THEME_COLOR_PRESET, WatchThemeColorPreset.DYNAMIC.name)
        return WatchUserPreferences(
            fontSizePreset = WatchFontSizePreset.safeValueOf(rawFont),
            themeColorPreset = WatchThemeColorPreset.safeValueOf(rawThemeColor)
        )
    }

    fun setFontSizePreset(preset: WatchFontSizePreset) {
        prefs.edit().putString(KEY_FONT_SIZE_PRESET, preset.name).apply()
        _preferences.value = _preferences.value.copy(fontSizePreset = preset)
    }

    fun setThemeColorPreset(preset: WatchThemeColorPreset) {
        prefs.edit().putString(KEY_THEME_COLOR_PRESET, preset.name).apply()
        _preferences.value = _preferences.value.copy(themeColorPreset = preset)
    }

    companion object {
        private const val PREFS_NAME = "taskpulse_watch_prefs"
        private const val KEY_FONT_SIZE_PRESET = "watch_font_size_preset"
        private const val KEY_THEME_COLOR_PRESET = "watch_theme_color_preset"

        @Volatile
        private var instance: WatchPreferencesStore? = null

        fun getInstance(context: Context): WatchPreferencesStore {
            return instance ?: synchronized(this) {
                instance ?: WatchPreferencesStore(context.applicationContext).also { instance = it }
            }
        }
    }
}

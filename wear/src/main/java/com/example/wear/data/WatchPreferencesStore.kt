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

enum class WatchSpotlightBeamStyle(val label: String, val subtitle: String) {
    BLINDING("Blinding", "Bright & crisp"),
    SOFT("Soft", "Calm & pastel");

    companion object {
        fun safeValueOf(raw: String?): WatchSpotlightBeamStyle =
            entries.firstOrNull { it.name == raw } ?: BLINDING
    }
}

data class WatchUserPreferences(
    val fontSizePreset: WatchFontSizePreset = WatchFontSizePreset.MEDIUM,
    val themeColorPreset: WatchThemeColorPreset = WatchThemeColorPreset.DYNAMIC,
    val keepOverdueOnOriginalDate: Boolean = false,
    val hideOverdueInFocusSwitcher: Boolean = false,
    val hideOverdueInToday: Boolean = false,
    val overdueSettingsUpdatedAtMillis: Long = 0L,
    val edgeBlurEnabled: Boolean = false,
    val mediaPlayerDetailView: Boolean = false,
    val auroraBackdropEnabled: Boolean = false,
    val auroraColorCycleEnabled: Boolean = false,
    val confettiAndSparksEnabled: Boolean = true,
    val glowProgressRingsEnabled: Boolean = true,
    val shimmerLoadingEnabled: Boolean = true,
    val cardTilt3dEnabled: Boolean = false,
    val spotlightBeamStyle: WatchSpotlightBeamStyle = WatchSpotlightBeamStyle.BLINDING,
    val liquidGlassEdgesEnabled: Boolean = false,
    val iridescentFoilEnabled: Boolean = false,
    val taskDeletionEffect: com.example.shared.SharedTaskDeletionEffect = com.example.shared.SharedTaskDeletionEffect.SPARKS,
    val breathingFocusOrbEnabled: Boolean = false
)

class WatchPreferencesStore(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _preferences = MutableStateFlow(readPreferences())
    val preferences: StateFlow<WatchUserPreferences> = _preferences.asStateFlow()

    private fun readPreferences(): WatchUserPreferences {
        val rawFont = prefs.getString(KEY_FONT_SIZE_PRESET, WatchFontSizePreset.MEDIUM.name)
        val rawThemeColor = prefs.getString(KEY_THEME_COLOR_PRESET, WatchThemeColorPreset.DYNAMIC.name)
        val rawBeamStyle = prefs.getString(KEY_SPOTLIGHT_BEAM_STYLE, WatchSpotlightBeamStyle.BLINDING.name)
        return WatchUserPreferences(
            fontSizePreset = WatchFontSizePreset.safeValueOf(rawFont),
            themeColorPreset = WatchThemeColorPreset.safeValueOf(rawThemeColor),
            keepOverdueOnOriginalDate = prefs.getBoolean(KEY_KEEP_OVERDUE_ON_ORIGINAL_DATE, false),
            hideOverdueInFocusSwitcher = prefs.getBoolean(KEY_HIDE_OVERDUE_IN_FOCUS_SWITCHER, false),
            hideOverdueInToday = prefs.getBoolean(KEY_HIDE_OVERDUE_IN_TODAY, false),
            overdueSettingsUpdatedAtMillis = prefs.getLong(KEY_OVERDUE_SETTINGS_UPDATED_AT, 0L),
            edgeBlurEnabled = prefs.getBoolean(KEY_EDGE_BLUR_ENABLED, false),
            mediaPlayerDetailView = prefs.getBoolean(KEY_MEDIA_PLAYER_DETAIL_VIEW, false),
            auroraBackdropEnabled = prefs.getBoolean(KEY_AURORA_BACKDROP_ENABLED, false),
            auroraColorCycleEnabled = prefs.getBoolean(KEY_AURORA_COLOR_CYCLE_ENABLED, false),
            confettiAndSparksEnabled = prefs.getBoolean(KEY_CONFETTI_AND_SPARKS_ENABLED, true),
            glowProgressRingsEnabled = prefs.getBoolean(KEY_GLOW_PROGRESS_RINGS_ENABLED, true),
            shimmerLoadingEnabled = prefs.getBoolean(KEY_SHIMMER_LOADING_ENABLED, true),
            cardTilt3dEnabled = prefs.getBoolean(KEY_CARD_TILT_3D_ENABLED, false),
            spotlightBeamStyle = WatchSpotlightBeamStyle.safeValueOf(rawBeamStyle),
            liquidGlassEdgesEnabled = prefs.getBoolean(KEY_LIQUID_GLASS_EDGES_ENABLED, false),
            iridescentFoilEnabled = prefs.getBoolean(KEY_IRIDESCENT_FOIL_ENABLED, false),
            taskDeletionEffect = com.example.shared.SharedTaskDeletionEffect.safeValueOf(
                prefs.getString(KEY_TASK_DELETION_EFFECT, com.example.shared.SharedTaskDeletionEffect.SPARKS.name)
            ),
            breathingFocusOrbEnabled = prefs.getBoolean(KEY_BREATHING_FOCUS_ORB_ENABLED, false)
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

    fun setEdgeBlurEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_EDGE_BLUR_ENABLED, enabled).apply()
        _preferences.value = _preferences.value.copy(edgeBlurEnabled = enabled)
    }

    fun setMediaPlayerDetailView(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_MEDIA_PLAYER_DETAIL_VIEW, enabled).apply()
        _preferences.value = _preferences.value.copy(mediaPlayerDetailView = enabled)
    }

    fun setAuroraBackdropEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AURORA_BACKDROP_ENABLED, enabled).apply()
        _preferences.value = _preferences.value.copy(auroraBackdropEnabled = enabled)
    }

    fun setAuroraColorCycleEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AURORA_COLOR_CYCLE_ENABLED, enabled).apply()
        _preferences.value = _preferences.value.copy(auroraColorCycleEnabled = enabled)
    }

    fun setConfettiAndSparksEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_CONFETTI_AND_SPARKS_ENABLED, enabled).apply()
        _preferences.value = _preferences.value.copy(confettiAndSparksEnabled = enabled)
    }

    fun setGlowProgressRingsEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_GLOW_PROGRESS_RINGS_ENABLED, enabled).apply()
        _preferences.value = _preferences.value.copy(glowProgressRingsEnabled = enabled)
    }

    fun setShimmerLoadingEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SHIMMER_LOADING_ENABLED, enabled).apply()
        _preferences.value = _preferences.value.copy(shimmerLoadingEnabled = enabled)
    }

    fun setCardTilt3dEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_CARD_TILT_3D_ENABLED, enabled).apply()
        _preferences.value = _preferences.value.copy(cardTilt3dEnabled = enabled)
    }

    fun setSpotlightBeamStyle(style: WatchSpotlightBeamStyle) {
        prefs.edit().putString(KEY_SPOTLIGHT_BEAM_STYLE, style.name).apply()
        _preferences.value = _preferences.value.copy(spotlightBeamStyle = style)
    }

    fun setLiquidGlassEdgesEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_LIQUID_GLASS_EDGES_ENABLED, enabled).apply()
        _preferences.value = _preferences.value.copy(liquidGlassEdgesEnabled = enabled)
    }

    fun setIridescentFoilEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_IRIDESCENT_FOIL_ENABLED, enabled).apply()
        _preferences.value = _preferences.value.copy(iridescentFoilEnabled = enabled)
    }

    fun setTaskDeletionEffect(effect: com.example.shared.SharedTaskDeletionEffect) {
        prefs.edit().putString(KEY_TASK_DELETION_EFFECT, effect.name).apply()
        _preferences.value = _preferences.value.copy(taskDeletionEffect = effect)
    }

    fun setBreathingFocusOrbEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_BREATHING_FOCUS_ORB_ENABLED, enabled).apply()
        _preferences.value = _preferences.value.copy(breathingFocusOrbEnabled = enabled)
    }

    fun setOverdueSettingsLocal(
        keepOverdueOnOriginalDate: Boolean,
        hideOverdueInFocusSwitcher: Boolean,
        hideOverdueInToday: Boolean = _preferences.value.hideOverdueInToday,
        updatedAtMillis: Long = System.currentTimeMillis()
    ) {
        val safeTs = updatedAtMillis.coerceAtLeast(1L)
        prefs.edit()
            .putBoolean(KEY_KEEP_OVERDUE_ON_ORIGINAL_DATE, keepOverdueOnOriginalDate)
            .putBoolean(KEY_HIDE_OVERDUE_IN_FOCUS_SWITCHER, hideOverdueInFocusSwitcher)
            .putBoolean(KEY_HIDE_OVERDUE_IN_TODAY, hideOverdueInToday)
            .putLong(KEY_OVERDUE_SETTINGS_UPDATED_AT, safeTs)
            .apply()
        _preferences.value = _preferences.value.copy(
            keepOverdueOnOriginalDate = keepOverdueOnOriginalDate,
            hideOverdueInFocusSwitcher = hideOverdueInFocusSwitcher,
            hideOverdueInToday = hideOverdueInToday,
            overdueSettingsUpdatedAtMillis = safeTs
        )
    }

    fun applySyncedOverdueSettings(
        keepOverdueOnOriginalDate: Boolean,
        hideOverdueInFocusSwitcher: Boolean,
        hideOverdueInToday: Boolean = false,
        updatedAtMillis: Long
    ): Boolean {
        if (updatedAtMillis <= 0L) return false
        val currentTs = _preferences.value.overdueSettingsUpdatedAtMillis
        if (updatedAtMillis <= currentTs) return false
        setOverdueSettingsLocal(
            keepOverdueOnOriginalDate = keepOverdueOnOriginalDate,
            hideOverdueInFocusSwitcher = hideOverdueInFocusSwitcher,
            hideOverdueInToday = hideOverdueInToday,
            updatedAtMillis = updatedAtMillis
        )
        return true
    }

    companion object {
        private const val PREFS_NAME = "taskpulse_watch_prefs"
        private const val KEY_FONT_SIZE_PRESET = "watch_font_size_preset"
        private const val KEY_THEME_COLOR_PRESET = "watch_theme_color_preset"
        private const val KEY_KEEP_OVERDUE_ON_ORIGINAL_DATE = "keep_overdue_on_original_date"
        private const val KEY_HIDE_OVERDUE_IN_FOCUS_SWITCHER = "hide_overdue_in_focus_switcher"
        private const val KEY_HIDE_OVERDUE_IN_TODAY = "hide_overdue_in_today"
        private const val KEY_OVERDUE_SETTINGS_UPDATED_AT = "overdue_settings_updated_at"
        private const val KEY_EDGE_BLUR_ENABLED = "watch_edge_blur_enabled"
        private const val KEY_MEDIA_PLAYER_DETAIL_VIEW = "watch_media_player_detail_view"
        private const val KEY_AURORA_BACKDROP_ENABLED = "watch_aurora_backdrop_enabled"
        private const val KEY_AURORA_COLOR_CYCLE_ENABLED = "watch_aurora_color_cycle_enabled"
        private const val KEY_CONFETTI_AND_SPARKS_ENABLED = "watch_confetti_and_sparks_enabled"
        private const val KEY_GLOW_PROGRESS_RINGS_ENABLED = "watch_glow_progress_rings_enabled"
        private const val KEY_SHIMMER_LOADING_ENABLED = "watch_shimmer_loading_enabled"
        private const val KEY_CARD_TILT_3D_ENABLED = "watch_card_tilt_3d_enabled"
        private const val KEY_SPOTLIGHT_BEAM_STYLE = "watch_spotlight_beam_style"
        private const val KEY_LIQUID_GLASS_EDGES_ENABLED = "watch_liquid_glass_edges_enabled"
        private const val KEY_IRIDESCENT_FOIL_ENABLED = "watch_iridescent_foil_enabled"
        private const val KEY_TASK_DELETION_EFFECT = "watch_task_deletion_effect"
        private const val KEY_BREATHING_FOCUS_ORB_ENABLED = "watch_breathing_focus_orb_enabled"

        @Volatile
        private var instance: WatchPreferencesStore? = null

        fun getInstance(context: Context): WatchPreferencesStore {
            return instance ?: synchronized(this) {
                instance ?: WatchPreferencesStore(context.applicationContext).also { instance = it }
            }
        }
    }
}

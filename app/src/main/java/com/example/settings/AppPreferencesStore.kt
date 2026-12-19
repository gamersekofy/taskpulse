package com.example.settings

import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import com.example.shared.SharedTaskDeletionEffect
import java.io.IOException

enum class AppThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark");

    companion object {
        fun safeValueOf(raw: String?): AppThemeMode =
            entries.firstOrNull { it.name == raw } ?: SYSTEM
    }
}

enum class UiDensityMode(val label: String) {
    RELAXED("Relaxed"),
    COMPACT("Compact");

    companion object {
        fun safeValueOf(raw: String?): UiDensityMode =
            entries.firstOrNull { it.name == raw } ?: RELAXED
    }
}

enum class AppFontSizePreset(val label: String, val scale: Float) {
    SMALL("Small", 0.85f),
    MEDIUM("Medium", 0.94f),
    LARGE("Large", 1.08f);

    companion object {
        fun safeValueOf(raw: String?): AppFontSizePreset =
            entries.firstOrNull { it.name == raw } ?: MEDIUM
    }
}

enum class AppThemeColorPreset(val label: String, val swatchHex: Long) {
    DYNAMIC("Dynamic", 0xFF6750A4),
    CORAL("Coral", 0xFFFF5E3A),
    INDIGO("Indigo", 0xFF4B4DED),
    EMERALD("Emerald", 0xFF0E9F6E),
    TEAL("Ocean", 0xFF0284C7),
    AMBER("Amber", 0xFFD97706);

    companion object {
        fun safeValueOf(raw: String?): AppThemeColorPreset =
            entries.firstOrNull { it.name == raw } ?: DYNAMIC
    }
}

enum class SpotlightBeamStyle(val label: String) {
    BLINDING("Blinding"),
    SOFT("Soft");

    companion object {
        fun safeValueOf(raw: String?): SpotlightBeamStyle =
            entries.firstOrNull { it.name == raw } ?: BLINDING
    }
}

enum class NfcRippleOrigin(val label: String) {
    TOP_EDGE("Top edge"),
    NFC_COIL("NFC coil");

    companion object {
        fun safeValueOf(raw: String?): NfcRippleOrigin =
            entries.firstOrNull { it.name == raw } ?: TOP_EDGE
    }
}

private val Context.taskPulseDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "taskpulse_settings"
)

@Immutable
data class UserPreferences(
    val defaultWorkMinutes: Int = 25,
    val defaultBreakMinutes: Int = 5,
    val defaultWorkPeriods: Int = 2,
    val hapticsEnabled: Boolean = true,
    val smartCaptureAiEnabled: Boolean = true,
    val liveUpdateAlertsEnabled: Boolean = true,
    val keepOverdueOnOriginalDate: Boolean = false,
    val hideOverdueInFocusSwitcher: Boolean = false,
    val hideOverdueInToday: Boolean = false,
    val overdueSettingsUpdatedAtMillis: Long = 0L,
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val themeColorPreset: AppThemeColorPreset = AppThemeColorPreset.DYNAMIC,
    val spacingDensity: UiDensityMode = UiDensityMode.RELAXED,
    val groupedListCards: Boolean = true,
    val floatingNavBarBlur: Boolean = false,
    val mediaPlayerDetailView: Boolean = false,
    val fontSizePreset: AppFontSizePreset = AppFontSizePreset.MEDIUM,
    val useQuickCaptureFab: Boolean = true,
    val workloadSuggestionsEnabled: Boolean = true,
    val aiCoreSuggestionsEnabled: Boolean = true,
    val auroraBackdropEnabled: Boolean = true,
    val confettiAndSparksEnabled: Boolean = true,
    val glowProgressRingsEnabled: Boolean = true,
    val shimmerLoadingEnabled: Boolean = true,
    val cardTilt3dEnabled: Boolean = true,
    val spotlightBeamStyle: SpotlightBeamStyle = SpotlightBeamStyle.BLINDING,
    val hdrEffectsEnabled: Boolean = true,
    val nfcRippleOrigin: NfcRippleOrigin = NfcRippleOrigin.TOP_EDGE,
    val liquidGlassEdgesEnabled: Boolean = false,
    val iridescentFoilEnabled: Boolean = false,
    val taskDeletionEffect: SharedTaskDeletionEffect = SharedTaskDeletionEffect.SPARKS,
    val breathingFocusOrbEnabled: Boolean = false,
    val windowBackdropBlurEnabled: Boolean = false
)

class AppPreferencesStore(private val context: Context) {

    private object Keys {
        val DEFAULT_WORK_MINUTES = intPreferencesKey("default_work_minutes")
        val DEFAULT_BREAK_MINUTES = intPreferencesKey("default_break_minutes")
        val DEFAULT_WORK_PERIODS = intPreferencesKey("default_work_periods")
        val HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")
        val SMART_CAPTURE_AI_ENABLED = booleanPreferencesKey("smart_capture_ai_enabled")
        val LIVE_UPDATE_ALERTS_ENABLED = booleanPreferencesKey("live_update_alerts_enabled")
        val KEEP_OVERDUE_ON_ORIGINAL_DATE = booleanPreferencesKey("keep_overdue_on_original_date")
        val HIDE_OVERDUE_IN_FOCUS_SWITCHER = booleanPreferencesKey("hide_overdue_in_focus_switcher")
        val HIDE_OVERDUE_IN_TODAY = booleanPreferencesKey("hide_overdue_in_today")
        val OVERDUE_SETTINGS_UPDATED_AT = longPreferencesKey("overdue_settings_updated_at")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val THEME_COLOR_PRESET = stringPreferencesKey("theme_color_preset")
        val SPACING_DENSITY = stringPreferencesKey("spacing_density")
        val GROUPED_LIST_CARDS = booleanPreferencesKey("grouped_list_cards")
        val FLOATING_NAV_BAR_BLUR = booleanPreferencesKey("floating_nav_bar_blur")
        val MEDIA_PLAYER_DETAIL_VIEW = booleanPreferencesKey("media_player_detail_view")
        val FONT_SIZE_PRESET = stringPreferencesKey("font_size_preset")
        // Fresh key so upgrading users automatically receive Quick Add as the default FAB.
        val USE_FULL_EDITOR_FAB = booleanPreferencesKey("use_full_editor_fab")
        val WORKLOAD_SUGGESTIONS_ENABLED = booleanPreferencesKey("workload_suggestions_enabled")
        val AICORE_SUGGESTIONS_ENABLED = booleanPreferencesKey("aicore_suggestions_enabled")
        val AURORA_BACKDROP_ENABLED = booleanPreferencesKey("aurora_backdrop_enabled")
        val CONFETTI_AND_SPARKS_ENABLED = booleanPreferencesKey("confetti_and_sparks_enabled")
        val GLOW_PROGRESS_RINGS_ENABLED = booleanPreferencesKey("glow_progress_rings_enabled")
        val SHIMMER_LOADING_ENABLED = booleanPreferencesKey("shimmer_loading_enabled")
        val CARD_TILT_3D_ENABLED = booleanPreferencesKey("card_tilt_3d_enabled")
        val SPOTLIGHT_BEAM_STYLE = stringPreferencesKey("spotlight_beam_style")
        val HDR_EFFECTS_ENABLED = booleanPreferencesKey("hdr_effects_enabled")
        val NFC_RIPPLE_ORIGIN = stringPreferencesKey("nfc_ripple_origin")
        val LIQUID_GLASS_EDGES_ENABLED = booleanPreferencesKey("liquid_glass_edges_enabled")
        val IRIDESCENT_FOIL_ENABLED = booleanPreferencesKey("iridescent_foil_enabled")
        val TASK_DELETION_EFFECT = stringPreferencesKey("task_deletion_effect")
        val BREATHING_FOCUS_ORB_ENABLED = booleanPreferencesKey("breathing_focus_orb_enabled")
        val WINDOW_BACKDROP_BLUR_ENABLED = booleanPreferencesKey("window_backdrop_blur_enabled")
    }

    val preferences: Flow<UserPreferences> = context.taskPulseDataStore.data
        .catch { err ->
            if (err is IOException) {
                emit(emptyPreferences())
            } else {
                throw err
            }
        }
        .map { prefs -> mapPreferences(prefs) }

    suspend fun setDefaultWorkMinutes(minutes: Int) {
        val clamped = minutes.coerceIn(5, 90)
        context.taskPulseDataStore.edit { it[Keys.DEFAULT_WORK_MINUTES] = clamped }
    }

    suspend fun setDefaultBreakMinutes(minutes: Int) {
        val clamped = minutes.coerceIn(1, 30)
        context.taskPulseDataStore.edit { it[Keys.DEFAULT_BREAK_MINUTES] = clamped }
    }

    suspend fun setDefaultWorkPeriods(periods: Int) {
        val clamped = periods.coerceIn(1, 12)
        context.taskPulseDataStore.edit { it[Keys.DEFAULT_WORK_PERIODS] = clamped }
    }

    suspend fun setHapticsEnabled(enabled: Boolean) {
        context.taskPulseDataStore.edit { it[Keys.HAPTICS_ENABLED] = enabled }
    }

    suspend fun setSmartCaptureAiEnabled(enabled: Boolean) {
        context.taskPulseDataStore.edit { it[Keys.SMART_CAPTURE_AI_ENABLED] = enabled }
    }

    suspend fun setLiveUpdateAlertsEnabled(enabled: Boolean) {
        context.taskPulseDataStore.edit { it[Keys.LIVE_UPDATE_ALERTS_ENABLED] = enabled }
    }

    suspend fun setKeepOverdueOnOriginalDate(
        enabled: Boolean,
        updatedAtMillis: Long = System.currentTimeMillis()
    ) {
        context.taskPulseDataStore.edit {
            it[Keys.KEEP_OVERDUE_ON_ORIGINAL_DATE] = enabled
            it[Keys.OVERDUE_SETTINGS_UPDATED_AT] = updatedAtMillis.coerceAtLeast(1L)
        }
    }

    suspend fun setHideOverdueInFocusSwitcher(
        enabled: Boolean,
        updatedAtMillis: Long = System.currentTimeMillis()
    ) {
        context.taskPulseDataStore.edit {
            it[Keys.HIDE_OVERDUE_IN_FOCUS_SWITCHER] = enabled
            it[Keys.OVERDUE_SETTINGS_UPDATED_AT] = updatedAtMillis.coerceAtLeast(1L)
        }
    }

    suspend fun setHideOverdueInToday(
        enabled: Boolean,
        updatedAtMillis: Long = System.currentTimeMillis()
    ) {
        context.taskPulseDataStore.edit {
            it[Keys.HIDE_OVERDUE_IN_TODAY] = enabled
            it[Keys.OVERDUE_SETTINGS_UPDATED_AT] = updatedAtMillis.coerceAtLeast(1L)
        }
    }

    suspend fun applySyncedOverdueSettings(
        keepOverdueOnOriginalDate: Boolean,
        hideOverdueInFocusSwitcher: Boolean,
        hideOverdueInToday: Boolean = false,
        updatedAtMillis: Long
    ) {
        if (updatedAtMillis <= 0L) return
        context.taskPulseDataStore.edit { prefs ->
            val currentUpdatedAt = prefs[Keys.OVERDUE_SETTINGS_UPDATED_AT] ?: 0L
            if (updatedAtMillis > currentUpdatedAt) {
                prefs[Keys.KEEP_OVERDUE_ON_ORIGINAL_DATE] = keepOverdueOnOriginalDate
                prefs[Keys.HIDE_OVERDUE_IN_FOCUS_SWITCHER] = hideOverdueInFocusSwitcher
                prefs[Keys.HIDE_OVERDUE_IN_TODAY] = hideOverdueInToday
                prefs[Keys.OVERDUE_SETTINGS_UPDATED_AT] = updatedAtMillis
            }
        }
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        context.taskPulseDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setThemeColorPreset(preset: AppThemeColorPreset) {
        context.taskPulseDataStore.edit { it[Keys.THEME_COLOR_PRESET] = preset.name }
    }

    suspend fun setSpacingDensity(density: UiDensityMode) {
        context.taskPulseDataStore.edit { it[Keys.SPACING_DENSITY] = density.name }
    }

    suspend fun setGroupedListCards(enabled: Boolean) {
        context.taskPulseDataStore.edit { it[Keys.GROUPED_LIST_CARDS] = enabled }
    }

    suspend fun setFloatingNavBarBlur(enabled: Boolean) {
        context.taskPulseDataStore.edit { it[Keys.FLOATING_NAV_BAR_BLUR] = enabled }
    }

    suspend fun setMediaPlayerDetailView(enabled: Boolean) {
        context.taskPulseDataStore.edit { it[Keys.MEDIA_PLAYER_DETAIL_VIEW] = enabled }
    }

    suspend fun setFontSizePreset(preset: AppFontSizePreset) {
        context.taskPulseDataStore.edit { it[Keys.FONT_SIZE_PRESET] = preset.name }
    }

    suspend fun setUseQuickCaptureFab(enabled: Boolean) {
        context.taskPulseDataStore.edit { it[Keys.USE_FULL_EDITOR_FAB] = !enabled }
    }

    suspend fun setAuroraBackdropEnabled(enabled: Boolean) {
        context.taskPulseDataStore.edit { it[Keys.AURORA_BACKDROP_ENABLED] = enabled }
    }

    suspend fun setConfettiAndSparksEnabled(enabled: Boolean) {
        context.taskPulseDataStore.edit { it[Keys.CONFETTI_AND_SPARKS_ENABLED] = enabled }
    }

    suspend fun setGlowProgressRingsEnabled(enabled: Boolean) {
        context.taskPulseDataStore.edit { it[Keys.GLOW_PROGRESS_RINGS_ENABLED] = enabled }
    }

    suspend fun setShimmerLoadingEnabled(enabled: Boolean) {
        context.taskPulseDataStore.edit { it[Keys.SHIMMER_LOADING_ENABLED] = enabled }
    }

    suspend fun setCardTilt3dEnabled(enabled: Boolean) {
        context.taskPulseDataStore.edit { it[Keys.CARD_TILT_3D_ENABLED] = enabled }
    }

    suspend fun setSpotlightBeamStyle(style: SpotlightBeamStyle) {
        context.taskPulseDataStore.edit { it[Keys.SPOTLIGHT_BEAM_STYLE] = style.name }
    }

    suspend fun setHdrEffectsEnabled(enabled: Boolean) {
        context.taskPulseDataStore.edit { it[Keys.HDR_EFFECTS_ENABLED] = enabled }
    }

    suspend fun setNfcRippleOrigin(origin: NfcRippleOrigin) {
        context.taskPulseDataStore.edit { it[Keys.NFC_RIPPLE_ORIGIN] = origin.name }
    }

    suspend fun setLiquidGlassEdgesEnabled(enabled: Boolean) {
        context.taskPulseDataStore.edit { it[Keys.LIQUID_GLASS_EDGES_ENABLED] = enabled }
    }

    suspend fun setIridescentFoilEnabled(enabled: Boolean) {
        context.taskPulseDataStore.edit { it[Keys.IRIDESCENT_FOIL_ENABLED] = enabled }
    }

    suspend fun setTaskDeletionEffect(effect: SharedTaskDeletionEffect) {
        context.taskPulseDataStore.edit { it[Keys.TASK_DELETION_EFFECT] = effect.name }
    }

    suspend fun setBreathingFocusOrbEnabled(enabled: Boolean) {
        context.taskPulseDataStore.edit { it[Keys.BREATHING_FOCUS_ORB_ENABLED] = enabled }
    }

    suspend fun setWindowBackdropBlurEnabled(enabled: Boolean) {
        context.taskPulseDataStore.edit { it[Keys.WINDOW_BACKDROP_BLUR_ENABLED] = enabled }
    }

    suspend fun setWorkloadSuggestionsEnabled(enabled: Boolean) {
        context.taskPulseDataStore.edit { it[Keys.WORKLOAD_SUGGESTIONS_ENABLED] = enabled }
    }

    suspend fun setAiCoreSuggestionsEnabled(enabled: Boolean) {
        context.taskPulseDataStore.edit { it[Keys.AICORE_SUGGESTIONS_ENABLED] = enabled }
    }

    suspend fun resetFocusDefaults() {
        context.taskPulseDataStore.edit {
            it[Keys.DEFAULT_WORK_MINUTES] = 25
            it[Keys.DEFAULT_BREAK_MINUTES] = 5
            it[Keys.DEFAULT_WORK_PERIODS] = 2
            it[Keys.HAPTICS_ENABLED] = true
        }
    }

    companion object {
        internal fun mapPreferences(prefs: Preferences): UserPreferences {
            return UserPreferences(
                defaultWorkMinutes = (prefs[Keys.DEFAULT_WORK_MINUTES] ?: 25).coerceIn(5, 90),
                defaultBreakMinutes = (prefs[Keys.DEFAULT_BREAK_MINUTES] ?: 5).coerceIn(1, 30),
                defaultWorkPeriods = (prefs[Keys.DEFAULT_WORK_PERIODS] ?: 2).coerceIn(1, 12),
                hapticsEnabled = prefs[Keys.HAPTICS_ENABLED] ?: true,
                smartCaptureAiEnabled = prefs[Keys.SMART_CAPTURE_AI_ENABLED] ?: true,
                liveUpdateAlertsEnabled = prefs[Keys.LIVE_UPDATE_ALERTS_ENABLED] ?: true,
                keepOverdueOnOriginalDate = prefs[Keys.KEEP_OVERDUE_ON_ORIGINAL_DATE] ?: false,
                hideOverdueInFocusSwitcher = prefs[Keys.HIDE_OVERDUE_IN_FOCUS_SWITCHER] ?: false,
                hideOverdueInToday = prefs[Keys.HIDE_OVERDUE_IN_TODAY] ?: false,
                overdueSettingsUpdatedAtMillis = prefs[Keys.OVERDUE_SETTINGS_UPDATED_AT] ?: 0L,
                themeMode = AppThemeMode.safeValueOf(prefs[Keys.THEME_MODE]),
                themeColorPreset = AppThemeColorPreset.safeValueOf(prefs[Keys.THEME_COLOR_PRESET]),
                spacingDensity = UiDensityMode.safeValueOf(prefs[Keys.SPACING_DENSITY]),
                groupedListCards = prefs[Keys.GROUPED_LIST_CARDS] ?: true,
                floatingNavBarBlur = prefs[Keys.FLOATING_NAV_BAR_BLUR] ?: false,
                mediaPlayerDetailView = prefs[Keys.MEDIA_PLAYER_DETAIL_VIEW] ?: false,
                fontSizePreset = AppFontSizePreset.safeValueOf(prefs[Keys.FONT_SIZE_PRESET]),
                useQuickCaptureFab = !(prefs[Keys.USE_FULL_EDITOR_FAB] ?: false),
                workloadSuggestionsEnabled = prefs[Keys.WORKLOAD_SUGGESTIONS_ENABLED] ?: true,
                aiCoreSuggestionsEnabled = prefs[Keys.AICORE_SUGGESTIONS_ENABLED] ?: true,
                auroraBackdropEnabled = prefs[Keys.AURORA_BACKDROP_ENABLED] ?: true,
                confettiAndSparksEnabled = prefs[Keys.CONFETTI_AND_SPARKS_ENABLED] ?: true,
                glowProgressRingsEnabled = prefs[Keys.GLOW_PROGRESS_RINGS_ENABLED] ?: true,
                shimmerLoadingEnabled = prefs[Keys.SHIMMER_LOADING_ENABLED] ?: true,
                cardTilt3dEnabled = prefs[Keys.CARD_TILT_3D_ENABLED] ?: true,
                spotlightBeamStyle = SpotlightBeamStyle.safeValueOf(prefs[Keys.SPOTLIGHT_BEAM_STYLE]),
                hdrEffectsEnabled = prefs[Keys.HDR_EFFECTS_ENABLED] ?: true,
                nfcRippleOrigin = NfcRippleOrigin.safeValueOf(prefs[Keys.NFC_RIPPLE_ORIGIN]),
                liquidGlassEdgesEnabled = prefs[Keys.LIQUID_GLASS_EDGES_ENABLED] ?: false,
                iridescentFoilEnabled = prefs[Keys.IRIDESCENT_FOIL_ENABLED] ?: false,
                taskDeletionEffect = SharedTaskDeletionEffect.safeValueOf(prefs[Keys.TASK_DELETION_EFFECT]),
                breathingFocusOrbEnabled = prefs[Keys.BREATHING_FOCUS_ORB_ENABLED] ?: false,
                windowBackdropBlurEnabled = prefs[Keys.WINDOW_BACKDROP_BLUR_ENABLED] ?: false
            )
        }
    }
}

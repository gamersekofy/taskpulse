package com.example.ui.screens

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FormatSize
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material.icons.rounded.ViewStream
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.nlp.AiCoreDiagnosticInfo
import com.example.nlp.AiCoreSupportStatus
import com.example.nlp.AiCoreTaskEnhancer
import com.example.settings.AppFontSizePreset
import com.example.settings.AppThemeColorPreset
import com.example.settings.AppThemeMode
import com.example.settings.UiDensityMode
import com.example.settings.UserPreferences
import com.example.ui.components.GoogleProfileAvatar
import com.example.ui.components.rememberExpressiveHaptics

private enum class SettingsPage {
    MAIN,
    FOCUS_DEFAULTS,
    AICORE_STATUS
}

private enum class SegmentPosition {
    SINGLE,
    TOP,
    MIDDLE,
    BOTTOM
}

private fun segmentShape(position: SegmentPosition): Shape = when (position) {
    SegmentPosition.SINGLE -> RoundedCornerShape(24.dp)
    SegmentPosition.TOP -> RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 6.dp, bottomEnd = 6.dp)
    SegmentPosition.MIDDLE -> RoundedCornerShape(6.dp)
    SegmentPosition.BOTTOM -> RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SettingsScreen(
    userDisplayName: String?,
    userEmail: String?,
    userPhotoUrl: String? = null,
    preferences: UserPreferences,
    hasNotificationPermission: Boolean,
    canPostPromotedLiveUpdates: Boolean,
    onClose: () -> Unit,
    onSetDefaultWorkMinutes: (Int) -> Unit,
    onSetDefaultBreakMinutes: (Int) -> Unit,
    onSetDefaultWorkPeriods: (Int) -> Unit,
    onResetFocusDefaults: () -> Unit,
    onSetHapticsEnabled: (Boolean) -> Unit,
    onSetKeepOverdueOnOriginalDate: (Boolean) -> Unit = {},
    onSetHideOverdueInFocusSwitcher: (Boolean) -> Unit = {},
    onSetSmartCaptureAiEnabled: (Boolean) -> Unit,
    onSetLiveUpdateAlertsEnabled: (Boolean) -> Unit,
    onSetThemeMode: (AppThemeMode) -> Unit = {},
    onSetThemeColorPreset: (AppThemeColorPreset) -> Unit = {},
    onSetSpacingDensity: (UiDensityMode) -> Unit = {},
    onSetGroupedListCards: (Boolean) -> Unit = {},
    onSetFontSizePreset: (AppFontSizePreset) -> Unit = {},
    onSetUseQuickCaptureFab: (Boolean) -> Unit = {},
    onRequestNotificationPermission: () -> Unit,
    onOpenLiveUpdateSettings: () -> Unit,
    onSignOut: () -> Unit,
    checkAiCoreSupport: suspend () -> AiCoreDiagnosticInfo = { AiCoreTaskEnhancer.checkAiCoreSupport() },
    modifier: Modifier = Modifier
) {
    val haptics = rememberExpressiveHaptics()
    var currentPage by rememberSaveable { mutableStateOf(SettingsPage.MAIN) }
    var aiCoreInfo by remember { mutableStateOf<AiCoreDiagnosticInfo?>(null) }
    var isCheckingAiCore by remember { mutableStateOf(false) }
    var recheckNonce by remember { mutableIntStateOf(0) }

    LaunchedEffect(recheckNonce) {
        isCheckingAiCore = true
        aiCoreInfo = checkAiCoreSupport()
        isCheckingAiCore = false
    }

    BackHandler {
        haptics.select()
        if (currentPage != SettingsPage.MAIN) {
            currentPage = SettingsPage.MAIN
        } else {
            onClose()
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                ),
                navigationIcon = {
                    IconButton(
                        onClick = {
                            haptics.select()
                            if (currentPage != SettingsPage.MAIN) {
                                currentPage = SettingsPage.MAIN
                            } else {
                                onClose()
                            }
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("settings_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = if (currentPage == SettingsPage.MAIN) "Back to TaskPulse" else "Back to Settings"
                        )
                    }
                },
                title = {
                    val titleText = when (currentPage) {
                        SettingsPage.MAIN -> ""
                        SettingsPage.FOCUS_DEFAULTS -> "Focus & Pomodoro"
                        SettingsPage.AICORE_STATUS -> "On-Device AI Status"
                    }
                    if (titleText.isNotEmpty()) {
                        Text(
                            text = titleText,
                            style = MaterialTheme.typography.titleLarge
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            AnimatedContent(
                targetState = currentPage,
                transitionSpec = {
                    fadeIn(tween(180)) togetherWith fadeOut(tween(140))
                },
                label = "settings_page_transition"
            ) { page ->
                when (page) {
                    SettingsPage.MAIN -> MainSettingsContent(
                        userDisplayName = userDisplayName,
                        userEmail = userEmail,
                        userPhotoUrl = userPhotoUrl,
                        preferences = preferences,
                        hasNotificationPermission = hasNotificationPermission,
                        canPostPromotedLiveUpdates = canPostPromotedLiveUpdates,
                        aiCoreInfo = aiCoreInfo,
                        isCheckingAiCore = isCheckingAiCore,
                        onOpenFocusDefaults = {
                            haptics.select()
                            currentPage = SettingsPage.FOCUS_DEFAULTS
                        },
                        onOpenAiCoreStatus = {
                            haptics.select()
                            currentPage = SettingsPage.AICORE_STATUS
                        },
                        onSetHapticsEnabled = {
                            haptics.select()
                            onSetHapticsEnabled(it)
                        },
                        onSetKeepOverdueOnOriginalDate = {
                            haptics.select()
                            onSetKeepOverdueOnOriginalDate(it)
                        },
                        onSetHideOverdueInFocusSwitcher = {
                            haptics.select()
                            onSetHideOverdueInFocusSwitcher(it)
                        },
                        onSetSmartCaptureAiEnabled = {
                            haptics.select()
                            onSetSmartCaptureAiEnabled(it)
                        },
                        onSetLiveUpdateAlertsEnabled = {
                            haptics.select()
                            onSetLiveUpdateAlertsEnabled(it)
                        },
                        onSetThemeMode = {
                            haptics.select()
                            onSetThemeMode(it)
                        },
                        onSetThemeColorPreset = {
                            haptics.select()
                            onSetThemeColorPreset(it)
                        },
                        onSetSpacingDensity = {
                            haptics.select()
                            onSetSpacingDensity(it)
                        },
                        onSetGroupedListCards = {
                            haptics.select()
                            onSetGroupedListCards(it)
                        },
                        onSetFontSizePreset = {
                            haptics.select()
                            onSetFontSizePreset(it)
                        },
                        onSetUseQuickCaptureFab = {
                            haptics.select()
                            onSetUseQuickCaptureFab(it)
                        },
                        onRequestNotificationPermission = onRequestNotificationPermission,
                        onOpenLiveUpdateSettings = onOpenLiveUpdateSettings,
                        onSignOut = {
                            haptics.reject()
                            onSignOut()
                        }
                    )

                    SettingsPage.FOCUS_DEFAULTS -> FocusDefaultsSubpage(
                        preferences = preferences,
                        onSetDefaultWorkMinutes = onSetDefaultWorkMinutes,
                        onSetDefaultBreakMinutes = onSetDefaultBreakMinutes,
                        onSetDefaultWorkPeriods = onSetDefaultWorkPeriods,
                        onResetFocusDefaults = onResetFocusDefaults
                    )

                    SettingsPage.AICORE_STATUS -> AiCoreStatusSubpage(
                        diagnosticInfo = aiCoreInfo,
                        isChecking = isCheckingAiCore,
                        onRecheck = {
                            haptics.select()
                            recheckNonce++
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun MainSettingsContent(
    userDisplayName: String?,
    userEmail: String?,
    userPhotoUrl: String?,
    preferences: UserPreferences,
    hasNotificationPermission: Boolean,
    canPostPromotedLiveUpdates: Boolean,
    aiCoreInfo: AiCoreDiagnosticInfo?,
    isCheckingAiCore: Boolean,
    onOpenFocusDefaults: () -> Unit,
    onOpenAiCoreStatus: () -> Unit,
    onSetHapticsEnabled: (Boolean) -> Unit,
    onSetKeepOverdueOnOriginalDate: (Boolean) -> Unit,
    onSetHideOverdueInFocusSwitcher: (Boolean) -> Unit,
    onSetSmartCaptureAiEnabled: (Boolean) -> Unit,
    onSetLiveUpdateAlertsEnabled: (Boolean) -> Unit,
    onSetThemeMode: (AppThemeMode) -> Unit,
    onSetThemeColorPreset: (AppThemeColorPreset) -> Unit,
    onSetSpacingDensity: (UiDensityMode) -> Unit,
    onSetGroupedListCards: (Boolean) -> Unit,
    onSetFontSizePreset: (AppFontSizePreset) -> Unit,
    onSetUseQuickCaptureFab: (Boolean) -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onOpenLiveUpdateSettings: () -> Unit,
    onSignOut: () -> Unit
) {
    val initials = (userDisplayName?.firstOrNull()
        ?: userEmail?.firstOrNull()
        ?: 'T').uppercaseChar().toString()

    val liveUpdatesSubtitle = when {
        !hasNotificationPermission -> "Notifications off • Tap to allow Live Updates"
        Build.VERSION.SDK_INT >= 36 && canPostPromotedLiveUpdates -> "Android 16 Promoted Live Updates active"
        Build.VERSION.SDK_INT >= 36 -> "Tap to promote Live Updates on lock screen"
        else -> "Live ongoing Pomodoro notifications enabled"
    }

    val aiStatusSubtitle = when {
        isCheckingAiCore -> "Checking Android AICore availability..."
        aiCoreInfo != null -> aiCoreInfo.headline
        else -> "Check Android AICore support"
    }

    LazyColumn(
        modifier = Modifier
            .widthIn(max = 680.dp)
            .fillMaxSize()
            .testTag("settings_list"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        item {
            Text(
                text = "Settings",
                style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }

        // Appearance (Theme, Font Size, Layout Density & Connected List Boxes)
        item {
            SettingsGroupSection(title = "Appearance") {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    SettingsSegmentedChoiceRow(
                        title = "Theme",
                        subtitle = "Choose light, dark, or match device settings",
                        icon = Icons.Rounded.Contrast,
                        iconContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        iconTint = MaterialTheme.colorScheme.onPrimaryContainer,
                        options = AppThemeMode.entries,
                        selected = preferences.themeMode,
                        labelFor = { it.label },
                        onSelect = onSetThemeMode,
                        position = SegmentPosition.TOP,
                        rowTagPrefix = "settings_theme"
                    )
                    SettingsColorPresetRow(
                        selected = preferences.themeColorPreset,
                        onSelect = onSetThemeColorPreset,
                        position = SegmentPosition.MIDDLE
                    )
                    SettingsSegmentedChoiceRow(
                        title = "Font Size",
                        subtitle = "Scale typography across lists, titles, and pills",
                        icon = Icons.Rounded.FormatSize,
                        iconContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
                        iconTint = MaterialTheme.colorScheme.onTertiaryContainer,
                        options = AppFontSizePreset.entries,
                        selected = preferences.fontSizePreset,
                        labelFor = { it.label },
                        onSelect = onSetFontSizePreset,
                        position = SegmentPosition.MIDDLE,
                        rowTagPrefix = "settings_font_size"
                    )
                    SettingsSegmentedChoiceRow(
                        title = "Layout Density",
                        subtitle = if (preferences.spacingDensity == UiDensityMode.COMPACT) {
                            "Compact spacing for denser lists & cards"
                        } else {
                            "Relaxed expressive spacing (default)"
                        },
                        icon = Icons.Rounded.ViewAgenda,
                        iconContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                        iconTint = MaterialTheme.colorScheme.onSecondaryContainer,
                        options = UiDensityMode.entries,
                        selected = preferences.spacingDensity,
                        labelFor = { it.label },
                        onSelect = onSetSpacingDensity,
                        position = SegmentPosition.MIDDLE,
                        rowTagPrefix = "settings_density"
                    )
                    SettingsToggleRow(
                        title = "Connected List Boxes",
                        subtitle = "Join adjacent task cards tightly with rounded outer corners",
                        icon = Icons.Rounded.ViewStream,
                        iconContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        iconTint = MaterialTheme.colorScheme.onPrimaryContainer,
                        checked = preferences.groupedListCards,
                        onCheckedChange = onSetGroupedListCards,
                        position = SegmentPosition.BOTTOM,
                        switchTag = "settings_connected_cards_switch"
                    )
                }
            }
        }

        // Focus & Scheduling
        item {
            SettingsGroupSection(title = "Focus & Scheduling") {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    SettingsNavigationRow(
                        title = "Default Pomodoro Plan",
                        subtitle = "${preferences.defaultWorkPeriods}x ${preferences.defaultWorkMinutes}m work • ${preferences.defaultBreakMinutes}m break",
                        icon = Icons.Rounded.Timer,
                        iconContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        iconTint = MaterialTheme.colorScheme.onPrimaryContainer,
                        position = SegmentPosition.TOP,
                        onClick = onOpenFocusDefaults,
                        modifier = Modifier.testTag("settings_focus_defaults_row")
                    )
                    SettingsToggleRow(
                        title = "Keep overdue on original dates",
                        subtitle = "Show overdue items under past dates in Schedule",
                        icon = Icons.Rounded.History,
                        iconContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
                        iconTint = MaterialTheme.colorScheme.onTertiaryContainer,
                        checked = preferences.keepOverdueOnOriginalDate,
                        onCheckedChange = onSetKeepOverdueOnOriginalDate,
                        position = SegmentPosition.MIDDLE,
                        switchTag = "settings_keep_overdue_original_switch"
                    )
                    SettingsToggleRow(
                        title = "Hide overdue in Focus Switcher",
                        subtitle = "Omit overdue tasks from Focus quick switch",
                        icon = Icons.Rounded.VisibilityOff,
                        iconContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        iconTint = MaterialTheme.colorScheme.onPrimaryContainer,
                        checked = preferences.hideOverdueInFocusSwitcher,
                        onCheckedChange = onSetHideOverdueInFocusSwitcher,
                        position = SegmentPosition.MIDDLE,
                        switchTag = "settings_hide_overdue_switcher_switch"
                    )
                    SettingsToggleRow(
                        title = "Haptic Feedback",
                        subtitle = "Tactile response on buttons, timers, and sliders",
                        icon = Icons.Rounded.Vibration,
                        iconContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                        iconTint = MaterialTheme.colorScheme.onSecondaryContainer,
                        checked = preferences.hapticsEnabled,
                        onCheckedChange = onSetHapticsEnabled,
                        position = SegmentPosition.BOTTOM,
                        switchTag = "settings_haptics_switch"
                    )
                }
            }
        }

        // Live Updates & Alerts
        item {
            SettingsGroupSection(title = "Live Updates & Alerts") {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    SettingsNavigationRow(
                        title = if (hasNotificationPermission) "Live Session Notifications" else "Enable Notifications",
                        subtitle = liveUpdatesSubtitle,
                        icon = Icons.Rounded.NotificationsActive,
                        iconContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
                        iconTint = MaterialTheme.colorScheme.onTertiaryContainer,
                        position = SegmentPosition.TOP,
                        onClick = {
                            if (!hasNotificationPermission) {
                                onRequestNotificationPermission()
                            } else {
                                onOpenLiveUpdateSettings()
                            }
                        },
                        modifier = Modifier.testTag("settings_live_updates_row")
                    )
                    SettingsToggleRow(
                        title = "Session Transition Alerts",
                        subtitle = "Alert 1 minute before work or break periods end",
                        icon = Icons.Rounded.Alarm,
                        iconContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        iconTint = MaterialTheme.colorScheme.onPrimaryContainer,
                        checked = preferences.liveUpdateAlertsEnabled,
                        onCheckedChange = onSetLiveUpdateAlertsEnabled,
                        position = SegmentPosition.BOTTOM,
                        switchTag = "settings_live_alerts_switch"
                    )
                }
            }
        }

        // Smart Capture & AICore
        item {
            SettingsGroupSection(title = "Smart Capture") {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    SettingsToggleRow(
                        title = "Quick Capture FAB",
                        subtitle = "Open Quick Capture from the main floating button",
                        icon = Icons.Rounded.Bolt,
                        iconContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        iconTint = MaterialTheme.colorScheme.onPrimaryContainer,
                        checked = preferences.useQuickCaptureFab,
                        onCheckedChange = onSetUseQuickCaptureFab,
                        position = SegmentPosition.TOP,
                        switchTag = "settings_quick_capture_fab_switch"
                    )
                    SettingsToggleRow(
                        title = "On-Device Task Enhancement",
                        subtitle = "Refine quick-captured tasks locally when supported",
                        icon = Icons.Rounded.AutoAwesome,
                        iconContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                        iconTint = MaterialTheme.colorScheme.onSecondaryContainer,
                        checked = preferences.smartCaptureAiEnabled,
                        onCheckedChange = onSetSmartCaptureAiEnabled,
                        position = SegmentPosition.MIDDLE,
                        switchTag = "settings_smart_capture_switch"
                    )
                    SettingsNavigationRow(
                        title = "On-Device AI Status",
                        subtitle = aiStatusSubtitle,
                        icon = Icons.Rounded.Memory,
                        iconContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
                        iconTint = MaterialTheme.colorScheme.onTertiaryContainer,
                        position = SegmentPosition.BOTTOM,
                        onClick = onOpenAiCoreStatus,
                        modifier = Modifier.testTag("settings_aicore_status_row")
                    )
                }
            }
        }

        // Account & Cloud Sync
        item {
            SettingsGroupSection(title = "Account & Sync") {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    SettingsProfileRow(
                        initials = initials,
                        photoUrl = userPhotoUrl,
                        displayName = userDisplayName?.takeIf { it.isNotBlank() } ?: "TaskPulse Account",
                        email = userEmail?.takeIf { it.isNotBlank() } ?: "Signed in",
                        position = SegmentPosition.TOP
                    )
                    SettingsActionRow(
                        title = "Sign out",
                        subtitle = "Clear local widget snapshot and sign out of this device",
                        icon = Icons.AutoMirrored.Rounded.Logout,
                        iconContainerColor = MaterialTheme.colorScheme.errorContainer,
                        iconTint = MaterialTheme.colorScheme.onErrorContainer,
                        titleColor = MaterialTheme.colorScheme.error,
                        position = SegmentPosition.BOTTOM,
                        onClick = onSignOut,
                        modifier = Modifier.testTag("sign_out_button")
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun FocusDefaultsSubpage(
    preferences: UserPreferences,
    onSetDefaultWorkMinutes: (Int) -> Unit,
    onSetDefaultBreakMinutes: (Int) -> Unit,
    onSetDefaultWorkPeriods: (Int) -> Unit,
    onResetFocusDefaults: () -> Unit
) {
    val haptics = rememberExpressiveHaptics()

    LazyColumn(
        modifier = Modifier
            .widthIn(max = 680.dp)
            .fillMaxSize()
            .testTag("focus_defaults_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text(
                text = "These defaults apply to new work items and Quick Capture tasks when no explicit duration is typed.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                StepperSettingRow(
                    title = "Work Period Length",
                    subtitle = "Focus block duration (5 – 90 min)",
                    valueLabel = "${preferences.defaultWorkMinutes}m",
                    icon = Icons.Rounded.Timer,
                    iconContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    iconTint = MaterialTheme.colorScheme.onPrimaryContainer,
                    canDecrement = preferences.defaultWorkMinutes > 5,
                    canIncrement = preferences.defaultWorkMinutes < 90,
                    onDecrement = {
                        haptics.sliderStep()
                        onSetDefaultWorkMinutes((preferences.defaultWorkMinutes - 5).coerceIn(5, 90))
                    },
                    onIncrement = {
                        haptics.sliderStep()
                        onSetDefaultWorkMinutes((preferences.defaultWorkMinutes + 5).coerceIn(5, 90))
                    },
                    position = SegmentPosition.TOP,
                    minusTag = "work_minutes_minus",
                    plusTag = "work_minutes_plus"
                )
                StepperSettingRow(
                    title = "Break Length",
                    subtitle = "Rest interval between work blocks (1 – 30 min)",
                    valueLabel = "${preferences.defaultBreakMinutes}m",
                    icon = Icons.Rounded.Bolt,
                    iconContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
                    iconTint = MaterialTheme.colorScheme.onTertiaryContainer,
                    canDecrement = preferences.defaultBreakMinutes > 1,
                    canIncrement = preferences.defaultBreakMinutes < 30,
                    onDecrement = {
                        haptics.sliderStep()
                        onSetDefaultBreakMinutes((preferences.defaultBreakMinutes - 1).coerceIn(1, 30))
                    },
                    onIncrement = {
                        haptics.sliderStep()
                        onSetDefaultBreakMinutes((preferences.defaultBreakMinutes + 1).coerceIn(1, 30))
                    },
                    position = SegmentPosition.MIDDLE,
                    minusTag = "break_minutes_minus",
                    plusTag = "break_minutes_plus"
                )
                StepperSettingRow(
                    title = "Work Periods",
                    subtitle = "Default focus cycles per work item (1 – 12)",
                    valueLabel = "${preferences.defaultWorkPeriods}",
                    icon = Icons.Rounded.Refresh,
                    iconContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                    iconTint = MaterialTheme.colorScheme.onSecondaryContainer,
                    canDecrement = preferences.defaultWorkPeriods > 1,
                    canIncrement = preferences.defaultWorkPeriods < 12,
                    onDecrement = {
                        haptics.sliderStep()
                        onSetDefaultWorkPeriods((preferences.defaultWorkPeriods - 1).coerceIn(1, 12))
                    },
                    onIncrement = {
                        haptics.sliderStep()
                        onSetDefaultWorkPeriods((preferences.defaultWorkPeriods + 1).coerceIn(1, 12))
                    },
                    position = SegmentPosition.BOTTOM,
                    minusTag = "work_periods_minus",
                    plusTag = "work_periods_plus"
                )
            }
        }

        item {
            val totalMinutes = preferences.defaultWorkPeriods * preferences.defaultWorkMinutes +
                (preferences.defaultWorkPeriods - 1).coerceAtLeast(0) * preferences.defaultBreakMinutes
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Session Preview • ${totalMinutes}m total",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "${preferences.defaultWorkPeriods} work period(s) of ${preferences.defaultWorkMinutes}m with ${preferences.defaultBreakMinutes}m breaks between periods.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FilledTonalButton(
                        onClick = {
                            haptics.select()
                            onResetFocusDefaults()
                        },
                        shapes = ButtonDefaults.shapes(),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("reset_focus_defaults_button")
                    ) {
                        Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Reset to 25m / 5m • 2 periods")
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AiCoreStatusSubpage(
    diagnosticInfo: AiCoreDiagnosticInfo?,
    isChecking: Boolean,
    onRecheck: () -> Unit
) {
    val badgeColors = when (diagnosticInfo?.status) {
        AiCoreSupportStatus.AVAILABLE ->
            MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
        AiCoreSupportStatus.DOWNLOADABLE,
        AiCoreSupportStatus.DOWNLOADING ->
            MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
        else ->
            MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
    }
    val statusBadgeText = when {
        isChecking -> "Checking"
        diagnosticInfo?.status == AiCoreSupportStatus.AVAILABLE -> "Detected & Ready"
        diagnosticInfo?.status == AiCoreSupportStatus.DOWNLOADABLE -> "Supported (Downloadable)"
        diagnosticInfo?.status == AiCoreSupportStatus.DOWNLOADING -> "Downloading"
        diagnosticInfo?.status == AiCoreSupportStatus.UNSUPPORTED_ANDROID -> "Android < 8.0"
        else -> "Not Detected"
    }
    val statusIcon = when (diagnosticInfo?.status) {
        AiCoreSupportStatus.AVAILABLE -> Icons.Rounded.CheckCircle
        AiCoreSupportStatus.DOWNLOADABLE,
        AiCoreSupportStatus.DOWNLOADING -> Icons.Rounded.Download
        else -> Icons.Rounded.Memory
    }

    LazyColumn(
        modifier = Modifier
            .widthIn(max = 680.dp)
            .fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(26.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("aicore_status_card")
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = badgeColors.first,
                            contentColor = badgeColors.second,
                            modifier = Modifier.size(48.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                if (isChecking) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(22.dp),
                                        strokeWidth = 2.5.dp,
                                        color = badgeColors.second
                                    )
                                } else {
                                    Icon(
                                        imageVector = statusIcon,
                                        contentDescription = null,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = diagnosticInfo?.headline ?: "Checking Android AICore...",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(Modifier.height(4.dp))
                            Surface(
                                shape = RoundedCornerShape(100.dp),
                                color = badgeColors.first,
                                contentColor = badgeColors.second
                            ) {
                                Text(
                                    text = statusBadgeText,
                                    style = MaterialTheme.typography.labelMedium,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }

                    Text(
                        text = diagnosticInfo?.summary
                            ?: "Querying Android AICore services for local Gemini Nano support...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    FilledTonalButton(
                        onClick = onRecheck,
                        enabled = !isChecking,
                        shapes = ButtonDefaults.shapes(),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("recheck_aicore_button")
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(if (isChecking) "Checking..." else "Re-check AICore Support")
                    }
                }
            }
        }

        item {
            SettingsGroupSection(title = "Environment Details") {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    SettingsInfoRow(
                        title = "Device Hardware",
                        subtitle = diagnosticInfo?.deviceModel ?: Build.MODEL.orEmpty().ifBlank { "Android Device" },
                        icon = Icons.Rounded.Smartphone,
                        iconContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        iconTint = MaterialTheme.colorScheme.onPrimaryContainer,
                        position = SegmentPosition.TOP
                    )
                    SettingsInfoRow(
                        title = "Operating System",
                        subtitle = diagnosticInfo?.androidVersionLabel
                            ?: "Android ${Build.VERSION.RELEASE ?: Build.VERSION.SDK_INT} (API ${Build.VERSION.SDK_INT})",
                        icon = Icons.Rounded.Info,
                        iconContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                        iconTint = MaterialTheme.colorScheme.onSecondaryContainer,
                        position = SegmentPosition.MIDDLE
                    )
                    SettingsInfoRow(
                        title = "Local Rule Parser",
                        subtitle = "Always ready — parses #projects, dates, deadlines, and durations offline",
                        icon = Icons.Rounded.Bolt,
                        iconContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
                        iconTint = MaterialTheme.colorScheme.onTertiaryContainer,
                        position = SegmentPosition.BOTTOM
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsGroupSection(
    title: String,
    content: @Composable () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 12.dp)
        )
        content()
    }
}

@Composable
private fun SettingsProfileRow(
    initials: String,
    photoUrl: String?,
    displayName: String,
    email: String,
    position: SegmentPosition
) {
    Surface(
        shape = segmentShape(position),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            GoogleProfileAvatar(
                photoUrl = photoUrl,
                initials = initials,
                size = 44.dp,
                contentDescription = "$displayName profile photo",
                modifier = Modifier.testTag("settings_profile_avatar")
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = displayName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = email,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.tertiaryContainer,
                contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                modifier = Modifier.size(32.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.CloudDone,
                        contentDescription = "Cloud sync enabled",
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsNavigationRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    iconContainerColor: Color,
    iconTint: Color,
    position: SegmentPosition,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = segmentShape(position)
    Surface(
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            SettingsCircularIcon(
                icon = icon,
                containerColor = iconContainerColor,
                iconTint = iconTint
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SettingsActionRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    iconContainerColor: Color,
    iconTint: Color,
    titleColor: Color,
    position: SegmentPosition,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = segmentShape(position)
    Surface(
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            SettingsCircularIcon(
                icon = icon,
                containerColor = iconContainerColor,
                iconTint = iconTint
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Medium,
                    color = titleColor
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    iconContainerColor: Color,
    iconTint: Color,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    position: SegmentPosition,
    switchTag: String
) {
    val shape = segmentShape(position)
    Surface(
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .clickable { onCheckedChange(!checked) }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            SettingsCircularIcon(
                icon = icon,
                containerColor = iconContainerColor,
                iconTint = iconTint
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                modifier = Modifier.testTag(switchTag)
            )
        }
    }
}

@Composable
private fun <T> SettingsSegmentedChoiceRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    iconContainerColor: Color,
    iconTint: Color,
    options: List<T>,
    selected: T,
    labelFor: (T) -> String,
    onSelect: (T) -> Unit,
    position: SegmentPosition,
    rowTagPrefix: String
) {
    Surface(
        shape = segmentShape(position),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                SettingsCircularIcon(
                    icon = icon,
                    containerColor = iconContainerColor,
                    iconTint = iconTint
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                options.forEachIndexed { idx, item ->
                    val label = labelFor(item)
                    SegmentedButton(
                        selected = item == selected,
                        onClick = { onSelect(item) },
                        shape = SegmentedButtonDefaults.itemShape(index = idx, count = options.size),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("${rowTagPrefix}_${label.lowercase()}")
                    ) {
                        Text(label, maxLines = 1, softWrap = false)
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsColorPresetRow(
    selected: AppThemeColorPreset,
    onSelect: (AppThemeColorPreset) -> Unit,
    position: SegmentPosition
) {
    val rows = remember { AppThemeColorPreset.entries.chunked(3) }
    Surface(
        shape = segmentShape(position),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                SettingsCircularIcon(
                    icon = Icons.Rounded.Palette,
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    iconTint = MaterialTheme.colorScheme.onSecondaryContainer
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Color Palette",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Material You Dynamic or a fixed theme palette",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                rows.forEach { rowPresets ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowPresets.forEach { preset ->
                            val isSelected = preset == selected
                            val swatchColor = if (preset == AppThemeColorPreset.DYNAMIC) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                Color(preset.swatchHex)
                            }
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainer
                                },
                                contentColor = if (isSelected) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .then(
                                        if (isSelected) {
                                            Modifier.border(
                                                width = 1.5.dp,
                                                color = MaterialTheme.colorScheme.primary,
                                                shape = RoundedCornerShape(14.dp)
                                            )
                                        } else {
                                            Modifier
                                        }
                                    )
                                    .clickable { onSelect(preset) }
                                    .testTag("settings_color_preset_${preset.name.lowercase()}")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(horizontal = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(12.dp)
                                            .clip(CircleShape)
                                            .background(swatchColor)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = preset.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsInfoRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    iconContainerColor: Color,
    iconTint: Color,
    position: SegmentPosition
) {
    Surface(
        shape = segmentShape(position),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            SettingsCircularIcon(
                icon = icon,
                containerColor = iconContainerColor,
                iconTint = iconTint
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun StepperSettingRow(
    title: String,
    subtitle: String,
    valueLabel: String,
    icon: ImageVector,
    iconContainerColor: Color,
    iconTint: Color,
    canDecrement: Boolean,
    canIncrement: Boolean,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    position: SegmentPosition,
    minusTag: String,
    plusTag: String
) {
    Surface(
        shape = segmentShape(position),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SettingsCircularIcon(
                icon = icon,
                containerColor = iconContainerColor,
                iconTint = iconTint
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilledTonalIconButton(
                    onClick = onDecrement,
                    enabled = canDecrement,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag(minusTag)
                ) {
                    Icon(Icons.Rounded.Remove, contentDescription = "Decrease $title")
                }
                Text(
                    text = valueLabel,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.widthIn(min = 38.dp)
                )
                FilledTonalIconButton(
                    onClick = onIncrement,
                    enabled = canIncrement,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag(plusTag)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Increase $title")
                }
            }
        }
    }
}

@Composable
private fun SettingsCircularIcon(
    icon: ImageVector,
    containerColor: Color,
    iconTint: Color
) {
    Surface(
        shape = CircleShape,
        color = containerColor,
        contentColor = iconTint,
        modifier = Modifier.size(42.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(21.dp)
            )
        }
    }
}

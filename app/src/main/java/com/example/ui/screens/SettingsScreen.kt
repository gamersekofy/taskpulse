package com.example.ui.screens

import android.os.Build
import androidx.activity.BackEventCompat
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.BrightnessHigh
import androidx.compose.material.icons.rounded.Celebration
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Flare
import androidx.compose.material.icons.rounded.FormatSize
import androidx.compose.material.icons.rounded.Gradient
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Nfc
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.TipsAndUpdates
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material.icons.rounded.ViewInAr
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.liveupdates.FocusDndController
import com.example.nfc.NfcHardwareStatus
import com.example.nfc.queryNfcHardwareStatus
import com.example.nlp.AiCoreDiagnosticInfo
import com.example.nlp.AiCoreSupportStatus
import com.example.nlp.AiCoreTaskEnhancer
import com.example.settings.AppFontSizePreset
import com.example.settings.AppThemeColorPreset
import com.example.settings.AppThemeMode
import com.example.settings.NfcRippleOrigin
import com.example.settings.SpotlightBeamStyle
import com.example.settings.UiDensityMode
import com.example.settings.UserPreferences
import com.example.shared.SharedTaskDeletionEffect
import com.example.ui.components.GoogleProfileAvatar
import com.example.ui.components.HdrDisplayCapability
import com.example.ui.components.NfcRippleOriginPreviewCard
import com.example.ui.components.RegisterWindowEscapeHandler
import com.example.ui.components.SpotlightBeamPreviewCard
import com.example.ui.components.TaskDeletionEffectPreviewCard
import com.example.ui.components.isLiquidGlassSupported
import com.example.ui.components.isOpticalShaderSupported
import com.example.ui.components.isWindowBlurSupported
import com.example.ui.components.queryHdrDisplayCapability
import com.example.ui.components.rememberCrossWindowBlurEnabled
import com.example.ui.components.rememberExpressiveHaptics
import com.example.ui.components.rememberReducedMotion
import com.example.ui.theme.ExpressiveCloverShape
import com.example.ui.theme.ExpressiveCookieShape
import kotlinx.coroutines.CancellationException

internal enum class SettingsCategory(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val testTag: String
) {
    APPEARANCE(
        title = "Appearance",
        subtitle = "Theme, colors, text size & layout",
        icon = Icons.Rounded.Palette,
        testTag = "settings_category_appearance"
    ),
    FOCUS_SCHEDULING(
        title = "Focus & Scheduling",
        subtitle = "Timer defaults, overdue tasks & haptics",
        icon = Icons.Rounded.Timer,
        testTag = "settings_category_focus"
    ),
    LIVE_UPDATES(
        title = "Live Updates & Alerts",
        subtitle = "Live timer & phase alerts",
        icon = Icons.Rounded.NotificationsActive,
        testTag = "settings_category_live_updates"
    ),
    SMART_CAPTURE_AI(
        title = "Quick Add & AI",
        subtitle = "Quick add button, suggestions & on-device AI",
        icon = Icons.Rounded.AutoAwesome,
        testTag = "settings_category_smart_capture"
    ),
    ACCOUNT_SYNC(
        title = "Account & Sync",
        subtitle = "Google account & cloud sync",
        icon = Icons.Rounded.AccountCircle,
        testTag = "settings_category_account"
    )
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
    onSetWorkloadSuggestionsEnabled: (Boolean) -> Unit = {},
    onSetAiCoreSuggestionsEnabled: (Boolean) -> Unit = {},
    onSetLiveUpdateAlertsEnabled: (Boolean) -> Unit,
    onSetThemeMode: (AppThemeMode) -> Unit = {},
    onSetThemeColorPreset: (AppThemeColorPreset) -> Unit = {},
    onSetSpacingDensity: (UiDensityMode) -> Unit = {},
    onSetGroupedListCards: (Boolean) -> Unit = {},
    onSetFloatingNavBarBlur: (Boolean) -> Unit = {},
    onSetMediaPlayerDetailView: (Boolean) -> Unit = {},
    onSetAuroraBackdropEnabled: (Boolean) -> Unit = {},
    onSetConfettiAndSparksEnabled: (Boolean) -> Unit = {},
    onSetGlowProgressRingsEnabled: (Boolean) -> Unit = {},
    onSetShimmerLoadingEnabled: (Boolean) -> Unit = {},
    onSetCardTilt3dEnabled: (Boolean) -> Unit = {},
    onSetSpotlightBeamStyle: (SpotlightBeamStyle) -> Unit = {},
    onSetHdrEffectsEnabled: (Boolean) -> Unit = {},
    onSetNfcRippleOrigin: (NfcRippleOrigin) -> Unit = {},
    onSetLiquidGlassEdgesEnabled: (Boolean) -> Unit = {},
    onSetIridescentFoilEnabled: (Boolean) -> Unit = {},
    onSetTaskDeletionEffect: (SharedTaskDeletionEffect) -> Unit = {},
    onSetBreathingFocusOrbEnabled: (Boolean) -> Unit = {},
    onSetWindowBackdropBlurEnabled: (Boolean) -> Unit = {},
    onOpenNfcTags: () -> Unit = {},
    nfcTagCount: Int = 0,
    nfcStatusOverride: NfcHardwareStatus? = null,
    hdrCapabilityOverride: HdrDisplayCapability? = null,
    onSetFontSizePreset: (AppFontSizePreset) -> Unit = {},
    onSetUseQuickCaptureFab: (Boolean) -> Unit = {},
    onRequestNotificationPermission: () -> Unit,
    onOpenLiveUpdateSettings: () -> Unit,
    onSignOut: () -> Unit,
    checkAiCoreSupport: suspend () -> AiCoreDiagnosticInfo = { AiCoreTaskEnhancer.checkAiCoreSupport() },
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val haptics = rememberExpressiveHaptics()
    val reducedMotion = rememberReducedMotion()
    var selectedCategory by rememberSaveable { mutableStateOf(SettingsCategory.APPEARANCE) }
    var phoneOpenCategory by rememberSaveable { mutableStateOf<SettingsCategory?>(null) }

    var queriedNfcStatus by remember(context) { mutableStateOf(queryNfcHardwareStatus(context)) }
    val nfcStatus = nfcStatusOverride ?: queriedNfcStatus
    var queriedHdrCapability by remember(context) { mutableStateOf(queryHdrDisplayCapability(context)) }
    val hdrCapability = hdrCapabilityOverride ?: queriedHdrCapability
    var hasDndPolicyAccess by remember(context) {
        mutableStateOf(FocusDndController.hasNotificationPolicyAccess(context))
    }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                queriedNfcStatus = queryNfcHardwareStatus(context)
                queriedHdrCapability = queryHdrDisplayCapability(context)
                hasDndPolicyAccess = FocusDndController.hasNotificationPolicyAccess(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    var aiCoreInfo by remember { mutableStateOf<AiCoreDiagnosticInfo?>(null) }
    var isCheckingAiCore by remember { mutableStateOf(false) }
    var recheckNonce by remember { mutableIntStateOf(0) }

    LaunchedEffect(recheckNonce) {
        isCheckingAiCore = true
        aiCoreInfo = checkAiCoreSupport()
        isCheckingAiCore = false
    }

    val backProgress = remember { Animatable(0f) }
    var backSwipeEdge by remember { mutableIntStateOf(BackEventCompat.EDGE_LEFT) }
    val detailSlide = remember { Animatable(if (phoneOpenCategory != null) 1f else 0f) }
    var lastPhoneCategory by remember { mutableStateOf(phoneOpenCategory) }

    LaunchedEffect(phoneOpenCategory) {
        if (phoneOpenCategory != null) {
            lastPhoneCategory = phoneOpenCategory
            detailSlide.animateTo(
                1f,
                animationSpec = tween(durationMillis = 260)
            )
        } else {
            try {
                detailSlide.animateTo(
                    0f,
                    animationSpec = tween(durationMillis = 220)
                )
            } finally {
                detailSlide.snapTo(0f)
            }
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isTwoPane = maxWidth >= 720.dp
        val inPhoneSubCategory = !isTwoPane && phoneOpenCategory != null

        RegisterWindowEscapeHandler(
            onDismiss = {
                haptics.select()
                if (inPhoneSubCategory) {
                    phoneOpenCategory = null
                } else {
                    onClose()
                }
            }
        )

        PredictiveBackHandler { progressFlow ->
            try {
                progressFlow.collect { event ->
                    backSwipeEdge = event.swipeEdge
                    backProgress.snapTo(event.progress.coerceIn(0f, 1f))
                }
                haptics.select()
                if (inPhoneSubCategory) {
                    val remaining = (1f - backProgress.value).coerceIn(0f, 1f)
                    detailSlide.snapTo(remaining)
                    phoneOpenCategory = null
                    backProgress.snapTo(0f)
                } else {
                    backProgress.snapTo(0f)
                    onClose()
                }
            } catch (_: CancellationException) {
                try {
                    backProgress.animateTo(0f, animationSpec = spring(dampingRatio = 0.85f, stiffness = 420f))
                } finally {
                    backProgress.snapTo(0f)
                }
            }
        }

        val rootBackP = if (inPhoneSubCategory) 0f else backProgress.value
        val detailBackP = if (inPhoneSubCategory) backProgress.value else 0f
        val edgeDir = if (backSwipeEdge == BackEventCompat.EDGE_RIGHT) -1f else 1f

        Scaffold(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val scale = 1f - 0.08f * rootBackP
                    scaleX = scale
                    scaleY = scale
                    translationX = size.width * 0.07f * rootBackP * edgeDir
                    alpha = 1f
                    shape = RoundedCornerShape((28f * rootBackP).dp)
                    clip = rootBackP > 0.001f
                },
            containerColor = MaterialTheme.colorScheme.background,
            contentColor = MaterialTheme.colorScheme.onBackground,
            contentWindowInsets = if (isTwoPane) WindowInsets.safeDrawing else WindowInsets(0, 0, 0, 0),
            topBar = {
                if (isTwoPane) {
                    TopAppBar(
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.background,
                            navigationIconContentColor = MaterialTheme.colorScheme.onBackground,
                            titleContentColor = MaterialTheme.colorScheme.onBackground
                        ),
                        navigationIcon = {
                            IconButton(
                                onClick = {
                                    haptics.select()
                                    onClose()
                                },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("settings_back_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = "Back to TaskPulse"
                                )
                            }
                        },
                        title = {
                            Text(
                                text = "Settings",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    )
                }
            }
        ) { innerPadding ->
            val categorySummaries = remember(
                preferences,
                hasNotificationPermission,
                canPostPromotedLiveUpdates,
                aiCoreInfo,
                isCheckingAiCore,
                userDisplayName,
                userEmail
            ) {
                buildCategorySummaries(
                    preferences = preferences,
                    hasNotificationPermission = hasNotificationPermission,
                    canPostPromotedLiveUpdates = canPostPromotedLiveUpdates,
                    aiCoreInfo = aiCoreInfo,
                    isCheckingAiCore = isCheckingAiCore,
                    userDisplayName = userDisplayName,
                    userEmail = userEmail
                )
            }

            if (isTwoPane) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .padding(horizontal = 24.dp, vertical = 8.dp)
                        .testTag("settings_two_pane_layout"),
                    horizontalArrangement = Arrangement.spacedBy(24.dp)
                ) {
                    // Left Pane: Category Rail
                    Surface(
                        shape = RoundedCornerShape(28.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier
                            .width(304.dp)
                            .fillMaxHeight()
                            .padding(bottom = 16.dp)
                            .testTag("settings_category_rail")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Categories",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                            SettingsCategory.entries.forEach { category ->
                                val isSelected = category == selectedCategory
                                SettingsRailItem(
                                    category = category,
                                    summary = categorySummaries[category].orEmpty(),
                                    selected = isSelected,
                                    onClick = {
                                        haptics.select()
                                        selectedCategory = category
                                    }
                                )
                            }
                            if (nfcStatus.hasHardware) {
                                Spacer(modifier = Modifier.height(6.dp))
                                SettingsNavigationRow(
                                    title = "NFC tags",
                                    subtitle = when {
                                        !nfcStatus.isEnabled -> "NFC is off"
                                        nfcTagCount == 1 -> "1 saved tag"
                                        nfcTagCount > 1 -> "$nfcTagCount saved tags"
                                        else -> "Tap to write a tag"
                                    },
                                    icon = Icons.Rounded.Nfc,
                                    iconContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    iconTint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    position = SegmentPosition.SINGLE,
                                    onClick = {
                                        haptics.select()
                                        onOpenNfcTags()
                                    },
                                    modifier = Modifier.testTag("settings_nfc_tags_row")
                                )
                            }
                        }
                    }

                    // Right Pane: Selected Category Detail View
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .testTag("settings_detail_pane"),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        AnimatedContent(
                            targetState = selectedCategory,
                            transitionSpec = { fadeIn(tween(150)) togetherWith fadeOut(tween(120)) },
                            label = "tablet_settings_detail"
                        ) { activeCategory ->
                            SettingsCategoryDetailView(
                                category = activeCategory,
                                showHeader = true,
                                userDisplayName = userDisplayName,
                                userEmail = userEmail,
                                userPhotoUrl = userPhotoUrl,
                                preferences = preferences,
                                hasNotificationPermission = hasNotificationPermission,
                                canPostPromotedLiveUpdates = canPostPromotedLiveUpdates,
                                aiCoreInfo = aiCoreInfo,
                                isCheckingAiCore = isCheckingAiCore,
                                onRecheckAiCore = {
                                    haptics.select()
                                    recheckNonce++
                                },
                                onSetDefaultWorkMinutes = onSetDefaultWorkMinutes,
                                onSetDefaultBreakMinutes = onSetDefaultBreakMinutes,
                                onSetDefaultWorkPeriods = onSetDefaultWorkPeriods,
                                onResetFocusDefaults = onResetFocusDefaults,
                                onSetHapticsEnabled = onSetHapticsEnabled,
                                onSetKeepOverdueOnOriginalDate = onSetKeepOverdueOnOriginalDate,
                                onSetHideOverdueInFocusSwitcher = onSetHideOverdueInFocusSwitcher,
                                onSetSmartCaptureAiEnabled = onSetSmartCaptureAiEnabled,
                                onSetWorkloadSuggestionsEnabled = onSetWorkloadSuggestionsEnabled,
                                onSetAiCoreSuggestionsEnabled = onSetAiCoreSuggestionsEnabled,
                                onSetLiveUpdateAlertsEnabled = onSetLiveUpdateAlertsEnabled,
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
                                onSetGroupedListCards = onSetGroupedListCards,
                                onSetFloatingNavBarBlur = onSetFloatingNavBarBlur,
                                onSetMediaPlayerDetailView = onSetMediaPlayerDetailView,
                                onSetAuroraBackdropEnabled = onSetAuroraBackdropEnabled,
                                onSetConfettiAndSparksEnabled = onSetConfettiAndSparksEnabled,
                                onSetGlowProgressRingsEnabled = onSetGlowProgressRingsEnabled,
                                onSetShimmerLoadingEnabled = onSetShimmerLoadingEnabled,
                                onSetCardTilt3dEnabled = onSetCardTilt3dEnabled,
                                onSetSpotlightBeamStyle = {
                                    haptics.select()
                                    onSetSpotlightBeamStyle(it)
                                },
                                onSetHdrEffectsEnabled = onSetHdrEffectsEnabled,
                                onSetNfcRippleOrigin = {
                                    haptics.select()
                                    onSetNfcRippleOrigin(it)
                                },
                                onSetLiquidGlassEdgesEnabled = onSetLiquidGlassEdgesEnabled,
                                onSetIridescentFoilEnabled = onSetIridescentFoilEnabled,
                                onSetTaskDeletionEffect = {
                                    haptics.select()
                                    onSetTaskDeletionEffect(it)
                                },
                                onSetBreathingFocusOrbEnabled = onSetBreathingFocusOrbEnabled,
                                onSetWindowBackdropBlurEnabled = onSetWindowBackdropBlurEnabled,
                                nfcStatus = nfcStatus,
                                hdrCapability = hdrCapability,
                                hasDndPolicyAccess = hasDndPolicyAccess,
                                reducedMotion = reducedMotion,
                                onOpenDndSettings = {
                                    haptics.select()
                                    runCatching {
                                        context.startActivity(FocusDndController.createPolicyAccessSettingsIntent())
                                    }
                                },
                                onSetFontSizePreset = {
                                    haptics.select()
                                    onSetFontSizePreset(it)
                                },
                                onSetUseQuickCaptureFab = onSetUseQuickCaptureFab,
                                onRequestNotificationPermission = onRequestNotificationPermission,
                                onOpenLiveUpdateSettings = onOpenLiveUpdateSettings,
                                onSignOut = {
                                    haptics.reject()
                                    onSignOut()
                                }
                            )
                        }
                    }
                }
            } else {
                // Single-Pane Phone Mode: Layered Hub + Category Detail for true predictive back
                val slide = detailSlide.value
                val showHub = phoneOpenCategory == null || detailBackP > 0.001f || slide < 0.999f
                val activeCat = phoneOpenCategory ?: lastPhoneCategory
                val showDetail = activeCat != null && (phoneOpenCategory != null || slide > 0.001f)
                val revealP = (1f - slide + detailBackP).coerceIn(0f, 1f)

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background)
                ) {
                    if (showHub) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    if (showDetail) {
                                        val s = 0.94f + 0.06f * revealP
                                        scaleX = s
                                        scaleY = s
                                        translationX = -size.width * 0.04f * (1f - revealP)
                                    }
                                }
                        ) {
                            TopAppBar(
                                colors = TopAppBarDefaults.topAppBarColors(
                                    containerColor = MaterialTheme.colorScheme.background,
                                    navigationIconContentColor = MaterialTheme.colorScheme.onBackground,
                                    titleContentColor = MaterialTheme.colorScheme.onBackground
                                ),
                                navigationIcon = {
                                    IconButton(
                                        onClick = {
                                            haptics.select()
                                            onClose()
                                        },
                                        modifier = Modifier
                                            .size(48.dp)
                                            .testTag(
                                                if (phoneOpenCategory == null) "settings_back_button"
                                                else "settings_hub_back_button"
                                            )
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                            contentDescription = "Back to TaskPulse"
                                        )
                                    }
                                },
                                title = {}
                            )
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .navigationBarsPadding(),
                                contentAlignment = Alignment.TopCenter
                            ) {
                                PhoneSettingsHubList(
                                    categorySummaries = categorySummaries,
                                    nfcStatus = nfcStatus,
                                    nfcTagCount = nfcTagCount,
                                    onOpenNfcTags = {
                                        haptics.select()
                                        onOpenNfcTags()
                                    },
                                    onSelectCategory = { cat ->
                                        haptics.select()
                                        lastPhoneCategory = cat
                                        phoneOpenCategory = cat
                                        selectedCategory = cat
                                    }
                                )
                            }
                        }

                        if (showDetail) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color.Black.copy(alpha = 0.28f * (1f - revealP)))
                            )
                        }
                    }

                    if (showDetail && activeCat != null) {
                        val isDraggingBack = detailBackP > 0.001f
                        val cornerDp = if (isDraggingBack) (28f * detailBackP).dp else 0.dp
                        Surface(
                            color = MaterialTheme.colorScheme.background,
                            contentColor = MaterialTheme.colorScheme.onBackground,
                            shadowElevation = if (isDraggingBack || slide < 0.999f) 12.dp else 0.dp,
                            shape = RoundedCornerShape(cornerDp),
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    val baseTx = size.width * (1f - slide)
                                    val dragTx = if (isDraggingBack) {
                                        size.width * 0.16f * detailBackP * edgeDir
                                    } else {
                                        0f
                                    }
                                    val s = if (isDraggingBack) 1f - 0.07f * detailBackP else 1f
                                    scaleX = s
                                    scaleY = s
                                    translationX = baseTx + dragTx
                                    alpha = 1f
                                    shape = RoundedCornerShape(cornerDp)
                                    clip = isDraggingBack
                                }
                        ) {
                            Column(modifier = Modifier.fillMaxSize()) {
                                TopAppBar(
                                    colors = TopAppBarDefaults.topAppBarColors(
                                        containerColor = MaterialTheme.colorScheme.background,
                                        navigationIconContentColor = MaterialTheme.colorScheme.onBackground,
                                        titleContentColor = MaterialTheme.colorScheme.onBackground
                                    ),
                                    navigationIcon = {
                                        IconButton(
                                            onClick = {
                                                haptics.select()
                                                phoneOpenCategory = null
                                            },
                                            modifier = Modifier
                                                .size(48.dp)
                                                .testTag("settings_back_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                                contentDescription = "Back to Settings"
                                            )
                                        }
                                    },
                                    title = {
                                        Text(
                                            text = activeCat.title,
                                            style = MaterialTheme.typography.titleLarge,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                )
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth()
                                        .navigationBarsPadding(),
                                    contentAlignment = Alignment.TopCenter
                                ) {
                                    SettingsCategoryDetailView(
                                        category = activeCat,
                                        showHeader = false,
                                        userDisplayName = userDisplayName,
                                        userEmail = userEmail,
                                        userPhotoUrl = userPhotoUrl,
                                        preferences = preferences,
                                        hasNotificationPermission = hasNotificationPermission,
                                        canPostPromotedLiveUpdates = canPostPromotedLiveUpdates,
                                        aiCoreInfo = aiCoreInfo,
                                        isCheckingAiCore = isCheckingAiCore,
                                        onRecheckAiCore = {
                                            haptics.select()
                                            recheckNonce++
                                        },
                                        onSetDefaultWorkMinutes = onSetDefaultWorkMinutes,
                                        onSetDefaultBreakMinutes = onSetDefaultBreakMinutes,
                                        onSetDefaultWorkPeriods = onSetDefaultWorkPeriods,
                                        onResetFocusDefaults = onResetFocusDefaults,
                                        onSetHapticsEnabled = onSetHapticsEnabled,
                                        onSetKeepOverdueOnOriginalDate = onSetKeepOverdueOnOriginalDate,
                                        onSetHideOverdueInFocusSwitcher = onSetHideOverdueInFocusSwitcher,
                                        onSetSmartCaptureAiEnabled = onSetSmartCaptureAiEnabled,
                                        onSetWorkloadSuggestionsEnabled = onSetWorkloadSuggestionsEnabled,
                                        onSetAiCoreSuggestionsEnabled = onSetAiCoreSuggestionsEnabled,
                                        onSetLiveUpdateAlertsEnabled = onSetLiveUpdateAlertsEnabled,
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
                                        onSetGroupedListCards = onSetGroupedListCards,
                                        onSetFloatingNavBarBlur = onSetFloatingNavBarBlur,
                                        onSetMediaPlayerDetailView = onSetMediaPlayerDetailView,
                                        onSetAuroraBackdropEnabled = onSetAuroraBackdropEnabled,
                                        onSetConfettiAndSparksEnabled = onSetConfettiAndSparksEnabled,
                                        onSetGlowProgressRingsEnabled = onSetGlowProgressRingsEnabled,
                                        onSetShimmerLoadingEnabled = onSetShimmerLoadingEnabled,
                                        onSetCardTilt3dEnabled = onSetCardTilt3dEnabled,
                                        onSetSpotlightBeamStyle = {
                                            haptics.select()
                                            onSetSpotlightBeamStyle(it)
                                        },
                                        onSetHdrEffectsEnabled = onSetHdrEffectsEnabled,
                                        onSetNfcRippleOrigin = {
                                            haptics.select()
                                            onSetNfcRippleOrigin(it)
                                        },
                                        onSetLiquidGlassEdgesEnabled = onSetLiquidGlassEdgesEnabled,
                                        onSetIridescentFoilEnabled = onSetIridescentFoilEnabled,
                                        onSetTaskDeletionEffect = {
                                            haptics.select()
                                            onSetTaskDeletionEffect(it)
                                        },
                                        onSetBreathingFocusOrbEnabled = onSetBreathingFocusOrbEnabled,
                                        onSetWindowBackdropBlurEnabled = onSetWindowBackdropBlurEnabled,
                                        nfcStatus = nfcStatus,
                                        hdrCapability = hdrCapability,
                                        hasDndPolicyAccess = hasDndPolicyAccess,
                                        reducedMotion = reducedMotion,
                                        onOpenDndSettings = {
                                            haptics.select()
                                            runCatching {
                                                context.startActivity(FocusDndController.createPolicyAccessSettingsIntent())
                                            }
                                        },
                                        onSetFontSizePreset = {
                                            haptics.select()
                                            onSetFontSizePreset(it)
                                        },
                                        onSetUseQuickCaptureFab = onSetUseQuickCaptureFab,
                                        onRequestNotificationPermission = onRequestNotificationPermission,
                                        onOpenLiveUpdateSettings = onOpenLiveUpdateSettings,
                                        onSignOut = {
                                            haptics.reject()
                                            onSignOut()
                                        }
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

private fun buildCategorySummaries(
    preferences: UserPreferences,
    hasNotificationPermission: Boolean,
    canPostPromotedLiveUpdates: Boolean,
    aiCoreInfo: AiCoreDiagnosticInfo?,
    isCheckingAiCore: Boolean,
    userDisplayName: String?,
    userEmail: String?
): Map<SettingsCategory, String> {
    val appearance = "${preferences.themeMode.label} • ${preferences.themeColorPreset.label} • ${preferences.fontSizePreset.label}"
    val focus = "${preferences.defaultWorkPeriods}×${preferences.defaultWorkMinutes}m work • ${preferences.defaultBreakMinutes}m break"
    val live = when {
        !hasNotificationPermission -> "Permission needed"
        Build.VERSION.SDK_INT >= 36 && canPostPromotedLiveUpdates -> "Live timer pinned"
        preferences.liveUpdateAlertsEnabled -> "Live timer & alerts on"
        else -> "Live timer on"
    }
    val smartCapture = when {
        !preferences.workloadSuggestionsEnabled -> "Suggestions off"
        preferences.aiCoreSuggestionsEnabled -> "On-device AI"
        else -> "Standard suggestions"
    } + if (!preferences.useQuickCaptureFab) " • Full editor" else ""
    val aiSuffix = if (isCheckingAiCore) " • Checking…" else aiCoreInfo?.status?.let {
        if (it == AiCoreSupportStatus.AVAILABLE) " • Ready" else ""
    }.orEmpty()
    val account = userDisplayName?.takeIf { it.isNotBlank() }
        ?: userEmail?.takeIf { it.isNotBlank() }
        ?: "Signed in"

    return mapOf(
        SettingsCategory.APPEARANCE to appearance,
        SettingsCategory.FOCUS_SCHEDULING to focus,
        SettingsCategory.LIVE_UPDATES to live,
        SettingsCategory.SMART_CAPTURE_AI to "$smartCapture$aiSuffix",
        SettingsCategory.ACCOUNT_SYNC to account
    )
}

@Composable
private fun SettingsRailItem(
    category: SettingsCategory,
    summary: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(18.dp)
    Surface(
        shape = shape,
        color = if (selected) {
            MaterialTheme.colorScheme.secondaryContainer
        } else {
            Color.Transparent
        },
        contentColor = if (selected) {
            MaterialTheme.colorScheme.onSecondaryContainer
        } else {
            MaterialTheme.colorScheme.onSurface
        },
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .clickable(onClick = onClick)
            .testTag(category.testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = if (selected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                },
                contentColor = if (selected) {
                    MaterialTheme.colorScheme.onPrimary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier.size(38.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = category.icon,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = category.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (selected) {
                        MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun PhoneSettingsHubList(
    categorySummaries: Map<SettingsCategory, String>,
    nfcStatus: NfcHardwareStatus,
    nfcTagCount: Int,
    onOpenNfcTags: () -> Unit,
    onSelectCategory: (SettingsCategory) -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .widthIn(max = 680.dp)
            .fillMaxSize()
            .testTag("settings_list"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        item {
            Text(
                text = "Settings",
                style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp)
            )
        }

        val entries = SettingsCategory.entries
        items(entries.size) { index ->
            val category = entries[index]
            val pos = when {
                entries.size == 1 -> SegmentPosition.SINGLE
                index == 0 -> SegmentPosition.TOP
                index == entries.lastIndex -> SegmentPosition.BOTTOM
                else -> SegmentPosition.MIDDLE
            }
            val (containerColor, tintColor) = when (category) {
                SettingsCategory.APPEARANCE ->
                    MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
                SettingsCategory.FOCUS_SCHEDULING ->
                    MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
                SettingsCategory.LIVE_UPDATES ->
                    MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
                SettingsCategory.SMART_CAPTURE_AI ->
                    MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
                SettingsCategory.ACCOUNT_SYNC ->
                    MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
            }
            val iconShape = when (category) {
                SettingsCategory.APPEARANCE -> CircleShape
                SettingsCategory.FOCUS_SCHEDULING -> RoundedCornerShape(14.dp)
                SettingsCategory.LIVE_UPDATES -> ExpressiveCloverShape
                SettingsCategory.SMART_CAPTURE_AI -> ExpressiveCookieShape
                SettingsCategory.ACCOUNT_SYNC -> CircleShape
            }
            SettingsNavigationRow(
                title = category.title,
                subtitle = categorySummaries[category] ?: category.subtitle,
                icon = category.icon,
                iconContainerColor = containerColor,
                iconTint = tintColor,
                iconShape = iconShape,
                position = pos,
                onClick = { onSelectCategory(category) },
                modifier = Modifier.testTag(category.testTag)
            )
        }

        if (nfcStatus.hasHardware) {
            item(key = "settings_nfc_tags_spacer") {
                Spacer(modifier = Modifier.height(14.dp))
            }
            item(key = "settings_nfc_tags_item") {
                SettingsNavigationRow(
                    title = "NFC tags",
                    subtitle = when {
                        !nfcStatus.isEnabled -> "NFC is turned off • Tap to manage"
                        nfcTagCount == 1 -> "1 saved tag • Tap to manage"
                        nfcTagCount > 1 -> "$nfcTagCount saved tags • Tap to manage"
                        else -> "Tap a tag to start focus or open a project"
                    },
                    icon = Icons.Rounded.Nfc,
                    iconContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                    iconTint = MaterialTheme.colorScheme.onSecondaryContainer,
                    iconShape = RoundedCornerShape(14.dp),
                    position = SegmentPosition.SINGLE,
                    onClick = onOpenNfcTags,
                    modifier = Modifier.testTag("settings_nfc_tags_row")
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SettingsCategoryDetailView(
    category: SettingsCategory,
    showHeader: Boolean,
    userDisplayName: String?,
    userEmail: String?,
    userPhotoUrl: String?,
    preferences: UserPreferences,
    hasNotificationPermission: Boolean,
    canPostPromotedLiveUpdates: Boolean,
    aiCoreInfo: AiCoreDiagnosticInfo?,
    isCheckingAiCore: Boolean,
    onRecheckAiCore: () -> Unit,
    onSetDefaultWorkMinutes: (Int) -> Unit,
    onSetDefaultBreakMinutes: (Int) -> Unit,
    onSetDefaultWorkPeriods: (Int) -> Unit,
    onResetFocusDefaults: () -> Unit,
    onSetHapticsEnabled: (Boolean) -> Unit,
    onSetKeepOverdueOnOriginalDate: (Boolean) -> Unit,
    onSetHideOverdueInFocusSwitcher: (Boolean) -> Unit,
    onSetSmartCaptureAiEnabled: (Boolean) -> Unit,
    onSetWorkloadSuggestionsEnabled: (Boolean) -> Unit,
    onSetAiCoreSuggestionsEnabled: (Boolean) -> Unit,
    onSetLiveUpdateAlertsEnabled: (Boolean) -> Unit,
    onSetThemeMode: (AppThemeMode) -> Unit,
    onSetThemeColorPreset: (AppThemeColorPreset) -> Unit,
    onSetSpacingDensity: (UiDensityMode) -> Unit,
    onSetGroupedListCards: (Boolean) -> Unit,
    onSetFloatingNavBarBlur: (Boolean) -> Unit,
    onSetMediaPlayerDetailView: (Boolean) -> Unit,
    onSetAuroraBackdropEnabled: (Boolean) -> Unit,
    onSetConfettiAndSparksEnabled: (Boolean) -> Unit,
    onSetGlowProgressRingsEnabled: (Boolean) -> Unit,
    onSetShimmerLoadingEnabled: (Boolean) -> Unit,
    onSetCardTilt3dEnabled: (Boolean) -> Unit,
    onSetSpotlightBeamStyle: (SpotlightBeamStyle) -> Unit,
    onSetHdrEffectsEnabled: (Boolean) -> Unit,
    onSetNfcRippleOrigin: (NfcRippleOrigin) -> Unit,
    onSetLiquidGlassEdgesEnabled: (Boolean) -> Unit,
    onSetIridescentFoilEnabled: (Boolean) -> Unit,
    onSetTaskDeletionEffect: (SharedTaskDeletionEffect) -> Unit,
    onSetBreathingFocusOrbEnabled: (Boolean) -> Unit,
    onSetWindowBackdropBlurEnabled: (Boolean) -> Unit,
    nfcStatus: NfcHardwareStatus,
    hdrCapability: HdrDisplayCapability,
    hasDndPolicyAccess: Boolean,
    reducedMotion: Boolean,
    onOpenDndSettings: () -> Unit,
    onSetFontSizePreset: (AppFontSizePreset) -> Unit,
    onSetUseQuickCaptureFab: (Boolean) -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onOpenLiveUpdateSettings: () -> Unit,
    onSignOut: () -> Unit
) {
    val haptics = rememberExpressiveHaptics()

    LazyColumn(
        modifier = Modifier
            .widthIn(max = 760.dp)
            .fillMaxSize()
            .testTag("settings_detail_list"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        if (showHeader) {
            item {
                Column(
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = category.title,
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = category.subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        when (category) {
            SettingsCategory.APPEARANCE -> {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        SettingsSegmentedChoiceRow(
                            title = "Theme",
                            subtitle = "Light, dark, or match device",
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
                            subtitle = "Adjust text size across the app",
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
                                "Tighter spacing for lists"
                            } else {
                                "Roomy spacing (default)"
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
                            title = "Grouped List Cards",
                            subtitle = "Connect adjacent task cards with rounded outer corners",
                            icon = Icons.Rounded.ViewStream,
                            iconContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            iconTint = MaterialTheme.colorScheme.onPrimaryContainer,
                            checked = preferences.groupedListCards,
                            onCheckedChange = onSetGroupedListCards,
                            position = SegmentPosition.MIDDLE,
                            switchTag = "settings_connected_cards_switch"
                        )
                        val supportsBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
                        SettingsToggleRow(
                            title = "Floating bar blur",
                            subtitle = if (supportsBlur) {
                                "Replace the shadow under the bottom bar with a soft blur"
                            } else {
                                "Requires Android 12 or later"
                            },
                            icon = Icons.Rounded.BlurOn,
                            iconContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                            iconTint = MaterialTheme.colorScheme.onSecondaryContainer,
                            checked = supportsBlur && preferences.floatingNavBarBlur,
                            onCheckedChange = onSetFloatingNavBarBlur,
                            enabled = supportsBlur,
                            position = SegmentPosition.MIDDLE,
                            switchTag = "settings_floating_nav_blur_switch"
                        )
                        SettingsToggleRow(
                            title = "Media-player task view",
                            subtitle = "Experimental wallet-tinted player with controls in task details",
                            icon = Icons.Rounded.PlayCircle,
                            iconContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
                            iconTint = MaterialTheme.colorScheme.onTertiaryContainer,
                            checked = preferences.mediaPlayerDetailView,
                            onCheckedChange = onSetMediaPlayerDetailView,
                            position = SegmentPosition.BOTTOM,
                            switchTag = "settings_media_player_detail_switch"
                        )
                    }
                }
                item {
                    SettingsGroupSection(title = "Visual Effects") {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            SettingsToggleRow(
                                title = "Aurora backdrop",
                                subtitle = "Soft, shifting atmospheric mesh behind the workspace",
                                icon = Icons.Rounded.Gradient,
                                iconContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                iconTint = MaterialTheme.colorScheme.onPrimaryContainer,
                                checked = preferences.auroraBackdropEnabled,
                                onCheckedChange = onSetAuroraBackdropEnabled,
                                position = SegmentPosition.TOP,
                                switchTag = "settings_aurora_backdrop_switch"
                            )
                            SettingsToggleRow(
                                title = "Confetti & sparks",
                                subtitle = "3D confetti on milestones and ember sparks when deleting tasks",
                                icon = Icons.Rounded.Celebration,
                                iconContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                iconTint = MaterialTheme.colorScheme.onTertiaryContainer,
                                checked = preferences.confettiAndSparksEnabled,
                                onCheckedChange = onSetConfettiAndSparksEnabled,
                                position = SegmentPosition.MIDDLE,
                                switchTag = "settings_confetti_sparks_switch"
                            )
                            SettingsToggleRow(
                                title = "Glowing progress rings",
                                subtitle = "Layered optical glow and specular crest on progress rings",
                                icon = Icons.Rounded.Flare,
                                iconContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                iconTint = MaterialTheme.colorScheme.onSecondaryContainer,
                                checked = preferences.glowProgressRingsEnabled,
                                onCheckedChange = onSetGlowProgressRingsEnabled,
                                position = SegmentPosition.MIDDLE,
                                switchTag = "settings_glow_rings_switch"
                            )
                            SettingsToggleRow(
                                title = "Shimmer loading",
                                subtitle = "Synchronized glass sheen over loading placeholders",
                                icon = Icons.Rounded.AutoFixHigh,
                                iconContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                iconTint = MaterialTheme.colorScheme.onPrimaryContainer,
                                checked = preferences.shimmerLoadingEnabled,
                                onCheckedChange = onSetShimmerLoadingEnabled,
                                position = SegmentPosition.MIDDLE,
                                switchTag = "settings_shimmer_loading_switch"
                            )
                            SettingsToggleRow(
                                title = "3D card tilt",
                                subtitle = "Subtle perspective tilt and moving sheen on wallet cards",
                                icon = Icons.Rounded.ViewInAr,
                                iconContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                iconTint = MaterialTheme.colorScheme.onTertiaryContainer,
                                checked = preferences.cardTilt3dEnabled,
                                onCheckedChange = onSetCardTilt3dEnabled,
                                position = SegmentPosition.MIDDLE,
                                switchTag = "settings_card_tilt_switch"
                            )
                            val hdrSubtitle = when {
                                hdrCapability.isSupported && nfcStatus.hasHardware ->
                                    "Brighter highlights for spotlight, NFC ripple & sparks"
                                hdrCapability.isSupported ->
                                    "Brighter highlights for spotlight & deletion sparks"
                                else ->
                                    "This display doesn't report HDR support — standard glow is used"
                            }
                            SettingsToggleRow(
                                title = "HDR glow effects",
                                subtitle = hdrSubtitle,
                                icon = Icons.Rounded.BrightnessHigh,
                                iconContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                iconTint = MaterialTheme.colorScheme.onSecondaryContainer,
                                checked = preferences.hdrEffectsEnabled && hdrCapability.isSupported,
                                enabled = hdrCapability.isSupported,
                                onCheckedChange = onSetHdrEffectsEnabled,
                                position = SegmentPosition.BOTTOM,
                                switchTag = "settings_hdr_effects_switch"
                            )
                        }
                    }
                }
                item {
                    SettingsGroupSection(title = "Spotlight & Tap Effects") {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Surface(
                                shape = segmentShape(SegmentPosition.TOP),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            text = "Spotlight beam style",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Medium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "Choose how the ray of light looks when picking a random task",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        SpotlightBeamPreviewCard(
                                            style = SpotlightBeamStyle.BLINDING,
                                            selected = preferences.spotlightBeamStyle == SpotlightBeamStyle.BLINDING,
                                            reducedMotion = reducedMotion,
                                            onClick = { onSetSpotlightBeamStyle(SpotlightBeamStyle.BLINDING) },
                                            modifier = Modifier.weight(1f)
                                        )
                                        SpotlightBeamPreviewCard(
                                            style = SpotlightBeamStyle.SOFT,
                                            selected = preferences.spotlightBeamStyle == SpotlightBeamStyle.SOFT,
                                            reducedMotion = reducedMotion,
                                            onClick = { onSetSpotlightBeamStyle(SpotlightBeamStyle.SOFT) },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                            Surface(
                                shape = segmentShape(SegmentPosition.BOTTOM),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("settings_nfc_ripple_origin_section")
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            text = "NFC tap ripple origin",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Medium,
                                            color = MaterialTheme.colorScheme.onSurface.copy(
                                                alpha = if (nfcStatus.hasHardware) 1f else 0.55f
                                            )
                                        )
                                        Text(
                                            text = if (!nfcStatus.hasHardware) {
                                                "NFC is not supported on this device"
                                            } else {
                                                "Choose where the prismatic ripple erupts when you tap an NFC tag"
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    val coilAvailable = nfcStatus.hasHardware && nfcStatus.rawCoilPortraitUv != null
                                    val effectiveOrigin = if (preferences.nfcRippleOrigin == NfcRippleOrigin.NFC_COIL && coilAvailable) {
                                        NfcRippleOrigin.NFC_COIL
                                    } else {
                                        NfcRippleOrigin.TOP_EDGE
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        NfcRippleOriginPreviewCard(
                                            origin = NfcRippleOrigin.TOP_EDGE,
                                            selected = effectiveOrigin == NfcRippleOrigin.TOP_EDGE,
                                            enabled = nfcStatus.hasHardware,
                                            coilUv = null,
                                            reducedMotion = reducedMotion,
                                            subtitle = if (!nfcStatus.hasHardware) {
                                                "Unavailable"
                                            } else {
                                                "From top center"
                                            },
                                            onClick = { onSetNfcRippleOrigin(NfcRippleOrigin.TOP_EDGE) },
                                            modifier = Modifier.weight(1f)
                                        )
                                        NfcRippleOriginPreviewCard(
                                            origin = NfcRippleOrigin.NFC_COIL,
                                            selected = effectiveOrigin == NfcRippleOrigin.NFC_COIL,
                                            enabled = coilAvailable,
                                            coilUv = nfcStatus.rawCoilPortraitUv,
                                            reducedMotion = reducedMotion,
                                            subtitle = when {
                                                !nfcStatus.hasHardware -> "Unavailable"
                                                !coilAvailable -> "Coil location isn't reported by this device"
                                                else -> "From your NFC coil"
                                            },
                                            onClick = { onSetNfcRippleOrigin(NfcRippleOrigin.NFC_COIL) },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                item {
                    val liquidGlassSupported = remember { isLiquidGlassSupported() }
                    val opticalShaderSupported = remember { isOpticalShaderSupported() }
                    val windowBlurSupported = remember { isWindowBlurSupported() }
                    val crossWindowBlurLive = rememberCrossWindowBlurEnabled()

                    SettingsGroupSection(title = "Advanced Shaders & Glass") {
                        Column(
                            modifier = Modifier.testTag("settings_advanced_shaders_section"),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            SettingsToggleRow(
                                title = "Liquid glass edges",
                                subtitle = if (liquidGlassSupported) {
                                    "Refractive bevel on floating nav bar, FAB & sheets"
                                } else {
                                    "Requires Android 13 or later"
                                },
                                icon = Icons.Rounded.AutoFixHigh,
                                iconContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                iconTint = MaterialTheme.colorScheme.onPrimaryContainer,
                                checked = preferences.liquidGlassEdgesEnabled && liquidGlassSupported,
                                enabled = liquidGlassSupported,
                                onCheckedChange = onSetLiquidGlassEdgesEnabled,
                                position = SegmentPosition.TOP,
                                switchTag = "settings_liquid_glass_switch"
                            )
                            SettingsToggleRow(
                                title = "Iridescent foil sheen",
                                subtitle = if (opticalShaderSupported) {
                                    "Alternating pearlescent & prismatic sheen on Focus & wallet cards"
                                } else {
                                    "Layered gradient sheen on Focus & wallet cards"
                                },
                                icon = Icons.Rounded.AutoAwesome,
                                iconContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                iconTint = MaterialTheme.colorScheme.onTertiaryContainer,
                                checked = preferences.iridescentFoilEnabled,
                                enabled = true,
                                onCheckedChange = onSetIridescentFoilEnabled,
                                position = SegmentPosition.MIDDLE,
                                switchTag = "settings_iridescent_foil_switch"
                            )
                            SettingsToggleRow(
                                title = "Breathing focus orb",
                                subtitle = "Full-screen ambient SDR glow behind Focus timer",
                                icon = Icons.Rounded.Gradient,
                                iconContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                iconTint = MaterialTheme.colorScheme.onSecondaryContainer,
                                checked = preferences.breathingFocusOrbEnabled,
                                enabled = true,
                                onCheckedChange = onSetBreathingFocusOrbEnabled,
                                position = SegmentPosition.MIDDLE,
                                switchTag = "settings_breathing_orb_switch"
                            )
                            val windowBlurEnabled = windowBlurSupported && crossWindowBlurLive
                            val windowBlurSubtitle = when {
                                !windowBlurSupported -> "Requires Android 12 or later"
                                !crossWindowBlurLive -> "Turned off by system settings or Battery Saver"
                                else -> "True OS blur behind dialogs, sheets & Quick Add"
                            }
                            SettingsToggleRow(
                                title = "Window backdrop blur",
                                subtitle = windowBlurSubtitle,
                                icon = Icons.Rounded.BlurOn,
                                iconContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
                                checked = preferences.windowBackdropBlurEnabled && windowBlurEnabled,
                                enabled = windowBlurEnabled,
                                onCheckedChange = onSetWindowBackdropBlurEnabled,
                                position = SegmentPosition.MIDDLE,
                                switchTag = "settings_window_blur_switch"
                            )
                            Surface(
                                shape = segmentShape(SegmentPosition.BOTTOM),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("settings_task_deletion_effect_section")
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            text = "Task deletion effect",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Medium,
                                            color = MaterialTheme.colorScheme.onSurface.copy(
                                                alpha = if (preferences.confettiAndSparksEnabled) 1f else 0.55f
                                            )
                                        )
                                        Text(
                                            text = when {
                                                !preferences.confettiAndSparksEnabled ->
                                                    "Turn on Confetti & sparks above to enable deletion effects"
                                                !opticalShaderSupported ->
                                                    "Ember dissolve requires Android 13 or later"
                                                else ->
                                                    "Choose how deleted task cards vanish"
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    val sparksEnabled = preferences.confettiAndSparksEnabled
                                    val emberEnabled = sparksEnabled && opticalShaderSupported
                                    val effectiveDeletion = if (
                                        preferences.taskDeletionEffect == SharedTaskDeletionEffect.EMBER_DISSOLVE &&
                                        opticalShaderSupported
                                    ) {
                                        SharedTaskDeletionEffect.EMBER_DISSOLVE
                                    } else {
                                        SharedTaskDeletionEffect.SPARKS
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        TaskDeletionEffectPreviewCard(
                                            effect = SharedTaskDeletionEffect.SPARKS,
                                            selected = effectiveDeletion == SharedTaskDeletionEffect.SPARKS,
                                            enabled = sparksEnabled,
                                            subtitle = "Crisp radial burst",
                                            reducedMotion = reducedMotion,
                                            onClick = { onSetTaskDeletionEffect(SharedTaskDeletionEffect.SPARKS) },
                                            modifier = Modifier.weight(1f)
                                        )
                                        TaskDeletionEffectPreviewCard(
                                            effect = SharedTaskDeletionEffect.EMBER_DISSOLVE,
                                            selected = effectiveDeletion == SharedTaskDeletionEffect.EMBER_DISSOLVE,
                                            enabled = emberEnabled,
                                            subtitle = if (opticalShaderSupported) {
                                                "Molten ash burn"
                                            } else {
                                                "Android 13+"
                                            },
                                            reducedMotion = reducedMotion,
                                            onClick = { onSetTaskDeletionEffect(SharedTaskDeletionEffect.EMBER_DISSOLVE) },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            SettingsCategory.FOCUS_SCHEDULING -> {
                item {
                    SettingsGroupSection(title = "Default Pomodoro Plan") {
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
                }

                item {
                    val totalMinutes = preferences.defaultWorkPeriods * preferences.defaultWorkMinutes +
                        (preferences.defaultWorkPeriods - 1).coerceAtLeast(0) * preferences.defaultBreakMinutes
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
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

                item {
                    SettingsGroupSection(title = "Schedule & Feedback") {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            SettingsToggleRow(
                                title = "Keep overdue on original dates",
                                subtitle = "Show overdue items under past dates in Schedule",
                                icon = Icons.Rounded.History,
                                iconContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                iconTint = MaterialTheme.colorScheme.onTertiaryContainer,
                                checked = preferences.keepOverdueOnOriginalDate,
                                onCheckedChange = onSetKeepOverdueOnOriginalDate,
                                position = SegmentPosition.TOP,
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
                                position = SegmentPosition.MIDDLE,
                                switchTag = "settings_haptics_switch",
                                forceHapticWhenEnabling = true
                            )
                            SettingsNavigationRow(
                                title = "Focus Do Not Disturb",
                                subtitle = if (hasDndPolicyAccess) {
                                    "Allowed • Opt in per task to mute during work periods"
                                } else {
                                    "Tap to grant Do Not Disturb access for opted-in tasks"
                                },
                                icon = Icons.Rounded.DoNotDisturbOn,
                                iconContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                iconTint = MaterialTheme.colorScheme.onPrimaryContainer,
                                position = SegmentPosition.BOTTOM,
                                onClick = onOpenDndSettings,
                                modifier = Modifier.testTag("settings_focus_dnd_row")
                            )
                        }
                    }
                }
            }

            SettingsCategory.LIVE_UPDATES -> {
                val liveUpdatesSubtitle = when {
                    !hasNotificationPermission -> "Notifications off • Tap to allow"
                    Build.VERSION.SDK_INT >= 36 && canPostPromotedLiveUpdates -> "Live timer pinned on lock screen"
                    Build.VERSION.SDK_INT >= 36 -> "Tap to pin live timer on lock screen"
                    else -> "Live timer notifications on"
                }
                item {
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

            SettingsCategory.SMART_CAPTURE_AI -> {
                item {
                    SettingsGroupSection(title = "Quick add & suggestions") {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            SettingsToggleRow(
                                title = "Use full task form",
                                subtitle = "Replace Quick Add with the full New Work Item form",
                                icon = Icons.Rounded.EditNote,
                                iconContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                iconTint = MaterialTheme.colorScheme.onPrimaryContainer,
                                checked = !preferences.useQuickCaptureFab,
                                onCheckedChange = { useFullForm -> onSetUseQuickCaptureFab(!useFullForm) },
                                position = SegmentPosition.TOP,
                                switchTag = "settings_quick_capture_fab_switch"
                            )
                            SettingsToggleRow(
                                title = "Daily suggestions",
                                subtitle = "Show helpful picks on Today and Focus",
                                icon = Icons.Rounded.TipsAndUpdates,
                                iconContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                iconTint = MaterialTheme.colorScheme.onTertiaryContainer,
                                checked = preferences.workloadSuggestionsEnabled,
                                onCheckedChange = onSetWorkloadSuggestionsEnabled,
                                position = SegmentPosition.MIDDLE,
                                switchTag = "settings_workload_suggestions_switch"
                            )
                            val isAiUnsupported =
                                aiCoreInfo?.status == AiCoreSupportStatus.UNAVAILABLE ||
                                    aiCoreInfo?.status == AiCoreSupportStatus.UNSUPPORTED_ANDROID
                            val canUseAi = !isAiUnsupported
                            SettingsToggleRow(
                                title = "On-device AI",
                                subtitle = when {
                                    isAiUnsupported -> "Not supported on this device"
                                    preferences.workloadSuggestionsEnabled ->
                                        "Use on-device AI for suggestions when available"
                                    else -> "Turn on daily suggestions above first"
                                },
                                icon = Icons.Rounded.Psychology,
                                iconContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                iconTint = MaterialTheme.colorScheme.onSecondaryContainer,
                                checked = canUseAi && preferences.aiCoreSuggestionsEnabled,
                                onCheckedChange = onSetAiCoreSuggestionsEnabled,
                                enabled = canUseAi && preferences.workloadSuggestionsEnabled,
                                position = SegmentPosition.MIDDLE,
                                switchTag = "settings_aicore_suggestions_switch"
                            )
                            SettingsToggleRow(
                                title = "Smart task cleanup",
                                subtitle = if (isAiUnsupported) {
                                    "Not supported on this device"
                                } else {
                                    "Polish quick-added tasks on this device"
                                },
                                icon = Icons.Rounded.AutoAwesome,
                                iconContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                iconTint = MaterialTheme.colorScheme.onPrimaryContainer,
                                checked = canUseAi && preferences.smartCaptureAiEnabled,
                                onCheckedChange = onSetSmartCaptureAiEnabled,
                                enabled = canUseAi,
                                position = SegmentPosition.BOTTOM,
                                switchTag = "settings_smart_capture_switch"
                            )
                        }
                    }
                }

                item {
                    AiCoreStatusSection(
                        diagnosticInfo = aiCoreInfo,
                        isChecking = isCheckingAiCore,
                        onRecheck = onRecheckAiCore
                    )
                }
            }

            SettingsCategory.ACCOUNT_SYNC -> {
                val initials = (userDisplayName?.firstOrNull()
                    ?: userEmail?.firstOrNull()
                    ?: 'T').uppercaseChar().toString()
                item {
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
                            subtitle = "Clear local data and sign out of this device",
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
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AiCoreStatusSection(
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
        diagnosticInfo?.status == AiCoreSupportStatus.AVAILABLE -> "Ready"
        diagnosticInfo?.status == AiCoreSupportStatus.DOWNLOADABLE -> "Download available"
        diagnosticInfo?.status == AiCoreSupportStatus.DOWNLOADING -> "Downloading"
        diagnosticInfo?.status == AiCoreSupportStatus.UNSUPPORTED_ANDROID -> "Unavailable"
        else -> "Unavailable"
    }
    val statusIcon = when (diagnosticInfo?.status) {
        AiCoreSupportStatus.AVAILABLE -> Icons.Rounded.CheckCircle
        AiCoreSupportStatus.DOWNLOADABLE,
        AiCoreSupportStatus.DOWNLOADING -> Icons.Rounded.Download
        else -> Icons.Rounded.Memory
    }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        SettingsGroupSection(title = "On-device AI") {
            Surface(
                shape = RoundedCornerShape(26.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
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
                                text = diagnosticInfo?.headline ?: "Checking on-device AI…",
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
                            ?: "Checking whether this device supports on-device AI…",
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
                        Text(if (isChecking) "Checking…" else "Check again")
                    }
                }
            }
        }

        SettingsGroupSection(title = "Details") {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                SettingsInfoRow(
                    title = "Device",
                    subtitle = diagnosticInfo?.deviceModel ?: Build.MODEL.orEmpty().ifBlank { "Android Device" },
                    icon = Icons.Rounded.Smartphone,
                    iconContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    iconTint = MaterialTheme.colorScheme.onPrimaryContainer,
                    position = SegmentPosition.TOP
                )
                SettingsInfoRow(
                    title = "Android",
                    subtitle = diagnosticInfo?.androidVersionLabel
                        ?: "Android ${Build.VERSION.RELEASE ?: Build.VERSION.SDK_INT}",
                    icon = Icons.Rounded.Info,
                    iconContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                    iconTint = MaterialTheme.colorScheme.onSecondaryContainer,
                    position = SegmentPosition.MIDDLE
                )
                SettingsInfoRow(
                    title = "Offline parsing",
                    subtitle = "Dates, projects, deadlines, and durations work offline",
                    icon = Icons.Rounded.Bolt,
                    iconContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
                    iconTint = MaterialTheme.colorScheme.onTertiaryContainer,
                    position = SegmentPosition.BOTTOM
                )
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
        color = MaterialTheme.colorScheme.surfaceContainer,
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
    modifier: Modifier = Modifier,
    iconShape: Shape = CircleShape
) {
    val shape = segmentShape(position)
    Surface(
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainer,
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
                iconTint = iconTint,
                shape = iconShape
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
        color = MaterialTheme.colorScheme.surfaceContainer,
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
    switchTag: String,
    enabled: Boolean = true,
    forceHapticWhenEnabling: Boolean = false
) {
    val haptics = rememberExpressiveHaptics()
    val shape = segmentShape(position)
    val handleToggle: (Boolean) -> Unit = { next ->
        haptics.toggle(isOn = next, forceWhenEnabling = forceHapticWhenEnabling)
        onCheckedChange(next)
    }
    Surface(
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .clickable(enabled = enabled) { handleToggle(!checked) }
            .alpha(if (enabled) 1f else 0.52f)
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
                enabled = enabled,
                onCheckedChange = handleToggle,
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
        color = MaterialTheme.colorScheme.surfaceContainer,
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
        color = MaterialTheme.colorScheme.surfaceContainer,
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
                        text = "Dynamic wallpaper colors or a preset palette",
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
                                    MaterialTheme.colorScheme.surfaceContainerHigh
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
        color = MaterialTheme.colorScheme.surfaceContainer,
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
        color = MaterialTheme.colorScheme.surfaceContainer,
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
    iconTint: Color,
    shape: Shape = CircleShape
) {
    Surface(
        shape = shape,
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

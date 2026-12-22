package com.example.wear

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.text.format.DateFormat
import androidx.fragment.app.FragmentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.navArgument
import androidx.wear.ambient.AmbientLifecycleObserver
import androidx.wear.compose.foundation.pager.HorizontalPager
import androidx.wear.compose.foundation.pager.PagerDefaults
import androidx.wear.compose.foundation.pager.rememberPagerState
import androidx.wear.compose.material3.AnimatedPage
import androidx.wear.compose.material3.AppScaffold
import androidx.wear.compose.material3.HorizontalPagerScaffold
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.TimeText
import androidx.wear.compose.navigation.SwipeDismissableNavHost
import androidx.wear.compose.navigation.composable
import androidx.wear.compose.navigation.rememberSwipeDismissableNavController
import com.example.shared.ProjectItemSortOrder
import com.example.shared.PublicAliasGenerator
import com.example.shared.SharedRecurrenceEngine
import com.example.shared.SharedWorkItem
import com.example.shared.SharedWorkspaceFilter
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.time.Instant
import java.time.ZoneId
import com.example.wear.auth.WatchAuthHelper
import com.example.wear.data.WatchWorkStatus
import com.example.wear.data.statusEnum
import com.example.wear.liveupdates.WatchPomodoroForegroundService
import com.example.wear.liveupdates.WatchPomodoroNotificationHelper
import com.example.wear.surfaces.WatchSurfaceUpdater
import com.example.wear.ui.LazyPagerPage
import com.example.wear.ui.LocalComposeClock
import com.example.wear.ui.LocalIs24HourFormat
import com.example.wear.ui.WatchViewModel
import com.example.shared.SharedTaskDeletionEffect
import com.example.wear.ui.components.LocalWatchEdgeBlurEnabled
import com.example.wear.ui.components.LocalWatchVisualEffectsConfig
import com.example.wear.ui.components.WATCH_SPARK_DELAY_MS
import com.example.wear.ui.components.WatchDateTimePicker
import com.example.wear.ui.components.WatchEmberDissolveOverlay
import com.example.wear.ui.components.WatchParticleKind
import com.example.wear.ui.components.WatchParticleOverlay
import com.example.wear.ui.components.WatchPrismHaloOverlay
import com.example.wear.ui.components.WatchRandomTaskSpotlightOverlay
import com.example.wear.ui.components.WatchTopEdgeBlurHost
import com.example.wear.ui.components.WatchVisualEffectsConfig
import com.example.wear.ui.components.isWatchEdgeBlurSupported
import com.example.wear.ui.components.rememberWatchDateTimePickerState
import com.example.wear.ui.components.rememberWatchEmberDissolveController
import com.example.wear.ui.components.rememberWatchParticleController
import com.example.wear.ui.components.rememberWatchReducedMotion
import com.example.wear.ui.screens.WatchAccountSyncScreen
import com.example.wear.ui.screens.WatchAppearanceScreen
import com.example.wear.ui.screens.WatchArchivedProjectsScreen
import com.example.wear.ui.screens.WatchFocusPage
import com.example.wear.ui.screens.WatchFocusSwitcherScreen
import com.example.wear.ui.screens.WatchItemProgressStepperScreen
import com.example.wear.ui.screens.WatchProjectDetailScreen
import com.example.wear.ui.screens.WatchProjectEditorScreen
import com.example.wear.ui.screens.WatchProjectsPage
import com.example.wear.ui.screens.WatchQuickAddScreen
import com.example.wear.ui.screens.WatchSchedulePage
import com.example.wear.ui.screens.WatchSearchPage
import com.example.wear.ui.screens.WatchTodayPage
import com.example.wear.ui.screens.WatchWorkItemDetailScreen
import com.example.wear.ui.screens.WatchWorkItemEditorScreen
import com.example.wear.ui.theme.LocalWatchStepperVisibilityReporter
import com.example.wear.ui.theme.TaskPulseWearTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

private const val SCHEDULE_PICKED_DATE_KEY = "schedule_picked_date_millis"

private object WatchRoutes {
    const val HOME = "home"
    const val ARCHIVED_PROJECTS = "archived_projects"
    const val PROJECT_DETAIL = "project/{projectId}"
    const val ITEM_DETAIL = "item/{itemId}"
    const val ITEM_PROGRESS = "item/{itemId}/progress"
    const val EDIT_PROJECT = "edit_project?projectId={projectId}"
    const val EDIT_ITEM = "edit_item?itemId={itemId}&projectId={projectId}&defaultToday={defaultToday}"
    const val QUICK_ADD = "quick_add"
    const val ACCOUNT = "account"
    const val APPEARANCE = "appearance"
    const val FOCUS_SWITCHER = "focus_switcher"
    const val SCHEDULE_DATE_PICKER = "schedule_date_picker?initialMillis={initialMillis}"

    fun projectDetail(projectId: String) = "project/$projectId"
    fun itemDetail(itemId: String) = "item/$itemId"
    fun itemProgress(itemId: String) = "item/$itemId/progress"
    fun editProject(projectId: String? = null) =
        if (projectId.isNullOrBlank()) "edit_project" else "edit_project?projectId=$projectId"
    fun editItem(itemId: String? = null, projectId: String? = null, defaultToday: Boolean = false): String {
        val params = buildList {
            if (!itemId.isNullOrBlank()) add("itemId=$itemId")
            if (!projectId.isNullOrBlank()) add("projectId=$projectId")
            if (defaultToday) add("defaultToday=true")
        }
        return if (params.isEmpty()) "edit_item" else "edit_item?${params.joinToString("&")}"
    }
    fun scheduleDatePicker(initialMillis: Long) = "schedule_date_picker?initialMillis=$initialMillis"
}

internal fun resolveWatchEditorInitialSchedule(
    defaultToday: Boolean,
    hasExistingItem: Boolean,
    hasDraft: Boolean,
    nowMillis: Long = System.currentTimeMillis()
): Pair<Long, Boolean> =
    if (defaultToday && !hasExistingItem && !hasDraft) {
        com.example.shared.SharedTimeFormatting.startOfDayOffsetMillis(0, nowMillis) to false
    } else {
        0L to true
    }

private data class WatchBannerState(
    val id: Long,
    val message: String
)

private sealed interface WatchLaunchTarget {
    val requestId: Long

    data class QuickCapture(override val requestId: Long) : WatchLaunchTarget
    data class NewWorkItem(override val requestId: Long) : WatchLaunchTarget
    data class ItemDetail(override val requestId: Long, val itemId: String) : WatchLaunchTarget
    data class HomeTab(override val requestId: Long, val pageIndex: Int) : WatchLaunchTarget
}

class WatchMainActivity : FragmentActivity() {

    private var isAmbientState by mutableStateOf(false)
    private var ambientTickMillisState by mutableLongStateOf(System.currentTimeMillis())
    private var nextLaunchId = 1L
    private var pendingLaunchTarget by mutableStateOf<WatchLaunchTarget?>(null)

    private val ambientCallback = object : AmbientLifecycleObserver.AmbientLifecycleCallback {
        override fun onEnterAmbient(ambientDetails: AmbientLifecycleObserver.AmbientDetails) {
            isAmbientState = true
            ambientTickMillisState = System.currentTimeMillis()
            Snapshot.sendApplyNotifications()
        }

        override fun onExitAmbient() {
            isAmbientState = false
            Snapshot.sendApplyNotifications()
        }

        override fun onUpdateAmbient() {
            ambientTickMillisState = System.currentTimeMillis()
            Snapshot.sendApplyNotifications()
            window?.decorView?.postInvalidate()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        lifecycle.addObserver(
            AmbientLifecycleObserver(this, ContextCompat.getMainExecutor(this), ambientCallback)
        )
        handleLaunchIntent(intent)
        setContent {
            WatchAppRoot(
                isAmbient = isAmbientState,
                ambientTickMillis = ambientTickMillisState,
                launchTarget = pendingLaunchTarget,
                onConsumeLaunchTarget = { consumedId ->
                    if (pendingLaunchTarget?.requestId == consumedId) {
                        pendingLaunchTarget = null
                    }
                }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleLaunchIntent(intent)
    }

    private fun handleLaunchIntent(intent: Intent?) {
        if (intent == null) return
        val action = intent.action
        val focusItemId = intent.getStringExtra(WatchSurfaceUpdater.EXTRA_OPEN_ITEM_ID)
            ?.takeIf { it.isNotBlank() }
        val targetTab = intent.getIntExtra(WatchSurfaceUpdater.EXTRA_OPEN_TAB, -1)

        val target = when {
            action == WatchSurfaceUpdater.ACTION_QUICK_CAPTURE ->
                WatchLaunchTarget.QuickCapture(nextLaunchId++)
            action == WatchSurfaceUpdater.ACTION_NEW_WORK_ITEM ->
                WatchLaunchTarget.NewWorkItem(nextLaunchId++)
            focusItemId != null ->
                WatchLaunchTarget.ItemDetail(nextLaunchId++, focusItemId)
            targetTab in 0..4 ->
                WatchLaunchTarget.HomeTab(nextLaunchId++, targetTab)
            else -> null
        }

        if (target != null) {
            pendingLaunchTarget = target
            intent.action = null
            intent.removeExtra(WatchSurfaceUpdater.EXTRA_OPEN_ITEM_ID)
            intent.removeExtra(WatchSurfaceUpdater.EXTRA_OPEN_TAB)
        }
    }
}

@Composable
private fun WatchAppRoot(
    isAmbient: Boolean,
    ambientTickMillis: Long,
    launchTarget: WatchLaunchTarget?,
    onConsumeLaunchTarget: (Long) -> Unit,
    watchViewModel: WatchViewModel = viewModel()
) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val is24HourFormat = remember(context, configuration) { DateFormat.is24HourFormat(context) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(context) {
        withContext(Dispatchers.IO) {
            WatchPomodoroNotificationHelper.ensureChannels(context)
        }
    }

    val dashboardDataState = watchViewModel.dashboardData.collectAsStateWithLifecycle()
    val dashboardData by dashboardDataState
    val unlockedProjectIds by watchViewModel.projectLockController.unlockedProjectIds.collectAsStateWithLifecycle()
    val realWatchItemFor: (SharedWorkItem) -> SharedWorkItem = { candidate ->
        val current = dashboardDataState.value
        current.workItems.firstOrNull { it.id == candidate.id }
            ?: current.archivedWorkItems.firstOrNull { it.id == candidate.id }
            ?: candidate
    }
    // Keep masked dashboard data and ambient flag as live Compose State objects so
    // SwipeDismissableNavHost destination lambdas subscribe directly instead of capturing
    // a stale snapshot when NavController.setGraph() silently updates destination content.
    val displayDashboardDataState = remember(dashboardDataState) {
        derivedStateOf {
            val current = dashboardDataState.value
            val mask: (SharedWorkItem) -> SharedWorkItem = { item ->
                val proj = current.projectFor(item.projectId)
                if (proj != null && PublicAliasGenerator.isProjectLocked(proj, emptySet())) {
                    item.copy(
                        title = PublicAliasGenerator.displayTitle(
                            item = item,
                            project = proj,
                            unlockedProjectIds = emptySet()
                        ),
                        notes = ""
                    )
                } else {
                    item
                }
            }
            current.copy(
                workItems = current.workItems.map(mask),
                activeRunningItem = current.activeRunningItem?.let(mask),
                pausedItem = current.pausedItem?.let(mask)
            )
        }
    }
    val isAmbientState = rememberUpdatedState(isAmbient)
    val userPreferences by watchViewModel.userPreferences.collectAsStateWithLifecycle()
    val hostActivity = context as? FragmentActivity
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> watchViewModel.onAppResumed()
                Lifecycle.Event.ON_STOP -> watchViewModel.projectLockController.lockAll()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val projectFilters by watchViewModel.projectFilters.collectAsStateWithLifecycle()
    val projectSortOrders by watchViewModel.projectSortOrders.collectAsStateWithLifecycle()
    val hideOverdueInToday by watchViewModel.hideOverdueInToday.collectAsStateWithLifecycle()
    val searchFilter by watchViewModel.searchFilter.collectAsStateWithLifecycle()
    val pendingQuickAddDraft by watchViewModel.pendingQuickAddDraft.collectAsStateWithLifecycle()
    val selectedFocusCandidateId by watchViewModel.selectedFocusCandidateId.collectAsStateWithLifecycle()
    val isRefreshing by watchViewModel.isRefreshing.collectAsStateWithLifecycle()
    var activeStepperCount by remember { mutableIntStateOf(0) }

    // Keep a single stable MutableState for ambient clock so leaf readers recompose without
    // recreating the CompositionLocal object on every ambient minute tick.
    val ambientClockState = remember { mutableLongStateOf(ambientTickMillis) }
    SideEffect {
        ambientClockState.longValue = ambientTickMillis
    }

    var hasNotificationPermission by remember {
        mutableStateOf(WatchPomodoroNotificationHelper.hasNotificationPermission(context))
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotificationPermission = granted
        if (granted) {
            dashboardData.activeRunningItem?.let { active ->
                WatchPomodoroForegroundService.syncActiveSession(
                    context = context,
                    item = active,
                    projectName = dashboardData.projectNameFor(active.projectId)
                )
            }
        }
    }

    val requestNotificationPermission = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    var nextBannerId by remember { mutableLongStateOf(1L) }
    var bannerState by remember { mutableStateOf<WatchBannerState?>(null) }
    val showBanner: (String) -> Unit = remember {
        { msg ->
            if (msg.isNotBlank()) {
                val id = nextBannerId++
                bannerState = WatchBannerState(id = id, message = msg)
            }
        }
    }

    LaunchedEffect(watchViewModel) {
        watchViewModel.events.collect { msg ->
            showBanner(msg)
        }
    }
    LaunchedEffect(bannerState?.id) {
        val currentId = bannerState?.id ?: return@LaunchedEffect
        delay(2_600L)
        if (bannerState?.id == currentId) {
            bannerState = null
        }
    }

    val activeItem = dashboardData.activeRunningItem
    var serviceSyncedThisSession by remember { mutableStateOf(false) }
    LaunchedEffect(
        activeItem?.id,
        activeItem?.status,
        activeItem?.sessionStartedAtMillis,
        activeItem?.pomodoroPhase,
        activeItem?.currentPeriodIndex,
        activeItem?.phaseElapsedSeconds,
        activeItem?.deadlineMillis,
        hasNotificationPermission
    ) {
        if (activeItem != null && activeItem.statusEnum() == WatchWorkStatus.IN_PROGRESS) {
            serviceSyncedThisSession = true
            val owningProject = dashboardData.projectFor(activeItem.projectId)
            val isProtectedProject = owningProject?.protectedProject == true
            val notifItem = if (isProtectedProject) {
                activeItem.copy(
                    title = PublicAliasGenerator.displayTitle(
                        item = activeItem,
                        project = owningProject,
                        unlockedProjectIds = emptySet()
                    )
                )
            } else {
                activeItem
            }
            val notifProjectName = if (isProtectedProject) "Protected" else dashboardData.projectNameFor(activeItem.projectId)
            WatchPomodoroForegroundService.syncActiveSession(
                context = context,
                item = notifItem,
                projectName = notifProjectName
            )
        } else if (serviceSyncedThisSession) {
            serviceSyncedThisSession = false
            WatchPomodoroForegroundService.stop(context)
        }
    }

    val haptics = com.example.wear.ui.theme.rememberWatchHaptics()

    val startFocusWithPermission: (SharedWorkItem) -> Unit = { item ->
        haptics.confirm()
        if (!hasNotificationPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            requestNotificationPermission()
        }
        watchViewModel.startSession(item)
    }

    val toggleFocusWithPermission: (SharedWorkItem) -> Unit = { item ->
        if (item.statusEnum() == WatchWorkStatus.IN_PROGRESS) {
            haptics.select()
            watchViewModel.pauseSession(item)
        } else {
            startFocusWithPermission(item)
        }
    }

    val navController = rememberSwipeDismissableNavController()
    val currentBackStackEntry by navController.currentBackStackEntryFlow.collectAsStateWithLifecycle(initialValue = null)
    val currentRoute = currentBackStackEntry?.destination?.route
    LaunchedEffect(currentRoute) {
        if (currentRoute != null &&
            currentRoute != WatchRoutes.PROJECT_DETAIL &&
            currentRoute != WatchRoutes.EDIT_PROJECT &&
            currentRoute != WatchRoutes.EDIT_ITEM &&
            currentRoute != WatchRoutes.ITEM_PROGRESS
        ) {
            watchViewModel.projectLockController.lockAll()
        }
    }
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { 5 })

    LaunchedEffect(launchTarget?.requestId) {
        val target = launchTarget ?: return@LaunchedEffect
        when (target) {
            is WatchLaunchTarget.QuickCapture -> {
                navController.navigate(WatchRoutes.QUICK_ADD) {
                    launchSingleTop = true
                }
            }
            is WatchLaunchTarget.NewWorkItem -> {
                navController.navigate(WatchRoutes.editItem()) {
                    launchSingleTop = true
                }
            }
            is WatchLaunchTarget.ItemDetail -> {
                navController.navigate(WatchRoutes.itemDetail(target.itemId)) {
                    launchSingleTop = true
                }
            }
            is WatchLaunchTarget.HomeTab -> {
                navController.popBackStack(WatchRoutes.HOME, inclusive = false)
                pagerState.scrollToPage(target.pageIndex.coerceIn(0, 4))
            }
        }
        onConsumeLaunchTarget(target.requestId)
    }

    val reducedMotion = rememberWatchReducedMotion()
    val visualEffects = remember(
        userPreferences.auroraBackdropEnabled,
        userPreferences.auroraColorCycleEnabled,
        userPreferences.confettiAndSparksEnabled,
        userPreferences.glowProgressRingsEnabled,
        userPreferences.shimmerLoadingEnabled,
        userPreferences.cardTilt3dEnabled,
        userPreferences.iridescentFoilEnabled,
        userPreferences.taskDeletionEffect,
        userPreferences.breathingFocusOrbEnabled,
        reducedMotion,
        isAmbient
    ) {
        WatchVisualEffectsConfig(
            auroraBackdrop = userPreferences.auroraBackdropEnabled,
            auroraColorCycle = userPreferences.auroraColorCycleEnabled,
            confettiAndSparks = userPreferences.confettiAndSparksEnabled,
            glowProgressRings = userPreferences.glowProgressRingsEnabled,
            shimmerLoading = userPreferences.shimmerLoadingEnabled,
            cardTilt3d = userPreferences.cardTilt3dEnabled,
            reducedMotion = reducedMotion,
            isAmbient = isAmbient,
            iridescentFoil = userPreferences.iridescentFoilEnabled,
            taskDeletionEffect = userPreferences.taskDeletionEffect,
            breathingFocusOrb = userPreferences.breathingFocusOrbEnabled
        )
    }
    var spotlightPick by remember { mutableStateOf<Pair<SharedWorkItem, List<SharedWorkItem>>?>(null) }
    val particleController = rememberWatchParticleController()
    val emberDissolveController = rememberWatchEmberDissolveController()
    val lastDeletedCardColor by watchViewModel.lastDeletedCardColor.collectAsStateWithLifecycle()
    val emberFallbackColor = Color(0xFF2B2A30)

    var lastPrismPhaseKey by remember { mutableStateOf<String?>(null) }
    var prismPhaseTrigger by remember { mutableLongStateOf(0L) }
    var prismRefreshTrigger by remember { mutableLongStateOf(0L) }
    var wasRefreshing by remember { mutableStateOf(false) }

    LaunchedEffect(isRefreshing) {
        if (wasRefreshing && !isRefreshing && !isAmbient) {
            prismRefreshTrigger = System.nanoTime()
        }
        wasRefreshing = isRefreshing
    }

    LaunchedEffect(
        activeItem?.id,
        activeItem?.pomodoroPhase,
        activeItem?.currentPeriodIndex,
        isAmbient
    ) {
        if (activeItem != null && activeItem.statusEnum() == WatchWorkStatus.IN_PROGRESS) {
            val phaseKey = "${activeItem.id}|${activeItem.pomodoroPhase}|${activeItem.currentPeriodIndex}"
            if (!isAmbient && lastPrismPhaseKey != null && lastPrismPhaseKey != phaseKey &&
                lastPrismPhaseKey?.startsWith("${activeItem.id}|") == true
            ) {
                prismPhaseTrigger = System.nanoTime()
            }
            lastPrismPhaseKey = phaseKey
        } else {
            lastPrismPhaseKey = null
        }
    }

    LaunchedEffect(
        watchViewModel,
        visualEffects.confettiAndSparks,
        visualEffects.taskDeletionEffect,
        reducedMotion,
        isAmbient
    ) {
        watchViewModel.particleEvents.collect { kind ->
            if (isAmbient) return@collect
            if (kind == WatchParticleKind.DELETE_SPARKS) {
                val useEmber = visualEffects.confettiAndSparks &&
                    visualEffects.taskDeletionEffect == SharedTaskDeletionEffect.EMBER_DISSOLVE
                if (useEmber) {
                    haptics.confirm()
                    val dissolveColor = lastDeletedCardColor?.let { Color(it.toInt()) } ?: emberFallbackColor
                    emberDissolveController.trigger(dissolveColor)
                } else if (visualEffects.confettiAndSparks && !reducedMotion) {
                    launch {
                        delay(WATCH_SPARK_DELAY_MS)
                        haptics.confirm()
                        particleController.emit(kind)
                    }
                } else {
                    haptics.confirm()
                }
            } else {
                haptics.confirm()
                if (visualEffects.confettiAndSparks && !reducedMotion) {
                    particleController.emit(kind)
                }
            }
        }
    }
    val stepperVisibilityReporter: (Boolean) -> Unit = remember {
        { visible ->
            activeStepperCount = (activeStepperCount + if (visible) 1 else -1).coerceAtLeast(0)
        }
    }

    TaskPulseWearTheme(
        fontSizePreset = userPreferences.fontSizePreset,
        colorPreset = userPreferences.themeColorPreset
    ) {
        CompositionLocalProvider(
            LocalComposeClock provides if (isAmbient) ambientClockState else null,
            LocalIs24HourFormat provides is24HourFormat,
            LocalWatchEdgeBlurEnabled provides (userPreferences.edgeBlurEnabled && !isAmbient && isWatchEdgeBlurSupported()),
            LocalWatchVisualEffectsConfig provides visualEffects,
            LocalWatchStepperVisibilityReporter provides stepperVisibilityReporter
        ) {
            AppScaffold(
                timeText = {
                    if (activeStepperCount == 0 && spotlightPick == null) {
                        TimeText()
                    }
                }
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                WatchTopEdgeBlurHost(showTopBlur = activeStepperCount == 0 && spotlightPick == null) {
                SwipeDismissableNavHost(
                    navController = navController,
                    startDestination = WatchRoutes.HOME
                ) {
                    composable(WatchRoutes.HOME) { homeEntry ->
                        val pickedScheduleDateMillis by homeEntry.savedStateHandle
                            .getStateFlow<Long?>(SCHEDULE_PICKED_DATE_KEY, null)
                            .collectAsStateWithLifecycle()
                        HorizontalPagerScaffold(pagerState = pagerState) {
                            HorizontalPager(
                                state = pagerState,
                                flingBehavior = PagerDefaults.snapFlingBehavior(
                                    state = pagerState,
                                    maxFlingPages = 1,
                                    snapAnimationSpec = MaterialTheme.motionScheme.defaultSpatialSpec()
                                ),
                                rotaryScrollableBehavior = null
                            ) { page ->
                                AnimatedPage(pageIndex = page, pagerState = pagerState) {
                                    LazyPagerPage(page = page, pagerState = pagerState) {
                                        val currentDisplayData = displayDashboardDataState.value
                                        val currentIsAmbient = isAmbientState.value
                                        when (page) {
                                            0 -> WatchFocusPage(
                                                data = currentDisplayData,
                                                isAmbient = currentIsAmbient,
                                                hasNotificationPermission = hasNotificationPermission,
                                                selectedFocusCandidateId = selectedFocusCandidateId,
                                                hideOverdueInFocusSwitcher = userPreferences.hideOverdueInFocusSwitcher,
                                                onRequestNotificationPermission = requestNotificationPermission,
                                                onStartSession = { startFocusWithPermission(realWatchItemFor(it)) },
                                                onPauseSession = {
                                                    haptics.select()
                                                    watchViewModel.pauseSession(realWatchItemFor(it))
                                                },
                                                onAdvancePhase = { watchViewModel.advancePhase(realWatchItemFor(it)) },
                                                onCompleteSession = { watchViewModel.completeSession(realWatchItemFor(it)) },
                                                onInspectItem = { navController.navigate(WatchRoutes.itemDetail(it.id)) },
                                                onOpenAccount = { navController.navigate(WatchRoutes.ACCOUNT) },
                                                onOpenFocusSwitcher = { navController.navigate(WatchRoutes.FOCUS_SWITCHER) },
                                                onContinueToday = { watchViewModel.continueToday(realWatchItemFor(it)) },
                                                onMoveToTomorrow = { watchViewModel.moveToTomorrow(realWatchItemFor(it)) },
                                                onResetSession = { watchViewModel.resetSession(realWatchItemFor(it)) },
                                                onCompleteItem = { watchViewModel.completeSession(realWatchItemFor(it)) },
                                                isRefreshing = isRefreshing,
                                                onRefresh = { watchViewModel.refreshWorkspace() }
                                            )

                                            1 -> WatchTodayPage(
                                                data = currentDisplayData,
                                                hideOverdue = hideOverdueInToday,
                                                onToggleHideOverdue = {
                                                    watchViewModel.setHideOverdueInToday(!hideOverdueInToday)
                                                },
                                                onInspectItem = { navController.navigate(WatchRoutes.itemDetail(it.id)) },
                                                onToggleFocus = { toggleFocusWithPermission(realWatchItemFor(it)) },
                                                onAddWorkItem = { navController.navigate(WatchRoutes.editItem(defaultToday = true)) },
                                                onQuickAdd = { navController.navigate(WatchRoutes.QUICK_ADD) },
                                                onCompleteItem = { watchViewModel.completeSession(realWatchItemFor(it)) },
                                                isRefreshing = isRefreshing,
                                                onRefresh = { watchViewModel.refreshWorkspace() }
                                            )

                                            2 -> WatchSchedulePage(
                                                data = currentDisplayData,
                                                keepOverdueOnOriginalDate = userPreferences.keepOverdueOnOriginalDate,
                                                pickedDateMillis = pickedScheduleDateMillis,
                                                onConsumePickedDate = {
                                                    homeEntry.savedStateHandle.remove<Long>(SCHEDULE_PICKED_DATE_KEY)
                                                },
                                                onPickDateRequested = { seedMillis ->
                                                    navController.navigate(WatchRoutes.scheduleDatePicker(seedMillis))
                                                },
                                                onInspectItem = { navController.navigate(WatchRoutes.itemDetail(it.id)) },
                                                onToggleFocus = { toggleFocusWithPermission(realWatchItemFor(it)) },
                                                onContinueToday = { watchViewModel.continueToday(realWatchItemFor(it)) },
                                                onMoveToTomorrow = { watchViewModel.moveToTomorrow(realWatchItemFor(it)) },
                                                onResetSession = { watchViewModel.resetSession(realWatchItemFor(it)) },
                                                onCompleteItem = { watchViewModel.completeSession(realWatchItemFor(it)) },
                                                isRefreshing = isRefreshing,
                                                onRefresh = { watchViewModel.refreshWorkspace() }
                                            )

                                            3 -> WatchProjectsPage(
                                                data = dashboardData,
                                                onOpenProject = { projId ->
                                                    val proj = dashboardData.projectFor(projId)
                                                    if (proj != null && proj.protectedProject && proj.id !in unlockedProjectIds && hostActivity != null) {
                                                        watchViewModel.projectLockController.authenticateAndUnlock(
                                                            activity = hostActivity,
                                                            projectId = proj.id,
                                                            title = "Unlock ${proj.name}",
                                                            onUnlocked = { navController.navigate(WatchRoutes.projectDetail(projId)) },
                                                            onError = { showBanner(it) }
                                                        )
                                                    } else {
                                                        navController.navigate(WatchRoutes.projectDetail(projId))
                                                    }
                                                },
                                                onOpenArchived = { navController.navigate(WatchRoutes.ARCHIVED_PROJECTS) },
                                                onArchiveProject = { proj ->
                                                    watchViewModel.setProjectArchived(proj.id, archived = true)
                                                },
                                                onAddProject = { navController.navigate(WatchRoutes.editProject()) },
                                                isRefreshing = isRefreshing,
                                                onRefresh = { watchViewModel.refreshWorkspace() }
                                            )

                                            else -> WatchSearchPage(
                                                data = currentDisplayData,
                                                searchFilter = searchFilter,
                                                onUpdateSearchFilter = { watchViewModel.setSearchFilter(it) },
                                                onClearSearchFilters = { watchViewModel.clearSearchFilters() },
                                                onInspectItem = { navController.navigate(WatchRoutes.itemDetail(it.id)) },
                                                onToggleFocus = { toggleFocusWithPermission(realWatchItemFor(it)) },
                                                onCompleteItem = { watchViewModel.completeSession(realWatchItemFor(it)) },
                                                isRefreshing = isRefreshing,
                                                onRefresh = { watchViewModel.refreshWorkspace() }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    composable(WatchRoutes.ARCHIVED_PROJECTS) {
                        WatchArchivedProjectsScreen(
                            data = dashboardData,
                            onOpenProject = { navController.navigate(WatchRoutes.projectDetail(it)) }
                        )
                    }

                    composable(
                        route = WatchRoutes.PROJECT_DETAIL,
                        arguments = listOf(navArgument("projectId") { type = NavType.StringType })
                    ) { entry ->
                        val projectId = entry.arguments?.getString("projectId").orEmpty()
                        val selectedFilterName = projectFilters[projectId] ?: "ALL"
                        val selectedSort = projectSortOrders[projectId]
                            ?: ProjectItemSortOrder.defaultForFilter(selectedFilterName)
                        WatchProjectDetailScreen(
                            projectId = projectId,
                            data = dashboardData,
                            selectedFilterName = selectedFilterName,
                            selectedSortOrder = selectedSort,
                            onFilterSelected = { filterName ->
                                watchViewModel.setProjectFilter(projectId, filterName)
                            },
                            onSortOrderSelected = { nextSort ->
                                watchViewModel.setProjectSortOrder(projectId, nextSort)
                            },
                            onEditProject = { navController.navigate(WatchRoutes.editProject(projectId)) },
                            onArchiveProject = {
                                watchViewModel.setProjectArchived(projectId, archived = true)
                                navController.popBackStack()
                            },
                            onUnarchiveProject = {
                                watchViewModel.setProjectArchived(projectId, archived = false)
                                navController.popBackStack()
                            },
                            onDeleteProject = { children ->
                                watchViewModel.deleteProject(projectId, children)
                                navController.popBackStack()
                            },
                            onAddWorkItem = {
                                val targetProjId = if (projectId == SharedRecurrenceEngine.INBOX_ROUTE_ID) {
                                    SharedRecurrenceEngine.INBOX_PROJECT_ID
                                } else {
                                    projectId
                                }
                                navController.navigate(WatchRoutes.editItem(projectId = targetProjId))
                            },
                            onInspectItem = { navController.navigate(WatchRoutes.itemDetail(it.id)) },
                            onToggleFocus = toggleFocusWithPermission,
                            onCompleteItem = { watchViewModel.completeSession(it) }
                        )
                    }

                    composable(
                        route = WatchRoutes.ITEM_DETAIL,
                        arguments = listOf(navArgument("itemId") { type = NavType.StringType })
                    ) { entry ->
                        val itemId = entry.arguments?.getString("itemId").orEmpty()
                        val currentDisplayData = displayDashboardDataState.value
                        val currentIsAmbient = isAmbientState.value
                        WatchWorkItemDetailScreen(
                            itemId = itemId,
                            data = currentDisplayData,
                            isAmbient = currentIsAmbient,
                            onStartSession = { startFocusWithPermission(realWatchItemFor(it)) },
                            onPauseSession = {
                                haptics.select()
                                watchViewModel.pauseSession(realWatchItemFor(it))
                            },
                            onRewindPhase = { watchViewModel.rewindPhase(realWatchItemFor(it)) },
                            onAdvancePhase = { watchViewModel.advancePhase(realWatchItemFor(it)) },
                            onCompleteSession = { watchViewModel.completeSession(realWatchItemFor(it)) },
                            onReopenItem = { watchViewModel.reopenWorkItem(realWatchItemFor(it)) },
                            onPostponeItem = { watchViewModel.postponeWorkItem(realWatchItemFor(it)) },
                            onDuplicateItem = { watchViewModel.duplicateWorkItem(realWatchItemFor(it)) },
                            onOpenProgressStepper = { item ->
                                navController.navigate(WatchRoutes.itemProgress(item.id))
                            },
                            onEditItem = { item ->
                                val real = realWatchItemFor(item)
                                val proj = dashboardData.projectFor(real.projectId)
                                if (proj != null && proj.protectedProject && proj.id !in unlockedProjectIds && hostActivity != null) {
                                    watchViewModel.projectLockController.authenticateAndUnlock(
                                        activity = hostActivity,
                                        projectId = proj.id,
                                        title = "Unlock ${proj.name}",
                                        onUnlocked = {
                                            navController.navigate(WatchRoutes.editItem(itemId = real.id, projectId = real.projectId))
                                        },
                                        onError = { showBanner(it) }
                                    )
                                } else {
                                    navController.navigate(WatchRoutes.editItem(itemId = real.id, projectId = real.projectId))
                                }
                            },
                            onDeleteItem = { item ->
                                watchViewModel.deleteWorkItem(realWatchItemFor(item))
                                navController.popBackStack()
                            },
                            onOpenProject = { projId ->
                                val proj = dashboardData.projectFor(projId)
                                if (proj != null && proj.protectedProject && proj.id !in unlockedProjectIds && hostActivity != null) {
                                    watchViewModel.projectLockController.authenticateAndUnlock(
                                        activity = hostActivity,
                                        projectId = proj.id,
                                        title = "Unlock ${proj.name}",
                                        onUnlocked = { navController.navigate(WatchRoutes.projectDetail(projId)) },
                                        onError = { showBanner(it) }
                                    )
                                } else {
                                    navController.navigate(WatchRoutes.projectDetail(projId))
                                }
                            },
                            onContinueToday = { watchViewModel.continueToday(realWatchItemFor(it)) },
                            onMoveToTomorrow = { watchViewModel.moveToTomorrow(realWatchItemFor(it)) },
                            onResetSession = { watchViewModel.resetSession(realWatchItemFor(it)) },
                            mediaPlayerDetailView = userPreferences.mediaPlayerDetailView
                        )
                    }

                    composable(
                        route = WatchRoutes.ITEM_PROGRESS,
                        arguments = listOf(navArgument("itemId") { type = NavType.StringType })
                    ) { entry ->
                        val itemId = entry.arguments?.getString("itemId").orEmpty()
                        WatchItemProgressStepperScreen(
                            itemId = itemId,
                            data = dashboardData,
                            onCommitProgress = { item, pct -> watchViewModel.updateProgress(item, pct) },
                            onDone = { navController.popBackStack() }
                        )
                    }

                    composable(
                        route = WatchRoutes.EDIT_PROJECT,
                        arguments = listOf(
                            navArgument("projectId") {
                                type = NavType.StringType
                                nullable = true
                                defaultValue = null
                            }
                        )
                    ) { entry ->
                        val editId = entry.arguments?.getString("projectId")
                        val existing = editId?.let { dashboardData.projectFor(it) }
                        WatchProjectEditorScreen(
                            existingProject = existing,
                            onSave = { name, desc, colorKey, iconKey, deadlineMillis, autoDelete, protectedProj ->
                                watchViewModel.saveProject(
                                    existingProjectId = editId,
                                    name = name,
                                    description = desc,
                                    colorKey = colorKey,
                                    iconKey = iconKey,
                                    deadlineMillis = deadlineMillis,
                                    autoDeleteOnComplete = autoDelete,
                                    protectedProject = protectedProj
                                )
                                navController.popBackStack()
                            }
                        )
                    }

                    composable(WatchRoutes.QUICK_ADD) {
                        WatchQuickAddScreen(
                            projects = dashboardData.projects,
                            existingItems = dashboardData.workItems,
                            defaultProjectId = null,
                            onSave = { projId, title, priorityKey, startMillis, hasTime, workMins, breakMins, workPeriods, breakCount, deadlineMillis, deadlineHasTime, recurrenceType, recurrenceDaysMask, recurrenceIntervalDays, recurrenceMaxCount, recurrenceEndAfterDays, recurrenceEndAnchorMillis ->
                                watchViewModel.saveWorkItem(
                                    existingItem = null,
                                    projectId = projId,
                                    title = title,
                                    notes = "",
                                    priorityKey = priorityKey,
                                    scheduledStartMillis = startMillis,
                                    scheduleHasTime = hasTime,
                                    pomodoroWorkMinutes = workMins,
                                    pomodoroBreakMinutes = breakMins,
                                    pomodoroWorkPeriods = workPeriods,
                                    pomodoroBreakCount = breakCount,
                                    deadlineMillis = deadlineMillis,
                                    deadlineHasTime = deadlineHasTime,
                                    recurrenceType = recurrenceType,
                                    recurrenceDaysMask = recurrenceDaysMask,
                                    recurrenceIntervalDays = recurrenceIntervalDays,
                                    recurrenceMaxCount = recurrenceMaxCount,
                                    recurrenceEndAfterDays = recurrenceEndAfterDays,
                                    recurrenceEndAnchorMillis = recurrenceEndAnchorMillis
                                )
                                navController.popBackStack()
                            },
                            onEditDetails = { draft ->
                                watchViewModel.setPendingQuickAddDraft(draft)
                                navController.navigate(WatchRoutes.editItem(projectId = draft.matchedProjectId)) {
                                    popUpTo(WatchRoutes.QUICK_ADD) { inclusive = true }
                                }
                            }
                        )
                    }

                    composable(
                        route = WatchRoutes.EDIT_ITEM,
                        arguments = listOf(
                            navArgument("itemId") {
                                type = NavType.StringType
                                nullable = true
                                defaultValue = null
                            },
                            navArgument("projectId") {
                                type = NavType.StringType
                                nullable = true
                                defaultValue = null
                            },
                            navArgument("defaultToday") {
                                type = NavType.BoolType
                                defaultValue = false
                            }
                        )
                    ) { entry ->
                        val itemId = entry.arguments?.getString("itemId")
                        val projectId = entry.arguments?.getString("projectId")
                        val defaultToday = entry.arguments?.getBoolean("defaultToday") ?: false
                        val existing = itemId?.let { id -> dashboardData.workItems.firstOrNull { it.id == id } }
                        val initialDraft = if (existing == null) pendingQuickAddDraft else null
                        val defaultSeed = remember(defaultToday, existing?.id, initialDraft?.rawInput) {
                            resolveWatchEditorInitialSchedule(
                                defaultToday = defaultToday,
                                hasExistingItem = existing != null,
                                hasDraft = initialDraft != null
                            )
                        }
                        DisposableEffect(Unit) {
                            onDispose {
                                watchViewModel.setPendingQuickAddDraft(null)
                            }
                        }
                        WatchWorkItemEditorScreen(
                            existingItem = existing,
                            projects = dashboardData.projects,
                            initialProjectId = projectId,
                            allWorkItems = dashboardData.workItems,
                            initialDraft = initialDraft,
                            initialScheduledStartMillis = defaultSeed.first,
                            initialScheduleHasTime = defaultSeed.second,
                            onSave = { projId, title, notes, priorityKey, startMillis, hasTime, workMins, breakMins, workPeriods, breakCount, deadlineMillis, deadlineHasTime, recurrenceType, recurrenceDaysMask, recurrenceIntervalDays, recurrenceMaxCount, recurrenceEndAfterDays, recurrenceEndAnchorMillis, cardFinishOverride ->
                                watchViewModel.saveWorkItem(
                                    existingItem = existing,
                                    projectId = projId,
                                    title = title,
                                    notes = notes,
                                    priorityKey = priorityKey,
                                    scheduledStartMillis = startMillis,
                                    scheduleHasTime = hasTime,
                                    pomodoroWorkMinutes = workMins,
                                    pomodoroBreakMinutes = breakMins,
                                    pomodoroWorkPeriods = workPeriods,
                                    pomodoroBreakCount = breakCount,
                                    deadlineMillis = deadlineMillis,
                                    deadlineHasTime = deadlineHasTime,
                                    recurrenceType = recurrenceType,
                                    recurrenceDaysMask = recurrenceDaysMask,
                                    recurrenceIntervalDays = recurrenceIntervalDays,
                                    recurrenceMaxCount = recurrenceMaxCount,
                                    recurrenceEndAfterDays = recurrenceEndAfterDays,
                                    recurrenceEndAnchorMillis = recurrenceEndAnchorMillis,
                                    cardFinishOverride = cardFinishOverride
                                )
                                watchViewModel.setPendingQuickAddDraft(null)
                                navController.popBackStack()
                            }
                        )
                    }

                    composable(WatchRoutes.ACCOUNT) {
                        val credentialManager = remember(context) { CredentialManager.create(context) }
                        WatchAccountSyncScreen(
                            data = dashboardData,
                            hasNotificationPermission = hasNotificationPermission,
                            themeColorPreset = userPreferences.themeColorPreset,
                            fontSizePreset = userPreferences.fontSizePreset,
                            onOpenAppearance = { navController.navigate(WatchRoutes.APPEARANCE) },
                            onSetKeepOverdueOnOriginalDate = { enabled ->
                                watchViewModel.setKeepOverdueOnOriginalDate(enabled)
                            },
                            onSetHideOverdueInFocusSwitcher = { enabled ->
                                watchViewModel.setHideOverdueInFocusSwitcher(enabled)
                            },
                            onSelectFontSizePreset = { preset ->
                                watchViewModel.setFontSizePreset(preset)
                            },
                            onSignInWithGoogle = {
                                WatchAuthHelper.signInWithGoogle(
                                    context = context,
                                    credentialManager = credentialManager,
                                    scope = scope,
                                    onSuccess = { showBanner("Signed in to cloud") },
                                    onError = { showBanner(it) },
                                    onCancelled = { showBanner("Sign-in cancelled") }
                                )
                            },
                            onSignInViaPhone = {
                                watchViewModel.requestPhoneAuthSignIn()
                            },
                            onSignOut = {
                                WatchAuthHelper.signOut(credentialManager, scope) {
                                    watchViewModel.onSignedOut()
                                    showBanner("Signed out on watch")
                                }
                            },
                            onSyncFromPhone = {
                                watchViewModel.requestSyncFromPhone()
                                showBanner("Sync requested from phone")
                            },
                            onOpenPhoneApp = {
                                WatchAuthHelper.openOnPairedPhone(context)
                            },
                            onRequestNotificationPermission = requestNotificationPermission
                        )
                    }

                    composable(WatchRoutes.APPEARANCE) {
                        WatchAppearanceScreen(
                            themeColorPreset = userPreferences.themeColorPreset,
                            fontSizePreset = userPreferences.fontSizePreset,
                            edgeBlurEnabled = userPreferences.edgeBlurEnabled,
                            mediaPlayerDetailView = userPreferences.mediaPlayerDetailView,
                            auroraBackdropEnabled = userPreferences.auroraBackdropEnabled,
                            auroraColorCycleEnabled = userPreferences.auroraColorCycleEnabled,
                            confettiAndSparksEnabled = userPreferences.confettiAndSparksEnabled,
                            glowProgressRingsEnabled = userPreferences.glowProgressRingsEnabled,
                            shimmerLoadingEnabled = userPreferences.shimmerLoadingEnabled,
                            cardTilt3dEnabled = userPreferences.cardTilt3dEnabled,
                            spotlightBeamStyle = userPreferences.spotlightBeamStyle,
                            iridescentFoilEnabled = userPreferences.iridescentFoilEnabled,
                            taskDeletionEffect = userPreferences.taskDeletionEffect,
                            breathingFocusOrbEnabled = userPreferences.breathingFocusOrbEnabled,
                            onSelectThemeColorPreset = { watchViewModel.setThemeColorPreset(it) },
                            onSelectFontSizePreset = { watchViewModel.setFontSizePreset(it) },
                            onSetEdgeBlurEnabled = { watchViewModel.setEdgeBlurEnabled(it) },
                            onSetMediaPlayerDetailView = { watchViewModel.setMediaPlayerDetailView(it) },
                            onSetAuroraBackdropEnabled = { watchViewModel.setAuroraBackdropEnabled(it) },
                            onSetAuroraColorCycleEnabled = { watchViewModel.setAuroraColorCycleEnabled(it) },
                            onSetConfettiAndSparksEnabled = { watchViewModel.setConfettiAndSparksEnabled(it) },
                            onSetGlowProgressRingsEnabled = { watchViewModel.setGlowProgressRingsEnabled(it) },
                            onSetShimmerLoadingEnabled = { watchViewModel.setShimmerLoadingEnabled(it) },
                            onSetCardTilt3dEnabled = { watchViewModel.setCardTilt3dEnabled(it) },
                            onSetSpotlightBeamStyle = { watchViewModel.setSpotlightBeamStyle(it) },
                            onSetIridescentFoilEnabled = { watchViewModel.setIridescentFoilEnabled(it) },
                            onSetTaskDeletionEffect = { watchViewModel.setTaskDeletionEffect(it) },
                            onSetBreathingFocusOrbEnabled = { watchViewModel.setBreathingFocusOrbEnabled(it) }
                        )
                    }

                    composable(WatchRoutes.FOCUS_SWITCHER) {
                        val currentDisplayData = displayDashboardDataState.value
                        WatchFocusSwitcherScreen(
                            data = currentDisplayData,
                            selectedCandidateId = selectedFocusCandidateId ?: currentDisplayData.pausedItem?.id,
                            hideOverdueInFocusSwitcher = userPreferences.hideOverdueInFocusSwitcher,
                            onSelectCandidate = { item ->
                                watchViewModel.selectFocusCandidate(item.id)
                                navController.popBackStack()
                            },
                            onPickRandom = { picked, all ->
                                spotlightPick = picked to all
                            }
                        )
                    }

                    composable(
                        route = WatchRoutes.SCHEDULE_DATE_PICKER,
                        arguments = listOf(
                            navArgument("initialMillis") {
                                type = NavType.LongType
                                defaultValue = 0L
                            }
                        )
                    ) { entry ->
                        val initialMillis = entry.arguments?.getLong("initialMillis") ?: 0L
                        val pickerState = rememberWatchDateTimePickerState(
                            initialMillis.takeIf { it > 0L } ?: System.currentTimeMillis()
                        )
                        val minDate = remember(dashboardData.workItems, userPreferences.keepOverdueOnOriginalDate) {
                            if (userPreferences.keepOverdueOnOriginalDate) {
                                val timeline = SharedWorkspaceFilter.buildContinuousScheduleTimeline(
                                    activeWorkItems = dashboardData.workItems,
                                    keepOverdueOnOriginalDate = true,
                                    horizonDays = 60
                                )
                                val earliestMs = timeline.days.firstOrNull()?.dayStartMillis ?: System.currentTimeMillis()
                                Instant.ofEpochMilli(earliestMs).atZone(ZoneId.systemDefault()).toLocalDate()
                            } else {
                                LocalDate.now()
                            }
                        }
                        val maxDate = remember { LocalDate.now().plusDays(59) }
                        WatchDateTimePicker(
                            state = pickerState,
                            dateOnly = true,
                            minValidDate = minDate,
                            maxValidDate = maxDate,
                            onPicked = { pickedMillis, _ ->
                                navController.previousBackStackEntry
                                    ?.savedStateHandle
                                    ?.set(SCHEDULE_PICKED_DATE_KEY, pickedMillis)
                                navController.popBackStack()
                            }
                        )
                    }
                }
                }

                val currentBanner = bannerState
                if (currentBanner != null && !isAmbient) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 22.dp, start = 24.dp, end = 24.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.96f))
                            .clickable { bannerState = null }
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = currentBanner.message,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                spotlightPick?.let { (picked, all) ->
                    WatchRandomTaskSpotlightOverlay(
                        item = picked,
                        project = dashboardData.projectFor(picked.projectId),
                        candidates = all,
                        nowMillis = System.currentTimeMillis(),
                        reducedMotion = reducedMotion,
                        beamStyle = userPreferences.spotlightBeamStyle,
                        onFinish = {
                            watchViewModel.selectFocusCandidate(picked.id)
                            spotlightPick = null
                            navController.popBackStack(WatchRoutes.HOME, inclusive = false)
                        }
                    )
                }

                WatchParticleOverlay(
                    controller = particleController,
                    enabled = visualEffects.confettiAndSparks && !reducedMotion && !isAmbient,
                    modifier = Modifier.fillMaxSize()
                )
                WatchEmberDissolveOverlay(
                    controller = emberDissolveController,
                    enabled = visualEffects.confettiAndSparks &&
                        visualEffects.taskDeletionEffect == SharedTaskDeletionEffect.EMBER_DISSOLVE,
                    modifier = Modifier.fillMaxSize()
                )
                WatchPrismHaloOverlay(
                    triggerKey = prismPhaseTrigger,
                    mode = 0f,
                    modifier = Modifier.fillMaxSize()
                )
                WatchPrismHaloOverlay(
                    triggerKey = prismRefreshTrigger,
                    mode = 1f,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}
}

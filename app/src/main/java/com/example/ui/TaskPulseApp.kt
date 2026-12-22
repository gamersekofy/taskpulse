package com.example.ui

import android.Manifest
import android.content.res.Configuration
import android.os.Build
import androidx.activity.BackEventCompat
import androidx.activity.compose.PredictiveBackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.Today
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.ripple
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfo
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuite
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteDefaults
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffoldLayout
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteType
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp
import com.example.shared.ProjectStatsCalculator
import com.example.shared.PublicAliasGenerator
import com.example.shared.SharedRecurrenceEngine
import androidx.fragment.app.FragmentActivity
import androidx.credentials.CredentialManager
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import android.nfc.Tag
import androidx.window.core.layout.WindowSizeClass
import com.example.AppLaunchRoute
import com.example.MainActivity
import com.example.R
import com.example.auth.AuthScreen
import com.example.auth.requestGoogleIdTokenForWatch
import com.example.auth.signOutUser
import com.example.data.NfcTagActionType
import com.example.data.NfcTagRecord
import com.example.data.NfcTagRepository
import com.example.data.PomodoroPhase
import com.example.data.Project
import com.example.data.TaskPulseRepository
import com.example.data.UiState
import com.example.data.WorkItem
import com.example.data.WorkStatus
import com.example.data.toShared
import com.example.liveupdates.FocusDndController
import com.example.liveupdates.WatchPresenceCache
import com.example.liveupdates.WorkSessionForegroundService
import com.example.liveupdates.WorkSessionNotificationHelper
import com.example.nfc.hasNfcHardware
import com.example.nfc.queryDisplayRotation
import com.example.nfc.queryNfcHardwareStatus
import com.example.nfc.resolveNfcRippleOrigins
import com.example.settings.AppPreferencesStore
import com.example.settings.AppThemeColorPreset
import com.example.settings.UserPreferences
import com.example.system.ShortcutCoordinator
import com.example.shared.SharedOpticalSpecs
import com.example.shared.SharedTaskDeletionEffect
import com.example.ui.components.AuroraBackdropHost
import com.example.ui.components.BreathingFocusOrbBackdrop
import com.example.ui.components.CollapsingTitleTopBar
import com.example.ui.components.EmberDissolveOverlay
import com.example.ui.components.FocusTaskWalletOverlay
import com.example.ui.components.GoogleProfileAvatar
import com.example.ui.components.InstallWindowEscapeHost
import com.example.ui.components.LocalCollapsingTopBarScrollBehavior
import com.example.ui.components.LocalEmberDissolveController
import com.example.ui.components.LocalHapticsEnabled
import com.example.ui.components.LocalVisualEffectsConfig
import com.example.ui.components.LocalWindowEscapeRegistry
import com.example.ui.components.LocalWorkItemBoundsRegistry
import com.example.ui.components.NfcRippleEvent
import com.example.ui.components.NfcRippleOverlay
import com.example.ui.components.nfcRippleContentRefraction
import com.example.ui.components.NormalizedRect
import com.example.ui.components.ParticleOverlay
import com.example.ui.components.PrismHaloOverlay
import com.example.ui.components.PulseFloatingNavBar
import com.example.ui.components.RandomTaskSpotlightOverlay
import com.example.ui.components.TaskPulseLoadingSkeleton
import com.example.ui.components.VisualEffectsConfig
import com.example.ui.components.WorkItemBoundsRegistry
import com.example.ui.components.bouncyPressScale
import com.example.ui.components.rememberCookieFabRotation
import com.example.ui.components.rememberEmberDissolveController
import com.example.ui.components.rememberExpressiveHaptics
import com.example.ui.components.rememberParticleBurstController
import com.example.ui.components.rememberReducedMotion
import com.example.ui.components.rememberWindowEscapeRegistry
import com.example.ui.theme.ExpressiveCookieShape
import com.example.ui.theme.FrauncesDisplayFamily
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.screens.FocusScreen
import com.example.ui.screens.NfcTagManagerScreen
import com.example.ui.screens.ProjectsScreen
import com.example.ui.screens.ScheduleScreen
import com.example.ui.screens.SearchScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TodayScreen
import com.example.ui.sheets.ProjectEditorSheet
import com.example.ui.sheets.QuickCaptureFlyoutSheet
import com.example.ui.sheets.ScheduleChatSheet
import com.example.ui.sheets.WorkItemDetailSheet
import com.example.ui.sheets.WorkItemDraft
import com.example.ui.sheets.WorkItemEditorSheet
import com.example.wearsync.PhoneWearSyncManager
import com.example.widget.WidgetPreviewCoordinator
import com.example.widget.WidgetSnapshotStore
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.coroutines.cancellation.CancellationException

enum class PulseDestination(
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    FOCUS(R.string.nav_focus, Icons.Rounded.Timer, Icons.Outlined.Timer),
    TODAY(R.string.nav_today, Icons.Rounded.Today, Icons.Outlined.Today),
    SCHEDULE(R.string.nav_schedule, Icons.Rounded.CalendarMonth, Icons.Outlined.CalendarMonth),
    PROJECTS(R.string.nav_projects, Icons.Rounded.Folder, Icons.Outlined.Folder),
    SEARCH(R.string.nav_search, Icons.Rounded.Search, Icons.Outlined.Search)
}

private val PrimaryPulseDestinations = listOf(
    PulseDestination.FOCUS,
    PulseDestination.TODAY,
    PulseDestination.SCHEDULE,
    PulseDestination.PROJECTS
)

@Composable
fun TaskPulseRootApp(
    auth: FirebaseAuth = Firebase.auth,
    launchAction: String? = null,
    onConsumeLaunchAction: () -> Unit = {},
    launchRoute: AppLaunchRoute? = null,
    onConsumeLaunchRoute: () -> Unit = {},
    pendingWearAuthNodeId: String? = null,
    onConsumeWearAuthRequest: () -> Unit = {},
    onRegisterNfcTagWriter: (((Tag) -> Unit)?) -> Unit = {},
    externalPrefsStore: AppPreferencesStore? = null,
    externalUserPrefs: UserPreferences? = null
) {
    var currentUser by remember { mutableStateOf(auth.currentUser) }
    val context = LocalContext.current
    val credentialManager = remember(context) { CredentialManager.create(context) }

    DisposableEffect(auth) {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            currentUser = firebaseAuth.currentUser
        }
        auth.addAuthStateListener(listener)
        onDispose { auth.removeAuthStateListener(listener) }
    }

    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            WidgetPreviewCoordinator.publishAllPreviewsIfNeeded(context)
        }
        // Prime watch presence so the very first Live Update already knows whether the Wear
        // app will post its own notification (see WatchPresenceCache).
        WatchPresenceCache.refresh(context)
    }

    LaunchedEffect(pendingWearAuthNodeId) {
        val targetNode = pendingWearAuthNodeId ?: return@LaunchedEffect
        val tokenResult = requestGoogleIdTokenForWatch(context, credentialManager)
        tokenResult.onSuccess { (idToken, email) ->
            withContext(Dispatchers.IO) {
                PhoneWearSyncManager.sendAuthTokenToWatch(context, targetNode, idToken, email)
            }
            currentUser = auth.currentUser
        }.onFailure { err ->
            val message = if (err is GetCredentialCancellationException) {
                "Sign-in cancelled on phone"
            } else {
                err.localizedMessage ?: "Phone sign-in approval failed"
            }
            withContext(Dispatchers.IO) {
                PhoneWearSyncManager.sendAuthErrorToWatch(context, targetNode, message)
            }
        }
        onConsumeWearAuthRequest()
    }

    val user = currentUser
    if (user == null) {
        LaunchedEffect(Unit) {
            onRegisterNfcTagWriter(null)
            WorkSessionForegroundService.stop(context)
            FocusDndController.clear(context)
            ShortcutCoordinator.clearDynamicShortcuts(context)
            withContext(Dispatchers.IO) {
                WidgetSnapshotStore.clearSignedOut(context)
                PhoneWearSyncManager.clearSignedOut(context)
            }
        }
        AuthScreen(onAuthSuccess = { currentUser = auth.currentUser })
    } else {
        key(user.uid) {
            AuthenticatedTaskPulse(
                user = user,
                launchAction = launchAction,
                onConsumeLaunchAction = onConsumeLaunchAction,
                launchRoute = launchRoute,
                onConsumeLaunchRoute = onConsumeLaunchRoute,
                onRegisterNfcTagWriter = onRegisterNfcTagWriter,
                externalPrefsStore = externalPrefsStore,
                externalUserPrefs = externalUserPrefs
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AuthenticatedTaskPulse(
    user: FirebaseUser,
    launchAction: String? = null,
    onConsumeLaunchAction: () -> Unit = {},
    launchRoute: AppLaunchRoute? = null,
    onConsumeLaunchRoute: () -> Unit = {},
    onRegisterNfcTagWriter: (((Tag) -> Unit)?) -> Unit = {},
    externalPrefsStore: AppPreferencesStore? = null,
    externalUserPrefs: UserPreferences? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefsStore = remember(context, externalPrefsStore) {
        externalPrefsStore ?: AppPreferencesStore(context.applicationContext)
    }
    val collectedPrefs by prefsStore.preferences.collectAsStateWithLifecycle(initialValue = externalUserPrefs ?: UserPreferences())
    val userPrefs = externalUserPrefs ?: collectedPrefs
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val reducedMotion = rememberReducedMotion()
    val visualEffects = remember(
        userPrefs.auroraBackdropEnabled,
        userPrefs.confettiAndSparksEnabled,
        userPrefs.glowProgressRingsEnabled,
        userPrefs.shimmerLoadingEnabled,
        userPrefs.cardTilt3dEnabled,
        userPrefs.spotlightBeamStyle,
        userPrefs.hdrEffectsEnabled,
        userPrefs.nfcRippleOrigin,
        userPrefs.iridescentFoilEnabled,
        userPrefs.taskDeletionEffect,
        userPrefs.breathingFocusOrbEnabled,
        reducedMotion
    ) {
        VisualEffectsConfig(
            auroraBackdrop = userPrefs.auroraBackdropEnabled,
            confettiAndSparks = userPrefs.confettiAndSparksEnabled,
            glowProgressRings = userPrefs.glowProgressRingsEnabled,
            shimmerLoading = userPrefs.shimmerLoadingEnabled,
            cardTilt3d = userPrefs.cardTilt3dEnabled,
            reducedMotion = reducedMotion,
            spotlightBeamStyle = userPrefs.spotlightBeamStyle,
            hdrEffectsEnabled = userPrefs.hdrEffectsEnabled,
            nfcRippleOrigin = userPrefs.nfcRippleOrigin,
            iridescentFoil = userPrefs.iridescentFoilEnabled,
            taskDeletionEffect = userPrefs.taskDeletionEffect,
            breathingFocusOrb = userPrefs.breathingFocusOrbEnabled
        )
    }
    val boundsRegistry = remember { WorkItemBoundsRegistry() }
    val particleController = rememberParticleBurstController()
    val emberDissolveController = rememberEmberDissolveController()
    val windowEscapeRegistry = rememberWindowEscapeRegistry()
    var rootSizePx by remember { mutableStateOf(IntSize.Zero) }
    var spotlightPick by remember { mutableStateOf<Pair<WorkItem, List<WorkItem>>?>(null) }
    var walletFocusRequest by remember { mutableStateOf<Pair<Long, String>?>(null) }
    val deviceHasNfc = remember(context) { hasNfcHardware(context) }
    val canPinShortcuts = remember(context) { ShortcutCoordinator.canPinShortcuts(context) }
    val nfcRepository = remember(context, deviceHasNfc) {
        if (deviceHasNfc) NfcTagRepository(context) else null
    }
    var nfcTags by remember { mutableStateOf<List<NfcTagRecord>>(emptyList()) }
    var showNfcManager by rememberSaveable { mutableStateOf(false) }
    var nfcInitialItem by remember { mutableStateOf<WorkItem?>(null) }
    var nfcInitialProject by remember { mutableStateOf<Project?>(null) }
    var activeNfcRipple by remember { mutableStateOf<NfcRippleEvent?>(null) }
    var activeNfcRippleProgress by remember { mutableFloatStateOf(0f) }
    val pendingEditorDndEnabled = remember { mutableStateOf(false) }
    val pendingEditorCardFinishOverride = remember { mutableStateOf("") }

    LaunchedEffect(nfcRepository, user.uid) {
        val repo = nfcRepository ?: return@LaunchedEffect
        repo.observeTags(user.uid)
            .catch { /* logged by repository; keep workspace usable */ }
            .collect { nfcTags = it }
    }

    InstallWindowEscapeHost(windowEscapeRegistry)

    CompositionLocalProvider(
        LocalContentColor provides MaterialTheme.colorScheme.onBackground,
        LocalHapticsEnabled provides userPrefs.hapticsEnabled,
        LocalVisualEffectsConfig provides visualEffects,
        LocalWorkItemBoundsRegistry provides boundsRegistry,
        LocalEmberDissolveController provides emberDissolveController,
        LocalWindowEscapeRegistry provides windowEscapeRegistry
    ) {
        val haptics = rememberExpressiveHaptics()

    val viewModel: TaskPulseViewModel = viewModel(
        key = user.uid,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                TaskPulseViewModel(
                    repository = TaskPulseRepository(db),
                    currentUserId = user.uid
                )
            }
        }
    )

    val dashboardState by viewModel.dashboardState.collectAsStateWithLifecycle()
    val unlockedProjectIds by viewModel.projectLockController.unlockedProjectIds.collectAsStateWithLifecycle()
    val successData = (dashboardState as? UiState.Success<DashboardData>)?.data
    val nowMillis by viewModel.tickerMillis.collectAsStateWithLifecycle()
    val selectedProjectId by viewModel.selectedProjectId.collectAsStateWithLifecycle()
    val isProjectDetailOpen by viewModel.isProjectDetailOpen.collectAsStateWithLifecycle()
    val viewingArchivedProjects by viewModel.viewingArchivedProjects.collectAsStateWithLifecycle()
    val projectItemFilters by viewModel.projectItemFilters.collectAsStateWithLifecycle()
    val projectSortOrders by viewModel.projectSortOrders.collectAsStateWithLifecycle()
    val hideOverdueInToday = userPrefs.hideOverdueInToday
    LaunchedEffect(hideOverdueInToday) {
        viewModel.setHideOverdueInToday(hideOverdueInToday)
    }
    val searchFilter by viewModel.searchFilter.collectAsStateWithLifecycle()
    val selectedFocusItemId by viewModel.selectedFocusItemId.collectAsStateWithLifecycle()
    val workloadInsightState by viewModel.workloadInsightState.collectAsStateWithLifecycle()
    val focusCoachingState by viewModel.focusCoachingState.collectAsStateWithLifecycle()
    val isRefreshing by viewModel.isRefreshing.collectAsStateWithLifecycle()
    val saveableStateHolder = rememberSaveableStateHolder()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(viewModel, visualEffects.confettiAndSparks, reducedMotion) {
        viewModel.milestones.collect {
            haptics.celebration()
            if (visualEffects.confettiAndSparks && !reducedMotion) {
                particleController.emitConfetti()
            }
        }
    }

    LaunchedEffect(viewModel) {
        var currentJob: Job? = null
        viewModel.events.collect { event ->
            currentJob?.cancel()
            snackbarHostState.currentSnackbarData?.dismiss()
            currentJob = launch {
                val result = snackbarHostState.showSnackbar(
                    message = event.message,
                    actionLabel = event.actionLabel,
                    duration = if (event.actionLabel != null) SnackbarDuration.Long else SnackbarDuration.Short
                )
                if (result == SnackbarResult.ActionPerformed) {
                    event.onAction?.invoke()
                }
            }
        }
    }

    var currentDestination by rememberSaveable { mutableStateOf(PulseDestination.FOCUS) }
    var lastPrimaryDestination by rememberSaveable { mutableStateOf(PulseDestination.FOCUS) }
    var isFabExpanded by remember(currentDestination) { mutableStateOf(true) }
    var showProjectEditor by rememberSaveable { mutableStateOf(false) }
    var editingProjectId by rememberSaveable { mutableStateOf<String?>(null) }
    var editingProject by remember { mutableStateOf<Project?>(null) }
    LaunchedEffect(editingProject) { editingProjectId = editingProject?.id }
    LaunchedEffect(editingProjectId, successData) {
        if (editingProject == null && editingProjectId != null) {
            editingProject = successData?.projects?.firstOrNull { it.id == editingProjectId }
        }
    }

    var showWorkItemEditor by rememberSaveable { mutableStateOf(false) }
    var editingWorkItemId by rememberSaveable { mutableStateOf<String?>(null) }
    var editingWorkItem by remember { mutableStateOf<WorkItem?>(null) }
    LaunchedEffect(editingWorkItem) { editingWorkItemId = editingWorkItem?.id }
    LaunchedEffect(editingWorkItemId, successData) {
        if (editingWorkItem == null && editingWorkItemId != null) {
            editingWorkItem = successData?.workItems?.firstOrNull { it.id == editingWorkItemId }
        }
    }
    var pendingWorkItemDraft by remember { mutableStateOf<WorkItemDraft?>(null) }
    var defaultProjectIdForNewItem by rememberSaveable { mutableStateOf<String?>(null) }
    var showQuickCaptureSheet by rememberSaveable { mutableStateOf(false) }
    var quickCaptureDefaultProjectId by rememberSaveable { mutableStateOf<String?>(null) }

    var inspectingWorkItemId by rememberSaveable { mutableStateOf<String?>(null) }
    var projectJumpOriginDestName by rememberSaveable { mutableStateOf<String?>(null) }
    var projectJumpOriginItemId by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingDeleteWorkItemId by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingDeleteWorkItem by remember { mutableStateOf<WorkItem?>(null) }
    LaunchedEffect(pendingDeleteWorkItem) { pendingDeleteWorkItemId = pendingDeleteWorkItem?.id }
    LaunchedEffect(pendingDeleteWorkItemId, successData) {
        if (pendingDeleteWorkItem == null && pendingDeleteWorkItemId != null) {
            pendingDeleteWorkItem = successData?.workItems?.firstOrNull { it.id == pendingDeleteWorkItemId }
        }
    }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var showFocusWallet by rememberSaveable { mutableStateOf(false) }
    var showScheduleChat by rememberSaveable { mutableStateOf(false) }
    val hostActivity = context as? FragmentActivity

    val runWithProjectUnlock: (Project, () -> Unit) -> Unit = { project, onUnlocked ->
        if (!project.protectedProject || project.id in unlockedProjectIds) {
            onUnlocked()
        } else if (hostActivity != null) {
            viewModel.projectLockController.authenticateAndUnlock(
                activity = hostActivity,
                projectId = project.id,
                title = "Unlock ${project.name}",
                onUnlocked = onUnlocked,
                onError = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } }
            )
        } else {
            scope.launch { snackbarHostState.showSnackbar("Unlock unavailable on this screen") }
        }
    }

    LaunchedEffect(isProjectDetailOpen, currentDestination) {
        if (!isProjectDetailOpen || currentDestination != PulseDestination.PROJECTS) {
            viewModel.projectLockController.lockAll()
        }
    }

    LaunchedEffect(launchAction, launchRoute, dashboardState) {
        if (launchAction == null || launchRoute != null) return@LaunchedEffect
        if (dashboardState !is UiState.Success<DashboardData>) return@LaunchedEffect
        when (launchAction) {
            MainActivity.ACTION_QUICK_CAPTURE -> {
                quickCaptureDefaultProjectId = null
                showQuickCaptureSheet = true
                onConsumeLaunchAction()
            }
            MainActivity.ACTION_NEW_WORK_ITEM -> {
                editingWorkItem = null
                pendingWorkItemDraft = null
                defaultProjectIdForNewItem = SharedRecurrenceEngine.INBOX_PROJECT_ID
                showWorkItemEditor = true
                onConsumeLaunchAction()
            }
        }
    }

    var hasNotificationPermission by remember {
        mutableStateOf(WorkSessionNotificationHelper.hasNotificationPermission(context))
    }
    var canPostPromoted by remember {
        mutableStateOf(WorkSessionNotificationHelper.canPostPromotedLiveUpdates(context))
    }
    var hasDndPolicyAccess by remember {
        mutableStateOf(FocusDndController.hasNotificationPolicyAccess(context))
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasNotificationPermission = WorkSessionNotificationHelper.hasNotificationPermission(context)
                canPostPromoted = WorkSessionNotificationHelper.canPostPromotedLiveUpdates(context)
                hasDndPolicyAccess = FocusDndController.hasNotificationPolicyAccess(context)
            } else if (event == Lifecycle.Event.ON_STOP) {
                viewModel.projectLockController.lockAll()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotificationPermission = granted
        canPostPromoted = WorkSessionNotificationHelper.canPostPromotedLiveUpdates(context)
        if (!granted) {
            scope.launch {
                snackbarHostState.showSnackbar("Allow notifications to show the live timer.")
            }
        }
    }

    val requestNotificationPermission: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    val userPhotoUrl = user.photoUrl?.toString().orEmpty()
    LaunchedEffect(
        successData,
        user.uid,
        user.displayName,
        user.email,
        userPhotoUrl,
        userPrefs.keepOverdueOnOriginalDate,
        userPrefs.hideOverdueInFocusSwitcher,
        userPrefs.hideOverdueInToday
    ) {
        if (successData != null) {
            withContext(Dispatchers.IO) {
                WidgetSnapshotStore.syncFromDashboard(
                    context = context,
                    userName = user.displayName ?: user.email ?: "",
                    projects = successData.projects,
                    workItems = successData.workItems,
                    hideOverdueInToday = userPrefs.hideOverdueInToday,
                    keepOverdueOnOriginalDate = userPrefs.keepOverdueOnOriginalDate
                )
                PhoneWearSyncManager.publishSnapshot(
                    context = context,
                    userId = user.uid,
                    userName = user.displayName.orEmpty(),
                    userEmail = user.email.orEmpty(),
                    projects = successData.allProjectsForSync,
                    workItems = successData.allWorkItemsForSync,
                    userPhotoUrl = userPhotoUrl
                )
            }
            ShortcutCoordinator.syncDynamicShortcuts(
                context = context,
                activeItem = successData.activeRunningItem,
                pausedItem = successData.pausedItem,
                queuedItems = successData.workItems.filter { it.statusEnum == WorkStatus.TODO }
            )
        }
    }

    val runningItem = successData?.activeRunningItem
    var lastPublishedRunningKey by remember { mutableStateOf<String?>(null) }
    var lastPublishedPhaseKey by remember { mutableStateOf<String?>(null) }
    var prismPhaseTrigger by remember { mutableLongStateOf(0L) }
    var prismRefreshTrigger by remember { mutableLongStateOf(0L) }
    var wasRefreshing by remember { mutableStateOf(false) }

    LaunchedEffect(isRefreshing) {
        if (wasRefreshing && !isRefreshing) {
            prismRefreshTrigger = System.nanoTime()
        }
        wasRefreshing = isRefreshing
    }

    LaunchedEffect(
        runningItem?.id,
        runningItem?.title,
        runningItem?.elapsedSeconds,
        runningItem?.phaseElapsedSeconds,
        runningItem?.pomodoroPhase,
        runningItem?.currentPeriodIndex,
        runningItem?.pomodoroWorkMinutes,
        runningItem?.pomodoroBreakMinutes,
        runningItem?.pomodoroWorkPeriods,
        runningItem?.pomodoroBreakCount,
        runningItem?.sessionStartedAtMillis,
        runningItem?.deadlineMillis,
        runningItem?.enableDndDuringFocus,
        hasNotificationPermission,
        hasDndPolicyAccess
    ) {
        if (runningItem != null && runningItem.statusEnum == WorkStatus.IN_PROGRESS) {
            val phaseKey = "${runningItem.id}|${runningItem.pomodoroPhase}|${runningItem.currentPeriodIndex}"
            if (lastPublishedPhaseKey != null && lastPublishedPhaseKey != phaseKey &&
                lastPublishedPhaseKey?.startsWith("${runningItem.id}|") == true
            ) {
                prismPhaseTrigger = System.nanoTime()
            }
            lastPublishedPhaseKey = phaseKey
            val runKey = "$phaseKey|${runningItem.sessionStartedAtMillis}|${runningItem.elapsedSeconds}|${runningItem.phaseElapsedSeconds}|${runningItem.enableDndDuringFocus}"
            val owningProject = successData.projectFor(runningItem.projectId)
            val isProtectedLocked = owningProject?.protectedProject == true && owningProject.id !in unlockedProjectIds
            val projName = if (isProtectedLocked) "Protected" else successData.projectNameFor(runningItem.projectId)
            val notifItem = if (isProtectedLocked) {
                runningItem.copy(
                    title = PublicAliasGenerator.displayTitle(
                        item = runningItem.toShared(),
                        project = owningProject?.toShared(),
                        unlockedProjectIds = unlockedProjectIds
                    )
                )
            } else {
                runningItem
            }
            if (lastPublishedRunningKey != runKey) {
                lastPublishedRunningKey = runKey
                withContext(Dispatchers.IO) {
                    PhoneWearSyncManager.publishLiveTimerFromWorkItem(
                        context = context,
                        item = notifItem,
                        projectName = projName,
                        eventUpdatedAtMillis = runningItem.updatedAt?.toDate()?.time ?: 0L
                    )
                }
            }
            FocusDndController.syncForSession(
                context = context,
                isRunning = true,
                isWorkPhase = runningItem.phaseEnum == PomodoroPhase.WORK,
                enableDndForTask = runningItem.enableDndDuringFocus
            )
            if (hasNotificationPermission) {
                WorkSessionForegroundService.syncActiveSession(context, notifItem, projName)
            }
        } else {
            if (lastPublishedRunningKey != null) {
                val stoppedId = lastPublishedPhaseKey?.substringBefore("|")
                val stoppedItem = stoppedId?.let { id ->
                    successData?.allWorkItemsForSync?.firstOrNull { it.id == id }
                }
                lastPublishedRunningKey = null
                lastPublishedPhaseKey = null
                withContext(Dispatchers.IO) {
                    PhoneWearSyncManager.publishLiveTimerFromWorkItem(
                        context = context,
                        item = stoppedItem,
                        projectName = stoppedItem?.let { successData?.projectNameFor(it.projectId) }.orEmpty(),
                        eventUpdatedAtMillis = stoppedItem?.updatedAt?.toDate()?.time ?: 0L
                    )
                }
            }
            WorkSessionForegroundService.stop(context)
            FocusDndController.clear(context)
        }
    }

    // Responsive navigation:
    // Phone Portrait -> Floating 4-tab pill bar + detached scalloped action button
    // Phone Landscape OR Tablet/Foldable -> Left 4-tab NavigationRail sidebar
    val configuration = LocalConfiguration.current
    val adaptiveInfo = currentWindowAdaptiveInfo()
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    val isMediumOrExpanded = adaptiveInfo.windowSizeClass.isWidthAtLeastBreakpoint(
        WindowSizeClass.WIDTH_DP_MEDIUM_LOWER_BOUND
    )
    val useNavRail = isLandscape || isMediumOrExpanded
    val isSearchActive = currentDestination == PulseDestination.SEARCH
    val useCollapsingHeader = !isLandscape && !isSearchActive

    val searchBackProgress = remember { Animatable(0f) }
    var searchBackEdge by remember { mutableIntStateOf(BackEventCompat.EDGE_LEFT) }
    val canExitSearch = isSearchActive && !showSettings && !showFocusWallet && !showQuickCaptureSheet && !showWorkItemEditor && !showProjectEditor && inspectingWorkItemId == null
    PredictiveBackHandler(
        enabled = canExitSearch
    ) { progressFlow ->
        try {
            progressFlow.collect { event ->
                searchBackEdge = event.swipeEdge
                searchBackProgress.snapTo(event.progress.coerceIn(0f, 1f))
            }
            searchBackProgress.snapTo(0f)
            haptics.select()
            currentDestination = lastPrimaryDestination
        } catch (_: CancellationException) {
            searchBackProgress.animateTo(0f, spring(stiffness = Spring.StiffnessMediumLow))
        }
    }

    LaunchedEffect(runningItem?.id, currentDestination) {
        if (runningItem != null || currentDestination != PulseDestination.FOCUS) {
            showFocusWallet = false
        }
    }

    val topBarScrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    LaunchedEffect(currentDestination, useCollapsingHeader) {
        topBarScrollBehavior.state.heightOffset = 0f
        topBarScrollBehavior.state.contentOffset = 0f
    }

    val startOrPauseHandler: (WorkItem) -> Unit = { item ->
        if (item.statusEnum == WorkStatus.IN_PROGRESS) {
            haptics.focusPause()
            viewModel.pauseSession(item)
        } else {
            haptics.focusStart()
            if (!hasNotificationPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
            viewModel.startSession(item, runningItem)
        }
    }

    val openEditWorkItem: (WorkItem) -> Unit = { item ->
        editingWorkItem = item
        pendingWorkItemDraft = null
        defaultProjectIdForNewItem = item.projectId
        showWorkItemEditor = true
    }

    val selectPrimaryDestination: (PulseDestination, Boolean) -> Unit = { dest, playHaptic ->
        projectJumpOriginDestName = null
        projectJumpOriginItemId = null
        lastPrimaryDestination = dest
        if (currentDestination != dest) {
            if (playHaptic) haptics.navTap(isReselect = false)
            currentDestination = dest
        } else if (dest == PulseDestination.PROJECTS) {
            if (isProjectDetailOpen) {
                if (playHaptic) haptics.navTap(isReselect = true)
                viewModel.selectProject(selectedProjectId, openDetail = false)
            } else if (viewingArchivedProjects) {
                if (playHaptic) haptics.navTap(isReselect = true)
                viewModel.setViewingArchivedProjects(false)
            }
        }
    }

    LaunchedEffect(launchRoute, dashboardState) {
        val route = launchRoute ?: return@LaunchedEffect
        val data = (dashboardState as? UiState.Success<DashboardData>)?.data ?: return@LaunchedEffect

        fun triggerNfcRipple() {
            if (!deviceHasNfc) return
            val origins = resolveNfcRippleOrigins(
                preference = userPrefs.nfcRippleOrigin,
                status = queryNfcHardwareStatus(context),
                displayRotation = queryDisplayRotation(context)
            )
            activeNfcRipple = NfcRippleEvent(
                id = System.nanoTime(),
                originUv = origins.first(),
                originUvs = origins
            )
        }

        fun dismissOverlaysForNavigation() {
            showSettings = false
            if (showNfcManager) {
                showNfcManager = false
                nfcInitialItem = null
                nfcInitialProject = null
                onRegisterNfcTagWriter(null)
            }
            showFocusWallet = false
            inspectingWorkItemId = null
        }

        fun openItem(itemId: String, autoStart: Boolean) {
            val item = data.workItems.firstOrNull { it.id == itemId }
                ?: data.allWorkItemsForSync.firstOrNull { it.id == itemId }
            if (item == null) {
                scope.launch { snackbarHostState.showSnackbar("Task could not be found.") }
                return
            }
            if (item.statusEnum == WorkStatus.DONE) {
                inspectingWorkItemId = item.id
                scope.launch { snackbarHostState.showSnackbar("\"${item.title}\" is already completed.") }
                return
            }
            viewModel.selectFocusCandidate(item.id)
            selectPrimaryDestination(PulseDestination.FOCUS, false)
            if (autoStart && item.statusEnum != WorkStatus.IN_PROGRESS) {
                startOrPauseHandler(item)
            }
        }

        fun openProject(projectId: String) {
            val project = data.projects.firstOrNull { it.id == projectId }
                ?: data.allProjectsForSync.firstOrNull { it.id == projectId }
            if (project == null) {
                scope.launch { snackbarHostState.showSnackbar("Project could not be found.") }
                return
            }
            selectPrimaryDestination(PulseDestination.PROJECTS, false)
            viewModel.setViewingArchivedProjects(project.archived)
            viewModel.selectProject(project.id, openDetail = true)
        }

        fun toggleFocus() {
            val active = data.activeRunningItem
            if (active != null) {
                startOrPauseHandler(active)
                return
            }
            val candidate = selectedFocusItemId?.let { id ->
                data.workItems.firstOrNull { it.id == id && it.statusEnum != WorkStatus.DONE }
            } ?: data.pausedItem
                ?: data.workItems.firstOrNull { it.statusEnum == WorkStatus.TODO }
            if (candidate != null) {
                viewModel.selectFocusCandidate(candidate.id)
                selectPrimaryDestination(PulseDestination.FOCUS, false)
                startOrPauseHandler(candidate)
            } else {
                selectPrimaryDestination(PulseDestination.FOCUS, false)
                scope.launch { snackbarHostState.showSnackbar("No open tasks to focus on.") }
            }
        }

        when (route) {
            is AppLaunchRoute.QuickCapture -> {
                quickCaptureDefaultProjectId = null
                showQuickCaptureSheet = true
            }
            is AppLaunchRoute.NewWorkItem -> {
                editingWorkItem = null
                pendingWorkItemDraft = null
                defaultProjectIdForNewItem = SharedRecurrenceEngine.INBOX_PROJECT_ID
                showWorkItemEditor = true
            }
            is AppLaunchRoute.OpenToday -> {
                dismissOverlaysForNavigation()
                selectPrimaryDestination(PulseDestination.TODAY, false)
            }
            is AppLaunchRoute.OpenFocus -> {
                dismissOverlaysForNavigation()
                selectPrimaryDestination(PulseDestination.FOCUS, false)
            }
            is AppLaunchRoute.ToggleFocus -> {
                dismissOverlaysForNavigation()
                toggleFocus()
            }
            is AppLaunchRoute.FocusItem -> {
                dismissOverlaysForNavigation()
                openItem(route.itemId, route.autoStart)
            }
            is AppLaunchRoute.OpenProject -> {
                dismissOverlaysForNavigation()
                openProject(route.projectId)
            }
            is AppLaunchRoute.NfcAction -> {
                if (deviceHasNfc) {
                    val payload = route.payload
                    triggerNfcRipple()
                    if (payload.tagId.isNotBlank()) {
                        val repo = nfcRepository
                        scope.launch { repo?.recordTagTap(payload.tagId) }
                    }
                    dismissOverlaysForNavigation()
                    when (payload.action) {
                        NfcTagActionType.FOCUS_AND_START -> openItem(payload.targetId, autoStart = true)
                        NfcTagActionType.FOCUS_SELECT -> openItem(payload.targetId, autoStart = false)
                        NfcTagActionType.OPEN_PROJECT -> openProject(payload.targetId)
                        NfcTagActionType.TOGGLE_FOCUS -> toggleFocus()
                        NfcTagActionType.QUICK_ADD -> {
                            quickCaptureDefaultProjectId = null
                            showQuickCaptureSheet = true
                        }
                    }
                }
            }
        }
        onConsumeLaunchRoute()
        onConsumeLaunchAction()
    }

    val showPrimaryAction = successData != null && !(currentDestination == PulseDestination.PROJECTS && viewingArchivedProjects)
    val onPrimaryActionClick: () -> Unit = {
        haptics.navTap(isReselect = false)
        if (userPrefs.useQuickCaptureFab) {
            quickCaptureDefaultProjectId = if (
                currentDestination == PulseDestination.PROJECTS &&
                isProjectDetailOpen &&
                selectedProjectId != null
            ) {
                selectedProjectId
            } else {
                null
            }
            showQuickCaptureSheet = true
        } else {
            editingWorkItem = null
            pendingWorkItemDraft = null
            defaultProjectIdForNewItem = SharedRecurrenceEngine.INBOX_PROJECT_ID
            showWorkItemEditor = true
        }
    }

    val contentWindowInsets = if (useNavRail) {
        WindowInsets.safeDrawing.only(
            WindowInsetsSides.End + WindowInsetsSides.Bottom
        )
    } else {
        WindowInsets.safeDrawing.only(
            WindowInsetsSides.Horizontal
        )
    }

    val topBarWindowInsets = if (useNavRail) {
        WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.End)
    } else {
        TopAppBarDefaults.windowInsets
    }

    val density = LocalDensity.current
    val imeBottomPx = WindowInsets.ime.getBottom(density)
    val navBarBottomDp = with(density) { WindowInsets.navigationBars.getBottom(density).toDp() }
    val showFloatingNavBar = !useNavRail && imeBottomPx == 0 && !isSearchActive && !showSettings && !showFocusWallet

    val scaffoldContent: @Composable () -> Unit = {
        Scaffold(
            modifier = if (useCollapsingHeader) {
                Modifier.nestedScroll(topBarScrollBehavior.nestedScrollConnection)
            } else {
                Modifier
            },
            containerColor = if (visualEffects.auroraBackdrop) Color.Transparent else MaterialTheme.colorScheme.background,
            contentColor = MaterialTheme.colorScheme.onBackground,
            contentWindowInsets = contentWindowInsets,
            snackbarHost = {
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = if (!useNavRail) {
                        Modifier.padding(bottom = navBarBottomDp + if (showFloatingNavBar) 84.dp else 8.dp)
                    } else {
                        Modifier
                    }
                ) { data ->
                    Snackbar(
                        snackbarData = data,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .clickable { data.dismiss() }
                            .testTag("dismissible_status_snackbar")
                    )
                }
            },
            topBar = {
                var showTopOverflowMenu by remember { mutableStateOf(false) }
                val barActions: @Composable () -> Unit = {
                    if (!isSearchActive) {
                        IconButton(
                            onClick = {
                                haptics.select()
                                if (currentDestination in PrimaryPulseDestinations) {
                                    lastPrimaryDestination = currentDestination
                                }
                                currentDestination = PulseDestination.SEARCH
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("top_bar_search_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = "Search tasks"
                            )
                        }
                    }
                    when (currentDestination) {
                        PulseDestination.PROJECTS -> {
                            IconButton(
                                onClick = {
                                    haptics.select()
                                    editingProject = null
                                    showProjectEditor = true
                                },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("top_bar_new_project_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = "New project"
                                )
                            }
                        }
                        PulseDestination.SEARCH -> {
                            IconButton(
                                onClick = {
                                    haptics.select()
                                    editingWorkItem = null
                                    pendingWorkItemDraft = null
                                    defaultProjectIdForNewItem = SharedRecurrenceEngine.INBOX_PROJECT_ID
                                    showWorkItemEditor = true
                                },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("top_bar_new_work_item_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = "New task"
                                )
                            }
                        }
                        else -> Unit
                    }

                    Box {
                        IconButton(
                            onClick = {
                                haptics.select()
                                showTopOverflowMenu = true
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("top_bar_overflow_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MoreVert,
                                contentDescription = "More actions"
                            )
                        }
                        DropdownMenu(
                            expanded = showTopOverflowMenu,
                            onDismissRequest = { showTopOverflowMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Quick add") },
                                leadingIcon = { Icon(Icons.Rounded.Bolt, contentDescription = null) },
                                onClick = {
                                    showTopOverflowMenu = false
                                    haptics.select()
                                    quickCaptureDefaultProjectId = null
                                    showQuickCaptureSheet = true
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("New task") },
                                leadingIcon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                                onClick = {
                                    showTopOverflowMenu = false
                                    haptics.select()
                                    editingWorkItem = null
                                    pendingWorkItemDraft = null
                                    defaultProjectIdForNewItem = SharedRecurrenceEngine.INBOX_PROJECT_ID
                                    showWorkItemEditor = true
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("New project") },
                                leadingIcon = { Icon(Icons.Rounded.Folder, contentDescription = null) },
                                onClick = {
                                    showTopOverflowMenu = false
                                    haptics.select()
                                    editingProject = null
                                    showProjectEditor = true
                                }
                            )
                            HorizontalDivider()
                            DropdownMenuItem(
                                text = { Text("Settings") },
                                leadingIcon = { Icon(Icons.Rounded.Settings, contentDescription = null) },
                                onClick = {
                                    showTopOverflowMenu = false
                                    haptics.select()
                                    showSettings = true
                                }
                            )
                        }
                    }

                    val initials = (user.displayName?.firstOrNull()
                        ?: user.email?.firstOrNull()
                        ?: 'T').uppercaseChar().toString()
                    IconButton(
                        onClick = {
                            haptics.select()
                            showSettings = true
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("account_menu_button")
                    ) {
                        GoogleProfileAvatar(
                            photoUrl = userPhotoUrl,
                            initials = initials,
                            size = 34.dp,
                            contentDescription = "Account and settings"
                        )
                    }
                }

                val barContainer = if (visualEffects.auroraBackdrop) Color.Transparent else MaterialTheme.colorScheme.background
                if (useCollapsingHeader) {
                    CollapsingTitleTopBar(
                        title = stringResource(currentDestination.labelRes),
                        scrollBehavior = topBarScrollBehavior,
                        expandedHeight = 124.dp,
                        windowInsets = topBarWindowInsets,
                        containerColor = barContainer,
                        titleColor = MaterialTheme.colorScheme.onBackground,
                        actions = { barActions() }
                    )
                } else {
                    TopAppBar(
                        windowInsets = topBarWindowInsets,
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = barContainer,
                            scrolledContainerColor = if (visualEffects.auroraBackdrop) {
                                MaterialTheme.colorScheme.background.copy(alpha = 0.88f)
                            } else {
                                MaterialTheme.colorScheme.background
                            },
                            navigationIconContentColor = MaterialTheme.colorScheme.onBackground,
                            titleContentColor = MaterialTheme.colorScheme.onBackground,
                            actionIconContentColor = MaterialTheme.colorScheme.onBackground
                        ),
                        navigationIcon = {
                            if (isSearchActive) {
                                IconButton(
                                    onClick = {
                                        haptics.select()
                                        currentDestination = lastPrimaryDestination
                                    },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("search_back_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                        contentDescription = "Back"
                                    )
                                }
                            }
                        },
                        title = {
                            Text(
                                text = stringResource(currentDestination.labelRes),
                                style = MaterialTheme.typography.headlineSmall.copy(
                                    fontSize = 26.sp,
                                    lineHeight = 32.sp
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        actions = { barActions() }
                    )
                }
            },
            floatingActionButton = {
                if (useNavRail && showPrimaryAction) {
                    val showChatBubble = currentDestination == PulseDestination.TODAY || currentDestination == PulseDestination.SCHEDULE
                    val fabInteraction = remember { MutableInteractionSource() }
                    var fabClickCount by remember { mutableIntStateOf(0) }
                    val (shellRotation, iconTilt) = rememberCookieFabRotation(fabInteraction, fabClickCount)
                    val isQuickCaptureFab = userPrefs.useQuickCaptureFab
                    val actionIcon = if (isQuickCaptureFab) Icons.Rounded.Bolt else Icons.Rounded.Add
                    val actionDescription = if (isQuickCaptureFab) "Quick add" else "Add task"
                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (showChatBubble) {
                            androidx.compose.material3.SmallFloatingActionButton(
                                onClick = {
                                    haptics.select()
                                    showScheduleChat = true
                                },
                                shape = CircleShape,
                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("open_schedule_chat_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = "Planner chat"
                                )
                            }
                        }
                    AnimatedContent(
                        targetState = isFabExpanded,
                        transitionSpec = {
                            (fadeIn(tween(180)) + scaleIn(initialScale = 0.88f, animationSpec = tween(180)))
                                .togetherWith(
                                    fadeOut(tween(140)) + scaleOut(targetScale = 0.88f, animationSpec = tween(140))
                                )
                        },
                        contentAlignment = Alignment.CenterEnd,
                        label = "rail_fab_shape"
                    ) { expanded ->
                        if (expanded) {
                            ExtendedFloatingActionButton(
                                onClick = {
                                    fabClickCount++
                                    onPrimaryActionClick()
                                },
                                expanded = true,
                                interactionSource = fabInteraction,
                                shape = RoundedCornerShape(24.dp),
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                                icon = {
                                    Icon(
                                        imageVector = actionIcon,
                                        contentDescription = actionDescription,
                                        modifier = Modifier.graphicsLayer { rotationZ = iconTilt }
                                    )
                                },
                                text = {
                                    Text(
                                        text = if (isQuickCaptureFab) "Quick add" else "New task",
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                },
                                modifier = Modifier
                                    .bouncyPressScale(fabInteraction)
                                    .testTag("main_fab")
                            )
                        } else {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(58.dp)
                                    .bouncyPressScale(fabInteraction, pressedScale = 0.90f)
                                    .clip(ExpressiveCookieShape)
                                    .clickable(
                                        interactionSource = fabInteraction,
                                        indication = ripple(bounded = true),
                                        role = Role.Button,
                                        onClick = {
                                            fabClickCount++
                                            onPrimaryActionClick()
                                        }
                                    )
                                    .testTag("main_fab")
                            ) {
                                Surface(
                                    shape = ExpressiveCookieShape,
                                    color = MaterialTheme.colorScheme.primary,
                                    shadowElevation = 6.dp,
                                    modifier = Modifier
                                        .size(58.dp)
                                        .graphicsLayer { rotationZ = shellRotation }
                                ) {}
                                Icon(
                                    imageVector = actionIcon,
                                    contentDescription = actionDescription,
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier
                                        .size(26.dp)
                                        .graphicsLayer { rotationZ = iconTilt }
                                )
                            }
                        }
                    }
                    }
                }
            }
        ) { innerPadding ->
            CompositionLocalProvider(
                LocalCollapsingTopBarScrollBehavior provides (if (useCollapsingHeader) topBarScrollBehavior else null)
            ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .consumeWindowInsets(innerPadding)
                    .imePadding()
            ) {
                when (val state = dashboardState) {
                    UiState.Loading -> {
                        if (visualEffects.shimmerLoading) {
                            TaskPulseLoadingSkeleton(modifier = Modifier.fillMaxSize())
                        } else {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                ContainedLoadingIndicator(modifier = Modifier.size(64.dp))
                            }
                        }
                    }

                    is UiState.Error -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Surface(
                                shape = RoundedCornerShape(24.dp),
                                color = MaterialTheme.colorScheme.errorContainer,
                                contentColor = MaterialTheme.colorScheme.onErrorContainer
                            ) {
                                Text(
                                    text = state.message,
                                    style = MaterialTheme.typography.bodyLarge,
                                    modifier = Modifier.padding(20.dp)
                                )
                            }
                        }
                    }

                    is UiState.Success -> {
                        val data = state.data
                        val realItemFor: (WorkItem) -> WorkItem = { candidate ->
                            data.workItems.firstOrNull { it.id == candidate.id }
                                ?: data.allWorkItemsForSync.firstOrNull { it.id == candidate.id }
                                ?: candidate
                        }
                        val maskItemIfLocked: (WorkItem) -> WorkItem = { item ->
                            val proj = data.projectFor(item.projectId)
                            if (proj != null && PublicAliasGenerator.isProjectLocked(proj.toShared(), unlockedProjectIds)) {
                                item.copy(
                                    title = PublicAliasGenerator.displayTitle(
                                        item = item.toShared(),
                                        project = proj.toShared(),
                                        unlockedProjectIds = unlockedProjectIds
                                    ),
                                    notes = ""
                                )
                            } else {
                                item
                            }
                        }
                        val maskedWorkItems = remember(data.workItems, data.projects, unlockedProjectIds) {
                            data.workItems.map(maskItemIfLocked)
                        }
                        val displayData = remember(data, maskedWorkItems, unlockedProjectIds) {
                            data.copy(
                                workItems = maskedWorkItems,
                                activeRunningItem = data.activeRunningItem?.let(maskItemIfLocked),
                                pausedItem = data.pausedItem?.let(maskItemIfLocked)
                            )
                        }
                        val safeStartOrPause: (WorkItem) -> Unit = { startOrPauseHandler(realItemFor(it)) }
                        val safeEditItem: (WorkItem) -> Unit = { candidate ->
                            val real = realItemFor(candidate)
                            val proj = data.projectFor(real.projectId)
                            if (proj != null && proj.protectedProject && proj.id !in unlockedProjectIds) {
                                runWithProjectUnlock(proj) { openEditWorkItem(real) }
                            } else {
                                openEditWorkItem(real)
                            }
                        }
                        val onRefreshWorkspace: () -> Unit = {
                            viewModel.refreshFromCloud {
                                withContext(Dispatchers.IO) {
                                    WidgetSnapshotStore.syncFromRepository(context)
                                    PhoneWearSyncManager.publishFromRepository(context)
                                }
                                if (userPrefs.workloadSuggestionsEnabled) {
                                    viewModel.ensureWorkloadInsight(
                                        data = data,
                                        nowMillis = System.currentTimeMillis(),
                                        hideOverdue = hideOverdueInToday,
                                        suggestionsEnabled = true,
                                        aiCoreEnabled = userPrefs.aiCoreSuggestionsEnabled,
                                        forceRefresh = true
                                    )
                                }
                            }
                        }
                        saveableStateHolder.SaveableStateProvider(currentDestination.name) {
                            when (currentDestination) {
                                PulseDestination.FOCUS -> FocusScreen(
                                    data = displayData,
                                    nowMillis = nowMillis,
                                    hasNotificationPermission = hasNotificationPermission,
                                    canPostPromotedLiveUpdates = canPostPromoted,
                                    isAndroid16OrAbove = Build.VERSION.SDK_INT >= 36,
                                    selectedFocusItemId = selectedFocusItemId,
                                    hideOverdueInFocusSwitcher = userPrefs.hideOverdueInFocusSwitcher,
                                    workloadSuggestionsEnabled = userPrefs.workloadSuggestionsEnabled,
                                    aiCoreSuggestionsEnabled = userPrefs.aiCoreSuggestionsEnabled,
                                    cachedFocusCoaching = focusCoachingState.coaching,
                                    isFocusCoachingLoading = focusCoachingState.isLoading,
                                    onRequestFocusCoaching = { activeItem, openTodayCount, overdueCount, completedTodayCount, focusedTodayMinutes ->
                                        viewModel.ensureFocusCoaching(
                                            activeOrTopItem = activeItem,
                                            data = displayData,
                                            nowMillis = nowMillis,
                                            openTodayCount = openTodayCount,
                                            overdueCount = overdueCount,
                                            completedTodayCount = completedTodayCount,
                                            focusedTodayMinutes = focusedTodayMinutes,
                                            suggestionsEnabled = userPrefs.workloadSuggestionsEnabled,
                                            aiCoreEnabled = userPrefs.aiCoreSuggestionsEnabled
                                        )
                                    },
                                    onSelectFocusItem = viewModel::selectFocusCandidate,
                                    onOpenFocusWallet = { showFocusWallet = true },
                                    onRequestNotificationPermission = requestNotificationPermission,
                                    onOpenLiveUpdateSettings = {
                                        context.startActivity(
                                            WorkSessionNotificationHelper.createLiveUpdatesSettingsIntent(context)
                                        )
                                    },
                                    onStartOrPauseItem = safeStartOrPause,
                                    onAdvancePhase = { viewModel.advancePhase(realItemFor(it)) },
                                    onCompleteItem = { viewModel.completeSession(realItemFor(it)) },
                                    onReopenItem = { viewModel.reopenWorkItem(realItemFor(it)) },
                                    onInspectItem = { inspectingWorkItemId = it.id },
                                    onDuplicateItem = { viewModel.duplicateWorkItem(realItemFor(it)) },
                                    onDeleteItem = { pendingDeleteWorkItem = realItemFor(it) },
                                    onCreateWorkItem = {
                                        editingWorkItem = null
                                        pendingWorkItemDraft = null
                                        defaultProjectIdForNewItem = SharedRecurrenceEngine.INBOX_PROJECT_ID
                                        showWorkItemEditor = true
                                    },
                                    onContinueToday = { viewModel.continueToday(realItemFor(it)) },
                                    onMoveToTomorrow = { viewModel.moveToTomorrow(realItemFor(it)) },
                                    onResetSession = { viewModel.resetWorkSession(realItemFor(it)) },
                                    isRefreshing = isRefreshing,
                                    onRefresh = onRefreshWorkspace,
                                    onFabExpandedChange = { isFabExpanded = it }
                                )

                                PulseDestination.TODAY -> TodayScreen(
                                    data = displayData,
                                    nowMillis = nowMillis,
                                    hideOverdue = hideOverdueInToday,
                                    onSetHideOverdue = { hide ->
                                        viewModel.setHideOverdueInToday(hide)
                                        scope.launch { prefsStore.setHideOverdueInToday(hide) }
                                    },
                                    onStartOrPauseItem = safeStartOrPause,
                                    onAdvancePhase = { viewModel.advancePhase(realItemFor(it)) },
                                    onCompleteItem = { viewModel.completeSession(realItemFor(it)) },
                                    onInspectItem = { inspectingWorkItemId = it.id },
                                    onEditItem = safeEditItem,
                                    onPostponeItem = { viewModel.postponeWorkItem(realItemFor(it)) },
                                    onDuplicateItem = { viewModel.duplicateWorkItem(realItemFor(it)) },
                                    onDeleteItem = { pendingDeleteWorkItem = realItemFor(it) },
                                    onCreateWorkItem = {
                                        editingWorkItem = null
                                        pendingWorkItemDraft = null
                                        defaultProjectIdForNewItem = SharedRecurrenceEngine.INBOX_PROJECT_ID
                                        showWorkItemEditor = true
                                    },
                                    onOpenQuickCapture = {
                                        quickCaptureDefaultProjectId = null
                                        showQuickCaptureSheet = true
                                    },
                                    useQuickCaptureForAdd = userPrefs.useQuickCaptureFab,
                                    workloadSuggestionsEnabled = userPrefs.workloadSuggestionsEnabled,
                                    aiCoreSuggestionsEnabled = userPrefs.aiCoreSuggestionsEnabled,
                                    cachedWorkloadInsight = workloadInsightState.insight,
                                    isWorkloadInsightLoading = workloadInsightState.isLoading,
                                    onRequestWorkloadInsight = { forceRefresh ->
                                        viewModel.ensureWorkloadInsight(
                                            data = displayData,
                                            nowMillis = nowMillis,
                                            hideOverdue = hideOverdueInToday,
                                            suggestionsEnabled = userPrefs.workloadSuggestionsEnabled,
                                            aiCoreEnabled = userPrefs.aiCoreSuggestionsEnabled,
                                            forceRefresh = forceRefresh
                                        )
                                    },
                                    isRefreshing = isRefreshing,
                                    onRefresh = onRefreshWorkspace,
                                    onFabExpandedChange = { isFabExpanded = it }
                                )

                                PulseDestination.SCHEDULE -> ScheduleScreen(
                                    data = displayData,
                                    nowMillis = nowMillis,
                                    keepOverdueOnOriginalDate = userPrefs.keepOverdueOnOriginalDate,
                                    onStartOrPauseItem = safeStartOrPause,
                                    onAdvancePhase = { viewModel.advancePhase(realItemFor(it)) },
                                    onCompleteItem = { viewModel.completeSession(realItemFor(it)) },
                                    onReopenItem = { viewModel.reopenWorkItem(realItemFor(it)) },
                                    onInspectItem = { inspectingWorkItemId = it.id },
                                    onEditItem = safeEditItem,
                                    onPostponeItem = { viewModel.postponeWorkItem(realItemFor(it)) },
                                    onDuplicateItem = { viewModel.duplicateWorkItem(realItemFor(it)) },
                                    onDeleteItem = { pendingDeleteWorkItem = realItemFor(it) },
                                    onAddWorkItem = {
                                        editingWorkItem = null
                                        pendingWorkItemDraft = null
                                        defaultProjectIdForNewItem = SharedRecurrenceEngine.INBOX_PROJECT_ID
                                        showWorkItemEditor = true
                                    },
                                    onContinueToday = { viewModel.continueToday(realItemFor(it)) },
                                    onMoveToTomorrow = { viewModel.moveToTomorrow(realItemFor(it)) },
                                    onResetSession = { viewModel.resetWorkSession(realItemFor(it)) },
                                    isRefreshing = isRefreshing,
                                    onRefresh = onRefreshWorkspace,
                                    onFabExpandedChange = { isFabExpanded = it }
                                )

                                PulseDestination.PROJECTS -> ProjectsScreen(
                                    data = data,
                                    nowMillis = nowMillis,
                                    onCreateProject = {
                                        editingProject = null
                                        showProjectEditor = true
                                    },
                                    onEditProject = { proj ->
                                        runWithProjectUnlock(proj) {
                                            editingProject = proj
                                            showProjectEditor = true
                                        }
                                    },
                                    onDeleteProject = { proj, items ->
                                        viewModel.deleteProject(proj, items)
                                    },
                                    onAddWorkItemForProject = { projId ->
                                        editingWorkItem = null
                                        pendingWorkItemDraft = null
                                        defaultProjectIdForNewItem = projId
                                        showWorkItemEditor = true
                                    },
                                    onStartOrPauseItem = startOrPauseHandler,
                                    onAdvancePhase = { viewModel.advancePhase(it) },
                                    onCompleteItem = { viewModel.completeSession(it) },
                                    onReopenItem = { viewModel.reopenWorkItem(it) },
                                    onInspectItem = { inspectingWorkItemId = it.id },
                                    onEditItem = openEditWorkItem,
                                    onPostponeItem = { viewModel.postponeWorkItem(it) },
                                    onDuplicateItem = { viewModel.duplicateWorkItem(it) },
                                    onDeleteItem = { pendingDeleteWorkItem = it },
                                    onArchiveProject = { proj -> viewModel.setProjectArchived(proj, archived = true) },
                                    onUnarchiveProject = { proj -> viewModel.setProjectArchived(proj, archived = false) },
                                    onPinProjectToHomeScreen = if (canPinShortcuts) {
                                        { proj ->
                                            val ok = ShortcutCoordinator.requestPinProjectShortcut(context, proj)
                                            if (!ok) {
                                                scope.launch {
                                                    snackbarHostState.showSnackbar("Your launcher didn't allow pinning this shortcut.")
                                                }
                                            }
                                        }
                                    } else null,
                                    onWriteProjectNfcTag = if (deviceHasNfc) {
                                        { proj ->
                                            nfcInitialItem = null
                                            nfcInitialProject = proj
                                            showNfcManager = true
                                        }
                                    } else null,
                                    selectedProjectId = selectedProjectId,
                                    onOpenProjectDetail = { projId, open ->
                                        val proj = projId?.let { data.projectFor(it) }
                                        if (open && proj != null && proj.protectedProject && proj.id !in unlockedProjectIds) {
                                            runWithProjectUnlock(proj) {
                                                viewModel.selectProject(projId, true)
                                            }
                                        } else {
                                            if (!open) viewModel.projectLockController.lockAll()
                                            viewModel.selectProject(projId, open)
                                        }
                                    },
                                    isProjectDetailOpen = isProjectDetailOpen,
                                    viewingArchivedProjects = viewingArchivedProjects,
                                    onSetViewingArchivedProjects = viewModel::setViewingArchivedProjects,
                                    projectItemFilters = projectItemFilters,
                                    onSetProjectItemFilter = viewModel::setProjectItemFilter,
                                    projectSortOrders = projectSortOrders,
                                    onSetProjectSortOrder = viewModel::setProjectSortOrder,
                                    onNavigateBackFromJump = if (projectJumpOriginDestName != null) {
                                        {
                                            val originDest = PulseDestination.entries.firstOrNull {
                                                it.name == projectJumpOriginDestName
                                            }
                                            val originItemId = projectJumpOriginItemId
                                            projectJumpOriginDestName = null
                                            projectJumpOriginItemId = null
                                            if (originDest != null) {
                                                currentDestination = originDest
                                                inspectingWorkItemId = originItemId
                                            }
                                        }
                                    } else {
                                        null
                                    },
                                    isRefreshing = isRefreshing,
                                    onRefresh = onRefreshWorkspace,
                                    onFabExpandedChange = { isFabExpanded = it }
                                )

                                PulseDestination.SEARCH -> {
                                    val sbp = searchBackProgress.value
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .graphicsLayer {
                                                if (sbp > 0.001f) {
                                                    val s = 1f - 0.07f * sbp
                                                    scaleX = s
                                                    scaleY = s
                                                    alpha = 1f - 0.16f * sbp
                                                    val dir = if (searchBackEdge == BackEventCompat.EDGE_LEFT) 1f else -1f
                                                    translationX = dir * size.width * 0.07f * sbp
                                                }
                                            }
                                    ) {
                                        SearchScreen(
                                            data = displayData,
                                            nowMillis = nowMillis,
                                            onStartOrPauseItem = safeStartOrPause,
                                            onAdvancePhase = { viewModel.advancePhase(realItemFor(it)) },
                                            onCompleteItem = { viewModel.completeSession(realItemFor(it)) },
                                            onReopenItem = { viewModel.reopenWorkItem(realItemFor(it)) },
                                            onInspectItem = { inspectingWorkItemId = it.id },
                                            onEditItem = safeEditItem,
                                            onPostponeItem = { viewModel.postponeWorkItem(realItemFor(it)) },
                                            onDuplicateItem = { viewModel.duplicateWorkItem(realItemFor(it)) },
                                            onDeleteItem = { pendingDeleteWorkItem = realItemFor(it) },
                                            onCreateWorkItem = {
                                                editingWorkItem = null
                                                pendingWorkItemDraft = null
                                                defaultProjectIdForNewItem = SharedRecurrenceEngine.INBOX_PROJECT_ID
                                                showWorkItemEditor = true
                                            },
                                            filter = searchFilter,
                                            onUpdateQuery = viewModel::updateSearchQuery,
                                            onSetStatus = viewModel::setSearchStatus,
                                            onTogglePriority = viewModel::toggleSearchPriority,
                                            onSetDueWindow = viewModel::setSearchDueWindow,
                                            onToggleProjectId = viewModel::toggleSearchProjectId,
                                            onClearAll = viewModel::clearAllSearch,
                                            isRefreshing = isRefreshing,
                                            onRefresh = onRefreshWorkspace,
                                            onFabExpandedChange = { isFabExpanded = it },
                                            escapeEnabled = canExitSearch && pendingDeleteWorkItem == null && spotlightPick == null,
                                            onExitSearch = {
                                                haptics.select()
                                                currentDestination = lastPrimaryDestination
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
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onSizeChanged { rootSizePx = it }
    ) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .nfcRippleContentRefraction(
                event = activeNfcRipple,
                progress = activeNfcRippleProgress,
                reducedMotion = reducedMotion
            )
    ) {
    AuroraBackdropHost(
        enabled = visualEffects.auroraBackdrop,
        reducedMotion = reducedMotion,
        modifier = Modifier.fillMaxSize()
    )
    val orbItem = runningItem ?: successData?.workItems?.firstOrNull {
        it.statusEnum == WorkStatus.PAUSED && it.id == selectedFocusItemId
    } ?: successData?.workItems?.firstOrNull { it.statusEnum == WorkStatus.PAUSED }
    val orbSnap = orbItem?.computePomodoroSnapshot(nowMillis)
    val orbState = SharedOpticalSpecs.resolveOrbState(
        hasActiveOrPaused = orbItem != null,
        isRunning = orbItem?.statusEnum == WorkStatus.IN_PROGRESS,
        isBreakPhase = orbSnap?.currentPhase == PomodoroPhase.BREAK,
        isOvertime = (orbSnap?.overtimeSeconds ?: 0L) > 0L
    )
    val orbAccent = orbItem?.let { successData?.projectFor(it.projectId)?.accent?.vibrantColor(LocalIsDarkTheme.current) }
    BreathingFocusOrbBackdrop(
        orbState = orbState,
        visible = currentDestination == PulseDestination.FOCUS && !showSettings && !showFocusWallet && !isSearchActive,
        enabled = visualEffects.breathingFocusOrb,
        projectAccent = orbAccent,
        reducedMotion = reducedMotion,
        modifier = Modifier.fillMaxSize()
    )
    if (useNavRail) {
        NavigationSuiteScaffoldLayout(
            layoutType = NavigationSuiteType.NavigationRail,
            navigationSuite = {
                val suiteColors = NavigationSuiteDefaults.colors(
                    navigationRailContainerColor = Color.Transparent,
                    navigationRailContentColor = MaterialTheme.colorScheme.onSurface
                )
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.fillMaxHeight()
                ) {
                    val isCompactHeightRail = configuration.screenHeightDp < 520
                    Box(
                        modifier = Modifier
                            .windowInsetsPadding(
                                WindowInsets.safeDrawing.only(WindowInsetsSides.Start + WindowInsetsSides.Vertical)
                            )
                            .then(
                                if (isCompactHeightRail) {
                                    Modifier
                                        .verticalScroll(rememberScrollState())
                                        .padding(top = 8.dp, bottom = 8.dp)
                                } else {
                                    Modifier.padding(top = 64.dp)
                                }
                            )
                    ) {
                        NavigationSuite(
                            layoutType = NavigationSuiteType.NavigationRail,
                            colors = suiteColors
                        ) {
                            PrimaryPulseDestinations.forEach { dest ->
                                val selected = currentDestination == dest
                                val label = context.getString(dest.labelRes)
                                item(
                                    selected = selected,
                                    onClick = { selectPrimaryDestination(dest, true) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = label
                                        )
                                    },
                                    label = { Text(label) },
                                    modifier = Modifier.testTag("nav_item_${dest.name.lowercase()}")
                                )
                            }
                        }
                    }
                }
            },
            content = scaffoldContent
        )
    } else {
        val navBackdropLayer = rememberGraphicsLayer()
        val canBlurBackdrop = userPrefs.floatingNavBarBlur && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !showFocusWallet
        var rootHeightPx by remember { mutableIntStateOf(0) }
        var navOverlayHeightPx by remember { mutableIntStateOf(0) }
        val surfaceTint = MaterialTheme.colorScheme.background

        Box(
            modifier = Modifier
                .fillMaxSize()
                .onSizeChanged { rootHeightPx = it.height }
                .then(
                    if (canBlurBackdrop) {
                        Modifier.drawWithContent {
                            if (size.width > 0f && size.height > 0f) {
                                navBackdropLayer.record {
                                    this@drawWithContent.drawContent()
                                }
                                drawLayer(navBackdropLayer)
                            } else {
                                drawContent()
                            }
                        }
                    } else {
                        Modifier
                    }
                )
        ) {
            scaffoldContent()
        }

        AnimatedVisibility(
            visible = showFloatingNavBar,
            enter = fadeIn() + slideInVertically { it / 2 },
            exit = fadeOut() + slideOutVertically { it / 2 },
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            Box(
                contentAlignment = Alignment.BottomCenter,
                modifier = Modifier
                    .fillMaxWidth()
                    .onSizeChanged { navOverlayHeightPx = it.height }
            ) {
                if (canBlurBackdrop && rootHeightPx > 0 && navOverlayHeightPx > 0) {
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                            .drawWithContent {
                                drawContent()
                                drawRect(
                                    brush = Brush.verticalGradient(
                                        0f to Color.Transparent,
                                        0.34f to Color.Black,
                                        1f to Color.Black
                                    ),
                                    blendMode = BlendMode.DstIn
                                )
                            }
                    ) {
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .clipToBounds()
                                .blur(radius = 24.dp, edgeTreatment = BlurredEdgeTreatment.Rectangle)
                                .drawWithContent {
                                    // Opaque base + rectangle-clamped blur prevents TileMode.DECAL from
                                    // fading the bottom edge back to transparent over the sharp list below.
                                    drawRect(color = surfaceTint)
                                    val offsetY = (rootHeightPx - navOverlayHeightPx).coerceAtLeast(0).toFloat()
                                    translate(top = -offsetY) {
                                        drawLayer(navBackdropLayer)
                                    }
                                }
                        )
                    }
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(
                                Brush.verticalGradient(
                                    0f to Color.Transparent,
                                    0.40f to surfaceTint.copy(alpha = 0.34f),
                                    1f to surfaceTint.copy(alpha = 0.72f)
                                )
                            )
                    )
                }
                val showPortraitChatBubble = successData != null && !showSettings && !showFocusWallet &&
                    (currentDestination == PulseDestination.TODAY || currentDestination == PulseDestination.SCHEDULE) &&
                    snackbarHostState.currentSnackbarData == null
                AnimatedVisibility(
                    visible = showPortraitChatBubble,
                    enter = fadeIn(animationSpec = tween(180)) + scaleIn(initialScale = 0.85f),
                    exit = fadeOut(animationSpec = tween(140)) + scaleOut(targetScale = 0.85f),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 20.dp, bottom = navBarBottomDp + 96.dp)
                ) {
                    androidx.compose.material3.SmallFloatingActionButton(
                        onClick = {
                            haptics.select()
                            showScheduleChat = true
                        },
                        shape = CircleShape,
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("open_schedule_chat_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = "Planner chat"
                        )
                    }
                }
                PulseFloatingNavBar(
                    destinations = PrimaryPulseDestinations,
                    currentDestination = currentDestination,
                    onSelectDestination = { dest -> selectPrimaryDestination(dest, false) },
                    showActionButton = showPrimaryAction,
                    isQuickCaptureAction = userPrefs.useQuickCaptureFab,
                    onActionClick = onPrimaryActionClick,
                    useBlur = canBlurBackdrop,
                    modifier = if (canBlurBackdrop) Modifier.padding(top = 14.dp) else Modifier
                )
            }
        }
    }

    if (showScheduleChat && successData != null) {
        ScheduleChatSheet(
            data = successData,
            nowMillis = nowMillis,
            unlockedProjectIds = unlockedProjectIds,
            aiCoreEnabled = userPrefs.aiCoreSuggestionsEnabled,
            onDismiss = { showScheduleChat = false },
            onApproveDraft = { parsed ->
                viewModel.quickCreateFromNlp(
                    parsed = parsed,
                    projects = successData.projects,
                    notes = "",
                    fallbackProjectId = SharedRecurrenceEngine.INBOX_PROJECT_ID
                )
            },
            onEditDraft = { draft ->
                editingWorkItem = null
                pendingWorkItemDraft = draft
                defaultProjectIdForNewItem = draft.projectId ?: SharedRecurrenceEngine.INBOX_PROJECT_ID
                showWorkItemEditor = true
            }
        )
    }

    if (showProjectEditor) {
        ProjectEditorSheet(
            existingProject = editingProject,
            onDismiss = { showProjectEditor = false },
            onSave = { name, desc, color, icon, deadline, autoDelete, protectedProj ->
                viewModel.saveProject(
                    existingProjectId = editingProject?.id,
                    name = name,
                    description = desc,
                    color = color,
                    icon = icon,
                    deadlineMillis = deadline,
                    autoDeleteOnComplete = autoDelete,
                    protectedProject = protectedProj
                ) {
                    showProjectEditor = false
                }
            }
        )
    }

    if (showWorkItemEditor && successData != null) {
        WorkItemEditorSheet(
            projects = successData.projects,
            allWorkItems = successData.workItems,
            defaultProjectId = defaultProjectIdForNewItem,
            existingItem = editingWorkItem,
            initialDraft = pendingWorkItemDraft,
            defaultWorkMinutes = userPrefs.defaultWorkMinutes,
            defaultBreakMinutes = userPrefs.defaultBreakMinutes,
            defaultWorkPeriods = userPrefs.defaultWorkPeriods,
            onDismiss = {
                showWorkItemEditor = false
                pendingWorkItemDraft = null
            },
            onSave = { projId, title, notes, priority, startMillis, hasTime, workMins, breakMins, workPeriods, breakCount, deadline, deadlineHasTime, recurrenceType, recurrenceDaysMask, recurrenceIntervalDays, recurrenceMaxCount, recurrenceEndAfterDays, recurrenceEndAnchorMillis ->
                viewModel.saveWorkItem(
                    existingItem = editingWorkItem,
                    projectId = projId,
                    title = title,
                    notes = notes,
                    priority = priority,
                    scheduledStartMillis = startMillis,
                    scheduleHasTime = hasTime,
                    pomodoroWorkMinutes = workMins,
                    pomodoroBreakMinutes = breakMins,
                    pomodoroWorkPeriods = workPeriods,
                    pomodoroBreakCount = breakCount,
                    deadlineMillis = deadline,
                    deadlineHasTime = deadlineHasTime,
                    recurrenceType = recurrenceType,
                    recurrenceDaysMask = recurrenceDaysMask,
                    recurrenceIntervalDays = recurrenceIntervalDays,
                    recurrenceMaxCount = recurrenceMaxCount,
                    recurrenceEndAfterDays = recurrenceEndAfterDays,
                    recurrenceEndAnchorMillis = recurrenceEndAnchorMillis,
                    enableDndDuringFocus = pendingEditorDndEnabled.value,
                    cardFinishOverride = pendingEditorCardFinishOverride.value
                ) { ok ->
                    if (ok) {
                        showWorkItemEditor = false
                        pendingWorkItemDraft = null
                    }
                }
            },
            onEnableDndDuringFocusCommit = { enabled ->
                pendingEditorDndEnabled.value = enabled
            },
            onCardFinishOverrideCommit = { finish ->
                pendingEditorCardFinishOverride.value = finish
            }
        )
    }

    val walletMinuteBucket = nowMillis / 60_000L
    val walletBucketNowMillis = walletMinuteBucket * 60_000L
    val cachedWalletCandidates = remember(
        successData?.workItems,
        walletMinuteBucket,
        userPrefs.hideOverdueInFocusSwitcher,
        showFocusWallet,
        inspectingWorkItemId != null && userPrefs.mediaPlayerDetailView
    ) {
        val data = successData
        if (data == null || (!showFocusWallet && (inspectingWorkItemId == null || !userPrefs.mediaPlayerDetailView))) {
            emptyList()
        } else {
            val itemsById = data.workItems.associateBy { it.id }
            ProjectStatsCalculator.selectFocusCandidates(
                workItems = data.workItems.map { it.toShared() },
                nowMillis = walletBucketNowMillis,
                maxCount = 8,
                includeOverdue = !userPrefs.hideOverdueInFocusSwitcher
            ).mapNotNull { itemsById[it.id] }
        }
    }

    val inspectedItem = inspectingWorkItemId?.let { id ->
        successData?.allWorkItemsForSync?.firstOrNull { it.id == id }
    }
    if (inspectedItem != null) {
        val inspectedProject = successData?.projectFor(inspectedItem.projectId)
        val isInspectedLocked = inspectedProject != null &&
            PublicAliasGenerator.isProjectLocked(inspectedProject.toShared(), unlockedProjectIds)
        val displayInspectedItem = if (isInspectedLocked) {
            inspectedItem.copy(
                title = PublicAliasGenerator.displayTitle(
                    item = inspectedItem.toShared(),
                    project = inspectedProject?.toShared(),
                    unlockedProjectIds = unlockedProjectIds
                ),
                notes = ""
            )
        } else {
            inspectedItem
        }
        val maskedWalletCandidates = remember(cachedWalletCandidates, successData?.projects, unlockedProjectIds) {
            cachedWalletCandidates.map { candidate ->
                val proj = successData?.projectFor(candidate.projectId)
                if (proj != null && PublicAliasGenerator.isProjectLocked(proj.toShared(), unlockedProjectIds)) {
                    candidate.copy(
                        title = PublicAliasGenerator.displayTitle(
                            item = candidate.toShared(),
                            project = proj.toShared(),
                            unlockedProjectIds = unlockedProjectIds
                        ),
                        notes = ""
                    )
                } else {
                    candidate
                }
            }
        }
        WorkItemDetailSheet(
            item = displayInspectedItem,
            project = inspectedProject,
            nowMillis = nowMillis,
            onDismiss = { inspectingWorkItemId = null },
            onStartOrPause = { startOrPauseHandler(inspectedItem) },
            onRewindPhase = { viewModel.rewindPhase(inspectedItem) },
            onAdvancePhase = { viewModel.advancePhase(inspectedItem) },
            onComplete = {
                viewModel.completeSession(inspectedItem)
                inspectingWorkItemId = null
            },
            onReopen = { viewModel.reopenWorkItem(inspectedItem) },
            onUpdateProgress = { pct -> viewModel.updateProgress(inspectedItem, pct) },
            onEdit = {
                val openEditor = {
                    inspectingWorkItemId = null
                    editingWorkItem = inspectedItem
                    pendingWorkItemDraft = null
                    defaultProjectIdForNewItem = inspectedItem.projectId
                    showWorkItemEditor = true
                }
                if (isInspectedLocked && inspectedProject != null) {
                    runWithProjectUnlock(inspectedProject, openEditor)
                } else {
                    openEditor()
                }
            },
            onDelete = {
                pendingDeleteWorkItem = inspectedItem
            },
            onOpenProject = {
                val jumpToProject = {
                    projectJumpOriginDestName = currentDestination.name
                    projectJumpOriginItemId = inspectedItem.id
                    inspectingWorkItemId = null
                    viewModel.setViewingArchivedProjects(inspectedProject?.archived == true)
                    viewModel.selectProject(
                        projectId = inspectedProject?.id ?: SharedRecurrenceEngine.INBOX_ROUTE_ID,
                        openDetail = true
                    )
                    currentDestination = PulseDestination.PROJECTS
                }
                if (isInspectedLocked && inspectedProject != null) {
                    runWithProjectUnlock(inspectedProject, jumpToProject)
                } else {
                    jumpToProject()
                }
            },
            onPinToHomeScreen = if (canPinShortcuts && inspectedItem.statusEnum != WorkStatus.DONE) {
                {
                    val ok = ShortcutCoordinator.requestPinWorkItemShortcut(context, displayInspectedItem)
                    if (!ok) {
                        scope.launch {
                            snackbarHostState.showSnackbar("Your launcher didn't allow pinning this shortcut.")
                        }
                    }
                }
            } else null,
            onWriteNfcTag = if (deviceHasNfc && inspectedItem.statusEnum != WorkStatus.DONE) {
                {
                    inspectingWorkItemId = null
                    nfcInitialItem = inspectedItem
                    nfcInitialProject = null
                    showNfcManager = true
                }
            } else null,
            onContinueToday = { viewModel.continueToday(inspectedItem) },
            onMoveToTomorrow = { viewModel.moveToTomorrow(inspectedItem) },
            onResetSession = { viewModel.resetWorkSession(inspectedItem) },
            readOnly = inspectedProject?.archived == true,
            mediaPlayerDetailView = userPrefs.mediaPlayerDetailView,
            walletCandidates = maskedWalletCandidates
        )
    }

    pendingDeleteWorkItem?.let { itemToDelete ->
        val deleteProject = successData?.projectFor(itemToDelete.projectId)
        val projectName = if (deleteProject != null && PublicAliasGenerator.isProjectLocked(deleteProject.toShared(), unlockedProjectIds)) {
            "Protected"
        } else {
            successData?.projectNameFor(itemToDelete.projectId).orEmpty()
        }
        val displayItemToDelete = if (deleteProject != null && PublicAliasGenerator.isProjectLocked(deleteProject.toShared(), unlockedProjectIds)) {
            itemToDelete.copy(
                title = PublicAliasGenerator.displayTitle(
                    item = itemToDelete.toShared(),
                    project = deleteProject.toShared(),
                    unlockedProjectIds = unlockedProjectIds
                ),
                notes = ""
            )
        } else {
            itemToDelete
        }
        val dissolveCardColor = MaterialTheme.colorScheme.surfaceContainerHigh
        val dissolveCornerPx = with(LocalDensity.current) { 24.dp.toPx() }
        DeleteWorkItemExpressiveDialog(
            item = displayItemToDelete,
            projectName = projectName,
            onDismiss = { pendingDeleteWorkItem = null },
            onConfirmDelete = {
                val useEmber = visualEffects.confettiAndSparks &&
                    visualEffects.taskDeletionEffect == SharedTaskDeletionEffect.EMBER_DISSOLVE
                if (useEmber) {
                    haptics.emberDissolve()
                } else {
                    haptics.deleteSparks()
                }
                val itemRect = boundsRegistry.get(itemToDelete.id)
                val sparkOrigin = if (visualEffects.confettiAndSparks && !reducedMotion && !useEmber) {
                    if (itemRect != null && rootSizePx.width > 0 && rootSizePx.height > 0) {
                        NormalizedRect(
                            left = itemRect.left / rootSizePx.width,
                            top = itemRect.top / rootSizePx.height,
                            right = itemRect.right / rootSizePx.width,
                            bottom = itemRect.bottom / rootSizePx.height
                        )
                    } else {
                        NormalizedRect.CenterCard
                    }
                } else {
                    null
                }
                val emberRect = if (useEmber) {
                    itemRect ?: if (rootSizePx.width > 0 && rootSizePx.height > 0) {
                        androidx.compose.ui.geometry.Rect(
                            left = rootSizePx.width * 0.12f,
                            top = rootSizePx.height * 0.38f,
                            right = rootSizePx.width * 0.88f,
                            bottom = rootSizePx.height * 0.56f
                        )
                    } else {
                        null
                    }
                } else {
                    null
                }
                pendingDeleteWorkItem = null
                if (inspectingWorkItemId == itemToDelete.id) {
                    inspectingWorkItemId = null
                }
                if (emberRect != null) {
                    emberDissolveController.trigger(
                        boundsInRoot = emberRect,
                        cardColor = dissolveCardColor,
                        cornerRadiusPx = dissolveCornerPx
                    )
                    scope.launch {
                        delay(320L)
                        viewModel.deleteWorkItem(itemToDelete)
                    }
                } else {
                    viewModel.deleteWorkItem(itemToDelete)
                    if (sparkOrigin != null) {
                        scope.launch {
                            delay(90L)
                            particleController.emitDeleteSparks(sparkOrigin)
                        }
                    }
                }
            }
        )
    }

    if (showQuickCaptureSheet && successData != null) {
        QuickCaptureFlyoutSheet(
            data = successData,
            nowMillis = nowMillis,
            smartCaptureAiEnabled = userPrefs.smartCaptureAiEnabled,
            defaultWorkMinutes = userPrefs.defaultWorkMinutes,
            defaultBreakMinutes = userPrefs.defaultBreakMinutes,
            defaultWorkPeriods = userPrefs.defaultWorkPeriods,
            defaultProjectId = quickCaptureDefaultProjectId,
            defaultDateIsToday = (currentDestination == PulseDestination.TODAY),
            onDismiss = { showQuickCaptureSheet = false },
            onQuickCreate = { parsed, notes ->
                viewModel.quickCreateFromNlp(
                    parsed = parsed,
                    projects = successData.projects,
                    notes = notes,
                    fallbackProjectId = quickCaptureDefaultProjectId ?: SharedRecurrenceEngine.INBOX_PROJECT_ID
                )
            },
            onRefine = { draft ->
                editingWorkItem = null
                pendingWorkItemDraft = draft
                defaultProjectIdForNewItem = draft.projectId ?: SharedRecurrenceEngine.INBOX_PROJECT_ID
                showWorkItemEditor = true
            }
        )
    }

    AnimatedVisibility(
        visible = showFocusWallet && successData != null && runningItem == null,
        enter = fadeIn(tween(180)),
        exit = fadeOut(tween(150))
    ) {
        val rawWalletData = successData ?: return@AnimatedVisibility
        val maskForOverlay: (WorkItem) -> WorkItem = { candidate ->
            val proj = rawWalletData.projectFor(candidate.projectId)
            if (proj != null && PublicAliasGenerator.isProjectLocked(proj.toShared(), unlockedProjectIds)) {
                candidate.copy(
                    title = PublicAliasGenerator.displayTitle(
                        item = candidate.toShared(),
                        project = proj.toShared(),
                        unlockedProjectIds = unlockedProjectIds
                    ),
                    notes = ""
                )
            } else {
                candidate
            }
        }
        val walletCandidates = remember(cachedWalletCandidates, rawWalletData.projects, unlockedProjectIds) {
            cachedWalletCandidates.map(maskForOverlay)
        }
        val walletData = remember(rawWalletData, unlockedProjectIds) {
            rawWalletData.copy(
                workItems = rawWalletData.workItems.map(maskForOverlay),
                activeRunningItem = rawWalletData.activeRunningItem?.let(maskForOverlay),
                pausedItem = rawWalletData.pausedItem?.let(maskForOverlay)
            )
        }
        val selectedOpen = selectedFocusItemId?.let { id ->
            walletData.workItems.firstOrNull { it.id == id && it.statusEnum != WorkStatus.DONE }
        }
        val walletHeroId = selectedOpen?.id
            ?: walletData.pausedItem?.id
            ?: walletCandidates.firstOrNull { it.statusEnum == WorkStatus.TODO }?.id
            ?: walletCandidates.firstOrNull()?.id
        FocusTaskWalletOverlay(
            candidates = walletCandidates,
            selectedId = walletHeroId,
            data = walletData,
            nowMillis = walletBucketNowMillis,
            focusedCandidateRequest = walletFocusRequest,
            onConsumeFocusedCandidateRequest = { walletFocusRequest = null },
            onSelectCandidate = { candidate ->
                viewModel.selectFocusCandidate(candidate.id)
                showFocusWallet = false
            },
            onDismiss = { showFocusWallet = false },
            onPickRandom = { picked, all ->
                spotlightPick = picked to all
            }
        )
    }

    AnimatedVisibility(
        visible = showSettings,
        enter = fadeIn(),
        exit = fadeOut()
    ) {
        SettingsScreen(
            userDisplayName = user.displayName,
            userEmail = user.email,
            userPhotoUrl = userPhotoUrl,
            preferences = userPrefs,
            hasNotificationPermission = hasNotificationPermission,
            canPostPromotedLiveUpdates = canPostPromoted,
            onClose = { showSettings = false },
            onSetDefaultWorkMinutes = { mins -> scope.launch { prefsStore.setDefaultWorkMinutes(mins) } },
            onSetDefaultBreakMinutes = { mins -> scope.launch { prefsStore.setDefaultBreakMinutes(mins) } },
            onSetDefaultWorkPeriods = { count -> scope.launch { prefsStore.setDefaultWorkPeriods(count) } },
            onResetFocusDefaults = { scope.launch { prefsStore.resetFocusDefaults() } },
            onSetHapticsEnabled = { enabled -> scope.launch { prefsStore.setHapticsEnabled(enabled) } },
            onSetKeepOverdueOnOriginalDate = { enabled -> scope.launch { prefsStore.setKeepOverdueOnOriginalDate(enabled) } },
            onSetHideOverdueInFocusSwitcher = { enabled -> scope.launch { prefsStore.setHideOverdueInFocusSwitcher(enabled) } },
            onSetSmartCaptureAiEnabled = { enabled -> scope.launch { prefsStore.setSmartCaptureAiEnabled(enabled) } },
            onSetWorkloadSuggestionsEnabled = { enabled -> scope.launch { prefsStore.setWorkloadSuggestionsEnabled(enabled) } },
            onSetAiCoreSuggestionsEnabled = { enabled -> scope.launch { prefsStore.setAiCoreSuggestionsEnabled(enabled) } },
            onSetLiveUpdateAlertsEnabled = { enabled -> scope.launch { prefsStore.setLiveUpdateAlertsEnabled(enabled) } },
            onSetThemeMode = { mode -> scope.launch { prefsStore.setThemeMode(mode) } },
            onSetThemeColorPreset = { preset -> scope.launch { prefsStore.setThemeColorPreset(preset) } },
            onSetSpacingDensity = { densityMode -> scope.launch { prefsStore.setSpacingDensity(densityMode) } },
            onSetGroupedListCards = { enabled -> scope.launch { prefsStore.setGroupedListCards(enabled) } },
            onSetFloatingNavBarBlur = { enabled -> scope.launch { prefsStore.setFloatingNavBarBlur(enabled) } },
            onSetMediaPlayerDetailView = { enabled -> scope.launch { prefsStore.setMediaPlayerDetailView(enabled) } },
            onSetAuroraBackdropEnabled = { enabled -> scope.launch { prefsStore.setAuroraBackdropEnabled(enabled) } },
            onSetConfettiAndSparksEnabled = { enabled -> scope.launch { prefsStore.setConfettiAndSparksEnabled(enabled) } },
            onSetGlowProgressRingsEnabled = { enabled -> scope.launch { prefsStore.setGlowProgressRingsEnabled(enabled) } },
            onSetShimmerLoadingEnabled = { enabled -> scope.launch { prefsStore.setShimmerLoadingEnabled(enabled) } },
            onSetCardTilt3dEnabled = { enabled -> scope.launch { prefsStore.setCardTilt3dEnabled(enabled) } },
            onSetSpotlightBeamStyle = { style -> scope.launch { prefsStore.setSpotlightBeamStyle(style) } },
            onSetHdrEffectsEnabled = { enabled -> scope.launch { prefsStore.setHdrEffectsEnabled(enabled) } },
            onSetNfcRippleOrigin = { origin -> scope.launch { prefsStore.setNfcRippleOrigin(origin) } },
            onSetIridescentFoilEnabled = { enabled -> scope.launch { prefsStore.setIridescentFoilEnabled(enabled) } },
            onSetTaskDeletionEffect = { effect -> scope.launch { prefsStore.setTaskDeletionEffect(effect) } },
            onSetBreathingFocusOrbEnabled = { enabled -> scope.launch { prefsStore.setBreathingFocusOrbEnabled(enabled) } },
            onOpenNfcTags = {
                if (deviceHasNfc) {
                    nfcInitialItem = null
                    nfcInitialProject = null
                    showNfcManager = true
                }
            },
            nfcTagCount = nfcTags.size,
            onSetFontSizePreset = { preset -> scope.launch { prefsStore.setFontSizePreset(preset) } },
            onSetUseQuickCaptureFab = { enabled -> scope.launch { prefsStore.setUseQuickCaptureFab(enabled) } },
            onRequestNotificationPermission = requestNotificationPermission,
            onOpenLiveUpdateSettings = {
                context.startActivity(
                    WorkSessionNotificationHelper.createLiveUpdatesSettingsIntent(context)
                )
            },
            onSignOut = {
                showSettings = false
                showNfcManager = false
                WorkSessionForegroundService.stop(context)
                FocusDndController.clear(context)
                ShortcutCoordinator.clearDynamicShortcuts(context)
                signOutUser(credentialManager, scope)
            }
        )
    }

    if (showNfcManager && deviceHasNfc && successData != null) {
        NfcTagManagerScreen(
            tags = nfcTags,
            workItems = successData.workItems,
            projects = successData.projects,
            rippleOriginPreference = userPrefs.nfcRippleOrigin,
            reducedMotion = reducedMotion,
            useDynamicPalette = userPrefs.themeColorPreset == AppThemeColorPreset.DYNAMIC &&
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.S,
            initialWriteTargetItem = nfcInitialItem,
            initialWriteTargetProject = nfcInitialProject,
            onClose = {
                showNfcManager = false
                nfcInitialItem = null
                nfcInitialProject = null
                onRegisterNfcTagWriter(null)
            },
            onRegisterTagWriter = onRegisterNfcTagWriter,
            onSaveWrittenTag = { existingTagId, tagId, label, actionType, targetId, targetTitleSnapshot ->
                val repo = nfcRepository ?: return@NfcTagManagerScreen Result.failure(
                    IllegalStateException("NFC is not available on this device.")
                )
                if (existingTagId != null) {
                    repo.updateTag(existingTagId, label, actionType, targetId, targetTitleSnapshot)
                } else {
                    repo.createTag(tagId, label, actionType, targetId, targetTitleSnapshot).map { }
                }
            },
            onDeleteTag = { tagId ->
                val repo = nfcRepository ?: return@NfcTagManagerScreen Result.success(Unit)
                repo.deleteTag(tagId)
            },
            onPreviewRipple = {
                val origins = resolveNfcRippleOrigins(
                    preference = userPrefs.nfcRippleOrigin,
                    status = queryNfcHardwareStatus(context),
                    displayRotation = queryDisplayRotation(context)
                )
                activeNfcRipple = NfcRippleEvent(
                    id = System.nanoTime(),
                    originUv = origins.first(),
                    originUvs = origins
                )
            }
        )
    }

    spotlightPick?.let { (picked, all) ->
        val maskSpot: (WorkItem) -> WorkItem = { candidate ->
            val proj = successData?.projectFor(candidate.projectId)
            if (proj != null && PublicAliasGenerator.isProjectLocked(proj.toShared(), unlockedProjectIds)) {
                candidate.copy(
                    title = PublicAliasGenerator.displayTitle(
                        item = candidate.toShared(),
                        project = proj.toShared(),
                        unlockedProjectIds = unlockedProjectIds
                    ),
                    notes = ""
                )
            } else {
                candidate
            }
        }
        val displayPicked = maskSpot(picked)
        val displayAll = all.map(maskSpot)
        RandomTaskSpotlightOverlay(
            item = displayPicked,
            project = successData?.projectFor(picked.projectId),
            candidates = displayAll,
            nowMillis = walletBucketNowMillis,
            reducedMotion = reducedMotion,
            beamStyle = userPrefs.spotlightBeamStyle,
            onFinish = {
                spotlightPick = null
                walletFocusRequest = System.nanoTime() to picked.id
            }
        )
    }

    ParticleOverlay(
        controller = particleController,
        enabled = visualEffects.confettiAndSparks && !reducedMotion,
        modifier = Modifier.fillMaxSize()
    )
    EmberDissolveOverlay(
        controller = emberDissolveController,
        modifier = Modifier.fillMaxSize()
    )
    }

    PrismHaloOverlay(
        triggerKey = prismPhaseTrigger,
        mode = 0f,
        modifier = Modifier.fillMaxSize()
    )
    PrismHaloOverlay(
        triggerKey = prismRefreshTrigger,
        mode = 1f,
        modifier = Modifier.fillMaxSize()
    )
    NfcRippleOverlay(
        event = activeNfcRipple,
        reducedMotion = reducedMotion,
        onProgressChanged = { activeNfcRippleProgress = it },
        onFinished = { finishedId ->
            if (activeNfcRipple?.id == finishedId) {
                activeNfcRipple = null
                activeNfcRippleProgress = 0f
            }
        },
        modifier = Modifier.fillMaxSize()
    )
    }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun DeleteWorkItemExpressiveDialog(
    item: WorkItem,
    projectName: String,
    onDismiss: () -> Unit,
    onConfirmDelete: () -> Unit
) {
    val haptics = rememberExpressiveHaptics()
    val isRunning = item.statusEnum == WorkStatus.IN_PROGRESS
    val hasLoggedTime = item.elapsedSeconds > 0L || item.phaseElapsedSeconds > 0L
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(30.dp),
        icon = {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.errorContainer,
                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.size(56.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteForever,
                        contentDescription = null,
                        modifier = Modifier.size(30.dp)
                    )
                }
            }
        },
        title = {
            Text(
                text = "Delete \"${item.title}\"?",
                style = MaterialTheme.typography.headlineSmall
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                val contextLine = if (projectName.isNotBlank()) {
                    "This task in $projectName will be permanently deleted."
                } else {
                    "This task will be permanently deleted."
                }
                Text(
                    text = contextLine,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (isRunning || hasLoggedTime) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f),
                        contentColor = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Rounded.Warning, contentDescription = null, modifier = Modifier.size(20.dp))
                            Text(
                                text = if (isRunning) {
                                    "The active timer will stop."
                                } else {
                                    "${TimeFormatting.formatDurationClock(item.elapsedSeconds)} logged will be removed."
                                },
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    haptics.reject()
                    onConfirmDelete()
                },
                shapes = ButtonDefaults.shapes(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                ),
                modifier = Modifier.testTag("confirm_delete_work_item_button")
            ) {
                Text("Delete")
            }
        },
        dismissButton = {
            FilledTonalButton(
                onClick = onDismiss,
                shapes = ButtonDefaults.shapes()
            ) {
                Text("Cancel")
            }
        }
    )
}

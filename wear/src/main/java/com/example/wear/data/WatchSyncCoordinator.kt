package com.example.wear.data

import android.content.Context
import android.util.Log
import com.example.shared.ProjectStatsCalculator
import com.example.shared.PublicAliasGenerator
import com.example.shared.ScopedEditValidationResult
import com.example.shared.SharedPomodoroSlot
import com.example.shared.SharedProject
import com.example.shared.SharedRecurrenceEngine
import com.example.shared.SharedTimeFormatting
import com.example.shared.SharedWorkItem
import com.example.shared.SharedWorkspaceFilter
import com.example.shared.WearClockPing
import com.example.shared.WearClockPong
import com.example.shared.applySessionUpdate
import com.example.shared.WearCommand
import com.example.shared.WearCommandType
import com.example.shared.WearLiveTimerState
import com.example.shared.WearSyncCodec
import com.example.shared.WearSyncContract
import com.example.shared.WearSyncSnapshot
import com.example.shared.WearTimerSyncMath
import com.example.wear.auth.WatchAuthHelper
import com.example.wear.liveupdates.WatchPomodoroForegroundService
import com.example.wear.surfaces.WatchSurfaceUpdater
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.android.gms.wearable.CapabilityClient
import com.google.android.gms.wearable.DataClient
import com.google.android.gms.wearable.DataEvent
import com.google.android.gms.wearable.DataEventBuffer
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.MessageClient
import com.google.android.gms.wearable.Wearable
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.util.UUID
import java.util.concurrent.atomic.AtomicLong

class WatchSyncCoordinator private constructor(private val appContext: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val localStore = WatchLocalStore(appContext)
    private val preferencesStore = WatchPreferencesStore.getInstance(appContext)
    private val firestoreRepo by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        WatchFirestoreRepository(appContext)
    }

    @Volatile
    private var authInstance: FirebaseAuth? = null

    private var directFirestoreJob: Job? = null
    private var phoneNodeIds: Set<String> = emptySet()
    @Volatile
    private var isDirectCloudActive: Boolean = false
    private val stateLock = Any()
    private val dashboardRevision = AtomicLong(0L)
    @Volatile
    private var lastCloudSnapshot: WearSyncSnapshot? = null
    @Volatile
    private var lastCloudReceivedAtLocalMillis: Long = 0L
    @Volatile
    private var lastPhoneReceivedAtLocalMillis: Long = 0L
    @Volatile
    private var lastRemotePhonePublishedAtMillis: Long = 0L
    @Volatile
    private var lastLocalMutationMillis: Long = 0L

    // Startup must not touch disk: reading + JSON-decoding the cached snapshot synchronously in a
    // field initializer blocked the very first frame. The dashboard starts from an empty snapshot
    // and is populated from the cache on the IO scope right after construction.
    @Volatile
    private var lastPhoneSnapshot: WearSyncSnapshot = WearSyncSnapshot()
    private var dataClientListener: DataClient.OnDataChangedListener? = null
    private var capabilityListener: CapabilityClient.OnCapabilityChangedListener? = null
    private var messageListener: MessageClient.OnMessageReceivedListener? = null
    @Volatile
    private var initialCacheLoaded: Boolean = false
    @Volatile
    private var initialHydrationComplete: Boolean = false
    @Volatile
    private var remoteMinusLocalOffsetMillis: Long = 0L
    @Volatile
    private var lastLiveTimerUpdatedAtMillis: Long = 0L

    /**
     * Cached pending-command count. Reading the queue parses a JSON array from SharedPreferences;
     * doing that inside every dashboard rebuild was a needless hot-path cost. Refreshed on the IO
     * scope during startup and whenever the queue is mutated.
     *
     * IMPORTANT: this field is deliberately declared BEFORE [_dashboardData]. Kotlin runs field
     * initializers top-to-bottom, and `_dashboardData`'s initializer calls
     * `buildDashboardFromSnapshot()` -> `pendingQueueCount()`, which reads this field.
     */
    private var cachedQueueCount: Int? = null

    private val _dashboardData = MutableStateFlow(buildDashboardFromSnapshot(lastPhoneSnapshot))
    val dashboardData: StateFlow<WatchDashboardData> = _dashboardData.asStateFlow()

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 12)
    val events: SharedFlow<String> = _events.asSharedFlow()

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    private val authListener = FirebaseAuth.AuthStateListener { firebaseAuth ->
        val user = firebaseAuth.currentUser
        if (user != null) {
            startDirectFirestore(user.uid, user.displayName.orEmpty(), user.email.orEmpty())
        } else {
            stopDirectFirestore()
        }
    }

    init {
        // Safeguard launched independently so no transient error during cache/Auth/Wearable
        // bootstrap can ever leave the watch stuck on the loading shimmer.
        scope.launch {
            kotlinx.coroutines.delay(1_200L)
            if (!initialHydrationComplete) {
                initialHydrationComplete = true
                recomputeDashboard()
            }
        }
        scope.launch {
            preferencesStore.preferences.collect {
                recomputeDashboard()
            }
        }
        // Startup must stay cheap: `WatchSyncCoordinator` is constructed from the Activity's
        // composition, so anything blocking (SharedPreferences/JSON, FirebaseAuth, Firestore,
        // GoogleApiAvailability, Wearable listeners) is deferred onto the IO scope.
        scope.launch {
            runCatching { refreshQueueCountCache() }
            runCatching {
                val cached = localStore.readSnapshot()
                if (cached.userId.isNotBlank() || cached.projects.isNotEmpty() || cached.workItems.isNotEmpty() || (cachedQueueCount ?: 0) > 0) {
                    synchronized(stateLock) {
                        lastPhoneSnapshot = cached
                        lastRemotePhonePublishedAtMillis = cached.publishedAtMillis
                    }
                    recomputeDashboard()
                }
            }.onFailure { err ->
                Log.w(TAG, "Initial cache read failed: ${err.message}")
            }
            initialCacheLoaded = true
            runCatching {
                val firebaseAuth = getOrInitAuth()
                firebaseAuth.addAuthStateListener(authListener)
                firebaseAuth.currentUser?.let { u ->
                    startDirectFirestore(u.uid, u.displayName.orEmpty(), u.email.orEmpty())
                }
            }.onFailure { err ->
                Log.w(TAG, "Firebase auth init skipped: ${err.message}")
            }
            runCatching {
                initializeWearableListeners()
            }.onFailure { err ->
                Log.w(TAG, "Wearable listener init failed: ${err.message}")
                initialHydrationComplete = true
                recomputeDashboard()
            }
        }
    }

    private fun getOrInitAuth(): FirebaseAuth =
        authInstance ?: Firebase.auth.also { authInstance = it }

    private fun isWearApiAvailable(): Boolean =
        GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(appContext) == ConnectionResult.SUCCESS

    private fun initializeWearableListeners() {
        if (!isWearApiAvailable()) return

        // Register listeners first so nothing published during startup is missed, then prime
        // state from the existing DataItem / capability graph.
        val dataClient = Wearable.getDataClient(appContext)
        val listener = DataClient.OnDataChangedListener { events: DataEventBuffer ->
            events.forEach { event ->
                if (event.type == DataEvent.TYPE_CHANGED && event.dataItem.uri.path == WearSyncContract.PATH_SNAPSHOT) {
                    val dataMap = DataMapItem.fromDataItem(event.dataItem).dataMap
                    val rawJson = dataMap.getString(WearSyncContract.KEY_SNAPSHOT_JSON)
                    onPhoneSnapshotReceived(WearSyncCodec.decodeSnapshot(rawJson))
                }
            }
        }
        dataClient.addListener(listener)
        dataClientListener = listener

        val capClient = Wearable.getCapabilityClient(appContext)
        val capListener = CapabilityClient.OnCapabilityChangedListener { info ->
            phoneNodeIds = info.nodes.filter { it.isNearby }.map { it.id }.ifEmpty {
                info.nodes.map { it.id }
            }.toSet()
            recomputeDashboard()
            if (phoneNodeIds.isNotEmpty()) {
                scope.launch { flushPendingQueue() }
            }
        }
        capClient.addListener(capListener, WearSyncContract.CAPABILITY_PHONE_APP)
        capabilityListener = capListener

        val msgListener = MessageClient.OnMessageReceivedListener { messageEvent ->
            when (messageEvent.path) {
                WearSyncContract.PATH_AUTH_TOKEN -> {
                    val raw = messageEvent.data.toString(Charsets.UTF_8)
                    val payload = WearSyncCodec.decodeAuthTokenPayload(raw) ?: return@OnMessageReceivedListener
                    onPhoneAuthTokenReceived(payload.idToken)
                }
                WearSyncContract.PATH_AUTH_ERROR -> {
                    val msg = messageEvent.data.toString(Charsets.UTF_8)
                    onPhoneAuthError(msg)
                }
                WearSyncContract.PATH_LIVE_TIMER -> {
                    val state = WearSyncCodec.decodeLiveTimerState(messageEvent.data) ?: return@OnMessageReceivedListener
                    onLiveTimerStateReceived(state)
                }
                WearSyncContract.PATH_CLOCK_PONG -> {
                    val pong = WearSyncCodec.decodeClockPong(messageEvent.data) ?: return@OnMessageReceivedListener
                    onClockPongReceived(pong)
                }
            }
        }
        Wearable.getMessageClient(appContext).addListener(msgListener)
        messageListener = msgListener

        scope.launch {
            runCatching { refreshPhoneNodes() }
            runCatching { fetchInitialPhoneDataItem(force = true) }
            if (phoneNodeIds.isEmpty()) {
                kotlinx.coroutines.delay(1_000L)
                runCatching { refreshPhoneNodes() }
            }
            runCatching { flushPendingQueue() }
            if (phoneNodeIds.isNotEmpty()) {
                runCatching { sendMessageToPhone(WearSyncContract.PATH_REQUEST_SYNC, ByteArray(0)) }
                runCatching { fetchInitialPhoneDataItem(force = false) }
            }
            runCatching { requestClockSync() }
            initialHydrationComplete = true
            recomputeDashboard()
        }
    }

    fun onAppResumed() {
        scope.launch {
            ensureDirectFirestoreAttached()
            runCatching { refreshPhoneNodes() }
            if (phoneNodeIds.isNotEmpty()) {
                runCatching { flushPendingQueue() }
                runCatching { sendMessageToPhone(WearSyncContract.PATH_REQUEST_SYNC, ByteArray(0)) }
                runCatching { fetchInitialPhoneDataItem(force = true) }
                runCatching { requestClockSync() }
            } else {
                runCatching { fetchInitialPhoneDataItem(force = true) }
            }
            recomputeDashboard()
        }
    }

    private fun ensureDirectFirestoreAttached() {
        val user = authInstance?.currentUser ?: runCatching { getOrInitAuth().currentUser }.getOrNull() ?: return
        if (directFirestoreJob?.isActive != true || !isDirectCloudActive) {
            startDirectFirestore(user.uid, user.displayName.orEmpty(), user.email.orEmpty())
        }
    }

    private suspend fun requestClockSync() {
        if (!isWearApiAvailable() || phoneNodeIds.isEmpty()) return
        val ping = WearClockPing(clientSendMillis = System.currentTimeMillis())
        sendMessageToPhone(WearSyncContract.PATH_CLOCK_PING, WearSyncCodec.encodeClockPing(ping))
    }

    fun onClockPongReceived(pong: WearClockPong) {
        val rx = System.currentTimeMillis()
        remoteMinusLocalOffsetMillis = WearTimerSyncMath.estimateRemoteMinusLocalOffsetMillis(
            clientSendMillis = pong.clientSendMillis,
            serverReceiveMillis = pong.serverReceiveMillis,
            serverSendMillis = pong.serverSendMillis,
            clientReceiveMillis = rx
        )
    }

    fun onLiveTimerStateReceived(state: WearLiveTimerState) {
        if (!WearTimerSyncMath.isIncomingTimerEventNewer(state.eventUpdatedAtMillis, lastLiveTimerUpdatedAtMillis)) {
            return
        }
        lastLiveTimerUpdatedAtMillis = state.eventUpdatedAtMillis
        val rxNow = System.currentTimeMillis()
        val updatedItem = run {
            val apply: (WearSyncSnapshot) -> WearSyncSnapshot = { snap ->
                val matched = snap.workItems.firstOrNull { it.id == state.itemId }
                if (matched == null) {
                    snap
                } else {
                    snap.copy(
                        workItems = snap.workItems.map { item ->
                            when {
                                item.id == state.itemId -> state.applyToWorkItem(item, remoteMinusLocalOffsetMillis, rxNow)
                                state.status == WatchWorkStatus.IN_PROGRESS.name &&
                                    item.status == WatchWorkStatus.IN_PROGRESS.name ->
                                    item.applySessionUpdate(item.pausedAt(rxNow))
                                else -> item
                            }
                        }
                    )
                }
            }
            if (isDirectCloudActive && lastCloudSnapshot != null) {
                lastCloudSnapshot = apply(lastCloudSnapshot!!)
                lastCloudSnapshot!!
            } else {
                lastPhoneSnapshot = apply(lastPhoneSnapshot)
                lastPhoneSnapshot
            }
        }
        localStore.saveSnapshot(updatedItem)
        recomputeDashboard()

        if (state.status == WatchWorkStatus.IN_PROGRESS.name && state.itemId.isNotBlank() && state.sessionStartedAtMillis > 0L) {
            val adjustedStart = state.adjustedSessionStartMillis(remoteMinusLocalOffsetMillis, rxNow)
            val resolvedItem = updatedItem.workItems.firstOrNull { it.id == state.itemId } ?: SharedWorkItem(
                id = state.itemId,
                userId = updatedItem.userId,
                title = state.title,
                status = WatchWorkStatus.IN_PROGRESS.name,
                projectedDurationMinutes = (state.pomodoroWorkPeriods * state.pomodoroWorkMinutes).coerceAtLeast(1L),
                elapsedSeconds = state.elapsedSeconds,
                sessionStartedAtMillis = adjustedStart,
                pomodoroWorkMinutes = state.pomodoroWorkMinutes,
                pomodoroBreakMinutes = state.pomodoroBreakMinutes,
                pomodoroWorkPeriods = state.pomodoroWorkPeriods,
                pomodoroBreakCount = state.pomodoroBreakCount,
                pomodoroPhase = state.pomodoroPhase,
                currentPeriodIndex = state.currentPeriodIndex,
                phaseElapsedSeconds = state.phaseElapsedSeconds
            )
            val projName = state.projectName.ifBlank {
                updatedItem.projects.firstOrNull { it.id == resolvedItem.projectId }?.name.orEmpty()
            }
            WatchPomodoroForegroundService.syncActiveSession(appContext, resolvedItem, projName)
        } else {
            WatchPomodoroForegroundService.stop(appContext)
        }
    }

    private suspend fun publishLiveTimerToPhone(
        item: SharedWorkItem?,
        eventUpdatedAtMillis: Long = System.currentTimeMillis()
    ) {
        if (eventUpdatedAtMillis > lastLiveTimerUpdatedAtMillis) {
            lastLiveTimerUpdatedAtMillis = eventUpdatedAtMillis
        }
        val now = System.currentTimeMillis()
        val projectName = item?.let { w -> _dashboardData.value.projectFor(w.projectId)?.name.orEmpty() }.orEmpty()
        val state = if (item != null && item.status == WatchWorkStatus.IN_PROGRESS.name && item.sessionStartedAtMillis > 0L) {
            WearLiveTimerState(
                itemId = item.id,
                status = item.status,
                pomodoroPhase = item.pomodoroPhase,
                currentPeriodIndex = item.currentPeriodIndex,
                elapsedSeconds = item.elapsedSeconds,
                phaseElapsedSeconds = item.phaseElapsedSeconds,
                sessionStartedAtMillis = item.sessionStartedAtMillis,
                eventUpdatedAtMillis = eventUpdatedAtMillis,
                senderWallTimeMillis = now,
                title = item.title,
                projectName = projectName,
                pomodoroWorkMinutes = item.effectiveWorkMinutes,
                pomodoroBreakMinutes = item.effectiveBreakMinutes,
                pomodoroWorkPeriods = item.effectiveWorkPeriods,
                pomodoroBreakCount = item.effectiveBreakCount
            )
        } else {
            WearLiveTimerState(
                itemId = item?.id.orEmpty(),
                status = item?.status ?: WatchWorkStatus.TODO.name,
                pomodoroPhase = item?.pomodoroPhase ?: "WORK",
                currentPeriodIndex = item?.currentPeriodIndex ?: 1L,
                elapsedSeconds = item?.elapsedSeconds ?: 0L,
                phaseElapsedSeconds = item?.phaseElapsedSeconds ?: 0L,
                sessionStartedAtMillis = 0L,
                eventUpdatedAtMillis = eventUpdatedAtMillis,
                senderWallTimeMillis = now,
                title = item?.title.orEmpty(),
                projectName = projectName
            )
        }
        sendMessageToPhone(WearSyncContract.PATH_LIVE_TIMER, WearSyncCodec.encodeLiveTimerState(state))
    }

    private suspend fun refreshPhoneNodes() {
        if (!isWearApiAvailable()) return
        try {
            val info = Wearable.getCapabilityClient(appContext)
                .getCapability(WearSyncContract.CAPABILITY_PHONE_APP, CapabilityClient.FILTER_REACHABLE)
                .await()
            val reachable = info.nodes.map { it.id }.toSet()
            if (reachable.isNotEmpty()) {
                phoneNodeIds = reachable
            } else {
                val connected = Wearable.getNodeClient(appContext).connectedNodes.await()
                phoneNodeIds = connected.map { it.id }.toSet()
            }
            recomputeDashboard()
        } catch (e: Exception) {
            Log.d(TAG, "refreshPhoneNodes skipped: ${e.message}")
        }
    }

    private suspend fun fetchInitialPhoneDataItem(force: Boolean = false) {
        if (!isWearApiAvailable()) return
        try {
            val buffer = Wearable.getDataClient(appContext).dataItems.await()
            try {
                buffer.forEach { item ->
                    if (item.uri.path == WearSyncContract.PATH_SNAPSHOT) {
                        val map = DataMapItem.fromDataItem(item).dataMap
                        val raw = map.getString(WearSyncContract.KEY_SNAPSHOT_JSON)
                        onPhoneSnapshotReceived(WearSyncCodec.decodeSnapshot(raw), force = force)
                    }
                }
            } finally {
                buffer.release()
            }
        } catch (e: Exception) {
            Log.d(TAG, "fetchInitialPhoneDataItem failed: ${e.message}")
        }
    }

    fun onPhoneSnapshotReceived(snapshot: WearSyncSnapshot, force: Boolean = false) {
        val hasContent = snapshot.userId.isNotBlank() ||
            snapshot.projects.isNotEmpty() ||
            snapshot.workItems.isNotEmpty()
        val now = System.currentTimeMillis()
        synchronized(stateLock) {
            val prevPublished = lastRemotePhonePublishedAtMillis
            val previous = lastPhoneSnapshot
            val isNewerOrInitial = when {
                force && hasContent -> true
                snapshot.publishedAtMillis > prevPublished -> true
                previous.userId.isBlank() && snapshot.userId.isNotBlank() -> true
                snapshot.publishedAtMillis == prevPublished && snapshot != previous && snapshot.publishedAtMillis == 0L -> true
                else -> false
            }
            if (!isNewerOrInitial) {
                return
            }
            lastPhoneSnapshot = snapshot
            if (snapshot.publishedAtMillis > prevPublished || force) {
                lastRemotePhonePublishedAtMillis = maxOf(snapshot.publishedAtMillis, if (force) snapshot.publishedAtMillis else prevPublished)
            }
            // Allow a fresher phone snapshot to overtake an active cloud snapshot whenever it
            // arrived after our latest local mutation (so stale echoes never revert wrist taps).
            if (force || now >= lastLocalMutationMillis) {
                lastPhoneReceivedAtLocalMillis = now
            }
        }
        runCatching { localStore.saveSnapshot(snapshot) }
        if (snapshot.settingsUpdatedAtMillis > 0L) {
            preferencesStore.applySyncedOverdueSettings(
                keepOverdueOnOriginalDate = snapshot.keepOverdueOnOriginalDate,
                hideOverdueInFocusSwitcher = snapshot.hideOverdueInFocusSwitcher,
                hideOverdueInToday = snapshot.hideOverdueInToday,
                updatedAtMillis = snapshot.settingsUpdatedAtMillis
            )
        }
        recomputeDashboard()
    }

    fun requestSyncFromPhone() {
        scope.launch {
            ensureDirectFirestoreAttached()
            runCatching { refreshPhoneNodes() }
            runCatching { fetchInitialPhoneDataItem(force = true) }
            runCatching { flushPendingQueue() }
            runCatching { sendMessageToPhone(WearSyncContract.PATH_REQUEST_SYNC, ByteArray(0)) }
            val user = runCatching { getOrInitAuth().currentUser }.getOrNull()
            if (user != null) {
                runCatching { fetchCloudSnapshotOnce(user.uid, user.displayName.orEmpty(), user.email.orEmpty(), user.photoUrl?.toString().orEmpty()) }
            }
            recomputeDashboard()
        }
    }

    private suspend fun fetchCloudSnapshotOnce(
        uid: String,
        displayName: String,
        email: String,
        photoUrl: String
    ): Result<WearSyncSnapshot> = runCatching {
        val projects = firestoreRepo.fetchProjectsOnce(uid)
        val items = firestoreRepo.fetchWorkItemsOnce(uid)
        val now = System.currentTimeMillis()
        val snap = WearSyncSnapshot(
            userId = uid,
            userName = displayName,
            userEmail = email,
            userPhotoUrl = photoUrl,
            publishedAtMillis = now,
            projects = projects,
            workItems = items
        )
        synchronized(stateLock) {
            lastCloudSnapshot = snap
            lastCloudReceivedAtLocalMillis = now
            isDirectCloudActive = true
        }
        runCatching { localStore.saveSnapshot(snap) }
        recomputeDashboard()
        snap
    }

    fun refreshWorkspace() {
        if (_isRefreshing.value) return
        scope.launch {
            _isRefreshing.value = true
            val startedAt = System.currentTimeMillis()
            var anyFreshSourceSucceeded = false
            try {
                runCatching { refreshPhoneNodes() }
                if (phoneNodeIds.isEmpty()) {
                    kotlinx.coroutines.delay(250L)
                    runCatching { refreshPhoneNodes() }
                }
                val user = runCatching { getOrInitAuth().currentUser }.getOrNull()
                if (user != null) {
                    ensureDirectFirestoreAttached()
                    val cloudResult = fetchCloudSnapshotOnce(
                        uid = user.uid,
                        displayName = user.displayName.orEmpty(),
                        email = user.email.orEmpty(),
                        photoUrl = user.photoUrl?.toString().orEmpty()
                    )
                    cloudResult.onSuccess {
                        anyFreshSourceSucceeded = true
                    }.onFailure { err ->
                        Log.w(TAG, "Cloud refresh failed: ${err.message}")
                    }
                }
                if (phoneNodeIds.isNotEmpty()) {
                    runCatching { flushPendingQueue() }
                    val sent = runCatching { sendMessageToPhone(WearSyncContract.PATH_REQUEST_SYNC, ByteArray(0)) }.getOrDefault(false)
                    runCatching { fetchInitialPhoneDataItem(force = true) }
                    if (sent) anyFreshSourceSucceeded = true
                } else {
                    runCatching { fetchInitialPhoneDataItem(force = true) }
                }
                val elapsed = System.currentTimeMillis() - startedAt
                if (elapsed < 550L) {
                    kotlinx.coroutines.delay(550L - elapsed)
                }
                recomputeDashboard()
                if (!anyFreshSourceSucceeded) {
                    _events.tryEmit(
                        if (user != null) "Offline — using saved tasks"
                        else "Can't reach phone right now"
                    )
                }
            } finally {
                _isRefreshing.value = false
            }
        }
    }

    fun requestPhoneAuthSignIn() {
        scope.launch {
            refreshPhoneNodes()
            if (phoneNodeIds.isEmpty()) {
                _events.tryEmit("Connect paired phone first")
                return@launch
            }
            val sent = sendMessageToPhone(WearSyncContract.PATH_REQUEST_PHONE_AUTH, ByteArray(0))
            _events.tryEmit(if (sent) "Approve sign-in on phone" else "Could not reach phone")
        }
    }

    fun onPhoneAuthTokenReceived(idToken: String) {
        if (idToken.isBlank()) return
        scope.launch {
            if (getOrInitAuth().currentUser != null) return@launch
            WatchAuthHelper.signInWithIdToken(idToken)
                .onSuccess {
                    recomputeDashboard()
                    _events.tryEmit("Signed in via phone")
                }
                .onFailure { err ->
                    _events.tryEmit(err.localizedMessage ?: "Phone sign-in failed")
                }
        }
    }

    fun onPhoneAuthError(message: String) {
        if (message.isNotBlank()) {
            _events.tryEmit(message)
        }
    }

    suspend fun getFreshDashboardForSurface(): WatchDashboardData {
        if (!initialCacheLoaded) {
            kotlinx.coroutines.withContext(Dispatchers.IO) {
                val cached = localStore.readSnapshot()
                if (cached.projects.isNotEmpty() || cached.workItems.isNotEmpty()) {
                    lastPhoneSnapshot = cached
                }
                initialCacheLoaded = true
            }
        }
        return buildDashboardFromSnapshot(
            if (isDirectCloudActive && lastCloudSnapshot != null) lastCloudSnapshot!! else lastPhoneSnapshot
        )
    }

    suspend fun getFreshDashboardForAgent(): WatchDashboardData {
        refreshPhoneNodes()
        if (getOrInitAuth().currentUser != null && !isDirectCloudActive) {
            val uid = getOrInitAuth().currentUser!!.uid
            runCatching {
                val projects = firestoreRepo.fetchProjectsOnce(uid)
                val items = firestoreRepo.fetchWorkItemsOnce(uid)
                val snap = WearSyncSnapshot(
                    userId = uid,
                    userName = getOrInitAuth().currentUser?.displayName.orEmpty(),
                    userEmail = getOrInitAuth().currentUser?.email.orEmpty(),
                    userPhotoUrl = getOrInitAuth().currentUser?.photoUrl?.toString().orEmpty(),
                    publishedAtMillis = System.currentTimeMillis(),
                    projects = projects,
                    workItems = items
                )
                lastCloudSnapshot = snap
                isDirectCloudActive = true
                localStore.saveSnapshot(snap)
                recomputeDashboard()
            }
        }
        return getFreshDashboardForSurface()
    }

    private fun startDirectFirestore(uid: String, displayName: String, email: String) {
        directFirestoreJob?.cancel()
        synchronized(stateLock) {
            isDirectCloudActive = true
        }
        recomputeDashboard()
        // Immediately kick off a one-shot fetch so cold start hydrates without waiting for the
        // gRPC listen channel handshake.
        scope.launch {
            fetchCloudSnapshotOnce(
                uid = uid,
                displayName = displayName,
                email = email,
                photoUrl = runCatching { getOrInitAuth().currentUser?.photoUrl?.toString().orEmpty() }.getOrDefault("")
            )
        }
        directFirestoreJob = scope.launch {
            var attempt = 0
            while (authInstance?.currentUser?.uid == uid) {
                var streamFailed = false
                combine(
                    firestoreRepo.observeProjects(uid),
                    firestoreRepo.observeWorkItems(uid)
                ) { projects, items ->
                    WearSyncSnapshot(
                        userId = uid,
                        userName = displayName,
                        userEmail = email,
                        userPhotoUrl = runCatching { getOrInitAuth().currentUser?.photoUrl?.toString().orEmpty() }.getOrDefault(""),
                        publishedAtMillis = System.currentTimeMillis(),
                        projects = projects,
                        workItems = items
                    )
                }.catch { error ->
                    Log.w(TAG, "Direct Firestore stream error (attempt $attempt): ${error.message}")
                    streamFailed = true
                    synchronized(stateLock) {
                        isDirectCloudActive = false
                    }
                    recomputeDashboard()
                }.collect { cloudSnap ->
                    attempt = 0
                    val now = System.currentTimeMillis()
                    synchronized(stateLock) {
                        isDirectCloudActive = true
                        lastCloudSnapshot = cloudSnap
                        lastCloudReceivedAtLocalMillis = now
                    }
                    runCatching { localStore.saveSnapshot(cloudSnap) }
                    recomputeDashboard()
                }
                if (!streamFailed) break
                attempt++
                kotlinx.coroutines.delay((attempt * 2_000L).coerceAtMost(10_000L))
            }
        }
    }

    private fun stopDirectFirestore() {
        directFirestoreJob?.cancel()
        directFirestoreJob = null
        synchronized(stateLock) {
            isDirectCloudActive = false
            lastCloudSnapshot = null
            lastCloudReceivedAtLocalMillis = 0L
        }
        recomputeDashboard()
    }

    fun onDirectSignOut() {
        getOrInitAuth().signOut()
        stopDirectFirestore()
    }

    private fun pendingQueueCount(): Int = cachedQueueCount ?: 0

    private fun refreshQueueCountCache() {
        cachedQueueCount = localStore.readPendingCommands().size
    }

    private fun invalidateQueueCountCache() {
        refreshQueueCountCache()
    }

    private fun recomputeDashboard() {
        val activeSnapshot = synchronized(stateLock) {
            WatchSnapshotSelector.selectActiveSnapshot(
                isDirectCloudActive = isDirectCloudActive,
                cloudSnapshot = lastCloudSnapshot,
                phoneSnapshot = lastPhoneSnapshot,
                cloudReceivedAtLocalMillis = lastCloudReceivedAtLocalMillis,
                phoneReceivedAtLocalMillis = lastPhoneReceivedAtLocalMillis,
                lastLocalMutationMillis = lastLocalMutationMillis
            )
        }
        _dashboardData.value = buildDashboardFromSnapshot(activeSnapshot)
            .copy(revision = dashboardRevision.incrementAndGet())
        scope.launch {
            runCatching { WatchSurfaceUpdater.requestAllUpdates(appContext) }
        }
    }

    private fun buildDashboardFromSnapshot(snap: WearSyncSnapshot): WatchDashboardData {
        val partition = SharedWorkspaceFilter.partition(
            projects = snap.projects,
            workItems = snap.workItems
        )
        val activeProjects = partition.activeProjects
        val archivedProjects = partition.archivedProjects
        val activeItems = partition.activeWorkItems
        val archivedItems = partition.archivedWorkItems

        fun computeWatchStats(projs: List<SharedProject>, itemsList: List<SharedWorkItem>): List<WatchProjectStats> =
            ProjectStatsCalculator.compute(projects = projs, workItems = itemsList).map { shared ->
                WatchProjectStats(
                    project = shared.project,
                    items = shared.items,
                    doneCount = shared.doneCount,
                    totalCount = shared.totalCount,
                    totalProjectedMinutes = shared.totalProjectedMinutes,
                    completionFraction = shared.completionFraction
                )
            }

        val stats = computeWatchStats(activeProjects, activeItems)
        val archivedStats = computeWatchStats(archivedProjects, archivedItems)

        val focus = ProjectStatsCalculator.selectFocus(activeItems)
        val running = focus.activeRunningItem
        val paused = focus.pausedItem
        val queueCount = pendingQueueCount()
        val phoneConnected = phoneNodeIds.isNotEmpty()
        val currentUser = authInstance?.currentUser
        val directSignedIn = currentUser != null

        val mode = when {
            directSignedIn && phoneConnected -> SyncConnectionMode.HYBRID_CLOUD_AND_PHONE
            directSignedIn -> SyncConnectionMode.DIRECT_CLOUD
            queueCount > 0 && !phoneConnected -> SyncConnectionMode.OFFLINE_QUEUED
            phoneConnected || snap.userId.isNotBlank() -> SyncConnectionMode.PHONE_BRIDGED
            else -> SyncConnectionMode.NEEDS_SETUP
        }

        val prefs = preferencesStore.preferences.value
        val resolvedPhotoUrl = currentUser?.photoUrl?.toString().orEmpty()
            .ifBlank { snap.userPhotoUrl }
            .ifBlank { lastPhoneSnapshot.userPhotoUrl }

        return WatchDashboardData(
            userId = currentUser?.uid ?: snap.userId,
            userName = currentUser?.displayName ?: snap.userName,
            userEmail = currentUser?.email ?: snap.userEmail,
            userPhotoUrl = resolvedPhotoUrl,
            keepOverdueOnOriginalDate = prefs.keepOverdueOnOriginalDate,
            hideOverdueInFocusSwitcher = prefs.hideOverdueInFocusSwitcher,
            hideOverdueInToday = prefs.hideOverdueInToday,
            projects = activeProjects,
            workItems = activeItems,
            projectsWithStats = stats,
            archivedProjects = archivedProjects,
            archivedWorkItems = archivedItems,
            archivedProjectsWithStats = archivedStats,
            activeRunningItem = running,
            pausedItem = paused,
            syncMode = mode,
            pendingQueueCount = queueCount,
            isPhoneConnected = phoneConnected,
            isDirectCloudSignedIn = directSignedIn,
            isSyncing = false,
            isBootstrapping = !initialHydrationComplete
        )
    }

    fun updateOverdueSettings(
        keepOverdueOnOriginalDate: Boolean = preferencesStore.preferences.value.keepOverdueOnOriginalDate,
        hideOverdueInFocusSwitcher: Boolean = preferencesStore.preferences.value.hideOverdueInFocusSwitcher,
        hideOverdueInToday: Boolean = preferencesStore.preferences.value.hideOverdueInToday
    ) {
        val now = System.currentTimeMillis()
        preferencesStore.setOverdueSettingsLocal(
            keepOverdueOnOriginalDate = keepOverdueOnOriginalDate,
            hideOverdueInFocusSwitcher = hideOverdueInFocusSwitcher,
            hideOverdueInToday = hideOverdueInToday,
            updatedAtMillis = now
        )
        recomputeDashboard()
        val cmd = WearCommand(
            commandId = UUID.randomUUID().toString(),
            type = WearCommandType.UPDATE_OVERDUE_SETTINGS,
            keepOverdueOnOriginalDate = keepOverdueOnOriginalDate,
            hideOverdueInFocusSwitcher = hideOverdueInFocusSwitcher,
            hideOverdueInToday = hideOverdueInToday,
            settingsUpdatedAtMillis = now
        )
        scope.launch {
            sendOrQueueCommand(cmd)
        }
    }

    // ---- Hybrid Mutations (Direct Firestore when signed in on Watch, else Phone Data Layer + Optimistic Mirror) ----

    fun startSession(target: SharedWorkItem) {
        scope.launch { startSessionAwait(target) }
    }

    suspend fun startSessionAwait(target: SharedWorkItem) {
        val currentRunning = _dashboardData.value.activeRunningItem
        val now = System.currentTimeMillis()
        val optimisticStarted = target.applySessionUpdate(target.startedAt(now))
        applyOptimisticStart(target.id, now)
        publishLiveTimerToPhone(optimisticStarted, now)
        if (getOrInitAuth().currentUser != null) {
            firestoreRepo.startWorkSession(target, currentRunning, now)
                .onFailure { enqueueOrWarn(makeStartCommand(target.id), it.message) }
        } else {
            sendOrQueueCommand(makeStartCommand(target.id))
        }
    }

    fun pauseSession(item: SharedWorkItem) {
        scope.launch { pauseSessionAwait(item) }
    }

    suspend fun pauseSessionAwait(item: SharedWorkItem) {
        val now = System.currentTimeMillis()
        val optimisticPaused = item.applySessionUpdate(item.pausedAt(now))
        applyOptimisticPause(item.id, now)
        publishLiveTimerToPhone(optimisticPaused, now)
        if (getOrInitAuth().currentUser != null) {
            firestoreRepo.pauseWorkSession(item, now)
                .onFailure { enqueueOrWarn(makePauseCommand(item.id), it.message) }
        } else {
            sendOrQueueCommand(makePauseCommand(item.id))
        }
    }

    fun advancePhase(item: SharedWorkItem): Job = scope.launch {
        advancePhaseAwait(item)
    }

    suspend fun advancePhaseAwait(item: SharedWorkItem) {
        val now = System.currentTimeMillis()
        val cmd = WearCommand(
            commandId = UUID.randomUUID().toString(),
            type = WearCommandType.ADVANCE_PHASE,
            itemId = item.id,
            expectedPhase = item.pomodoroPhase,
            expectedPeriodIndex = item.currentPeriodIndex
        )
        val previewNext = item.computePomodoroSnapshot(now).nextSlot
        val keepRunning = item.status == WatchWorkStatus.IN_PROGRESS.name
        val previewItem = item.applySessionUpdate(item.advancedAt(now, previewNext, keepRunning))
        val optimisticNext = applyOptimisticAdvance(item.id, now)
        publishLiveTimerToPhone(if (previewNext != null && keepRunning) previewItem else null, now)
        if (getOrInitAuth().currentUser != null) {
            firestoreRepo.advancePomodoroPhase(item, autoContinue = keepRunning, nowMillis = now)
                .onSuccess { next ->
                    val msg = next?.let { "Moved to ${it.label}" } ?: if (item.isRecurring) {
                        "Rolled to next occurrence"
                    } else {
                        "Work item completed!"
                    }
                    _events.tryEmit(msg)
                }
                .onFailure { enqueueOrWarn(cmd, it.message) }
        } else {
            sendOrQueueCommand(cmd)
            val msg = optimisticNext?.let { "Moved to ${it.label}" } ?: if (item.isRecurring) {
                "Rolled to next occurrence"
            } else {
                "Work item completed!"
            }
            _events.tryEmit(msg)
        }
    }

    fun rewindPhase(item: SharedWorkItem): Job = scope.launch {
        rewindPhaseAwait(item)
    }

    suspend fun rewindPhaseAwait(item: SharedWorkItem) {
        val now = System.currentTimeMillis()
        val cmd = WearCommand(
            commandId = UUID.randomUUID().toString(),
            type = WearCommandType.REWIND_PHASE,
            itemId = item.id,
            expectedPhase = item.pomodoroPhase,
            expectedPeriodIndex = item.currentPeriodIndex
        )
        val previewPrev = item.computePomodoroSnapshot(now).previousSlot
        val keepRunning = item.status == WatchWorkStatus.IN_PROGRESS.name
        if (previewPrev != null && keepRunning) {
            publishLiveTimerToPhone(item.applySessionUpdate(item.rewoundAt(now, previewPrev, true)), now)
        }
        val optimisticPrev = applyOptimisticRewind(item.id, now)
        if (getOrInitAuth().currentUser != null) {
            firestoreRepo.rewindPomodoroPhase(
                item = item,
                autoContinue = keepRunning,
                nowMillis = now
            )
                .onSuccess { prev ->
                    if (prev != null) {
                        _events.tryEmit("Back to ${prev.label}")
                    }
                }
                .onFailure { enqueueOrWarn(cmd, it.message) }
        } else {
            if (optimisticPrev == null) return
            sendOrQueueCommand(cmd)
            _events.tryEmit("Back to ${optimisticPrev.label}")
        }
    }

    fun completeSession(item: SharedWorkItem) {
        scope.launch { completeSessionAwait(item) }
    }

    suspend fun completeSessionAwait(item: SharedWorkItem) {
        val now = System.currentTimeMillis()
        val cmd = WearCommand(
            commandId = UUID.randomUUID().toString(),
            type = WearCommandType.COMPLETE_SESSION,
            itemId = item.id
        )
        val owningProject = _dashboardData.value.projectFor(item.projectId)
        val safeTitle = PublicAliasGenerator.displayTitle(item, owningProject, emptySet())
        val optimisticRolledOver = applyOptimisticComplete(item.id, now)
        publishLiveTimerToPhone(null, now)
        if (getOrInitAuth().currentUser != null) {
            firestoreRepo.completeWorkSession(item, now)
                .onSuccess { rolledOver ->
                    val shouldAutoDelete = !rolledOver && owningProject?.autoDeleteOnComplete == true
                    if (shouldAutoDelete) {
                        _events.tryEmit("Completed — removing soon")
                        scope.launch {
                            kotlinx.coroutines.delay(6_000L)
                            firestoreRepo.deleteWorkItem(item.id)
                        }
                    } else {
                        _events.tryEmit(if (rolledOver) "Rolled \"$safeTitle\"" else "Completed \"$safeTitle\"")
                    }
                }
                .onFailure { enqueueOrWarn(cmd, it.message) }
        } else {
            sendOrQueueCommand(cmd)
            val shouldAutoDelete = !optimisticRolledOver && owningProject?.autoDeleteOnComplete == true
            if (shouldAutoDelete) {
                _events.tryEmit("Completed — removing soon")
                scope.launch {
                    kotlinx.coroutines.delay(6_000L)
                    deleteWorkItemAwait(item)
                }
            } else {
                _events.tryEmit(if (optimisticRolledOver) "Rolled \"$safeTitle\"" else "Completed \"$safeTitle\"")
            }
        }
    }

    fun resetSession(item: SharedWorkItem) {
        scope.launch { resetSessionAwait(item) }
    }

    suspend fun resetSessionAwait(item: SharedWorkItem) {
        val now = System.currentTimeMillis()
        val cmd = WearCommand(
            commandId = UUID.randomUUID().toString(),
            type = WearCommandType.RESET_SESSION,
            itemId = item.id
        )
        if (item.status == WatchWorkStatus.IN_PROGRESS.name) {
            publishLiveTimerToPhone(null, now)
        }
        updateLocalSnapshot { snap ->
            snap.copy(workItems = snap.workItems.map {
                if (it.id == item.id) it.applySessionUpdate(it.reopenedAt()) else it
            })
        }
        if (getOrInitAuth().currentUser != null) {
            firestoreRepo.resetWorkSession(item)
                .onSuccess { _events.tryEmit("Session reset") }
                .onFailure { enqueueOrWarn(cmd, it.message) }
        } else {
            sendOrQueueCommand(cmd)
            _events.tryEmit("Session reset")
        }
    }

    private fun resolveTargetDayAnchor(item: SharedWorkItem, offsetDays: Int, nowMillis: Long): Long {
        val targetDayStart = SharedTimeFormatting.startOfDayOffsetMillis(offsetDays, nowMillis)
        if (!item.scheduleHasTime || item.scheduledStartMillis <= 0L) return targetDayStart
        val srcCal = java.util.Calendar.getInstance().apply { timeInMillis = item.scheduledStartMillis }
        return java.util.Calendar.getInstance().apply {
            timeInMillis = targetDayStart
            set(java.util.Calendar.HOUR_OF_DAY, srcCal.get(java.util.Calendar.HOUR_OF_DAY))
            set(java.util.Calendar.MINUTE, srcCal.get(java.util.Calendar.MINUTE))
            set(java.util.Calendar.SECOND, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    fun continueToday(item: SharedWorkItem) {
        scope.launch { rescheduleItemToDayOffset(item, 0, "Moved to Today") }
    }

    fun moveToTomorrow(item: SharedWorkItem) {
        scope.launch { rescheduleItemToDayOffset(item, 1, "Moved to Tomorrow") }
    }

    private suspend fun rescheduleItemToDayOffset(item: SharedWorkItem, offsetDays: Int, successMsg: String) {
        val now = System.currentTimeMillis()
        val newStart = resolveTargetDayAnchor(item, offsetDays, now)
        val cmd = WearCommand(
            commandId = UUID.randomUUID().toString(),
            type = WearCommandType.UPDATE_WORK_ITEM,
            itemId = item.id,
            projectId = item.projectId,
            title = item.title,
            notes = item.notes,
            priority = item.priority,
            scheduledStartMillis = newStart,
            scheduleHasTime = item.scheduleHasTime,
            deadlineMillis = item.deadlineMillis,
            deadlineHasTime = item.deadlineHasTime,
            pomodoroWorkMinutes = item.effectiveWorkMinutes,
            pomodoroBreakMinutes = item.effectiveBreakMinutes,
            pomodoroWorkPeriods = item.effectiveWorkPeriods,
            pomodoroBreakCount = item.effectiveBreakCount,
            recurrenceType = item.recurrenceType,
            recurrenceDaysMask = item.recurrenceDaysMask,
            recurrenceIntervalDays = item.recurrenceIntervalDays,
            recurrenceMaxCount = item.recurrenceMaxCount,
            recurrenceEndAfterDays = item.recurrenceEndAfterDays,
            recurrenceEndAnchorMillis = item.recurrenceEndAnchorMillis
        )
        updateLocalSnapshot { snap ->
            snap.copy(workItems = snap.workItems.map {
                if (it.id == item.id) it.copy(scheduledStartMillis = newStart) else it
            })
        }
        if (getOrInitAuth().currentUser != null) {
            firestoreRepo.rescheduleWorkItemDate(item, newStart, item.scheduleHasTime)
                .onSuccess { _events.tryEmit(successMsg) }
                .onFailure { enqueueOrWarn(cmd, it.message) }
        } else {
            sendOrQueueCommand(cmd)
            _events.tryEmit(successMsg)
        }
    }

    fun reopenWorkItem(item: SharedWorkItem) {
        val cmd = WearCommand(
            commandId = UUID.randomUUID().toString(),
            type = WearCommandType.REOPEN_ITEM,
            itemId = item.id
        )
        scope.launch {
            updateLocalSnapshot { snap ->
                snap.copy(workItems = snap.workItems.map {
                    if (it.id == item.id) {
                        it.copy(
                            status = WatchWorkStatus.TODO.name,
                            sessionStartedAtMillis = 0L,
                            phaseElapsedSeconds = 0L,
                            currentPeriodIndex = 1L,
                            pomodoroPhase = "WORK"
                        )
                    } else it
                })
            }
            if (getOrInitAuth().currentUser != null) {
                firestoreRepo.reopenWorkItem(item)
                    .onSuccess { _events.tryEmit("Reopened") }
                    .onFailure { enqueueOrWarn(cmd, it.message) }
            } else {
                sendOrQueueCommand(cmd)
                _events.tryEmit("Reopened")
            }
        }
    }

    fun postponeWorkItem(item: SharedWorkItem) {
        val cmd = WearCommand(
            commandId = UUID.randomUUID().toString(),
            type = WearCommandType.POSTPONE_ITEM,
            itemId = item.id
        )
        scope.launch {
            val baseStart = if (item.scheduledStartMillis > 0L) item.scheduledStartMillis else System.currentTimeMillis()
            val newStart = baseStart + 86_400_000L
            updateLocalSnapshot { snap ->
                snap.copy(workItems = snap.workItems.map {
                    if (it.id == item.id) it.copy(scheduledStartMillis = newStart) else it
                })
            }
            if (getOrInitAuth().currentUser != null) {
                firestoreRepo.postponeWorkItem(item)
                    .onSuccess { _events.tryEmit("Moved +1 day") }
                    .onFailure { enqueueOrWarn(cmd, it.message) }
            } else {
                sendOrQueueCommand(cmd)
                _events.tryEmit("Moved +1 day")
            }
        }
    }

    fun duplicateWorkItem(item: SharedWorkItem) {
        val cmd = WearCommand(
            commandId = UUID.randomUUID().toString(),
            type = WearCommandType.DUPLICATE_ITEM,
            itemId = item.id
        )
        scope.launch {
            if (getOrInitAuth().currentUser != null) {
                firestoreRepo.duplicateWorkItem(item)
                    .onSuccess { _events.tryEmit("Duplicated") }
                    .onFailure { enqueueOrWarn(cmd, it.message) }
            } else {
                sendOrQueueCommand(cmd)
                _events.tryEmit("Duplicating on phone…")
            }
        }
    }

    fun updateProgress(item: SharedWorkItem, newPercent: Long) {
        val clamped = newPercent.coerceIn(0L, 100L)
        val cmd = WearCommand(
            commandId = UUID.randomUUID().toString(),
            type = WearCommandType.UPDATE_PROGRESS,
            itemId = item.id,
            progressPercent = clamped
        )
        val owningProject = _dashboardData.value.projectFor(item.projectId)
        scope.launch {
            val now = System.currentTimeMillis()
            var rolledOver = false
            updateLocalSnapshot { snap ->
                snap.copy(workItems = snap.workItems.map {
                    if (it.id == item.id) {
                        val (update, rolled) = it.progressUpdatedAt(now, clamped)
                        rolledOver = rolled
                        it.applySessionUpdate(update)
                    } else it
                })
            }
            if (getOrInitAuth().currentUser != null) {
                firestoreRepo.updateProgressPercent(item, clamped)
                    .onSuccess { remoteRolledOver ->
                        val shouldAutoDelete = clamped >= 100L && !remoteRolledOver && owningProject?.autoDeleteOnComplete == true
                        if (shouldAutoDelete) {
                            _events.tryEmit("Completed — removing soon")
                            scope.launch {
                                kotlinx.coroutines.delay(6_000L)
                                deleteWorkItemAwait(item)
                            }
                        } else if (remoteRolledOver) {
                            _events.tryEmit("Rolled to next occurrence")
                        }
                    }
                    .onFailure { enqueueOrWarn(cmd, it.message) }
            } else {
                sendOrQueueCommand(cmd)
                val shouldAutoDelete = clamped >= 100L && !rolledOver && owningProject?.autoDeleteOnComplete == true
                if (shouldAutoDelete) {
                    _events.tryEmit("Completed — removing soon")
                    scope.launch {
                        kotlinx.coroutines.delay(6_000L)
                        deleteWorkItemAwait(item)
                    }
                } else if (rolledOver) {
                    _events.tryEmit("Rolled to next occurrence")
                }
            }
        }
    }

    fun deleteWorkItem(item: SharedWorkItem) {
        scope.launch { deleteWorkItemAwait(item) }
    }

    suspend fun deleteWorkItemAwait(item: SharedWorkItem): Result<Unit> {
        val cmd = WearCommand(
            commandId = UUID.randomUUID().toString(),
            type = WearCommandType.DELETE_ITEM,
            itemId = item.id
        )
        updateLocalSnapshot { snap ->
            snap.copy(workItems = snap.workItems.filterNot { it.id == item.id })
        }
        return if (getOrInitAuth().currentUser != null) {
            firestoreRepo.deleteWorkItem(item.id)
                .onSuccess { _events.tryEmit("Deleted") }
                .onFailure { enqueueOrWarn(cmd, it.message) }
        } else {
            sendOrQueueCommand(cmd)
            _events.tryEmit("Deleted")
            Result.success(Unit)
        }
    }

    suspend fun updateTaskScheduleAndFocusAwait(
        item: SharedWorkItem,
        valid: ScopedEditValidationResult.Valid
    ): Result<Unit> {
        val cmd = WearCommand(
            commandId = UUID.randomUUID().toString(),
            type = WearCommandType.UPDATE_TASK_SCHEDULE_AND_FOCUS,
            itemId = item.id,
            scheduledStartMillis = valid.scheduledStartMillis,
            scheduleHasTime = valid.scheduleHasTime,
            deadlineMillis = valid.deadlineMillis,
            deadlineHasTime = valid.deadlineHasTime,
            pomodoroWorkMinutes = valid.pomodoroWorkMinutes,
            pomodoroBreakMinutes = valid.pomodoroBreakMinutes,
            pomodoroWorkPeriods = valid.pomodoroWorkPeriods,
            pomodoroBreakCount = valid.pomodoroBreakCount
        )
        val clampedIndex = item.currentPeriodIndex.coerceIn(1L, valid.pomodoroWorkPeriods)
        val clampedPhase = if (valid.pomodoroBreakCount == 0L && item.pomodoroPhase == "BREAK") {
            "WORK"
        } else {
            item.pomodoroPhase
        }
        updateLocalSnapshot { snap ->
            snap.copy(workItems = snap.workItems.map { current ->
                if (current.id == item.id) {
                    current.copy(
                        scheduledStartMillis = valid.scheduledStartMillis,
                        scheduleHasTime = valid.scheduleHasTime,
                        deadlineMillis = valid.deadlineMillis,
                        deadlineHasTime = valid.deadlineHasTime,
                        pomodoroWorkMinutes = valid.pomodoroWorkMinutes,
                        pomodoroBreakMinutes = valid.pomodoroBreakMinutes,
                        pomodoroWorkPeriods = valid.pomodoroWorkPeriods,
                        pomodoroBreakCount = valid.pomodoroBreakCount,
                        projectedDurationMinutes = valid.projectedDurationMinutes,
                        pomodoroPhase = clampedPhase,
                        currentPeriodIndex = clampedIndex
                    )
                } else current
            })
        }
        return if (getOrInitAuth().currentUser != null) {
            firestoreRepo.updateTaskScheduleAndFocus(item, valid)
                .onSuccess { _events.tryEmit("Task schedule updated") }
                .onFailure { enqueueOrWarn(cmd, it.message) }
        } else {
            sendOrQueueCommand(cmd)
            _events.tryEmit("Task schedule updated")
            Result.success(Unit)
        }
    }

    fun saveProject(
        existingProjectId: String?,
        name: String,
        description: String,
        colorKey: String,
        iconKey: String,
        deadlineMillis: Long,
        autoDeleteOnComplete: Boolean = false,
        protectedProject: Boolean = false
    ) {
        scope.launch {
            val isCreate = existingProjectId.isNullOrBlank()
            val generatedProjId = if (isCreate) "proj_${UUID.randomUUID().toString().replace("-", "").take(18)}" else existingProjectId!!
            if (isCreate) {
                val tempProj = SharedProject(
                    id = generatedProjId,
                    userId = _dashboardData.value.userId,
                    name = name.trim().take(60),
                    description = description.trim().take(300),
                    colorKey = colorKey,
                    iconKey = iconKey,
                    deadlineMillis = deadlineMillis,
                    autoDeleteOnComplete = autoDeleteOnComplete,
                    protectedProject = protectedProject,
                    createdAtMillis = System.currentTimeMillis()
                )
                updateLocalSnapshot { it.copy(projects = listOf(tempProj) + it.projects) }
            } else {
                updateLocalSnapshot { snap ->
                    snap.copy(projects = snap.projects.map {
                        if (it.id == existingProjectId) {
                            it.copy(
                                name = name.trim().take(60),
                                description = description.trim().take(300),
                                colorKey = colorKey,
                                iconKey = iconKey,
                                deadlineMillis = deadlineMillis,
                                autoDeleteOnComplete = autoDeleteOnComplete,
                                protectedProject = protectedProject
                            )
                        } else it
                    })
                }
            }
            if (getOrInitAuth().currentUser != null) {
                val res = if (isCreate) {
                    firestoreRepo.createProject(
                        name = name,
                        description = description,
                        colorKey = colorKey,
                        iconKey = iconKey,
                        deadlineMillis = deadlineMillis,
                        autoDeleteOnComplete = autoDeleteOnComplete,
                        protectedProject = protectedProject,
                        explicitDocId = generatedProjId
                    ).map { }
                } else {
                    firestoreRepo.updateProject(
                        projectId = existingProjectId!!,
                        name = name,
                        description = description,
                        colorKey = colorKey,
                        iconKey = iconKey,
                        deadlineMillis = deadlineMillis,
                        autoDeleteOnComplete = autoDeleteOnComplete,
                        protectedProject = protectedProject
                    )
                }
                res.onSuccess { _events.tryEmit(if (isCreate) "Project created" else "Project updated") }
                    .onFailure { _events.tryEmit(it.message ?: "Save failed") }
            } else {
                val cmd = WearCommand(
                    commandId = UUID.randomUUID().toString(),
                    type = if (isCreate) WearCommandType.CREATE_PROJECT else WearCommandType.UPDATE_PROJECT,
                    projectId = if (isCreate) "" else existingProjectId.orEmpty(),
                    name = name,
                    description = description,
                    colorKey = colorKey,
                    iconKey = iconKey,
                    deadlineMillis = deadlineMillis,
                    autoDeleteOnComplete = autoDeleteOnComplete,
                    protectedProject = protectedProject
                )
                sendOrQueueCommand(cmd)
                _events.tryEmit(if (isCreate) "Project created" else "Project updated")
            }
        }
    }

    fun setProjectArchived(project: SharedProject, archived: Boolean) {
        scope.launch { setProjectArchivedAwait(project, archived) }
    }

    suspend fun setProjectArchivedAwait(project: SharedProject, archived: Boolean): Result<Unit> {
        val cmd = WearCommand(
            commandId = UUID.randomUUID().toString(),
            type = WearCommandType.SET_PROJECT_ARCHIVED,
            projectId = project.id,
            archived = archived
        )
        updateLocalSnapshot { snap ->
            snap.copy(
                projects = snap.projects.map {
                    if (it.id == project.id) it.copy(archived = archived) else it
                }
            )
        }
        return if (getOrInitAuth().currentUser != null) {
            firestoreRepo.setProjectArchived(project.id, archived)
                .onSuccess {
                    _events.tryEmit(if (archived) "Archived \"${project.name}\"" else "Unarchived \"${project.name}\"")
                }
                .onFailure { enqueueOrWarn(cmd, it.message) }
        } else {
            sendOrQueueCommand(cmd)
            _events.tryEmit(if (archived) "Archived \"${project.name}\"" else "Unarchived \"${project.name}\"")
            Result.success(Unit)
        }
    }

    fun deleteProject(project: SharedProject, childItems: List<SharedWorkItem>) {
        scope.launch { deleteProjectAwait(project, childItems) }
    }

    suspend fun deleteProjectAwait(project: SharedProject, childItems: List<SharedWorkItem>): Result<Unit> {
        val cmd = WearCommand(
            commandId = UUID.randomUUID().toString(),
            type = WearCommandType.DELETE_PROJECT,
            projectId = project.id
        )
        updateLocalSnapshot { snap ->
            snap.copy(
                projects = snap.projects.filterNot { it.id == project.id },
                workItems = snap.workItems.filterNot { it.projectId == project.id }
            )
        }
        return if (getOrInitAuth().currentUser != null) {
            firestoreRepo.deleteProjectAndWorkItems(project.id, childItems.map { it.id })
                .onSuccess { _events.tryEmit("Project deleted") }
                .onFailure { enqueueOrWarn(cmd, it.message) }
        } else {
            sendOrQueueCommand(cmd)
            _events.tryEmit("Project deleted")
            Result.success(Unit)
        }
    }

    fun saveWorkItem(
        existingItem: SharedWorkItem?,
        projectId: String,
        title: String,
        notes: String,
        priorityKey: String,
        scheduledStartMillis: Long,
        scheduleHasTime: Boolean = true,
        pomodoroWorkMinutes: Long,
        pomodoroBreakMinutes: Long,
        pomodoroWorkPeriods: Long,
        pomodoroBreakCount: Long,
        deadlineMillis: Long,
        deadlineHasTime: Boolean = false,
        recurrenceType: String = SharedRecurrenceEngine.RECURRENCE_NONE,
        recurrenceDaysMask: Long = 0L,
        recurrenceIntervalDays: Long = 1L,
        recurrenceMaxCount: Long = 0L,
        recurrenceEndAfterDays: Long = 0L,
        recurrenceEndAnchorMillis: Long = 0L,
        cardFinishOverride: String = existingItem?.cardFinishOverride ?: ""
    ) {
        scope.launch {
            val isRecActive = SharedRecurrenceEngine.isRecurring(recurrenceType, recurrenceDaysMask, recurrenceIntervalDays)
            val safeMaxCount = if (isRecActive) SharedRecurrenceEngine.sanitizeMaxCount(recurrenceMaxCount) else 0L
            val safeEndAfterDays = if (isRecActive) SharedRecurrenceEngine.sanitizeEndAfterDays(recurrenceEndAfterDays) else 0L
            val safeAnchor = if (isRecActive && safeEndAfterDays > 0L) {
                SharedRecurrenceEngine.resolveEndAnchorMillis(recurrenceEndAnchorMillis, scheduledStartMillis, System.currentTimeMillis())
            } else 0L
            val safeDuration = (pomodoroWorkPeriods.coerceIn(1L, 12L) * pomodoroWorkMinutes.coerceIn(1L, 120L)).coerceIn(1L, 1440L)
            val generatedItemId = existingItem?.id ?: "item_${UUID.randomUUID().toString().replace("-", "").take(18)}"

            // Apply optimistic update immediately so both direct-cloud and phone-bridged modes
            // reflect new/edited tasks on Today, Schedule, Projects, and Focus right away.
            if (existingItem == null) {
                val now = System.currentTimeMillis()
                val tempItem = SharedWorkItem(
                    id = generatedItemId,
                    userId = _dashboardData.value.userId,
                    projectId = projectId,
                    title = title.trim().take(100),
                    notes = notes.trim().take(500),
                    priority = priorityKey,
                    status = WatchWorkStatus.TODO.name,
                    scheduledStartMillis = scheduledStartMillis,
                    scheduleHasTime = scheduleHasTime,
                    projectedDurationMinutes = safeDuration,
                    deadlineMillis = deadlineMillis,
                    deadlineHasTime = deadlineHasTime,
                    pomodoroWorkMinutes = pomodoroWorkMinutes,
                    pomodoroBreakMinutes = pomodoroBreakMinutes,
                    pomodoroWorkPeriods = pomodoroWorkPeriods,
                    pomodoroBreakCount = pomodoroBreakCount,
                    recurrenceType = recurrenceType,
                    recurrenceDaysMask = recurrenceDaysMask,
                    recurrenceIntervalDays = recurrenceIntervalDays,
                    recurrenceMaxCount = safeMaxCount,
                    recurrenceCompletedCount = 0L,
                    recurrenceEndAfterDays = safeEndAfterDays,
                    recurrenceEndAnchorMillis = safeAnchor,
                    recurrenceSeriesFinished = false,
                    publicName = PublicAliasGenerator.generate(generatedItemId),
                    cardFinishOverride = cardFinishOverride,
                    createdAtMillis = now,
                    updatedAtMillis = now
                )
                updateLocalSnapshot { it.copy(workItems = it.workItems + tempItem) }
            } else {
                val now = System.currentTimeMillis()
                updateLocalSnapshot { snap ->
                    snap.copy(workItems = snap.workItems.map {
                        if (it.id == existingItem.id) {
                            it.copy(
                                projectId = projectId,
                                title = title.trim().take(100),
                                notes = notes.trim().take(500),
                                priority = priorityKey,
                                scheduledStartMillis = scheduledStartMillis,
                                scheduleHasTime = scheduleHasTime,
                                projectedDurationMinutes = safeDuration,
                                deadlineMillis = deadlineMillis,
                                deadlineHasTime = deadlineHasTime,
                                pomodoroWorkMinutes = pomodoroWorkMinutes,
                                pomodoroBreakMinutes = pomodoroBreakMinutes,
                                pomodoroWorkPeriods = pomodoroWorkPeriods,
                                pomodoroBreakCount = pomodoroBreakCount,
                                recurrenceType = recurrenceType,
                                recurrenceDaysMask = recurrenceDaysMask,
                                recurrenceIntervalDays = recurrenceIntervalDays,
                                recurrenceMaxCount = safeMaxCount,
                                recurrenceCompletedCount = if (isRecActive) it.recurrenceCompletedCount else 0L,
                                recurrenceEndAfterDays = safeEndAfterDays,
                                recurrenceEndAnchorMillis = safeAnchor,
                                recurrenceSeriesFinished = false,
                                cardFinishOverride = cardFinishOverride,
                                updatedAtMillis = now
                            )
                        } else it
                    })
                }
            }

            if (getOrInitAuth().currentUser != null) {
                val res = if (existingItem == null) {
                    firestoreRepo.createWorkItem(
                        projectId, title, notes, priorityKey, scheduledStartMillis, scheduleHasTime,
                        pomodoroWorkMinutes, pomodoroBreakMinutes, pomodoroWorkPeriods, pomodoroBreakCount,
                        deadlineMillis, deadlineHasTime, recurrenceType, recurrenceDaysMask, recurrenceIntervalDays,
                        safeMaxCount, safeEndAfterDays, safeAnchor, cardFinishOverride,
                        explicitDocId = generatedItemId
                    ).map { }
                } else {
                    firestoreRepo.updateWorkItemDetails(
                        existingItem, projectId, title, notes, priorityKey, scheduledStartMillis, scheduleHasTime,
                        pomodoroWorkMinutes, pomodoroBreakMinutes, pomodoroWorkPeriods, pomodoroBreakCount,
                        deadlineMillis, deadlineHasTime, recurrenceType, recurrenceDaysMask, recurrenceIntervalDays,
                        safeMaxCount, safeEndAfterDays, safeAnchor, cardFinishOverride
                    )
                }
                res.onSuccess { _events.tryEmit(if (existingItem == null) "Work item added" else "Work item updated") }
                    .onFailure { _events.tryEmit(it.message ?: "Save failed") }
            } else {
                val cmd = WearCommand(
                    commandId = UUID.randomUUID().toString(),
                    type = if (existingItem == null) WearCommandType.CREATE_WORK_ITEM else WearCommandType.UPDATE_WORK_ITEM,
                    itemId = existingItem?.id.orEmpty(),
                    projectId = projectId,
                    title = title,
                    notes = notes,
                    priority = priorityKey,
                    scheduledStartMillis = scheduledStartMillis,
                    scheduleHasTime = scheduleHasTime,
                    deadlineMillis = deadlineMillis,
                    deadlineHasTime = deadlineHasTime,
                    pomodoroWorkMinutes = pomodoroWorkMinutes,
                    pomodoroBreakMinutes = pomodoroBreakMinutes,
                    pomodoroWorkPeriods = pomodoroWorkPeriods,
                    pomodoroBreakCount = pomodoroBreakCount,
                    recurrenceType = recurrenceType,
                    recurrenceDaysMask = recurrenceDaysMask,
                    recurrenceIntervalDays = recurrenceIntervalDays,
                    recurrenceMaxCount = safeMaxCount,
                    recurrenceEndAfterDays = safeEndAfterDays,
                    recurrenceEndAnchorMillis = safeAnchor,
                    cardFinishOverride = cardFinishOverride
                )
                sendOrQueueCommand(cmd)
                _events.tryEmit(if (existingItem == null) "Work item added" else "Work item updated")
            }
        }
    }

    private fun makeStartCommand(itemId: String) = WearCommand(
        commandId = UUID.randomUUID().toString(),
        type = WearCommandType.START_SESSION,
        itemId = itemId
    )

    private fun makePauseCommand(itemId: String) = WearCommand(
        commandId = UUID.randomUUID().toString(),
        type = WearCommandType.PAUSE_SESSION,
        itemId = itemId
    )

    private fun updateLocalSnapshot(transform: (WearSyncSnapshot) -> WearSyncSnapshot) {
        val now = System.currentTimeMillis()
        val toPersist: WearSyncSnapshot
        synchronized(stateLock) {
            lastLocalMutationMillis = now
            val currentCloud = lastCloudSnapshot
            if (currentCloud != null) {
                val updatedCloud = transform(currentCloud).copy(publishedAtMillis = now)
                lastCloudSnapshot = updatedCloud
                lastCloudReceivedAtLocalMillis = now
                toPersist = updatedCloud
            } else {
                toPersist = transform(lastPhoneSnapshot)
            }
            // Keep phone mirror synchronized with local optimistic state WITHOUT mutating
            // `lastRemotePhonePublishedAtMillis`, so subsequent phone pushes aren't dropped.
            lastPhoneSnapshot = transform(lastPhoneSnapshot)
            if (currentCloud == null) {
                lastPhoneReceivedAtLocalMillis = now
            }
        }
        runCatching { localStore.saveSnapshot(toPersist) }
        recomputeDashboard()
    }

    private fun applyOptimisticStart(itemId: String, now: Long) {
        updateLocalSnapshot { snap ->
            snap.copy(
                workItems = snap.workItems.map { item ->
                    when {
                        // Shared transition rule — identical to both Firestore repositories.
                        item.id == itemId -> item.applySessionUpdate(item.startedAt(now))
                        item.status == WatchWorkStatus.IN_PROGRESS.name ->
                            item.applySessionUpdate(item.pausedAt(now))
                        else -> item
                    }
                }
            )
        }
    }

    private fun applyOptimisticPause(itemId: String, now: Long) {
        updateLocalSnapshot { snap ->
            snap.copy(
                workItems = snap.workItems.map { item ->
                    if (item.id == itemId) item.applySessionUpdate(item.pausedAt(now)) else item
                }
            )
        }
    }

    private fun applyOptimisticAdvance(itemId: String, now: Long): SharedPomodoroSlot? {
        var nextResult: SharedPomodoroSlot? = null
        updateLocalSnapshot { snap ->
            snap.copy(
                workItems = snap.workItems.map { item ->
                    if (item.id == itemId) {
                        val nextSlot = item.computePomodoroSnapshot(now).nextSlot
                        nextResult = nextSlot
                        val keepRunning = item.status == WatchWorkStatus.IN_PROGRESS.name
                        item.applySessionUpdate(item.advancedAt(now, nextSlot, keepRunning))
                    } else item
                }
            )
        }
        return nextResult
    }

    private fun applyOptimisticRewind(itemId: String, now: Long): SharedPomodoroSlot? {
        var prevResult: SharedPomodoroSlot? = null
        updateLocalSnapshot { snap ->
            snap.copy(
                workItems = snap.workItems.map { item ->
                    if (item.id == itemId && item.status != WatchWorkStatus.DONE.name) {
                        val prevSlot = item.computePomodoroSnapshot(now).previousSlot
                        if (prevSlot != null) {
                            prevResult = prevSlot
                            val keepRunning = item.status == WatchWorkStatus.IN_PROGRESS.name
                            item.applySessionUpdate(item.rewoundAt(now, prevSlot, keepRunning))
                        } else {
                            item
                        }
                    } else item
                }
            )
        }
        return prevResult
    }

    private fun applyOptimisticComplete(itemId: String, now: Long): Boolean {
        var rolledOver = false
        updateLocalSnapshot { snap ->
            snap.copy(
                workItems = snap.workItems.map { item ->
                    if (item.id == itemId) {
                        val (update, rolled) = item.rolledOverOrCompletedAt(now)
                        rolledOver = rolled
                        item.applySessionUpdate(update)
                    } else item
                }
            )
        }
        return rolledOver
    }

    private suspend fun enqueueOrWarn(cmd: WearCommand, message: String?) {
        localStore.enqueueCommand(cmd)
        invalidateQueueCountCache()
        recomputeDashboard()
        _events.tryEmit(message ?: "Queued for sync")
    }

    private suspend fun sendOrQueueCommand(cmd: WearCommand) {
        val bytes = WearSyncCodec.encodeCommand(cmd).toByteArray(Charsets.UTF_8)
        val sent = sendMessageToPhone(WearSyncContract.PATH_COMMAND, bytes)
        if (!sent) {
            localStore.enqueueCommand(cmd)
            invalidateQueueCountCache()
            recomputeDashboard()
        }
    }

    private suspend fun flushPendingQueue() {
        val pending = localStore.readPendingCommands()
        if (pending.isEmpty()) return
        val succeeded = mutableSetOf<String>()
        for (cmd in pending) {
            val ok = sendMessageToPhone(
                WearSyncContract.PATH_COMMAND,
                WearSyncCodec.encodeCommand(cmd).toByteArray(Charsets.UTF_8)
            )
            if (ok) {
                succeeded += cmd.commandId
            } else {
                break
            }
        }
        if (succeeded.isNotEmpty()) {
            localStore.removeCommands(succeeded)
            invalidateQueueCountCache()
            recomputeDashboard()
        }
    }

    private suspend fun sendMessageToPhone(path: String, data: ByteArray): Boolean {
        if (!isWearApiAvailable()) return false
        refreshPhoneNodes()
        val nodes = phoneNodeIds
        if (nodes.isEmpty()) return false
        return try {
            val client = Wearable.getMessageClient(appContext)
            var anyOk = false
            for (nodeId in nodes) {
                runCatching { client.sendMessage(nodeId, path, data).await() }
                    .onSuccess { anyOk = true }
            }
            anyOk
        } catch (e: Exception) {
            Log.d(TAG, "sendMessageToPhone($path) failed: ${e.message}")
            false
        }
    }

    companion object {
        private const val TAG = "WatchSyncCoordinator"

        @Volatile
        private var instance: WatchSyncCoordinator? = null

        fun getInstance(context: Context): WatchSyncCoordinator {
            return instance ?: synchronized(this) {
                instance ?: WatchSyncCoordinator(context.applicationContext).also { instance = it }
            }
        }
    }
}

internal object WatchSnapshotSelector {
    /**
     * Picks the freshest snapshot between direct Firestore and the phone Data Layer mirror.
     * When direct cloud is active, a fresher phone snapshot is allowed to overtake it as long
     * as the phone snapshot arrived after both the last cloud emission and our last local tap
     * (preventing stale phone echoes from rolling back optimistic wrist actions).
     */
    fun selectActiveSnapshot(
        isDirectCloudActive: Boolean,
        cloudSnapshot: WearSyncSnapshot?,
        phoneSnapshot: WearSyncSnapshot,
        cloudReceivedAtLocalMillis: Long,
        phoneReceivedAtLocalMillis: Long,
        lastLocalMutationMillis: Long
    ): WearSyncSnapshot {
        val phoneHasData = phoneSnapshot.userId.isNotBlank() ||
            phoneSnapshot.projects.isNotEmpty() ||
            phoneSnapshot.workItems.isNotEmpty()
        if (!isDirectCloudActive || cloudSnapshot == null) {
            return phoneSnapshot
        }
        val phoneIsNewer = phoneHasData &&
            phoneReceivedAtLocalMillis > cloudReceivedAtLocalMillis &&
            phoneReceivedAtLocalMillis > lastLocalMutationMillis
        return if (phoneIsNewer) phoneSnapshot else cloudSnapshot
    }
}


package com.example

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.nfc.NfcAdapter
import android.nfc.Tag
import android.os.Build
import android.os.Bundle
import androidx.fragment.app.FragmentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.liveupdates.WorkSessionNotificationHelper
import com.example.nfc.NfcPayload
import com.example.nfc.NfcUriCodec
import com.example.nfc.extractTagFromIntent
import com.example.nfc.hasNfcHardware
import com.example.settings.AppPreferencesStore
import com.example.settings.AppThemeMode
import com.example.settings.UserPreferences
import com.example.ui.TaskPulseRootApp
import com.example.ui.components.LocalHdrWindowController
import com.example.ui.components.rememberHdrWindowController
import com.example.ui.components.rememberReducedMotion
import com.example.ui.theme.TaskPulseTheme
import com.example.wearsync.PhoneWearSyncManager

@Immutable
sealed interface AppLaunchRoute {
    val nonce: Long

    data class QuickCapture(override val nonce: Long) : AppLaunchRoute
    data class NewWorkItem(override val nonce: Long) : AppLaunchRoute
    data class OpenToday(override val nonce: Long) : AppLaunchRoute
    data class OpenFocus(override val nonce: Long) : AppLaunchRoute
    data class ToggleFocus(override val nonce: Long) : AppLaunchRoute
    data class FocusItem(
        val itemId: String,
        val autoStart: Boolean,
        override val nonce: Long
    ) : AppLaunchRoute
    data class OpenProject(
        val projectId: String,
        override val nonce: Long
    ) : AppLaunchRoute
    data class NfcAction(
        val payload: NfcPayload,
        override val nonce: Long
    ) : AppLaunchRoute
}

class MainActivity : FragmentActivity() {

    private var pendingLaunchAction by mutableStateOf<String?>(null)
    private var pendingLaunchRoute by mutableStateOf<AppLaunchRoute?>(null)
    private var pendingWearAuthNodeId by mutableStateOf<String?>(null)
    @Volatile
    private var pendingNfcTagWriter: ((Tag) -> Unit)? = null
    private var foregroundDispatchRegistered: Boolean = false
    private var deviceHasNfc: Boolean = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        deviceHasNfc = hasNfcHardware(this)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT)
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
        }
        WorkSessionNotificationHelper.ensureChannel(this)
        if (!shouldIgnoreLaunchIntent(intent, isActivityRecreated = savedInstanceState != null)) {
            handleLaunchIntent(intent)
        }
        setContent {
            val prefsStore = remember { AppPreferencesStore(applicationContext) }
            val userPrefs by prefsStore.preferences.collectAsStateWithLifecycle(initialValue = UserPreferences())
            val reducedMotion = rememberReducedMotion()
            val hdrController = rememberHdrWindowController(
                enabled = userPrefs.hdrEffectsEnabled,
                reducedMotion = reducedMotion
            )
            val darkTheme = when (userPrefs.themeMode) {
                AppThemeMode.SYSTEM -> isSystemInDarkTheme()
                AppThemeMode.LIGHT -> false
                AppThemeMode.DARK -> true
            }
            CompositionLocalProvider(LocalHdrWindowController provides hdrController) {
                TaskPulseTheme(
                    darkTheme = darkTheme,
                    colorPreset = userPrefs.themeColorPreset,
                    densityMode = userPrefs.spacingDensity,
                    fontSizePreset = userPrefs.fontSizePreset,
                    connectedListCards = userPrefs.groupedListCards
                ) {
                    TaskPulseRootApp(
                        launchAction = pendingLaunchAction,
                        onConsumeLaunchAction = { pendingLaunchAction = null },
                        launchRoute = pendingLaunchRoute,
                        onConsumeLaunchRoute = { pendingLaunchRoute = null },
                        pendingWearAuthNodeId = pendingWearAuthNodeId,
                        onConsumeWearAuthRequest = { pendingWearAuthNodeId = null },
                        onRegisterNfcTagWriter = { writer ->
                            pendingNfcTagWriter = if (deviceHasNfc) writer else null
                        },
                        externalPrefsStore = prefsStore,
                        externalUserPrefs = userPrefs
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (!deviceHasNfc) return
        val adapter = runCatching { NfcAdapter.getDefaultAdapter(this) }.getOrNull() ?: return
        if (!runCatching { adapter.isEnabled }.getOrDefault(false)) return
        runCatching {
            val dispatchIntent = Intent(this, javaClass).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
            val mutability = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                PendingIntent.FLAG_MUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            } else {
                PendingIntent.FLAG_UPDATE_CURRENT
            }
            val pendingIntent = PendingIntent.getActivity(this, 0, dispatchIntent, mutability)
            val ndefFilter = IntentFilter(NfcAdapter.ACTION_NDEF_DISCOVERED).apply {
                addDataScheme(NfcUriCodec.SCHEME)
                addDataAuthority(NfcUriCodec.HOST, null)
            }
            val tagFilter = IntentFilter(NfcAdapter.ACTION_TAG_DISCOVERED)
            val techFilter = IntentFilter(NfcAdapter.ACTION_TECH_DISCOVERED)
            adapter.enableForegroundDispatch(
                this,
                pendingIntent,
                arrayOf(ndefFilter, tagFilter, techFilter),
                null
            )
            foregroundDispatchRegistered = true
        }
    }

    override fun onPause() {
        if (foregroundDispatchRegistered) {
            foregroundDispatchRegistered = false
            runCatching { NfcAdapter.getDefaultAdapter(this)?.disableForegroundDispatch(this) }
        }
        super.onPause()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleLaunchIntent(intent)
    }

    private fun handleLaunchIntent(intent: Intent?) {
        val action = intent?.action ?: return

        // If the user is actively holding a tag against the phone to write it, intercept immediately.
        if (deviceHasNfc && (
                action == NfcAdapter.ACTION_NDEF_DISCOVERED ||
                    action == NfcAdapter.ACTION_TAG_DISCOVERED ||
                    action == NfcAdapter.ACTION_TECH_DISCOVERED
                )
        ) {
            val activeWriter = pendingNfcTagWriter
            val tag = extractTagFromIntent(intent)
            if (activeWriter != null && tag != null) {
                activeWriter.invoke(tag)
                return
            }
            val payload = NfcUriCodec.readPayloadFromIntent(intent)
            if (payload != null) {
                pendingLaunchRoute = AppLaunchRoute.NfcAction(payload, System.nanoTime())
            }
            consumeIntent()
            return
        }

        val nonce = System.nanoTime()
        when (action) {
            ACTION_QUICK_CAPTURE -> {
                pendingLaunchAction = action
                pendingLaunchRoute = AppLaunchRoute.QuickCapture(nonce)
            }
            ACTION_NEW_WORK_ITEM -> {
                pendingLaunchAction = action
                pendingLaunchRoute = AppLaunchRoute.NewWorkItem(nonce)
            }
            ACTION_OPEN_TODAY -> {
                pendingLaunchRoute = AppLaunchRoute.OpenToday(nonce)
            }
            ACTION_OPEN_FOCUS -> {
                pendingLaunchRoute = AppLaunchRoute.OpenFocus(nonce)
            }
            ACTION_TOGGLE_FOCUS -> {
                pendingLaunchRoute = AppLaunchRoute.ToggleFocus(nonce)
            }
            ACTION_FOCUS_ITEM -> {
                val itemId = intent.getStringExtra(EXTRA_ITEM_ID).orEmpty().trim()
                val autoStart = intent.getBooleanExtra(EXTRA_AUTO_START, false)
                if (itemId.isNotEmpty()) {
                    pendingLaunchRoute = AppLaunchRoute.FocusItem(itemId, autoStart, nonce)
                }
            }
            ACTION_OPEN_PROJECT -> {
                val projectId = intent.getStringExtra(EXTRA_PROJECT_ID).orEmpty().trim()
                if (projectId.isNotEmpty()) {
                    pendingLaunchRoute = AppLaunchRoute.OpenProject(projectId, nonce)
                }
            }
            Intent.ACTION_VIEW -> {
                val payload = NfcUriCodec.decode(intent.data)
                if (payload != null && deviceHasNfc) {
                    pendingLaunchRoute = AppLaunchRoute.NfcAction(payload, nonce)
                }
            }
            ACTION_WEAR_AUTH_PROMPT -> {
                pendingWearAuthNodeId = intent.getStringExtra(EXTRA_WATCH_NODE_ID).orEmpty()
                getSystemService(NotificationManager::class.java)
                    ?.cancel(PhoneWearSyncManager.WATCH_AUTH_NOTIFICATION_ID)
            }
        }
        consumeIntent()
    }

    private fun consumeIntent() {
        setIntent(
            Intent(this, javaClass).apply {
                action = Intent.ACTION_MAIN
                addCategory(Intent.CATEGORY_LAUNCHER)
            }
        )
    }

    companion object {
        const val ACTION_QUICK_CAPTURE = "com.example.action.QUICK_CAPTURE"
        const val ACTION_NEW_WORK_ITEM = "com.example.action.NEW_WORK_ITEM"
        const val ACTION_OPEN_TODAY = "com.example.action.OPEN_TODAY"
        const val ACTION_OPEN_FOCUS = "com.example.action.OPEN_FOCUS"
        const val ACTION_TOGGLE_FOCUS = "com.example.action.TOGGLE_FOCUS"
        const val ACTION_FOCUS_ITEM = "com.example.action.FOCUS_ITEM"
        const val ACTION_OPEN_PROJECT = "com.example.action.OPEN_PROJECT"
        const val ACTION_WEAR_AUTH_PROMPT = "com.example.action.WEAR_AUTH_PROMPT"

        const val EXTRA_WATCH_NODE_ID = "extra_watch_node_id"
        const val EXTRA_ITEM_ID = "extra_item_id"
        const val EXTRA_AUTO_START = "extra_auto_start"
        const val EXTRA_PROJECT_ID = "extra_project_id"
    }
}

internal fun shouldIgnoreLaunchIntent(intent: Intent?, isActivityRecreated: Boolean): Boolean {
    if (intent == null) return true
    if (isActivityRecreated) return true
    return (intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY) != 0
}

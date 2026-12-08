package com.example

import android.app.NotificationManager
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.liveupdates.WorkSessionNotificationHelper
import com.example.ui.TaskPulseRootApp
import com.example.ui.theme.TaskPulseTheme
import com.example.wearsync.PhoneWearSyncManager

class MainActivity : ComponentActivity() {

    private var pendingLaunchAction by mutableStateOf<String?>(null)
    private var pendingWearAuthNodeId by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT)
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
        }
        WorkSessionNotificationHelper.ensureChannel(this)
        handleLaunchIntent(intent)
        setContent {
            TaskPulseTheme {
                TaskPulseRootApp(
                    launchAction = pendingLaunchAction,
                    onConsumeLaunchAction = { pendingLaunchAction = null },
                    pendingWearAuthNodeId = pendingWearAuthNodeId,
                    onConsumeWearAuthRequest = { pendingWearAuthNodeId = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleLaunchIntent(intent)
    }

    private fun handleLaunchIntent(intent: Intent?) {
        val action = intent?.action ?: return
        when (action) {
            ACTION_QUICK_CAPTURE, ACTION_NEW_WORK_ITEM -> {
                pendingLaunchAction = action
            }
            ACTION_WEAR_AUTH_PROMPT -> {
                pendingWearAuthNodeId = intent.getStringExtra(EXTRA_WATCH_NODE_ID).orEmpty()
                getSystemService(NotificationManager::class.java)
                    ?.cancel(PhoneWearSyncManager.WATCH_AUTH_NOTIFICATION_ID)
            }
        }
    }

    companion object {
        const val ACTION_QUICK_CAPTURE = "com.example.action.QUICK_CAPTURE"
        const val ACTION_NEW_WORK_ITEM = "com.example.action.NEW_WORK_ITEM"
        const val ACTION_WEAR_AUTH_PROMPT = "com.example.action.WEAR_AUTH_PROMPT"
        const val EXTRA_WATCH_NODE_ID = "extra_watch_node_id"
    }
}

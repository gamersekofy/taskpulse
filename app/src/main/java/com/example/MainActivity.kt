package com.example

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

class MainActivity : ComponentActivity() {

    private var pendingLaunchAction by mutableStateOf<String?>(null)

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
                    onConsumeLaunchAction = { pendingLaunchAction = null }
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
        if (action == ACTION_QUICK_CAPTURE || action == ACTION_NEW_WORK_ITEM) {
            pendingLaunchAction = action
        }
    }

    companion object {
        const val ACTION_QUICK_CAPTURE = "com.example.action.QUICK_CAPTURE"
        const val ACTION_NEW_WORK_ITEM = "com.example.action.NEW_WORK_ITEM"
    }
}

package com.example.system

import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.example.MainActivity
import com.example.R
import com.example.liveupdates.WorkSessionForegroundService
import com.example.liveupdates.WorkSessionNotificationHelper
import com.example.widget.WidgetSnapshotStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Quick Settings tile to start or pause the current/next TaskPulse focus session.
 */
class FocusTimerTileService : TileService() {

    private var tileScope: CoroutineScope? = null

    @Volatile
    private var lastKnownSignedIn: Boolean = false

    @Volatile
    private var lastKnownHasCandidate: Boolean = false

    @Volatile
    private var lastKnownIsRunning: Boolean = false

    override fun onStartListening() {
        super.onStartListening()
        tileScope?.cancel()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        tileScope = scope
        scope.launch {
            val state = runCatching { WidgetSnapshotStore.readState(applicationContext) }.getOrNull()
            val tile = qsTile ?: return@launch
            if (state == null || !state.isSignedIn) {
                lastKnownSignedIn = false
                lastKnownHasCandidate = false
                lastKnownIsRunning = false
                tile.state = Tile.STATE_UNAVAILABLE
                tile.label = getString(R.string.qs_tile_focus_label)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    tile.subtitle = getString(R.string.qs_tile_focus_sign_in)
                }
                tile.icon = Icon.createWithResource(this@FocusTimerTileService, R.drawable.ic_qs_focus)
                tile.updateTile()
                return@launch
            }

            val hero = state.heroItem
            val candidate = hero?.takeIf { !it.isDone } ?: state.upNextItems.firstOrNull { !it.isDone }
            lastKnownSignedIn = true
            lastKnownHasCandidate = candidate != null
            lastKnownIsRunning = hero?.isRunning == true

            tile.label = getString(R.string.qs_tile_focus_label)
            tile.icon = Icon.createWithResource(this@FocusTimerTileService, R.drawable.ic_qs_focus)
            tile.state = when {
                hero?.isRunning == true -> Tile.STATE_ACTIVE
                candidate != null -> Tile.STATE_INACTIVE
                else -> Tile.STATE_INACTIVE
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                tile.subtitle = when {
                    hero?.isRunning == true && hero.isBreak -> "${hero.title.take(18)} • Break"
                    hero?.isRunning == true -> hero.title.take(24)
                    candidate?.isPaused == true -> "${candidate.title.take(17)} • Paused"
                    candidate != null -> candidate.title.take(24)
                    else -> getString(R.string.qs_tile_focus_no_tasks)
                }
            }
            tile.updateTile()
        }
    }

    override fun onStopListening() {
        tileScope?.cancel()
        tileScope = null
        super.onStopListening()
    }

    override fun onClick() {
        super.onClick()
        val canStartFgs = WorkSessionNotificationHelper.hasNotificationPermission(applicationContext)
        if (!lastKnownSignedIn || !lastKnownHasCandidate || (!lastKnownIsRunning && !canStartFgs)) {
            openMainActivity(
                action = if (lastKnownSignedIn) MainActivity.ACTION_TOGGLE_FOCUS else MainActivity.ACTION_OPEN_FOCUS
            )
            return
        }

        // Optimistically reflect toggling in the tile and preserve the synchronous tile-click FGS exemption.
        qsTile?.let { tile ->
            tile.state = if (lastKnownIsRunning) Tile.STATE_INACTIVE else Tile.STATE_ACTIVE
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                tile.subtitle = getString(R.string.qs_tile_focus_updating)
            }
            tile.updateTile()
        }
        val started = WorkSessionForegroundService.toggleFromTile(applicationContext)
        if (!started) {
            openMainActivity(action = MainActivity.ACTION_TOGGLE_FOCUS)
        }
    }

    private fun openMainActivity(action: String) {
        val intent = Intent(this, MainActivity::class.java).apply {
            this.action = action
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val pi = PendingIntent.getActivity(
                this,
                action.hashCode(),
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            startActivityAndCollapse(pi)
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }

    companion object {
        fun requestUpdate(context: Context) {
            runCatching {
                val appContext = context.applicationContext
                requestListeningState(
                    appContext,
                    ComponentName(appContext, FocusTimerTileService::class.java)
                )
            }
        }
    }
}

package com.example.liveupdates

import android.content.Context
import android.util.Log
import com.example.shared.WearSyncContract
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.android.gms.wearable.CapabilityClient
import com.google.android.gms.wearable.Wearable
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

/**
 * Tracks whether the TaskPulse Wear app is actually installed and reachable.
 *
 * The phone and watch modules share the same `applicationId` and signing certificate, so Android
 * mirrors phone notifications onto the watch automatically. Because the watch app *also* posts its
 * own richer Wear-native Live Update for the same session, that produced two notifications.
 *
 * The phone side now suppresses bridging (`setLocalOnly(true)`) — but only when a watch app is
 * genuinely present. If the user has no watch (or the Wear app is uninstalled), bridging must stay
 * enabled so they still receive the notification via the system bridge.
 *
 * Notification building is synchronous, so the answer is cached in memory and refreshed in the
 * background. It defaults to `false` (bridging left enabled) so a cold first notification is
 * never silently dropped.
 */
object WatchPresenceCache {

    private const val TAG = "WatchPresenceCache"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var watchAppReachable: Boolean = false

    /** True only once we have positively confirmed the Wear app is installed and reachable. */
    fun isWatchAppReachable(): Boolean = watchAppReachable

    /** Kicks off a background refresh of [watchAppReachable]. Safe to call often. */
    fun refresh(context: Context) {
        val appContext = context.applicationContext
        scope.launch {
            watchAppReachable = queryWatchPresence(appContext)
        }
    }

    private suspend fun queryWatchPresence(context: Context): Boolean {
        val availability = GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(context)
        if (availability != ConnectionResult.SUCCESS) return false
        return try {
            val info = Wearable.getCapabilityClient(context)
                .getCapability(WearSyncContract.CAPABILITY_WEAR_APP, CapabilityClient.FILTER_REACHABLE)
                .await()
            info.nodes.isNotEmpty()
        } catch (e: Exception) {
            Log.d(TAG, "Watch capability probe failed: ${e.message}")
            false
        }
    }
}

package com.example.wear.data

import com.example.shared.WearSyncCodec
import com.example.shared.WearSyncContract
import com.example.wear.liveupdates.WatchPomodoroForegroundService
import com.google.android.gms.wearable.DataEvent
import com.google.android.gms.wearable.DataEventBuffer
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.WearableListenerService

class WatchWearListenerService : WearableListenerService() {

    override fun onDataChanged(dataEvents: DataEventBuffer) {
        val coordinator = WatchSyncCoordinator.getInstance(applicationContext)
        dataEvents.forEach { event ->
            if (event.type == DataEvent.TYPE_CHANGED && event.dataItem.uri.path == WearSyncContract.PATH_SNAPSHOT) {
                val map = DataMapItem.fromDataItem(event.dataItem).dataMap
                val raw = map.getString(WearSyncContract.KEY_SNAPSHOT_JSON)
                val snapshot = WearSyncCodec.decodeSnapshot(raw)
                coordinator.onPhoneSnapshotReceived(snapshot)

                val running = snapshot.workItems.firstOrNull { it.status == WatchWorkStatus.IN_PROGRESS.name }
                if (running != null) {
                    val projName = snapshot.projects.firstOrNull { it.id == running.projectId }?.name.orEmpty()
                    WatchPomodoroForegroundService.syncActiveSession(applicationContext, running, projName)
                } else {
                    WatchPomodoroForegroundService.stop(applicationContext)
                }
            }
        }
    }

    override fun onMessageReceived(messageEvent: MessageEvent) {
        val coordinator = WatchSyncCoordinator.getInstance(applicationContext)
        when (messageEvent.path) {
            WearSyncContract.PATH_AUTH_TOKEN -> {
                val raw = messageEvent.data.toString(Charsets.UTF_8)
                val payload = WearSyncCodec.decodeAuthTokenPayload(raw) ?: return
                coordinator.onPhoneAuthTokenReceived(payload.idToken)
            }
            WearSyncContract.PATH_AUTH_ERROR -> {
                val msg = messageEvent.data.toString(Charsets.UTF_8)
                coordinator.onPhoneAuthError(msg)
            }
            WearSyncContract.PATH_LIVE_TIMER -> {
                val state = WearSyncCodec.decodeLiveTimerState(messageEvent.data) ?: return
                coordinator.onLiveTimerStateReceived(state)
            }
            WearSyncContract.PATH_CLOCK_PONG -> {
                val pong = WearSyncCodec.decodeClockPong(messageEvent.data) ?: return
                coordinator.onClockPongReceived(pong)
            }
        }
    }
}

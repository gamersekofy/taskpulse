package com.example.wearsync

import com.example.shared.WearSyncCodec
import com.example.shared.WearSyncContract
import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.WearableListenerService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class PhoneWearListenerService : WearableListenerService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onMessageReceived(messageEvent: MessageEvent) {
        when (messageEvent.path) {
            WearSyncContract.PATH_REQUEST_SYNC -> {
                serviceScope.launch {
                    PhoneWearSyncManager.publishFromRepository(applicationContext)
                }
            }
            WearSyncContract.PATH_COMMAND -> {
                val payload = messageEvent.data.toString(Charsets.UTF_8)
                val cmd = WearSyncCodec.decodeCommand(payload) ?: return
                serviceScope.launch {
                    PhoneWearSyncManager.handleIncomingCommand(applicationContext, cmd)
                }
            }
            WearSyncContract.PATH_REQUEST_PHONE_AUTH -> {
                val sourceNodeId = messageEvent.sourceNodeId
                serviceScope.launch {
                    PhoneWearSyncManager.handleWatchAuthRequest(applicationContext, sourceNodeId)
                }
            }
            WearSyncContract.PATH_LIVE_TIMER -> {
                val state = WearSyncCodec.decodeLiveTimerState(messageEvent.data) ?: return
                serviceScope.launch {
                    PhoneWearSyncManager.handleIncomingLiveTimerState(applicationContext, state)
                }
            }
            WearSyncContract.PATH_CLOCK_PING -> {
                val sourceNodeId = messageEvent.sourceNodeId
                val ping = WearSyncCodec.decodeClockPing(messageEvent.data) ?: return
                serviceScope.launch {
                    PhoneWearSyncManager.handleClockPing(applicationContext, sourceNodeId, ping)
                }
            }
        }
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }
}

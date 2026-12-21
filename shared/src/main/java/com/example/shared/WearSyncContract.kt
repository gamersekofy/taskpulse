package com.example.shared

import org.json.JSONArray
import org.json.JSONObject

object WearSyncContract {
    const val CAPABILITY_PHONE_APP = "taskpulse_phone_app"
    const val CAPABILITY_WEAR_APP = "taskpulse_wear_app"

    const val PATH_SNAPSHOT = "/taskpulse/snapshot"
    const val PATH_COMMAND = "/taskpulse/command"
    const val PATH_REQUEST_SYNC = "/taskpulse/request_sync"
    const val PATH_REQUEST_PHONE_AUTH = "/taskpulse/request_phone_auth"
    const val PATH_AUTH_TOKEN = "/taskpulse/auth_token"
    const val PATH_AUTH_ERROR = "/taskpulse/auth_error"
    const val PATH_LIVE_TIMER = "/taskpulse/live_timer"
    const val PATH_CLOCK_PING = "/taskpulse/clock_ping"
    const val PATH_CLOCK_PONG = "/taskpulse/clock_pong"

    const val KEY_SNAPSHOT_JSON = "snapshot_json"
    const val KEY_PUBLISHED_AT = "published_at"
}

enum class WearCommandType {
    START_SESSION,
    PAUSE_SESSION,
    ADVANCE_PHASE,
    REWIND_PHASE,
    COMPLETE_SESSION,
    RESET_SESSION,
    REOPEN_ITEM,
    POSTPONE_ITEM,
    DUPLICATE_ITEM,
    DELETE_ITEM,
    UPDATE_PROGRESS,
    CREATE_PROJECT,
    UPDATE_PROJECT,
    DELETE_PROJECT,
    CREATE_WORK_ITEM,
    UPDATE_WORK_ITEM,
    UPDATE_TASK_SCHEDULE_AND_FOCUS,
    SET_PROJECT_ARCHIVED,
    UPDATE_OVERDUE_SETTINGS,
    REQUEST_SYNC
}

data class WearSyncSnapshot(
    val userId: String = "",
    val userName: String = "",
    val userEmail: String = "",
    val userPhotoUrl: String = "",
    val keepOverdueOnOriginalDate: Boolean = false,
    val hideOverdueInFocusSwitcher: Boolean = false,
    val hideOverdueInToday: Boolean = false,
    val settingsUpdatedAtMillis: Long = 0L,
    val publishedAtMillis: Long = 0L,
    val projects: List<SharedProject> = emptyList(),
    val workItems: List<SharedWorkItem> = emptyList()
)

data class WearCommand(
    val commandId: String,
    val type: WearCommandType,
    val issuedAtMillis: Long = System.currentTimeMillis(),
    val itemId: String = "",
    val projectId: String = "",
    val expectedPhase: String = "",
    val expectedPeriodIndex: Long = 0L,
    val progressPercent: Long = 0L,
    val name: String = "",
    val description: String = "",
    val colorKey: String = "CORAL",
    val iconKey: String = "ROCKET",
    val title: String = "",
    val notes: String = "",
    val priority: String = "MEDIUM",
    val scheduledStartMillis: Long = 0L,
    val scheduleHasTime: Boolean = true,
    val deadlineMillis: Long = 0L,
    val deadlineHasTime: Boolean = false,
    val pomodoroWorkMinutes: Long = 25L,
    val pomodoroBreakMinutes: Long = 5L,
    val pomodoroWorkPeriods: Long = 1L,
    val pomodoroBreakCount: Long = 0L,
    val recurrenceType: String = SharedRecurrenceEngine.RECURRENCE_NONE,
    val recurrenceDaysMask: Long = 0L,
    val recurrenceIntervalDays: Long = 1L,
    val recurrenceMaxCount: Long = 0L,
    val recurrenceEndAfterDays: Long = 0L,
    val recurrenceEndAnchorMillis: Long = 0L,
    val archived: Boolean = false,
    val autoDeleteOnComplete: Boolean = false,
    val protectedProject: Boolean = false,
    val publicName: String = "",
    val cardFinishOverride: String = "",
    val keepOverdueOnOriginalDate: Boolean = false,
    val hideOverdueInFocusSwitcher: Boolean = false,
    val hideOverdueInToday: Boolean = false,
    val settingsUpdatedAtMillis: Long = 0L
)

object WearSyncCodec {

    fun encodeSnapshot(snapshot: WearSyncSnapshot): String {
        val root = JSONObject().apply {
            put("userId", snapshot.userId)
            put("userName", snapshot.userName)
            put("userEmail", snapshot.userEmail)
            put("userPhotoUrl", snapshot.userPhotoUrl)
            put("keepOverdueOnOriginalDate", snapshot.keepOverdueOnOriginalDate)
            put("hideOverdueInFocusSwitcher", snapshot.hideOverdueInFocusSwitcher)
            put("hideOverdueInToday", snapshot.hideOverdueInToday)
            put("settingsUpdatedAtMillis", snapshot.settingsUpdatedAtMillis)
            put("publishedAtMillis", snapshot.publishedAtMillis)
            put("projects", JSONArray().apply {
                snapshot.projects.forEach { p ->
                    put(
                        JSONObject().apply {
                            put("id", p.id)
                            put("userId", p.userId)
                            put("name", p.name)
                            put("description", p.description)
                            put("colorKey", p.colorKey)
                            put("iconKey", p.iconKey)
                            put("deadlineMillis", p.deadlineMillis)
                            put("archived", p.archived)
                            put("autoDeleteOnComplete", p.autoDeleteOnComplete)
                            put("protectedProject", p.protectedProject)
                            put("createdAtMillis", p.createdAtMillis)
                            put("updatedAtMillis", p.updatedAtMillis)
                        }
                    )
                }
            })
            put("workItems", JSONArray().apply {
                snapshot.workItems.forEach { w ->
                    put(
                        JSONObject().apply {
                            put("id", w.id)
                            put("userId", w.userId)
                            put("projectId", w.projectId)
                            put("title", w.title)
                            put("notes", w.notes)
                            put("priority", w.priority)
                            put("status", w.status)
                            put("scheduledStartMillis", w.scheduledStartMillis)
                            put("scheduleHasTime", w.scheduleHasTime)
                            put("projectedDurationMinutes", w.projectedDurationMinutes)
                            put("deadlineMillis", w.deadlineMillis)
                            put("deadlineHasTime", w.deadlineHasTime)
                            put("progressPercent", w.progressPercent)
                            put("elapsedSeconds", w.elapsedSeconds)
                            put("sessionStartedAtMillis", w.sessionStartedAtMillis)
                            put("pomodoroWorkMinutes", w.pomodoroWorkMinutes)
                            put("pomodoroBreakMinutes", w.pomodoroBreakMinutes)
                            put("pomodoroWorkPeriods", w.pomodoroWorkPeriods)
                            put("pomodoroBreakCount", w.pomodoroBreakCount)
                            put("pomodoroPhase", w.pomodoroPhase)
                            put("currentPeriodIndex", w.currentPeriodIndex)
                            put("phaseElapsedSeconds", w.phaseElapsedSeconds)
                            put("recurrenceType", w.recurrenceType)
                            put("recurrenceDaysMask", w.recurrenceDaysMask)
                            put("recurrenceIntervalDays", w.recurrenceIntervalDays)
                            put("recurrenceMaxCount", w.recurrenceMaxCount)
                            put("recurrenceCompletedCount", w.recurrenceCompletedCount)
                            put("recurrenceEndAfterDays", w.recurrenceEndAfterDays)
                            put("recurrenceEndAnchorMillis", w.recurrenceEndAnchorMillis)
                            put("recurrenceSeriesFinished", w.recurrenceSeriesFinished)
                            put("enableDndDuringFocus", w.enableDndDuringFocus)
                            put("publicName", w.publicName)
                            put("cardFinishOverride", w.cardFinishOverride)
                            put("createdAtMillis", w.createdAtMillis)
                            put("updatedAtMillis", w.updatedAtMillis)
                        }
                    )
                }
            })
        }
        return root.toString()
    }

    fun decodeSnapshot(rawJson: String?): WearSyncSnapshot {
        if (rawJson.isNullOrBlank()) return WearSyncSnapshot()
        return try {
            val root = JSONObject(rawJson)
            val projectsArr = root.optJSONArray("projects") ?: JSONArray()
            val projects = buildList {
                for (i in 0 until projectsArr.length()) {
                    val obj = projectsArr.optJSONObject(i) ?: continue
                    add(
                        SharedProject(
                            id = obj.optString("id"),
                            userId = obj.optString("userId"),
                            name = obj.optString("name"),
                            description = obj.optString("description"),
                            colorKey = obj.optString("colorKey", "CORAL"),
                            iconKey = obj.optString("iconKey", "ROCKET"),
                            deadlineMillis = obj.optLong("deadlineMillis", 0L),
                            archived = obj.optBoolean("archived", false),
                            autoDeleteOnComplete = obj.optBoolean("autoDeleteOnComplete", false),
                            protectedProject = obj.optBoolean("protectedProject", false),
                            createdAtMillis = obj.optLong("createdAtMillis", 0L),
                            updatedAtMillis = obj.optLong("updatedAtMillis", 0L)
                        )
                    )
                }
            }
            val itemsArr = root.optJSONArray("workItems") ?: JSONArray()
            val workItems = buildList {
                for (i in 0 until itemsArr.length()) {
                    val obj = itemsArr.optJSONObject(i) ?: continue
                    add(
                        SharedWorkItem(
                            id = obj.optString("id"),
                            userId = obj.optString("userId"),
                            projectId = obj.optString("projectId"),
                            title = obj.optString("title"),
                            notes = obj.optString("notes"),
                            priority = obj.optString("priority", "MEDIUM"),
                            status = obj.optString("status", "TODO"),
                            scheduledStartMillis = obj.optLong("scheduledStartMillis", 0L),
                            scheduleHasTime = obj.optBoolean("scheduleHasTime", true),
                            projectedDurationMinutes = obj.optLong("projectedDurationMinutes", 50L),
                            deadlineMillis = obj.optLong("deadlineMillis", 0L),
                            deadlineHasTime = obj.optBoolean("deadlineHasTime", false),
                            progressPercent = obj.optLong("progressPercent", 0L),
                            elapsedSeconds = obj.optLong("elapsedSeconds", 0L),
                            sessionStartedAtMillis = obj.optLong("sessionStartedAtMillis", 0L),
                            // Defaults mirror SharedWorkItem's own so legacy payloads decode
                            // identically on phone and watch.
                            pomodoroWorkMinutes = obj.optLong("pomodoroWorkMinutes", 0L),
                            pomodoroBreakMinutes = obj.optLong("pomodoroBreakMinutes", 5L),
                            pomodoroWorkPeriods = obj.optLong("pomodoroWorkPeriods", 0L),
                            pomodoroBreakCount = obj.optLong("pomodoroBreakCount", -1L),
                            pomodoroPhase = obj.optString("pomodoroPhase", "WORK"),
                            currentPeriodIndex = obj.optLong("currentPeriodIndex", 1L),
                            phaseElapsedSeconds = obj.optLong("phaseElapsedSeconds", 0L),
                            recurrenceType = obj.optString("recurrenceType", SharedRecurrenceEngine.RECURRENCE_NONE),
                            recurrenceDaysMask = obj.optLong("recurrenceDaysMask", 0L),
                            recurrenceIntervalDays = obj.optLong("recurrenceIntervalDays", 1L),
                            recurrenceMaxCount = obj.optLong("recurrenceMaxCount", 0L),
                            recurrenceCompletedCount = obj.optLong("recurrenceCompletedCount", 0L),
                            recurrenceEndAfterDays = obj.optLong("recurrenceEndAfterDays", 0L),
                            recurrenceEndAnchorMillis = obj.optLong("recurrenceEndAnchorMillis", 0L),
                            recurrenceSeriesFinished = obj.optBoolean("recurrenceSeriesFinished", false),
                            enableDndDuringFocus = obj.optBoolean("enableDndDuringFocus", false),
                            publicName = obj.optString("publicName", ""),
                            cardFinishOverride = obj.optString("cardFinishOverride", ""),
                            createdAtMillis = obj.optLong("createdAtMillis", 0L),
                            updatedAtMillis = obj.optLong("updatedAtMillis", 0L)
                        )
                    )
                }
            }
            WearSyncSnapshot(
                userId = root.optString("userId"),
                userName = root.optString("userName"),
                userEmail = root.optString("userEmail"),
                userPhotoUrl = root.optString("userPhotoUrl"),
                keepOverdueOnOriginalDate = root.optBoolean("keepOverdueOnOriginalDate", false),
                hideOverdueInFocusSwitcher = root.optBoolean("hideOverdueInFocusSwitcher", false),
                hideOverdueInToday = root.optBoolean("hideOverdueInToday", false),
                settingsUpdatedAtMillis = root.optLong("settingsUpdatedAtMillis", 0L),
                publishedAtMillis = root.optLong("publishedAtMillis", 0L),
                projects = projects,
                workItems = workItems
            )
        } catch (_: Exception) {
            WearSyncSnapshot()
        }
    }

    fun encodeCommand(cmd: WearCommand): String {
        return JSONObject().apply {
            put("commandId", cmd.commandId)
            put("type", cmd.type.name)
            put("issuedAtMillis", cmd.issuedAtMillis)
            put("itemId", cmd.itemId)
            put("projectId", cmd.projectId)
            put("expectedPhase", cmd.expectedPhase)
            put("expectedPeriodIndex", cmd.expectedPeriodIndex)
            put("progressPercent", cmd.progressPercent)
            put("name", cmd.name)
            put("description", cmd.description)
            put("colorKey", cmd.colorKey)
            put("iconKey", cmd.iconKey)
            put("title", cmd.title)
            put("notes", cmd.notes)
            put("priority", cmd.priority)
            put("scheduledStartMillis", cmd.scheduledStartMillis)
            put("scheduleHasTime", cmd.scheduleHasTime)
            put("deadlineMillis", cmd.deadlineMillis)
            put("deadlineHasTime", cmd.deadlineHasTime)
            put("pomodoroWorkMinutes", cmd.pomodoroWorkMinutes)
            put("pomodoroBreakMinutes", cmd.pomodoroBreakMinutes)
            put("pomodoroWorkPeriods", cmd.pomodoroWorkPeriods)
            put("pomodoroBreakCount", cmd.pomodoroBreakCount)
            put("recurrenceType", cmd.recurrenceType)
            put("recurrenceDaysMask", cmd.recurrenceDaysMask)
            put("recurrenceIntervalDays", cmd.recurrenceIntervalDays)
            put("recurrenceMaxCount", cmd.recurrenceMaxCount)
            put("recurrenceEndAfterDays", cmd.recurrenceEndAfterDays)
            put("recurrenceEndAnchorMillis", cmd.recurrenceEndAnchorMillis)
            put("archived", cmd.archived)
            put("autoDeleteOnComplete", cmd.autoDeleteOnComplete)
            put("protectedProject", cmd.protectedProject)
            put("publicName", cmd.publicName)
            put("cardFinishOverride", cmd.cardFinishOverride)
            put("keepOverdueOnOriginalDate", cmd.keepOverdueOnOriginalDate)
            put("hideOverdueInFocusSwitcher", cmd.hideOverdueInFocusSwitcher)
            put("hideOverdueInToday", cmd.hideOverdueInToday)
            put("settingsUpdatedAtMillis", cmd.settingsUpdatedAtMillis)
        }.toString()
    }

    fun decodeCommand(rawJson: String?): WearCommand? {
        if (rawJson.isNullOrBlank()) return null
        return try {
            val obj = JSONObject(rawJson)
            val typeName = obj.optString("type")
            val type = WearCommandType.entries.firstOrNull { it.name == typeName } ?: return null
            WearCommand(
                commandId = obj.optString("commandId"),
                type = type,
                issuedAtMillis = obj.optLong("issuedAtMillis", System.currentTimeMillis()),
                itemId = obj.optString("itemId"),
                projectId = obj.optString("projectId"),
                expectedPhase = obj.optString("expectedPhase"),
                expectedPeriodIndex = obj.optLong("expectedPeriodIndex", 0L),
                progressPercent = obj.optLong("progressPercent", 0L),
                name = obj.optString("name"),
                description = obj.optString("description"),
                colorKey = obj.optString("colorKey", "CORAL"),
                iconKey = obj.optString("iconKey", "ROCKET"),
                title = obj.optString("title"),
                notes = obj.optString("notes"),
                priority = obj.optString("priority", "MEDIUM"),
                scheduledStartMillis = obj.optLong("scheduledStartMillis", 0L),
                scheduleHasTime = obj.optBoolean("scheduleHasTime", true),
                deadlineMillis = obj.optLong("deadlineMillis", 0L),
                deadlineHasTime = obj.optBoolean("deadlineHasTime", false),
                // Defaults mirror WearCommand's own so a partial command decodes to the same
                // values a locally-constructed WearCommand would have.
                pomodoroWorkMinutes = obj.optLong("pomodoroWorkMinutes", 25L),
                pomodoroBreakMinutes = obj.optLong("pomodoroBreakMinutes", 5L),
                pomodoroWorkPeriods = obj.optLong("pomodoroWorkPeriods", 1L),
                pomodoroBreakCount = obj.optLong("pomodoroBreakCount", 0L),
                recurrenceType = obj.optString("recurrenceType", SharedRecurrenceEngine.RECURRENCE_NONE),
                recurrenceDaysMask = obj.optLong("recurrenceDaysMask", 0L),
                recurrenceIntervalDays = obj.optLong("recurrenceIntervalDays", 1L),
                recurrenceMaxCount = obj.optLong("recurrenceMaxCount", 0L),
                recurrenceEndAfterDays = obj.optLong("recurrenceEndAfterDays", 0L),
                recurrenceEndAnchorMillis = obj.optLong("recurrenceEndAnchorMillis", 0L),
                archived = obj.optBoolean("archived", false),
                autoDeleteOnComplete = obj.optBoolean("autoDeleteOnComplete", false),
                protectedProject = obj.optBoolean("protectedProject", false),
                publicName = obj.optString("publicName", ""),
                cardFinishOverride = obj.optString("cardFinishOverride", ""),
                keepOverdueOnOriginalDate = obj.optBoolean("keepOverdueOnOriginalDate", false),
                hideOverdueInFocusSwitcher = obj.optBoolean("hideOverdueInFocusSwitcher", false),
                hideOverdueInToday = obj.optBoolean("hideOverdueInToday", false),
                settingsUpdatedAtMillis = obj.optLong("settingsUpdatedAtMillis", 0L)
            )
        } catch (_: Exception) {
            null
        }
    }

    fun encodeAuthTokenPayload(idToken: String, email: String = ""): String =
        JSONObject().apply {
            put("idToken", idToken)
            put("email", email)
        }.toString()

    fun decodeAuthTokenPayload(rawJson: String?): WearAuthTokenPayload? {
        if (rawJson.isNullOrBlank()) return null
        return try {
            val obj = JSONObject(rawJson)
            val token = obj.optString("idToken")
            if (token.isBlank()) null else WearAuthTokenPayload(idToken = token, email = obj.optString("email"))
        } catch (_: Exception) {
            null
        }
    }
    fun encodeLiveTimerState(state: WearLiveTimerState): ByteArray =
        JSONObject().apply {
            put("itemId", state.itemId)
            put("status", state.status)
            put("pomodoroPhase", state.pomodoroPhase)
            put("currentPeriodIndex", state.currentPeriodIndex)
            put("elapsedSeconds", state.elapsedSeconds)
            put("phaseElapsedSeconds", state.phaseElapsedSeconds)
            put("sessionStartedAtMillis", state.sessionStartedAtMillis)
            put("eventUpdatedAtMillis", state.eventUpdatedAtMillis)
            put("senderWallTimeMillis", state.senderWallTimeMillis)
            put("title", state.title)
            put("projectName", state.projectName)
            put("enableDndDuringFocus", state.enableDndDuringFocus)
            put("pomodoroWorkMinutes", state.pomodoroWorkMinutes)
            put("pomodoroBreakMinutes", state.pomodoroBreakMinutes)
            put("pomodoroWorkPeriods", state.pomodoroWorkPeriods)
            put("pomodoroBreakCount", state.pomodoroBreakCount)
        }.toString().toByteArray(Charsets.UTF_8)

    fun decodeLiveTimerState(bytes: ByteArray?): WearLiveTimerState? {
        if (bytes == null || bytes.isEmpty()) return null
        return try {
            val obj = JSONObject(String(bytes, Charsets.UTF_8))
            val status = obj.optString("status")
            if (status.isBlank()) return null
            WearLiveTimerState(
                itemId = obj.optString("itemId"),
                status = status,
                pomodoroPhase = obj.optString("pomodoroPhase", "WORK"),
                currentPeriodIndex = obj.optLong("currentPeriodIndex", 1L),
                elapsedSeconds = obj.optLong("elapsedSeconds", 0L),
                phaseElapsedSeconds = obj.optLong("phaseElapsedSeconds", 0L),
                sessionStartedAtMillis = obj.optLong("sessionStartedAtMillis", 0L),
                eventUpdatedAtMillis = obj.optLong("eventUpdatedAtMillis", 0L),
                senderWallTimeMillis = obj.optLong("senderWallTimeMillis", 0L),
                title = obj.optString("title"),
                projectName = obj.optString("projectName"),
                enableDndDuringFocus = obj.optBoolean("enableDndDuringFocus", false),
                pomodoroWorkMinutes = obj.optLong("pomodoroWorkMinutes", 25L),
                pomodoroBreakMinutes = obj.optLong("pomodoroBreakMinutes", 5L),
                pomodoroWorkPeriods = obj.optLong("pomodoroWorkPeriods", 1L),
                pomodoroBreakCount = obj.optLong("pomodoroBreakCount", 0L)
            )
        } catch (_: Exception) {
            null
        }
    }

    fun encodeClockPing(ping: WearClockPing): ByteArray =
        JSONObject().apply {
            put("clientSendMillis", ping.clientSendMillis)
        }.toString().toByteArray(Charsets.UTF_8)

    fun decodeClockPing(bytes: ByteArray?): WearClockPing? {
        if (bytes == null || bytes.isEmpty()) return null
        return try {
            val obj = JSONObject(String(bytes, Charsets.UTF_8))
            val send = obj.optLong("clientSendMillis", 0L)
            if (send <= 0L) null else WearClockPing(send)
        } catch (_: Exception) {
            null
        }
    }

    fun encodeClockPong(pong: WearClockPong): ByteArray =
        JSONObject().apply {
            put("clientSendMillis", pong.clientSendMillis)
            put("serverReceiveMillis", pong.serverReceiveMillis)
            put("serverSendMillis", pong.serverSendMillis)
        }.toString().toByteArray(Charsets.UTF_8)

    fun decodeClockPong(bytes: ByteArray?): WearClockPong? {
        if (bytes == null || bytes.isEmpty()) return null
        return try {
            val obj = JSONObject(String(bytes, Charsets.UTF_8))
            val send = obj.optLong("clientSendMillis", 0L)
            val rx = obj.optLong("serverReceiveMillis", 0L)
            val tx = obj.optLong("serverSendMillis", 0L)
            if (send <= 0L || rx <= 0L || tx <= 0L) null else WearClockPong(send, rx, tx)
        } catch (_: Exception) {
            null
        }
    }
}

data class WearAuthTokenPayload(
    val idToken: String,
    val email: String = ""
)

data class WearLiveTimerState(
    val itemId: String,
    val status: String,
    val pomodoroPhase: String = "WORK",
    val currentPeriodIndex: Long = 1L,
    val elapsedSeconds: Long = 0L,
    val phaseElapsedSeconds: Long = 0L,
    val sessionStartedAtMillis: Long = 0L,
    val eventUpdatedAtMillis: Long = 0L,
    val senderWallTimeMillis: Long = 0L,
    val title: String = "",
    val projectName: String = "",
    val enableDndDuringFocus: Boolean = false,
    val pomodoroWorkMinutes: Long = 25L,
    val pomodoroBreakMinutes: Long = 5L,
    val pomodoroWorkPeriods: Long = 1L,
    val pomodoroBreakCount: Long = 0L
) {
    /**
     * Converts the sender's `sessionStartedAtMillis` into the receiver's wall-clock basis
     * using the estimated `(remoteClock - localClock)` offset in milliseconds.
     */
    fun adjustedSessionStartMillis(
        remoteMinusLocalOffsetMillis: Long,
        localReceiveWallMillis: Long
    ): Long {
        if (status != "IN_PROGRESS" || sessionStartedAtMillis <= 0L) return 0L
        val shifted = sessionStartedAtMillis - remoteMinusLocalOffsetMillis
        val delta = localReceiveWallMillis - shifted
        // Guard against impossible jumps (> 24h) due to uncalibrated clocks.
        return if (delta in -60_000L..86_400_000L) shifted.coerceAtLeast(1L) else localReceiveWallMillis
    }

    fun applyToWorkItem(
        item: SharedWorkItem,
        remoteMinusLocalOffsetMillis: Long,
        localReceiveWallMillis: Long
    ): SharedWorkItem = item.copy(
        status = status,
        pomodoroPhase = pomodoroPhase,
        currentPeriodIndex = currentPeriodIndex,
        elapsedSeconds = elapsedSeconds,
        phaseElapsedSeconds = phaseElapsedSeconds,
        sessionStartedAtMillis = adjustedSessionStartMillis(remoteMinusLocalOffsetMillis, localReceiveWallMillis),
        updatedAtMillis = maxOf(item.updatedAtMillis, eventUpdatedAtMillis)
    )
}

data class WearClockPing(
    val clientSendMillis: Long
)

data class WearClockPong(
    val clientSendMillis: Long,
    val serverReceiveMillis: Long,
    val serverSendMillis: Long
)

object WearTimerSyncMath {
    /**
     * Computes `(remoteClock - localClock)` in milliseconds using standard 4-timestamp NTP math.
     * Positive means the remote clock runs ahead of the local clock.
     */
    fun estimateRemoteMinusLocalOffsetMillis(
        clientSendMillis: Long,
        serverReceiveMillis: Long,
        serverSendMillis: Long,
        clientReceiveMillis: Long
    ): Long {
        val leg1 = serverReceiveMillis - clientSendMillis
        val leg2 = serverSendMillis - clientReceiveMillis
        return (leg1 + leg2) / 2L
    }

    /**
     * Returns true if [incomingUpdatedAtMillis] should supersede [localUpdatedAtMillis].
     * Strictly ignores older packets so delayed Data Layer / Firestore echoes cannot undo
     * a newer start, pause, complete, or reset action.
     */
    fun isIncomingTimerEventNewer(
        incomingUpdatedAtMillis: Long,
        localUpdatedAtMillis: Long
    ): Boolean {
        if (incomingUpdatedAtMillis <= 0L) return false
        return incomingUpdatedAtMillis >= localUpdatedAtMillis
    }
}


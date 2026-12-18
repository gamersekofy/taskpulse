package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class NfcTagActionType(val label: String, val requiresTarget: Boolean) {
    FOCUS_AND_START("Focus & start", true),
    FOCUS_SELECT("Select task", true),
    OPEN_PROJECT("Open project", true),
    TOGGLE_FOCUS("Toggle focus", false),
    QUICK_ADD("Quick add", false);

    companion object {
        fun safeValueOf(raw: String?): NfcTagActionType =
            entries.firstOrNull { it.name == raw } ?: FOCUS_AND_START
    }
}

@Keep
@IgnoreExtraProperties
data class NfcTagRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val label: String = "",
    val actionType: String = NfcTagActionType.FOCUS_AND_START.name,
    val targetId: String = "",
    val targetTitleSnapshot: String = "",
    val lastTappedAtMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val actionEnum: NfcTagActionType get() = NfcTagActionType.safeValueOf(actionType)
}

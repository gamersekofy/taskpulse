package com.example.liveupdates

import android.app.AutomaticZenRule
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.service.notification.Condition
import android.util.Log
import com.example.MainActivity
import com.example.R

/**
 * Pure policy decision controlling whether TaskPulse Focus Do Not Disturb should be active.
 * DND is strictly opt-in per task and active ONLY during running WORK phases (never BREAK,
 * paused, completed, or idle).
 */
fun shouldActivateFocusDnd(
    isRunning: Boolean,
    isWorkPhase: Boolean,
    enableDndForTask: Boolean,
    hasPolicyAccess: Boolean
): Boolean = isRunning && isWorkPhase && enableDndForTask && hasPolicyAccess

/**
 * Manages TaskPulse's AutomaticZenRule / Android 15+ Mode for opt-in focus Do Not Disturb.
 * Keeps the user's created Mode intact across sessions so any custom ZenPolicy or device
 * effects configured in Android Settings are preserved.
 */
object FocusDndController {
    private const val TAG = "FocusDndController"
    private const val PREFS_NAME = "taskpulse_dnd"
    private const val KEY_RULE_ID = "focus_zen_rule_id"
    private const val KEY_LEGACY_FILTER_ACTIVE = "legacy_filter_active"
    private const val RULE_NAME = "TaskPulse Focus"
    private val CONDITION_URI: Uri = Uri.parse("condition://taskpulse/focus")

    fun hasNotificationPolicyAccess(context: Context): Boolean = runCatching {
        context.applicationContext
            .getSystemService(NotificationManager::class.java)
            ?.isNotificationPolicyAccessGranted == true
    }.getOrDefault(false)

    fun createPolicyAccessSettingsIntent(): Intent =
        Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    @Synchronized
    fun syncForSession(
        context: Context,
        isRunning: Boolean,
        isWorkPhase: Boolean,
        enableDndForTask: Boolean
    ) {
        val appContext = context.applicationContext
        val manager = appContext.getSystemService(NotificationManager::class.java) ?: return
        val hasAccess = runCatching { manager.isNotificationPolicyAccessGranted }.getOrDefault(false)
        if (!hasAccess) return

        val shouldActivate = shouldActivateFocusDnd(
            isRunning = isRunning,
            isWorkPhase = isWorkPhase,
            enableDndForTask = enableDndForTask,
            hasPolicyAccess = true
        )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            syncAutomaticZenRule(appContext, manager, shouldActivate)
        } else {
            syncLegacyInterruptionFilter(appContext, manager, shouldActivate)
        }
    }

    fun clear(context: Context) {
        syncForSession(
            context = context,
            isRunning = false,
            isWorkPhase = false,
            enableDndForTask = false
        )
    }

    @androidx.annotation.RequiresApi(Build.VERSION_CODES.Q)
    private fun syncAutomaticZenRule(
        appContext: Context,
        manager: NotificationManager,
        shouldActivate: Boolean
    ) {
        runCatching {
            val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            var ruleId = resolveExistingRuleId(manager, prefs.getString(KEY_RULE_ID, null))

            if (shouldActivate) {
                if (ruleId == null) {
                    val rule = buildZenRule(appContext)
                    ruleId = manager.addAutomaticZenRule(rule)
                    if (!ruleId.isNullOrBlank()) {
                        prefs.edit().putString(KEY_RULE_ID, ruleId).apply()
                    }
                } else {
                    prefs.edit().putString(KEY_RULE_ID, ruleId).apply()
                    val existing = manager.getAutomaticZenRule(ruleId)
                    if (existing != null && !existing.isEnabled) {
                        existing.isEnabled = true
                        runCatching { manager.updateAutomaticZenRule(ruleId, existing) }
                    }
                }
                if (!ruleId.isNullOrBlank()) {
                    val condition = Condition(
                        CONDITION_URI,
                        appContext.getString(R.string.dnd_focus_condition_active),
                        Condition.STATE_TRUE
                    )
                    manager.setAutomaticZenRuleState(ruleId, condition)
                }
            } else if (!ruleId.isNullOrBlank()) {
                val condition = Condition(
                    CONDITION_URI,
                    appContext.getString(R.string.dnd_focus_condition_inactive),
                    Condition.STATE_FALSE
                )
                manager.setAutomaticZenRuleState(ruleId, condition)
            }
        }.onFailure { error ->
            Log.w(TAG, "Unable to sync Focus DND rule: ${error.message}")
        }
    }

    private fun resolveExistingRuleId(
        manager: NotificationManager,
        storedRuleId: String?
    ): String? {
        if (!storedRuleId.isNullOrBlank()) {
            val existing = runCatching { manager.getAutomaticZenRule(storedRuleId) }.getOrNull()
            if (existing != null) return storedRuleId
        }
        val allRules = runCatching { manager.automaticZenRules }.getOrNull().orEmpty()
        return allRules.entries.firstOrNull { (_, rule) ->
            rule.conditionId == CONDITION_URI
        }?.key
    }

    @androidx.annotation.RequiresApi(Build.VERSION_CODES.Q)
    private fun buildZenRule(appContext: Context): AutomaticZenRule {
        val configActivity = ComponentName(appContext, MainActivity::class.java)
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
            AutomaticZenRule.Builder(RULE_NAME, CONDITION_URI)
                .setType(AutomaticZenRule.TYPE_OTHER)
                .setIconResId(R.drawable.ic_qs_focus)
                .setTriggerDescription(appContext.getString(R.string.dnd_focus_trigger_description))
                .setManualInvocationAllowed(false)
                .setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY)
                .setEnabled(true)
                .setConfigurationActivity(configActivity)
                .build()
        } else {
            AutomaticZenRule(
                RULE_NAME,
                null,
                configActivity,
                CONDITION_URI,
                null,
                NotificationManager.INTERRUPTION_FILTER_PRIORITY,
                true
            )
        }
    }

    private fun syncLegacyInterruptionFilter(
        appContext: Context,
        manager: NotificationManager,
        shouldActivate: Boolean
    ) {
        runCatching {
            val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val wasActive = prefs.getBoolean(KEY_LEGACY_FILTER_ACTIVE, false)
            if (shouldActivate && !wasActive) {
                manager.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY)
                prefs.edit().putBoolean(KEY_LEGACY_FILTER_ACTIVE, true).apply()
            } else if (!shouldActivate && wasActive) {
                manager.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALL)
                prefs.edit().putBoolean(KEY_LEGACY_FILTER_ACTIVE, false).apply()
            }
        }.onFailure { error ->
            Log.w(TAG, "Unable to sync legacy DND filter: ${error.message}")
        }
    }
}

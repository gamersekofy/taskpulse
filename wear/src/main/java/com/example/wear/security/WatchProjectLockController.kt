package com.example.wear.security

import android.app.KeyguardManager
import android.content.Context
import android.os.Build
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Wear OS native [BiometricPrompt] unlock controller for protected projects.
 * Falls back gracefully with a clear message if no watch screen lock is configured.
 */
class WatchProjectLockController {
    private val _unlockedProjectIds = MutableStateFlow<Set<String>>(emptySet())
    val unlockedProjectIds: StateFlow<Set<String>> = _unlockedProjectIds.asStateFlow()

    fun isUnlocked(projectId: String): Boolean = projectId in _unlockedProjectIds.value

    fun lockProject(projectId: String) {
        _unlockedProjectIds.update { it - projectId }
    }

    fun lockAll() {
        _unlockedProjectIds.value = emptySet()
    }

    fun authenticateAndUnlock(
        activity: FragmentActivity,
        projectId: String,
        title: String = "Unlock project",
        onUnlocked: () -> Unit,
        onError: (String) -> Unit
    ) {
        if (!canAuthenticate(activity)) {
            onError("Set a watch screen lock to unlock")
            return
        }

        val executor = ContextCompat.getMainExecutor(activity)
        val callback = object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                _unlockedProjectIds.update { it + projectId }
                onUnlocked()
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                if (
                    errorCode != BiometricPrompt.ERROR_USER_CANCELED &&
                    errorCode != BiometricPrompt.ERROR_NEGATIVE_BUTTON &&
                    errorCode != BiometricPrompt.ERROR_CANCELED
                ) {
                    onError(errString.toString().ifBlank { "Unable to unlock" })
                }
            }
        }

        val prompt = BiometricPrompt(activity, executor, callback)
        val promptInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            BiometricPrompt.PromptInfo.Builder()
                .setTitle(title)
                .setAllowedAuthenticators(BIOMETRIC_STRONG or DEVICE_CREDENTIAL)
                .build()
        } else {
            @Suppress("DEPRECATION")
            BiometricPrompt.PromptInfo.Builder()
                .setTitle(title)
                .setDeviceCredentialAllowed(true)
                .build()
        }

        runCatching { prompt.authenticate(promptInfo) }
            .onFailure { onError("Set a watch screen lock to unlock") }
    }

    companion object {
        fun canAuthenticate(context: Context): Boolean {
            val km = context.getSystemService(KeyguardManager::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val bm = BiometricManager.from(context)
                val status = bm.canAuthenticate(BIOMETRIC_STRONG or DEVICE_CREDENTIAL)
                return status == BiometricManager.BIOMETRIC_SUCCESS || km?.isDeviceSecure == true
            }
            return km?.isDeviceSecure == true
        }
    }
}

package com.example.wear.auth

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.Credential
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.GetCredentialUnsupportedException
import androidx.credentials.exceptions.NoCredentialException
import androidx.wear.remote.interactions.RemoteActivityHelper
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

import android.content.ContextWrapper

object WatchAuthHelper {

    private tailrec fun Context.findActivity(): Activity? = when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }

    private fun extractGoogleIdToken(cred: Credential): String? {
        if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
            return GoogleIdTokenCredential.createFrom(cred.data).idToken
        }
        return null
    }

    suspend fun signInWithIdToken(idToken: String): Result<Unit> = runCatching {
        Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(idToken, null)).await()
        Unit
    }

    fun signInWithGoogle(
        context: Context,
        credentialManager: CredentialManager,
        scope: CoroutineScope,
        onSuccess: () -> Unit,
        onError: (String) -> Unit,
        onCancelled: () -> Unit
    ) {
        val clientIdRes = context.resources.getIdentifier(
            "default_web_client_id",
            "string",
            context.packageName
        )
        val clientId = if (clientIdRes != 0) {
            try {
                context.getString(clientIdRes)
            } catch (_: Exception) {
                ""
            }
        } else {
            ""
        }
        if (clientId.isBlank()) {
            onError("Sign-In config missing. Try Phone Sync.")
            return
        }
        val activity = context.findActivity()
        if (activity == null) {
            onError("Unable to launch Google Sign-In.")
            return
        }
        val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
        val primaryRequest = GetCredentialRequest.Builder()
            .addCredentialOption(signInOption)
            .build()

        val fallbackOption = GetGoogleIdOption.Builder()
            .setServerClientId(clientId)
            .setFilterByAuthorizedAccounts(false)
            .setAutoSelectEnabled(false)
            .build()
        val fallbackRequest = GetCredentialRequest.Builder()
            .addCredentialOption(fallbackOption)
            .build()

        scope.launch {
            try {
                val cred = try {
                    credentialManager.getCredential(activity, primaryRequest).credential
                } catch (primaryErr: NoCredentialException) {
                    Log.w("WatchAuth", "Primary GetSignInWithGoogleOption had no credentials, trying GetGoogleIdOption", primaryErr)
                    credentialManager.getCredential(activity, fallbackRequest).credential
                } catch (primaryUnsupported: GetCredentialUnsupportedException) {
                    Log.w("WatchAuth", "Primary GetSignInWithGoogleOption unsupported, trying GetGoogleIdOption", primaryUnsupported)
                    credentialManager.getCredential(activity, fallbackRequest).credential
                }

                val token = extractGoogleIdToken(cred)
                if (!token.isNullOrBlank()) {
                    Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                    onSuccess()
                } else {
                    onError("Unexpected credential type.")
                }
            } catch (e: GetCredentialCancellationException) {
                val msg = e.message.orEmpty()
                Log.w("WatchAuth", "Cancelled: $msg", e)
                if (msg.isNotBlank() &&
                    !msg.contains("cancel", ignoreCase = true) &&
                    !msg.contains("dismiss", ignoreCase = true)
                ) {
                    onError("Google Sign-In failed: $msg")
                } else {
                    onCancelled()
                }
            } catch (e: NoCredentialException) {
                Log.w("WatchAuth", "No watch credentials available", e)
                onError("No watch Google credential. Try Sign In via Phone.")
            } catch (e: GetCredentialUnsupportedException) {
                Log.w("WatchAuth", "Credential Manager unsupported on watch", e)
                onError("Watch sign-in unsupported. Use Sign In via Phone.")
            } catch (e: GetCredentialException) {
                Log.e("WatchAuth", "Credential sign-in error", e)
                val msg = e.localizedMessage.orEmpty()
                if (msg.contains("no credential", ignoreCase = true)) {
                    onError("No watch Google credential. Try Sign In via Phone.")
                } else {
                    onError(msg.ifBlank { "Watch Google Sign-In failed." })
                }
            } catch (e: Exception) {
                Log.e("WatchAuth", "Sign-in failed", e)
                onError(e.localizedMessage ?: "Watch Google Sign-In failed.")
            }
        }
    }

    fun signOut(
        credentialManager: CredentialManager,
        scope: CoroutineScope,
        onComplete: () -> Unit
    ) {
        scope.launch {
            withContext(NonCancellable) {
                try {
                    credentialManager.clearCredentialState(ClearCredentialStateRequest())
                } catch (_: Exception) {
                } finally {
                    Firebase.auth.signOut()
                    onComplete()
                }
            }
        }
    }

    fun openOnPairedPhone(context: Context) {
        try {
            val remote = RemoteActivityHelper(context)
            remote.startRemoteActivity(
                Intent(Intent.ACTION_VIEW).apply {
                    addCategory(Intent.CATEGORY_BROWSABLE)
                    data = Uri.parse("market://details?id=${context.packageName}")
                },
                null
            )
        } catch (_: Exception) {
        }
    }
}

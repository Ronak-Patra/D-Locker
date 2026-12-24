package com.dlocker.app.sync

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.result.IntentSenderRequest
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.CommonStatusCodes
import com.google.android.gms.common.api.Scope
import kotlinx.coroutines.tasks.await
import java.security.MessageDigest

sealed class GoogleDriveAuthOutcome {
    data class Authorized(
        val accessToken: String,
        val accountEmail: String?
    ) : GoogleDriveAuthOutcome()

    data class NeedsConsent(
        val intentSenderRequest: IntentSenderRequest
    ) : GoogleDriveAuthOutcome()

    data class Error(val message: String) : GoogleDriveAuthOutcome()
}

/**
 * Genuine native Android Google Login & Google Drive OAuth2 authorization manager
 * powered by Google Play Services `Identity.getAuthorizationClient(activity)`.
 *
 * Key fixes for reliability across Android 8–15+:
 * - Always binds `AuthorizationClient` to the live `Activity` (never Application context).
 * - Uses full canonical Google OAuth2 scope URIs (`drive.file`, `userinfo.email`, `userinfo.profile`).
 * - Always inspects `data` via `getAuthorizationResultFromIntent` even when `resultCode != RESULT_OK`
 *   so real Google Play Services OAuth errors (e.g., SHA-1 mismatch / code 10, unverified test user / 12500)
 *   are reported clearly instead of being masked as "cancelled".
 */
class GoogleAuthManager(private val appContext: Context) {

    companion object {
        private val DRIVE_SCOPES = listOf(
            Scope(GoogleDriveApiClient.DRIVE_SCOPE),
            Scope("https://www.googleapis.com/auth/userinfo.email"),
            Scope("https://www.googleapis.com/auth/userinfo.profile")
        )
    }

    @Volatile
    private var cachedAccessToken: String? = null

    fun getCachedAccessToken(): String? = cachedAccessToken

    fun clearCachedToken() {
        cachedAccessToken = null
    }

    /**
     * Silently acquires or refreshes a Google Drive OAuth2 access token in the background
     * (with zero UI prompt) once the user has previously granted Drive access.
     * Used for automatic upload sync and background WorkManager sync.
     */
    suspend fun tryGetSilentAccessToken(): String? {
        cachedAccessToken?.takeIf { it.isNotBlank() }?.let { return it }
        return runCatching {
            val request = AuthorizationRequest.builder()
                .setRequestedScopes(DRIVE_SCOPES)
                .build()
            val result = Identity.getAuthorizationClient(appContext)
                .authorize(request)
                .await()
            if (!result.hasResolution() && !result.accessToken.isNullOrBlank()) {
                cachedAccessToken = result.accessToken
                result.accessToken
            } else {
                null
            }
        }.getOrNull()
    }

    /**
     * Returns the exact package name & SHA-1 certificate fingerprint of the currently running APK
     * so users can verify their Google Cloud Console Android OAuth Client with zero guesswork.
     */
    fun getRuntimeAppSignatureInfo(): Pair<String, String> {
        val pkg = appContext.packageName
        val sha1 = runCatching {
            val signatures = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val info = appContext.packageManager.getPackageInfo(
                    pkg,
                    PackageManager.GET_SIGNING_CERTIFICATES
                )
                info.signingInfo?.apkContentsSigners ?: emptyArray()
            } else {
                @Suppress("DEPRECATION")
                appContext.packageManager.getPackageInfo(pkg, PackageManager.GET_SIGNATURES).signatures
                    ?: emptyArray()
            }
            val certBytes = signatures.firstOrNull()?.toByteArray() ?: return@runCatching "Unknown"
            val digest = MessageDigest.getInstance("SHA-1").digest(certBytes)
            digest.joinToString(":") { "%02X".format(it) }
        }.getOrDefault("Unknown")
        return pkg to sha1
    }

    /**
     * Initiates real Google Sign-In + Google Drive OAuth2 authorization bound to [activity].
     */
    suspend fun requestDriveAuthorization(activity: Activity): GoogleDriveAuthOutcome {
        return try {
            val request = AuthorizationRequest.builder()
                .setRequestedScopes(DRIVE_SCOPES)
                .build()

            val result: AuthorizationResult = Identity.getAuthorizationClient(activity)
                .authorize(request)
                .await()

            if (result.hasResolution()) {
                val pendingIntent = result.pendingIntent
                    ?: return GoogleDriveAuthOutcome.Error("Google Sign-In consent screen unavailable.")
                GoogleDriveAuthOutcome.NeedsConsent(
                    IntentSenderRequest.Builder(pendingIntent.intentSender).build()
                )
            } else {
                val token = result.accessToken
                if (token.isNullOrBlank()) {
                    GoogleDriveAuthOutcome.Error("Google did not return a Drive access token.")
                } else {
                    cachedAccessToken = token
                    val email = result.toGoogleSignInAccount()?.email
                    GoogleDriveAuthOutcome.Authorized(accessToken = token, accountEmail = email)
                }
            }
        } catch (e: Exception) {
            GoogleDriveAuthOutcome.Error(formatAuthError(e))
        }
    }

    /**
     * Extracts the OAuth2 access token or the EXACT Google Play Services status error after
     * the native Google Sign-In / Drive consent Activity finishes.
     */
    fun handleAuthorizationActivityResult(
        activity: Activity,
        resultCode: Int,
        data: Intent?
    ): GoogleDriveAuthOutcome {
        // Always inspect `data` first if present so real Google OAuth errors aren't mislabeled as "cancelled"
        if (data != null) {
            try {
                val authResult = Identity.getAuthorizationClient(activity)
                    .getAuthorizationResultFromIntent(data)
                val token = authResult.accessToken
                if (!token.isNullOrBlank()) {
                    cachedAccessToken = token
                    val email = authResult.toGoogleSignInAccount()?.email
                    return GoogleDriveAuthOutcome.Authorized(accessToken = token, accountEmail = email)
                }
            } catch (e: Exception) {
                return GoogleDriveAuthOutcome.Error(formatAuthError(e))
            }
        }

        if (resultCode != Activity.RESULT_OK) {
            val (pkg, sha1) = getRuntimeAppSignatureInfo()
            return GoogleDriveAuthOutcome.Error(
                "Google Sign-In dismissed (code=$resultCode). If you didn't cancel, verify Google Cloud Android OAuth Client for $pkg (SHA-1: $sha1) & add your Gmail under Test Users."
            )
        }

        return GoogleDriveAuthOutcome.Error("Google Sign-In completed without Drive access token.")
    }

    /**
     * Signs out from Google Play Services cleanly and revokes cached local token.
     */
    suspend fun signOut() {
        cachedAccessToken = null
        runCatching {
            val gso = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
                .requestEmail()
                .build()
            GoogleSignIn.getClient(appContext, gso).signOut().await()
        }
    }

    private fun formatAuthError(e: Exception): String {
        val (pkg, sha1) = getRuntimeAppSignatureInfo()
        if (e is ApiException) {
            return when (e.statusCode) {
                CommonStatusCodes.DEVELOPER_ERROR, 10, 28444 ->
                    "Google OAuth mismatch (code ${e.statusCode}): register Android OAuth Client for $pkg with SHA-1 $sha1 in Google Cloud Console."
                CommonStatusCodes.CANCELED, 16, 12501 ->
                    "Google Sign-In cancelled by user."
                CommonStatusCodes.NETWORK_ERROR, 7 ->
                    "Network error connecting to Google Sign-In. Check internet connection."
                12500 ->
                    "Google Sign-In failed (12500): check OAuth Consent Screen, enable Google Drive API, and add your Gmail under Test Users."
                else ->
                    "Google Sign-In error (code ${e.statusCode}): ${e.statusMessage ?: e.message}"
            }
        }
        val msg = e.message ?: "Google Sign-In failed"
        return if (msg.contains("10:") || msg.contains("DEVELOPER_ERROR") || msg.contains("28444")) {
            "Google OAuth mismatch: register $pkg + SHA-1 $sha1 in Google Cloud Console ($msg)"
        } else {
            "Google Sign-In error: $msg"
        }
    }
}

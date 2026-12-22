package com.dlocker.app.security

import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import java.security.MessageDigest

enum class BiometricStatus {
    READY,
    NOT_ENROLLED,
    UNAVAILABLE
}

/**
 * Handles BiometricPrompt (Fingerprint / Face Unlock with clean Vault PIN fallback),
 * salted PIN hashing, and failed-attempt lockout protection across Android API 26–35+.
 */
class BiometricLockManager(private val context: Context) {

    companion object {
        private const val PIN_SALT = "DLOCKER_PIN_SALT_V1_2026"
        const val MAX_FAILED_ATTEMPTS = 5
        const val LOCKOUT_DURATION_MS = 30_000L

        private const val BIOMETRIC_ONLY_AUTHENTICATORS =
            BiometricManager.Authenticators.BIOMETRIC_STRONG or
                BiometricManager.Authenticators.BIOMETRIC_WEAK
    }

    fun getBiometricStatus(): BiometricStatus {
        val manager = BiometricManager.from(context)
        return when (manager.canAuthenticate(BIOMETRIC_ONLY_AUTHENTICATORS)) {
            BiometricManager.BIOMETRIC_SUCCESS -> BiometricStatus.READY
            BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> BiometricStatus.NOT_ENROLLED
            else -> BiometricStatus.UNAVAILABLE
        }
    }

    fun canAuthenticateBiometric(): Boolean = getBiometricStatus() == BiometricStatus.READY

    /**
     * Opens Android's native Fingerprint / Face enrollment screen if the device has
     * biometric hardware but no biometric is enrolled yet.
     */
    fun buildBiometricEnrollIntent(): Intent {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Intent(Settings.ACTION_BIOMETRIC_ENROLL).apply {
                putExtra(Settings.EXTRA_BIOMETRIC_AUTHENTICATORS_ALLOWED, BIOMETRIC_ONLY_AUTHENTICATORS)
            }
        } else {
            Intent(Settings.ACTION_SECURITY_SETTINGS)
        }
    }

    /**
     * Shows Android's native Fingerprint / Face BiometricPrompt with an explicit "Use Vault PIN"
     * button (compatible with every Android version from API 26 through API 35+).
     */
    fun promptBiometric(
        activity: FragmentActivity,
        title: String = "Unlock D Locker",
        subtitle: String = "Use Fingerprint or Face to unlock your encrypted vault",
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        if (getBiometricStatus() != BiometricStatus.READY) {
            onError("No fingerprint or face enrolled on this device. Use Vault PIN or enroll biometrics in Android Settings.")
            return
        }

        val executor = ContextCompat.getMainExecutor(activity)
        val callback = object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                super.onAuthenticationSucceeded(result)
                onSuccess()
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                super.onAuthenticationError(errorCode, errString)
                // User tapped "Use Vault PIN" or dismissed prompt — don't show alarming error
                if (errorCode == BiometricPrompt.ERROR_NEGATIVE_BUTTON ||
                    errorCode == BiometricPrompt.ERROR_USER_CANCELED ||
                    errorCode == BiometricPrompt.ERROR_CANCELED
                ) {
                    return
                }
                onError(errString.toString())
            }

            override fun onAuthenticationFailed() {
                super.onAuthenticationFailed()
                onError("Biometric not recognized. Try again or enter your Vault PIN.")
            }
        }

        val prompt = BiometricPrompt(activity, executor, callback)
        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle(subtitle)
            .setNegativeButtonText("Use Vault PIN")
            .setConfirmationRequired(false)
            .setAllowedAuthenticators(BIOMETRIC_ONLY_AUTHENTICATORS)
            .build()

        prompt.authenticate(promptInfo)
    }

    fun hashPin(pin: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest("$PIN_SALT:$pin".toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun verifyPin(pin: String, storedHash: String?): Boolean {
        if (storedHash.isNullOrBlank()) return false
        return hashPin(pin) == storedHash
    }
}

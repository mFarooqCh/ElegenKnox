package com.elegen.elegencashbook.core.applock

import android.content.Context
import android.os.Build
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity

/** The phone's own lock (fingerprint, face, PIN, pattern, password). The app stores no PIN of its own. */
object DeviceLock {

    // BIOMETRIC_STRONG | DEVICE_CREDENTIAL is unsupported on API 29 (androidx.biometric docs);
    // WEAK | DEVICE_CREDENTIAL is the equivalent combination there.
    private val authenticators =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) BIOMETRIC_STRONG or DEVICE_CREDENTIAL
        else BIOMETRIC_WEAK or DEVICE_CREDENTIAL

    /** False when the phone has no screen lock: App Lock would then guard nothing (and could lock the user out). */
    fun isAvailable(context: Context): Boolean =
        BiometricManager.from(context).canAuthenticate(authenticators) == BiometricManager.BIOMETRIC_SUCCESS

    class Prompt internal constructor(private val prompt: BiometricPrompt) {
        fun show(title: String) {
            prompt.authenticate(
                BiometricPrompt.PromptInfo.Builder()
                    .setTitle(title)
                    .setAllowedAuthenticators(authenticators)
                    .build()
            )
        }
    }

    /**
     * Create in `onCreate`: BiometricPrompt reattaches to its fragment after a configuration change
     * only if it is constructed before the activity starts. [onFailed] covers cancel and every error.
     */
    fun prompt(activity: FragmentActivity, onSuccess: () -> Unit, onFailed: () -> Unit): Prompt =
        Prompt(
            BiometricPrompt(
                activity,
                ContextCompat.getMainExecutor(activity),
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) = onSuccess()
                    override fun onAuthenticationError(errorCode: Int, errString: CharSequence) = onFailed()
                },
            )
        )
}

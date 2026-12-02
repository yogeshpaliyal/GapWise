package com.yogeshpaliyal.gapwise.lock

import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.os.Build
import android.os.SystemClock
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.compose.runtime.mutableStateOf
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.yogeshpaliyal.gapwise.L10n
import com.yogeshpaliyal.gapwise.R
import com.yogeshpaliyal.gapwise.app

/**
 * Optional lock on the app, using whatever the phone already uses to unlock: fingerprint, face,
 * PIN, pattern or password. Nothing is stored by GapWise; the system does the checking.
 *
 * It locks when the process starts, and when the app comes back after being in the background
 * for at least the chosen time. Widgets and notifications keep working while it's locked.
 */
object AppLock {
    private const val AUTHENTICATORS = BIOMETRIC_WEAK or DEVICE_CREDENTIAL

    /** True while the lock screen covers the app. */
    val locked = mutableStateOf(false)

    /** When the app last went to the background (elapsed realtime), or 0 before the first time. */
    private var backgroundAt = 0L
    private var prompting = false

    val lockAfterChoices = listOf(0L, 60_000L, 5 * 60_000L)

    /** The phone has a screen lock or a fingerprint or face to check against. */
    fun available(context: Context): Boolean = availableCheck(context)

    /** Replaceable in tests, where the system's answer depends on emulator details. */
    internal var availableCheck: (Context) -> Boolean = { context ->
        BiometricManager.from(context).canAuthenticate(AUTHENTICATORS) == BiometricManager.BIOMETRIC_SUCCESS ||
            ContextCompat.getSystemService(context, KeyguardManager::class.java)?.isDeviceSecure == true
    }

    private fun active(context: Context) = context.app.prefs.appLock && available(context)

    fun onStart(activity: Activity) {
        hideFromRecents(activity)
        if (!active(activity)) {
            locked.value = false
            return
        }
        val away = if (backgroundAt == 0L) Long.MAX_VALUE else SystemClock.elapsedRealtime() - backgroundAt
        if (away >= activity.app.prefs.lockAfterMs) locked.value = true
    }

    fun onStop(activity: Activity) {
        // Rotating or resizing isn't leaving the app.
        if (!activity.isChangingConfigurations) backgroundAt = SystemClock.elapsedRealtime()
        // A prompt open as the activity goes away never calls back; allow a new one next time.
        prompting = false
    }

    /** Just turned on in Settings: don't lock the person out of the screen they're on. */
    fun enabled(activity: Activity) {
        backgroundAt = SystemClock.elapsedRealtime()
        hideFromRecents(activity)
    }

    /** With the lock on, the recent-apps preview is blank (Android 13+). Screenshots still work. */
    fun hideFromRecents(activity: Activity) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            activity.setRecentsScreenshotEnabled(!activity.app.prefs.appLock)
        }
    }

    fun prompt(activity: FragmentActivity) {
        if (!locked.value || prompting) return
        prompting = true
        val prompt = BiometricPrompt(
            activity,
            ContextCompat.getMainExecutor(activity),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    prompting = false
                    locked.value = false
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    prompting = false
                    // The phone's lock was removed, or there's nothing left to check with: never
                    // trap someone out of their own data.
                    if (errorCode == BiometricPrompt.ERROR_NO_DEVICE_CREDENTIAL ||
                        errorCode == BiometricPrompt.ERROR_HW_NOT_PRESENT
                    ) {
                        locked.value = false
                    }
                }
            },
        )
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle(L10n.s(R.string.lock_prompt_title))
            .setSubtitle(L10n.s(R.string.lock_prompt_subtitle))
            .setAllowedAuthenticators(AUTHENTICATORS)
            .build()
        prompt.authenticate(info)
    }
}

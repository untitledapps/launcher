package app.untitledlauncher.system

import android.app.KeyguardManager
import android.content.Context
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricManager.Authenticators.BIOMETRIC_STRONG
import android.hardware.biometrics.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.untitledlauncher.R

/**
 * Hidden apps behind the fingerprint, or the phone's PIN, pattern or password: the page that
 * lists them asks first. A screen lock, the same as Untitled Notes' locked notes. Once unlocked
 * it stays open until settings leave the screen.
 */
object AppLock {
    var open by mutableStateOf(false)
        private set

    /** True while the system asks (that screen is not "leaving"). */
    @Volatile var asking = false
        private set

    private var waiting: ((Boolean) -> Unit)? = null
    private fun answer(ok: Boolean) { val to = waiting; waiting = null; to?.invoke(ok) }

    fun relock() { if (!asking) open = false }

    /** The phone has a fingerprint, face or screen lock to ask for. */
    fun available(context: Context): Boolean =
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) context.getSystemService(KeyguardManager::class.java)?.isDeviceSecure == true
        else context.getSystemService(BiometricManager::class.java)
            ?.canAuthenticate(BIOMETRIC_STRONG or DEVICE_CREDENTIAL) == BiometricManager.BIOMETRIC_SUCCESS

    fun unlock(context: Context, onDone: (Boolean) -> Unit) {
        // The screen lock was removed since: nothing to check against, and the apps mustn't stay out of reach.
        if (!available(context)) { open = true; onDone(true); return }
        // Already asking: a second tap mustn't open a second prompt over the first. The page may
        // have been made anew meanwhile: the answer goes to the one there now.
        waiting = onDone
        if (asking) return
        asking = true
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            UnlockActivity.start(context) { ok ->
                asking = false
                if (ok) open = true
                answer(ok)
            }
            return
        }
        val prompt = BiometricPrompt.Builder(context)
            .setTitle(context.getString(R.string.unlock_hidden))
            .setAllowedAuthenticators(BIOMETRIC_STRONG or DEVICE_CREDENTIAL)
            .build()
        prompt.authenticate(CancellationSignal(), context.mainExecutor, object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                asking = false
                open = true
                answer(true)
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                asking = false
                answer(false)
            }
        })
    }
}

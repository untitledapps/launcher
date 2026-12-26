package app.untitledlauncher.system

import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import app.untitledlauncher.R

/**
 * Android 8-10 only: asks for the phone's screen lock before hidden apps show. Android 11+ asks
 * with the system's prompt, in [AppLock]. See-through: settings stay behind it.
 */
class UnlockActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState != null) return // turned while asking: the check is still open
        @Suppress("DEPRECATION") // the way to ask on Android 8-10
        val ask = getSystemService(KeyguardManager::class.java)?.createConfirmDeviceCredentialIntent(getString(R.string.unlock_hidden), null)
        if (ask == null) finish(true)
        else runCatching { @Suppress("DEPRECATION") startActivityForResult(ask, ASK) }.onFailure { finish(false) }
    }

    override fun onDestroy() {
        // Gone without an answer (the system closed it): the lock says no, and isn't left asking.
        if (isFinishing && pending != null) {
            val done = pending
            pending = null
            done?.invoke(false)
        }
        super.onDestroy()
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        @Suppress("DEPRECATION")
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == ASK) finish(resultCode == RESULT_OK)
    }

    private fun finish(ok: Boolean) {
        val done = pending
        pending = null
        finish()
        @Suppress("DEPRECATION")
        overridePendingTransition(0, 0)
        done?.invoke(ok)
    }

    companion object {
        private const val ASK = 1
        private var pending: ((Boolean) -> Unit)? = null

        fun start(context: Context, onDone: (Boolean) -> Unit) {
            pending = onDone
            context.startActivity(
                Intent(context, UnlockActivity::class.java).addFlags(if (context is Activity) 0 else Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }
    }
}

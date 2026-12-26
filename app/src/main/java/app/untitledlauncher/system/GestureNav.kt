package app.untitledlauncher.system

import android.content.Intent
import android.graphics.RectF
import android.os.Build
import android.os.Bundle
import android.os.Message
import android.util.Log

/**
 * The system's "close into icon" handshake (Android 11+, gesture navigation).
 *
 * When an app is swiped home, the home intent carries a callback; we answer with
 * where the window should land and the system animates it there.
 */
object GestureNav {
    private const val EXTRA_CONTRACT = "gesture_nav_contract_v1"
    private const val EXTRA_ICON_POSITION = "gesture_nav_contract_icon_position"
    private const val EXTRA_REMOTE_CALLBACK = "android.intent.extra.REMOTE_CALLBACK"

    /** Answers the handshake, if [intent] carries one, with the landing [target] in screen pixels. */
    fun answer(intent: Intent, target: RectF) {
        if (Build.VERSION.SDK_INT < 30) return
        val extras = intent.getBundleExtra(EXTRA_CONTRACT) ?: return
        intent.removeExtra(EXTRA_CONTRACT)
        @Suppress("DEPRECATION")
        val callback = extras.getParcelable<Message>(EXTRA_REMOTE_CALLBACK) ?: return
        val reply = callback.replyTo ?: return
        val message = Message.obtain().apply {
            copyFrom(callback)
            data = Bundle().apply { putParcelable(EXTRA_ICON_POSITION, target) }
        }
        runCatching { reply.send(message) }.onFailure { Log.w("GestureNav", "No answer sent", it) }
    }
}

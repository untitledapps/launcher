package app.untitledlauncher.system

import android.content.Context
import android.database.ContentObserver
import android.net.Uri
import app.untitledlauncher.search.Content
import io.github.untitledapps.contract.NotesContract
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Untitled Notes' sections and stores, listened to rather than asked for each time search opens:
 * asking wakes Notes up, and they change rarely. Notes says when they did (its sections with
 * its look, its stores with the groceries); until it's heard, nothing is asked again.
 * Heard on a binder thread, taken on another: each flag is read and cleared in one step.
 */
class NotesWatch(private val context: Context) {
    /** Its sections may have changed since they were last read. */
    private val info = AtomicBoolean(true)
    /** Its stores may have changed since they were last read. */
    private val stores = AtomicBoolean(true)
    /** Notes was added, updated or removed since, or couldn't be listened to: looked at again. */
    private val lookAgain = AtomicBoolean(true)
    /** The Notes listened to; null: none. */
    @Volatile private var watching: String? = null
    /** No Notes installed: read once (nothing), then nothing to ask until a package says otherwise. */
    @Volatile private var absent = false

    private val observer = object : ContentObserver(null) {
        override fun onChange(selfChange: Boolean, uri: Uri?) = heard(uri?.pathSegments?.firstOrNull())
    }

    /** What a change at [path] makes worth reading again. */
    internal fun heard(path: String?) {
        when (path) {
            null -> { info.set(true); stores.set(true) }
            NotesContract.PATH_THEME, NotesContract.PATH_INFO -> info.set(true)
            NotesContract.PATH_GROCERIES, NotesContract.PATH_STORES -> stores.set(true)
            // Notes and tasks change all day: nothing search keeps from Notes depends on them.
        }
    }

    /** A package came, changed or went: if it's Notes, who to listen to is looked at again. */
    fun packageChanged(pkg: String) {
        if (pkg == NotesContract.PACKAGE || pkg == NotesContract.PACKAGE_DEBUG) lookAgain.set(true)
    }

    /** A read of them failed: read again at the next search. */
    fun again(sections: Boolean, stores: Boolean) {
        if (sections) info.set(true)
        if (stores) this.stores.set(true)
    }

    /**
     * What to read again, and stops waiting for it: (sections, stores). Off the main thread (it
     * may look Notes up). Both, each time, while Notes is there but can't be listened to.
     */
    @Synchronized
    fun take(): Pair<Boolean, Boolean> {
        if (lookAgain.getAndSet(false)) {
            val pkg = Content.notesPackage(context)
            // Listened to afresh, even the same Notes: an update may have dropped it.
            runCatching { context.contentResolver.unregisterContentObserver(observer) }
            watching = pkg?.takeIf {
                runCatching { context.contentResolver.registerContentObserver(NotesContract.contentUri(it), true, observer) }.isSuccess
            }
            absent = pkg == null
            // There but not listened to (it was updating): tried again at the next search.
            if (pkg != null && watching == null) lookAgain.set(true)
            info.set(true); stores.set(true)
        }
        if (watching == null && !absent) return true to true
        return info.getAndSet(false) to stores.getAndSet(false)
    }
}

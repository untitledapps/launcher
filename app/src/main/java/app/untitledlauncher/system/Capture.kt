package app.untitledlauncher.system

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import app.untitledlauncher.search.AnswerKind
import app.untitledlauncher.search.Content
import app.untitledlauncher.search.Result
import io.github.untitledapps.contract.NotesContract

/** What Untitled Notes took from search, as Notes understood it: for the confirmation on home. */
data class Captured(
    val kind: AnswerKind,
    /** The title Notes kept ("Call Paul" from "call Paul tomorrow 6pm"). */
    val title: String,
    /** The grocery's store, when one was picked. */
    val store: String?,
    /** The reminder Notes read in it, if any. */
    val reminderAt: Long?,
    /** Opens it in Notes. */
    val open: Intent?,
    /** What Notes answered the insert with: deleted within the window, it's taken back. */
    val uri: android.net.Uri? = null,
    /** Notes can take it back (its contract is 2 or later). */
    val undoable: Boolean = false,
    /** Undo was tried and Notes refused (too late, or a grocery merged into a line already there). */
    val undoFailed: Boolean = false,
    /** A command's confirmation: the flashlight now on (true) or off. */
    val lit: Boolean = false,
    /** When it landed: the same capture, changed (Undo refused), isn't confirmed twice. */
    val at: Long = System.currentTimeMillis(),
)

object Capture {
    /** Writes [a] into Notes: a note, a task or a grocery. Null when Notes refused it. Off the main thread. */
    fun into(context: Context, a: Result.Answer): Captured? {
        val pkg = Content.notesPackage(context) ?: return null
        val (path, type) = when (a.kind) {
            AnswerKind.Note -> NotesContract.PATH_NOTES to NotesContract.TYPE_NOTE
            AnswerKind.Grocery -> NotesContract.PATH_GROCERIES to NotesContract.TYPE_GROCERY
            else -> NotesContract.PATH_TASKS to NotesContract.TYPE_TASK
        }
        val uri = runCatching {
            context.contentResolver.insert(
                NotesContract.contentUri(pkg).buildUpon().appendPath(path).build(),
                ContentValues().apply {
                    put(NotesContract.Insert.TEXT, a.value)
                    a.store?.let { put(NotesContract.Insert.STORE_ID, it.id) }
                },
            )
        }.getOrNull() ?: return null
        val id = runCatching { ContentUris.parseId(uri) }.getOrDefault(-1L)
        // What Notes made of it: the title it kept and the reminder it read, from its latest items.
        val row = if (id < 0) null else runCatching {
            context.contentResolver.query(NotesContract.recentUri(20, pkg), null, null, null, null)?.use { c ->
                val iId = c.getColumnIndex(NotesContract.Items.ITEM_ID)
                val iType = c.getColumnIndex(NotesContract.Items.TYPE)
                val iTitle = c.getColumnIndex(NotesContract.Items.TITLE)
                val iRem = c.getColumnIndex(NotesContract.Items.REMINDER_AT)
                if (iId < 0 || iType < 0) return@use null
                var found: Pair<String?, Long?>? = null
                while (found == null && c.moveToNext()) {
                    if (c.getLong(iId) == id && c.getString(iType) == type) found =
                        (if (iTitle >= 0) c.getString(iTitle) else null) to (if (iRem >= 0 && !c.isNull(iRem)) c.getLong(iRem) else null)
                }
                found
            }
        }.getOrNull()
        return Captured(
            a.kind,
            row?.first?.takeIf { it.isNotBlank() } ?: a.value,
            a.store?.name,
            row?.second?.takeIf { it > 0 },
            if (id >= 0) NotesContract.openIntent(type, id, pkg) else null,
            uri,
            runCatching { NotesContract.installedVersion(context.contentResolver, pkg) >= 2 }.getOrDefault(false),
        )
    }

    /** Takes [c] back out of Notes, within its window: true when Notes removed it. Off the main thread. */
    fun undo(context: Context, c: Captured): Boolean {
        val uri = c.uri ?: return false
        if (!c.undoable || System.currentTimeMillis() - c.at > NotesContract.UNDO_WINDOW_MS) return false
        return runCatching { context.contentResolver.delete(uri, null, null) == 1 }.getOrDefault(false)
    }
}

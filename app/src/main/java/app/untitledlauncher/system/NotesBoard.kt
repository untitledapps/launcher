package app.untitledlauncher.system

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import androidx.compose.runtime.Immutable
import app.untitledlauncher.search.Content
import io.github.untitledapps.contract.NotesContract
import io.github.untitledapps.kit.sound.KitSound
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async

/** One line of Untitled Notes on the pill's card: a task, a grocery or a note. */
@Immutable
data class BoardItem(
    val id: Long,
    /** [NotesContract.TYPE_TASK], [NotesContract.TYPE_GROCERY] or [NotesContract.TYPE_NOTE]. */
    val type: String,
    val title: String,
    /** A task's detail, a grocery's quantity, a note's start. */
    val detail: String? = null,
    val updatedAt: Long = 0L,
    /** A task done, a grocery in the cart. */
    val done: Boolean = false,
    /** A grocery's store (a task's or note's first label). */
    val listName: String? = null,
    val color: Int? = null,
    val favorite: Boolean = false,
    val reminderAt: Long? = null,
    val repeats: Boolean = false,
    val stepsDone: Int = 0,
    val stepsTotal: Int = 0,
) {
    val key: String get() = "$type:$id"
}

/** What Untitled Notes has for the pill: what's left to do, to buy, and the notes, as its sections allow. */
@Immutable
data class NotesBoard(
    val pkg: String,
    val tasks: List<BoardItem> = emptyList(),
    val groceries: List<BoardItem> = emptyList(),
    val notes: List<BoardItem> = emptyList(),
    val tasksOn: Boolean = true,
    val groceriesOn: Boolean = true,
    val notesOn: Boolean = true,
    val tasksLeft: Int = tasks.size,
    val groceriesLeft: Int = groceries.size,
    /** All of them, more than the card lists. */
    val notesCount: Int = notes.size,
    /** Notes' own "Sound effects": a check here sounds as it would there. */
    val sounds: Boolean = true,
) {
    /** Something to show: else the pill has no card for it. */
    val worthACard: Boolean get() = tasks.isNotEmpty() || groceries.isNotEmpty() || notes.isNotEmpty()

    /**
     * What the closed card leads with: the task late the longest, else the next one due today,
     * else the first to do. [late] when its time has passed.
     */
    fun lead(now: Long): Lead {
        val timed = tasks.filter { it.reminderAt != null }
        timed.filter { it.reminderAt!! <= now }.minByOrNull { it.reminderAt!! }?.let { return Lead(it, late = true) }
        val endOfDay = java.util.Calendar.getInstance().apply {
            timeInMillis = now; set(java.util.Calendar.HOUR_OF_DAY, 23); set(java.util.Calendar.MINUTE, 59); set(java.util.Calendar.SECOND, 59)
        }.timeInMillis
        timed.filter { it.reminderAt!! in (now + 1)..endOfDay }.minByOrNull { it.reminderAt!! }?.let { return Lead(it, late = false) }
        return Lead(tasks.firstOrNull(), late = false)
    }

    /** How pressing it is: a task late, then one due within half an hour; else nothing. */
    fun priority(now: Long): Int {
        val l = lead(now)
        val at = l.item?.reminderAt ?: return 0
        return when {
            l.late -> 55
            at - now <= SOON -> 45
            else -> 0
        }
    }

    data class Lead(val item: BoardItem?, val late: Boolean)

    companion object {
        private const val SOON = 30 * 60_000L
    }
}

object NotesBoards {
    /** Read per type: enough for a long list, at most what Notes gives. */
    private const val LIMIT = 60
    private const val NOTES_SHOWN = 20

    /**
     * What Untitled Notes has now; null when it isn't installed or can't be read (another
     * signing key, updating). Reads another app: off the main thread.
     */
    fun read(context: Context): NotesBoard? {
        val pkg = Content.notesPackage(context) ?: return null
        val sections = Content.notesTakesOrNull(context) ?: return null
        val resolver = context.contentResolver
        val items = runCatching {
            resolver.query(NotesContract.recentUri(LIMIT, pkg), NotesContract.Items.ALL, null, null, null)?.use { c -> buildList { while (c.moveToNext()) item(c)?.let { add(it) } } }
        }.getOrNull() ?: return null
        var sounds = true
        val counts = runCatching {
            resolver.query(NotesContract.contentUri(pkg).buildUpon().appendPath(NotesContract.PATH_SUMMARY).build(), null, null, null, null)?.use { c ->
                if (!c.moveToFirst()) return@use null
                // An older Notes doesn't say: on.
                sounds = c.int(NotesContract.Summary.SOUNDS) != 0
                Triple(c.int(NotesContract.Summary.TASKS_LEFT), c.int(NotesContract.Summary.GROCERIES_LEFT), c.int(NotesContract.Summary.NOTES))
            }
        }.getOrNull()
        return board(pkg, items, sections, counts?.let { it.first to it.second }, counts?.third).copy(sounds = sounds)
    }

    /** The board from Notes' rows: what's left to do and to buy, the favorite notes first. */
    internal fun board(pkg: String, items: List<BoardItem>, sections: Set<app.untitledlauncher.search.AnswerKind>, counts: Pair<Int?, Int?>?, notesCount: Int? = null): NotesBoard {
        val tasks = items.filter { it.type == NotesContract.TYPE_TASK && !it.done }
        val groceries = items.filter { it.type == NotesContract.TYPE_GROCERY && !it.done }
        val notes = items.filter { it.type == NotesContract.TYPE_NOTE }
            .sortedWith(compareByDescending<BoardItem> { it.favorite }.thenByDescending { it.updatedAt })
            .take(NOTES_SHOWN)
        return NotesBoard(
            pkg, tasks, groceries, notes,
            tasksOn = app.untitledlauncher.search.AnswerKind.Task in sections,
            groceriesOn = app.untitledlauncher.search.AnswerKind.Grocery in sections,
            notesOn = app.untitledlauncher.search.AnswerKind.Note in sections,
            tasksLeft = counts?.first ?: tasks.size,
            groceriesLeft = counts?.second ?: groceries.size,
            notesCount = notesCount ?: items.count { it.type == NotesContract.TYPE_NOTE },
        )
    }

    /** A task done or to do again, a grocery in the cart or out: true when Notes took it. Off the main thread. */
    fun setDone(context: Context, pkg: String, item: BoardItem, done: Boolean): Boolean = runCatching {
        context.contentResolver.update(
            NotesContract.itemUri(item.type, item.id, pkg),
            ContentValues().apply { put(NotesContract.Items.DONE, if (done) 1 else 0) },
            null, null,
        ) > 0
    }.getOrDefault(false)

    /** One write at a time, in the order asked (a check, then its undo), on a scope that outlives the card. */
    private val writes = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(1))

    fun write(context: Context, pkg: String, item: BoardItem, done: Boolean): Deferred<Boolean> {
        val app = context.applicationContext
        return writes.async { setDone(app, pkg, item, done) }
    }

    private fun item(c: Cursor): BoardItem? {
        val type = c.str(NotesContract.Items.TYPE) ?: return null
        // A kind of item a later Notes adds: left out.
        if (type != NotesContract.TYPE_TASK && type != NotesContract.TYPE_GROCERY && type != NotesContract.TYPE_NOTE) return null
        return BoardItem(
            id = c.long(NotesContract.Items.ITEM_ID) ?: return null,
            type = type,
            title = c.str(NotesContract.Items.TITLE).orEmpty(),
            detail = c.str(NotesContract.Items.SNIPPET)?.takeIf { it.isNotBlank() },
            updatedAt = c.long(NotesContract.Items.UPDATED_AT) ?: 0L,
            done = c.int(NotesContract.Items.DONE) == 1,
            listName = c.str(NotesContract.Items.LIST_NAME)?.takeIf { it.isNotBlank() },
            color = c.int(NotesContract.Items.COLOR),
            favorite = c.int(NotesContract.Items.FAVORITE) == 1,
            reminderAt = c.long(NotesContract.Items.REMINDER_AT)?.takeIf { it > 0 },
            repeats = c.int(NotesContract.Items.REPEATS) == 1,
            stepsDone = c.int(NotesContract.Items.STEPS_DONE) ?: 0,
            stepsTotal = c.int(NotesContract.Items.STEPS_TOTAL) ?: 0,
        )
    }

    private fun Cursor.str(col: String): String? = getColumnIndex(col).takeIf { it >= 0 && !isNull(it) }?.let { getString(it) }
    private fun Cursor.long(col: String): Long? = getColumnIndex(col).takeIf { it >= 0 && !isNull(it) }?.let { getLong(it) }
    private fun Cursor.int(col: String): Int? = getColumnIndex(col).takeIf { it >= 0 && !isNull(it) }?.let { getInt(it) }
}

/**
 * What checking [item] sounds like, as in Notes: a task done or back, a grocery in the cart or
 * out, and the till for the last one of its store. [left]: the groceries still to buy, it included.
 */
internal fun checkSound(item: BoardItem, done: Boolean, left: List<BoardItem>): KitSound = when {
    item.type != NotesContract.TYPE_GROCERY -> if (done) KitSound.TaskDone else KitSound.TaskUndone
    !done -> KitSound.ItemUncheck
    left.none { it.key != item.key && it.listName == item.listName } -> KitSound.Checkout
    else -> KitSound.ItemCheck
}

/**
 * The lines marked here that Notes now tells better: one taken back, listed again; a repeating
 * task, moved on to its next date.
 */
internal fun settled(checked: Map<String, BoardItem>, fresh: List<BoardItem>): List<String> {
    val byKey = fresh.associateBy { it.key }
    return checked.filter { (k, c) ->
        val now = byKey[k] ?: return@filter false
        !c.done || (c.repeats && now != c.copy(done = false))
    }.keys.toList()
}

/**
 * The lines shown, in the order they were shown: what Notes says now, with the ones just
 * checked kept at their place (crossed out) so nothing jumps under the finger; new ones after.
 */
internal fun keepChecked(fresh: List<BoardItem>, checked: Map<String, BoardItem>, shown: List<String>, type: String? = fresh.firstOrNull()?.type): List<BoardItem> {
    // Only this list's own: a task checked doesn't turn up among the groceries.
    @Suppress("NAME_SHADOWING") val checked = if (type == null) checked else checked.filterValues { it.type == type }
    val byKey = fresh.associateBy { it.key }
    val out = ArrayList<BoardItem>(fresh.size + checked.size)
    val placed = HashSet<String>()
    for (k in shown) {
        val item = checked[k] ?: byKey[k] ?: continue
        if (placed.add(k)) out += item
    }
    for (f in fresh) if (placed.add(f.key)) out += checked[f.key] ?: f
    for ((k, c) in checked) if (placed.add(k)) out += c
    return out
}

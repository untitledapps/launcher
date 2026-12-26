package app.untitledlauncher.search

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.database.Cursor
import android.net.Uri
import android.os.Build
import android.provider.CalendarContract
import android.provider.CallLog
import android.provider.ContactsContract
import android.provider.MediaStore
import android.provider.Telephony
import android.util.Log
import androidx.core.net.toUri
import app.untitledlauncher.data.Source
import app.untitledlauncher.system.Notifications
import io.github.untitledapps.contract.NotesContract
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withTimeoutOrNull

/** What a content result is, for its icon. */
enum class ItemKind { Contact, Note, Task, Grocery, Event, Message, Call, MissedCall, Notification, Image, Video, Audio, File }

/**
 * Search in the phone's content: contacts, Untitled Notes, calendar, messages, calls,
 * notifications, files. Each source is queried on its own, in parallel and with a time limit,
 * so a slow one never holds the others (nor the app results, shown before).
 */
object Content {
    private const val PER_SOURCE = 3
    private const val TIMEOUT_MS = 900L

    /** The permissions [source] needs, on this Android version. Notifications have their own switch. */
    fun permissions(source: Source): List<String> = when (source) {
        Source.Contacts -> listOf(Manifest.permission.READ_CONTACTS)
        Source.Calendar -> listOf(Manifest.permission.READ_CALENDAR)
        Source.Messages -> listOf(Manifest.permission.READ_SMS)
        Source.Calls -> listOf(Manifest.permission.READ_CALL_LOG)
        Source.Files -> if (Build.VERSION.SDK_INT >= 33) {
            listOf(Manifest.permission.READ_MEDIA_IMAGES, Manifest.permission.READ_MEDIA_VIDEO, Manifest.permission.READ_MEDIA_AUDIO)
        } else listOf(Manifest.permission.READ_EXTERNAL_STORAGE)
        Source.Notes, Source.Notifications -> emptyList()
    }

    fun ready(context: Context, source: Source): Boolean = when (source) {
        Source.Notifications -> Notifications.enabled(context)
        Source.Notes -> notesPackage(context) != null
        // Android 14 may grant only some photos: still searchable.
        Source.Files -> permissions(source).any { granted(context, it) } ||
            (Build.VERSION.SDK_INT >= 34 && granted(context, Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED))
        else -> permissions(source).all { granted(context, it) }
    }

    /** Untitled Notes' items ahead of the phone's other content (its card comes first), each kept in its order. */
    internal fun familyFirst(items: List<Result.Item>): List<Result.Item> =
        items.sortedBy { if (it.kind == ItemKind.Note || it.kind == ItemKind.Task || it.kind == ItemKind.Grocery) 0 else 1 }

    private fun granted(context: Context, p: String) = context.checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED

    /** The Untitled Notes build this launcher pairs with (debug with debug), if installed. */
    fun notesPackage(context: Context): String? {
        val pkg = if (context.packageName.endsWith(".debug")) NotesContract.PACKAGE_DEBUG else NotesContract.PACKAGE
        return runCatching { context.packageManager.getPackageInfo(pkg, 0); pkg }.getOrNull()
    }

    /**
     * What Untitled Notes takes from "note …" and "task …": the sections turned on there. None when
     * it isn't installed or can't be reached (another signing key). A Notes too old to say: both.
     * Reads another app: call it off the main thread.
     */
    fun notesTakes(context: Context): Set<AnswerKind> = notesTakesOrNull(context) ?: emptySet()

    /** As [notesTakes], but null when Notes is there and couldn't be read (not the same as all off). */
    fun notesTakesOrNull(context: Context): Set<AnswerKind>? {
        val pkg = notesPackage(context) ?: return emptySet()
        val uri = NotesContract.contentUri(pkg).buildUpon().appendPath(NotesContract.PATH_INFO).build()
        return runCatching {
            context.contentResolver.query(uri, null, null, null, null)?.use { c ->
                if (!c.moveToFirst()) return@use null
                fun on(col: String) = c.getColumnIndex(col).let { it < 0 || c.getInt(it) != 0 }
                buildSet<AnswerKind> {
                    if (on(NotesContract.Info.NOTES_ON)) add(AnswerKind.Note)
                    if (on(NotesContract.Info.TASKS_ON)) add(AnswerKind.Task)
                    if (on(NotesContract.Info.GROCERIES_ON)) add(AnswerKind.Grocery)
                }
            }
        }.getOrNull()
    }

    /** Untitled Notes' stores, in its order (empty when it isn't there). Reads another app: off the main thread. */
    fun notesStores(context: Context): List<GroceryStore> = notesStoresOrNull(context).orEmpty()

    /** As [notesStores], but null when Notes is there and couldn't be read. */
    fun notesStoresOrNull(context: Context): List<GroceryStore>? {
        val pkg = notesPackage(context) ?: return emptyList()
        val uri = NotesContract.contentUri(pkg).buildUpon().appendPath(NotesContract.PATH_STORES).build()
        return runCatching {
            context.contentResolver.query(uri, null, null, null, null)?.use { c ->
                val id = c.getColumnIndex(NotesContract.Stores.STORE_ID)
                val name = c.getColumnIndex(NotesContract.Stores.NAME)
                if (id < 0 || name < 0) return@use emptyList()
                buildList { while (c.moveToNext()) c.getString(name)?.let { add(GroceryStore(c.getLong(id), it)) } }
            }
        }.getOrNull()
    }

    /** [hidden]: the packages of hidden apps, whose notifications stay out. */
    suspend fun search(context: Context, raw: String, sources: Set<Source>, hidden: Set<String> = emptySet()): List<Result.Item> {
        val q = raw.trim()
        if (q.length < 2) return emptyList()
        val enabled = Source.entries.filter { it in sources && ready(context, it) }
        if (enabled.isEmpty()) return emptyList()
        return coroutineScope {
            enabled.map { source ->
                async(Dispatchers.IO) {
                    withTimeoutOrNull(TIMEOUT_MS) {
                        runCatching { query(context, source, q, hidden) }.onFailure { Log.w("Content", "$source failed", it) }.getOrNull()
                    }.orEmpty()
                }
            }.awaitAll().flatten().let { items ->
                // A text's notification says what the text already says.
                val seen = items.filter { it.kind != ItemKind.Notification }.mapNotNull { it.detail }.toSet()
                familyFirst(items.filterNot { it.kind == ItemKind.Notification && it.detail in seen })
            }
        }
    }

    private fun query(context: Context, source: Source, q: String, hidden: Set<String>): List<Result.Item> = when (source) {
        Source.Contacts -> contacts(context, q)
        Source.Notes -> notes(context, q)
        Source.Calendar -> events(context, q)
        Source.Messages -> messages(context, q)
        Source.Calls -> calls(context, q)
        Source.Notifications -> notifications(q, hidden)
        Source.Files -> files(context, q)
    }

    private inline fun Cursor?.rows(max: Int, block: (Cursor) -> Result.Item?): List<Result.Item> {
        if (this == null) return emptyList()
        return use { c ->
            val out = ArrayList<Result.Item>(max)
            while (out.size < max && c.moveToNext()) block(c)?.let { item -> if (out.none { it.key == item.key }) out += item }
            out
        }
    }

    private fun Cursor.str(col: String): String? = getColumnIndex(col).takeIf { it >= 0 }?.let { getString(it) }
    private fun Cursor.long(col: String): Long = getColumnIndex(col).takeIf { it >= 0 }?.let { getLong(it) } ?: 0L
    /** Contains [q], as typed: its own % and _ are characters, not wildcards (with [LIKE]). */
    internal fun like(q: String) = "%" + q.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%"
    private const val LIKE = "LIKE ? ESCAPE '\\'"

    private fun contacts(context: Context, q: String): List<Result.Item> {
        val cr = context.contentResolver
        val uri = Uri.withAppendedPath(ContactsContract.Contacts.CONTENT_FILTER_URI, Uri.encode(q))
        val proj = arrayOf(
            ContactsContract.Contacts._ID, ContactsContract.Contacts.LOOKUP_KEY,
            ContactsContract.Contacts.DISPLAY_NAME_PRIMARY, ContactsContract.Contacts.PHOTO_THUMBNAIL_URI,
        )
        return cr.query(uri, proj, null, null, null).rows(PER_SOURCE) { c ->
            val id = c.long(ContactsContract.Contacts._ID)
            val name = c.str(ContactsContract.Contacts.DISPLAY_NAME_PRIMARY) ?: return@rows null
            val phone = cr.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI, arrayOf(ContactsContract.CommonDataKinds.Phone.NUMBER),
                "${ContactsContract.CommonDataKinds.Phone.CONTACT_ID} = ?", arrayOf(id.toString()), null,
            )?.use { p -> if (p.moveToFirst()) p.getString(0) else null }
            Result.Item(
                ItemKind.Contact, "contact:$id", name, phone, null,
                intent = Intent(Intent.ACTION_VIEW, ContactsContract.Contacts.getLookupUri(id, c.str(ContactsContract.Contacts.LOOKUP_KEY))),
                photo = c.str(ContactsContract.Contacts.PHOTO_THUMBNAIL_URI)?.let(Uri::parse),
                phone = phone,
            )
        }
    }

    private fun notes(context: Context, q: String): List<Result.Item> {
        val pkg = notesPackage(context) ?: return emptyList()
        val c = context.contentResolver.query(NotesContract.searchUri(q, PER_SOURCE, pkg), NotesContract.Items.ALL, null, null, null)
        return c.rows(PER_SOURCE) { r ->
            val type = r.str(NotesContract.Items.TYPE) ?: return@rows null
            val id = r.long(NotesContract.Items.ITEM_ID)
            // A kind of item a later Notes adds: left out, not the whole search.
            val kind = when (type) {
                NotesContract.TYPE_NOTE -> ItemKind.Note; NotesContract.TYPE_TASK -> ItemKind.Task; NotesContract.TYPE_GROCERY -> ItemKind.Grocery
                else -> return@rows null
            }
            val title = r.str(NotesContract.Items.TITLE).orEmpty()
            val detail = r.str(NotesContract.Items.SNIPPET)?.takeIf { it.isNotBlank() } ?: r.str(NotesContract.Items.LIST_NAME)
            Result.Item(
                kind, "notes:$type:$id", title.ifBlank { detail.orEmpty() }, detail.takeIf { title.isNotBlank() },
                r.long(NotesContract.Items.UPDATED_AT).takeIf { it > 0 },
                intent = NotesContract.openIntent(type, id, pkg),
            )
        }
    }

    /**
     * The conversations the messages app keeps out of its list: Google Messages marks the ones
     * deleted (and archived) so, and leaves their texts in the phone's store. None when that can't
     * be read: search then shows every message rather than none.
     */
    private fun hiddenThreads(context: Context): List<Long> = runCatching {
        context.contentResolver.query(
            "content://mms-sms/conversations?simple=true".toUri(), arrayOf(Telephony.Threads._ID, Telephony.Threads.ARCHIVED),
            "${Telephony.Threads.ARCHIVED} = 1", null, null,
        )?.use { c -> buildList { while (c.moveToNext()) add(c.getLong(0)) } }
    }.getOrNull().orEmpty()

    /** The messages search looks in: the text or the number matching, not a draft, not in a [hidden] conversation. */
    internal fun messagesWhere(hidden: List<Long>): String {
        val match = "${Telephony.Sms.TYPE} != ${Telephony.Sms.MESSAGE_TYPE_DRAFT} AND (${Telephony.Sms.BODY} $LIKE OR ${Telephony.Sms.ADDRESS} $LIKE)"
        return if (hidden.isEmpty()) match else "$match AND ${Telephony.Sms.THREAD_ID} NOT IN (${hidden.joinToString(",")})"
    }

    private fun events(context: Context, q: String): List<Result.Item> {
        val now = System.currentTimeMillis()
        val b = CalendarContract.Instances.CONTENT_SEARCH_URI.buildUpon()
        ContentUris.appendId(b, now - 30L * 86_400_000)
        ContentUris.appendId(b, now + 365L * 86_400_000)
        b.appendPath(q)
        val proj = arrayOf(CalendarContract.Instances.EVENT_ID, CalendarContract.Instances.TITLE, CalendarContract.Instances.BEGIN, CalendarContract.Instances.END)
        // Coming events first, the nearest on top; then the past month.
        val all = context.contentResolver.query(b.build(), proj, null, null, "${CalendarContract.Instances.BEGIN} ASC").rows(50) { c ->
            val id = c.long(CalendarContract.Instances.EVENT_ID)
            val begin = c.long(CalendarContract.Instances.BEGIN)
            Result.Item(
                ItemKind.Event, "event:$id:$begin", c.str(CalendarContract.Instances.TITLE).orEmpty(), null, begin,
                intent = Intent(Intent.ACTION_VIEW, ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, id))
                    .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, begin)
                    .putExtra(CalendarContract.EXTRA_EVENT_END_TIME, c.long(CalendarContract.Instances.END)),
            )
        }
        val (coming, past) = all.partition { (it.time ?: 0) >= now - 3_600_000 }
        return (coming + past.reversed()).take(PER_SOURCE)
    }

    private fun messages(context: Context, q: String): List<Result.Item> {
        val proj = arrayOf(Telephony.Sms.ADDRESS, Telephony.Sms.BODY, Telephony.Sms.DATE)
        // What the messages app put away (its deleted and archived conversations): left out.
        val hidden = hiddenThreads(context)
        val c = context.contentResolver.query(
            Telephony.Sms.CONTENT_URI, proj, messagesWhere(hidden),
            arrayOf(like(q), like(q)), "${Telephony.Sms.DATE} DESC",
        )
        return c.rows(PER_SOURCE) { r ->
            val address = r.str(Telephony.Sms.ADDRESS) ?: return@rows null
            val body = r.str(Telephony.Sms.BODY).orEmpty()
            Result.Item(
                ItemKind.Message, "sms:$address:${r.long(Telephony.Sms.DATE)}", nameOf(context, address) ?: address,
                snippet(body, q), r.long(Telephony.Sms.DATE),
                intent = Intent(Intent.ACTION_SENDTO, ("smsto:" + Uri.encode(address)).toUri()),
            )
        }
    }

    private fun calls(context: Context, q: String): List<Result.Item> {
        val proj = arrayOf(CallLog.Calls.NUMBER, CallLog.Calls.CACHED_NAME, CallLog.Calls.TYPE, CallLog.Calls.DATE)
        val digits = q.filter { it.isDigit() }
        val (sel, args) = if (digits.length >= 3 && digits.length >= q.count { !it.isWhitespace() } - 1) {
            "${CallLog.Calls.NUMBER} $LIKE" to arrayOf(like(digits))
        } else "${CallLog.Calls.CACHED_NAME} $LIKE" to arrayOf(like(q))
        val c = context.contentResolver.query(CallLog.Calls.CONTENT_URI, proj, sel, args, "${CallLog.Calls.DATE} DESC")
        return c.rows(PER_SOURCE) { r ->
            val number = r.str(CallLog.Calls.NUMBER)?.takeIf { it.isNotBlank() } ?: return@rows null
            val missed = r.long(CallLog.Calls.TYPE).toInt() == CallLog.Calls.MISSED_TYPE
            Result.Item(
                if (missed) ItemKind.MissedCall else ItemKind.Call, "call:$number",
                r.str(CallLog.Calls.CACHED_NAME)?.takeIf { it.isNotBlank() } ?: number,
                number, r.long(CallLog.Calls.DATE),
                intent = Intent(Intent.ACTION_DIAL, ("tel:" + Uri.encode(number)).toUri()),
                phone = number,
            )
        }
    }

    internal fun notifications(q: String, hidden: Set<String>, active: List<Notifications.Entry> = Notifications.active.value): List<Result.Item> {
        val nq = Text.normalize(q)
        return active.asSequence()
            .filter { it.profileKey !in hidden && Text.normalize(it.title + " " + it.text).contains(nq) }
            .take(PER_SOURCE)
            .map { Result.Item(ItemKind.Notification, "notif:" + it.key, it.title, it.text, it.time, pending = it.contentIntent, app = it.app) }
            .toList()
    }

    private fun files(context: Context, q: String): List<Result.Item> {
        val proj = arrayOf(
            MediaStore.Files.FileColumns._ID, MediaStore.Files.FileColumns.DISPLAY_NAME, MediaStore.Files.FileColumns.MIME_TYPE,
            MediaStore.Files.FileColumns.DATE_MODIFIED, MediaStore.Files.FileColumns.MEDIA_TYPE,
        )
        val c = context.contentResolver.query(
            MediaStore.Files.getContentUri("external"), proj, "${MediaStore.Files.FileColumns.DISPLAY_NAME} $LIKE",
            arrayOf(like(q)), "${MediaStore.Files.FileColumns.DATE_MODIFIED} DESC",
        )
        return c.rows(PER_SOURCE) { r ->
            val id = r.long(MediaStore.Files.FileColumns._ID)
            val mime = r.str(MediaStore.Files.FileColumns.MIME_TYPE) ?: "*/*"
            val (kind, base) = when (r.long(MediaStore.Files.FileColumns.MEDIA_TYPE).toInt()) {
                MediaStore.Files.FileColumns.MEDIA_TYPE_IMAGE -> ItemKind.Image to MediaStore.Images.Media.EXTERNAL_CONTENT_URI
                MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO -> ItemKind.Video to MediaStore.Video.Media.EXTERNAL_CONTENT_URI
                MediaStore.Files.FileColumns.MEDIA_TYPE_AUDIO -> ItemKind.Audio to MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
                else -> ItemKind.File to MediaStore.Files.getContentUri("external")
            }
            val uri = ContentUris.withAppendedId(base, id)
            Result.Item(
                kind, "file:$id", r.str(MediaStore.Files.FileColumns.DISPLAY_NAME).orEmpty(), null,
                r.long(MediaStore.Files.FileColumns.DATE_MODIFIED) * 1000,
                intent = Intent(Intent.ACTION_VIEW).setDataAndType(uri, mime).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),
                photo = uri.takeIf { kind == ItemKind.Image || kind == ItemKind.Video },
            )
        }
    }

    /** The contact's name for a number, when contacts may be read. */
    private fun nameOf(context: Context, number: String): String? {
        if (!granted(context, Manifest.permission.READ_CONTACTS)) return null
        val uri = Uri.withAppendedPath(ContactsContract.PhoneLookup.CONTENT_FILTER_URI, Uri.encode(number))
        return runCatching {
            context.contentResolver.query(uri, arrayOf(ContactsContract.PhoneLookup.DISPLAY_NAME), null, null, null)
                ?.use { if (it.moveToFirst()) it.getString(0) else null }
        }.getOrNull()
    }

    /** The words around the first match: "…see you at the station at 6…". */
    fun snippet(body: String, q: String): String {
        val flat = body.replace(Regex("\\s+"), " ").trim()
        val at = flat.indexOf(q, ignoreCase = true)
        if (at < 40) return flat
        val start = flat.lastIndexOf(' ', at - 20).coerceAtLeast(0)
        return "…" + flat.substring(start).trimStart()
    }
}

/** Opens a content result: its intent, or the notification's own action. */
fun Result.Item.launch(context: Context, options: android.os.Bundle?): Boolean {
    pending?.let { return runCatching { it.send(context, 0, null, null, null, null, options); true }.getOrDefault(false) }
    val i = intent ?: return false
    return runCatching { context.startActivity(Intent(i).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); true }.getOrDefault(false)
}

/** The apps hidden by hand, by package and profile: a hidden work copy doesn't hide the personal one. */
internal fun hiddenPackages(prefs: Map<String, app.untitledlauncher.data.AppPrefs>): Set<String> =
    prefs.filterValues { it.visibility == app.untitledlauncher.data.Visibility.Hidden }.keys.mapTo(HashSet(), ::profileKeyOf)

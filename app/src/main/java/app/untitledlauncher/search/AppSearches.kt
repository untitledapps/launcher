package app.untitledlauncher.search

import android.app.SearchManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.core.net.toUri

/**
 * How an app takes a search from outside. Declaring one isn't enough: some keep it to themselves
 * (Google Calendar), some open and forget the words (YouTube), so a few are given their own link,
 * and the others are offered only if another app may really open them.
 */
object AppSearches {
    /** Tried and never showing the words: Chrome asks which browser, the gallery closes at once. */
    private val refusing = setOf("com.android.chrome", "com.oneplus.gallery")

    /** The app's own search page as a link, for those that have one. */
    private fun link(pkg: String, query: String): String? {
        val q = Uri.encode(query)
        return when {
            // YouTube and its rebuilds; YouTube Music is another app.
            pkg.endsWith(".youtube") -> "https://www.youtube.com/results?search_query=$q"
            pkg == "com.reddit.frontpage" -> "https://www.reddit.com/search/?q=$q"
            pkg == "com.android.vending" -> "market://search?q=$q"
            // Its search intent plays the first hit.
            pkg == "com.spotify.music" -> "spotify:search:$q"
            else -> null
        }
    }

    private fun asks(query: String): List<Intent> = listOf(
        Intent(Intent.ACTION_SEARCH).putExtra(SearchManager.QUERY, query),
        // Map apps search places from a geo link.
        Intent(Intent.ACTION_VIEW, "geo:0,0?q=${Uri.encode(query)}".toUri()),
        Intent(MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH).putExtra(SearchManager.QUERY, query),
    )

    /** What to start, best first, for [pkg] to look for [query]; empty: it can't be asked from here. */
    fun intents(context: Context, pkg: String, query: String): List<Intent> {
        if (pkg in refusing) return emptyList()
        val (search, place, song) = asks(query).map { opened(context, it, pkg) }
        // Places and songs both: it takes anything handed around (App Manager), it searches nothing.
        if (place != null && song != null) return emptyList()
        val own = link(pkg, query)?.let { opened(context, Intent(Intent.ACTION_VIEW, it.toUri()), pkg) }
        return listOfNotNull(own, search, place, song)
    }

    /** Of [packages], those that can be asked. */
    fun among(context: Context, packages: Set<String>): Set<String> = packages.filterTo(HashSet()) { intents(context, it, "x").isNotEmpty() }

    /** [intent] aimed at the one screen of [pkg] that answers it: two of them, and Android would ask which. */
    private fun opened(context: Context, intent: Intent, pkg: String): Intent? {
        val i = Intent(intent).setPackage(pkg)
        // Those a plain start would find first; then the others (AliExpress), which only their name opens.
        val open = query(context, i, PackageManager.MATCH_DEFAULT_ONLY).firstOrNull { it.canOpen(context) }
            ?: query(context, i, 0).firstOrNull { it.canOpen(context) } ?: return null
        return i.setComponent(ComponentName(open.activityInfo.packageName, open.activityInfo.name))
    }

    private fun query(context: Context, i: Intent, flags: Int): List<ResolveInfo> = runCatching {
        if (Build.VERSION.SDK_INT >= 33) context.packageManager.queryIntentActivities(i, PackageManager.ResolveInfoFlags.of(flags.toLong()))
        else @Suppress("DEPRECATION") context.packageManager.queryIntentActivities(i, flags)
    }.getOrDefault(emptyList())

    /** Whether another app may start it: some are for their own app, or behind a permission. */
    private fun ResolveInfo.canOpen(context: Context): Boolean {
        val a = activityInfo ?: return false
        return a.exported && (a.permission == null || context.checkSelfPermission(a.permission) == PackageManager.PERMISSION_GRANTED)
    }
}

package app.untitledlauncher.system

import android.annotation.SuppressLint
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Resources
import android.graphics.drawable.Drawable
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory

/**
 * Icon packs in the common format most packs follow: an `appfilter.xml` mapping each app's
 * component to one of the pack's drawables. Lawnicons is one of them, with monochrome icons
 * that take the theme's colors.
 */
object IconPacks {
    data class Pack(val pkg: String, val label: String)

    const val LAWNICONS = "app.lawnchair.lawnicons"
    private val actions = listOf(
        "org.adw.launcher.THEMES", "com.novalauncher.THEME", "org.adw.ActivityStarter.THEMES",
        "com.gau.go.launcherex.theme", "com.dlto.atom.launcher.THEME", "app.lawnchair.icons.THEMED_ICON",
    )

    /** Packs whose icons are single-color shapes, drawn in the theme's colors. */
    fun isMonochrome(pkg: String) = pkg == LAWNICONS || pkg.startsWith("$LAWNICONS.")

    fun installed(context: Context): List<Pack> {
        val pm = context.packageManager
        return actions.flatMap { a -> runCatching { pm.queryIntentActivities(Intent(a), 0) }.getOrDefault(emptyList()) }
            .map { it.activityInfo.packageName to it.loadLabel(pm).toString() }
            .distinctBy { it.first }
            .map { Pack(it.first, it.second) }
            .sortedBy { it.label.lowercase() }
    }

    private class Filter(val res: Resources, val byComponent: Map<String, String>, val byPackage: Map<String, String>)

    private val filters = HashMap<String, Filter?>()

    /** The pack's icon for [component], or null if the pack has none for it. */
    @SuppressLint("DiscouragedApi") // Packs name their icons in XML; there is no other way to find them.
    fun icon(context: Context, pack: String, component: ComponentName, density: Int): Drawable? {
        // The pack's map is read outside the lock: icons of packs already read don't wait for it.
        val f = filter(context, pack) ?: return null
        val name = f.byComponent[component.packageName + "/" + component.className] ?: f.byPackage[component.packageName] ?: return null
        val id = f.res.getIdentifier(name, "drawable", pack).takeIf { it != 0 } ?: return null
        return runCatching { f.res.getDrawableForDensity(id, density, null) }.getOrNull()
    }

    private val loading = Any()

    /** Read once, however many icons ask for it at the same time. */
    private fun filter(context: Context, pack: String): Filter? {
        synchronized(filters) { if (pack in filters) return filters[pack] }
        synchronized(loading) {
            synchronized(filters) { if (pack in filters) return filters[pack] }
            return load(context, pack).also { synchronized(filters) { filters[pack] = it } }
        }
    }

    fun forget() = synchronized(filters) { filters.clear() }

    @SuppressLint("DiscouragedApi")
    private fun load(context: Context, pack: String): Filter? = runCatching {
        val res = context.packageManager.getResourcesForApplication(pack)
        val xmlId = res.getIdentifier("appfilter", "xml", pack)
        // Both closed once read, whichever way the pack keeps its map.
        val stream = if (xmlId != 0) null else res.assets.open("appfilter.xml")
        val parser: XmlPullParser = if (xmlId != 0) res.getXml(xmlId) else {
            XmlPullParserFactory.newInstance().newPullParser().apply { setInput(stream, "UTF-8") }
        }
        try {
        val byComponent = HashMap<String, String>()
        val byPackage = HashMap<String, String>()
        while (parser.next() != XmlPullParser.END_DOCUMENT) {
            if (parser.eventType != XmlPullParser.START_TAG || parser.name != "item") continue
            val comp = parser.getAttributeValue(null, "component") ?: continue
            val drawable = parser.getAttributeValue(null, "drawable") ?: continue
            // "ComponentInfo{com.app/com.app.Main}", sometimes "…/.Main".
            val inner = comp.substringAfter('{', "").substringBefore('}', "")
            val pkg = inner.substringBefore('/', "")
            var cls = inner.substringAfter('/', "")
            if (pkg.isEmpty() || cls.isEmpty()) continue
            if (cls.startsWith(".")) cls = pkg + cls
            byComponent.putIfAbsent("$pkg/$cls", drawable)
            byPackage.putIfAbsent(pkg, drawable)
        }
        Filter(res, byComponent, byPackage)
        } finally {
            (parser as? android.content.res.XmlResourceParser)?.close()
            stream?.close()
        }
    }.getOrNull()
}

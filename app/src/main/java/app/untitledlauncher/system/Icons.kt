package app.untitledlauncher.system

import android.content.Context
import android.content.pm.LauncherApps
import android.graphics.Bitmap
import androidx.core.graphics.createBitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.PorterDuffXfermode
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import app.untitledlauncher.data.IconShape
import app.untitledlauncher.data.IconStyle
import app.untitledlauncher.search.AppEntry
import app.untitledlauncher.search.WORK
import app.untitledlauncher.search.atWork

/** How an icon is drawn: everything that changes its pixels, so it is also the cache key. */
data class IconLook(val style: IconStyle, val shape: IconShape, val sizePx: Int, val background: Int, val foreground: Int, val pack: String? = null)

/** Room left around an old-style icon set on a plate: about what Android leaves itself. */
internal const val LEGACY_MARGIN = 0.16f

/**
 * Whether an old-style icon's drawing reaches its edges and its corners, like a full square:
 * opaque in the middle of each edge and near each corner. A round icon, or one drawn with room
 * around it, does not.
 */
internal fun fillsSquare(b: Bitmap): Boolean {
    val w = b.width - 1
    val h = b.height - 1
    fun solid(fx: Float, fy: Float) = android.graphics.Color.alpha(b.getPixel((w * fx).toInt(), (h * fy).toInt())) > 200
    val edges = listOf(0.5f to 0.04f, 0.5f to 0.96f, 0.04f to 0.5f, 0.96f to 0.5f)
    val corners = listOf(0.12f to 0.12f, 0.88f to 0.12f, 0.12f to 0.88f, 0.88f to 0.88f)
    return (edges + corners).all { (x, y) -> solid(x, y) }
}

/**
 * Icons as drawn, kept as files under [dir] so a launcher started again needn't draw them all:
 * each named by its app and its key, and read back only for the same app version.
 */
internal class IconDisk(private val dir: java.io.File, private val limit: Long = DISK_LIMIT) {
    private fun file(pkg: String, key: String) = java.io.File(dir, pkg + "_" + Integer.toHexString(key.hashCode()) + ".png")

    /** Goes up at each clear: an icon drawn before it isn't written after it. */
    @Volatile var generation = 0
        private set
    private val writes = java.util.concurrent.atomic.AtomicInteger()

    fun read(pkg: String, key: String, version: String): ImageBitmap? = runCatching {
        val f = file(pkg, key)
        if (!f.exists()) return null
        java.io.DataInputStream(f.inputStream().buffered()).use { input ->
            if (input.readUTF() != key || input.readUTF() != version) return null
            android.graphics.BitmapFactory.decodeStream(input)?.asImageBitmap()
        }
    }.getOrNull()

    /** Writes the icon, unless the disk was cleared since [since] (a [generation]). */
    fun write(pkg: String, key: String, version: String, bitmap: ImageBitmap, since: Int = generation) {
        if (since != generation) return
        // Its own temporary file: two threads drawing the same icon don't write into one.
        val tmp = java.io.File(dir, file(pkg, key).name + "." + Thread.currentThread().id + ".tmp")
        runCatching {
            dir.mkdirs()
            java.io.DataOutputStream(tmp.outputStream().buffered()).use { out ->
                out.writeUTF(key)
                out.writeUTF(version)
                bitmap.asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            if (since != generation || !tmp.renameTo(file(pkg, key))) tmp.delete()
        }.onFailure { tmp.delete() }
        if (writes.incrementAndGet() % 32 == 0) trim()
    }

    /**
     * Kept under its [limit]: the icons written longest ago go first (yesterday's icon of the
     * day, an app's old sizes, apps gone).
     */
    fun trim() {
        val files = dir.listFiles { f -> f.name.endsWith(".png") } ?: return
        var total = files.sumOf { it.length() }
        if (total <= limit) return
        for (f in files.sortedBy { it.lastModified() }) {
            if (total <= limit * 3 / 4) break
            total -= f.length()
            f.delete()
        }
    }

    fun forget(pkg: String) { dir.listFiles { f -> f.name.startsWith(pkg + "_") }?.forEach { it.delete() } }

    fun clear() { generation++; dir.listFiles()?.forEach { it.delete() } }
}

/** How much the icons kept on disk may take. */
internal const val DISK_LIMIT = 16L * 1024 * 1024

/** The meta-data naming an app's icons, one per day of the month. */
internal const val DAILY_ICONS = "com.google.android.calendar.dynamic_icons"

/** Which of [count] daily icons is today's (the first is the 1st). */
internal fun dailyIndex(dayOfMonth: Int, count: Int): Int = (dayOfMonth - 1).coerceIn(0, (count - 1).coerceAtLeast(0))

/** A cache key that changes with the day, for icons of the day. */
internal fun dailyKey(base: String, daily: Boolean, dayOfMonth: Int) = if (daily) "$base|day$dayOfMonth" else base

private fun dayOfMonth() = java.util.Calendar.getInstance()[java.util.Calendar.DAY_OF_MONTH]

/**
 * App icons, drawn once per look into a bitmap and kept in memory (a few MB for hundreds of
 * apps), so scrolling and typing never decode an icon twice.
 */
class IconCache(private val context: Context) {
    private val launcherApps = context.getSystemService(LauncherApps::class.java)
    private val cache = object : LruCache<String, ImageBitmap>(24 * 1024 * 1024) {
        override fun sizeOf(key: String, value: ImageBitmap) = value.width * value.height * 4
    }

    fun cached(app: AppEntry, look: IconLook): ImageBitmap? = cache.get(key(app, look))

    /**
     * Apps that ship one icon per day of the month (Google Calendar, and those that copy it):
     * the array of them, 0 for none. Looked up once per app, off the main thread.
     */
    private val dailyIcons = java.util.concurrent.ConcurrentHashMap<String, Int>()

    private fun dailyIconsOf(app: AppEntry): Int = dailyIcons.getOrPut(app.key) {
        val pm = context.packageManager
        val flags = android.content.pm.PackageManager.GET_META_DATA
        val meta = runCatching { pm.getActivityInfo(app.component, flags).metaData }.getOrNull()
            ?.takeIf { it.containsKey(DAILY_ICONS) }
            ?: runCatching { pm.getApplicationInfo(app.packageName, flags).metaData }.getOrNull()
        meta?.getInt(DAILY_ICONS, 0) ?: 0
    }

    /** Today's icon from [app]'s own set, as the app drew it; null if it can't be read. */
    private fun dailyIcon(app: AppEntry, array: Int, density: Int): Drawable? = runCatching {
        val res = context.packageManager.getResourcesForApplication(app.packageName)
        val list = res.obtainTypedArray(array)
        try {
            val id = list.getResourceId(dailyIndex(dayOfMonth(), list.length()), 0)
            if (id == 0) null else res.getDrawableForDensity(id, density, null)
        } finally { list.recycle() }
    }.getOrNull()

    /** Draws the icon (call off the main thread). */
    fun load(app: AppEntry, look: IconLook): ImageBitmap? {
        if (look.pack == null && look.style == IconStyle.Original) dailyIconsOf(app)
        val key = key(app, look)
        cache.get(key)?.let { return it }
        // Kept on disk too: after the system closed the app, icons show at once, not drawn
        // again. Looked for first, before anything is asked of the system.
        val since = disk.generation
        val version = "${if (app.work) updatedAtWork(app) else updatedAt(app.packageName)}-${look.pack?.let(::updatedAt) ?: 0}"
        disk.read(app.packageName, key, version)?.let { cache.put(key, it); return it }
        val info = runCatching { launcherApps.getActivityList(app.packageName, app.user).firstOrNull { it.componentName == app.component } }.getOrNull()
            ?: return null
        val density = context.resources.displayMetrics.densityDpi
        val packed = look.pack?.let { IconPacks.icon(context, it, app.component, density) }
        // The app's own icon of the day, in its own colors: only where icons keep theirs.
        val daily = if (packed == null && look.style == IconStyle.Original) dailyIconsOf(app).takeIf { it != 0 }?.let { dailyIcon(app, it, density) } else null
        // An app's or a pack's own drawing may fail: no icon then, home goes on.
        // Its own copy (mutate): several are drawn at once, and an icon two apps share kept one state for both.
        val bitmap = runCatching {
            if (packed != null) renderPack(packed.mutate(), look) else render((daily ?: info.getIcon(density)).mutate(), look)
        }.getOrNull()?.asImageBitmap() ?: return null
        cache.put(key, bitmap)
        disk.write(app.packageName, key, version, bitmap, since)
        return bitmap
    }

    private val disk = IconDisk(java.io.File(context.cacheDir, "icons"))
    /** Clearing and forgetting files, away from the main thread. */
    private val diskWork = java.util.concurrent.Executors.newSingleThreadExecutor()

    /** When each app was last updated: asked of the system once per app, until it changes. */
    private val updated = java.util.concurrent.ConcurrentHashMap<String, Long>()

    private fun updatedAt(pkg: String): Long = updated.getOrPut(pkg) {
        runCatching { context.packageManager.getPackageInfo(pkg, 0).lastUpdateTime }.getOrDefault(0L)
    }

    /** An app only in the work profile isn't known to this one: where its file is changes with each update. */
    private fun updatedAtWork(app: AppEntry): Long = updated.getOrPut(app.profileKey) {
        runCatching { launcherApps.getApplicationInfo(app.packageName, 0, app.user)?.sourceDir.hashCode().toLong() }.getOrDefault(0L)
    }

    /** Memory is short: icons on screen are drawn again from disk when needed. */
    fun trimMemory(all: Boolean) { if (all) cache.evictAll() else cache.trimToSize(cache.maxSize() / 2) }

    fun cachedShortcut(info: android.content.pm.ShortcutInfo, look: IconLook): ImageBitmap? = cache.get(shortcutKey(info, look))

    /** A shortcut's icon, drawn like the apps' (call off the main thread). */
    fun loadShortcut(info: android.content.pm.ShortcutInfo, look: IconLook): ImageBitmap? {
        val key = shortcutKey(info, look)
        cache.get(key)?.let { return it }
        val density = context.resources.displayMetrics.densityDpi
        val d = runCatching { launcherApps.getShortcutIconDrawable(info, density) }.getOrNull() ?: return null
        // Shortcuts are often people's photos: they keep their own colors, only the shape is the launcher's.
        val bitmap = runCatching { render(d, look.copy(style = IconStyle.Original, pack = null)) }.getOrNull()?.asImageBitmap() ?: return null
        cache.put(key, bitmap)
        return bitmap
    }

    private fun shortcutKey(info: android.content.pm.ShortcutInfo, look: IconLook) = "sc:${info.`package`}/${info.id}${if (info.atWork) WORK else ""}|$look"

    fun clear() {
        cache.evictAll()
        updated.clear()
        diskWork.execute { disk.clear() }
        IconPacks.forget()
    }

    /** [pkg] was updated: its icons are drawn again; an icon pack's whole map is read again too. */
    fun forget(pkg: String) {
        cache.snapshot().keys.filter { it.startsWith("$pkg/") || it.startsWith("sc:$pkg/") }.forEach { cache.remove(it) }
        updated.remove(pkg); updated.remove(pkg + WORK)
        dailyIcons.keys.removeIf { it.startsWith("$pkg/") }
        diskWork.execute { disk.forget(pkg) }
        IconPacks.forget()
    }

    /**
     * An icon pack's icon: as drawn by the pack, which chose its own shape; a monochrome pack
     * (Lawnicons) is tinted on the theme's plate and cut to the chosen shape, like themed icons.
     */
    private fun renderPack(d: Drawable, look: IconLook): Bitmap {
        if (d is AdaptiveIconDrawable) return render(d, look)
        val s = look.sizePx
        val bmp = createBitmap(s, s)
        val c = Canvas(bmp)
        if (look.pack != null && IconPacks.isMonochrome(look.pack)) {
            c.drawColor(look.background)
            val m = (s * 0.2f).toInt()
            d.setBounds(m, m, s - m, s - m)
            d.colorFilter = PorterDuffColorFilter(look.foreground, PorterDuff.Mode.SRC_IN)
            d.draw(c)
            c.drawPath(shapePath(look.shape, s.toFloat()).apply { fillType = Path.FillType.INVERSE_WINDING }, clear)
        } else {
            d.setBounds(0, 0, s, s)
            d.draw(c)
        }
        return bmp
    }

    /** An icon of the day is kept under the day: tomorrow's is drawn anew. */
    private fun key(app: AppEntry, look: IconLook): String {
        val daily = look.pack == null && look.style == IconStyle.Original && (dailyIcons[app.key] ?: 0) != 0
        // The calendar is only asked for the day by icons of the day.
        return dailyKey("${app.key}|$look", daily, if (daily) dayOfMonth() else 0)
    }

    internal fun render(d: Drawable, look: IconLook): Bitmap {
        val s = look.sizePx
        val bmp = createBitmap(s, s)
        val c = Canvas(bmp)
        if (d is AdaptiveIconDrawable) {
            // Adaptive layers reach a quarter of the size past each edge of the visible part.
            val inset = s / 4
            val mono = if (look.style == IconStyle.Themed && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) d.monochrome else null
            val fromGrey = if (mono == null && look.style == IconStyle.Themed) adaptiveMark(d, s, inset, look) else null
            if (mono != null) {
                c.drawColor(look.background)
                mono.setBounds(-inset, -inset, s + inset, s + inset)
                mono.colorFilter = PorterDuffColorFilter(look.foreground, PorterDuff.Mode.SRC_IN)
                mono.draw(c)
            } else if (fromGrey != null) {
                c.drawColor(look.background)
                c.drawBitmap(fromGrey, 0f, 0f, null)
            } else {
                d.background?.let { it.setBounds(-inset, -inset, s + inset, s + inset); it.draw(c) }
                d.foreground?.let { it.setBounds(-inset, -inset, s + inset, s + inset); it.draw(c) }
            }
        } else if (look.style == IconStyle.Themed) {
            // An old-style icon in a themed set: its drawing, found and set on the theme's plate.
            c.drawColor(look.background)
            val whole = createBitmap(s, s)
            d.setBounds(0, 0, s, s)
            d.draw(Canvas(whole))
            c.drawBitmap(themedMark(whole, look.foreground, look.background), 0f, 0f, null)
        } else {
            // An old-style icon keeps its drawing: when it fills its square, cut to the shape like
            // the others; else (round, or with room around it) set on a white plate, a little
            // smaller, then cut. Drawn as is, it ignored the shape chosen.
            val whole = createBitmap(s, s)
            d.setBounds(0, 0, s, s)
            d.draw(Canvas(whole))
            if (fillsSquare(whole)) c.drawBitmap(whole, 0f, 0f, null)
            else {
                c.drawColor(android.graphics.Color.WHITE)
                val m = (s * LEGACY_MARGIN).toInt()
                d.setBounds(m, m, s - m, s - m)
                d.draw(c)
            }
        }
        // Cut the shape out with soft edges (a clip would leave them jagged).
        val outside = shapePath(look.shape, s.toFloat()).apply { fillType = Path.FillType.INVERSE_WINDING }
        c.drawPath(outside, clear)
        return bmp
    }

    /** A themed icon for an adaptive icon without one: the whole icon, drawn, then read by [themedMark]. */
    private fun adaptiveMark(d: AdaptiveIconDrawable, s: Int, inset: Int, look: IconLook): Bitmap {
        val whole = createBitmap(s, s)
        val wc = Canvas(whole)
        d.background?.let { it.setBounds(-inset, -inset, s + inset, s + inset); it.draw(wc) }
        d.foreground?.let { it.setBounds(-inset, -inset, s + inset, s + inset); it.draw(wc) }
        return themedMark(whole, look.foreground, look.background)
    }

    companion object {
        private fun lum(p: Int) = (0.299f * ((p shr 16) and 0xFF) + 0.587f * ((p shr 8) and 0xFF) + 0.114f * (p and 0xFF)) / 255f

        /**
         * How different two colors look, 0 to 1: the "redmean" weighting of RGB, close to what the
         * eye sees and cheap enough for every pixel. Hue counts, not only lightness: a red logo on
         * yellow stands out as much as a black one on white.
         */
        private fun distance(a: Int, b: Int): Float {
            val r1 = (a shr 16) and 0xFF; val g1 = (a shr 8) and 0xFF; val b1 = a and 0xFF
            val r2 = (b shr 16) and 0xFF; val g2 = (b shr 8) and 0xFF; val b2 = b and 0xFF
            val rm = (r1 + r2) / 2f
            val dr = (r1 - r2).toFloat(); val dg = (g1 - g2).toFloat(); val db = (b1 - b2).toFloat()
            val d = kotlin.math.sqrt((2f + rm / 256f) * dr * dr + 4f * dg * dg + (2f + (255f - rm) / 256f) * db * db)
            return (d / 765f).coerceIn(0f, 1f)
        }

        /**
         * The plate's color: the one most opaque pixels share near the icon's edge (a ring inside
         * the visible circle), where the drawing rarely reaches; over the whole icon when that ring
         * is see-through. Averaged within its bucket.
         */
        private fun plateColor(px: IntArray, w: Int, h: Int): Int {
            val cx = w / 2f; val cy = h / 2f
            val inner = 0.36f * w; val outer = 0.46f * w
            val ring = ArrayList<Int>()
            for (y in 0 until h) for (x in 0 until w) {
                val d = kotlin.math.hypot(x - cx, y - cy)
                val p = px[y * w + x]
                if (d in inner..outer && (p ushr 24) > 200) ring += p
            }
            return dominant(if (ring.size > w) ring.toIntArray() else px)
        }

        private fun dominant(px: IntArray): Int {
            val counts = IntArray(4096)
            for (p in px) if ((p ushr 24) > 200) counts[((p shr 12) and 0xF00) or ((p shr 8) and 0xF0) or ((p shr 4) and 0xF)]++
            val top = counts.indices.maxBy { counts[it] }
            var r = 0L; var g = 0L; var b = 0L; var n = 0L
            for (p in px) {
                if ((p ushr 24) <= 200) continue
                if ((((p shr 12) and 0xF00) or ((p shr 8) and 0xF0) or ((p shr 4) and 0xF)) != top) continue
                r += (p shr 16) and 0xFF; g += (p shr 8) and 0xFF; b += p and 0xFF; n++
            }
            if (n == 0L) return 0xFFFFFFFF.toInt()
            return (0xFF shl 24) or ((r / n).toInt() shl 16) or ((g / n).toInt() shl 8) or (b / n).toInt()
        }

        /** 0 below [lo], 1 above [hi], smooth in between: a crisp edge, still antialiased. */
        private fun step(x: Float, lo: Float, hi: Float): Float {
            val t = ((x - lo) / (hi - lo)).coerceIn(0f, 1f)
            return t * t * (3 - 2 * t)
        }

        /**
         * The value splitting [values] (0 to 1) best in two groups (Otsu's method), and how well
         * it does, 0 to 1: near 1, two clear groups (a drawing on a plate); low, a spread of
         * tones (a picture).
         */
        private fun split(values: FloatArray, count: Int): Pair<Float, Float> {
            if (count == 0) return 0.5f to 0f
            val bins = 64
            val hist = IntArray(bins)
            var sum = 0.0
            for (k in 0 until count) { val b = (values[k] * (bins - 1)).toInt().coerceIn(0, bins - 1); hist[b]++; sum += b }
            val mean = sum / count
            var total = 0.0
            for (b in 0 until bins) total += hist[b] * (b - mean) * (b - mean)
            var wB = 0; var sumB = 0.0; var best = 0.0; var at = 0
            for (b in 0 until bins) {
                wB += hist[b]; if (wB == 0) continue
                val wF = count - wB; if (wF == 0) break
                sumB += b * hist[b].toDouble()
                val mB = sumB / wB; val mF = (sum - sumB) / wF
                val between = wB.toDouble() * wF * (mB - mF) * (mB - mF) / count
                if (between > best) { best = between; at = b }
            }
            return (at + 0.5f) / (bins - 1) to (if (total > 0) (best / total).toFloat() else 0f)
        }

        /**
         * A themed icon drawn from any icon, for apps that ship no monochrome one, the size of the
         * icon. The icon's own plate (with its shades and shadows) goes; what stands out from it,
         * the drawing, comes out in [ink] with crisp edges: what's split clearly from the plate
         * by color, inner parts in another lightness cut out (a lens, a screen), crumbs dropped.
         * The drawing is then set at one size, whatever room it took in its icon. A picture
         * (no drawing to split from a plate) is kept whole, in two tones of the theme, lightness
         * for lightness: dark stays dark, never inverted.
         */
        fun themedMark(src: Bitmap, ink: Int, ground: Int): Bitmap {
            val w = src.width; val h = src.height
            val px = IntArray(w * h)
            src.getPixels(px, 0, w, 0, 0, w, h)
            val plate = plateColor(px, w, h)
            val dist = FloatArray(px.size)
            val seen = FloatArray(px.size)
            var n = 0
            val buckets = IntArray(4096)
            for (i in px.indices) {
                val p = px[i]
                dist[i] = distance(p, plate)
                if ((p ushr 24) > 128) {
                    seen[n++] = dist[i]
                    buckets[((p shr 12) and 0xF00) or ((p shr 8) and 0xF0) or ((p shr 4) and 0xF)]++
                }
            }
            if (n == 0) return src
            val (cut, clear) = split(seen, n)
            val colors = buckets.count { it > n * 0.004f }
            if (clear < 0.72f && colors >= 30) return duotone(px, w, h, ink, ground)
            // Not too low: a plate shaded from light to dark would come out as part of the drawing.
            val t = cut.coerceIn(0.16f, 0.5f)
            // Smoothed over its neighbours first: on a grainy or shaded plate the edge would come out jagged.
            val soft = FloatArray(px.size)
            for (y in 0 until h) for (x in 0 until w) {
                var sum = 0f; var m = 0
                for (dy in -1..1) for (dx in -1..1) {
                    val xx = x + dx; val yy = y + dy
                    if (xx in 0 until w && yy in 0 until h) { sum += dist[yy * w + xx]; m++ }
                }
                soft[y * w + x] = sum / m
            }
            val k = FloatArray(px.size)
            for (i in px.indices) k[i] = ((px[i] ushr 24) / 255f) * step(soft[i], t - 0.025f, t + 0.025f)
            // The drawing's own color, taken on its outer part (what draws its outline: a gear's
            // teeth, not the shade inside); parts far from it in lightness (and nearer the plate)
            // are cut out.
            val cx = (w - 1) / 2f; val cy = (h - 1) / 2f
            val far = FloatArray(px.size) { if (k[it] > 0.5f) { val dx = it % w - cx; val dy = it / w - cy; dx * dx + dy * dy } else -1f }
            val ring = far.filter { it >= 0f }.sorted().let { if (it.isEmpty()) 0f else it[(it.size * 0.7f).toInt().coerceAtMost(it.size - 1)] }
            val outer = dominant(IntArray(px.size) { if (far[it] >= ring) px[it] else 0 })
            val most = dominant(IntArray(px.size) { if (k[it] > 0.5f) px[it] else 0 })
            // Unless the outer color is a mere outline around the drawing: then the drawing is what it holds.
            var near = 0; var all = 0
            for (i in px.indices) if (k[i] > 0.5f) { all++; if (distance(px[i], outer) < distance(px[i], most)) near++ }
            val mark = if (outer == most || near >= all * 0.35f) outer else most
            val markLum = lum(mark)
            for (i in px.indices) {
                if (k[i] < 0.5f) continue
                val p = px[i]
                val apart = kotlin.math.abs(lum(p) - markLum)
                if (apart > 0.35f && distance(p, plate) < distance(p, mark)) k[i] *= 1f - step(apart, 0.35f, 0.45f)
            }
            dropCrumbs(k, w, h, px)
            // Its bounds, then set at one size in the middle.
            var x0 = w; var y0 = h; var x1 = -1; var y1 = -1
            for (y in 0 until h) for (x in 0 until w) if (k[y * w + x] > 0.3f) { if (x < x0) x0 = x; if (x > x1) x1 = x; if (y < y0) y0 = y; if (y > y1) y1 = y }
            if (x1 < 0) return duotone(px, w, h, ink, ground)
            val rgb = ink and 0xFFFFFF
            val drawn = IntArray(px.size) { ((k[it] * 255).toInt().coerceIn(0, 255) shl 24) or rgb }
            val crop = createBitmap(x1 - x0 + 1, y1 - y0 + 1)
            crop.setPixels(drawn, y0 * w + x0, w, 0, 0, crop.width, crop.height)
            val scale = MARK_SIZE * w / maxOf(crop.width, crop.height)
            val out = createBitmap(w, h)
            val dw = crop.width * scale; val dh = crop.height * scale
            Canvas(out).drawBitmap(crop, null, android.graphics.RectF((w - dw) / 2, (h - dh) / 2, (w + dw) / 2, (h + dh) / 2), Paint(Paint.FILTER_BITMAP_FLAG))
            return out
        }

        /** How big a drawing found in an icon is set, its longer side, for the icon's size. */
        private const val MARK_SIZE = 0.6f

        /** Bits of the drawing too small to mean anything (specks, sparkles) go. */
        private fun dropCrumbs(k: FloatArray, w: Int, h: Int, px: IntArray) {
            val label = IntArray(k.size) { -1 }
            val sizes = ArrayList<Int>()
            val plate = ArrayList<Boolean>()
            val boxes = ArrayList<IntArray>()
            val stack = IntArray(k.size)
            var total = 0
            for (start in k.indices) {
                if (k[start] <= 0.5f || label[start] >= 0) continue
                val id = sizes.size
                var top = 0; stack[top++] = start; label[start] = id
                var size = 0
                var edge = 0
                val box = intArrayOf(w, h, -1, -1)
                while (top > 0) {
                    val i = stack[--top]; size++
                    val x = i % w; val y = i / w
                    if (x < box[0]) box[0] = x; if (y < box[1]) box[1] = y; if (x > box[2]) box[2] = x; if (y > box[3]) box[3] = y
                    // At the icon's own edge (its outline, or the bitmap's): a piece of its plate.
                    if (x == 0 || y == 0 || x == w - 1 || y == h - 1 ||
                        (px[i - 1] ushr 24) < 128 || (px[i + 1] ushr 24) < 128 || (px[i - w] ushr 24) < 128 || (px[i + w] ushr 24) < 128) edge++
                    if (x > 0 && k[i - 1] > 0.5f && label[i - 1] < 0) { label[i - 1] = id; stack[top++] = i - 1 }
                    if (x < w - 1 && k[i + 1] > 0.5f && label[i + 1] < 0) { label[i + 1] = id; stack[top++] = i + 1 }
                    if (y > 0 && k[i - w] > 0.5f && label[i - w] < 0) { label[i - w] = id; stack[top++] = i - w }
                    if (y < h - 1 && k[i + w] > 0.5f && label[i + w] < 0) { label[i + w] = id; stack[top++] = i + w }
                }
                // Run along the edge (more than a touch): the plate's, not the drawing.
                val edgy = edge > (w + h) / 10
                sizes += if (edgy) 0 else size; plate += edgy; boxes += box; total += size
            }
            val small = (total * 0.025f).toInt().coerceAtLeast(1)
            val keep = BooleanArray(sizes.size) { sizes[it] >= small }
            // A small piece in a line of letters with a kept one (same height, side by side) is a
            // letter too: a word keeps all its letters, from one kept letter to the next.
            var grew = true
            while (grew) {
                grew = false
                for (a in sizes.indices) {
                    if (keep[a] || plate[a]) continue
                    val ba = boxes[a]; val ha = ba[3] - ba[1] + 1
                    for (b in sizes.indices) {
                        if (!keep[b]) continue
                        val bb = boxes[b]; val hb = bb[3] - bb[1] + 1
                        if (ha < hb * 0.5f || ha > hb * 1.6f) continue
                        val overlap = minOf(ba[3], bb[3]) - maxOf(ba[1], bb[1]) + 1
                        val gap = maxOf(ba[0] - bb[2], bb[0] - ba[2])
                        if (overlap >= minOf(ha, hb) * 0.6f && gap <= maxOf(ha, hb) * 1.2f) { keep[a] = true; grew = true; break }
                    }
                }
            }
            for (i in sizes.indices) if (!keep[i]) sizes[i] = 0
            for (i in k.indices) {
                val id = label[i]
                if (id >= 0 && sizes[id] < small && !keep[id]) k[i] = 0f
            }
            // The soft edge left around a dropped crumb (under 0.5, never labelled): goes too when alone.
            for (i in k.indices) if (k[i] in 0.001f..0.5f) {
                val x = i % w; val y = i / w
                var near = false
                for (dy in -1..1) for (dx in -1..1) {
                    val xx = x + dx; val yy = y + dy
                    if (xx in 0 until w && yy in 0 until h && label[yy * w + xx] >= 0 && keep[label[yy * w + xx]]) near = true
                }
                if (!near) k[i] = 0f
            }
        }

        /** A picture in two tones of the theme, the darker for its dark parts: never inverted. */
        private fun duotone(px: IntArray, w: Int, h: Int, ink: Int, ground: Int): Bitmap {
            val (dark, light) = if (lum(ink) < lum(ground)) ink to ground else ground to ink
            fun mix(a: Int, b: Int, t: Float, shift: Int) = (((a shr shift) and 0xFF) * (1 - t) + ((b shr shift) and 0xFF) * t).toInt()
            val out = IntArray(px.size) { i ->
                val p = px[i]
                // A little contrast added: a picture's middle tones would all end up one flat shade.
                val l = step(lum(p), 0.08f, 0.92f)
                (p and 0xFF000000.toInt()) or (mix(dark, light, l, 16) shl 16) or (mix(dark, light, l, 8) shl 8) or mix(dark, light, l, 0)
            }
            return createBitmap(w, h).also { it.setPixels(out, 0, w, 0, 0, w, h) }
        }

        /** The outline of an icon of [size] pixels. */
        fun shapePath(shape: IconShape, size: Float): Path = Path().apply {
            when (shape) {
                IconShape.Circle -> addCircle(size / 2, size / 2, size / 2, Path.Direction.CW)
                IconShape.Rounded -> addRoundRect(0f, 0f, size, size, size * 0.24f, size * 0.24f, Path.Direction.CW)
                IconShape.Square -> addRoundRect(0f, 0f, size, size, size * 0.08f, size * 0.08f, Path.Direction.CW)
                IconShape.Squircle -> {
                    // Superellipse |x|^4 + |y|^4 = 1, smooth corners.
                    val r = size / 2
                    val n = 64
                    for (i in 0..n) {
                        val t = 2 * Math.PI * i / n
                        val cos = Math.cos(t); val sin = Math.sin(t)
                        val x = r + r * Math.signum(cos) * Math.pow(Math.abs(cos), 0.5)
                        val y = r + r * Math.signum(sin) * Math.pow(Math.abs(sin), 0.5)
                        if (i == 0) moveTo(x.toFloat(), y.toFloat()) else lineTo(x.toFloat(), y.toFloat())
                    }
                    close()
                }
            }
        }

        private val clear = Paint(Paint.ANTI_ALIAS_FLAG).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR) }
    }
}

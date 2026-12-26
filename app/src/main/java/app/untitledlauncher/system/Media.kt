package app.untitledlauncher.system

import androidx.core.graphics.get
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.core.graphics.scale
import androidx.lifecycle.compose.LifecycleStartEffect

/** What's playing, read from the phone's media sessions (needs notification access). */
data class NowPlaying(
    val controller: MediaController,
    val title: String,
    val artist: String,
    val art: Bitmap?,
    /** The art's main color, to tint the card; null without art. */
    val tint: Int?,
    /** A color that stands out from a dark or grey cover (gold lines on black); null when none does. */
    val accent: Int? = null,
    /** Up to three colors of the art, the most present first: the lights behind the song. */
    val lights: List<Int> = emptyList(),
    val duration: Long,
    val playing: Boolean,
    val position: Long,
    val updatedAt: Long,
    val speed: Float,
) {
    /** Same song: the card animates only when this changes. */
    val track get() = controller.packageName + '|' + title + '|' + artist

    fun positionNow(): Long =
        if (!playing) position else (position + ((SystemClock.elapsedRealtime() - updatedAt) * speed).toLong()).coerceIn(0, duration.takeIf { it > 0 } ?: Long.MAX_VALUE)

    fun toggle() = if (playing) controller.transportControls.pause() else controller.transportControls.play()
    fun next() = controller.transportControls.skipToNext()
    fun previous() = controller.transportControls.skipToPrevious()
    fun seek(ms: Long) = controller.transportControls.seekTo(ms)
}

/** Follows the active media session while the caller is on screen. */
@Composable
fun rememberNowPlaying(enabled: Boolean): State<NowPlaying?> {
    val context = LocalContext.current
    val state = remember { mutableStateOf<NowPlaying?>(null) }
    // Followed only while home is in front, and picked up afresh each time it comes back.
    LifecycleStartEffect(enabled) {
        if (!enabled || !Notifications.enabled(context)) {
            state.value = null
            return@LifecycleStartEffect onStopOrDispose { }
        }
        val watcher = MediaWatcher(context) { state.value = it }
        watcher.start()
        onStopOrDispose { watcher.stop() }
    }
    return state
}

private class MediaWatcher(private val context: Context, private val onChange: (NowPlaying?) -> Unit) {
    private val manager = context.getSystemService(MediaSessionManager::class.java)
    private val main = Handler(Looper.getMainLooper())
    private var current: MediaController? = null
    /** What it plays, read when it changes: each read hands over a new copy of the cover. */
    private var playing: MediaMetadata? = null
    /** The last cover as the system gave it, the copy kept for the card, and its two colors. */
    private var lastArt: Triple<Bitmap, Bitmap, Triple<Int?, Int?, List<Int>>>? = null

    private val callback = object : MediaController.Callback() {
        override fun onMetadataChanged(metadata: MediaMetadata?) { playing = metadata; publish() }
        override fun onPlaybackStateChanged(state: PlaybackState?) {
            // Another session may have taken over.
            pick(runCatching { manager.getActiveSessions(Notifications.component(context)) }.getOrDefault(emptyList()))
        }
        override fun onSessionDestroyed() = pick(runCatching { manager.getActiveSessions(Notifications.component(context)) }.getOrDefault(emptyList()))
    }

    private val sessions = MediaSessionManager.OnActiveSessionsChangedListener { pick(it.orEmpty()) }

    fun start() {
        runCatching {
            manager.addOnActiveSessionsChangedListener(sessions, Notifications.component(context), main)
            pick(manager.getActiveSessions(Notifications.component(context)))
        }.onFailure { android.util.Log.w("Media", "can't follow media sessions", it) }
    }

    fun stop() {
        runCatching { manager.removeOnActiveSessionsChangedListener(sessions) }
        current?.unregisterCallback(callback)
        current = null
        playing = null
    }

    /** The one playing; else the most recent with a song loaded. */
    private fun pick(list: List<MediaController>) {
        val best = list.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING }
            ?: list.firstOrNull { it.metadata?.getString(MediaMetadata.METADATA_KEY_TITLE) != null }
        if (best?.sessionToken != current?.sessionToken) {
            current?.unregisterCallback(callback)
            current = best
            playing = best?.metadata
            best?.registerCallback(callback, main)
        }
        publish()
    }

    private fun publish() {
        val c = current
        val m = playing
        val title = m?.getString(MediaMetadata.METADATA_KEY_TITLE)
        if (c == null || m == null || title.isNullOrBlank()) { onChange(null); return }
        val p = c.playbackState
        val given = m.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART) ?: m.getBitmap(MediaMetadata.METADATA_KEY_ART) ?: m.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)
        // Once per cover: a copy small enough for the card (a 68 dp square and a blurred
        // background), and the colors from one small sample of it.
        val kept = when {
            given == null -> { lastArt = null; null }
            lastArt?.first === given -> lastArt
            else -> runCatching { shrink(given) }.getOrNull()?.let { (card, sample) -> Triple(given, card, colorsOf(sample)) }.also { lastArt = it }
        }
        val art = kept?.second
        val colors = kept?.third
        val tint = colors?.first
        onChange(
            NowPlaying(
                controller = c,
                title = title,
                artist = m.getString(MediaMetadata.METADATA_KEY_ARTIST) ?: m.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST) ?: "",
                art = art,
                tint = tint,
                accent = colors?.second,
                lights = colors?.third.orEmpty(),
                duration = m.getLong(MediaMetadata.METADATA_KEY_DURATION),
                playing = p?.state == PlaybackState.STATE_PLAYING,
                position = p?.position ?: 0,
                updatedAt = p?.lastPositionUpdateTime ?: SystemClock.elapsedRealtime(),
                speed = p?.playbackSpeed ?: 1f,
            ),
        )
    }

    /**
     * The art's most present lively color: pixels of a 24×24 copy grouped by hue, the fullest
     * group's average, preferring saturated pixels over greys.
     */
    /**
     * The color that stands out from the art's dark or grey ground: only bright, saturated pixels
     * of a 64×64 sample (unfiltered, so thin lines keep their color), grouped by hue, the fullest
     * group's average. Null when under 1 % of the art has any.
     */
    /**
     * The cover for the card (at most [CARD_ART] px a side) and a 64×64 sample for its colors:
     * the system's copy is read once, whatever its size, and let go.
     */
    private fun shrink(art: Bitmap): Pair<Bitmap, Bitmap> {
        val readable = if (art.config == Bitmap.Config.HARDWARE) art.copy(Bitmap.Config.ARGB_8888, false) else art
        val side = maxOf(readable.width, readable.height)
        val card = if (side > CARD_ART) readable.scale(readable.width * CARD_ART / side, readable.height * CARD_ART / side) else readable
        val sample = card.scale(64, 64, false)
        if (readable !== art && readable !== card) readable.recycle()
        return card to sample
    }

    private fun colorsOf(sample: Bitmap): Triple<Int?, Int?, List<Int>> {
        val main = mainColor(sample.scale(24, 24, true))
        val px = IntArray(64 * 64).also { sample.getPixels(it, 0, 64, 0, 0, 64, 64) }
        return Triple(main, accentColor(sample), runCatching { artLights(px) }.getOrDefault(emptyList()))
    }

    private fun accentColor(small: Bitmap): Int? = runCatching {
        val buckets = Array(12) { FloatArray(4) }
        val hsv = FloatArray(3)
        var count = 0
        for (y in 0 until 64) for (x in 0 until 64) {
            val px = small[x, y]
            android.graphics.Color.colorToHSV(px, hsv)
            if (hsv[1] < 0.3f || hsv[2] < 0.3f) continue
            count++
            val w = hsv[1] * hsv[2]
            val b = buckets[(hsv[0] / 30f).toInt().coerceIn(0, 11)]
            b[0] += w; b[1] += android.graphics.Color.red(px) * w; b[2] += android.graphics.Color.green(px) * w; b[3] += android.graphics.Color.blue(px) * w
        }
        if (count < 64 * 64 / 100) return@runCatching null
        val top = buckets.maxBy { it[0] }
        android.graphics.Color.rgb((top[1] / top[0]).toInt(), (top[2] / top[0]).toInt(), (top[3] / top[0]).toInt())
    }.getOrNull()

    private fun mainColor(small: Bitmap): Int? = runCatching {
        val buckets = Array(12) { FloatArray(4) } // weight, r, g, b
        val hsv = FloatArray(3)
        for (y in 0 until 24) for (x in 0 until 24) {
            val px = small[x, y]
            android.graphics.Color.colorToHSV(px, hsv)
            val w = hsv[1] * (0.3f + hsv[2]) + 0.02f
            val b = buckets[(hsv[0] / 30f).toInt().coerceIn(0, 11)]
            b[0] += w; b[1] += android.graphics.Color.red(px) * w; b[2] += android.graphics.Color.green(px) * w; b[3] += android.graphics.Color.blue(px) * w
        }
        val top = buckets.maxBy { it[0] }
        android.graphics.Color.rgb((top[1] / top[0]).toInt(), (top[2] / top[0]).toInt(), (top[3] / top[0]).toInt())
    }.getOrNull()
}

/** The longest side of the cover kept for the card, in px. */
private const val CARD_ART = 320

/**
 * Up to three colors far enough apart among [pixels], the most present first: the lively ones,
 * grouped by hue, each group's average. A color under 2 % of the art doesn't count.
 */
internal fun artLights(pixels: IntArray): List<Int> {
    val buckets = Array(12) { FloatArray(5) }
    val hsv = FloatArray(3)
    for (px in pixels) {
        android.graphics.Color.colorToHSV(px, hsv)
        if (hsv[1] < 0.25f || hsv[2] < 0.2f) continue
        val w = hsv[1] * hsv[2]
        val b = buckets[(hsv[0] / 30f).toInt().coerceIn(0, 11)]
        b[0] += w; b[1] += android.graphics.Color.red(px) * w; b[2] += android.graphics.Color.green(px) * w; b[3] += android.graphics.Color.blue(px) * w; b[4] += 1f
    }
    return buckets.filter { it[4] >= pixels.size * 0.02f }.sortedByDescending { it[0] }.take(3)
        .map { android.graphics.Color.rgb((it[1] / it[0]).toInt(), (it[2] / it[0]).toInt(), (it[3] / it[0]).toInt()) }
}

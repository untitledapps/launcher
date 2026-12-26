package app.untitledlauncher.ui.home

import io.github.untitledapps.kit.components.endless
import androidx.compose.runtime.key
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.ui.graphics.toArgb
import androidx.compose.animation.core.LinearEasing
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.setValue
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.platform.testTag
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Spacer
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.SizeTransform
import android.app.ActivityOptions
import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.untitledlauncher.R
import app.untitledlauncher.system.NowPlaying

/**
 * The song playing, on the home screen. Closed, a pill: the cover, the title, a little
 * button, on lights of the cover's colors. A tap opens it into the full player: the same lights,
 * the cover a living shape. A tap on the card's background folds it back. A new song doesn't just swap in: the old
 * cover shrinks away, the new one springs in; the titles roll over; the progress slides.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MusicCard(
    now: NowPlaying?,
    open: Boolean,
    onOpen: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    cards: List<StackCard> = if (now != null) listOf(StackCard.Music) else emptyList(),
    smart: Boolean = false,
    settings: app.untitledlauncher.data.LauncherSettings? = null,
    /** Where the stack is, kept by whoever may draw the pill in more than one place. */
    memory: StackMemory = rememberStackMemory(),
    /** On the pill or its card alone, not the width around. */
    place: Modifier = Modifier,
) {
    // The open card was the last one: folded, so the next to come doesn't open by itself.
    // Once it's faded out: folded at once, it shrank to a pill on its way out.
    LaunchedEffect(cards.isEmpty()) { if (cards.isEmpty() && open) { kotlinx.coroutines.delay(LEAVE_MILLIS.toLong()); onOpen(false) } }
    AnimatedVisibility(
        cards.isNotEmpty(),
        modifier,
        enter = expandVertically(spring(Spring.DampingRatioLowBouncy, Spring.StiffnessLow)) + fadeIn(),
        exit = shrinkVertically(spring(stiffness = Spring.StiffnessMediumLow)) + fadeOut(),
    ) {
        // Kept while leaving, so the card doesn't empty itself as it closes.
        val last = remember { arrayOfNulls<NowPlaying>(1) }
        if (now != null) last[0] = now
        // The song gone from the pill (other cards stay): its cover isn't held on to, once it has faded.
        val songGone = now == null && StackCard.Music !in cards && cards.isNotEmpty()
        LaunchedEffect(songGone) { if (songGone) { kotlinx.coroutines.delay(2L * LEAVE_MILLIS); last[0] = null } }
        val n = last[0]
        // Kept while leaving too.
        val lastCards = remember { arrayOf(cards) }
        if (cards.isNotEmpty()) lastCards[0] = cards
        val shown = lastCards[0]
        // The lights behind the song, one clock for the pill and the card: opening it, they go on.
        val lights = remember { mutableLongStateOf(0L) }
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            // Which card is open: the song unless another was tapped; gone from the stack, it folds.
            // Open on the card shown: the stack keeps its place (memory) between the two.
            val isOpen = open && shown.isNotEmpty() && (shown != listOf(StackCard.Music) || n != null)
            fun openOn(@Suppress("UNUSED_PARAMETER") c: StackCard) = onOpen(true)
            val motion = androidx.compose.animation.core.updateTransition(isOpen, label = "musicOpen")
            // One ground for both, growing from the pill to the card and back, with their contents
            // fading into each other over it: nothing of it blinks or changes color on the way.
            val moving = motion.currentState != motion.targetState
            Box(place, contentAlignment = Alignment.BottomCenter) {
            if (moving) {
                val front = shown.firstOrNull { it.key == memory.shownKey.value } ?: shown[0]
                val shape = RoundedCornerShape(29.dp)
                Box(
                    Modifier.matchParentSize().padding(bottom = if (shown.size > 1) DotsHeight else 0.dp).testTag("pill_ground")
                        .then(if (front == StackCard.Music && n != null) Modifier.songGround(shape, n, lights) else Modifier.cardGround(shape, CardGround)),
                )
            }
            androidx.compose.runtime.CompositionLocalProvider(LocalGroundApart provides moving) {
            motion.AnimatedContent(
                transitionSpec = {
                    val grow = MusicMotion.MILLIS
                    // The one leaving is gone by the time the other is read, with no empty moment between.
                    val enter = fadeIn(tween(280, delayMillis = 90, easing = LinearOutSlowInEasing)) + scaleIn(tween(grow, easing = MusicMotion.Easing), initialScale = 0.96f)
                    val exit = fadeOut(tween(200, easing = LinearEasing)) + scaleOut(tween(grow, easing = MusicMotion.Easing), targetScale = 0.96f)
                    (enter togetherWith exit).using(SizeTransform(clip = true) { _, _ -> tween(grow, easing = MusicMotion.Easing) })
                },
                // The pill keeps its place at the foot as the card grows up from it.
                contentAlignment = Alignment.BottomCenter,
            ) { o ->
                val close = { onOpen(false) }
                // One card or several, the same stack: one that goes fades out over the next.
                when {
                    // Open, the cards still swipe, the same stack (same place, same dots). Untitled
                    // Notes is taller than the others: the stack's height follows the swipe.
                    o -> StackPager(shown, smart, memory, open = true, heights = openHeights(shown), active = isOpen) { c ->
                        when (c) {
                            StackCard.Music -> if (n != null) Card(n, lights, close)
                            is StackCard.Alarm -> AlarmOpen(c, settings, close)
                            is StackCard.Event -> EventOpen(c, close)
                            is StackCard.Weather -> if (settings != null) WeatherOpen(c, settings, close)
                            is StackCard.Battery -> BatteryOpen(c, settings, close)
                            StackCard.Torch -> TorchOpen(LocalTorch.current, close)
                            is StackCard.Notes -> NotesOpen(c, settings, close)
                            is StackCard.NotesApp -> NotesAppOpen(c, settings, onClose = close)
                        }
                    }
                    else -> StackPager(shown, smart, memory, active = !isOpen) { c ->
                        when (c) {
                            StackCard.Music -> if (n != null) Pill(n, lights, Modifier.fillMaxWidth()) { openOn(c) }
                            is StackCard.Alarm -> AlarmCard(c) { openOn(c) }
                            is StackCard.Event -> EventCard(c) { openOn(c) }
                            is StackCard.Weather -> if (settings != null) WeatherCard(c, settings) { openOn(c) }
                            is StackCard.Battery -> BatteryCard(c) { openOn(c) }
                            StackCard.Torch -> TorchCard(LocalTorch.current)
                            is StackCard.Notes -> NotesCard(c) { openOn(c) }
                            is StackCard.NotesApp -> NotesAppCard(c, settings) { openOn(c) }
                        }
                    }
                }
            }
            }
            }
        }
    }
}

/** Each card's height open: Untitled Notes' is taller, the others all [OpenHeight]. */
@Composable
private fun openHeights(cards: List<StackCard>): List<androidx.compose.ui.unit.Dp> {
    val notes = notesOpenHeight()
    return remember(cards, notes) { cards.map { if (it is StackCard.NotesApp) notes else OpenHeight } }
}

/** How long a card that's gone takes to fade. */
internal const val LEAVE_MILLIS = 300

/** What the pager's dots take under the cards. */
internal val DotsHeight = 11.dp

/** The card's opening and closing: one length, one curve. */
internal object MusicMotion {
    const val MILLIS = 450
    val Easing = Emphasized
}

/**
 * The song's ground, closed and open: its cover's color, deep, and three lights of the cover's
 * colors crossing slowly over it while it plays ([clock] goes on only then). A new song's colors
 * come in by a fade.
 */
@Composable
internal fun Modifier.songGround(shape: androidx.compose.ui.graphics.Shape, n: NowPlaying, clock: androidx.compose.runtime.MutableLongState): Modifier {
    val base = n.tint?.let { Color(it) } ?: MaterialTheme.colorScheme.primary
    val container by animateColorAsState(base.copy(alpha = 0.4f).compositeOver(DarkCard), tween(900), label = "songGround")
    if (LocalGroundApart.current) return clip(shape)
    LaunchedEffect(n.playing) {
        if (!n.playing) return@LaunchedEffect
        val start = withFrameMillis { it } - clock.longValue
        // 25 frames a second: the lights move by less than a pixel or two each time.
        endless { while (true) { kotlinx.coroutines.delay(30L); withFrameMillis { clock.longValue = it - start } } }
    }
    val three = remember(n.tint, n.accent, n.lights, base) { songLights(base, n.lights.map { Color(it) }) }
    val c0 by animateColorAsState(three[0], tween(900), label = "light0")
    val c1 by animateColorAsState(three[1], tween(900), label = "light1")
    val c2 by animateColorAsState(three[2], tween(900), label = "light2")
    return cardGround(shape, container).drawWithCache {
        val w = size.width
        val h = size.height
        val d = w * 0.66f
        val r = d / 2 + 14.dp.toPx()
        // Drawn round the origin, then only moved: nothing is made again at each frame.
        val brushes = listOf(c0, c1, c2).map {
            androidx.compose.ui.graphics.Brush.radialGradient(0f to it.copy(alpha = 0.95f), 0.5f to it.copy(alpha = 0.7f), 1f to it.copy(alpha = 0f), center = Offset.Zero, radius = r)
        }
        onDrawBehind {
            fun light(i: Int, x: Float, y: Float, s: Float) = withTransform({ translate(x, y); scale(s, s, Offset.Zero) }) { drawCircle(brushes[i], r, Offset.Zero) }
            val t = clock.longValue
            val a = coverBeat(t, 7000)
            val b = coverBeat(t, 9000)
            val c = coverBeat(t, 6000)
            light(0, 0.19f * w + 0.6f * d * a, -0.4f * h + 0.5f * d + 0.45f * d * a, 1f + 0.25f * a)
            light(1, 0.83f * w - 0.75f * d * b, -0.2f * h + 0.5f * d + 0.3f * d * b, 1f - 0.2f * b)
            light(2, 0.55f * w - 0.35f * d * c, 1.6f * h - 0.5f * d - 0.55f * d * c, 1f + 0.3f * c)
        }
    }
}

/**
 * Three lights from the cover's own colors ([found], the most present first): vivid, yet dark
 * enough for the white words over them. Fewer than three on the cover: the rest are its first
 * one's neighbours; a grey cover stays grey.
 */
internal fun songLights(base: Color, found: List<Color>): List<Color> {
    fun vivid(c: Color, turn: Float = 0f): Color {
        val hsv = FloatArray(3)
        android.graphics.Color.colorToHSV(c.toArgb(), hsv)
        if (hsv[1] < 0.15f) { hsv[1] = 0f; hsv[2] = (0.5f + turn / 200f).coerceIn(0f, 1f) }
        else { hsv[0] = (hsv[0] + turn + 360f) % 360f; hsv[1] = (hsv[1] * 1.25f).coerceIn(0.55f, 1f); hsv[2] = hsv[2].coerceAtLeast(0.85f) }
        return darkened(Color(android.graphics.Color.HSVToColor(hsv)), Color.White)
    }
    val own = found.take(3).map { vivid(it) }
    val first = found.firstOrNull() ?: base
    return (own + listOf(vivid(first), vivid(first, 28f), vivid(first, -28f)).drop(own.size)).take(3)
}

/**
 * Closed: the cover, the title and a small play/pause, on the lights of the cover's colors. The
 * cover is round while playing and squares off on pause, with a little bounce.
 */
@Composable
private fun Pill(n: NowPlaying, lights: androidx.compose.runtime.MutableLongState, modifier: Modifier = Modifier, onOpen: () -> Unit) {
    val ink = Color(0xFFF7F4FA)
    val corner by animateDpAsState(if (n.playing) 14.dp else 7.dp, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMediumLow), label = "pillCover")
    Box(modifier.height(56.dp).songGround(CircleShape, n, lights).clickable(onClick = onOpen).testTag("music_pill")) {
    // As wide as the pill (one width, alone or in the stack): the title takes the room left and
    // the button keeps to the edge.
    Row(
        Modifier.fillMaxWidth().height(56.dp).padding(start = 13.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Cover(n, Modifier.size(28.dp).clip(RoundedCornerShape(corner.coerceAtLeast(0.dp))), ink)
        Spacer(Modifier.width(8.dp))
        // A new song scrolls by again.
        key(n.title, n.artist) { PillLines(n.title, n.artist, ink, Modifier.weight(1f)) }
        Spacer(Modifier.width(5.dp))
        // Pause or play without opening the player: playing, a white round (pause, dark); paused,
        // a light one (play, white).
        // 32 dp to see, 48 to touch: a tap beside it doesn't open the card instead.
        Box(
            Modifier.size(48.dp).clip(CircleShape).clickable { n.toggle() }.padding(8.dp).clip(CircleShape).background(if (n.playing) Color.White else ink.copy(alpha = 0.2f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                if (n.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                stringResource(if (n.playing) R.string.music_pause else R.string.music_play),
                tint = if (n.playing) Color(0xFF1B1B1F) else ink, modifier = Modifier.size(20.dp),
            )
        }
    }
    }
}

/** The cover, else a note. */
@Composable
private fun Cover(n: NowPlaying, modifier: Modifier, ink: Color = Color.White) {
    Box(modifier.background(ink.copy(alpha = 0.18f)), contentAlignment = Alignment.Center) {
        val art = n.art
        if (art != null) Image(remember(art) { art.asImageBitmap() }, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        else Icon(Icons.Rounded.MusicNote, null, tint = ink)
    }
}

/** Open: the full player, on the same lights as the pill. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Card(n: NowPlaying, lights: androidx.compose.runtime.MutableLongState, onClose: () -> Unit) {
    val context = LocalContext.current
    val ink = Color(0xFFF7F4FA)

    // The progress follows the clock while playing, and slides when the song changes.
    val progress = remember { Animatable(0f) }
    LaunchedEffect(n.track) {
        progress.animateTo(fraction(n), spring(Spring.DampingRatioNoBouncy, Spring.StiffnessLow))
    }
    LaunchedEffect(n) {
        endless {
            // About a pixel a second: 12 frames a second are plenty.
            while (n.playing && n.duration > 0) {
                kotlinx.coroutines.delay(80L)
                withFrameMillis { }
                if (!progress.isRunning) progress.snapTo(fraction(n))
            }
        }
    }
    val alive by animateFloatAsState(if (n.playing) 1f else 0f, tween(600), label = "alive")
    // The cover's slow life (its corners), by frames at 30 a second, and only
    // while it plays or settles: paused, nothing moves and nothing is asked of the screen.
    val life = remember { androidx.compose.runtime.mutableLongStateOf(0L) }
    val living = n.playing || alive > 0f
    LaunchedEffect(living) {
        if (!living) return@LaunchedEffect
        val start = withFrameMillis { it } - life.longValue
        endless { while (true) { kotlinx.coroutines.delay(33L); withFrameMillis { life.longValue = it - start } } }
    }
    // Read only while drawing: the card isn't composed again for them.
    fun corner(k: Int) = 28f + (30f + 20f * coverBeat(life.longValue, 2300 + k * 700) - 28f) * alive

    Box(
        // As tall as the other open cards: swiping from one to the next moves nothing.
        Modifier.fillMaxWidth().height(OpenHeight).songGround(RoundedCornerShape(30.dp), n, lights).clickable(onClick = onClose),
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AnimatedContent(
                    n,
                    contentKey = { it.track },
                    transitionSpec = {
                        (scaleIn(spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMediumLow), initialScale = 0.55f) +
                            fadeIn(tween(220, delayMillis = 140))) togetherWith
                            (scaleOut(tween(180), targetScale = 0.55f) + fadeOut(tween(160)))
                    },
                    label = "art",
                ) { s ->
                    // A tap on the cover opens the player's own screen.
                    // Four corners on their own slow beats: the cover never quite settles into one shape.
                    Cover(s, Modifier.size(68.dp).graphicsLayer {
                        shape = RoundedCornerShape(corner(0).toInt(), corner(1).toInt(), corner(2).toInt(), corner(3).toInt()); clip = true
                    }.clickable { open(context, n) })
                }
                AnimatedContent(
                    n,
                    contentKey = { it.track },
                    transitionSpec = {
                        (slideInVertically(spring(Spring.DampingRatioLowBouncy, Spring.StiffnessMediumLow)) { it / 2 } + fadeIn(tween(250, delayMillis = 90))) togetherWith
                            (slideOutVertically(tween(180)) { -it / 2 } + fadeOut(tween(150)))
                    },
                    modifier = Modifier.weight(1f).padding(horizontal = 14.dp),
                    label = "titles",
                ) { s ->
                    Column {
                        Text(s.title, style = MaterialTheme.typography.titleMedium, color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (s.artist.isNotBlank()) Text(s.artist, style = MaterialTheme.typography.bodyMedium, color = ink.copy(alpha = 0.75f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            if (n.duration > 0) {
                LinearWavyProgressIndicator(
                    progress = { progress.value },
                    color = ink,
                    trackColor = ink.copy(alpha = 0.22f),
                    // Waves while playing, flat when paused.
                    amplitude = { if (n.playing) 1f else 0f },
                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp, start = 2.dp, end = 2.dp).height(12.dp),
                )
            }
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (n.duration > 0) PlayTime(n, ink, Modifier.weight(1f)) else Spacer(Modifier.weight(1f))
                IconButton(onClick = { n.previous() }) { Icon(Icons.Rounded.SkipPrevious, stringResource(R.string.music_previous), tint = ink) }
                PlayButton(n.playing, Color.White, Color(0xFF1B1B1F)) { n.toggle() }
                IconButton(onClick = { n.next() }) { Icon(Icons.Rounded.SkipNext, stringResource(R.string.music_next), tint = ink) }
            }
        }
    }
}

/**
 * The time under the progress, once a second, on its own (the card isn't composed again for it).
 * Waits for a frame each time: with home away, it stops with the frames.
 */
@Composable
private fun PlayTime(n: NowPlaying, ink: Color, modifier: Modifier) {
    var at by remember { mutableLongStateOf(n.positionNow()) }
    LaunchedEffect(n) {
        at = n.positionNow()
        endless { while (n.playing) { kotlinx.coroutines.delay(1000L - at % 1000L); withFrameMillis { }; at = n.positionNow() } }
    }
    Text(clock(at) + " / " + clock(n.duration), style = MaterialTheme.typography.labelMedium, color = ink.copy(alpha = 0.8f), modifier = modifier)
}

/** A slow back-and-forth from 0 to 1 and back over [halfMs] each way, eased at both ends. */
internal fun coverBeat(ms: Long, halfMs: Int): Float =
    0.5f - 0.5f * kotlin.math.cos((ms % (2L * halfMs)).toFloat() / halfMs * Math.PI.toFloat())

/** "1:05". */
private fun clock(ms: Long): String { val s = ms / 1000; return "${s / 60}:${(s % 60).toString().padStart(2, '0')}" }

/** Round when paused, a softer square while playing: the shape says the state at a glance. */
@Composable
private fun PlayButton(playing: Boolean, color: Color, on: Color, onClick: () -> Unit) {
    val corner by animateDpAsState(if (playing) 14.dp else 24.dp, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium), label = "playShape")
    Box(
        Modifier.size(48.dp).clip(RoundedCornerShape(corner)).background(color).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        AnimatedContent(playing, transitionSpec = { (scaleIn(initialScale = 0.6f) + fadeIn()) togetherWith (scaleOut(targetScale = 0.6f) + fadeOut()) }, label = "playIcon") { p ->
            Icon(
                if (p) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                stringResource(if (p) R.string.music_pause else R.string.music_play),
                tint = on,
            )
        }
    }
}

private fun fraction(n: NowPlaying) = if (n.duration <= 0) 0f else (n.positionNow().toFloat() / n.duration).coerceIn(0f, 1f)

/** The player's own screen, else the app. */
private fun open(context: android.content.Context, n: NowPlaying) {
    val pi = n.controller.sessionActivity
    if (pi != null) {
        val opts = if (Build.VERSION.SDK_INT >= 34) ActivityOptions.makeBasic().setPendingIntentBackgroundActivityStartMode(ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED).toBundle() else null
        if (runCatching { pi.send(context, 0, null, null, null, null, opts) }.isSuccess) return
    }
    context.packageManager.getLaunchIntentForPackage(n.controller.packageName)?.let { runCatching { context.startActivity(it) } }
}

/** Material's emphasized easing: starts briskly, settles slowly, never overshoots. */
private val Emphasized = androidx.compose.animation.core.CubicBezierEasing(0.2f, 0f, 0f, 1f)

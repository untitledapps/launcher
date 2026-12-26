@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package app.untitledlauncher.ui.home

import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.foundation.combinedClickable
import androidx.compose.material.icons.rounded.Mic
import app.untitledlauncher.data.barStyle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.untitledlauncher.data.BlockKind
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.runtime.LaunchedEffect
import io.github.untitledapps.kit.whatsnew.WhatsNewSheet
import app.untitledlauncher.data.WhatsNewMode
import androidx.compose.foundation.layout.mandatorySystemGestures
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.Brush
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.runtime.derivedStateOf
import androidx.compose.animation.core.animateDecay
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.ui.draw.clip
import androidx.compose.material.icons.rounded.Edit
import app.untitledlauncher.data.HomeBlock
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.foundation.layout.ime
import app.untitledlauncher.system.SystemActions
import app.untitledlauncher.data.HomeAction
import android.widget.Toast
import app.untitledlauncher.ui.theme.StyledSurface
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.animation.core.Animatable
import android.app.WallpaperColors
import android.app.WallpaperManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.text.format.DateFormat
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import app.untitledlauncher.R
import app.untitledlauncher.system.LauncherUpdates
import app.untitledlauncher.system.updateChoices
import app.untitledlauncher.system.with
import io.github.untitledapps.kit.theme.shades
import app.untitledlauncher.SettingsActivity
import app.untitledlauncher.data.LauncherSettings
import app.untitledlauncher.data.SearchBarPosition
import app.untitledlauncher.data.SwipeDownAction
import app.untitledlauncher.data.SwipeZone
import app.untitledlauncher.system.Launch
import app.untitledlauncher.ui.LauncherState
import app.untitledlauncher.ui.search.DrawerPanel
import app.untitledlauncher.ui.search.SearchPanel
import io.github.untitledapps.kit.tour.TourGesture
import io.github.untitledapps.kit.tour.tourTarget
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.util.Date
import kotlin.math.abs
import kotlin.math.roundToInt

/** Text over the wallpaper: light with a soft shadow, or dark on a light wallpaper. */
data class OnWallpaper(val color: Color, val shadow: Shadow?)

@Composable
fun LauncherRoot(state: LauncherState, settings: LauncherSettings) {
    val context = LocalContext.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val slop = LocalViewConfiguration.current.touchSlop
    val ink = rememberWallpaperInk()
    var menuAt by remember { mutableStateOf<Offset?>(null) }
    // The block the menu was opened on, if any (its own actions come first).
    var menuBlock by remember { mutableStateOf<String?>(null) }
    var widgetsOpen by remember { mutableStateOf(false) }
    val welcome = remember { io.github.untitledapps.kit.welcome.Welcome() }
    val onboarding = !settings.tourDone && !settings.onboarded
    androidx.compose.runtime.SideEffect { state.touring = !settings.tourDone }
    val askSource = app.untitledlauncher.ui.search.rememberSourceAsk { s ->
        state.app.store.updateSettings { it.copy(sources = it.sources + s, sourceHintAt = System.currentTimeMillis()) }
        state.again()
    }
    androidx.compose.runtime.SideEffect { state.askSource = askSource }
    val editor = remember { HomeEditor() }
    // The torch is followed only for the pill's card: no pill, no torch card, nothing to follow.
    val homeNow by state.app.store.home.collectAsStateWithLifecycle()
    val torch = rememberTorch(settings.stackTorch && homeNow.any { it.kind == BlockKind.Music })
    // Confetti from the pill's card: drawn over the whole of home.
    var burst by remember { mutableStateOf<io.github.untitledapps.kit.components.Burst?>(null) }
    val themeColor = MaterialTheme.colorScheme.primary
    val celebrate: (Offset, io.github.untitledapps.kit.theme.Accent) -> Unit = remember(themeColor) {
        { at, accent -> burst = io.github.untitledapps.kit.components.Burst((burst?.id ?: 0) + 1, at, accent.shades(themeColor)) }
    }
    var adding by remember { mutableStateOf(false) }
    // A change in Settings (search bar place, date, weather) moves or adds the block. The song
    // is only one of the pill's cards: turning it off leaves the pill.
    androidx.compose.runtime.LaunchedEffect(settings.searchBar) {
        if (!editor.editing) state.app.store.updateHome { HomeBlock.follow(it, settings) }
    }
    val current by rememberUpdatedState(settings)

    // How open search and the drawer are: read where they're drawn, so a gesture redraws its
    // frames without composing home, the drawer's grid or the results again at each one.
    fun open() = maxOf(state.search.value, state.drawer.value)
    val searchProgress = remember(state) { { state.search.value } }
    val drawerProgress = remember(state) { { state.drawer.value } }
    val showSearch by remember(state) { derivedStateOf { state.search.value > 0f || state.search.targetValue > 0f } }
    val showDrawer by remember(state) { derivedStateOf { state.drawer.value > 0f || state.drawer.targetValue > 0f || state.handing } }
    val anyOpen by remember(state) { derivedStateOf { state.search.targetValue > 0f || state.drawer.targetValue > 0f } }

    // Status bar icons: light over the wallpaper, dark over a light panel once it covers the screen.
    val lightTheme = !io.github.untitledapps.kit.theme.LocalIsDark.current
    val wallpaperDark = ink.color != Color.White
    val darkIcons by remember(state, lightTheme, wallpaperDark, onboarding) {
        derivedStateOf { val o = if (onboarding) 1f else open(); (lightTheme && o > 0.5f) || (o <= 0.5f && wallpaperDark) }
    }
    androidx.compose.runtime.LaunchedEffect(darkIcons) {
        val window = (view.context as? android.app.Activity)?.window ?: return@LaunchedEffect
        androidx.core.view.WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = darkIcons
            isAppearanceLightNavigationBars = darkIcons
        }
    }

    // Back: the open layer follows the back gesture, then closes (or springs back if cancelled).
    PredictiveBackHandler(enabled = anyOpen && !state.touring) { progress ->
        // Search still opening is the open one: the drawer behind it stays shut.
        val anim = if (state.search.value > 0f || state.search.targetValue > 0f) state.search else state.drawer
        try {
            progress.collect { e -> anim.snapTo(1f - e.progress * 0.35f) }
            state.closeAll()
        } catch (e: CancellationException) {
            // On home's own scope: this one is already cancelled, and it would stay half open.
            scope.launch { if (anim.targetValue > 0f) anim.animateTo(1f, spring(Spring.DampingRatioLowBouncy)) }
            // Search was opening from the drawer: the drawer goes on closing behind it.
            if (anim === state.search && state.drawer.value > 0f) scope.launch { state.drawer.animateTo(0f) }
            throw e
        }
    }

    val decay = androidx.compose.animation.rememberSplineBasedDecay<Float>()
    // The strip at the bottom where Android's own "go home" swipe starts: a swipe from there is
    // the system's, never home's (else the drawer would rise as the launcher leaves).
    val systemStrip by rememberUpdatedState(androidx.compose.foundation.layout.WindowInsets.mandatorySystemGestures.getBottom(density))
    // Leaving the home app ends editing. Opened as an app, it stays as it was (see MainActivity).
    // Search or the drawer coming up folds the music card back into its pill.
    androidx.compose.runtime.LaunchedEffect(state) {
        androidx.compose.runtime.snapshotFlow { state.search.targetValue > 0f || state.drawer.targetValue > 0f }
            .collect { if (it && state.app.store.settings.value.musicAutoFold) state.musicOpen = false }
    }
    androidx.lifecycle.compose.LifecycleEventEffect(androidx.lifecycle.Lifecycle.Event.ON_STOP) {
        if (Launch.isDefaultHome(context)) editor.end()
        // An app opened (from a widget, a shortcut, anything): back home, the pill is folded.
        if (state.app.store.settings.value.musicAutoFold) state.musicOpen = false
    }
    // The last tap on an empty spot, for double taps: when it ended, and where.
    val lastTap = remember { LongArray(1) }
    val lastTapAt = remember { arrayOf(Offset.Zero) }
    fun run(action: HomeAction) {
        when (action) {
            HomeAction.Nothing -> {}
            HomeAction.Search -> scope.launch { state.openSearch() }
            HomeAction.Drawer -> scope.launch { state.openDrawer(focus = true) }
            HomeAction.Notifications, HomeAction.QuickSettings -> Launch.expandStatusBar(context, action == HomeAction.QuickSettings)
            else -> if (!SystemActions.perform(action)) {
                Toast.makeText(context, R.string.actions_turn_on, Toast.LENGTH_LONG).show()
                SystemActions.openSettings(context)
            }
        }
    }

    // What a swipe or a hold does, for who can't: actions on the clock and on the search bar.
    val toDrawer = stringResource(R.string.page_drawer)
    val toEdit = stringResource(R.string.menu_edit_home)
    val toSettings = stringResource(R.string.menu_settings)
    val homeActions = remember(toDrawer, toEdit, toSettings) {
        listOf(
            CustomAccessibilityAction(toDrawer) { scope.launch { state.openDrawer() }; true },
            CustomAccessibilityAction(toEdit) { editor.begin(state.app.store.home.value); true },
            CustomAccessibilityAction(toSettings) { context.startActivity(SettingsActivity.intent(context, null)); true },
        )
    }

    // Past an end of the column: how far it's stretched, springing back to 0.
    val bounce = remember { androidx.compose.animation.core.Animatable(0f) }
    val band = with(density) { 96.dp.toPx() }
    LaunchedEffect(state.editEnd) {
        if (!state.editEnd) return@LaunchedEffect
        state.editEnd = false
        editor.end()
    }
    LaunchedEffect(state.editRequest) {
        if (!state.editRequest) return@LaunchedEffect
        state.editRequest = false
        editor.begin(state.app.store.home.value)
    }

    // How far down the notice at the top (an update) goes; 0 without one. Its touches are its own.
    var noticeHeight by remember { mutableStateOf(0) }
    // Gone once search or the drawer is over home: their field is at the top too.
    val covered by remember(state) { derivedStateOf { open() > 0.5f } }

    // In the dark theme, the wallpaper a little darker behind home, if asked: light ones read better.
    val dim = settings.dimWallpaper && !lightTheme
    Box(
        Modifier
            .fillMaxSize()
            .then(if (dim) Modifier.drawBehind { drawRect(Color.Black.copy(alpha = WallpaperDim)) } else Modifier)
            // Any touch off the open pill folds it, and does nothing else: a widget, an icon or a
            // button under it never sees that touch. A swipe still scrolls home (read below).
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    if (!state.musicOpen || down.position.y < noticeHeight) return@awaitEachGesture
                    val pill = state.app.store.home.value.firstOrNull { it.kind == BlockKind.Music }?.key
                    if (!touchFolds(current.musicAutoFold, editor.keyAt(down.position), pill)) return@awaitEachGesture
                    state.musicOpen = false
                    down.consume()
                    do {
                        val e = awaitPointerEvent(PointerEventPass.Initial)
                        e.changes.forEach { it.consume() }
                    } while (e.changes.any { it.pressed })
                }
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    // A swipe up on the notice sends it away: home would have scrolled instead.
                    if (down.position.y < noticeHeight) return@awaitEachGesture
                    if (down.position.y >= size.height - systemStrip) return@awaitEachGesture
                    val trying = state.trying
                    if (state.touring && trying == null || state.search.value > 0f || state.drawer.value > 0f) return@awaitEachGesture
                    // Editing: blocks are carried from here, the one gesture that neither moves
                    // nor restarts as blocks swap places (one of a block's own would, and drop it).
                    if (editor.editing) {
                        val key = editor.keyAt(down.position) ?: return@awaitEachGesture
                        // The clock and the pill aren't carried: a swipe over them scrolls home.
                        if (editor.fixed(key)) return@awaitEachGesture
                        val r = editor.bounds[key] ?: return@awaitEachGesture
                        // Its resize corner is its own.
                        val corner = with(density) { 64.dp.toPx() }
                        if (down.position.x > r.right - corner && down.position.y > r.bottom - corner && editor.selected == key) return@awaitEachGesture
                        if (editor.selected == key) {
                            // The chosen block moves at once.
                            while (true) {
                                val c = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id } ?: return@awaitEachGesture
                                if (!c.pressed) return@awaitEachGesture
                                if ((c.position - down.position).getDistance() > slop) { c.consume(); break }
                            }
                        } else {
                            // The others after a hold, so a swipe over them scrolls home.
                            val stayed = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                                while (true) {
                                    val c = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: return@withTimeoutOrNull false
                                    if (!c.pressed || (c.position - down.position).getDistance() > slop) return@withTimeoutOrNull false
                                }
                                @Suppress("UNREACHABLE_CODE") false
                            }
                            if (stayed != null) return@awaitEachGesture
                            view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                        }
                        editor.pick(key)
                        var last = down.position
                        while (true) {
                            val c = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id } ?: break
                            c.consume()
                            if (!c.pressed) break
                            editor.dragBy(c.position - last)
                            last = c.position
                        }
                        scope.launch { editor.drop(); editor.save(state.app.store) }
                        return@awaitEachGesture
                    }
                    val s = current
                    val height = size.height.toFloat()
                    val start = down.position
                    val tracker = VelocityTracker()
                    tracker.addPosition(down.uptimeMillis, start)
                    val threshold = with(density) { s.swipeDistance.dp.dp.toPx() }
                    val travel = threshold * 2.6f
                    val edge = with(density) { 36.dp.toPx() }
                    var dir = 0 // 1 down, -1 up
                    var fired = false
                    var dy = 0f
                    var downAction = SwipeDownAction.Nothing
                    var firstMove = start
                    // Long press: no move for the long press timeout. null = held long enough.
                    val moved: Boolean? = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                        var result = false
                        while (true) {
                            val c = awaitPointerEvent().changes.firstOrNull { it.id == down.id }
                            if (c == null || !c.pressed) {
                                result = false
                                // A tap: a second one, quick and close to the first, is a double tap.
                                // Taps a button or a widget took (next track, a task ticked) don't count.
                                val now = c?.uptimeMillis ?: down.uptimeMillis
                                val free = c?.isConsumed != true && !down.isConsumed
                                if (!free) lastTap[0] = 0
                                else if (s.doubleTap != HomeAction.Nothing && now - lastTap[0] < viewConfiguration.doubleTapTimeoutMillis * 1.4 &&
                                    (start - lastTapAt[0]).getDistance() < slop * 4
                                ) {
                                    lastTap[0] = 0
                                    tick(view, s.haptics)
                                    run(s.doubleTap)
                                } else {
                                    lastTap[0] = now
                                    lastTapAt[0] = start
                                }
                                break
                            }
                            tracker.addPosition(c.uptimeMillis, c.position)
                            if (abs(c.position.x - start.x) > slop || abs(c.position.y - start.y) > slop) { firstMove = c.position; result = true; break }
                        }
                        result
                    }
                    if (moved == null) {
                        if (trying != null && trying != TourGesture.Hold) return@awaitEachGesture
                        view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                        // Held anywhere: the menu, and nothing more until the finger is up, however
                        // it moves. Blocks are carried from "Edit home" only.
                        menuAt = start
                        menuBlock = if (trying == null) editor.keyAt(start) else null
                        while (true) {
                            val c = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id } ?: break
                            c.consume()
                            if (!c.pressed) break
                        }
                        return@awaitEachGesture
                    }
                    if (moved != true || trying != null && trying != TourGesture.SwipeDown) return@awaitEachGesture
                    // Set off sideways: it's for what's under the finger (the pill's cards), home
                    // doesn't scroll for it, however the finger wanders after.
                    if (abs(firstMove.x - start.x) > abs(firstMove.y - start.y)) return@awaitEachGesture
                    // On the open pill: the card's own (its list, the next card), home never moves for it.
                    if (pillKeeps(state.musicOpen, editor.keyAt(start))) return@awaitEachGesture
                    // On a widget's list with more to show that way: the list scrolls, not home
                    // (home took every vertical swipe, and lists in widgets never moved).
                    if (!editor.editing && app.untitledlauncher.system.WidgetView.takes(start.x, start.y, up = firstMove.y < start.y)) return@awaitEachGesture
                    // Only a swipe that starts with home at its top can open the drawer: one that
                    // scrolls back up to it stops there, and the next one opens.
                    val anchored = state.homeScroll.value == 0
                    // One hand on everything vertical: the column scrolls first; past its top, the
                    // rest of the swipe opens the drawer; past an end it can't open, it stretches.
                    // Taken before the widgets see it, so a widget never keeps half a swipe.
                    var past = 0f
                    while (true) {
                        val e = awaitPointerEvent(PointerEventPass.Initial)
                        val c = e.changes.firstOrNull { it.id == down.id } ?: break
                        tracker.addPosition(c.uptimeMillis, c.position)
                        if (dir == 0 && abs(c.position.y - start.y) > slop && abs(c.position.y - start.y) > abs(c.position.x - start.x)) dir = 1
                        if (!c.pressed) break
                        if (dir == 0) continue
                        c.consume()
                        var step = c.position.y - c.previousPosition.y
                        // Back from past the edge first, then the column again.
                        if (past != 0f) {
                            val next = past + step
                            if (next * past > 0f) { past = next; step = 0f } else { step = next; past = 0f }
                        }
                        if (step != 0f) {
                            val scrolled = state.homeScroll.dispatchRawDelta(-step)
                            past += step + scrolled
                        }
                        dy = past
                        val action = when {
                            dy <= 0f || !anchored -> SwipeDownAction.Nothing
                            s.topEdgeNotifications && start.y < edge -> SwipeDownAction.Notifications
                            !inZone(s.swipeZone, start.y, height) -> SwipeDownAction.Nothing
                            else -> s.swipeDown
                        }
                        downAction = action
                        when (action) {
                            SwipeDownAction.Search -> {
                                // The drawer comes down with the finger, its field ready for typing.
                                scope.launch {
                                    state.drawerFromTop = true
                                    state.drawer.snapTo((dy / travel).coerceIn(0f, 1f))
                                }
                                if (!fired && dy >= threshold) { fired = true; tick(view, s.haptics) }
                            }
                            SwipeDownAction.Notifications, SwipeDownAction.QuickSettings -> if (!fired && dy >= threshold) {
                                fired = true
                                Launch.expandStatusBar(context, action == SwipeDownAction.QuickSettings)
                            }
                            SwipeDownAction.Nothing -> {
                                fired = false
                                if (state.drawer.value > 0f) scope.launch { state.drawer.snapTo(0f) }
                                // Past an end: the column follows the finger less and less.
                                scope.launch { bounce.snapTo(rubber(dy, band)) }
                            }
                        }
                    }
                    dir = if (past > 0f) 1 else if (past < 0f) -1 else 0
                    if (bounce.value != 0f) scope.launch { bounce.animateTo(0f, BounceSpring) }
                    if (dir == 0) {
                        // Let go inside the column: it carries on with the flick, and hitting an end
                        // it overshoots a little and settles back.
                        val flick = -tracker.calculateVelocity().y
                        scope.launch {
                            var hit = 0f
                            state.homeScroll.scroll {
                                var last = 0f
                                androidx.compose.animation.core.AnimationState(0f, flick).animateDecay(decay) {
                                    val d = value - last
                                    last = value
                                    if (scrollBy(d) != d) { hit = velocity; cancelAnimation() }
                                }
                            }
                            if (hit != 0f) bounce.animateTo(0f, BounceSpring, initialVelocity = (-hit * 0.3f).coerceIn(-2500f, 2500f))
                        }
                    }
                    val v = tracker.calculateVelocity().y
                    val fling = with(density) { 900.dp.toPx() }
                    scope.launch {
                        // Decided by the swipe itself, not by how far the layer got: a quick flick
                        // ends before the layer has moved at all.
                        if (dir == 1 && downAction == SwipeDownAction.Search) {
                            if (fired || v > fling) state.openDrawer(focus = !state.touring) else state.closeDrawer()
                        }
                    }
                }
            },
    ) {
        // The home screen, pushed back and blurred as a layer opens over it.
        Column(
            Modifier
                .fillMaxSize()
                // Behind the tour, only its card is read (behind search and the drawer, home isn't drawn).
                .then(if (state.touring) Modifier.clearAndSetSemantics { } else Modifier)
                .graphicsLayer {
                    val e = state.enter.value
                    val open = open()
                    alpha = (1f - open) * (0.3f + 0.7f * e)
                    val sc = (1f - 0.06f * open) * (1.06f - 0.06f * e)
                    scaleX = sc; scaleY = sc
                    translationY = (state.search.value - state.drawer.value) * 48.dp.toPx() + bounce.value
                    // Blurred as it goes back: in the same layer, drawn, not composed.
                    if (Build.VERSION.SDK_INT >= 31 && open > 0.01f) {
                        val r = (14 * open).dp.toPx()
                        renderEffect = androidx.compose.ui.graphics.BlurEffect(r, r, androidx.compose.ui.graphics.TileMode.Clamp)
                        clip = true
                    } else {
                        renderEffect = null
                        clip = false
                    }
                }
                // Down to the screen's foot: what scrolls passes under the navigation bar, the
                // pinned search bar and the edit bar, with room left for them at its end.
                .windowInsetsPadding(WindowInsets.statusBarsIgnoringVisibility)
                .padding(horizontal = 20.dp),
        ) {
            androidx.compose.runtime.CompositionLocalProvider(LocalTorch provides torch, LocalCelebrate provides celebrate, LocalLightWallpaper provides (ink.shadow == null), LocalHomeActions provides homeActions) {
                HomeBlocks(state, settings, ink, editor)
            }
        }

        // Scrolled past the clock: it waits at the top, folded into one line.
        val folded by remember { derivedStateOf { state.homeScroll.value - editor.clockTop > with(density) { FOLD.toPx() } } }
        // A search bar above the clock that follows the scroll keeps the top: no folded line under it.
        val barOnTop = settings.searchBarFollows && settings.searchBar == SearchBarPosition.Top
        androidx.compose.animation.AnimatedVisibility(
            folded && !editor.editing && !barOnTop,
            Modifier.align(Alignment.TopStart).fillMaxWidth().graphicsLayer { alpha = 1f - open() },
            enter = fadeIn(MaterialTheme.motionScheme.fastEffectsSpec()) + slideInVertically(MaterialTheme.motionScheme.fastSpatialSpec()) { -it / 2 },
            exit = fadeOut(MaterialTheme.motionScheme.fastEffectsSpec()) + slideOutVertically(MaterialTheme.motionScheme.fastSpatialSpec()) { -it / 2 },
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.45f), Color.Transparent)))
                    .windowInsetsPadding(WindowInsets.statusBarsIgnoringVisibility)
                    .padding(start = 24.dp, end = 24.dp, top = 6.dp, bottom = 22.dp),
            ) { CompactClock(state.app, settings, ink) }
        }

        // Search above the drawer: opened from it, it comes over it.
        Box(Modifier.fillMaxSize().then(if (state.touring) Modifier.clearAndSetSemantics { } else Modifier)) {
            if (showDrawer) DrawerPanel(state, settings, drawerProgress)
            if (showSearch) SearchPanel(state, settings, searchProgress)
        }
        // An empty spot, for the tour to light up.
        if (state.touring) Box(Modifier.align(Alignment.Center).padding(horizontal = 24.dp).fillMaxWidth().height(150.dp).tourTarget(TourSpot.FREE))

        EditBar(editor, Modifier.align(Alignment.BottomCenter).windowInsetsPadding(WindowInsets.navigationBars).padding(bottom = 16.dp)) { adding = true }
        if (adding) AddBlockSheet(editor, state.app.store, onWidget = { widgetsOpen = true }) { adding = false }
        val home by state.app.store.home.collectAsStateWithLifecycle()
        val menuOn = menuBlock?.let { k -> home.firstOrNull { it.key == k } }
        val activity = androidx.activity.compose.LocalActivity.current
        val canSetUp = menuOn?.kind == BlockKind.Widget && remember(menuOn.widgetId) { state.app.widgets.canSetUp(menuOn.widgetId) }
        // Leaving home (recent apps, an app opening) closes the menu.
        androidx.lifecycle.compose.LifecycleEventEffect(androidx.lifecycle.Lifecycle.Event.ON_PAUSE) { if (!state.touring) menuAt = null }
        // Home darker behind the menu, as behind the open pill.
        val dimmed = androidx.compose.animation.core.animateFloatAsState(if (menuAt != null && !state.touring) PillDim else 0f, MaterialTheme.motionScheme.defaultEffectsSpec(), label = "behindMenu")
        Box(Modifier.fillMaxSize().drawBehind { if (dimmed.value > 0f) drawRect(Color.Black, alpha = dimmed.value) })
        HomeMenu(
            menuAt, menuOn,
            touring = state.touring,
            onEdit = { editor.begin(state.app.store.home.value) },
            onSetUp = if (canSetUp && activity != null) ({ state.app.widgets.setUp(activity, menuOn.widgetId) }) else null,
            onRemove = {
                val b = menuOn ?: return@HomeMenu
                if (b.kind == BlockKind.Widget) state.app.widgets.delete(b.widgetId)
                state.app.store.saveHome(state.app.store.home.value.filter { it.key != b.key })
            },
        ) { if (!state.touring) { menuAt = null; menuBlock = null } }
        // A widget just added: home goes into editing with it chosen and in view, ready to be
        // dragged where it belongs (it lands at the end of the widgets).
        if (widgetsOpen) WidgetsSheet(state.app, onAdded = { key ->
            editor.begin(state.app.store.home.value)
            editor.sync(state.app.store.home.value)
            editor.selected = key
        }) { widgetsOpen = false }
        UndoBar(state, Modifier.align(Alignment.BottomCenter))
        FamilyConfirm(state.captured, { state.captured = null }, Modifier.align(Alignment.BottomCenter).clearOf(WindowInsets.navigationBars.getBottom(density) + with(density) { CONFIRM_BOTTOM.toPx() }) { editor.bounds[BlockKind.Music.name] }) { state.undoCapture(view.context, it) }
        // "What's new" opens by itself once after an update, as in Untitled Notes; never during the tour.
        val version = state.app.versionName
        var whatsNew by remember { mutableStateOf(false) }
        LaunchedEffect(settings.tourDone, version) {
            if (settings.tourDone && version.isNotEmpty() && settings.whatsNew == WhatsNewMode.AfterUpdate && settings.lastSeenVersion != version) whatsNew = true
        }
        if (whatsNew) WhatsNewSheet(
            stringResource(R.string.app_name),
            R.drawable.ic_launcher_foreground,
            version,
            onDismiss = { whatsNew = false; state.app.store.updateSettings { it.copy(lastSeenVersion = version) } },
            onNeverShow = { whatsNew = false; state.app.store.updateSettings { it.copy(whatsNew = WhatsNewMode.Never, lastSeenVersion = version) } },
        )
        // Then staying up to date, one message at a time: never over the tour or "What's new".
        if (settings.tourDone && !whatsNew && !editor.editing && !covered) {
            androidx.compose.runtime.DisposableEffect(Unit) { onDispose { noticeHeight = 0 } }
            Box(Modifier.align(Alignment.TopCenter).onSizeChanged { noticeHeight = it.height }.graphicsLayer { alpha = (1f - 2f * open()).coerceIn(0f, 1f) }) {
                io.github.untitledapps.kit.updates.UpdatePrompts(LauncherUpdates, version, settings.updateChoices) { c -> state.app.store.updateSettings { it.with(c) } }
            }
        }
        io.github.untitledapps.kit.components.ConfettiBurst(burst)
        if (!settings.tourDone && settings.onboarded) HomeTour(state, settings, welcome, menuAt, onMenu = { menuAt = it; menuBlock = null }) {
            state.app.store.updateSettings { it.copy(tourDone = true) }
        }
        // Kept over home while its logo flies to the tour's card.
        if (onboarding || welcome.leaving) Onboarding(state.app, settings, welcome)
        if (welcome.leaving) LaunchedEffect(Unit) { welcome.play() }
    }
}

/** Whether a touch on [touched] (a block's key, null off them) folds the open pill, kept in [pill]. */
internal fun touchFolds(autoFold: Boolean, touched: String?, pill: String?): Boolean = autoFold && (touched == null || touched != pill)

/** Home's own gestures as TalkBack actions, for what's always on it to offer. */
internal val LocalHomeActions = androidx.compose.runtime.staticCompositionLocalOf { emptyList<CustomAccessibilityAction>() }

/** The search bar's ground: [rest] over the wallpaper, solid as home passes [under] it (0 to 1). */
internal fun barAlpha(rest: Float, under: Float) = rest + (1f - rest) * under.coerceIn(0f, 1f)

/** How far home scrolls before the clock folds into its one-line form at the top. */
internal val FOLD = 150.dp

/** How much darker the wallpaper gets behind home, when asked. */
internal const val WallpaperDim = 0.3f

private fun inZone(zone: SwipeZone, y: Float, height: Float) = when (zone) {
    SwipeZone.Anywhere -> true
    SwipeZone.TopHalf -> y < height / 2
    SwipeZone.BottomHalf -> y >= height / 2
}

private fun tick(view: View, enabled: Boolean) {
    if (!enabled) return
    view.performHapticFeedback(
        if (Build.VERSION.SDK_INT >= 34) HapticFeedbackConstants.GESTURE_THRESHOLD_ACTIVATE else HapticFeedbackConstants.KEYBOARD_TAP,
    )
}

/** At the foot, what it shows ending [margin] above it: raised just enough to stay above [other]'s place. */
private fun Modifier.clearOf(margin: Float, other: () -> androidx.compose.ui.geometry.Rect?): Modifier = layout { m, c ->
    val p = m.measure(c)
    layout(p.width, p.height) {
        val top = other()?.takeIf { it.height > 0f }?.top
        val bottom = coordinates?.let { it.positionInRoot().y + it.size.height }
        p.place(0, if (top == null || bottom == null) 0 else liftAbove(bottom, margin, top, 8.dp.toPx()))
    }
}

/** How far to move (up: negative) what ends [margin] above [bottom] for it to end [air] above [top]. */
internal fun liftAbove(bottom: Float, margin: Float, top: Float, air: Float): Int = minOf(0f, top - air - (bottom - margin)).toInt()

/** The search bar's pill, home's and the drawer's alike: the icon, then [content]. */
@Composable
internal fun SearchPill(onClick: () -> Unit, color: Color, modifier: Modifier = Modifier, content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit) {
    StyledSurface(onClick = onClick, shape = CircleShape, color = color, modifier = modifier.height(46.dp)) {
        Row(Modifier.padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Search, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.size(12.dp))
            content()
        }
    }
}

/**
 * The home search bar, as its sheet sets it ([LauncherSettings.barStyle], height, mic). The
 * see-through and outlined ones are in the wallpaper's ink; kept at the top over what scrolls
 * under it, they take on the filled one's ground ([fill]) so they stay readable.
 */
@Composable
internal fun HomeSearchBar(settings: LauncherSettings, ink: OnWallpaper, fill: () -> Float = { 0f }, onClick: () -> Unit) {
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    val style = settings.barStyle()
    val height = settings.searchBarHeight.coerceIn(40, 64).dp
    // Something passing under it: opaque, or its words would mix with the bar's.
    val ground = scheme.surfaceContainerHigh
    val onInk = style == app.untitledlauncher.data.SearchBarStyle.Clear || style == app.untitledlauncher.data.SearchBarStyle.Outline
    // The fill follows the scroll in the draw phase only; the words change ink once, halfway
    // (no recomposition each frame of a scroll).
    val fillNow by rememberUpdatedState(fill)
    val filled by remember { derivedStateOf { fillNow() > 0.5f } }
    val tint by androidx.compose.animation.animateColorAsState(
        when {
            style == app.untitledlauncher.data.SearchBarStyle.Tonal -> scheme.onSecondaryContainer
            onInk && !filled -> ink.color.copy(alpha = 0.85f)
            else -> scheme.onSurfaceVariant
        },
        MaterialTheme.motionScheme.fastEffectsSpec(), label = "barInk",
    )
    val shadow = if (onInk && !filled) ink.shadow else null
    val gestures = LocalHomeActions.current
    Row(
        Modifier.fillMaxWidth().height(height).clip(CircleShape).semantics { customActions = gestures }
            .drawBehind {
                when (style) {
                    app.untitledlauncher.data.SearchBarStyle.Filled -> drawRect(ground, alpha = barAlpha(0.86f, fill()))
                    app.untitledlauncher.data.SearchBarStyle.Tonal -> drawRect(scheme.secondaryContainer, alpha = barAlpha(0.92f, fill()))
                    else -> {
                        drawRect(ground, alpha = fill())
                        if (style == app.untitledlauncher.data.SearchBarStyle.Outline) {
                            val w = 1.5.dp.toPx()
                            drawRoundRect(
                                ink.color.copy(alpha = 0.6f * (1f - fill())), topLeft = Offset(w / 2, w / 2),
                                size = androidx.compose.ui.geometry.Size(size.width - w, size.height - w),
                                cornerRadius = androidx.compose.ui.geometry.CornerRadius(size.height / 2), style = androidx.compose.ui.graphics.drawscope.Stroke(w),
                            )
                        }
                    }
                }
                // Over something, the pill's edge comes with its solid ground.
                val over = fill()
                if (over > 0f) {
                    val w = 1.dp.toPx()
                    val edge = cardEdge(if (style == app.untitledlauncher.data.SearchBarStyle.Tonal) scheme.secondaryContainer else ground)
                    drawRoundRect(
                        edge.copy(alpha = edge.alpha * over), topLeft = Offset(w / 2, w / 2),
                        size = androidx.compose.ui.geometry.Size(size.width - w, size.height - w),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(size.height / 2), style = androidx.compose.ui.graphics.drawscope.Stroke(w),
                    )
                }
            }
            // A hold is home's (its menu): letting go after it must not open search too.
            .combinedClickable(onLongClick = {}, hapticFeedbackEnabled = false, onClick = onClick).padding(start = 18.dp, end = if (settings.searchBarMic) 6.dp else 18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.Search, null, tint = tint)
        Spacer(Modifier.size(12.dp))
        Text(
            stringResource(R.string.search_hint), Modifier.weight(1f), maxLines = 1,
            style = TextStyle(color = tint, shadow = shadow).merge(MaterialTheme.typography.bodyLarge),
        )
        if (settings.searchBarMic) {
            val label = stringResource(R.string.search_voice)
            androidx.compose.material3.IconButton(
                onClick = { Launch.intent(context, android.content.Intent(android.speech.RecognizerIntent.ACTION_WEB_SEARCH)) },
                modifier = Modifier.size(40.dp).testTag("bar_mic"),
            ) { Icon(Icons.Rounded.Mic, label, tint = tint) }
        }
    }
}

/** The date (a tap opens the calendar), and the next alarm when it rings within 12 hours. */
@Composable
internal fun DateLine(settings: LauncherSettings, ink: OnWallpaper, pill: Boolean) {
    val context = LocalContext.current
    val now by rememberMinuteClock()
    val date = remember(now) { DateFormat.format(bestPattern(java.util.Locale.getDefault(), "EEEEdMMMM"), now).toString() }
    // Not twice: with the alarm in the pill, the date doesn't repeat it.
    val inPill = settings.stackAlarm && pill
    val alarm = remember(now, inPill) { if (settings.alarmReminder && !inPill) Launch.nextAlarm(context) else null }
    Column {
        Text(
            date.replaceFirstChar { it.titlecase() },
            style = TextStyle(color = ink.color, shadow = ink.shadow).merge(MaterialTheme.typography.titleMedium),
            modifier = Modifier.clickable(remember { MutableInteractionSource() }, null) { Launch.calendar(context) },
        )
        val soon = alarm != null && alarm - now in 0..ALARM_WINDOW
        AnimatedVisibility(soon, enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) {
            if (alarm != null) AlarmChip(alarm, now, ink)
        }
    }
}

private const val ALARM_WINDOW = 12 * 3_600_000L

@Composable
private fun AlarmChip(at: Long, now: Long, ink: OnWallpaper) {
    val context = LocalContext.current
    val mins = ((at - now) / 60_000L).toInt()
    val inText = alarmIn(mins)
    val time = DateFormat.getTimeFormat(context).format(Date(at))
    StyledSurface(
        onClick = { Launch.alarms(context) },
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.7f),
        modifier = Modifier.padding(top = 14.dp),
    ) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Rounded.Alarm, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
            Text(stringResource(R.string.alarm_at, time, inText), style = MaterialTheme.typography.labelLarge)
        }
    }
}

/**
 * The locale's pattern for [skeleton] ("EEEdMMM" → "EEE, MMM d"). Straight from ICU: what Android's
 * DateFormat.getBestDateTimePattern answers on a phone, and what the screen tests get too.
 */
internal fun bestPattern(locale: java.util.Locale, skeleton: String): String =
    patterns.getOrPut(locale to skeleton) { android.icu.text.DateTimePatternGenerator.getInstance(locale).getBestPattern(skeleton) }

/** The patterns already found, by locale and skeleton: ICU is asked once for each. */
private val patterns = java.util.concurrent.ConcurrentHashMap<Pair<java.util.Locale, String>, String>()

/** The time the clocks show: the real one, or one fixed by the screen tests so their images stay the same. */
internal object ClockTime {
    @Volatile var fixed: Long? = null
    fun now(): Long = fixed ?: System.currentTimeMillis()
}

/**
 * The one minute clock of the screen, given at its root (MainActivity): every clock, card and
 * line reads this one instead of listening for the minute on its own.
 */
internal val LocalMinuteClock = androidx.compose.runtime.compositionLocalOf<androidx.compose.runtime.State<Long>?> { null }

/** The current time, updated on the minute: the screen's own clock, or one of its own where none is given (tests). */
@Composable
internal fun rememberMinuteClock(): androidx.compose.runtime.State<Long> = LocalMinuteClock.current ?: minuteClockSource()

/**
 * Listens for the minute (and for changes of the clock, the time zone, the next alarm) while the
 * screen is shown; away, nothing wakes it, and the time is read again on the way back.
 */
@Composable
internal fun minuteClockSource(): androidx.compose.runtime.State<Long> {
    val context = LocalContext.current
    val now = remember { mutableLongStateOf(ClockTime.now()) }
    androidx.lifecycle.compose.LifecycleStartEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, i: Intent) { now.longValue = ClockTime.now() }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_TIME_TICK); addAction(Intent.ACTION_TIME_CHANGED); addAction(Intent.ACTION_TIMEZONE_CHANGED)
            addAction(android.app.AlarmManager.ACTION_NEXT_ALARM_CLOCK_CHANGED)
        }
        androidx.core.content.ContextCompat.registerReceiver(context, receiver, filter, androidx.core.content.ContextCompat.RECEIVER_NOT_EXPORTED)
        now.longValue = ClockTime.now()
        onStopOrDispose { runCatching { context.unregisterReceiver(receiver) } }
    }
    return now
}

/** What the screen reads from the wallpaper: whether it wants dark text, and its main colors. */
@androidx.compose.runtime.Immutable
internal data class WallpaperLook(val darkText: Boolean = false, val colors: List<Color> = emptyList())

/** The wallpaper's look, followed once for the whole screen (given at its root, MainActivity). */
internal val LocalWallpaperLook = androidx.compose.runtime.compositionLocalOf<androidx.compose.runtime.State<WallpaperLook>?> { null }

/** The wallpaper's look: the screen's own, or one of its own where none is given (tests). */
@Composable
internal fun rememberWallpaperLook(): androidx.compose.runtime.State<WallpaperLook> = LocalWallpaperLook.current ?: wallpaperLookSource()

/**
 * Follows the wallpaper's colors (Android 8.1+) while the screen is shown, read again on the way
 * back: one listener for the clock's colors and the text's ink.
 */
@Composable
internal fun wallpaperLookSource(): androidx.compose.runtime.State<WallpaperLook> {
    val context = LocalContext.current
    val look = remember { mutableStateOf(WallpaperLook()) }
    androidx.lifecycle.compose.LifecycleStartEffect(context) {
        if (Build.VERSION.SDK_INT < 27) return@LifecycleStartEffect onStopOrDispose { }
        val wm = WallpaperManager.getInstance(context)
        fun read(colors: WallpaperColors?) {
            val dark = Build.VERSION.SDK_INT >= 31 && colors != null && (colors.colorHints and WallpaperColors.HINT_SUPPORTS_DARK_TEXT) != 0
            val next = WallpaperLook(dark, listOfNotNull(colors?.primaryColor, colors?.secondaryColor, colors?.tertiaryColor).map { Color(it.toArgb()) })
            if (next != look.value) look.value = next
        }
        read(runCatching { wm.getWallpaperColors(WallpaperManager.FLAG_SYSTEM) }.getOrNull())
        val listener = WallpaperManager.OnColorsChangedListener { colors, which -> if (which and WallpaperManager.FLAG_SYSTEM != 0) read(colors) }
        runCatching { wm.addOnColorsChangedListener(listener, Handler(Looper.getMainLooper())) }
        onStopOrDispose { runCatching { wm.removeOnColorsChangedListener(listener) } }
    }
    return look
}

/** Light text with a shadow, or dark text when the wallpaper says it is light (Android 8.1+). */
@Composable
private fun rememberWallpaperInk(): OnWallpaper {
    val dark = rememberWallpaperLook().value.darkText
    return if (dark) OnWallpaper(Color(0xFF1B1B1F), null)
    else OnWallpaper(Color.White, Shadow(Color.Black.copy(alpha = 0.35f), Offset(0f, 2f), 12f))
}

/** Whether a swipe begun on the block [key] is the pill's own: open, it keeps them all. */
internal fun pillKeeps(open: Boolean, key: String?): Boolean = open && key == BlockKind.Music.name

/** One line of the home menu; [danger]: in red. */
private class MenuEntry(val icon: androidx.compose.ui.graphics.vector.ImageVector, val label: Int, val danger: Boolean = false, val spot: String? = null, val run: () -> Unit)

/**
 * Long press on the home screen: one solid block with the pill's edge and shadow, so it reads over
 * any widget, home darker behind it. Held on a block, its own actions come first (customize the
 * widget, remove it); then home's; then settings, a thin line between them.
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun HomeMenu(
    at: Offset?,
    block: HomeBlock?,
    /** Shown by the tour: in home's own window, for it to light up its rows; they do nothing. */
    touring: Boolean,
    onEdit: () -> Unit,
    onSetUp: (() -> Unit)?,
    onRemove: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val groups = buildList {
        if (block != null && block.kind != BlockKind.Gap) add(listOfNotNull(
            onSetUp?.let { MenuEntry(Icons.Rounded.Palette, R.string.customize, run = it) },
            MenuEntry(Icons.Rounded.Delete, R.string.home_remove, danger = true, run = onRemove),
        ))
        add(listOf(
            // Widgets and the wallpaper are in there too.
            MenuEntry(Icons.Rounded.Edit, R.string.menu_edit_home, spot = TourSpot.EDIT, run = onEdit),
        ))
        add(listOf(
            MenuEntry(Icons.Rounded.Tune, R.string.menu_settings, spot = TourSpot.SETTINGS) { context.startActivity(SettingsActivity.intent(context, null)) },
            MenuEntry(Icons.Rounded.PhoneAndroid, R.string.menu_phone_settings) { Launch.intent(context, android.content.Intent(android.provider.Settings.ACTION_SETTINGS)) },
        ))
    }
    // Where it was opened, kept while it closes: it folds back to the finger (it went to the top
    // corner of the screen before, the place gone with the menu).
    val place = remember { arrayOf(Offset.Zero) }
    if (at != null) place[0] = at
    val open = at != null
    if (touring) {
        if (open) Box(Modifier.fillMaxSize().clearAndSetSemantics { }, contentAlignment = androidx.compose.ui.BiasAlignment(0f, -0.12f)) { MenuCard(groups, true, true, onDismiss) }
        return
    }
    Box(Modifier.offset { IntOffset(place[0].x.roundToInt(), place[0].y.roundToInt()) }.testTag("menu_anchor")) {
        androidx.compose.material3.DropdownMenuPopup(expanded = open, onDismissRequest = onDismiss) { MenuCard(groups, open, false, onDismiss) }
    }
}

/** The menu itself: a card of rows, coming from the finger one after the other. */
@Composable
private fun MenuCard(groups: List<List<MenuEntry>>, open: Boolean, touring: Boolean, onDismiss: () -> Unit) {
    val count = groups.sumOf { it.size }
    val fastSpatial = MaterialTheme.motionScheme.fastSpatialSpec<Float>()
    val fastEffects = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
    val scheme = MaterialTheme.colorScheme
    val ground = scheme.surfaceContainerHigh
    Surface(
        Modifier.padding(horizontal = 12.dp, vertical = 8.dp).testTag("home_menu"), shape = RoundedCornerShape(26.dp), color = ground,
        border = androidx.compose.foundation.BorderStroke(1.dp, cardEdge(ground)), shadowElevation = 8.dp,
    ) {
        Column(Modifier.width(androidx.compose.foundation.layout.IntrinsicSize.Max).widthIn(min = 236.dp, max = 320.dp)) {
            var row = 0
            groups.forEachIndexed { gi, entries ->
                if (gi > 0) androidx.compose.material3.HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.6f))
                for (e in entries) {
                    val n = row++
                    // The rows come one after the other from the finger, and go back the other way.
                    val shown = remember { androidx.compose.animation.core.Animatable(0f) }
                    androidx.compose.runtime.LaunchedEffect(open) {
                        if (open) { kotlinx.coroutines.delay(n * 30L); shown.animateTo(1f, fastSpatial) }
                        else { kotlinx.coroutines.delay((count - 1 - n) * 15L); shown.animateTo(0f, fastEffects) }
                    }
                    Row(
                        Modifier.fillMaxWidth()
                                .then(if (touring && e.spot != null) Modifier.tourTarget(e.spot) else Modifier)
                            .clickable(role = androidx.compose.ui.semantics.Role.Button) { if (!touring) { onDismiss(); e.run() } }
                            .graphicsLayer {
                                val v = shown.value.coerceIn(0f, 1f)
                                alpha = v
                                translationY = (1f - v) * -8.dp.toPx()
                            }
                            .heightIn(min = 54.dp).padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(Modifier.size(34.dp).background(if (e.danger) scheme.errorContainer else scheme.secondaryContainer, CircleShape), contentAlignment = Alignment.Center) {
                            Icon(e.icon, null, Modifier.size(20.dp), tint = if (e.danger) scheme.onErrorContainer else scheme.onSecondaryContainer)
                        }
                        Spacer(Modifier.width(14.dp))
                        Text(stringResource(e.label), style = MaterialTheme.typography.bodyLarge, color = if (e.danger) scheme.error else scheme.onSurface)
                    }
                }
            }
        }
    }
}

/** "Maps hidden · Undo", for a few seconds after a change that can be taken back. */
@Composable
private fun UndoBar(state: LauncherState, modifier: Modifier) {
    val u = state.undo
    val access = androidx.compose.ui.platform.LocalAccessibilityManager.current
    androidx.compose.runtime.LaunchedEffect(u) {
        if (u != null) { kotlinx.coroutines.delay(access?.calculateRecommendedTimeoutMillis(4500, containsText = true, containsControls = true) ?: 4500); if (state.undo === u) state.undo = null }
    }
    val last = remember { arrayOfNulls<LauncherState.Undo>(1) }
    if (u != null) last[0] = u
    androidx.compose.animation.AnimatedVisibility(
        u != null,
        modifier.windowInsetsPadding(WindowInsets.navigationBars).windowInsetsPadding(WindowInsets.ime).padding(16.dp),
        enter = androidx.compose.animation.slideInVertically(spring(Spring.DampingRatioLowBouncy, Spring.StiffnessMediumLow)) { it } + androidx.compose.animation.fadeIn(),
        exit = androidx.compose.animation.slideOutVertically { it } + androidx.compose.animation.fadeOut(),
    ) {
        val shown = last[0] ?: return@AnimatedVisibility
        Surface(Modifier.semantics { liveRegion = androidx.compose.ui.semantics.LiveRegionMode.Polite }, shape = CircleShape, color = MaterialTheme.colorScheme.inverseSurface, contentColor = MaterialTheme.colorScheme.inverseOnSurface, shadowElevation = 6.dp) {
            Row(Modifier.padding(start = 20.dp, end = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(shown.message, style = MaterialTheme.typography.bodyMedium)
                androidx.compose.material3.TextButton(onClick = { shown.undo(); state.undo = null }) {
                    Text(stringResource(R.string.undo), color = MaterialTheme.colorScheme.inversePrimary)
                }
            }
        }
    }
}

/** Material's overscroll: a short stretch, settling back without a wobble. */
private val BounceSpring = spring<Float>(dampingRatio = 0.62f, stiffness = 420f)

/** How far the column goes for [d] pulled past an end: less and less, at most [band]. */
private fun rubber(d: Float, band: Float) = kotlin.math.sign(d) * band * (1f - 1f / (1f + kotlin.math.abs(d) / band / 2f))

/** "in 2 h 10", "in 40 min", and in its last minute "about to ring" (not "in 0 min"). */
@Composable
internal fun alarmIn(mins: Int): String = when {
    mins >= 60 -> stringResource(R.string.alarm_in_hours, mins / 60, mins % 60)
    mins <= 0 -> stringResource(R.string.alarm_any_moment)
    else -> stringResource(R.string.alarm_in_minutes, mins)
}

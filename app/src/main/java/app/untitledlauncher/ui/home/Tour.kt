package app.untitledlauncher.ui.home

import androidx.annotation.StringRes
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.untitledlauncher.R
import app.untitledlauncher.data.LauncherSettings
import app.untitledlauncher.data.SwipeDownAction
import app.untitledlauncher.search.Result
import app.untitledlauncher.search.SearchIndex
import app.untitledlauncher.search.Text as Words
import app.untitledlauncher.ui.LauncherState
import app.untitledlauncher.ui.components.AppIcon
import app.untitledlauncher.ui.components.rememberIconLook
import io.github.untitledapps.kit.components.endless
import io.github.untitledapps.kit.tour.TOUR_PAGE_DELAY_MS
import io.github.untitledapps.kit.tour.Tour
import io.github.untitledapps.kit.tour.TourGesture
import io.github.untitledapps.kit.tour.TourInvite
import io.github.untitledapps.kit.tour.TourOverlay
import io.github.untitledapps.kit.tour.TourStep
import io.github.untitledapps.kit.welcome.Welcome
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** What the tour lights up, each marked with [io.github.untitledapps.kit.tour.tourTarget]. */
internal object TourSpot {
    /** An empty spot in the middle of home. */
    const val FREE = "free"
    const val BAR = "drawer-bar"
    const val APP = "drawer-app"
    const val TOP = "top-result"
    const val CLOCK = "clock"
    const val PILL = "pill"
    const val EDIT = "menu-edit"
    const val SETTINGS = "menu-settings"
}

/** What has to be on screen for a step. */
internal enum class Scene { Home, Drawer, Search, Menu }

internal class HomeTourStep(
    val scene: Scene, target: String, @StringRes title: Int, @StringRes body: Int,
    gesture: TourGesture? = null, content: (@Composable () -> Unit)? = null,
) : TourStep(target, title, body, gesture, content)

/**
 * The steps. A gesture is only to be tried where it does something: the swipe down when it brings
 * the apps ([swipes]), the pill's when it has another card ([cards]).
 */
internal fun tourSteps(swipes: Boolean, cards: Int, typing: @Composable () -> Unit): List<HomeTourStep> = listOf(
    HomeTourStep(Scene.Home, TourSpot.FREE, R.string.tour_apps, R.string.tour_apps_text, TourGesture.SwipeDown.takeIf { swipes }),
    HomeTourStep(Scene.Drawer, TourSpot.BAR, R.string.tour_type, R.string.tour_type_text, content = typing),
    HomeTourStep(Scene.Search, TourSpot.TOP, R.string.tour_more, R.string.tour_more_text),
    HomeTourStep(Scene.Drawer, TourSpot.APP, R.string.tour_app, R.string.tour_app_text, TourGesture.Hold),
    HomeTourStep(Scene.Home, TourSpot.CLOCK, R.string.tour_clock, R.string.tour_clock_text),
    HomeTourStep(Scene.Home, TourSpot.PILL, R.string.tour_pill, R.string.tour_pill_text, TourGesture.SwipeLeft.takeIf { cards > 1 }),
    HomeTourStep(Scene.Home, TourSpot.FREE, R.string.tour_hold, R.string.tour_hold_text, TourGesture.Hold),
    HomeTourStep(Scene.Menu, TourSpot.EDIT, R.string.tour_edit, R.string.tour_edit_text),
    HomeTourStep(Scene.Menu, TourSpot.SETTINGS, R.string.tour_settings, R.string.tour_settings_text),
)

/** The sum the tour types in search: its answer is there before Enter. */
private const val SUM = "12*8"

/**
 * After the first screen: "Take the tour?", then the tour, one thing lit up at a time on the real
 * screen. Nothing moves on by itself: Next does, or the gesture asked for once it's done.
 * [menuAt] is home's menu, open or not; [onDone] is final, whatever was answered.
 */
@Composable
internal fun HomeTour(state: LauncherState, settings: LauncherSettings, welcome: Welcome, menuAt: Offset?, onMenu: (Offset?) -> Unit, onDone: () -> Unit) {
    fun finish() {
        Tour.step = null
        // Not in the tour's own scope: it goes before everything is closed.
        state.post { closeAll() }
        onMenu(null)
        onDone()
    }
    DisposableEffect(Unit) { onDispose { state.trying = null; state.sheetOpen = false } }
    val index = Tour.step
    if (index == null) {
        TourInvite(welcome, R.drawable.ic_launcher_foreground, onStart = { Tour.step = 0 }, onDecline = ::finish)
        return
    }
    val swipes = settings.swipeDown == SwipeDownAction.Search
    val cards = state.pillCards
    val steps = remember(swipes, cards > 1) { tourSteps(swipes, cards) { TypingDemo(state, settings) } }
    val step = steps[index.coerceIn(steps.indices)]
    // The step whose screen is ready: until then the hole and the card are away.
    var ready by remember { mutableStateOf<Int?>(null) }
    // The gesture was done: the tour stands aside while what it brought is seen.
    var tried by remember(index) { mutableStateOf(false) }
    val moving = ready != index || tried
    val menu = androidx.compose.runtime.rememberUpdatedState(menuAt)
    fun next(from: Int) { if (Tour.step == from) { ready = null; Tour.step = from + 1 } }

    LaunchedEffect(index) {
        // The card goes out first.
        delay(TOUR_PAGE_DELAY_MS)
        if (step.scene != Scene.Menu) onMenu(null)
        when (step.scene) {
            Scene.Home -> { state.closeAll(); state.homeScroll.animateScrollTo(0) }
            Scene.Drawer -> if (state.search.value > 0f) coroutineScope {
                launch { state.closeSearch() }
                state.drawer.animateTo(1f)
            } else state.openDrawer()
            Scene.Search -> {
                state.onQuery(TextFieldValue(SUM))
                state.openSearch()
                withTimeoutOrNull(1_500) { snapshotFlow { state.results.firstOrNull() is Result.Answer }.first { it } }
            }
            Scene.Menu -> { state.closeAll(); if (menu.value == null) onMenu(Offset.Zero) }
        }
        ready = index
    }
    val gesture = step.gesture.takeIf { ready == index }
    SideEffect { state.trying = gesture.takeIf { !tried } }
    LaunchedEffect(index, gesture) {
        when (gesture ?: return@LaunchedEffect) {
            TourGesture.SwipeDown -> snapshotFlow { state.drawer.value == 1f && !state.drawer.isRunning }.first { it }
            TourGesture.SwipeLeft -> {
                val from = state.pill?.shownKey?.value
                snapshotFlow { state.pill?.let { it.swiped.value && it.shownKey.value != from } == true }.first { it }
                // The time to see the card that came.
                tried = true
                delay(900)
            }
            TourGesture.Hold -> if (step.scene == Scene.Drawer) {
                snapshotFlow { state.sheetOpen }.first { it }
                // The app's sheet: the time to read it, or until it's put away.
                tried = true
                withTimeoutOrNull(3_000) { snapshotFlow { state.sheetOpen }.first { !it } }
                state.sheetOpen = false
            } else snapshotFlow { menu.value != null }.first { it }
        }
        next(index)
    }
    TourOverlay(steps, index.coerceIn(steps.indices), moving, onNext = { next(index) }, onEnd = ::finish)
}

/** An app of this phone, and the two letters that find it: one no other app starts with, if there is. */
internal fun typedFor(index: SearchIndex?): Pair<Result.App, String>? {
    val apps = index?.appItems.orEmpty().mapNotNull { it.result as? Result.App }
        .map { it to Words.normalize(it.name).take(2) }
        .filter { (_, q) -> q.length == 2 && q.all(Char::isLetter) }
    val byStart = apps.groupBy { it.second }
    return apps.firstOrNull { byStart.getValue(it.second).size == 1 } ?: apps.firstOrNull()
}

/** Two letters typed, and the app they find coming under them, again and again. */
@Composable
private fun TypingDemo(state: LauncherState, settings: LauncherSettings) {
    val (app, word) = remember(state.index) { typedFor(state.index) } ?: return
    var typed by remember { mutableIntStateOf(0) }
    LaunchedEffect(word) {
        endless { while (true) {
            typed = 0
            delay(700)
            while (typed < word.length) { delay(420); typed++ }
            delay(2600)
        } }
    }
    val blink = rememberInfiniteTransition(label = "caret")
    val caret by blink.animateFloat(1f, 0f, infiniteRepeatable(tween(530, easing = LinearEasing), RepeatMode.Reverse), label = "caretAlpha")
    val found by animateFloatAsState(if (typed == word.length) 1f else 0f, tween(240), label = "found")
    val c = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().clearAndSetSemantics { }) {
        Surface(shape = RoundedCornerShape(16.dp), color = c.surfaceContainerHighest, modifier = Modifier.fillMaxWidth()) {
            Row(Modifier.heightIn(min = 48.dp).padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(word.take(typed), style = MaterialTheme.typography.bodyLarge, maxLines = 1)
                Box(Modifier.padding(start = 1.dp).size(2.dp, 20.dp).graphicsLayer { alpha = caret }.background(c.primary))
            }
        }
        // Its place is kept while it's hidden: the card's buttons stay where they are.
        Surface(
            shape = CircleShape, color = c.secondaryContainer, contentColor = c.onSecondaryContainer,
            modifier = Modifier.padding(top = 8.dp).graphicsLayer { alpha = found; scaleX = 0.7f + 0.3f * found; scaleY = scaleX; transformOrigin = TransformOrigin(0f, 0.5f) },
        ) {
            Row(Modifier.padding(start = 6.dp, end = 14.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                AppIcon(app.app, rememberIconLook(settings, 24.dp), 24.dp, badge = false)
                Spacer(Modifier.width(8.dp))
                Text(app.name, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

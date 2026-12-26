@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package app.untitledlauncher.ui.search

import androidx.compose.ui.semantics.contentDescription
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.focus.focusRequester
import app.untitledlauncher.data.DrawerBarPosition
import kotlin.math.roundToInt
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.togetherWith
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.runtime.derivedStateOf
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.zIndex
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import app.untitledlauncher.ui.theme.Look
import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.semantics.Role
import androidx.compose.runtime.saveable.rememberSaveable
import app.untitledlauncher.search.WorkProfile
import app.untitledlauncher.R
import app.untitledlauncher.data.LauncherSettings
import app.untitledlauncher.search.Result
import app.untitledlauncher.ui.LauncherState
import app.untitledlauncher.ui.home.TourSpot
import io.github.untitledapps.kit.tour.tourTarget
import app.untitledlauncher.ui.components.AppIcon
import app.untitledlauncher.ui.components.IconBounds
import app.untitledlauncher.ui.components.rememberIconLook
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** All apps, A to Z, rising from the bottom with the finger (swipe up). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DrawerPanel(state: LauncherState, settings: LauncherSettings, progress: () -> Float) {
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val prefs by state.store.prefs.collectAsStateWithLifecycle()
    val index = state.index
    val apps = remember(index, prefs) { index?.drawer(prefs).orEmpty() }
    // With a work profile, two lists: its apps on their own tab. The favorites, of both, show on each.
    val work by state.app.apps.work.collectAsStateWithLifecycle()
    var atWork by rememberSaveable { mutableStateOf(false) }
    if (work == null) atWork = false
    // It opens on the personal ones.
    LaunchedEffect(Unit) { androidx.compose.runtime.snapshotFlow { progress() <= 0f }.collect { if (it) atWork = false } }
    // A favorite shows by the bar only: the list goes without it.
    val (favorites, both) = remember(apps, settings.drawerFavorites, settings.drawerColumns) { drawerSplit(apps, settings.drawerFavorites, settings.drawerColumns) }
    val rest = remember(both, atWork) { both.filter { it.app.work == atWork } }
    /** What the list holds before its first app: the favorites, when they're its first rows. */
    val lead = (if (settings.drawerBar == DrawerBarPosition.Top && favorites.isNotEmpty()) 1 else 0) + (if (atWork) 1 else 0)
    var sheetFor by remember { mutableStateOf<Result.App?>(null) }
    // The tour asks for an app to be held, sees its sheet, then puts it away.
    LaunchedEffect(sheetFor) { state.sheetOpen = sheetFor != null }
    LaunchedEffect(state.sheetOpen) { if (!state.sheetOpen) sheetFor = null }
    val grid = rememberLazyGridState()
    val here = remember(apps, atWork) { apps.filter { it.app.work == atWork } }
    val letters = remember(here) { here.map { letterOf(it.name) }.distinct() }
        // The letter index: the finger on it hides the grid and shows that letter's apps beside it.
    var pickedLetter by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(atWork) { pickedLetter = null; grid.scrollToItem(0) }
    var scrubbing by remember { mutableStateOf(false) }
    var fingerY by remember { mutableFloatStateOf(0f) }
    var boxTop by remember { mutableFloatStateOf(0f) }
    var boxHeight by remember { androidx.compose.runtime.mutableIntStateOf(0) }
    val hidden by animateFloatAsState(if (pickedLetter != null) 1f else 0f, MaterialTheme.motionScheme.defaultEffectsSpec(), label = "scrub")
    BackHandler(pickedLetter != null) { pickedLetter = null }
    val scheme = MaterialTheme.colorScheme

    // Swiping down with the list at its top pulls the drawer down with the finger, back home.
    val density = LocalDensity.current
    val travel = with(density) { (settings.swipeDistance.dp.dp * 2.6f).toPx() }
    val fling = with(density) { 900.dp.toPx() }
    val pull = remember { floatArrayOf(1f) }
    val keyboard = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    val focusManager = androidx.compose.ui.platform.LocalFocusManager.current
    // Which way it's being pulled away: down (1), or up past the end of the apps (-1).
    val way = remember { floatArrayOf(1f) }
    fun pullBy(dy: Float) {
        if (state.touring) return
        // It goes the finger's way, whichever way it came in.
        if (pull[0] >= 1f) {
            way[0] = if (dy > 0f) 1f else -1f
            state.drawerFromTop = way[0] < 0f
        }
        pull[0] = (pull[0] - way[0] * dy / travel).coerceIn(0f, 1f)
        val to = pull[0]
        scope.launch { state.drawer.snapTo(to) }
    }
    fun release(velocity: Float) {
        if (pull[0] >= 1f) return
        val close = pull[0] < 0.8f || way[0] * velocity > fling
        pull[0] = 1f
        scope.launch { if (close) state.closeDrawer() else state.openDrawer() }
    }
    val backHome = remember(travel) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                // Already pulled down: the finger keeps the drawer, both ways, before the list.
                if (source != NestedScrollSource.UserInput || pull[0] >= 1f) return Offset.Zero
                pullBy(available.y)
                return Offset(0f, available.y)
            }
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                // Scrolling the apps puts the keyboard away, so it hides none of them.
                if (source == NestedScrollSource.UserInput && consumed.y != 0f && state.drawerFocus) {
                    state.drawerFocus = false
                    focusManager.clearFocus()
                    keyboard?.hide()
                }
                // Past either end of the apps, the swipe takes the drawer away: down at the top, up at the bottom.
                if (source != NestedScrollSource.UserInput || available.y == 0f) return Offset.Zero
                pullBy(available.y)
                return Offset(0f, available.y)
            }
            override suspend fun onPreFling(available: Velocity): Velocity {
                if (pull[0] >= 1f) return Velocity.Zero
                release(available.y)
                return available
            }
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .drawBehind { drawRect(Look.veil(scheme.surface, progress().coerceIn(0f, 1f))) }
            // With the keyboard up, a bar at the foot sits on it, and drops back when it goes.
            .windowInsetsPadding(WindowInsets.statusBarsIgnoringVisibility.union(WindowInsets.navigationBars).union(WindowInsets.ime))
            .onGloballyPositioned { boxTop = it.positionInRoot().y; boxHeight = it.size.height },
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .nestedScroll(backHome)
                // Above the list (the search bar), a plain drag does the same.
                .draggable(
                    rememberDraggableState { dy -> pullBy(dy) },
                    Orientation.Vertical,
                    enabled = !state.touring,
                    onDragStopped = { v -> release(v) },
                )
                .graphicsLayer {
                    val p = progress()
                    alpha = p.coerceIn(0f, 1f)
                    // Opened by a swipe down it comes from above; otherwise, and pulled away, from below.
                    translationY = (1f - p) * 48.dp.toPx() * (if (state.drawerFromTop) -1f else 1f)
                },
        ) {
          Column(Modifier.weight(1f).graphicsLayer { alpha = 1f - hidden }) {
            val barBottom = settings.drawerBar == DrawerBarPosition.Bottom
            val bar: @Composable () -> Unit = {
            app.untitledlauncher.ui.home.SearchPill(
                onClick = { scope.launch { state.openSearch() } },
                color = scheme.surfaceContainerHigh,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp).then(if (state.touring) Modifier.tourTarget(TourSpot.BAR) else Modifier).fillMaxWidth(),
            ) {
                    // A real field, with the keyboard when the drawer came by a swipe down: the first
                    // letter typed hands over to search, the field staying where it is.
                    val focus = remember { androidx.compose.ui.focus.FocusRequester() }
                    LaunchedEffect(state.drawerFocus) {
                        if (!state.drawerFocus) return@LaunchedEffect
                        androidx.compose.runtime.snapshotFlow { progress() >= 0.99f }.first { it }
                        runCatching { focus.requestFocus() }
                    }
                    Box(Modifier.weight(1f)) {
                        androidx.compose.foundation.text.BasicTextField(
                            // The search's own text: the letters typed while search takes over go on
                            // after the first (kept empty here, the second one was lost).
                            value = state.query,
                            onValueChange = { t ->
                                val typed = t.text != state.query.text && t.text.isNotEmpty()
                                state.onQuery(t)
                                if (typed && state.search.targetValue == 0f && !state.handing) { state.handing = true; scope.launch { state.openSearch() } }
                            },
                            keyboardOptions = searchKeyboard(settings),
                            // Enter before search has taken the keyboard.
                            keyboardActions = androidx.compose.foundation.text.KeyboardActions { if (settings.enterLaunches && state.query.text.isNotEmpty()) state.enter { state.open(view, it, null, fromSearch = true) } else keyboard?.hide() },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(color = scheme.onSurface),
                            cursorBrush = androidx.compose.ui.graphics.SolidColor(scheme.primary),
                            modifier = Modifier.fillMaxWidth().focusRequester(focus),
                        )
                        if (state.query.text.isEmpty()) Text(pluralStringResource(R.plurals.search_apps, apps.size, apps.size), maxLines = 1, overflow = TextOverflow.Ellipsis, color = scheme.onSurfaceVariant, style = MaterialTheme.typography.bodyLarge)
                    }
            }
            }
            // The bar floats over the apps, which scroll on behind it: no strip of its own.
            var barHeight by remember { mutableStateOf(0) }
            var favsHeight by remember { mutableStateOf(0) }
            val edge = with(density) { barHeight.toDp() }.coerceAtLeast(BarHeight)
            val favs: @Composable (Modifier) -> Unit = { m ->
                DrawerFavorites(
                    favorites, settings, rememberIconLook(settings, settings.iconSize.dp.dp), progress, m,
                    onOpen = { a, b -> state.open(view, a, b, fromSearch = false) },
                    onSheet = { sheetFor = it },
                    onMove = { from, to ->
                        state.store.updateSettings { st -> st.copy(drawerFavorites = moveFavorite(st.drawerFavorites, favorites.map { it.app.key }, from, to)) }
                    },
                )
            }
            // With the bar at the foot, the favorites sit just above it and go down behind it as the
            // apps scroll, back once the list is back at its start. How far they've gone:
            val low = barBottom && favorites.isNotEmpty()
            val gone = { if (!low) 0 else if (grid.firstVisibleItemIndex > 0) favsHeight + barHeight else grid.firstVisibleItemScrollOffset.coerceAtMost(favsHeight + barHeight) }
            // Too few apps to scroll the favorites away: room is kept for them under the last ones.
            val short by remember(low, rest.size, settings.drawerColumns) {
                derivedStateOf {
                    val info = grid.layoutInfo
                    val cell = info.visibleItemsInfo.maxOfOrNull { it.size.height } ?: 0
                    val rows = (rest.size + settings.drawerColumns - 1) / settings.drawerColumns
                    low && rows * (cell + info.mainAxisItemSpacing) - info.viewportSize.height < favsHeight + cell
                }
            }
            val foot = 24.dp + if (barBottom) edge + (if (short) with(density) { favsHeight.toDp() } else 0.dp) else 0.dp
            Box(Modifier.weight(1f)) {
            Row(Modifier.fillMaxSize()) {
                val look = rememberIconLook(settings, settings.iconSize.dp.dp)
                LazyVerticalGrid(
                    columns = GridCells.Fixed(settings.drawerColumns),
                    state = grid,
                    userScrollEnabled = !state.touring,
                    modifier = Modifier.weight(1f).fillMaxHeight()
                        // The apps end where the favorites begin: these need no ground of their own.
                        .drawWithContent {
                            val end = if (low) size.height - barHeight - favsHeight + gone() else size.height
                            clipRect(bottom = end.coerceIn(0f, size.height)) { this@drawWithContent.drawContent() }
                        }
                        .padding(end = 22.dp),
                    contentPadding = PaddingValues(start = 8.dp, end = 0.dp, top = 8.dp + if (barBottom) 0.dp else edge, bottom = foot),
                    verticalArrangement = Arrangement.spacedBy(settings.drawerSpacing.dp.dp),
                ) {
                    // With the bar on top, they're the list's first rows and go up with it.
                    if (!barBottom && favorites.isNotEmpty()) item(key = "favorites", span = { GridItemSpan(maxLineSpan) }) { favs(Modifier) }
                    if (atWork) item(key = "work", span = { GridItemSpan(maxLineSpan) }) { work?.let { WorkRow(it, rest.isEmpty() && favorites.none { f -> f.app.work }) } }
                    itemsIndexed(rest, key = { _, a -> a.id }) { i, a ->
                        DrawerCell(a, settings, look, (if (state.touring && i == 0) Modifier.tourTarget(TourSpot.APP) else Modifier).shifted(rowShift(i, settings.drawerColumns, rest.size)).graphicsLayer {
                            // From the finger: the apps nearest the bar come first, the farthest last.
                            val p = progress().coerceIn(0f, 1f)
                            if (p >= 1f) return@graphicsLayer
                            val info = grid.layoutInfo
                            val item = info.visibleItemsInfo.firstOrNull { it.index == i + lead } ?: return@graphicsLayer
                            val w = info.viewportSize.width.toFloat()
                            val h = info.viewportSize.height.toFloat()
                            val d = fromFinger(item.offset.x + item.size.width / 2f, item.offset.y + item.size.height / 2f, w, h, barBottom)
                            entry(this, p, d)
                        }, onClick = { b -> state.open(view, a, b, fromSearch = false) }, onLongClick = { sheetFor = a })
                    }
                }
            }
            if (low) favs(
                Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = edge)
                    .onSizeChanged { favsHeight = it.height }
                    .offset { IntOffset(0, gone()) }
                    .graphicsLayer { alpha = if (favsHeight == 0) 1f else 1f - (gone().toFloat() / favsHeight).coerceIn(0f, 1f).let { it * it } }
                    // A swipe that starts on them scrolls the apps too.
                    .scrollable(grid, Orientation.Vertical, reverseDirection = true)
                    .padding(start = 8.dp, end = 22.dp),
            )
            Box(Modifier.align(if (barBottom) Alignment.BottomCenter else Alignment.TopCenter).onSizeChanged { barHeight = it.height }) {
                if (work == null) bar() else Column {
                    if (barBottom) WorkTabs(atWork) { atWork = it }
                    bar()
                    if (!barBottom) WorkTabs(atWork) { atWork = it }
                }
            }
            }
          }
        }
        // The letter index, A to Z: a touch or a slide picks a letter, its apps show by the finger.
        // As tall as the room between the bars allows: with the keyboard up on a small screen, smaller letters.
        val letterLine = with(density) { minOf(13.sp.toPx(), (boxHeight - 2 * BarHeight.toPx()).coerceAtLeast(27 * 7.dp.toPx()) / 27f).toSp() }
        val all = remember { ('A'..'Z').map { it.toString() } + "#" }
        var indexTop by remember { mutableFloatStateOf(0f) }
        var indexHeight by remember { mutableFloatStateOf(1f) }
        Column(
            Modifier
                .align(Alignment.CenterEnd)
                .width(26.dp)
                .graphicsLayer { alpha = progress().coerceIn(0f, 1f) }
                .onGloballyPositioned { indexTop = it.positionInRoot().y; indexHeight = it.size.height.toFloat() }
                .pointerInput(letters, rest, lead) {
                    fun pick(at: Float) {
                        // Past A or past #, the finger keeps to the end of the column.
                        val y = at.coerceIn(0f, indexHeight - 1f)
                        fingerY = indexTop - boxTop + y
                        val raw = all[(y / indexHeight * all.size).toInt().coerceIn(0, all.lastIndex)]
                        // A letter with no app: the nearest one that has some.
                        val l = if (raw in letters) raw else letters.minByOrNull { kotlin.math.abs(all.indexOf(it) - all.indexOf(raw)) } ?: return
                        if (l != pickedLetter) {
                            pickedLetter = l
                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            // A letter whose apps are all favorites has nowhere to go in the list.
                            val target = rest.indexOfFirst { letterOf(it.name) == l }
                            if (target >= 0) scope.launch { grid.scrollToItem(target + lead) }
                        }
                    }
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        down.consume()
                        scrubbing = true
                        pick(down.position.y)
                        while (true) {
                            val e = awaitPointerEvent()
                            val c = e.changes.firstOrNull { it.id == down.id } ?: break
                            if (!c.pressed) break
                            c.consume()
                            pick(c.position.y)
                        }
                        scrubbing = false
                    }
                }
                .padding(vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            for (l in all) {
                val on = l in letters
                Text(
                    l,
                    fontSize = letterLine * (11f / 13f),
                    lineHeight = letterLine,
                    fontWeight = FontWeight.Light,
                    color = scheme.onSurface.copy(alpha = when { l == pickedLetter -> 0.25f; on -> 0.75f; else -> 0.3f }),
                )
            }
        }
        // The picked letter's apps, by the finger: a big letter, then the apps, from the right.
        val shown = pickedLetter
        AnimatedVisibility(
            shown != null,
            Modifier.fillMaxSize(),
            enter = fadeIn(MaterialTheme.motionScheme.fastEffectsSpec()),
            exit = fadeOut(MaterialTheme.motionScheme.fastEffectsSpec()),
        ) {
            var last by remember { mutableStateOf("A") }
            if (shown != null) last = shown
            val y by animateFloatAsState(fingerY, spring(dampingRatio = 0.8f, stiffness = 900f), label = "scrubY")
            Box(
                Modifier
                    .fillMaxSize()
                    // Let go, the apps stay: a tap on one opens it, a tap elsewhere goes back.
                    .pointerInput(Unit) { detectTapGestures { if (!scrubbing) pickedLetter = null } },
            ) {
                val inLetter = remember(here, last) { here.filter { letterOf(it.name) == last } }
                val small = 44.dp
                val smallLook = rememberIconLook(settings, small)
                var appsHeight by remember { androidx.compose.runtime.mutableIntStateOf(0) }
                Column(
                    Modifier
                        .align(Alignment.TopEnd)
                        .padding(end = 34.dp)
                        .widthIn(max = 300.dp)
                        // By the finger, whole on the screen: the last letters' apps went below it.
                        .offset { IntOffset(0, (y - 44.dp.toPx()).roundToInt().coerceIn(0, (boxHeight - appsHeight).coerceAtLeast(0))) }
                        .onSizeChanged { appsHeight = it.height }
                        .verticalScroll(androidx.compose.foundation.rememberScrollState()),
                    horizontalAlignment = Alignment.End,
                ) {
                    AnimatedContent(last, transitionSpec = { (fadeIn() + scaleIn(initialScale = 0.8f)) togetherWith fadeOut() }, label = "letter") { l ->
                        Text(l, fontSize = 30.sp, fontWeight = FontWeight.Medium, color = scheme.onSurface, modifier = Modifier.padding(end = 14.dp, bottom = 10.dp))
                    }
                    AnimatedContent(inLetter, transitionSpec = { fadeIn(tween(160)) togetherWith fadeOut(tween(120)) }, label = "letterApps") { list ->
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            maxItemsInEachRow = 4,
                        ) {
                            for (a in list) {
                                val b = remember { IconBounds() }
                                val press = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                                Column(
                                    Modifier
                                        .width(66.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .combinedClickable(press, androidx.compose.material3.ripple(), onClick = { state.open(view, a, b, fromSearch = false) }, onLongClick = { sheetFor = a })
                                        .padding(vertical = 4.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    AppIcon(a.app, smallLook, small, bounds = b, press = press)
                                    Text(
                                        a.name, style = MaterialTheme.typography.labelSmall, color = scheme.onSurface,
                                        maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
                                        modifier = Modifier.padding(top = 4.dp).fillMaxWidth(),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    sheetFor?.let { r -> AppSheet(r.app, state) { sheetFor = null } }
}

/** The drawer's two lists, when the phone has a work profile. */
@Composable
private fun WorkTabs(atWork: Boolean, onPick: (Boolean) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Row(
        // Clear of the letters, down the right edge.
        Modifier.padding(start = 16.dp, end = 30.dp, top = 4.dp, bottom = 4.dp).fillMaxWidth().clip(CircleShape).background(scheme.surfaceContainerHigh).padding(4.dp)
            .selectableGroup().testTag("work_tabs"),
    ) {
        for (w in listOf(false, true)) {
            val on = w == atWork
            val ground by androidx.compose.animation.animateColorAsState(if (on) scheme.primary else scheme.primary.copy(alpha = 0f), MaterialTheme.motionScheme.fastEffectsSpec(), label = "tab")
            Box(
                Modifier.weight(1f).clip(CircleShape).background(ground).selectable(on, role = Role.Tab) { onPick(w) }.heightIn(min = 40.dp).padding(horizontal = 12.dp),
                contentAlignment = Alignment.Center,
            ) { Text(stringResource(if (w) R.string.work else R.string.personal), style = MaterialTheme.typography.labelLarge, color = if (on) scheme.onPrimary else scheme.onSurfaceVariant, maxLines = 1) }
        }
    }
}

/** Whether the work apps run, and the button to pause them all or turn them back on. */
@Composable
private fun WorkRow(work: WorkProfile, empty: Boolean) {
    val scheme = MaterialTheme.colorScheme
    val context = androidx.compose.ui.platform.LocalContext.current
    // Asked again each time home comes back: it may have become the phone's home app.
    var can by remember { mutableStateOf(WorkProfile.canPause(context)) }
    androidx.lifecycle.compose.LifecycleResumeEffect(Unit) { can = WorkProfile.canPause(context); onPauseOrDispose { } }
    Column(Modifier.padding(start = 8.dp, end = 4.dp, top = 4.dp, bottom = 8.dp)) {
        FlowRow(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(scheme.surfaceContainer).padding(horizontal = 14.dp, vertical = 10.dp).testTag("work_row"),
            horizontalArrangement = Arrangement.spacedBy(12.dp), itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f).widthIn(min = 120.dp)) {
                Text(stringResource(if (work.paused) R.string.work_apps_paused else R.string.work_apps), style = MaterialTheme.typography.bodyLarge, color = scheme.onSurface)
                Text(stringResource(if (work.paused) R.string.work_apps_paused_sub else R.string.work_apps_on), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
            }
            if (can) {
                val flip = { if (!WorkProfile.pause(context, work, !work.paused)) android.widget.Toast.makeText(context, R.string.work_failed, android.widget.Toast.LENGTH_LONG).show() }
                if (work.paused) androidx.compose.material3.Button(flip) { Text(stringResource(R.string.work_resume)) }
                else androidx.compose.material3.FilledTonalButton(flip) { Text(stringResource(R.string.work_pause)) }
            }
        }
        if (empty) Text(stringResource(R.string.work_none), Modifier.padding(16.dp), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
    }
}

private fun letterOf(name: String): String {
    val c = app.untitledlauncher.search.Text.normalize(name).firstOrNull() ?: return "#"
    return if (c.isLetter()) c.uppercase() else "#"
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun DrawerCell(
    a: Result.App,
    settings: LauncherSettings,
    look: app.untitledlauncher.system.IconLook,
    modifier: Modifier,
    onClick: (IconBounds) -> Unit,
    onLongClick: () -> Unit,
    bounds: IconBounds = remember { IconBounds() },
    press: androidx.compose.foundation.interaction.MutableInteractionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
    // A favorite takes its own touches (held, it's carried to another place).
    clickable: Boolean = true,
) {
    Column(
        modifier
            .clip(RoundedCornerShape(18.dp))
            // Without its name under it, the icon still says it.
            .then(if (settings.showLabels) Modifier else Modifier.semantics { contentDescription = a.name })
            .then(if (clickable) Modifier.combinedClickable(press, androidx.compose.material3.ripple(), onClick = { onClick(bounds) }, onLongClick = onLongClick) else Modifier)
            .padding(vertical = 6.dp, horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        AppIcon(a.app, look, settings.iconSize.dp.dp, bounds = bounds, press = press)
        if (settings.showLabels) {
            Text(
                a.name,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = if (settings.twoLineLabels) 2 else 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 6.dp).fillMaxWidth(),
            )
        }
    }
}

/**
 * How far a cell at [x],[y] is from where the finger left the bar (its middle, at the top or the
 * foot of a [w] × [h] view): 0 there, 1 at the far corner.
 */
internal fun fromFinger(x: Float, y: Float, w: Float, h: Float, barBottom: Boolean): Float {
    val fy = if (barBottom) h else 0f
    val far = kotlin.math.hypot(w / 2f, h).coerceAtLeast(1f)
    return (kotlin.math.hypot(x - w / 2f, y - fy) / far).coerceIn(0f, 1f)
}

/** A cell [d] away from the finger at the drawer's [p]: it opens a little after the nearer ones, with a spring. */
internal fun entryAt(p: Float, d: Float): Float = ((p - d * 0.45f) / 0.55f).coerceIn(0f, 1f)

private fun entry(layer: androidx.compose.ui.graphics.GraphicsLayerScope, p: Float, d: Float) {
    val x = entryAt(p, d)
    // A little past its size, then settles (out-back).
    val u = x - 1f
    val s = 0.5f + 0.5f * (1f + 2.2f * u * u * u + 1.2f * u * u)
    layer.scaleX = s
    layer.scaleY = s
    layer.alpha = (x * 2.5f).coerceIn(0f, 1f)
}

/** The favorites that fit by the bar (two rows of [columns]), in their order, and every other app. */
internal fun drawerSplit(apps: List<Result.App>, keys: List<String>, columns: Int): Pair<List<Result.App>, List<Result.App>> {
    val favorites = keys.mapNotNull { k -> apps.firstOrNull { it.app.key == k } }.take(columns * 2)
    val taken = favorites.mapTo(HashSet()) { it.app.key }
    return favorites to apps.filter { it.app.key !in taken }
}

/** [order] (all the favorites' keys) with the one shown at [from] put at [to] among the [shown] ones. */
internal fun moveFavorite(order: List<String>, shown: List<String>, from: Int, to: Int): List<String> {
    if (from !in shown.indices || to !in shown.indices || from == to) return order
    val moved = shown.toMutableList().apply { add(to, removeAt(from)) }
    // Favorites not shown (their app gone) keep their place at the end.
    return moved + order.filter { it !in shown }
}

/**
 * The favorites, by the bar: one or two rows of the drawer's cells, in line with the list's,
 * inside a thin border and nothing behind them. A tap opens the app;
 * held, it can be carried to another place; held and let go, its sheet opens.
 */
@Composable
internal fun DrawerFavorites(
    favs: List<Result.App>,
    settings: LauncherSettings,
    look: app.untitledlauncher.system.IconLook,
    progress: () -> Float,
    modifier: Modifier,
    onOpen: (Result.App, IconBounds) -> Unit,
    onSheet: (Result.App) -> Unit,
    onMove: (Int, Int) -> Unit,
) {
    val cols = settings.drawerColumns
    val view = androidx.compose.ui.platform.LocalView.current
    var dragged by remember { mutableStateOf(-1) }
    var drag by remember { mutableStateOf(Offset.Zero) }
    var cell by remember { mutableStateOf(androidx.compose.ui.unit.IntSize.Zero) }
    val earlier = androidx.compose.ui.res.stringResource(R.string.favorite_earlier)
    val later = androidx.compose.ui.res.stringResource(R.string.favorite_later)
    androidx.compose.material3.Surface(
        shape = RoundedCornerShape(28.dp),
        color = androidx.compose.ui.graphics.Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.padding(vertical = 4.dp).fillMaxWidth().testTag("drawer_favorites"),
    ) {
        Column(Modifier.padding(vertical = 2.dp)) {
            for ((r, row) in favs.chunked(cols).withIndex()) Row(Modifier.fillMaxWidth()) {
                // Not full, it sits in the middle.
                val side = (cols - row.size) / 2f
                if (side > 0f) Spacer(Modifier.weight(side))
                for ((c, a) in row.withIndex()) {
                    val i = r * cols + c
                    // Read by the gesture as they are now: moved once, the places and the order changed.
                    val place by androidx.compose.runtime.rememberUpdatedState(i)
                    val move by androidx.compose.runtime.rememberUpdatedState(onMove)
                    val open by androidx.compose.runtime.rememberUpdatedState(onOpen)
                    val app by androidx.compose.runtime.rememberUpdatedState(a)
                    val bounds = remember { IconBounds() }
                    val press = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                    DrawerCell(
                        a, settings, look,
                        Modifier
                            .weight(1f)
                            .onSizeChanged { cell = it }
                            .zIndex(if (dragged == i) 1f else 0f)
                            .graphicsLayer {
                                if (dragged == i) { translationX = drag.x; translationY = drag.y; scaleX = 1.1f; scaleY = 1.1f }
                                else entry(this, progress().coerceIn(0f, 1f), 0.05f)
                            }
                            .semantics {
                                customActions = listOfNotNull(
                                    if (i > 0) androidx.compose.ui.semantics.CustomAccessibilityAction(earlier) { onMove(i, i - 1); true } else null,
                                    if (i < favs.lastIndex) androidx.compose.ui.semantics.CustomAccessibilityAction(later) { onMove(i, i + 1); true } else null,
                                )
                                onClick { onOpen(a, bounds); true }
                                onLongClick { onSheet(a); true }
                            }
                            .pointerInput(a.id, favs.size) {
                                awaitEachGesture {
                                    val down = awaitFirstDown()
                                    val pressed = androidx.compose.foundation.interaction.PressInteraction.Press(down.position)
                                    press.tryEmit(pressed)
                                    // Up before the hold: a tap. Moving before it: a scroll, not ours.
                                    var scrolled = false
                                    val up = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                                        var e: androidx.compose.ui.input.pointer.PointerInputChange? = null
                                        while (true) {
                                            val ev = awaitPointerEvent()
                                            val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                                            if (!ch.pressed) { e = ch; break }
                                            if (ch.isConsumed || (ch.position - down.position).getDistance() > viewConfiguration.touchSlop) { scrolled = true; break }
                                        }
                                        e
                                    }
                                    if (up != null) {
                                        press.tryEmit(androidx.compose.foundation.interaction.PressInteraction.Release(pressed))
                                        open(app, bounds)
                                        return@awaitEachGesture
                                    }
                                    press.tryEmit(androidx.compose.foundation.interaction.PressInteraction.Cancel(pressed))
                                    if (scrolled || currentEvent.changes.none { it.id == down.id && it.pressed }) return@awaitEachGesture
                                    // Held: carried with the finger; let go without moving, its sheet.
                                    view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                                    val from = place
                                    dragged = from
                                    drag = Offset.Zero
                                    var moved = false
                                    while (true) {
                                        val ev = awaitPointerEvent()
                                        val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                                        if (!ch.pressed) break
                                        drag += ch.positionChange()
                                        if (drag.getDistance() > viewConfiguration.touchSlop) moved = true
                                        ch.consume()
                                    }
                                    val w = cell.width.coerceAtLeast(1)
                                    val h = cell.height.coerceAtLeast(1)
                                    val to = favoriteTarget(from, drag, w.toFloat(), h.toFloat(), cols, favs.size)
                                    dragged = -1
                                    drag = Offset.Zero
                                    if (!moved) onSheet(app) else if (to != from) move(from, to)
                                }
                            },
                        onClick = { onOpen(a, it) },
                        onLongClick = { onSheet(a) },
                        bounds = bounds,
                        press = press,
                        clickable = false,
                    )
                }
                if (side > 0f) Spacer(Modifier.weight(side))
            }
        }
    }
}

/** How far in the row of [i] starts, in cells, for it to be in the middle: 0 unless it's the last of [n] and not full. */
internal fun rowShift(i: Int, cols: Int, n: Int): Float = (n % cols).let { if (it == 0 || i < n - it) 0f else (cols - it) / 2f }

/** Set [cells] of its own width further along its row. */
private fun Modifier.shifted(cells: Float): Modifier = if (cells == 0f) this else layout { m, c ->
    val p = m.measure(c)
    layout(p.width, p.height) { p.placeRelative((cells * p.width).toInt(), 0) }
}

/** Where a favorite carried [by] from place [i] lands, in cells of [w] × [h], [cols] a row, [n] in all. */
internal fun favoriteTarget(i: Int, by: Offset, w: Float, h: Float, cols: Int, n: Int): Int {
    val r = (i / cols + kotlin.math.round(by.y / h).toInt()).coerceIn(0, (n - 1) / cols)
    // Where the finger left it, counted from the first of that row: a row not full starts further in.
    val x = i % cols + rowShift(i, cols, n) + by.x / w - rowShift(r * cols, cols, n)
    val c = kotlin.math.round(x).toInt().coerceIn(0, minOf(cols, n - r * cols) - 1)
    return (r * cols + c).coerceIn(0, n - 1)
}

/** The drawer's search bar with its margins: the room the apps leave it at the top or the foot. */
private val BarHeight = 62.dp

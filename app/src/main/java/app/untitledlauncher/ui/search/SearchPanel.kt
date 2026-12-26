@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package app.untitledlauncher.ui.search

import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.material.icons.rounded.Directions
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.Nfc
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.AirplanemodeActive
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.animation.animateContentSize
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.text
import androidx.compose.animation.togetherWith
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.key
import app.untitledlauncher.data.DrawerBarPosition
import kotlinx.coroutines.flow.first
import app.untitledlauncher.search.Group
import app.untitledlauncher.search.Grouped
import androidx.compose.foundation.horizontalScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.animation.core.spring
import kotlinx.coroutines.launch
import kotlin.math.sign
import kotlin.math.abs
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.ui.focus.onFocusChanged
import io.github.untitledapps.kit.components.glowColors
import io.github.untitledapps.kit.components.glow
import androidx.compose.material.icons.rounded.AddTask
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.foundation.lazy.items
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.material.icons.rounded.NorthWest
import androidx.compose.material.icons.rounded.Bolt
import app.untitledlauncher.ui.components.ShortcutIcon
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.AnnotatedString
import app.untitledlauncher.search.Highlight
import app.untitledlauncher.ui.theme.StyledSurface
import app.untitledlauncher.ui.theme.Look
import androidx.compose.foundation.ExperimentalFoundationApi
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import androidx.compose.runtime.produceState
import androidx.compose.foundation.Image
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.ImageBitmap
import android.graphics.BitmapFactory
import android.os.Build
import android.text.format.DateUtils
import app.untitledlauncher.system.Launch
import app.untitledlauncher.search.ItemKind
import androidx.compose.material.icons.automirrored.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.automirrored.rounded.PhoneMissed
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.VisibilityOff
import app.untitledlauncher.data.WebEngine
import app.untitledlauncher.search.AnswerKind
import androidx.compose.foundation.clickable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Mail
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.TravelExplore
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.untitledlauncher.R
import app.untitledlauncher.data.LauncherSettings
import app.untitledlauncher.data.SearchBarPosition
import app.untitledlauncher.search.Result
import app.untitledlauncher.search.Search
import app.untitledlauncher.ui.LauncherState
import io.github.untitledapps.kit.tour.tourTarget
import app.untitledlauncher.ui.components.AppIcon
import app.untitledlauncher.ui.components.IconBounds
import io.github.untitledapps.kit.components.IconSwap
import app.untitledlauncher.ui.components.RowIconSize
import app.untitledlauncher.ui.components.rememberIconLook

/**
 * Search, over the home screen. [progress] is how open it is: the panel fades in and drops from above
 * with the finger, each row a little later than the one above, like a cascade.
 */
@Composable
fun SearchPanel(state: LauncherState, settings: LauncherSettings, progress: () -> Float) {
    val view = LocalView.current
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    // From the drawer or a swipe down, the field goes where the drawer keeps its bar; else where home does.
    val bottom = if (state.drawerPlace) settings.drawerBar == DrawerBarPosition.Bottom else settings.searchBar == SearchBarPosition.Bottom
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    // A swipe up or down past the list's end takes search away, under the finger.
    var pull by remember { mutableFloatStateOf(0f) }
    val pullConnection = remember(state) {
        val dist = with(density) { 240.dp.toPx() }
        fun follow() { scope.launch { state.search.snapTo(1f - (abs(pull) / dist).coerceIn(0f, 1f) * 0.7f) } }
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (pull == 0f || source != NestedScrollSource.UserInput) return Offset.Zero
                // Coming back toward where it started gives the list its scroll back afterwards.
                val next = pull + available.y
                val to = if (pull > 0f) next.coerceAtLeast(0f) else next.coerceAtMost(0f)
                val used = to - pull
                pull = to
                follow()
                return Offset(0f, used)
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (source != NestedScrollSource.UserInput || available.y == 0f) return Offset.Zero
                if (pull == 0f) { focusManager.clearFocus(); keyboard?.hide() }
                pull += available.y
                follow()
                return Offset(0f, available.y)
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (pull == 0f) return Velocity.Zero
                val was = pull
                pull = 0f
                val flung = abs(available.y) > 1200f && sign(available.y) == sign(was)
                if (flung || abs(was) > dist * 0.3f) state.closeSearch()
                else state.search.animateTo(1f, spring(dampingRatio = 1f, stiffness = 900f))
                return available
            }
        }
    }
    var sheetFor by remember { mutableStateOf<Result.App?>(null) }

    // The keyboard comes up as soon as search is committed to open, not at the end of the spring.
    LaunchedEffect(state.openCount) {
        if (state.openCount > 0) { state.readClipboard(view.context); state.onSearchOpened(view.context) }
        // Typed from the drawer: its field has the keyboard, taken over once the typing rests
        // (always then: the drawer's field goes, and the keyboard would with it).
        val typing = state.handing
        try {
            while (state.handing) { val q = state.query.text; kotlinx.coroutines.delay(400); if (q == state.query.text) break }
            if (state.openCount > 0 && (settings.autoKeyboard || typing) && !state.touring) {
                focus.requestFocus()
                keyboard?.show()
            }
        } finally { state.handing = false }
    }
    // Read as it changes, not at each frame of the gesture (its target moves with the finger).
    LaunchedEffect(state) {
        androidx.compose.runtime.snapshotFlow { state.search.targetValue == 0f }.collect { closing ->
            // On the main thread: a state written elsewhere can wake this up there (seen in tests),
            // and focus belongs to the window's thread.
            if (closing) kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main.immediate) { focusManager.clearFocus(); keyboard?.hide() }
        }
    }

    fun launch(r: Result, bounds: IconBounds?) {
        state.open(view, r, bounds, fromSearch = true)
    }

    val scheme = MaterialTheme.colorScheme
    Box(
        Modifier
            .fillMaxSize()
            .drawBehind { drawRect(Look.veil(scheme.surface, progress().coerceIn(0f, 1f))) }
            .windowInsetsPadding(WindowInsets.statusBarsIgnoringVisibility.union(WindowInsets.navigationBars))
            .windowInsetsPadding(WindowInsets.ime),
    ) {
        Column(
            Modifier.fillMaxSize().graphicsLayer {
                val p = progress()
                alpha = p.coerceIn(0f, 1f)
                // Pulled: it goes the finger's way. From the drawer: the field stays where the
                // drawer's was, only the results rise.
                // The pull follows the finger less and less, at most a little way: a rubber band.
                val band = 48.dp.toPx()
                translationY = if (pull != 0f) sign(pull) * band * (1f - 1f / (1f + abs(pull) / band / 2f))
                else if (state.fromDrawer) 0f else -(1f - p) * 72.dp.toPx()
            }.nestedScroll(pullConnection),
        ) {
            if (!bottom) Field(state, settings, focus) { state.enter { launch(it, null) } }
            val results = state.results
            val showSuggestions = state.query.text.isBlank()
            val index = state.index
            val suggested = if (showSuggestions && index != null) {
                remember(index, state.openCount) { Search.suggestions(index, state.store.usage.value, System.currentTimeMillis(), 8) }
            } else null
            val list = if (suggested != null) listOfNotNull(state.clip) + suggested else results
            val grouped = remember(list, state.query.text) { Grouped.of(list, state.query.text) }
            // A new answer comes in first, by the field: bring the list back to it, else the list keeps
            // its place on the row that was first and the new top card lands out of sight.
            val listState = rememberLazyListState()
            val context = LocalContext.current
            val hint = remember(settings.sources, settings.sourceHintsOff, settings.sourceHintAt, state.openCount, state.touring, state.incognito) {
                if (state.touring || state.incognito) null
                else hintFor(settings, java.time.LocalDate.now()) { app.untitledlauncher.search.Content.ready(context, it) }
            }
            // In the same frame as the new answer: one frame late, the list showed the old place with
            // the new cards (a gap, rows from elsewhere), then jumped back.
            val anchor = grouped.top?.id to list.firstOrNull()?.id
            val lastAnchor = remember { arrayOf<Any?>(anchor) }
            if (lastAnchor[0] != anchor) { lastAnchor[0] = anchor; listState.requestScrollToItem(0) }
            LazyColumn(
                // A tap on empty space puts search away (a tap on a result is the result's).
                modifier = Modifier.weight(1f).fillMaxWidth().pointerInput(Unit) { detectTapGestures { scope.launch { state.closeSearch() } } },
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                state = listState,
                reverseLayout = bottom,
                // Held to the bar's side: with the bar at the foot, a short list sits right above
                // it (Top left it at the top of the screen, a wide gap under it).
                verticalArrangement = Arrangement.spacedBy(2.dp, if (bottom) Alignment.Bottom else Alignment.Top),
            ) {
                val clip = state.clip
                if (suggested != null && clip != null) item(key = clip.id) {
                    ResultRow(clip, settings, highlighted = false, modifier = Modifier.animateItem(placementSpec = null), onClick = { b -> launch(clip, b) }, onLongClick = {})
                }
                if (showSuggestions && !suggested.isNullOrEmpty()) item(key = "suggested") {
                    Text(
                        stringResource(R.string.suggested),
                        style = MaterialTheme.typography.labelLarge,
                        color = scheme.primary,
                        modifier = Modifier.padding(start = 12.dp, top = 8.dp, bottom = 4.dp),
                    )
                }
                // With nothing typed, the suggested apps sit two by two.
                if (suggested != null) {
                    itemsIndexed(suggested.chunked(2), key = { _, pair -> "pair:" + pair.first().id }) { i, pair ->
                        // No placement animation: the keyboard arriving resizes the list, and the rows would
                        // chase their new places, a second bounce after the opening one.
                        // Then row by row, 40 ms apart: each comes up 12 dp as it shows.
                        val shown = remember { androidx.compose.animation.core.Animatable(0f) }
                        LaunchedEffect(Unit) {
                            kotlinx.coroutines.delay(i * 40L)
                            shown.animateTo(1f, androidx.compose.animation.core.tween(350, easing = androidx.compose.animation.core.CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)))
                        }
                        Row(Modifier.animateItem(placementSpec = null).graphicsLayer {
                            val v = shown.value
                            alpha = v
                            translationY = (if (pull != 0f) 0f else -(1f - progress().coerceAtMost(1f)) * (i + 1) * 18.dp.toPx()) + (1f - v) * 12.dp.toPx()
                        }) {
                            for (r in pair) ResultRow(
                                r,
                                settings,
                                query = "",
                                highlighted = false,
                                modifier = Modifier.weight(1f),
                                onClick = { b -> launch(r, b) },
                                onLongClick = { sheetFor = r },
                            )
                            if (pair.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
                // Typed: the result that stands out in its own tinted card, then a card per kind.
                if (suggested == null && list.isNotEmpty()) {
                    val query = state.query.text
                    fun Modifier.rise(i: Int) = graphicsLayer { translationY = if (pull != 0f) 0f else -(1f - progress().coerceAtMost(1f)) * (i + 1) * 18.dp.toPx() }
                    val row: @Composable (Result, Boolean, Boolean) -> Unit = { r, top, lit ->
                        ResultRow(
                            r, settings,
                            query = query,
                            highlighted = lit,
                            top = top,
                            onClick = { b -> launch(r, b) },
                            onLongClick = { if (r is Result.App) sheetFor = r },
                            onPick = { picked -> launch(picked, null) },
                            onFill = { t -> state.onQuery(TextFieldValue("$t ", TextRange(t.length + 1))) },
                        )
                    }
                    grouped.top?.let { t ->
                        item(key = "top") {
                            Column(Modifier.animateItem(fadeInSpec = androidx.compose.animation.core.tween(220)).rise(0)) {
                                SectionTitle(stringResource(R.string.group_top))
                                Surface(shape = RoundedCornerShape(32.dp), color = scheme.primaryContainer, modifier = (if (state.touring) Modifier.tourTarget(app.untitledlauncher.ui.home.TourSpot.TOP) else Modifier).gleam(gleamKey(t), scheme.primaryContainer)) { row(t, true, settings.enterLaunches) }
                            }
                        }
                    }
                    grouped.sections.forEachIndexed { si, section ->
                        item(key = "g:" + section.group.name) {
                            val more = section.results.size > SECTION_ROWS
                            var open by remember(query) { mutableStateOf(false) }
                            // New groups fade in one after the other, 40 ms apart; those staying glide to their place.
                            Column(Modifier.animateItem(fadeInSpec = androidx.compose.animation.core.tween(220, delayMillis = (si + 1) * 40)).rise(si + 1)) {
                                SectionTitle(stringResource(section.group.label), if (more) stringResource(if (open) R.string.group_less else R.string.group_more) else null) { open = !open }
                                Surface(shape = RoundedCornerShape(28.dp), color = scheme.surfaceContainer) {
                                    when (section.group) {
                                        Group.SearchIn -> row(section.results.first(), false, false)
                                        Group.Photos -> Thumbs(section.results.filterIsInstance<Result.Item>()) { r -> launch(r, null) }
                                        // A row more or less grows the card smoothly: with the bar at the foot, what's
                                        // above would jump by a row's height at each letter.
                                        // Grown in place from the top; not with the bar at the foot, where the list
                                        // is held by its bottom and a growing card pushed it all up.
                                        else -> Column((if (bottom) Modifier else Modifier.animateContentSize(MaterialTheme.motionScheme.defaultSpatialSpec())).padding(vertical = 4.dp)) {
                                            val shown = if (open) section.results else section.results.take(SECTION_ROWS)
                                            shown.forEachIndexed { i, r -> key(r.id) { row(r, false, grouped.top == null && si == 0 && i == 0 && settings.enterLaunches) } }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                // Last, and quiet: one place search could also look in.
                if (hint != null && suggested == null && state.query.text.trim().length >= 2) item(key = "source_hint") {
                    SourceHint(
                        hint,
                        onAllow = { state.askSource?.invoke(hint) },
                        onClose = { state.store.updateSettings { it.hintClosed(hint, System.currentTimeMillis()) } },
                        Modifier.animateItem(),
                    )
                }
            }
            if (bottom) Field(state, settings, focus) { state.enter { launch(it, null) } }
        }
    }
    sheetFor?.let { r -> AppSheet(r.app, state, state.query.text) { sheetFor = null } }
}

@Composable
private fun Field(state: LauncherState, settings: LauncherSettings, focus: FocusRequester, onGo: () -> Unit) {
    val keyboard = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    val scheme = MaterialTheme.colorScheme
    // Focus lights the field up, as in Untitled Notes: the theme's colors turning round its edge.
    var focused by remember { mutableStateOf(false) }
    val glow by animateFloatAsState(if (focused) 1f else 0f, MaterialTheme.motionScheme.defaultEffectsSpec(), label = "glow")
    val spin = remember { Animatable(0f) }
    LaunchedEffect(focused) {
        if (focused) io.github.untitledapps.kit.components.spinForever(spin)
    }
    val ring = glowColors()
    StyledSurface(
        shape = CircleShape,
        color = androidx.compose.ui.graphics.lerp(scheme.surfaceContainerHigh, scheme.primaryContainer, glow * 0.3f),
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp).fillMaxWidth().height(46.dp).glow(ring, { glow }, { spin.value }),
    ) {
        Row(Modifier.padding(start = 6.dp, end = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            // The magnifier doubles as the private switch: nothing is remembered while it's on.
            androidx.compose.material3.IconToggleButton(state.incognito, onCheckedChange = { state.toggleIncognito() }, modifier = Modifier.size(40.dp)) {
                IconSwap(state.incognito) { on ->
                    Icon(
                        if (on) Icons.Rounded.VisibilityOff else Icons.Rounded.Search,
                        stringResource(R.string.private_search),
                        tint = if (on) scheme.tertiary else scheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.width(4.dp))
            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (state.query.text.isEmpty()) {
                    Text(stringResource(if (state.incognito) R.string.private_on else R.string.search_hint), maxLines = 1, overflow = TextOverflow.Ellipsis, color = scheme.onSurfaceVariant, style = MaterialTheme.typography.bodyLarge)
                }
                PrivateKeyboard(state.incognito) { BasicTextField(
                    value = state.query,
                    onValueChange = state::onSearchField,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = scheme.onSurface),
                    cursorBrush = SolidColor(scheme.primary),
                    keyboardOptions = searchKeyboard(settings),
                    // Off, Enter only puts the keyboard away: opening stays a tap.
                    keyboardActions = KeyboardActions(
                        onGo = { if (settings.enterLaunches) onGo() else keyboard?.hide() },
                        onSearch = { if (settings.enterLaunches) onGo() else keyboard?.hide() },
                    ),
                    modifier = Modifier.fillMaxWidth().focusRequester(focus).onFocusChanged { focused = it.isFocused },
                ) }
            }
            IconSwap(state.query.text.isNotEmpty()) { has ->
                if (has) IconButton(onClick = { state.onQuery(androidx.compose.ui.text.input.TextFieldValue("")) }) {
                    Icon(Icons.Rounded.Close, stringResource(R.string.clear), tint = scheme.onSurfaceVariant)
                } else Spacer(Modifier.size(48.dp))
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ResultRow(
    r: Result,
    settings: LauncherSettings,
    highlighted: Boolean,
    modifier: Modifier = Modifier,
    query: String = "",
    /** The result that stands out, in its tinted card: bigger, and Enter's. */
    top: Boolean = false,
    onClick: (IconBounds?) -> Unit,
    onLongClick: () -> Unit,
    onPick: (Result) -> Unit = {},
    onFill: (String) -> Unit = {},
) {
    val scheme = MaterialTheme.colorScheme
    val bounds = remember { IconBounds() }
    val look = rememberIconLook(settings, RowIconSize)
    if (r is Result.SearchIn) {
        SearchInRow(r, settings, modifier, onPick = onPick)
        return
    }
    val press = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    Row(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(if (highlighted && !top) scheme.secondaryContainer else scheme.surface.copy(alpha = 0f))
            .combinedClickable(press, androidx.compose.material3.ripple(), onClick = { onClick(bounds) }, onLongClick = onLongClick)
            .padding(horizontal = if (top) 16.dp else 12.dp, vertical = if (top) 14.dp else 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        when (r) {
            is Result.App -> AppIcon(r.app, look, RowIconSize, bounds = bounds, press = press)
            is Result.AppSearch -> AppIcon(r.app, look, RowIconSize, bounds = bounds, press = press)
            is Result.Shortcut -> ShortcutIcon(r.info, look, RowIconSize, Modifier.onGloballyPositioned { bounds.coordinates = it })
            is Result.Item -> if (r.photo != null) ItemPhoto(r.photo, glyph(r)) else Glyph(glyph(r))
            else -> Box(
                Modifier.size(RowIconSize).clip(CircleShape).background(if (r is Result.Setting) scheme.tertiaryContainer else scheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) { Icon(glyph(r), null, tint = if (r is Result.Setting) scheme.onTertiaryContainer else scheme.onPrimaryContainer) }
        }
        Spacer(Modifier.width(14.dp))
        val (title, sub) = texts(r)
        Column(Modifier.weight(1f)) {
            val bold = matchBold(query, title, r)
            if (r is Result.Answer && r.kind == AnswerKind.Calc) Rolling(
                title, MaterialTheme.typography.headlineSmall,
                if (top) scheme.onPrimaryContainer else if (highlighted) scheme.onSecondaryContainer else scheme.onSurface,
            ) else Text(
                bold,
                style = when {
                    r is Result.Answer && (r.kind == AnswerKind.Calc || r.kind == AnswerKind.Unit) -> MaterialTheme.typography.headlineSmall
                    top -> MaterialTheme.typography.titleLarge
                    else -> MaterialTheme.typography.bodyLarge
                },
                color = if (top) scheme.onPrimaryContainer else if (highlighted) scheme.onSecondaryContainer else scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (sub != null) {
                Text(sub, style = MaterialTheme.typography.bodySmall, color = if (top) scheme.onPrimaryContainer.copy(alpha = 0.8f) else scheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        if (r is Result.Item && r.phone != null) {
            val ctx = LocalContext.current
            IconButton(onClick = { Launch.answer(ctx, Result.Answer(AnswerKind.Message, r.phone)) }) {
                Icon(Icons.Rounded.Sms, stringResource(R.string.item_message), tint = scheme.primary)
            }
            IconButton(onClick = { Launch.answer(ctx, Result.Answer(AnswerKind.Call, r.phone)) }) {
                Icon(Icons.Rounded.Call, stringResource(R.string.item_call), tint = scheme.primary)
            }
        }
        if (r is Result.Suggestion) {
            // Takes the words into the field, to go on typing from there.
            IconButton(onClick = { onFill(r.text) }) {
                Icon(Icons.Rounded.NorthWest, stringResource(R.string.suggestion_fill), tint = scheme.onSurfaceVariant)
            }
        }
        if (highlighted) Text(
            stringResource(R.string.enter_hint), style = MaterialTheme.typography.labelMedium,
            color = (if (top) scheme.onPrimaryContainer else scheme.onSecondaryContainer).copy(alpha = 0.7f),
        )
    }
}

/** What the top result is, whatever it says: "timer 5m" typed on to "timer 50m" is still that timer. */
internal fun gleamKey(r: Result): String = when {
    r is Result.AppSearch -> "in:" + r.app.key
    // Wi-Fi's panel, then Bluetooth's: two results, not one whose words go on.
    r is Result.Answer && r.kind == AnswerKind.Panel -> r.id + r.value
    else -> r.id
}

/** It has been the top one this long before the gleam goes: one passing by as letters are typed has none. */
internal const val GLEAM_WAIT = 350
internal const val GLEAM_MILLIS = 1800

/** One gleam across the top result as another one ([key]) takes that place: once, not again as its words go on being typed. */
@Composable
private fun Modifier.gleam(key: String, ground: androidx.compose.ui.graphics.Color): Modifier {
    // Remembered past a scroll that takes it off screen: back in view, it doesn't gleam again.
    var done by rememberSaveable(key) { mutableStateOf(false) }
    val at = remember(key) { Animatable(if (done) 1f else 0f) }
    LaunchedEffect(key) { if (done) return@LaunchedEffect; done = true; at.animateTo(1f, androidx.compose.animation.core.tween(GLEAM_MILLIS, delayMillis = GLEAM_WAIT, easing = androidx.compose.animation.core.FastOutSlowInEasing)) }
    val light = androidx.compose.ui.graphics.Color.White.copy(alpha = if (ground.luminance() > 0.4f) 0.75f else 0.28f)
    val none = light.copy(alpha = 0f)
    return clip(RoundedCornerShape(32.dp)).drawWithContent {
        drawContent()
        val p = at.value
        if (p <= 0f || p >= 1f) return@drawWithContent
        val w = size.width * 0.35f
        val x = -w - size.height + (size.width + 2 * w + size.height) * p
        // Leaning, as light on glass.
        drawRect(androidx.compose.ui.graphics.Brush.linearGradient(listOf(none, light, none), androidx.compose.ui.geometry.Offset(x, 0f), androidx.compose.ui.geometry.Offset(x + w, w * 0.35f)))
    }
}

internal fun glyph(r: Result): ImageVector = when (r) {
    is Result.Setting -> Icons.Rounded.Settings
    is Result.Web -> Icons.Rounded.TravelExplore
    is Result.Suggestion -> Icons.Rounded.Search
    is Result.Shortcut -> Icons.Rounded.Bolt
    is Result.Clipboard -> r.answer?.let(::glyph) ?: Icons.Rounded.ContentPaste
    is Result.Item -> when (r.kind) {
        ItemKind.Contact -> Icons.Rounded.Person
        ItemKind.Note -> Icons.Rounded.Description
        ItemKind.Task -> Icons.Rounded.TaskAlt
        ItemKind.Grocery -> Icons.Rounded.ShoppingCart
        ItemKind.Event -> Icons.Rounded.Event
        ItemKind.Message -> Icons.Rounded.Sms
        ItemKind.Call -> Icons.Rounded.Call
        ItemKind.MissedCall -> Icons.AutoMirrored.Rounded.PhoneMissed
        ItemKind.Notification -> Icons.Rounded.Notifications
        ItemKind.Image -> Icons.Rounded.Image
        ItemKind.Video -> Icons.Rounded.Movie
        ItemKind.Audio -> Icons.Rounded.MusicNote
        ItemKind.File -> Icons.AutoMirrored.Rounded.InsertDriveFile
    }
    is Result.Answer -> when (r.kind) {
        AnswerKind.Calc -> Icons.Rounded.Calculate
        AnswerKind.Unit -> Icons.Rounded.SwapHoriz
        AnswerKind.Url -> Icons.Rounded.Public
        AnswerKind.Email -> Icons.Rounded.Mail
        AnswerKind.Call -> Icons.Rounded.Call
        AnswerKind.Message -> Icons.Rounded.Sms
        AnswerKind.Alarm -> Icons.Rounded.Alarm
        AnswerKind.Timer -> Icons.Rounded.Timer
        AnswerKind.Note -> Icons.Rounded.EditNote
        AnswerKind.Task -> Icons.Rounded.AddTask
        AnswerKind.Grocery -> Icons.Rounded.ShoppingCart
        AnswerKind.Flashlight -> Icons.Rounded.FlashlightOn
        AnswerKind.Panel -> panelIcon(r.value)
        AnswerKind.Event -> Icons.Rounded.Event
        AnswerKind.Directions -> Icons.Rounded.Directions
        AnswerKind.CallName -> Icons.Rounded.Call
        AnswerKind.MessageName -> Icons.Rounded.Sms
    }
    else -> Icons.Rounded.Search
}

/** The row's title and, if any, the line under it. */
@Composable
private fun texts(r: Result): Pair<String, String?> = when (r) {
    is Result.App -> r.name to (if (r.app.work) stringResource(if (r.app.paused) R.string.work_paused_short else R.string.work) else null)
    is Result.Setting -> r.label to stringResource(R.string.phone_settings)
    is Result.AppSearch -> stringResource(R.string.quoted, r.query) to stringResource(R.string.search_in_app, r.name)
    is Result.Shortcut -> r.label to if (r.app?.work == true) "${r.appName} · ${stringResource(R.string.work)}" else r.appName
    is Result.Suggestion -> r.text to null
    is Result.Web -> stringResource(R.string.quoted, r.query) to
        if (r.engine == WebEngine.System) stringResource(R.string.search_web) else stringResource(R.string.search_with, r.engine.label)
    is Result.Answer -> when (r.kind) {
        AnswerKind.Calc, AnswerKind.Unit -> r.value to "${r.detail} · ${stringResource(R.string.answer_copy)}"
        AnswerKind.Url -> stringResource(R.string.answer_url, r.detail) to null
        AnswerKind.Email -> stringResource(R.string.answer_email, r.value) to null
        AnswerKind.Call -> stringResource(R.string.answer_call, r.value) to null
        AnswerKind.Message -> stringResource(R.string.answer_message, r.value) to null
        AnswerKind.Alarm -> stringResource(R.string.answer_alarm, clockText(r.value)) to null
        AnswerKind.Timer -> stringResource(R.string.answer_timer, durationText(r.value.toLong())) to null
        AnswerKind.Note -> r.value to stringResource(R.string.answer_note)
        AnswerKind.Task -> r.value to stringResource(R.string.answer_task)
        AnswerKind.Grocery -> r.value to (r.store?.let { stringResource(R.string.answer_grocery_at, it.name) } ?: stringResource(R.string.answer_grocery))
        AnswerKind.Flashlight -> stringResource(R.string.answer_torch) to null
        AnswerKind.Panel -> stringResource(panelLabel(r.value)) to stringResource(R.string.answer_panel)
        AnswerKind.Event -> {
            val (begin, allDay, title) = r.value.split('|', limit = 3)
            val context = LocalContext.current
            val day = android.text.format.DateUtils.formatDateTime(context, begin.toLong(), android.text.format.DateUtils.FORMAT_SHOW_WEEKDAY or android.text.format.DateUtils.FORMAT_SHOW_DATE or android.text.format.DateUtils.FORMAT_ABBREV_ALL)
            val time = if (allDay.toBoolean()) null else android.text.format.DateFormat.getTimeFormat(context).format(java.util.Date(begin.toLong()))
            (title.ifEmpty { stringResource(R.string.answer_event) }) to listOfNotNull(stringResource(R.string.answer_event), day, time).joinToString(" · ")
        }
        AnswerKind.Directions -> stringResource(R.string.answer_directions, r.value) to null
        AnswerKind.CallName -> stringResource(R.string.answer_call, r.value) to null
        AnswerKind.MessageName -> stringResource(R.string.answer_message, r.value) to null
    }
    is Result.SearchIn -> "" to null
    is Result.Clipboard -> (r.answer?.let { texts(it).first } ?: r.text) to stringResource(R.string.clipboard)
    is Result.Item -> r.title to listOfNotNull(
        if (r.kind == ItemKind.MissedCall) stringResource(R.string.item_missed_call) else null,
        r.detail?.takeIf { it != r.title },
        r.time?.let { whenText(it, future = r.kind == ItemKind.Event) },
    ).joinToString(" · ").ifEmpty { null }
}

/** The title, its matched letters in bold and the accent color, so it shows why it came up. */
@Composable
private fun matchBold(query: String, title: String, r: Result): AnnotatedString {
    val color = MaterialTheme.colorScheme.primary
    // A suggestion: what it adds to the typed words stands out, as on the engines' own pages.
    if (r is Result.Suggestion) {
        val typed = query.trim()
        if (typed.isNotEmpty() && title.startsWith(typed, ignoreCase = true) && title.length > typed.length) {
            return buildAnnotatedString {
                append(title)
                addStyle(SpanStyle(fontWeight = FontWeight.Bold), typed.length, title.length)
            }
        }
        return AnnotatedString(title)
    }
    val positions = remember(query, title) {
        if (query.isBlank() || !(r is Result.App || r is Result.Setting || r is Result.Item || r is Result.Shortcut)) null
        else Highlight.positions(query, title)
    }
    if (positions == null || positions.isEmpty()) return AnnotatedString(title)
    return buildAnnotatedString {
        append(title)
        for (i in positions) addStyle(SpanStyle(fontWeight = FontWeight.Bold, color = color), i, i + 1)
    }
}

/** "5 min ago", "Yesterday"; for events, the day and time. */
@Composable
private fun whenText(time: Long, future: Boolean): String {
    val context = LocalContext.current
    val now = System.currentTimeMillis()
    return if (future && time > now) {
        DateUtils.formatDateTime(context, time, DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_TIME or DateUtils.FORMAT_ABBREV_ALL or DateUtils.FORMAT_SHOW_WEEKDAY)
    } else DateUtils.getRelativeTimeSpanString(time, now, DateUtils.MINUTE_IN_MILLIS, DateUtils.FORMAT_ABBREV_RELATIVE).toString()
}

@Composable
private fun Glyph(icon: ImageVector) {
    val scheme = MaterialTheme.colorScheme
    Box(Modifier.size(RowIconSize).clip(CircleShape).background(scheme.secondaryContainer), contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = scheme.onSecondaryContainer)
    }
}

/**
 * Android 8-9: a picture read at a fraction of its size, near [px] (a whole 12 MP photo is about
 * 48 MB, and a row shows several).
 */
private fun decodeSmall(cr: android.content.ContentResolver, uri: android.net.Uri, px: Int): android.graphics.Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
    var sample = 1
    while (minOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= px) sample *= 2
    val opts = BitmapFactory.Options().apply { inSampleSize = sample }
    return cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
}

/** A contact's photo or a picture's thumbnail, loaded off the main thread; the glyph until then. */
@Composable
private fun ItemPhoto(uri: android.net.Uri, fallback: ImageVector, size: androidx.compose.ui.unit.Dp = RowIconSize, shape: androidx.compose.ui.graphics.Shape = CircleShape) {
    val context = LocalContext.current
    val px = with(androidx.compose.ui.platform.LocalDensity.current) { size.roundToPx() }
    val image by produceState<ImageBitmap?>(null, uri, px) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                val cr = context.contentResolver
                val bmp = if (Build.VERSION.SDK_INT >= 29) cr.loadThumbnail(uri, android.util.Size(px, px), null)
                else decodeSmall(cr, uri, px)
                bmp?.asImageBitmap()
            }.getOrNull()
        }
    }
    val img = image
    if (img == null) {
        if (size == RowIconSize) Glyph(fallback)
        else Box(Modifier.size(size).clip(shape).background(MaterialTheme.colorScheme.surfaceContainerHighest), contentAlignment = Alignment.Center) { Icon(fallback, null) }
    } else Image(img, null, contentScale = ContentScale.Crop, modifier = Modifier.size(size).clip(shape))
}

/** "7:30" in the phone's own format (7:30 AM, 07:30). */
@Composable
private fun clockText(hm: String): String {
    val context = LocalContext.current
    val (h, m) = hm.split(':').map { it.toInt() }
    val cal = java.util.Calendar.getInstance().apply { set(java.util.Calendar.HOUR_OF_DAY, h); set(java.util.Calendar.MINUTE, m) }
    return android.text.format.DateFormat.getTimeFormat(context).format(cal.time)
}

/** A quick panel's name. */
internal fun panelIcon(id: String) = when (id) {
    "wifi" -> Icons.Rounded.Wifi
    "internet" -> Icons.Rounded.SwapVert
    "volume" -> Icons.AutoMirrored.Rounded.VolumeUp
    "nfc" -> Icons.Rounded.Nfc
    "bluetooth" -> Icons.Rounded.Bluetooth
    "dnd" -> Icons.Rounded.DoNotDisturbOn
    else -> Icons.Rounded.AirplanemodeActive
}

internal fun panelLabel(id: String) = when (id) {
    "wifi" -> R.string.panel_wifi
    "internet" -> R.string.panel_internet
    "volume" -> R.string.panel_volume
    "nfc" -> R.string.panel_nfc
    "bluetooth" -> R.string.panel_bluetooth
    "dnd" -> R.string.panel_dnd
    else -> R.string.panel_airplane
}

/** "1 h 30 min", "45 s". */
internal fun durationText(seconds: Long): String = buildList {
    val h = seconds / 3600; val m = seconds % 3600 / 60; val s = seconds % 60
    if (h > 0) add("$h h")
    if (m > 0) add("$m min")
    if (s > 0) add("$s s")
}.joinToString(" ")

/** The apps that can search for the query themselves: their icons, each with its name under it. */
@Composable
private fun SearchInRow(r: Result.SearchIn, settings: LauncherSettings, modifier: Modifier, onPick: (Result) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val look = rememberIconLook(settings, RowIconSize)
    Row(
        modifier.fillMaxWidth().horizontalScroll(androidx.compose.foundation.rememberScrollState()).padding(horizontal = 8.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        for (app in r.apps) {
            val bounds = remember { IconBounds() }
            Column(
                Modifier.width(72.dp).clip(RoundedCornerShape(16.dp)).clickable(onClickLabel = app.name) { onPick(Result.AppSearch(app.app, app.name, r.query)) }.padding(vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                AppIcon(app.app, look, 44.dp, bounds = bounds)
                Spacer(Modifier.height(6.dp))
                Text(app.name, style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/** Rows a section shows before its "More". */
private const val SECTION_ROWS = 4

/** A section's title, in the accent color; "More" / "Less" at its end when it has more rows. */
@Composable
private fun SectionTitle(title: String, action: String? = null, onAction: () -> Unit = {}) {
    val scheme = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp, top = 12.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.labelLarge, color = scheme.primary, modifier = Modifier.weight(1f).semantics { heading() })
        if (action != null) Text(
            "$action \u203A", style = MaterialTheme.typography.labelLarge, color = scheme.onSurfaceVariant,
            modifier = Modifier.clip(CircleShape).clickable(role = androidx.compose.ui.semantics.Role.Button, onClick = onAction).padding(horizontal = 8.dp, vertical = 2.dp),
        )
    }
}

/** Pictures and videos as thumbnails in a row, a video's length in its corner. */
@Composable
private fun Thumbs(items: List<Result.Item>, onOpen: (Result.Item) -> Unit) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(androidx.compose.foundation.rememberScrollState()).padding(10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        for (r in items) Box(Modifier.clip(RoundedCornerShape(18.dp)).clickable { onOpen(r) }.semantics { contentDescription = r.title }) {
            val icon = if (r.kind == ItemKind.Video) Icons.Rounded.Movie else Icons.Rounded.Image
            if (r.photo != null) ItemPhoto(r.photo, icon, 88.dp, RoundedCornerShape(18.dp))
            else Box(Modifier.size(88.dp).background(MaterialTheme.colorScheme.surfaceContainerHighest), contentAlignment = Alignment.Center) { Icon(icon, null) }
            if (r.kind == ItemKind.Video) Icon(
                Icons.Rounded.Movie, null, tint = androidx.compose.ui.graphics.Color.White,
                modifier = Modifier.align(Alignment.BottomStart).padding(6.dp).size(18.dp),
            )
        }
    }
}

/**
 * A calculation's result, its digits rolling: the ones that change roll up to their new value
 * (down when the number gets smaller), the others stay. Counted from the right, so units stay
 * over units as the number grows.
 */
@Composable
private fun Rolling(text: String, style: androidx.compose.ui.text.TextStyle, color: androidx.compose.ui.graphics.Color) {
    val last = remember { arrayOf(text) }
    val up = (text.filter { it.isDigit() }.toBigIntegerOrNull() ?: java.math.BigInteger.ZERO) >= (last[0].filter { it.isDigit() }.toBigIntegerOrNull() ?: java.math.BigInteger.ZERO)
    androidx.compose.runtime.SideEffect { last[0] = text }
    // Read as one number, not digit by digit.
    Row(Modifier.clearAndSetSemantics { this.text = androidx.compose.ui.text.AnnotatedString(text) }.clipToBounds()) {
        val n = text.length
        for (i in 0 until n) key(n - i) {
            androidx.compose.animation.AnimatedContent(
                text[i],
                transitionSpec = {
                    val dir = if (up) 1 else -1
                    (androidx.compose.animation.slideInVertically(androidx.compose.animation.core.spring(0.8f, 380f)) { it * dir } + androidx.compose.animation.fadeIn())
                        .togetherWith(androidx.compose.animation.slideOutVertically(androidx.compose.animation.core.spring(0.8f, 380f)) { -it * dir } + androidx.compose.animation.fadeOut())
                },
                label = "digit",
            ) { c -> Text(c.toString(), style = style, color = color, maxLines = 1) }
        }
    }
}

/** In private search, the keyboard is asked to learn nothing of what's typed either. */
@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
private fun PrivateKeyboard(on: Boolean, content: @Composable () -> Unit) {
    val interceptor = remember(on) {
        androidx.compose.ui.platform.PlatformTextInputInterceptor { request, next ->
            next.startInputMethod(
                if (!on) request else androidx.compose.ui.platform.PlatformTextInputMethodRequest { out ->
                    request.createInputConnection(out).also { out.imeOptions = out.imeOptions or android.view.inputmethod.EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING }
                },
            )
        }
    }
    androidx.compose.ui.platform.InterceptPlatformTextInput(interceptor, content)
}

/** The keyboard of the search field, and of the drawer's: the same, so it doesn't change as one takes over from the other. */
internal fun searchKeyboard(settings: LauncherSettings) = KeyboardOptions(
    capitalization = KeyboardCapitalization.None,
    autoCorrectEnabled = false,
    imeAction = if (settings.enterLaunches) ImeAction.Go else ImeAction.Search,
)

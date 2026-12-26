package app.untitledlauncher.ui.home

import androidx.compose.foundation.horizontalScroll
import app.untitledlauncher.data.withClockFace
import app.untitledlauncher.system.WidgetCalm
import kotlin.math.roundToInt
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.rounded.Height
import androidx.compose.ui.layout.layoutId
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.layout.Layout
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.BoxWithConstraints
import app.untitledlauncher.data.ClockStyle
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.unit.IntOffset
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.border
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import io.github.untitledapps.kit.components.SheetHead
import io.github.untitledapps.kit.components.glow
import io.github.untitledapps.kit.components.glowColors
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LookaheadScope
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.compose.ui.graphics.drawscope.translate
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.untitledlauncher.R
import app.untitledlauncher.data.BlockKind
import app.untitledlauncher.data.HomeBlock
import app.untitledlauncher.data.LauncherSettings
import app.untitledlauncher.data.Store
import app.untitledlauncher.system.rememberNowPlaying
import app.untitledlauncher.ui.LauncherState
import io.github.untitledapps.kit.tour.tourTarget
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * Moves and sizes the home screen's blocks. A long press on one starts editing, and that block
 * follows the finger at once; then every block can be dragged, resized from its corner or removed.
 */
@Stable
class HomeEditor internal constructor(
    /** Where each block is on screen (the free space too), for long presses and moves. */
    internal val bounds: Places,
) {
    constructor() : this(Places())

    var editing by mutableStateOf(false)
        private set
    /** The blocks while editing: changed live, saved when a move or a resize ends. */
    val blocks = mutableStateListOf<HomeBlock>()
    var dragKey by mutableStateOf<String?>(null)
        private set
    /** The block whose remove and resize buttons show: the last one touched. */
    var selected by mutableStateOf<String?>(null)

    private var base by mutableStateOf<HomeBlock?>(null)
    /** The widget grid's cell in dp, and each widget's limits in cells (min across, min down, max across, max down). */
    var cellDp = 80f
    /** Each widget's drawn shape inside its block, read while editing: its outline fits it. */
    val shapes = androidx.compose.runtime.mutableStateMapOf<String, WidgetShape>()
    /** Where the clock's block starts in home's column: it folds as it reaches the top, wherever it is. */
    var clockTop by androidx.compose.runtime.mutableFloatStateOf(0f)
    var limits: (HomeBlock) -> IntArray = { intArrayOf(1, 1, WidgetGrid.COLUMNS, WidgetGrid.MAX_ROWS) }
    private var total = Offset.Zero
    /** While a widget is resized: how far the finger is past the size it snapped to, for the frame. */
    var rest by mutableStateOf(Offset.Zero)
        private set
    /** While a widget is resized: the size it will take when let go. */
    var pending by mutableStateOf<HomeBlock?>(null)
        private set
    private var resizeStep = 0f
    val resizing get() = base != null

    fun keyAt(p: Offset): String? =
        // The pill and the bar first: at the foot, they're over what scrolls.
        (Foot + bounds.keys).firstOrNull { k -> k != BlockKind.Gap.name && bounds[k]?.let { it.height > 0f && it.contains(p) } == true }

    fun begin(current: List<HomeBlock>) {
        if (editing) return
        blocks.clear()
        blocks.addAll(current)
        editing = true
    }

    fun end() {
        editing = false
        selected = null
        dragKey = null
        dropping = false
        // Left mid-resize (Back, the screen off): no hand on a corner any more.
        base = null
        pending = null
        rest = Offset.Zero
    }

    /** What's saved changed (a widget added): the editor follows, unless a hand is on a block. */
    fun sync(home: List<HomeBlock>) {
        if (!editing || dragKey != null || base != null || blocks.toList() == home) return
        blocks.clear()
        blocks.addAll(home)
    }

    /** Whether [key] never moves (see [HomeBlock.fixed]). */
    fun fixed(key: String): Boolean = blocks.any { it.key == key && HomeBlock.fixed(it) }

    fun pick(key: String) {
        selected = key
        // The clock and the pill have one place: chosen, never carried.
        if (fixed(key)) return
        dragKey = key
        val r = bounds[key]
        grab = r?.topLeft ?: Offset.Zero
        slot = grab
        swapping = false
        finger = Offset.Zero
        settle = Offset.Zero
    }

    /*
     * Carrying a block. The finger's travel is kept apart from the block's slot: the block is drawn
     * where the finger has taken it (its spot when picked, plus the travel), whatever its slot does
     * meanwhile (a swap, home scrolling along), so it never jumps or lags.
     */
    private var grab = Offset.Zero
    private var finger by mutableStateOf(Offset.Zero)
    /** The carried block's slot, on screen. */
    private var slot by mutableStateOf(Offset.Zero)
    /** Left from the carry while it settles into its slot, after the drop. */
    private var settle by mutableStateOf(Offset.Zero)

    /** How far the carried block is drawn from its slot. */
    val drag: Offset get() = if (dragKey == null) Offset.Zero else if (dropping) settle else grab + finger - slot
    private var dropping by mutableStateOf(false)
    /** A swap made, its new slot not laid out yet. */
    private var swapping = false

    fun dragBy(d: Offset) {
        if (dragKey == null || dropping) return
        finger += d
        reorder()
    }

    /**
     * Where the column lays the carried block, its slot being at [slotAt] (in the column; the
     * column at [origin] on screen): under the finger, exactly. Laid out there, not drawn off its
     * slot: so it never lags a swap behind, nor jumps when the slot moves.
     */
    fun carriedAt(slotAt: Offset, origin: Offset): Offset {
        val onScreen = origin + slotAt
        if ((onScreen - slot).getDistance() >= 0.5f) slot = onScreen
        swapping = false
        return if (dropping) slotAt + settle else grab + finger - origin
    }

    /** How far the carried block is from where it was picked: a widget's view stays there. */
    val carriedBy: Offset get() = if (dropping) slot + settle - grab else finger

    /** Home scrolled under the carried block: its slot follows. */
    fun scrolled() = reorder()

    /**
     * Past a neighbor's middle (and a little more, so it never swaps back and forth), the carried
     * block takes its place: its bottom past the middle of the block below, its top past the middle
     * of the one above; side by side in a row, its middle past the other's.
     */
    private fun reorder() {
        val key = dragKey ?: return
        val i = blocks.indexOfFirst { it.key == key }
        if (i < 0) return
        // The last swap not laid out yet: wait for it.
        if (swapping) return
        val size = bounds[key]?.size ?: return
        val here = Rect(slot, size)
        val at = Rect(grab + finger, size)
        val margin = 16f * density
        // The bar has two places: carried past the middle of the free space, it goes to the
        // bottom one, else to the top one; the others glide out of the way.
        if (blocks[i].kind == BlockKind.Search) {
            val gap = blocks.firstOrNull { it.kind == BlockKind.Gap }?.let { bounds[it.key] } ?: return
            val placed = HomeBlock.placeBar(blocks.toList(), at.center.y > gap.center.y)
            if (placed.map { it.key } != blocks.map { it.key }) {
                blocks.clear(); blocks.addAll(placed)
                swapping = true
            }
            return
        }
        fun sameRow(r: Rect) = kotlin.math.abs(r.top - here.top) < 1f
        // Never above the clock nor under the pill: the block stops there.
        fun allowed(j: Int) = blocks.toMutableList().apply { add(j, removeAt(i)) }.let(HomeBlock::inOrder)
        // The next one on screen: those home doesn't show (the date, by a clock) aren't in the way.
        val seen: (HomeBlock) -> Boolean = { bounds[it.key] != null }
        val after = neighbor(blocks, i, 1, seen)
        if (after != null && allowed(after)) {
            val next = bounds[blocks[after].key]
            if (next != null && (if (sameRow(next)) at.center.x > next.center.x + margin else at.bottom > next.center.y + margin)) {
                blocks.add(after, blocks.removeAt(i))
                swapping = true
                return
            }
        }
        val before = neighbor(blocks, i, -1, seen)
        if (before != null && allowed(before)) {
            val prev = bounds[blocks[before].key]
            if (prev != null && (if (sameRow(prev)) at.center.x < prev.center.x - margin else at.top < prev.center.y - margin)) {
                blocks.add(before, blocks.removeAt(i))
                swapping = true
            }
        }
    }

    /** The block settles into its spot. */
    suspend fun drop() {
        if (dragKey == null) return
        settle = grab + finger - slot
        dropping = true
        animate(Offset.VectorConverter, settle, Offset.Zero, animationSpec = spring(0.8f, Spring.StiffnessMediumLow)) { v, _ -> settle = v }
        dropping = false
        dragKey = null
    }

    /** Screen density, for distances in dp. */
    var density = 1f

    fun startResize(key: String) {
        base = blocks.firstOrNull { it.key == key }
        total = Offset.Zero
    }

    /** From the corner: a widget's height and width, the clock's, date's or weather's scale. */
    fun resizeBy(delta: Offset, columnWidth: Float, density: Float) {
        val b = base ?: return
        total += delta
        val i = blocks.indexOfFirst { it.key == b.key }
        if (i < 0) return
        if (b.kind == BlockKind.Widget) {
            // Only the frame moves while the finger does: the widget is drawn by its own app,
            // which answers a new size late, so resized cell by cell it would lag behind its frame
            // and jump. It takes the size the frame shows (in cells) once let go.
            val (sx, sy) = b.spans(cellDp)
            val step = (cellDp + WidgetGrid.GAP) * density
            resizeStep = step
            val l = limits(b)
            val nx = (sx + (total.x / step).roundToInt()).coerceIn(l[0], l[2])
            val ny = (sy + (total.y / step).roundToInt()).coerceIn(l[1], l[3])
            // Within the widget's limits it follows the finger; past them, less and less.
            fun along(v: Float, s: Int, lo: Int, hi: Int): Float {
                val min = (lo - s) * step
                val max = (hi - s) * step
                return when {
                    v < min -> min - (min - v) * 0.25f
                    v > max -> max + (v - max) * 0.25f
                    else -> v
                }
            }
            rest = Offset(along(total.x, sx, l[0], l[2]), along(total.y, sy, l[1], l[3]))
            pending = b.copy(spanX = nx, spanY = ny)
            return
        }
        blocks[i] = when (b.kind) {
            BlockKind.Spacer -> b.copy(heightDp = (b.heightDp + total.y / density).toInt().coerceIn(SpacerMin, 480))
            else -> b.copy(scale = (b.scale + (total.x + total.y) / (density * 220f)).coerceIn(0.6f, 2f))
        }
    }

    fun endResize() {
        val b = base
        val p = pending
        base = null
        pending = null
        val i = if (p != null) blocks.indexOfFirst { it.key == p.key } else -1
        if (b == null || p == null || i < 0) { rest = Offset.Zero; return }
        // The new size, and in the same frame, the frame keeps where the finger left it: only
        // what's past the cells is left, and it settles (see EditChrome).
        val (sx, sy) = b.spans(cellDp)
        val (nx, ny) = p.spans(cellDp)
        blocks[i] = p
        rest -= Offset((nx - sx) * resizeStep, (ny - sy) * resizeStep)
    }

    /** Let go: what's left of the frame's stretch springs back to nothing. */
    fun settleRest(value: Offset) { rest = value }


    fun remove(key: String) {
        blocks.removeAll { it.key == key }
        // Still chosen, it kept the others dimmed.
        if (selected == key) selected = null
    }

    fun add(b: HomeBlock) {
        val list = HomeBlock.insert(blocks.toList(), b)
        blocks.clear()
        blocks.addAll(list)
    }

    fun save(store: Store) = store.saveHome(blocks.toList())

    /** [key] one step up (-1) or down (+1), as carried by a finger (see [moved]): false when it can't. */
    fun move(key: String, dir: Int, seen: (HomeBlock) -> Boolean): Boolean {
        val m = afterMove(key, dir, seen) ?: return false
        blocks.clear(); blocks.addAll(m)
        return true
    }

    /** The blocks once [key] has moved that way; null when it can't. */
    fun afterMove(key: String, dir: Int, seen: (HomeBlock) -> Boolean): List<HomeBlock>? {
        val b = blocks.firstOrNull { it.key == key } ?: return null
        // The bar: up is its top place, down its bottom one.
        return if (b.kind == BlockKind.Search) HomeBlock.placeBar(blocks.toList(), dir > 0).takeIf { p -> p.map { it.key } != blocks.map { it.key } }
            else moved(blocks.toList(), key, dir, seen)
    }

    /**
     * [key] back to its own size (another clock face starts at its first look), saved at once:
     * kept only in the editor, the saved size came back when editing again.
     */
    fun resetScale(key: String, store: Store) {
        val i = blocks.indexOfFirst { it.key == key }
        if (i >= 0 && blocks[i].scale != 1f) { blocks[i] = blocks[i].copy(scale = 1f); save(store) }
    }

    /** [key] one step bigger or smaller, as its corner would (see [stepped]): false at its limit. */
    fun step(key: String, dx: Int, dy: Int): Boolean {
        val i = blocks.indexOfFirst { it.key == key }
        if (i < 0) return false
        blocks[i] = stepped(blocks[i], dx, dy, cellDp, limits(blocks[i])) ?: return false
        return true
    }
}

/** The next block home shows ([seen]) from [i], up or down; null at the end or at the free space, which no block crosses. */
internal fun neighbor(blocks: List<HomeBlock>, i: Int, dir: Int, seen: (HomeBlock) -> Boolean): Int? {
    var j = i + dir
    while (j in blocks.indices && blocks[j].kind != BlockKind.Gap && !seen(blocks[j])) j += dir
    return j.takeIf { it in blocks.indices && blocks[it].kind != BlockKind.Gap }
}

/**
 * [key] one step up (-1) or down (+1), past the next block home shows ([seen]), never past the
 * free space: as a finger carries it. Null when it can't go that way.
 */
internal fun moved(blocks: List<HomeBlock>, key: String, dir: Int, seen: (HomeBlock) -> Boolean = { true }): List<HomeBlock>? {
    val i = blocks.indexOfFirst { it.key == key }
    if (i < 0 || blocks[i].kind == BlockKind.Gap) return null
    val j = neighbor(blocks, i, dir, seen) ?: return null
    val out = blocks.toMutableList().apply { add(j, removeAt(i)) }
    // Nor above the clock or under the pill (see [HomeBlock.arranged]).
    return out.takeIf(HomeBlock::inOrder)
}

/**
 * One step bigger or smaller, as the corner would make it: a widget by a cell ([dx] wide, [dy]
 * high, within [limits]), the clock, date or weather by a fifth, a space by 24 dp. Null at its limit.
 */
internal fun stepped(b: HomeBlock, dx: Int, dy: Int, cellDp: Float, limits: IntArray): HomeBlock? = when (b.kind) {
    BlockKind.Widget -> {
        val (sx, sy) = b.spans(cellDp)
        val nx = (sx + dx).coerceIn(limits[0], limits[2])
        val ny = (sy + dy).coerceIn(limits[1], limits[3])
        if (nx == sx && ny == sy) null else b.copy(spanX = nx, spanY = ny)
    }
    BlockKind.Spacer -> (b.heightDp + 24 * dy).coerceIn(SpacerMin, 480).let { if (it == b.heightDp) null else b.copy(heightDp = it) }
    BlockKind.Clock, BlockKind.Date, BlockKind.Weather -> {
        // The next fifth that way, from wherever the finger left it: never one skipped.
        val at = b.scale * 5f
        val next = if (dy > 0) kotlin.math.floor(at + 1e-3f).toInt() + 1 else kotlin.math.ceil(at - 1e-3f).toInt() - 1
        (next / 5f).coerceIn(0.6f, 2f).let { if (kotlin.math.abs(it - b.scale) < 0.01f) null else b.copy(scale = it) }
    }
    else -> null
}

/** The home screen's blocks, top to bottom, with the free space between the two ends. */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
internal fun ColumnScope.HomeBlocks(state: LauncherState, settings: LauncherSettings, ink: OnWallpaper, editor: HomeEditor) {
    val app = state.app
    val stored by app.store.home.collectAsStateWithLifecycle()
    LaunchedEffect(stored) { editor.sync(stored) }
    val blocks = if (editor.editing) editor.blocks else stored
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    // The pill follows its song and cards in its own block (see PillBlock): the minute, the
    // battery, a notification change it alone, not every block of home. Whether it has anything
    // to show only matters while editing (an empty row says
    // what it is).
    val pillEmpty = remember { mutableStateOf(false) }
    var columnWidth by remember { mutableFloatStateOf(1f) }
    // One cell of the widget grid, in dp (the screen's width until the column has been measured).
    val fallback = windowCell()
    val cell = if (columnWidth > 1f) WidgetGrid.cell(columnWidth / density.density) else fallback
    editor.cellDp = cell
    editor.density = density.density
    // Widgets saved before the grid take the cells their app asks for, as Android sizes them,
    // rather than a guess from their old height. Done once, with the real column width.
    LaunchedEffect(columnWidth > 1f) {
        if (columnWidth <= 1f) return@LaunchedEffect
        // Widgets smaller than they need (cut) grow to their smallest size.
        fun fixed(b: HomeBlock): HomeBlock {
            val info = if (b.kind == BlockKind.Widget) app.widgets.info(b.widgetId) else null
            if (info == null) return b
            if (b.spanX == 0) return WidgetGrid.defaults(info, density.density, cell).let { (x, y) -> b.copy(spanX = x, spanY = y) }
            val (mx, my) = WidgetGrid.mins(info, density.density, cell)
            return b.copy(spanX = maxOf(b.spanX, mx), spanY = maxOf(b.spanY, my))
        }
        if (app.store.home.value.all { fixed(it) == it }) return@LaunchedEffect
        app.store.updateHome { list -> list.map(::fixed) }
    }
    editor.limits = { b ->
        val info = app.widgets.info(b.widgetId)
        if (info == null) intArrayOf(1, 1, WidgetGrid.COLUMNS, WidgetGrid.MAX_ROWS)
        else {
            val (mx, my) = WidgetGrid.mins(info, density.density, cell)
            val (xx, xy) = WidgetGrid.maxes(info, density.density, cell)
            intArrayOf(mx, my, xx, xy)
        }
    }

    BackHandler(editor.editing) { editor.end() }
    // A search bar after the free space stays at the foot of the screen, out of the scroll.
    val follows = settings.searchBarFollows && !editor.editing
    var searchTop by remember { mutableFloatStateOf(0f) }
    val pinned = blocks.indexOfFirst { it.kind == BlockKind.Search } > blocks.indexOfFirst { it.kind == BlockKind.Gap }.coerceAtLeast(-1) &&
        blocks.any { it.kind == BlockKind.Gap }

    // The pill keeps its card shown whether it's drawn at the foot or, while editing, in the column.
    val memory = remember { StackMemory() }
    // At the foot, the pill then the bar under it: drawn over home, out of its scroll.
    val pillAtFoot = !editor.editing && blocks.any { it.kind == BlockKind.Music }

    LookaheadScope {
      // Home's visible part: the screen down to what floats over its foot.
      var view by remember { mutableStateOf(Rect.Zero) }
      var foot by remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
      // The chosen block (one just added, say) comes into view, clear of the edit bar.
      LaunchedEffect(editor.selected) {
          val key = editor.selected ?: return@LaunchedEffect
          kotlinx.coroutines.delay(80)
          val r = editor.bounds[key] ?: return@LaunchedEffect
          val margin = with(density) { 24.dp.toPx() }
          val below = r.bottom + margin - view.bottom
          val above = view.top + margin - r.top
          if (below > 0f) state.homeScroll.animateScrollBy(below)
          else if (above > 0f && r.height < view.height) state.homeScroll.animateScrollBy(-above)
      }
      // How far a following search bar has been carried past its place: its fill comes in over 24 dp.
      val stuck by remember { androidx.compose.runtime.derivedStateOf { ((state.homeScroll.value - searchTop) / (24f * density.density)).coerceIn(0f, 1f) } }
      // Scrolling, Android's widgets stay where they were and only their drawing follows: a widget
      // that moves is laid out again, and one with a list (a calendar's) asks its app for it each
      // time, an app Android may have frozen meanwhile, so it stalls. Once home rests, they're
      // put in their place, once.
      val scrollRest = remember { androidx.compose.runtime.mutableIntStateOf(state.homeScroll.value) }
      LaunchedEffect(Unit) {
          androidx.compose.runtime.snapshotFlow { state.homeScroll.value }.collectLatest { v ->
              kotlinx.coroutines.delay(120)
              scrollRest.intValue = v
          }
      }
      // And while home moves, their apps' new looks wait for it to rest.
      LaunchedEffect(Unit) {
          androidx.compose.runtime.snapshotFlow { editor.dragKey != null || editor.resizing || scrollRest.intValue != state.homeScroll.value }
              .collect { WidgetCalm.hold(it) }
      }
      androidx.compose.runtime.DisposableEffect(Unit) { onDispose { WidgetCalm.hold(false) } }
      // While a block is carried: its slot followed, and near the top or bottom edge, home
      // scrolling along, the block staying under the finger.
      LaunchedEffect(editor.dragKey) {
          val key = editor.dragKey ?: return@LaunchedEffect
          val edge = with(density) { 72.dp.toPx() }
          while (editor.dragKey == key) {
              val r = editor.bounds[key]
              editor.scrolled()
              if (r != null) {
                  // Laid out where it's carried: its place is where it's seen.
                  val y = r.center.y
                  val step = when {
                      y > view.bottom - edge && state.homeScroll.canScrollForward -> 14f
                      y < view.top + edge && state.homeScroll.canScrollBackward -> -14f
                      else -> 0f
                  }
                  if (step != 0f) state.homeScroll.scrollBy(step)
              }
              androidx.compose.runtime.withFrameNanos { }
          }
      }
      BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().onGloballyPositioned { c -> view = c.boundsInRoot().let { it.copy(bottom = it.bottom - foot) } }) {
        // What floats over home's end (the navigation bar, the pill, a search bar at the foot, the
        // edit bar while editing): room for it below the last block, nothing hiding it.
        // No bounce: a spring past zero would ask for a negative padding (and crash).
        val editRoom by animateDpAsState(if (editor.editing) 88.dp else 0.dp, MaterialTheme.motionScheme.defaultEffectsSpec(), label = "editRoom")
        val navBar = with(density) { WindowInsets.navigationBars.getBottom(this).toDp() }
        // A little air under the last block too: with gestures and no bar at the foot, the
        // navigation room is nothing, and the pill's dots would touch the screen's edge.
        val room = navBar.coerceAtLeast(EdgeRoom) + (if (pinned && !editor.editing) BarRoom else 0.dp) + (if (pillAtFoot && !pillEmpty.value) PillRoom else 0.dp) + editRoom.coerceAtLeast(0.dp)
        foot = with(density) { room.toPx() }
        val viewport = constraints.maxHeight - with(density) { room.roundToPx() }
        // At the foot, the bar and the pill are drawn over home's end; while editing, they're blocks of the column.
        val shown = rememberShownBlocks(blocks, pinned, editor.editing, settings.clockCarriesInfo)
        HomeColumn(
            viewport,
            carried = { shown.indexOfFirst { it.key == editor.dragKey } },
            carry = { at, origin -> state.homeScroll.value; editor.carriedAt(at, origin) },
            modifier = Modifier
                .fillMaxWidth()
                // Home's own gesture scrolls it (see Home); while editing, the column takes swipes itself.
                .verticalScroll(state.homeScroll, enabled = editor.editing && state.homeScroll.maxValue > 0 && editor.dragKey == null)
                .onGloballyPositioned { columnWidth = it.size.width.toFloat() }
                .padding(bottom = room),
        ) {
            for (b in shown) key(b.key) {
                val dragged = editor.dragKey == b.key
                val lift by animateFloatAsState(if (dragged) 1f else 0f, spring(Spring.DampingRatioMediumBouncy), label = "lift")
                val dim by animateFloatAsState(if (editor.editing && editor.selected != null && editor.selected != b.key && b.kind != BlockKind.Gap) 1f else 0f, MaterialTheme.motionScheme.defaultEffectsSpec(), label = "dim")
                // Making way for a block carried past it, it glides to its new place (Material's
                // motion, not a jump): from where it was, back to nothing.
                val shift = remember { androidx.compose.animation.core.Animatable(Offset.Zero, Offset.VectorConverter) }
                val slotAt = remember { arrayOfNulls<Offset>(1) }
                // Gone from home (removed, or the bar pinned at the foot): its place and shape
                // aren't kept, nor the layout they hold on to.
                val placedAt = remember { arrayOfNulls<androidx.compose.ui.layout.LayoutCoordinates>(1) }
                androidx.compose.runtime.DisposableEffect(b.key) {
                    onDispose {
                        if (editor.bounds.coords[b.key] === placedAt[0]) editor.bounds.coords.remove(b.key)
                        editor.shapes.remove(b.key)
                        placedAt[0] = null
                    }
                }
                val shaped = animateDpAsState(if (dragged || editor.selected == b.key) 16.dp else 26.dp, MaterialTheme.motionScheme.fastSpatialSpec(), label = "shape")
                val empty = when (b.kind) {
                    BlockKind.Music -> editor.editing && pillEmpty.value
                    BlockKind.Gap, BlockKind.Spacer, BlockKind.Weather -> true
                    else -> false
                }
                Box(
                    Modifier
                        .layoutId(if (b.kind == BlockKind.Gap) GapId else if (b.kind == BlockKind.Widget) Cells(b.spans(cell).first) else FullId)
                        .fillMaxWidth()
                        .testTag("block_${b.key}")
                        .then(if (state.touring && b.kind == BlockKind.Clock) Modifier.tourTarget(TourSpot.CLOCK) else Modifier)
                        // Read as a whole while editing: the block, then its card.
                        .then(if (editor.editing) Modifier.semantics { isTraversalGroup = true } else Modifier)
                        .onGloballyPositioned { c ->
                            // Its whole place, even past the screen's edge (bounds in root would be cut
                            // there, and a block carried below the fold would seem to shrink away).
                            editor.bounds.coords[b.key] = c
                            placedAt[0] = c
                            val at = c.positionInParent()
                            val was = slotAt[0]
                            slotAt[0] = at
                            if (was != null && was != at && editor.editing && !dragged) scope.launch {
                                shift.snapTo(shift.value + was - at)
                                shift.animateTo(Offset.Zero, spring(0.85f, Spring.StiffnessMediumLow))
                            }
                            val r = editor.bounds[b.key] ?: return@onGloballyPositioned
                            if (b.kind == BlockKind.Search) searchTop = c.positionInParent().y
                            if (b.kind == BlockKind.Clock) editor.clockTop = c.positionInParent().y
                        }
                        // A step of layout of its own, so the place above is the block's slot,
                        // without the offset it's drawn at while carried.
                        .layout { m, c -> val p = m.measure(c); layout(p.width, p.height) { p.place(0, 0) } }
                        // The chosen block above its neighbors: its menu sits over the one before.
                        .then(if (dragged) Modifier.zIndex(1f) else Modifier.zIndex(if (editor.selected == b.key) 0.5f else if (follows && b.kind == BlockKind.Search) 2f else 0f))
                        // Where it was taken from, while carried: a dashed outline.
                        .then(if (dragged) Modifier.drawBehind {
                            val top = topGap(b.kind, editing = true).toPx()
                            val w = 1.5.dp.toPx()
                            // The block is laid out under the finger: its slot is behind it.
                            val back = -editor.drag
                            translate(back.x, back.y) { drawRoundRect(
                                ink.color.copy(alpha = 0.45f),
                                topLeft = Offset(w / 2, top + w / 2),
                                size = androidx.compose.ui.geometry.Size(size.width - w, size.height - top - w),
                                cornerRadius = androidx.compose.ui.geometry.CornerRadius(22.dp.toPx()),
                                style = androidx.compose.ui.graphics.drawscope.Stroke(w, pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 5.dp.toPx()))),
                            ) }
                        } else Modifier)
                        .graphicsLayer {
                            if (!dragged) shift.value.let { translationX = it.x; translationY = it.y }
                            // Kept in view at the top, under the folded clock, as home scrolls.
                            if (follows && b.kind == BlockKind.Search) translationY = (state.homeScroll.value + minOf(FollowTop.toPx(), searchTop) - searchTop).coerceAtLeast(0f)
                            val s = 1f + 0.03f * lift
                            scaleX = s; scaleY = s
                            // The others step back: sharp, at 40 %, so where it lands stays readable.
                            alpha = 1f - 0.6f * dim
                            // Faded, it's drawn as it is, not into a picture of its own size: the
                            // chosen one's frame and arc go past its edge and would be cut.
                            compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.ModulateAlpha
                            // Scrolled away, the clock shrinks and fades, folding into the line at the top.
                            // Not while editing: it's being placed, it has to stay in sight.
                            if (b.kind == BlockKind.Clock && !editor.editing) {
                                val f = ((state.homeScroll.value - editor.clockTop) / FOLD.toPx()).coerceIn(0f, 1f)
                                val k = 1f - 0.3f * f
                                scaleX *= k; scaleY *= k
                                alpha *= 1f - f
                                transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 0f)
                            }
                        }
                        .padding(top = topGap(b.kind, editor.editing))

                        .then(if (editor.editing && empty && b.kind != BlockKind.Spacer) Modifier.heightIn(min = 56.dp) else Modifier),
                ) {
                    // The clock, the date and the weather grow with their scale, icons and all.
                    val d = LocalDensity.current
                    CompositionLocalProvider(LocalDensity provides Density(d.density * b.scale, d.fontScale)) {
                        // While editing, a block is one thing to TalkBack (see EditChrome), not its buttons.
                        Box(Modifier.fillMaxWidth().then(if (editor.editing) Modifier.semantics { hideFromAccessibility() } else Modifier), contentAlignment = if (b.kind == BlockKind.Widget) Alignment.Center else Alignment.CenterStart) {
                            when (b.kind) {
                                BlockKind.Search -> HomeSearchBar(settings, ink, fill = { if (follows) stuck else 0f }) { scope.launch { state.openSearch() } }
                                BlockKind.Clock -> StyledClock(app, settings, ink, b.scale)
                                BlockKind.Date -> DateLine(settings, ink, pill = blocks.any { it.kind == BlockKind.Music })
                                // Never on home now: read from older layouts only.
                                BlockKind.Weather -> {}
                                BlockKind.Music -> PillBlock(state, settings, memory, pillEmpty)
                                BlockKind.Widget -> WidgetBlock(
                                    app, b,
                                    heightDp = WidgetGrid.size(b.spans(cell).second, cell),
                                    // Lifted or chosen, its corners draw in: an Expressive change of shape.
                                    widthDp = WidgetGrid.size(b.spans(cell).first, cell),
                                    modifier = Modifier.graphicsLayer { shape = RoundedCornerShape(shaped.value); clip = true },
                                    onShape = if (editor.editing) ({ editor.shapes[b.key] = it }) else null,
                                    locked = editor.editing,
                                    // Carried, its view stays where it was picked (in the screen's terms).
                                    moved = { if (dragged) editor.carriedBy else shift.value + Offset(0f, (scrollRest.intValue - state.homeScroll.value).toFloat()) },
                                    // A long press on it is home's (see Home's gesture): the widget
                                    // only keeps it from becoming a click.
                                )
                                BlockKind.Gap -> Unit
                                BlockKind.Spacer -> Spacer(Modifier.height(b.heightDp.dp))
                            }
                        }
                    }
                    val activity = androidx.activity.compose.LocalActivity.current
                    val canSetUp = b.kind == BlockKind.Widget && remember(b.widgetId) { app.widgets.canSetUp(b.widgetId) }
                    if (editor.editing) EditChrome(
                        b, empty, editor, app.store, settings, ink, columnWidth, shown,
                        onEditWidget = if (canSetUp && activity != null) ({ app.widgets.setUp(activity, b.widgetId) }) else null,
                    ) {
                        if (b.kind == BlockKind.Widget) app.widgets.delete(b.widgetId)
                    }
                }
            }
        }
      }
    }
    // Same height off the screen's foot as search's own field (8 dp over the navigation bar), so
    // it opens in place, and clear of the rounded corners.
    // Over home's end (no strip of its own), so what scrolls shows around it.
    // While editing, the edit bar takes the foot: the search bar steps out of its way.
    val barShown by animateFloatAsState(if (editor.editing) 0f else 1f, MaterialTheme.motionScheme.defaultEffectsSpec(), label = "barShown")
    // From the foot up, taking no room: the pill's card opens upward, over home, nothing moves for it.
    Column(
        Modifier.fillMaxWidth().layout { m, c ->
            val p = m.measure(c)
            layout(p.width, 0) { p.place(0, -p.height) }
        },
    ) {
      // The pill open: home steps back behind it, darker, the bar at the foot too.
      val behind = animateFloatAsState(if (state.musicOpen && pillAtFoot && !pillEmpty.value) 1f else 0f, MaterialTheme.motionScheme.slowEffectsSpec(), label = "behindPill")
      if (pillAtFoot) Box(
          Modifier.fillMaxWidth()
              // Past its own edges on every side: the whole screen, whatever home's margins.
              .drawBehind {
                  val a = behind.value * PillDim
                  if (a > 0f) drawRect(Color.Black.copy(alpha = a), Offset(-DimReach, -DimReach), androidx.compose.ui.geometry.Size(2 * DimReach, 2 * DimReach))
              }
              .then(if (pinned) Modifier else Modifier.windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets(bottom = EdgeRoom))))
              .testTag("block_${BlockKind.Music.name}"),
      ) {
          PillBlock(state, settings, memory, pillEmpty, (if (state.touring) Modifier.tourTarget(TourSpot.PILL) else Modifier).onGloballyPositioned { c -> editor.bounds.coords[BlockKind.Music.name] = c })
      }
      if (pinned && barShown > 0f) Box(
        Modifier
            // Drawn before the pill, which darkens it with the rest.
            .zIndex(-1f)
            .graphicsLayer { alpha = barShown; translationY = (1f - barShown) * 24.dp.toPx() }
            .padding(top = 12.dp, bottom = 8.dp)
            .windowInsetsPadding(WindowInsets.navigationBars)
            // Drawn apart from the column, it still says where it is: a hold on it is a hold on
            // the bar (its menu has Remove), not on empty home.
            // Fading out as editing starts, it no longer does: the block in the column has its place.
            .onGloballyPositioned { c -> if (!editor.editing) blocks.firstOrNull { it.kind == BlockKind.Search }?.let { editor.bounds.coords[it.key] = c } },
    ) {
        // At the foot, it takes its fill while there's more of home below, passing under it.
        val under = with(density) { 24.dp.toPx() }
        HomeSearchBar(settings, ink, fill = { ((state.homeScroll.maxValue - state.homeScroll.value) / under).coerceIn(0f, 1f) }) { scope.launch { state.openSearch() } }
      }
    }
}

/** How dark home gets behind the open pill. */
internal const val PillDim = 0.45f
/** Farther than any screen reaches, in pixels. */
private const val DimReach = 10_000f

private const val GapId = "gap"
/**
 * The pill: the song playing and the cards (the next alarm, event, weather…, as chosen), followed
 * here only, so their changes compose the pill again and nothing else. Tells [empty] whether it
 * has anything to show.
 */
@Composable
private fun PillBlock(state: LauncherState, settings: LauncherSettings, memory: StackMemory, empty: androidx.compose.runtime.MutableState<Boolean>, modifier: Modifier = Modifier) {
    val playing by rememberNowPlaying(settings.musicCard)
    val stack = rememberStackCards(state.app, settings, playing != null, state.musicOpen)
    val none = stack.isEmpty()
    androidx.compose.runtime.SideEffect { if (empty.value != none) empty.value = none; state.pillCards = stack.size; state.pill = memory }
    MusicCard(playing, state.musicOpen, { if (!state.touring) state.musicOpen = it }, cards = stack, smart = settings.stackUrgent, settings = settings, memory = memory, place = modifier)
}

/**
 * The blocks home lays out: the pill and a search bar pinned at the foot are drawn apart, the date and the
 * weather stay out when the clock carries them. Remembered by what [blocks] holds, not by the list
 * itself: while editing it's the editor's own list, changed in place (a block removed, a widget
 * resized), and keyed by the list it never saw the change.
 */
@Composable
internal fun rememberShownBlocks(blocks: List<HomeBlock>, pinned: Boolean, editing: Boolean, clockCarriesInfo: Boolean): List<HomeBlock> {
    val now = if (blocks is androidx.compose.runtime.snapshots.SnapshotStateList) blocks.toList() else blocks
    return remember(now, pinned, editing, clockCarriesInfo) {
        now.filter { b -> !(!editing && (b.kind == BlockKind.Music || pinned && b.kind == BlockKind.Search)) && !(clockCarriesInfo && (b.kind == BlockKind.Date || b.kind == BlockKind.Weather) && now.any { it.kind == BlockKind.Clock }) }
    }
}

/** The least height of an empty row: still big enough to pick and drag while editing. */
internal const val SpacerMin = 16
/** The least room under home's last block. */
private val EdgeRoom = 20.dp
/** The pill at the foot, closed, with its dots and the air above it. */
private val PillRoom = 80.dp
/** What's drawn over home's end, looked up first where a finger lands. */
private val Foot = listOf(BlockKind.Music.name, BlockKind.Search.name)
/** The search bar at the foot, with its margins. */
private val BarRoom = 66.dp
/** Where a search bar that follows the scroll stays: under the folded clock, or where it is when higher. */
private val FollowTop = 52.dp
/**
 * Where each block is on screen, read when asked from its layout, so it's never out of date (a
 * copy kept from the last time it moved can be, once blocks have been reordered); whole, even
 * past the screen's edge.
 */
internal open class Places {
    val coords = HashMap<String, androidx.compose.ui.layout.LayoutCoordinates>()
    open val keys: Collection<String> get() = coords.keys
    open operator fun get(key: String): Rect? = coords[key]?.takeIf { it.isAttached }?.let { Rect(it.positionInRoot(), it.size.toSize()) }
}

/** A widget's place in a row: how many columns of the grid it takes. */
private data class Cells(val n: Int)
private const val FullId = "full"

/** A widget made half as wide: it shares its row with the next half one. */

/**
 * The blocks one under the other, as a column would, but two half-wide widgets in a row share
 * it, and the free space takes what's left of the screen ([viewport]) and nothing once the blocks
 * fill it: then home grows and scrolls.
 */
@Composable
private fun HomeColumn(
    viewport: Int,
    modifier: Modifier,
    carried: () -> Int = { -1 },
    carry: (Offset, Offset) -> Offset = { at, _ -> at },
    content: @Composable () -> Unit,
) = Layout(content, modifier) { ms, c ->
    val w = c.maxWidth
    val between = 12.dp.roundToPx()
    // The widget grid's cell, in pixels: widgets side by side fill a row up to its columns.
    val cellW = (w - between * (WidgetGrid.COLUMNS - 1)).toFloat() / WidgetGrid.COLUMNS
    fun spanW(n: Int) = (n * cellW + (n - 1) * between).roundToInt()
    val ps = arrayOfNulls<androidx.compose.ui.layout.Placeable>(ms.size)
    val xs = IntArray(ms.size)
    // Each row: the children in it, and its height.
    val rows = ArrayList<IntArray>()
    var i = 0
    while (i < ms.size) {
        val m = ms[i]
        val id = m.layoutId
        if (id is Cells) {
            // As many widgets as fit in the columns, left to right, top-aligned.
            val row = ArrayList<Int>()
            var used = 0
            while (i < ms.size) {
                val c = ms[i].layoutId as? Cells ?: break
                if (row.isNotEmpty() && used + c.n > WidgetGrid.COLUMNS) break
                xs[i] = if (used == 0) 0 else spanW(used) + between
                ps[i] = ms[i].measure(androidx.compose.ui.unit.Constraints.fixedWidth(spanW(c.n.coerceAtMost(WidgetGrid.COLUMNS))))
                used += c.n
                row += i
                i++
            }
            rows += row.toIntArray()
        } else {
            if (m.layoutId != GapId) ps[i] = m.measure(androidx.compose.ui.unit.Constraints(maxWidth = w))
            rows += intArrayOf(i); i++
        }
    }
    fun rowHeight(r: IntArray) = r.maxOf { ps[it]?.height ?: 0 }
    val used = rows.sumOf { rowHeight(it) }
    val gap = (viewport - used).coerceAtLeast(0)
    ms.forEachIndexed { k, m ->
        if (m.layoutId == GapId) ps[k] = m.measure(androidx.compose.ui.unit.Constraints(maxWidth = w, minHeight = gap, maxHeight = gap))
    }
    layout(w, maxOf(viewport, used + gap)) {
        var y = 0
        val held = carried()
        for (r in rows) {
            for (k in r) {
                if (k == held) {
                    val origin = coordinates?.positionInRoot() ?: Offset.Zero
                    val at = carry(Offset(xs[k].toFloat(), y.toFloat()), origin)
                    // Above the others, wherever it is.
                    ps[k]!!.place(at.x.roundToInt(), at.y.roundToInt(), zIndex = 1f)
                } else ps[k]!!.place(xs[k], y)
            }
            y += rowHeight(r)
        }
    }
}

/** The space above each kind of block, so the clock, date and weather read as one group. */
private fun topGap(kind: BlockKind, editing: Boolean = false) = when (kind) {
    BlockKind.Search -> 12.dp
    BlockKind.Clock -> 32.dp
    BlockKind.Date -> 0.dp
    BlockKind.Weather -> 2.dp
    BlockKind.Music -> 24.dp
    BlockKind.Widget -> 16.dp
    // An empty row is only its own height; while editing, its frame stands clear of the others, as a widget's.
    BlockKind.Spacer -> if (editing) 16.dp else 0.dp
    BlockKind.Gap -> 0.dp
}

/**
 * Over each block while editing, as on the phone makers' homes: the chosen block keeps its look
 * inside a thin rounded outline with a small arc at its bottom right (drag it to resize), and a
 * card above it holds its sizes (the clock's faces), Edit (a widget that can be set up) and
 * Remove; the rest of the home dims and blurs. Any block can be dragged to move it; the free
 * space shows nothing, and a tap on it only lets go of the chosen block: Done, Back or the home
 * gesture end editing.
 */
@Composable
private fun androidx.compose.foundation.layout.BoxScope.EditChrome(
    b: HomeBlock,
    empty: Boolean,
    editor: HomeEditor,
    store: Store,
    settings: LauncherSettings,
    ink: OnWallpaper,
    columnWidth: Float,
    shown: List<HomeBlock>,
    onEditWidget: (() -> Unit)?,
    onRemoved: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current.density
    val scheme = MaterialTheme.colorScheme
    if (b.kind == BlockKind.Gap) {
        Box(Modifier.matchParentSize().testTag("free_space").pointerInput(Unit) { detectTapGestures { editor.selected = null } })
        return
    }
    var sheet by remember { mutableStateOf(false) }
    if (sheet && b.kind == BlockKind.Clock) ClockEditSheet(settings, store, onFace = { editor.resetScale(b.key, store) }) { sheet = false }
    if (sheet && b.kind == BlockKind.Search) SearchBarEditSheet(settings, store, onTop = HomeBlock.searchOnTop(editor.blocks.toList())) { sheet = false }
    if (sheet && b.kind == BlockKind.Music) PillEditSheet(settings, store) { sheet = false }
    val chosen = editor.selected == b.key
    val frame by animateFloatAsState(if (chosen) 1f else 0f, MaterialTheme.motionScheme.fastEffectsSpec(), label = "frame")
    val carried by animateFloatAsState(if (editor.dragKey == b.key) 1f else 0f, MaterialTheme.motionScheme.fastEffectsSpec(), label = "carried")
    // The outline follows what the widget really draws (its card may not fill its cells), at a
    // corner that runs parallel to the widget's own.
    val fit = editor.shapes[b.key]
    // Close to the widget: just off its edge.
    val g = 4.dp
    // Resized, it snaps with the cells (the finger's part is in [rest]): two springs against each
    // other there would make it go back and forth.
    val inset by androidx.compose.animation.core.animateRectAsState(
        fit?.let { Rect(it.rect.left, it.rect.top, it.width - it.rect.right, it.height - it.rect.bottom) } ?: Rect.Zero,
        if (editor.resizing || editor.dragKey == b.key) snap() else spring(0.8f, Spring.StiffnessMediumLow),
        label = "area",
    )
    val corner by animateDpAsState(((fit?.corner ?: (16f * density)) / density).dp + g, spring(0.8f, Spring.StiffnessMediumLow), label = "corner")
    val shape = RoundedCornerShape(corner)
    val resizable = b.kind != BlockKind.Search && b.kind != BlockKind.Music
    // While resized, the frame follows the finger, then springs back onto the widget's new size.
    // Read straight from the editor, so a new size and the frame's stretch change in one frame.
    val rest = { if (chosen) editor.rest else Offset.Zero }
    LaunchedEffect(chosen, editor.resizing) {
        if (!chosen || editor.resizing || editor.rest == Offset.Zero) return@LaunchedEffect
        androidx.compose.animation.core.Animatable(editor.rest, Offset.VectorConverter)
            .animateTo(Offset.Zero, spring(0.8f, Spring.StiffnessMediumLow)) { editor.settleRest(value) }
    }
    val a11y = editActions(b, editor, store, shown, resizable, onEditWidget, { sheet = true }, onRemoved)
    // Only the chosen block's halo turns (an endless animation per block would run for nothing).
    val spin = if (chosen) rememberInfiniteTransition(label = "spin").animateFloat(0f, 360f, infiniteRepeatable(tween(9000, easing = LinearEasing)), label = "spin") else null
    val colors = glowColors()
    Box(
        Modifier
            .matchParentSize()
            .layout { m, c ->
                // From this layout's own size, not the last one seen: no frame late.
                val r = Rect(inset.left, inset.top, c.maxWidth - inset.right, c.maxHeight - inset.bottom)
                val p = m.measure(androidx.compose.ui.unit.Constraints.fixed((r.width + 2 * g.toPx() + rest().x).roundToInt().coerceAtLeast(0), (r.height + 2 * g.toPx() + rest().y).roundToInt().coerceAtLeast(0)))
                layout(c.maxWidth, c.maxHeight) { p.place((r.left - g.toPx()).roundToInt(), (r.top - g.toPx()).roundToInt()) }
            }
            // Moving it is home's gesture (see Home): here, a tap chooses it.
            .pointerInput(b.key) { detectTapGestures { editor.selected = if (editor.selected == b.key) null else b.key } }
            // With TalkBack, what the finger does by dragging, as actions on the block.
            .semantics(mergeDescendants = true) {
                contentDescription = a11y.name
                stateDescription = a11y.state
                selected = chosen
                onClick(a11y.select) { editor.selected = if (editor.selected == b.key) null else b.key; true }
                customActions = a11y.actions
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .matchParentSize()
                // In the wallpaper's ink: dark over a light one, where white would vanish.
                .border(1.5.dp, ink.color.copy(alpha = 0.3f * (1f - frame)), shape)
                // The chosen one wears the family's halo, turning slowly.
                .glow(colors, { frame }, { spin?.value ?: 0f }, corner = corner)
                // An empty row says what it is while editing, chosen or not: a light veil inside a
                // dashed outline, so it's seen as room kept, not as nothing.
                .then(if (b.kind == BlockKind.Spacer) Modifier.drawBehind {
                    val r = androidx.compose.ui.geometry.CornerRadius(10.dp.toPx())
                    val w = 1.5.dp.toPx()
                    val o = w / 2
                    val inner = androidx.compose.ui.geometry.Size(size.width - 2 * o, (size.height - 2 * o).coerceAtLeast(0f))
                    drawRoundRect(ink.color.copy(alpha = 0.10f), topLeft = Offset(o, o), size = inner, cornerRadius = r)
                    drawRoundRect(
                        ink.color.copy(alpha = 0.55f), topLeft = Offset(o, o),
                        size = inner, cornerRadius = r,
                        style = androidx.compose.ui.graphics.drawscope.Stroke(w, pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(8.dp.toPx(), 6.dp.toPx()))),
                    )
                } else Modifier),
        )
        if (empty && b.kind == BlockKind.Spacer && b.heightDp < 32) {
            // A thin row still says what it is, smaller and without its icon.
            Text(
                stringResource(blockLabel(b.kind)) + " · ${b.heightDp} dp",
                // The block says it already.
                modifier = Modifier.clearAndSetSemantics { },
                color = ink.color.copy(alpha = 0.8f), maxLines = 1,
                style = MaterialTheme.typography.labelSmall.copy(shadow = ink.shadow, lineHeight = 12.sp),
            )
        } else if (empty) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(blockIcon(b.kind), null, Modifier.size(18.dp), tint = ink.color.copy(alpha = 0.8f))
                Spacer(Modifier.width(8.dp))
                Text(
                    stringResource(blockLabel(b.kind)) + if (b.kind == BlockKind.Spacer) " · ${b.heightDp} dp" else "",
                    color = ink.color.copy(alpha = 0.8f), style = MaterialTheme.typography.labelLarge.copy(shadow = ink.shadow),
                    modifier = Modifier.clearAndSetSemantics { },
                )
            }
        }
    }
    if (!chosen) return
    if (resizable) {
        // The resize arc, hugging the outline's bottom right corner (a thin row's is that much smaller).
        val reach = with(LocalDensity.current) { g.toPx() }
        Box(
            Modifier
                .align(Alignment.BottomEnd)
                .offset {
                    IntOffset(
                        (20.dp.toPx() + reach - inset.right + rest().x).roundToInt(),
                        (20.dp.toPx() + reach - inset.bottom + rest().y).roundToInt(),
                    )
                }
                // Takes no room of its own: a row thinner than the handle grew to its height once chosen.
                .layout { m, c -> val p = m.measure(c); layout(0, 0) { p.place(-p.width, -p.height) } }
                .size(60.dp)
                .testTag("resize_${b.key}")
                // Only for the finger: TalkBack has the block's own actions.
                .clearAndSetSemantics { }
                // At the screen's edge, a drag from it is the resize, not Android's back gesture.
                .systemGestureExclusion()
                .pointerInput(b.key) {
                    detectDragGestures(
                        onDragStart = { editor.startResize(b.key) },
                        onDragEnd = { editor.endResize(); editor.save(store) },
                        onDragCancel = { editor.endResize(); editor.save(store) },
                    ) { c, d ->
                        c.consume()
                        editor.resizeBy(d, columnWidth, density)
                    }
                },
        ) {
            androidx.compose.foundation.Canvas(Modifier.fillMaxSize().graphicsLayer { alpha = frame }) {
                val r = if (b.kind == BlockKind.Spacer) minOf(corner.toPx(), b.heightDp.dp.toPx() / 2f + reach) else corner.toPx()
                val inset = 20.dp.toPx()
                drawArc(
                    ink.color, startAngle = 0f, sweepAngle = 90f, useCenter = false,
                    topLeft = Offset(size.width - inset - 2 * r, size.height - inset - 2 * r),
                    size = androidx.compose.ui.geometry.Size(2 * r, 2 * r),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(5.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round),
                )
            }
        }
    }
    // The card: above the block, or under it when there's no room above (the pill's always above:
    // it's at the foot). Decided as it's placed, when the block's place is known, then kept until
    // the block has been carried elsewhere.
    val away = editor.dragKey == b.key
    var above by remember(away) { mutableStateOf<Boolean?>(null) }
    val pop = remember { androidx.compose.animation.core.Animatable(0.7f) }
    LaunchedEffect(Unit) { pop.animateTo(1f, spring(0.55f, 480f)) }
    val screenPx = androidx.compose.ui.platform.LocalWindowInfo.current.containerSize.width
    Box(
        Modifier
            .matchParentSize()
            .testTag("edit_card")
            // Read after the block; hidden from TalkBack too while it's out of sight.
            .semantics { traversalIndex = 1f; if (sheet || away) hideFromAccessibility() }
            .padding(start = 12.dp)
            .layout { m, c ->
                // Its own size, whatever the block's: a narrow widget's would cut it. And no room of
                // its own: the block keeps its height (a short widget would grow to the card's).
                val p = m.measure(androidx.compose.ui.unit.Constraints(maxWidth = (screenPx - 24.dp.roundToPx()).coerceAtLeast(0)))
                val gap = 20.dp.roundToPx()
                layout(c.maxWidth, c.maxHeight) {
                    val top = coordinates?.positionInRoot()?.y
                    if (above == null && top != null) above = cardAbove(b.kind, top, p.height + gap + CardAir.toPx())
                    // Whole on the screen: over a block at the right, it starts further left.
                    val left = coordinates?.positionInRoot()?.x?.roundToInt() ?: 0
                    p.place(minOf(0, screenPx - 12.dp.roundToPx() - p.width - left), if (above != false) -p.height - gap else c.maxHeight + gap)
                }
            }
            .graphicsLayer {
                // Out of the way while the block is carried: it would hide what's moved.
                alpha = frame * (1f - carried) * (if (sheet) 0f else 1f)
                scaleX = pop.value; scaleY = pop.value
                transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.2f, if (above != false) 1f else 0f)
            },
    ) {
        // Its size in cells; the corner resizes it, cell by cell.
        val spans = if (b.kind == BlockKind.Widget) (editor.pending?.takeIf { it.key == b.key } ?: b).spans(editor.cellDp) else null
        val faces = b.kind == BlockKind.Clock
        val customize = faces || b.kind == BlockKind.Music || b.kind == BlockKind.Search
        val count = 2 + (if (faces) 1 else 0) + (if (customize) 1 else 0) + (if (onEditWidget != null) 1 else 0)
        var at = 0
        // Opaque: the block it sits over mustn't show through.
        Surface(shape = RoundedCornerShape(28.dp), color = scheme.surfaceContainerLow, shadowElevation = 6.dp) {
            Column(Modifier.width(IntrinsicSize.Max).widthIn(min = 230.dp, max = 320.dp).padding(6.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                EditRow(at++, count, blockIcon(b.kind), a11y.name, head = true, mark = familyMark(b)) {
                    if (spans != null) {
                        val said = stringResource(R.string.home_a11y_widget_size, spans.first, spans.second)
                        Text(
                            "${spans.first} × ${spans.second}",
                            Modifier.padding(start = 12.dp).background(scheme.surfaceContainerLow, RoundedCornerShape(12.dp)).padding(horizontal = 10.dp, vertical = 3.dp).semantics { contentDescription = said },
                            style = MaterialTheme.typography.labelLarge, color = scheme.onSurfaceVariant, maxLines = 1,
                        )
                    }
                }
                // Its face at a glance; the rest of its look in the sheet, changed live.
                if (faces) Surface(shape = editShape(at++, count), color = scheme.surfaceContainerHigh, modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(horizontal = 8.dp, vertical = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        val current = if (settings.clockStyle == ClockStyle.Classic) ClockStyle.Wide else settings.clockStyle
                        for (st in ClockStyle.choices) {
                            val on = st == current
                            val name = stringResource(st.label)
                            Surface(
                                onClick = { if (st != current) { store.updateSettings { it.withClockFace(st) }; editor.resetScale(b.key, store) } },
                                shape = RoundedCornerShape(14.dp),
                                color = if (on) scheme.primary else Color.Transparent,
                                modifier = Modifier.size(48.dp).semantics { contentDescription = name; selected = on; role = Role.RadioButton }.testTag("card_face_${st.name}"),
                            ) {
                                androidx.compose.foundation.Canvas(Modifier.padding(horizontal = 11.dp, vertical = 14.dp)) { facePreview(st, if (on) scheme.onPrimary else scheme.onSurfaceVariant) }
                            }
                        }
                    }
                }
                if (customize) EditRow(at++, count, Icons.Rounded.Edit, stringResource(R.string.customize), onClick = { sheet = true })
                if (onEditWidget != null) EditRow(at++, count, Icons.Rounded.Edit, stringResource(R.string.customize), onClick = onEditWidget)
                EditRow(at, count, Icons.Rounded.Delete, stringResource(R.string.home_remove), danger = true, onClick = {
                    editor.remove(b.key); onRemoved(); editor.save(store)
                })
            }
        }
    }
}

/** What's kept clear above a block's card: the status bar. */
private val CardAir = 32.dp

/** Whether a block's card, [need] pixels tall with its margins, goes above it, its top at [top]: the pill's always does. */
internal fun cardAbove(kind: BlockKind, top: Float, need: Float): Boolean = kind == BlockKind.Music || top >= need

private fun editShape(index: Int, count: Int) = io.github.untitledapps.kit.components.segmentShape(index, count, outer = 22.dp)

/** A row of a block's card: a round icon, drawn squarer under the finger, and its words. */
/** The logo of the Untitled app a widget comes from; null for any other's, and for the other blocks. */
@Composable
private fun familyMark(b: HomeBlock): Int? {
    if (b.kind != BlockKind.Widget) return null
    val widgets = (androidx.compose.ui.platform.LocalContext.current.applicationContext as app.untitledlauncher.LauncherApp).widgets
    return remember(b.widgetId) { familyMark(widgets.info(b.widgetId)?.provider?.packageName) }
}

/** A debug build counts as its app. */
internal fun familyMark(pkg: String?): Int? =
    io.github.untitledapps.kit.family.Family.apps.firstOrNull { it.id == pkg?.removeSuffix(".debug") }?.icon

@Composable
private fun EditRow(
    index: Int, count: Int, icon: ImageVector, text: String, head: Boolean = false, danger: Boolean = false,
    onClick: (() -> Unit)? = null, /** An app's own logo, in place of the icon. */ mark: Int? = null, trailing: @Composable () -> Unit = {},
) {
    val scheme = MaterialTheme.colorScheme
    val source = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val corner by animateDpAsState(if (pressed) 12.dp else 18.dp, MaterialTheme.motionScheme.fastSpatialSpec(), label = "rowIcon")
    val small by animateFloatAsState(if (pressed) 0.88f else 1f, MaterialTheme.motionScheme.fastSpatialSpec(), label = "rowIconSize")
    val content = @Composable {
        Row(Modifier.heightIn(min = 56.dp).padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(36.dp).graphicsLayer { scaleX = small; scaleY = small }
                    .background(if (danger) scheme.errorContainer else scheme.secondaryContainer, RoundedCornerShape(corner.coerceAtLeast(0.dp))),
                contentAlignment = Alignment.Center,
            ) { TileIcon(icon, mark, if (danger) scheme.onErrorContainer else scheme.onSecondaryContainer) }
            Spacer(Modifier.width(14.dp))
            Text(
                text, Modifier.weight(1f), style = if (head) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyLarge,
                color = if (danger) scheme.error else scheme.onSurface, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            )
            trailing()
        }
    }
    val shape = editShape(index, count)
    if (onClick == null) Surface(shape = shape, color = scheme.surfaceContainerHighest, modifier = Modifier.fillMaxWidth(), content = content)
    else Surface(onClick, Modifier.fillMaxWidth().semantics { role = Role.Button }, shape = shape, color = scheme.surfaceContainerHigh, interactionSource = source, content = content)
}

/** What TalkBack says of a block while editing, and what it can do with it. */
internal class EditA11y(val name: String, val state: String, val select: String, val actions: List<CustomAccessibilityAction>)

/**
 * A block as TalkBack reads it while editing: its name, its place and size, and as actions what
 * the finger does on it (move it, resize it, edit it, remove it): only those it can do now.
 */
@Composable
private fun editActions(
    b: HomeBlock,
    editor: HomeEditor,
    store: Store,
    shown: List<HomeBlock>,
    resizable: Boolean,
    onEditWidget: (() -> Unit)?,
    onEdit: () -> Unit,
    onRemoved: () -> Unit,
): EditA11y {
    val keys = shown.map { it.key }.toSet()
    val seen: (HomeBlock) -> Boolean = { it.key in keys }
    val list = shown.filter { it.kind != BlockKind.Gap }
    val gap = editor.blocks.indexOfFirst { it.kind == BlockKind.Gap }
    val below = gap >= 0 && editor.blocks.indexOfFirst { it.key == b.key } > gap
    val locale = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]
    val percent = remember(locale) { java.text.NumberFormat.getPercentInstance(locale) }
    val size = when (b.kind) {
        BlockKind.Widget -> b.spans(editor.cellDp).let { (x, y) -> stringResource(R.string.home_a11y_widget_size, x, y) }
        BlockKind.Spacer -> stringResource(R.string.home_a11y_spacer_height, b.heightDp)
        BlockKind.Clock, BlockKind.Date, BlockKind.Weather -> stringResource(R.string.home_a11y_scale, percent.format(b.scale.toDouble()))
        else -> null
    }
    val state = listOfNotNull(
        // Said in place of "selected", which a state of its own silences.
        if (editor.selected == b.key) stringResource(R.string.home_a11y_selected) else null,
        stringResource(R.string.home_a11y_position, list.indexOfFirst { it.key == b.key } + 1, list.size),
        if (below) stringResource(R.string.home_a11y_at_bottom) else null,
        size,
    ).joinToString(", ")
    fun act(label: String, run: () -> Boolean) = CustomAccessibilityAction(label) { run().also { if (it) editor.save(store) } }
    val up = stringResource(R.string.home_a11y_move_up)
    val down = stringResource(R.string.home_a11y_move_down)
    val wider = stringResource(R.string.home_a11y_wider)
    val narrower = stringResource(R.string.home_a11y_narrower)
    val taller = stringResource(R.string.home_a11y_taller)
    val shorter = stringResource(R.string.home_a11y_shorter)
    val bigger = stringResource(R.string.home_a11y_bigger)
    val smaller = stringResource(R.string.home_a11y_smaller)
    val edit = stringResource(R.string.customize)
    val remove = stringResource(R.string.home_remove)
    val l = editor.limits(b)
    // The clock's faces, as the card above it offers them: the card itself is drawn past the
    // block's edges, where TalkBack can't reach it.
    val faces = if (b.kind == BlockKind.Clock) ClockStyle.choices.map { it to stringResource(R.string.home_a11y_face, stringResource(it.label)) } else emptyList()
    val settings by store.settings.collectAsStateWithLifecycle()
    val face = settings.clockStyle.let { if (it == ClockStyle.Classic) ClockStyle.Wide else it }
    val actions = buildList {
        if (editor.afterMove(b.key, -1, seen) != null) add(act(up) { editor.move(b.key, -1, seen) })
        if (editor.afterMove(b.key, 1, seen) != null) add(act(down) { editor.move(b.key, 1, seen) })
        if (resizable) {
            fun can(dx: Int, dy: Int) = stepped(b, dx, dy, editor.cellDp, l) != null
            fun step(label: String, dx: Int, dy: Int) { if (can(dx, dy)) add(act(label) { editor.step(b.key, dx, dy) }) }
            when (b.kind) {
                BlockKind.Widget -> { step(wider, 1, 0); step(narrower, -1, 0); step(taller, 0, 1); step(shorter, 0, -1) }
                BlockKind.Spacer -> { step(taller, 0, 1); step(shorter, 0, -1) }
                else -> { step(bigger, 0, 1); step(smaller, 0, -1) }
            }
        }
        for ((f, label) in faces) if (f != face) add(CustomAccessibilityAction(label) {
            store.updateSettings { it.withClockFace(f) }; editor.resetScale(b.key, store); true
        })
        if (b.kind == BlockKind.Clock || b.kind == BlockKind.Music || b.kind == BlockKind.Search) add(CustomAccessibilityAction(edit) { onEdit(); true })
        if (onEditWidget != null) add(CustomAccessibilityAction(edit) { onEditWidget(); true })
        add(CustomAccessibilityAction(remove) { editor.remove(b.key); onRemoved(); editor.save(store); true })
    }
    val select = stringResource(if (editor.selected == b.key) R.string.home_a11y_deselect else R.string.home_a11y_select)
    // A widget by its own name: "a widget" for each would tell them apart by place only.
    val context = androidx.compose.ui.platform.LocalContext.current
    val name = if (b.kind == BlockKind.Widget) {
        remember(b.widgetId) { (context.applicationContext as app.untitledlauncher.LauncherApp).widgets.info(b.widgetId)?.loadLabel(context.packageManager) }
            ?: stringResource(R.string.home_a11y_widget)
    } else stringResource(blockLabel(b.kind))
    return EditA11y(name, state, select, actions)
}

/** What a widget draws inside its cells, in pixels from its top left: its card and its corner. */
/** What a widget really draws ([rect], with its [corner]) in a view of [width] × [height]. */
class WidgetShape(val rect: Rect, val corner: Float, val width: Float, val height: Float) {
    /** The same margins, in a view of another size: the outline keeps up with a resize at once. */
    fun within(w: Float, h: Float) = Rect(rect.left, rect.top, w - (width - rect.right), h - (height - rect.bottom))
}

internal fun blockIcon(kind: BlockKind): ImageVector = when (kind) {
    BlockKind.Spacer -> Icons.Rounded.Height
    BlockKind.Search -> Icons.Rounded.Search
    BlockKind.Clock -> Icons.Rounded.Schedule
    BlockKind.Date -> Icons.Rounded.Event
    BlockKind.Weather -> Icons.Rounded.WbSunny
    BlockKind.Music -> Icons.Rounded.MusicNote
    BlockKind.Widget -> Icons.Rounded.Widgets
    BlockKind.Gap -> Icons.Rounded.OpenInFull
}

private fun blockLabel(kind: BlockKind): Int = when (kind) {
    BlockKind.Spacer -> R.string.block_spacer
    BlockKind.Search -> R.string.block_search
    BlockKind.Clock -> R.string.block_clock
    BlockKind.Date -> R.string.block_date
    BlockKind.Weather -> R.string.block_weather
    BlockKind.Music -> R.string.block_music
    BlockKind.Widget -> R.string.block_widget
    BlockKind.Gap -> R.string.block_gap
}

/**
 * Under the blocks while editing: a floating toolbar with Add (a widget, or what home can show
 * again), Wallpaper, Settings and Done.
 */
@Composable
fun EditBar(editor: HomeEditor, modifier: Modifier, onAdd: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val editing = stringResource(R.string.home_a11y_editing)
    AnimatedVisibility(
        editor.editing,
        modifier,
        enter = slideInVertically(spring(Spring.DampingRatioLowBouncy, Spring.StiffnessMediumLow)) { it } + fadeIn(),
        exit = slideOutVertically { it } + fadeOut(),
    ) {
        androidx.compose.material3.Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            border = androidx.compose.foundation.BorderStroke(1.dp, cardEdge(MaterialTheme.colorScheme.surfaceContainerHigh)),
            shadowElevation = 6.dp,
            // Said by TalkBack as it comes: home is being edited.
            modifier = Modifier.semantics { paneTitle = editing },
        ) {
            Row(Modifier.padding(6.dp), verticalAlignment = Alignment.CenterVertically) {
                // Done keeps its room; the tools slide when there isn't enough for them all.
                Row(Modifier.weight(1f, fill = false).horizontalScroll(androidx.compose.foundation.rememberScrollState())) {
                ToolButton(Icons.Rounded.Add, stringResource(R.string.home_add), onAdd)
                ToolButton(Icons.Rounded.Wallpaper, stringResource(R.string.edit_wallpaper)) { app.untitledlauncher.system.Launch.wallpaper(context) }
                ToolButton(Icons.Rounded.Tune, stringResource(R.string.edit_settings)) {
                    context.startActivity(app.untitledlauncher.SettingsActivity.intent(context, null))
                }
                }
                Spacer(Modifier.width(4.dp))
                Button(onClick = { editor.end() }, modifier = Modifier.heightIn(min = 40.dp), contentPadding = PaddingValues(horizontal = 18.dp)) { Text(stringResource(R.string.home_done), maxLines = 1) }
            }
        }
    }
}

/** One tool of the edit bar: its icon over a short label. */
@Composable
private fun ToolButton(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    Column(
        Modifier.clip(RoundedCornerShape(18.dp)).clickable(role = Role.Button, onClick = onClick)
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp).padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(icon, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurface)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, modifier = Modifier.padding(top = 2.dp))
    }
}

/** What can be put back on home, and widgets. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddBlockSheet(editor: HomeEditor, store: Store, onWidget: () -> Unit, onDismiss: () -> Unit) {
    // The date and the weather are the clock's (its sheet turns them on): never offered apart.
    val kinds = listOf(BlockKind.Search, BlockKind.Clock, BlockKind.Music).filter { k -> editor.blocks.none { it.kind == k } } +
        // Empty rows, as many as wanted: room between blocks, only their height to set.
        BlockKind.Spacer + BlockKind.Widget
    ModalBottomSheet(onDismissRequest = onDismiss, modifier = Modifier.testTag("add_sheet")) {
        Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 24.dp)) {
            SheetHead(Icons.Rounded.Add, stringResource(R.string.home_add), Modifier.padding(bottom = 4.dp))
            Spacer(Modifier.height(12.dp))
            Tiles(kinds, 2) { k, m ->
                IconTile(blockIcon(k), stringResource(blockLabel(k)), m) {
                    if (k == BlockKind.Widget) onWidget()
                    else {
                        val nb = if (k == BlockKind.Spacer) HomeBlock.spacer(editor.blocks) else HomeBlock(k)
                        editor.add(nb)
                        editor.selected = nb.key
                        editor.save(store)
                    }
                    onDismiss()
                }
            }
        }
    }
}

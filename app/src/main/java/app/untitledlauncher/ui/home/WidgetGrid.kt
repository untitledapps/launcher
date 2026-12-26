package app.untitledlauncher.ui.home

import android.appwidget.AppWidgetProviderInfo
import android.os.Build
import app.untitledlauncher.data.BlockKind
import app.untitledlauncher.data.HomeBlock
import kotlin.math.ceil
import kotlin.math.roundToInt

/**
 * Widgets sit on a grid, as on Android's own home screens: four columns of square cells. A widget
 * takes whole cells, from the size its app asks for, and is resized cell by cell within the
 * limits its app sets, so it always gets a size it has a layout for.
 */
object WidgetGrid {
    const val COLUMNS = 4
    const val MAX_ROWS = 8
    /** Between two cells, in dp. */
    const val GAP = 12f

    /** One cell's side, in dp, for a column [widthDp] wide. */
    fun cell(widthDp: Float) = ((widthDp - GAP * (COLUMNS - 1)) / COLUMNS).coerceAtLeast(40f)

    /** The size of [span] cells side by side, in dp. */
    fun size(span: Int, cell: Float) = span * cell + (span - 1) * GAP

    /** How many cells [sizeDp] needs. */
    private fun cellsFor(sizeDp: Float, cell: Float, max: Int) =
        ceil((sizeDp + GAP) / (cell + GAP) - 0.05f).toInt().coerceIn(1, max)

    /**
     * The cells a new widget takes: what its app aims for (Android 12+), and never fewer than it
     * needs (its cells may be smaller than the phone maker's, so the aim alone can cut it).
     */
    fun defaults(info: AppWidgetProviderInfo, density: Float, cell: Float): Pair<Int, Int> {
        val x = cellsFor(info.minWidth / density, cell, COLUMNS)
        val y = cellsFor(info.minHeight / density, cell, MAX_ROWS)
        if (Build.VERSION.SDK_INT >= 31 && info.targetCellWidth > 0 && info.targetCellHeight > 0) {
            return maxOf(x, info.targetCellWidth.coerceIn(1, COLUMNS)) to maxOf(y, info.targetCellHeight.coerceIn(1, MAX_ROWS))
        }
        return x to y
    }

    /** The fewest cells it can be resized to, each way: none fewer than it needs if it can't be resized that way. */
    fun mins(info: AppWidgetProviderInfo, density: Float, cell: Float): Pair<Int, Int> {
        val (dx, dy) = defaults(info, density, cell)
        val horizontal = info.resizeMode and AppWidgetProviderInfo.RESIZE_HORIZONTAL != 0
        val vertical = info.resizeMode and AppWidgetProviderInfo.RESIZE_VERTICAL != 0
        // Resizable without a smallest size given, its smallest is the size it needs.
        val mx = if (horizontal && info.minResizeWidth > 0) cellsFor(info.minResizeWidth / density, cell, COLUMNS) else if (horizontal) cellsFor(info.minWidth / density, cell, COLUMNS) else dx
        val my = if (vertical && info.minResizeHeight > 0) cellsFor(info.minResizeHeight / density, cell, MAX_ROWS) else if (vertical) cellsFor(info.minHeight / density, cell, MAX_ROWS) else dy
        return minOf(mx, dx) to minOf(my, dy)
    }

    /** The most cells it can be resized to, each way. */
    fun maxes(info: AppWidgetProviderInfo, density: Float, cell: Float): Pair<Int, Int> {
        val (dx, dy) = defaults(info, density, cell)
        val horizontal = info.resizeMode and AppWidgetProviderInfo.RESIZE_HORIZONTAL != 0
        val vertical = info.resizeMode and AppWidgetProviderInfo.RESIZE_VERTICAL != 0
        var mx = if (horizontal) COLUMNS else dx
        var my = if (vertical) MAX_ROWS else dy
        if (Build.VERSION.SDK_INT >= 31) {
            if (info.maxResizeWidth > 0) mx = minOf(mx, cellsFor(info.maxResizeWidth / density, cell, COLUMNS).coerceAtLeast(dx))
            if (info.maxResizeHeight > 0) my = minOf(my, cellsFor(info.maxResizeHeight / density, cell, MAX_ROWS).coerceAtLeast(dy))
        }
        return maxOf(mx, dx) to maxOf(my, dy)
    }
}

/** The grid's cell, in dp, for home's column across the window (20 dp margins each side). */
@androidx.compose.runtime.Composable
fun windowCell(): Float {
    val px = androidx.compose.ui.platform.LocalWindowInfo.current.containerSize.width
    return WidgetGrid.cell(px / androidx.compose.ui.platform.LocalDensity.current.density - 40f)
}

/**
 * The cells a widget block takes. Blocks saved before the grid kept a height and a half or whole
 * width: they get the nearest cells.
 */
fun HomeBlock.spans(cell: Float): Pair<Int, Int> {
    if (kind != BlockKind.Widget) return WidgetGrid.COLUMNS to 1
    if (spanX > 0 && spanY > 0) return spanX.coerceIn(1, WidgetGrid.COLUMNS) to spanY.coerceIn(1, WidgetGrid.MAX_ROWS)
    val x = if (widthPct <= 50) WidgetGrid.COLUMNS / 2 else WidgetGrid.COLUMNS
    val y = ((heightDp + WidgetGrid.GAP) / (cell + WidgetGrid.GAP)).roundToInt().coerceIn(1, WidgetGrid.MAX_ROWS)
    return x to y
}

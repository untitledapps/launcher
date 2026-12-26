package app.untitledlauncher.ui.home

import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.rememberModalBottomSheetState
import app.untitledlauncher.data.BlockKind
import app.untitledlauncher.data.HomeBlock
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.text.style.TextAlign
import kotlinx.coroutines.delay
import androidx.compose.runtime.LaunchedEffect
import app.untitledlauncher.system.WidgetView
import androidx.compose.ui.platform.LocalResources
import android.app.Activity
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.util.SizeF
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.background
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.graphics.drawable.toBitmap
import app.untitledlauncher.LauncherApp
import app.untitledlauncher.R
import io.github.untitledapps.kit.components.SheetHead
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** A widget on the home screen, at the size it was given. */
@Composable
fun WidgetBlock(app: LauncherApp, w: HomeBlock, heightDp: Float, widthDp: Float, modifier: Modifier = Modifier, locked: Boolean = false, moved: () -> androidx.compose.ui.geometry.Offset = { androidx.compose.ui.geometry.Offset.Zero }, onShape: ((WidgetShape) -> Unit)? = null) {
    val info = remember(w.widgetId) { app.widgets.info(w.widgetId) } ?: return
    val context = LocalContext.current
    var view by remember { mutableStateOf<WidgetView?>(null) }
    var waited by remember { mutableStateOf(false) }
    LaunchedEffect(w.widgetId) {
        delay(6000)
        waited = true
    }
    // After the phone restarts, some take longer: the word goes as soon as they draw.
    val silent = waited && view?.drawn == false
    // Tells the widget the space it really has, so it picks the right layout: once per size, the
    // size it ends at (each call has the widget's app send its views again).
    LaunchedEffect(view, widthDp.toInt(), heightDp.toInt()) {
        val v = view ?: return@LaunchedEffect
        val size = SizeF(widthDp, heightDp)
        if (Build.VERSION.SDK_INT >= 31) v.updateAppWidgetSize(Bundle(), listOf(size))
        else @Suppress("DEPRECATION") v.updateAppWidgetSize(null, widthDp.toInt(), heightDp.toInt(), widthDp.toInt(), heightDp.toInt())
    }
    // On a light wallpaper, widgets that can switch to dark text do.
    val light = LocalLightWallpaper.current
    LaunchedEffect(view, light) {
        val v = view ?: return@LaunchedEffect
        if (Build.VERSION.SDK_INT >= 31) v.setOnLightBackground(light)
    }
    // While editing: what it really draws, so its outline fits it (read again once its app has
    // answered the new size).
    val shapeTo by androidx.compose.runtime.rememberUpdatedState(onShape)
    val minCorner = with(androidx.compose.ui.platform.LocalDensity.current) { 16.dp.toPx() }
    LaunchedEffect(view, onShape != null, widthDp.toInt(), heightDp.toInt()) {
        val v = view ?: return@LaunchedEffect
        if (shapeTo == null) return@LaunchedEffect
        for (wait in longArrayOf(250, 1200)) {
            delay(wait)
            drawnShape(v, minCorner)?.let { shapeTo?.invoke(it) }
        }
    }
    // Moving (carried, or making way), the real view stays put and only its drawing follows: an
    // Android view that moves is laid out again each frame, and a widget with a list (a
    // calendar's) rebuilds it each time, which stutters.
    Box(
        modifier.fillMaxWidth().height(heightDp.dp).drawWithContent {
            val m = moved()
            translate(m.x, m.y) { this@drawWithContent.drawContent() }
        },
    ) {
        if (silent) {
            Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.8f), modifier = Modifier.fillMaxSize()) {
                Box(Modifier.padding(16.dp), contentAlignment = Alignment.Center) {
                    Text(
                        stringResource(R.string.widget_silent, info.loadLabel(context.packageManager)),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            }
            return@Box
        }
        // The phone going light or dark: home takes it in place (no new activity), so the widget
        // would keep the colors it was drawn in. Made again, it reads its look for the new mode.
        val night = androidx.compose.ui.platform.LocalConfiguration.current.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK
        androidx.compose.runtime.key(night) { AndroidView(
            factory = { ctx ->
                app.widgets.host.createView(ctx, w.widgetId, info).apply { setPadding(0, 0, 0, 0); view = this as? WidgetView } as WidgetView
            },
            update = {
                it.locked = locked
                // While editing, the widget is one block to TalkBack: its own buttons stay out of reach.
                it.importantForAccessibility = if (locked) android.view.View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS else android.view.View.IMPORTANT_FOR_ACCESSIBILITY_AUTO
            },
            modifier = Modifier.fillMaxWidth().height(heightDp.dp).graphicsLayer {
                val m = moved()
                translationX = -m.x; translationY = -m.y
            },
        ) }
    }
}

/**
 * The corner of the view that cuts [root]'s card: the first one, from the outside in, that clips
 * to its outline with its top left corner by ([left], [top]). 0 when its outline has no single
 * corner; null when nothing is cut.
 */
internal fun outlineCorner(root: android.view.View, left: Float, top: Float, slack: Float): Float? {
    val outline = android.graphics.Outline()
    fun look(v: android.view.View, x: Float, y: Float): Float? {
        if (v.visibility != android.view.View.VISIBLE) return null
        if (v.clipToOutline && v.outlineProvider != null && kotlin.math.abs(x - left) <= slack && kotlin.math.abs(y - top) <= slack) {
            outline.setEmpty()
            v.outlineProvider.getOutline(v, outline)
            if (!outline.isEmpty) return outline.radius.coerceAtLeast(0f)
        }
        if (v is android.view.ViewGroup) for (i in 0 until v.childCount) {
            val c = v.getChildAt(i)
            look(c, x + c.left - v.scrollX, y + c.top - v.scrollY)?.let { return it }
        }
        return null
    }
    return look(root, 0f, 0f)
}

/**
 * What [v] really draws: the box its visible pixels fill, and that box's corner, read along the
 * diagonal from its top corners (where a rounded card's edge first meets it). Drawn small, once.
 */
internal fun drawnShape(v: android.view.View, minCorner: Float): WidgetShape? {
    val w = v.width
    val h = v.height
    if (w <= 0 || h <= 0) return null
    val k = 0.25f
    val bw = (w * k).toInt().coerceAtLeast(1)
    val bh = (h * k).toInt().coerceAtLeast(1)
    val bmp = android.graphics.Bitmap.createBitmap(bw, bh, android.graphics.Bitmap.Config.ARGB_8888)
    val px = IntArray(bw * bh)
    try {
        val c = android.graphics.Canvas(bmp)
        c.scale(k, k)
        v.draw(c)
        bmp.getPixels(px, 0, bw, 0, 0, bw, bh)
    } catch (_: Throwable) {
        // A picture it holds can't be drawn here (a hardware one): no outline of its own.
        return null
    } finally {
        bmp.recycle()
    }
    fun on(x: Int, y: Int) = (px[y * bw + x] ushr 24) > 40
    var l = bw; var t = bh; var r = -1; var b = -1
    for (y in 0 until bh) for (x in 0 until bw) if (on(x, y)) {
        if (x < l) l = x
        if (x > r) r = x
        if (y < t) t = y
        if (y > b) b = y
    }
    if (r < 0) return null
    val diag = minOf(r - l, b - t) / 2
    fun reach(x0: Int, dx: Int): Int {
        for (d in 0..diag) if (on(x0 + dx * d, t + d)) return d
        return diag
    }
    // On a circle's corner, the diagonal meets the edge at r·(1 − 1/√2) from the box's corner.
    var corner = (reach(l, 1) + reach(r, -1)) / 2f / 0.2929f / k
    // A card cut by its view's outline is drawn square here (a software picture ignores the cut):
    // the outline's own corner then, or home's when it doesn't say. Filling its cells, home's too.
    val cut = outlineCorner(v, l / k, t / k, slack = 12f * v.resources.displayMetrics.density)
    if (cut != null) corner = maxOf(corner, if (cut > 0f) cut else minCorner)
    if (l == 0 && t == 0) corner = maxOf(corner, minCorner)
    val rect = androidx.compose.ui.geometry.Rect(l / k, t / k, minOf((r + 1) / k, w.toFloat()), minOf((b + 1) / k, h.toFloat()))
    return WidgetShape(rect, corner.coerceAtMost(minOf(rect.width, rect.height) / 2), w.toFloat(), h.toFloat())
}

/** Widget [id] as a new block on home, in the cells its app asks for. */
internal fun widgetBlock(info: AppWidgetProviderInfo, id: Int, density: Float, cell: Float): HomeBlock {
    val (sx, sy) = WidgetGrid.defaults(info, density, cell)
    return HomeBlock(BlockKind.Widget, id, WidgetGrid.size(sy, cell).toInt(), spanX = sx, spanY = sy)
}

/** Android's own question, the first time: may the launcher show widgets? */
internal fun bindIntent(info: AppWidgetProviderInfo, id: Int): Intent = Intent(AppWidgetManager.ACTION_APPWIDGET_BIND)
    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, info.provider)
    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER_PROFILE, info.profile)

/**
 * Adds, sizes and removes widgets. Adding asks Android for permission to bind the widget the
 * first time, then lets the widget's own setup screen run, if it has one.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WidgetsSheet(app: LauncherApp, onAdded: (String) -> Unit = {}, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val activity = androidx.activity.compose.LocalActivity.current
    val density = LocalDensity.current.density
    /** The widget being added, -1 for none: one at a time. */
    var pending by androidx.compose.runtime.saveable.rememberSaveable { mutableIntStateOf(-1) }

    val cell = windowCell()

    fun keep(id: Int) {
        pending = -1
        val info = app.widgets.info(id) ?: return
        // Its setup screen covered home, which stopped listening: there was no widget yet to listen for.
        app.widgets.start()
        val block = widgetBlock(info, id, density, cell)
        app.store.updateHome { HomeBlock.insert(it, block) }
        onDismiss()
        onAdded(block.key)
    }

    fun drop(id: Int) { pending = -1; app.widgets.delete(id) }

    val configure = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        if (r.resultCode == Activity.RESULT_OK) keep(pending) else drop(pending)
    }

    fun setUp(id: Int) {
        val info = app.widgets.info(id) ?: return
        val optional = Build.VERSION.SDK_INT >= 31 && info.widgetFeatures and AppWidgetProviderInfo.WIDGET_FEATURE_CONFIGURATION_OPTIONAL != 0
        if (info.configure == null || optional) { keep(id); return }
        val intent = Intent(AppWidgetManager.ACTION_APPWIDGET_CONFIGURE).setComponent(info.configure).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
        runCatching { configure.launch(intent) }.onFailure {
            // A screen only the widgets' host may open: opened by it, over the widget already there.
            keep(id)
            activity?.let { a -> app.widgets.setUp(a, id) }
        }
    }

    val bind = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        if (r.resultCode == Activity.RESULT_OK) setUp(pending) else drop(pending)
    }

    fun add(provider: AppWidgetProviderInfo) {
        // Tapped twice: once is enough.
        if (pending != -1) return
        // The first widget on home: the host starts listening for it now.
        app.widgets.start()
        val id = app.widgets.host.allocateAppWidgetId()
        pending = id
        if (app.widgets.manager.bindAppWidgetIdIfAllowed(id, provider.profile, provider.provider, null)) setUp(id)
        else runCatching { bind.launch(bindIntent(provider, id)) }.onFailure { drop(id) }
    }

    // Asked of the system once, off the main thread: dozens of widgets, sorted by app name.
    val providers by androidx.compose.runtime.produceState<List<android.appwidget.AppWidgetProviderInfo>?>(null) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { app.widgets.providers(context) }
    }
    providers?.let { list -> WidgetPicker(list, onDismiss) { add(it) } }
}

/**
 * The widget picker: a search field, then each app with widgets; tap one to see its widgets
 * side by side, as large previews with their size. A tap on a preview adds it.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WidgetPicker(providers: List<AppWidgetProviderInfo>, onDismiss: () -> Unit, onPick: (AppWidgetProviderInfo) -> Unit) {
    val context = LocalContext.current
    val pm = context.packageManager
    var query by remember { mutableStateOf("") }
    var open by remember { mutableStateOf<String?>(null) }
    val groups = remember(providers) {
        providers.groupBy { it.provider.packageName }.map { (pkg, list) ->
            Triple(pkg, runCatching { pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString() }.getOrDefault(pkg), list)
        }
            // The Untitled apps first, then the rest by name.
            .sortedWith(compareBy({ !it.first.startsWith("io.github.untitledapps.") }, { it.second.lowercase() }))
    }
    val shown = remember(groups, query) {
        val q = app.untitledlauncher.search.Text.normalize(query.trim())
        if (q.isEmpty()) groups
        else groups.mapNotNull { (pkg, name, list) ->
            if (app.untitledlauncher.search.Text.normalize(name).contains(q)) Triple(pkg, name, list)
            else list.filter { app.untitledlauncher.search.Text.normalize(it.loadLabel(pm)).contains(q) }.takeIf { it.isNotEmpty() }?.let { Triple(pkg, name, it) }
        }
    }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        SheetHead(Icons.Rounded.Widgets, stringResource(R.string.widgets_add), Modifier.padding(start = 20.dp, end = 20.dp, bottom = 12.dp))
        androidx.compose.foundation.text.BasicTextField(
            query, { query = it },
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
            cursorBrush = androidx.compose.ui.graphics.SolidColor(MaterialTheme.colorScheme.primary),
            modifier = Modifier.padding(horizontal = 16.dp).fillMaxWidth(),
        ) { field ->
            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surfaceContainerHighest) {
                Row(Modifier.height(52.dp).padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Search, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.width(12.dp))
                    Box(Modifier.weight(1f)) {
                        if (query.isEmpty()) Text(stringResource(R.string.widgets_search), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyLarge)
                        field()
                    }
                }
            }
        }
        LazyColumn(Modifier.fillMaxWidth().padding(top = 8.dp), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            itemsIndexed(shown, key = { _, g -> g.first }) { i, (pkg, name, list) ->
                val expanded = open == pkg || query.isNotBlank()
                Column(Modifier.animateItem().fillMaxWidth().clip(io.github.untitledapps.kit.components.segmentShape(i, shown.size, outer = 24.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh)) {
                    Row(
                        Modifier.fillMaxWidth().clickable { open = if (open == pkg) null else pkg }.padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AppBadge(pkg)
                        Column(Modifier.padding(start = 16.dp).weight(1f)) {
                            Text(name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(pluralStringResource(R.plurals.widgets_count, list.size, list.size), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        val turn by androidx.compose.animation.core.animateFloatAsState(if (expanded) 180f else 0f, label = "chevron")
                        Icon(Icons.Rounded.ExpandMore, null, Modifier.graphicsLayer { rotationZ = turn }, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    androidx.compose.animation.AnimatedVisibility(expanded) {
                        LazyRow(
                            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 14.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            items(list, key = { it.provider.flattenToString() }) { p -> PreviewCard(p) { onPick(p) } }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AppBadge(pkg: String) {
    val context = LocalContext.current
    val icon by produceState<ImageBitmap?>(null, pkg) {
        value = withContext(Dispatchers.IO) { runCatching { context.packageManager.getApplicationIcon(pkg).toBitmap(96, 96).asImageBitmap() }.getOrNull() }
    }
    Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) { icon?.let { Image(it, null, Modifier.size(40.dp)) } }
}

/** A widget as it will look, on a soft card, with its name and its size in home cells; only shown without [onClick]. */
@Composable
internal fun PreviewCard(p: AppWidgetProviderInfo, onClick: (() -> Unit)?) {
    val context = LocalContext.current
    val pm = context.packageManager
    val dpi = LocalResources.current.displayMetrics.densityDpi
    val density = LocalResources.current.displayMetrics.density
    val preview by produceState<ImageBitmap?>(null, p) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                val d = p.loadPreviewImage(context, dpi) ?: p.loadIcon(context, dpi)
                val (w, h) = previewSize(d.intrinsicWidth, d.intrinsicHeight)
                d.toBitmap(w, h).asImageBitmap()
            }.getOrNull()
        }
    }
    val cells = remember(p) {
        if (Build.VERSION.SDK_INT >= 31 && p.targetCellWidth > 0) "${p.targetCellWidth}×${p.targetCellHeight}"
        else "${((p.minWidth / density + 30) / 80).toInt().coerceAtLeast(1)}×${((p.minHeight / density + 30) / 100).toInt().coerceAtLeast(1)}"
    }
    Column(Modifier.width(176.dp).clip(RoundedCornerShape(20.dp)).then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier).padding(4.dp)) {
        Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = Modifier.fillMaxWidth().height(132.dp)) {
            Box(Modifier.padding(10.dp), contentAlignment = Alignment.Center) {
                val img = preview
                if (img != null) Image(img, null, Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Fit)
                else Icon(Icons.Rounded.Widgets, null)
            }
        }
        Text(p.loadLabel(pm), style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 8.dp, start = 4.dp, end = 4.dp))
        Text(cells, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 4.dp))
    }
}

/** A preview's size as it's drawn, 720 px at most a side: both by the same scale, or it'd be squashed. */
internal fun previewSize(w: Int, h: Int): Pair<Int, Int> {
    val k = minOf(1f, 720f / maxOf(w, h, 1))
    return (w * k).toInt().coerceAtLeast(1) to (h * k).toInt().coerceAtLeast(1)
}

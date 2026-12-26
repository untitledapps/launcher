package app.untitledlauncher.system

import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.os.Build
import android.os.Process
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** The home screen's widgets: Android's widget host, kept alive while home is visible. */
class Widgets(context: Context) {
    val manager: AppWidgetManager = AppWidgetManager.getInstance(context)
    private val launcherHost = LauncherHost(context)
    val host: AppWidgetHost get() = launcherHost

    private class LauncherHost(context: Context) : AppWidgetHost(context, HOST_ID) {
        override fun onCreateView(context: Context, appWidgetId: Int, appWidget: AppWidgetProviderInfo?): AppWidgetHostView = WidgetView(context)
        fun forgetViews() = clearViews()
    }

    /**
     * The screen that showed the widgets is gone: the host lets go of their views (it outlives
     * the screen, and would otherwise keep the old one alive through them).
     */
    fun clearViews() { runCatching { launcherHost.forgetViews() } }

    /** Widgets apps offer, by app then by name. */
    fun providers(context: Context): List<AppWidgetProviderInfo> {
        val pm = context.packageManager
        return manager.getInstalledProvidersForProfile(Process.myUserHandle())
            .filter { it.offered() }
            .sortedWith(compareBy({ it.provider.packageName.let { p -> runCatching { pm.getApplicationLabel(pm.getApplicationInfo(p, 0)).toString().lowercase() }.getOrDefault(p) } }, { it.loadLabel(pm).lowercase() }))
    }

    fun info(id: Int): AppWidgetProviderInfo? = runCatching { manager.getAppWidgetInfo(id) }.getOrNull()

    /** Whether the widget has a setup screen of its own, to open again later. */
    fun canSetUp(id: Int) = info(id)?.configure != null

    /** Opens the widget's own setup screen again. */
    fun setUp(activity: android.app.Activity, id: Int) {
        runCatching { host.startAppWidgetConfigureActivityForResult(activity, id, 0, SET_UP, Launch.pendingOptions()) }
    }

    /** Lets the widget go: Android forgets it. */
    fun delete(id: Int) {
        runCatching { host.deleteAppWidgetId(id) }
    }

    @Volatile private var listening = false

    /** Listens for the widgets' updates (again: calling it twice is harmless). */
    fun start() { if (runCatching { host.startListening() }.isSuccess) listening = true }
    fun stop() { if (listening) { runCatching { host.stopListening() }; listening = false } }

    companion object {
        const val HOST_ID = 1027
        private const val SET_UP = 7
    }
}

/**
 * Whether its app wants it in the list to pick from: older kinds are kept only for those already
 * on home (Android 9 and later say so).
 */
internal fun AppWidgetProviderInfo.offered(): Boolean =
    Build.VERSION.SDK_INT < 28 || widgetFeatures and AppWidgetProviderInfo.WIDGET_FEATURE_HIDE_FROM_PICKER == 0

/**
 * A widget's view that knows whether the widget ever drew itself. Some widgets made for a phone
 * maker's own launcher never do for any other: the home screen then says so instead of an empty box.
 */
class WidgetView(context: Context) : AppWidgetHostView(context) {
    /** Followed by home: it says so only while it's false. */
    var drawn by mutableStateOf(false)
        private set

    override fun onAttachedToWindow() { super.onAttachedToWindow(); shown.add(this) }
    override fun onDetachedFromWindow() { shown.remove(this); super.onDetachedFromWindow() }

    /**
     * Whether a list of the widget under ([x], [y]) (in the window) can scroll for a finger going
     * [up] (or down): the swipe is then the list's, not home's.
     */
    fun scrollsAt(x: Float, y: Float, up: Boolean): Boolean = scrollsIn(this, x, y, if (up) 1 else -1)

    private fun scrollsIn(v: android.view.View, x: Float, y: Float, dir: Int): Boolean {
        if (v.visibility != VISIBLE) return false
        val at = IntArray(2).also { v.getLocationInWindow(it) }
        if (x < at[0] || x >= at[0] + v.width || y < at[1] || y >= at[1] + v.height) return false
        if (v !== this && v.canScrollVertically(dir)) return true
        if (v is android.view.ViewGroup) for (i in 0 until v.childCount) if (scrollsIn(v.getChildAt(i), x, y, dir)) return true
        return false
    }

    companion object {
        /** The widgets on screen now. */
        private val shown = java.util.Collections.newSetFromMap(java.util.WeakHashMap<WidgetView, Boolean>())

        /** Whether a swipe from ([x], [y]) going [up] is for a widget's own list (it has more that way). */
        fun takes(x: Float, y: Float, up: Boolean): Boolean = shown.any { it.scrollsAt(x, y, up) }
    }

    // A long press belongs to the home screen (to move the widget): the widget's own buttons
    // then get a cancel instead of a click.
    private var stolen = false
    // Where the press began on screen: the widget moves with home's scroll, so its own
    // coordinates can stay put under a finger that's swiping.
    private var downX = 0f
    private var downY = 0f
    private val slop = android.view.ViewConfiguration.get(context).scaledTouchSlop
    // Home itself follows the finger from there (the menu, or the widget carried): a view's own
    // touches end as soon as it moves to another place in the column, so they can't carry it.
    private val steal = Runnable { stolen = true }
    /** While home is edited: the widget is a picture, none of its buttons answer. */
    var locked = false

    // A list inside a widget can still keep its scroll from the home screen's swipes, but not
    // the long press: this view keeps watching.
    override fun requestDisallowInterceptTouchEvent(disallowIntercept: Boolean) {
        parent?.requestDisallowInterceptTouchEvent(disallowIntercept)
    }

    override fun onInterceptTouchEvent(ev: android.view.MotionEvent): Boolean {
        if (locked) return true
        when (ev.actionMasked) {
            android.view.MotionEvent.ACTION_DOWN -> {
                stolen = false
                downX = ev.rawX; downY = ev.rawY
                postDelayed(steal, android.view.ViewConfiguration.getLongPressTimeout().toLong())
            }
            android.view.MotionEvent.ACTION_MOVE ->
                if (!stolen && kotlin.math.abs(ev.rawX - downX) > slop || kotlin.math.abs(ev.rawY - downY) > slop) removeCallbacks(steal)
            android.view.MotionEvent.ACTION_UP, android.view.MotionEvent.ACTION_CANCEL -> removeCallbacks(steal)
        }
        return stolen
    }

    @android.annotation.SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(ev: android.view.MotionEvent): Boolean {
        if (locked) return true
        if (stolen) {
            if (ev.actionMasked == android.view.MotionEvent.ACTION_UP || ev.actionMasked == android.view.MotionEvent.ACTION_CANCEL) stolen = false
            return true
        }
        return super.onTouchEvent(ev)
    }

    // Its views, come while home holds them back (see [WidgetCalm]): the last ones only.
    private var held: android.widget.RemoteViews? = null

    override fun updateAppWidget(remoteViews: android.widget.RemoteViews?) {
        // Already showing: a new look waits for the gesture to end. Never the first one.
        if (drawn && remoteViews != null && WidgetCalm.holding()) {
            held = remoteViews
            WidgetCalm.waiting(this)
            return
        }
        held = null
        super.updateAppWidget(remoteViews)
        if (remoteViews != null) drawn = true
    }

    /** Puts on the views that waited, if any. */
    internal fun release() {
        val v = held ?: return
        held = null
        super.updateAppWidget(v)
    }
}

/**
 * While home moves (a block carried or resized, home scrolling), the widgets keep their look: a
 * widget's app sending new views then would have it laid out again mid-gesture, a stall. What
 * comes meanwhile is put on once home rests, and never later than [LONGEST] after the hold began.
 */
object WidgetCalm {
    private const val LONGEST = 3_000L
    private var since = 0L
    private val views = java.util.Collections.newSetFromMap(java.util.WeakHashMap<WidgetView, Boolean>())
    private val main = android.os.Handler(android.os.Looper.getMainLooper())
    private val flush = Runnable { hold(false) }

    fun holding(): Boolean = since != 0L && android.os.SystemClock.uptimeMillis() - since < LONGEST

    internal fun waiting(v: WidgetView) { views += v }

    fun hold(on: Boolean) {
        if (on) {
            if (since == 0L) {
                since = android.os.SystemClock.uptimeMillis()
                main.postDelayed(flush, LONGEST)
            }
            return
        }
        since = 0L
        main.removeCallbacks(flush)
        val all = views.toList()
        views.clear()
        all.forEach { it.release() }
    }
}

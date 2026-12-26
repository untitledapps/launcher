package app.untitledlauncher.system

import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** A swipe on a widget's list goes to the list when it has more that way. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [37])
class WidgetScrollTest {
    @Test
    fun aListWithMoreBelowTakesAnUpwardSwipe() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val widget = WidgetView(ctx)
        val list = ScrollView(ctx)
        val items = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        repeat(20) { items.addView(View(ctx), ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 100)) }
        list.addView(items)
        widget.addView(list, FrameLayout.LayoutParams(400, 300))
        widget.measure(View.MeasureSpec.makeMeasureSpec(400, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(300, View.MeasureSpec.EXACTLY))
        widget.layout(0, 0, 400, 300)
        // Home took every vertical swipe: the list never moved.
        assertTrue(widget.scrollsAt(200f, 150f, up = true))
        // At its top, a downward swipe is home's (its scroll, the drawer).
        assertFalse(widget.scrollsAt(200f, 150f, up = false))
        // Off the widget: home's.
        assertFalse(widget.scrollsAt(200f, 450f, up = true))
    }
}

package com.shomer.calendar

import android.app.Activity
import android.os.Looper
import android.view.View
import android.widget.FrameLayout
import android.widget.ScrollView
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.LooperMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30])
@LooperMode(LooperMode.Mode.PAUSED)
class FocusNavTest {
    @Test fun queuedScrollFollowsCurrentFocusIncludingFocusedDescendants() {
        val controller = Robolectric.buildActivity(Activity::class.java).setup()
        try {
            val activity = controller.get()
            val scroll = ScrollView(activity)
            val contents = FrameLayout(activity).apply { minimumHeight = 1000 }
            val near = View(activity).apply { isFocusableInTouchMode = true }
            val far = FrameLayout(activity)
            val field = View(activity).apply { isFocusableInTouchMode = true }
            far.addView(field, FrameLayout.LayoutParams(100, 40))
            contents.addView(near, FrameLayout.LayoutParams(100, 40))
            contents.addView(far, FrameLayout.LayoutParams(100, 40).apply { topMargin = 700 })
            scroll.addView(contents)
            activity.setContentView(scroll)
            val main = shadowOf(Looper.getMainLooper())
            main.idle()
            scroll.measure(
                View.MeasureSpec.makeMeasureSpec(240, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(200, View.MeasureSpec.EXACTLY)
            )
            scroll.layout(0, 0, 240, 200)

            assertTrue(field.requestFocus())
            FocusNav.ensureVisible(scroll, far, 0)
            assertTrue(near.requestFocus())
            scroll.scrollTo(0, 0)
            main.idle()
            assertEquals(0, scroll.scrollY)

            assertTrue(field.requestFocus())
            scroll.scrollTo(0, 0)
            FocusNav.ensureVisible(scroll, far, 0)
            main.idle()
            assertTrue(scroll.scrollY > 0)
        } finally {
            controller.pause().stop().destroy()
        }
    }
}

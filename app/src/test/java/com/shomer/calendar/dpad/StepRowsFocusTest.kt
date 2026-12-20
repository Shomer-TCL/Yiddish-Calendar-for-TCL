package com.shomer.calendar.dpad

import android.app.Activity
import android.content.Context
import android.graphics.Rect
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30])
class StepRowsFocusTest {
    private class Row(context: Context) : View(context) {
        var rejectFocus = false

        init {
            isFocusableInTouchMode = true
        }

        override fun requestFocus(direction: Int, previouslyFocusedRect: Rect?): Boolean =
            !rejectFocus && super.requestFocus(direction, previouslyFocusedRect)
    }

    @Test fun usesRealFocusAndDoesNotAdvanceUntilTargetAcceptsFocus() {
        val controller = Robolectric.buildActivity(Activity::class.java).setup()
        try {
            val activity = controller.get()
            val rows = List(4) { Row(activity) }
            val scroll = ScrollView(activity).apply {
                addView(LinearLayout(activity).apply {
                    orientation = LinearLayout.VERTICAL
                    rows.forEach { addView(it) }
                })
            }
            activity.setContentView(scroll)
            assertTrue(rows[1].requestFocus())
            rows[2].visibility = View.GONE
            rows[3].rejectFocus = true

            // Android can restore focus independently of the caller's old index.
            assertEquals(1, Dpad.stepRows(scroll, rows, index = 0, down = true))
            assertTrue(rows[1].hasFocus())

            rows[3].rejectFocus = false
            assertEquals(3, Dpad.stepRows(scroll, rows, index = 1, down = true))
            assertTrue(rows[3].hasFocus())
        } finally {
            controller.pause().stop().destroy()
        }
    }
}

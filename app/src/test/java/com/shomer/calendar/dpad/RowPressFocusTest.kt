package com.shomer.calendar.dpad

import android.app.Activity
import android.content.Context
import android.view.KeyEvent
import android.view.View
import android.widget.LinearLayout
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30])
class RowPressFocusTest {
    private class Row(context: Context) : View(context) {
        fun send(action: Int, downTime: Long, repeat: Int = 0, flags: Int = 0) =
            dispatchKeyEvent(KeyEvent(downTime, downTime + repeat, action, KeyEvent.KEYCODE_DPAD_CENTER,
                repeat, 0, 0, 0, flags))
    }

    @Test fun directionPressInterruptsOkEvenIfFocusDoesNotMove() {
        val controller = Robolectric.buildActivity(Activity::class.java).setup()
        try {
            val activity = controller.get()
            InstrumentationRegistry.getInstrumentation().setInTouchMode(false)
            val row = Row(activity).apply { isFocusableInTouchMode = true }
            activity.setContentView(row)
            var clicks = 0
            var holds = 0
            Dpad.installOkPress(row, { clicks++ }, { holds++ })
            assertTrue(row.requestFocus())
            row.send(KeyEvent.ACTION_DOWN, 50)
            row.dispatchKeyEvent(KeyEvent(51, 51, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_DOWN, 0))
            assertTrue(row.hasFocus())
            row.send(KeyEvent.ACTION_DOWN, 50, repeat = 1)
            row.send(KeyEvent.ACTION_UP, 50)
            assertEquals(0, holds)
            assertEquals(0, clicks)
            row.send(KeyEvent.ACTION_DOWN, 100)
            row.send(KeyEvent.ACTION_UP, 100)
            assertEquals(1, clicks)
        } finally {
            controller.pause().stop().destroy()
        }
    }

    @Test fun leavingAndReturningToRowDisarmsOldHoldInLtrAndRtl() {
        for (direction in listOf(View.LAYOUT_DIRECTION_LTR, View.LAYOUT_DIRECTION_RTL)) {
            val controller = Robolectric.buildActivity(Activity::class.java).setup()
            try {
                val activity = controller.get()
                InstrumentationRegistry.getInstrumentation().setInTouchMode(false)
                val row = Row(activity).apply { isFocusableInTouchMode = true }
                val other = View(activity).apply { isFocusableInTouchMode = true }
                val group = LinearLayout(activity).apply {
                    layoutDirection = direction
                    addView(row)
                    addView(other)
                }
                activity.setContentView(group)
                var clicks = 0
                var holds = 0
                var losses = 0
                row.setOnFocusChangeListener { _, hasFocus -> if (!hasFocus) losses++ }
                Dpad.installOkPress(row, { clicks++ }, { holds++ })
                assertTrue(row.requestFocus())
                row.send(KeyEvent.ACTION_DOWN, 50)
                assertTrue(other.requestFocus())
                assertTrue(row.requestFocus())
                row.send(KeyEvent.ACTION_DOWN, 50, repeat = 1)
                row.send(KeyEvent.ACTION_UP, 50)
                assertEquals(1, losses)
                assertEquals(0, holds)
                assertEquals(0, clicks)
                row.send(KeyEvent.ACTION_DOWN, 100)
                row.send(KeyEvent.ACTION_UP, 100)
                assertEquals(1, clicks)
            } finally {
                controller.pause().stop().destroy()
            }
        }
    }
}

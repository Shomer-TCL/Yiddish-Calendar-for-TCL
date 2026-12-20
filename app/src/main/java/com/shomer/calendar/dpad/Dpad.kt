package com.shomer.calendar.dpad

import android.view.KeyEvent
import android.view.View
import android.view.ViewTreeObserver
import android.widget.ScrollView
import com.shomer.calendar.R
import com.shomer.calendar.SoftKeys

/**
 * Small D-pad layer for the flip phone (no touch, no Menu key). Only the parts this app uses:
 *  - [isOk]: the keys that mean OK.
 *  - [installOkPress]: OK acts on its UP; a held OK runs a row's second action instead (once), and its UP is then swallowed.
 *  - [stepRows]: Up/Down on a page of rows inside a ScrollView: one row per press, but text between or around the
 *    rows is never skipped (the page scrolls a step first), and the page stops cleanly at both ends.
 *  - [scrollPage]: Up/Down on a page of plain text: one step per press.
 */
object Dpad {
    /** One scroll step, in dp. */
    const val STEP_DP = 60f

    fun isOk(code: Int): Boolean = SoftKeys.isCenter(code)

    fun stepPx(v: View): Int = (STEP_DP * v.resources.displayMetrics.density + 0.5f).toInt()

    /** Scrolls a text page one step; true when the key was Up/Down (always consumed, even at the ends). */
    fun scrollPage(scroll: ScrollView, event: KeyEvent): Boolean {
        val down = when (event.keyCode) {
            KeyEvent.KEYCODE_DPAD_DOWN -> true
            KeyEvent.KEYCODE_DPAD_UP -> false
            else -> return false
        }
        if (event.action == KeyEvent.ACTION_DOWN && !event.isCanceled && scroll.canScrollVertically(if (down) 1 else -1)) {
            scroll.smoothScrollBy(0, if (down) stepPx(scroll) else -stepPx(scroll))
        }
        return true
    }

    /** Top of [child] in [scroll]'s content coordinates. */
    fun topIn(scroll: ScrollView, child: View): Int {
        var y = 0
        var v: View = child
        while (v.parent is View && v.parent !== scroll) {
            y += v.top
            v = v.parent as View
        }
        return y + v.top
    }

    /**
     * One Up/Down press on a page of focusable [rows] (focus currently on rows[index]).
     * The next row gets focus when it is on screen or one step away; otherwise the page scrolls one step so the
     * text in between can be read. At the first/last row the page still scrolls to show what is above/below it.
     * Returns the index that now has focus (unchanged when the page only scrolled).
     */
    fun stepRows(scroll: ScrollView, rows: List<View>, index: Int, down: Boolean): Int {
        if (rows.isEmpty()) {
            if (scroll.canScrollVertically(if (down) 1 else -1)) scroll.smoothScrollBy(0, if (down) stepPx(scroll) else -stepPx(scroll))
            return index
        }
        val focused = rows.indexOfFirst { it.hasFocus() }
        val cur = if (focused >= 0) focused else index.coerceIn(0, rows.lastIndex)
        val direction = if (down) 1 else -1
        var next = cur + direction
        while (next in rows.indices && (!rows[next].isFocusable || rows[next].visibility != View.VISIBLE)) {
            next += direction
        }
        val step = stepPx(scroll)
        val visTop = scroll.scrollY
        val visBot = visTop + scroll.height - scroll.paddingTop - scroll.paddingBottom
        if (next in rows.indices) {
            val row = rows[next]
            // Not laid out yet (or a test without layout): just move, as before.
            if (scroll.height == 0 || row.height == 0) return if (row.requestFocus()) next else cur
            val top = topIn(scroll, row)
            val bottom = top + row.height
            val near = if (down) bottom <= visBot + step else top >= visTop - step
            if (near && row.requestFocus()) return next
        }
        // Next row is far off (or there is none): scroll one step, clamped by the ScrollView itself.
        if (scroll.canScrollVertically(if (down) 1 else -1)) scroll.smoothScrollBy(0, if (down) step else -step)
        return cur
    }

    /** Activities that consume directions before Android dispatches to the child still cancel a row OK. */
    internal fun interruptForDirection(focused: View?, event: KeyEvent) {
        if (event.action != KeyEvent.ACTION_DOWN ||
            event.keyCode !in KeyEvent.KEYCODE_DPAD_UP..KeyEvent.KEYCODE_DPAD_RIGHT) return
        var row = focused
        while (row != null) {
            val press = row.getTag(R.id.row_press_state) as? RowPress
            if (press != null) {
                press.clear()
                return
            }
            row = row.parent as? View
        }
    }

    /**
     * OK acts on the same uninterrupted press that began on this row. Hardware repeats may
     * invoke [onHold] once; a hold never also clicks. Preserve the row's visual focus listener.
     */
    fun installOkPress(view: View, onClick: () -> Unit, onHold: (() -> Unit)? = null) {
        val press = RowPress()
        view.setTag(R.id.row_press_state, press)
        val originalFocus = view.onFocusChangeListener
        view.setOnFocusChangeListener { v, hasFocus ->
            if (!hasFocus) press.clear()
            originalFocus?.onFocusChange(v, hasFocus)
        }
        val windowFocus = ViewTreeObserver.OnWindowFocusChangeListener { hasFocus ->
            if (!hasFocus) press.clear()
        }
        var observer: ViewTreeObserver? = null
        fun watchWindow() {
            view.viewTreeObserver.also {
                it.addOnWindowFocusChangeListener(windowFocus)
                observer = it
            }
        }
        view.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) = watchWindow()

            override fun onViewDetachedFromWindow(v: View) {
                press.clear()
                observer?.takeIf { it.isAlive }?.removeOnWindowFocusChangeListener(windowFocus)
                observer = null
            }
        })
        if (view.isAttachedToWindow) watchWindow()
        view.setOnKeyListener { _, keyCode, event ->
            if (!isOk(keyCode)) {
                // A direction press can scroll without moving focus. It still interrupts OK.
                if (event.action == KeyEvent.ACTION_DOWN && keyCode in KeyEvent.KEYCODE_DPAD_UP..KeyEvent.KEYCODE_DPAD_RIGHT) {
                    press.clear()
                }
                return@setOnKeyListener false
            }
            val key = RowPress.Key(keyCode, event.deviceId, event.downTime)
            val action = when (event.action) {
                KeyEvent.ACTION_DOWN -> press.down(key, event.repeatCount, event.isCanceled, onHold != null)
                KeyEvent.ACTION_UP -> press.up(key, event.isCanceled)
                else -> RowPress.Action.NONE
            }
            when (action) {
                RowPress.Action.CLICK -> onClick()
                RowPress.Action.HOLD -> onHold?.invoke()
                RowPress.Action.NONE -> Unit
            }
            true
        }
    }
}

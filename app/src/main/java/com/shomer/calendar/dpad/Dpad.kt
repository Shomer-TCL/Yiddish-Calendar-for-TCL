package com.shomer.calendar.dpad

import android.view.KeyEvent
import android.view.View
import android.widget.ScrollView
import com.shomer.calendar.SoftKeys

/**
 * Small D-pad layer for the flip phone (no touch, no Menu key). Only the parts this app uses:
 *  - [isOk]: the keys that mean OK.
 *  - [OkPress]: OK acts on its UP; a held OK runs a row's second action instead (once), and its UP is then swallowed.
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
        if (event.action == KeyEvent.ACTION_DOWN && scroll.canScrollVertically(if (down) 1 else -1)) {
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
        val cur = index.coerceIn(0, rows.lastIndex)
        val next = cur + if (down) 1 else -1
        val step = stepPx(scroll)
        val visTop = scroll.scrollY
        val visBot = visTop + scroll.height - scroll.paddingTop - scroll.paddingBottom
        if (next in rows.indices) {
            val row = rows[next]
            // Not laid out yet (or a test without layout): just move, as before.
            if (scroll.height == 0 || row.height == 0) { row.requestFocus(); return next }
            val top = topIn(scroll, row)
            val bottom = top + row.height
            val near = if (down) bottom <= visBot + step else top >= visTop - step
            if (near) { row.requestFocus(); return next }
        }
        // Next row is far off (or there is none): scroll one step, clamped by the ScrollView itself.
        if (scroll.canScrollVertically(if (down) 1 else -1)) scroll.smoothScrollBy(0, if (down) step else -step)
        return cur
    }

    /**
     * OK handling for one row, as its OnKeyListener. OK DOWNs are consumed; the row acts on the UP of a press that
     * started on it (the OK that opened this screen does not act). Holding OK runs [onHold] once (when given)
     * and the UP after it does nothing. Without [onHold], a held OK still acts once on its UP.
     */
    class OkPress(private val onClick: () -> Unit, private val onHold: (() -> Unit)? = null) : View.OnKeyListener {
        private var down = false
        private var held = false

        override fun onKey(v: View?, keyCode: Int, event: KeyEvent): Boolean {
            if (!isOk(keyCode)) return false
            when (event.action) {
                KeyEvent.ACTION_DOWN -> {
                    if (event.repeatCount == 0) { down = true; held = false }
                    else if (down && !held && onHold != null) { held = true; onHold.invoke() }
                }
                KeyEvent.ACTION_UP -> {
                    val act = down && !held && !event.isCanceled
                    down = false; held = false
                    if (act) onClick()
                }
            }
            return true
        }
    }
}

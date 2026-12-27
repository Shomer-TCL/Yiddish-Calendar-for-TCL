package com.shomer.calendar

import android.view.View
import android.view.ViewGroup
import android.widget.TextView

/**
 * The words of the focused row take the focus color, and get their own color back when it is left.
 * One listener for the whole window, so every row, pop-up item and text box is covered.
 */
fun View.tintFocusedText(p: Palette) {
    if (getTag(R.id.unfocused_color) != null) return // this window already has its listener
    setTag(R.id.unfocused_color, 0)
    viewTreeObserver.addOnGlobalFocusChangeListener { old, new ->
        old?.setFocusedText(null)
        new?.setFocusedText(p)
    }
    // Focus given while the screen was still being built is not reported.
    post { findFocus()?.setFocusedText(p) }
}

/** [p] = focused; null = not focused any more. */
fun View.setFocusedText(p: Palette?) {
    if (this is ViewGroup) for (i in 0 until childCount) getChildAt(i).setFocusedText(p)
    if (this !is TextView) return
    val own = getTag(R.id.unfocused_color) as? Int
    if (p != null && own == null) {
        setTag(R.id.unfocused_color, currentTextColor)
        setTextColor(p.focusText)
        if (hint != null) setHintTextColor(p.sub) // the usual hint color is too weak on the focus fill
    } else if (p == null && own != null) {
        setTag(R.id.unfocused_color, null)
        setTextColor(own)
    }
}

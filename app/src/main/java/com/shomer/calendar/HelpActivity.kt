package com.shomer.calendar

import androidx.appcompat.widget.AppCompatTextView
import android.graphics.Typeface
import android.os.Bundle
import android.view.KeyEvent
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import com.shomer.calendar.dpad.Dpad

/**
 * Menu → Help: short, plain help for keys, soft keys, touch and the New event screen.
 * Exactly one help block in the selected language. D-pad up/down scrolls.
 */
class HelpActivity : BaseActivity() {
    private lateinit var scroll: ScrollView

    private fun keys() = listOf(
        "OK" to t(R.string.l_open_the_selected_day),
        "D-pad" to t(R.string.l_move_to_another_day),
        t(R.string.sk_menu) to t(R.string.l_left_soft_key_the_menu),
        t(R.string.sk_add) to t(R.string.l_right_soft_key_new_event),
        "4  6" to t(R.string.l_change_month),
        "1  3" to t(R.string.l_change_year),
        "0" to t(R.string.l_today),
        "*" to t(R.string.l_go_to_date),
        "#" to t(R.string.l_hebrew_gregorian_months),
        t(R.string.sk_back) to t(R.string.l_leave_the_screen)
    )
    private fun notes() = listOf(
        t(R.string.l_touch) to t(R.string.l_tap_a_day_to_select_it_tap_again_to_open_swipe_up_or_down_to_change_155),
        t(R.string.new_event) to t(R.string.l_press_ok_or_tap_on_a_row_to_choose_use_days_for_an_event_of_several_156),
        t(R.string.l_language) to t(R.string.l_settings_top_row_in_settings_press_0_for_english),
        t(R.string.l_zmanim) to t(R.string.l_open_a_day_then_ok_on_zmanim_left_right_another_day_0_today_ok_on_a_158)
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_day)
        setHeader(t(R.string.l_help))
        setSoftKeys("", "", t(R.string.sk_back))
        scroll = findViewById(R.id.scroll)
        scroll.isFocusable = true
        val content = findViewById<LinearLayout>(R.id.content)
        content.setPadding(0, dp(8f), 0, dp(8f))
        content.addView(block())
        scroll.requestFocus()
    }

    private fun block(): LinearLayout {
        val p = palette
        val card = sectionCard(this).also { it.setPadding(dp(12f), dp(8f), dp(12f), dp(10f)) }
        (card.layoutParams as? LinearLayout.LayoutParams)?.bottomMargin = dp(8f)
        fun text(t: String, color: Int = p.text, size: Float = 13f, bold: Boolean = false) = AppCompatTextView(this).apply {
            text = t; textSize = size; setTextColor(color)
            if (bold) setTypeface(typeface, Typeface.BOLD)
            includeFontPadding = false
            setLineSpacing(dp(2f).toFloat(), 1f)
            setPadding(0, dp(3f), 0, dp(3f))
            applyBidi()
        }
        card.addView(text(t(R.string.l_keys), p.sub, 11f, bold = true))
        for ((key, description) in keys()) {
            card.addView(LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutDirection = if (prefs.language.rtl) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
                setPadding(0, dp(1f), 0, dp(1f))
                addView(text(description).apply {
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                })
                addView(AppCompatTextView(this@HelpActivity).apply {
                    text = key
                    textSize = 13f; setTextColor(p.text); setTypeface(typeface, Typeface.BOLD); maxLines = 1
                    textDirection = View.TEXT_DIRECTION_LTR // "4  6" stays in key order
                    gravity = android.view.Gravity.CENTER
                    layoutParams = LinearLayout.LayoutParams(dp(46f), LinearLayout.LayoutParams.WRAP_CONTENT)
                })
            })
        }
        for ((head, description) in notes()) {
            card.addView(text(head, p.sub, 11f, bold = true).apply { setPadding(0, dp(8f), 0, dp(2f)) })
            card.addView(text(description))
        }
        return card
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (Dpad.scrollPage(scroll, event)) return true
        return super.dispatchKeyEvent(event)
    }
}

package com.shomer.calendar

import androidx.appcompat.widget.AppCompatTextView
import android.graphics.Typeface
import android.os.Bundle
import android.view.KeyEvent
import android.widget.LinearLayout
import android.widget.ScrollView
import com.shomer.calendar.dpad.Dpad
import android.widget.TextView

/**
 * One-screen About page (Menu → About and Settings → About). Fits 240x320 dp;
 * D-pad up/down scrolls if a larger font ever overflows.
 */
class AboutActivity : BaseActivity() {
    private lateinit var scroll: ScrollView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_day)
        setHeader(t(R.string.l_about))
        // The key-test screen is a developer tool: debug builds only.
        setSoftKeys(if (BuildConfig.DEBUG) t(R.string.l_keys) else "", "", t(R.string.sk_back))
        scroll = findViewById(R.id.scroll)
        scroll.isFocusable = true
        val content = findViewById<LinearLayout>(R.id.content)
        content.setPadding(0, dp(8f), 0, dp(8f))
        val version = BuildConfig.VERSION_NAME
        val p = palette
        val card = sectionCard(this).also { it.setPadding(dp(12f), dp(10f), dp(12f), dp(12f)) }
        content.addView(card)
        card.addView(AppCompatTextView(this).apply {
            text = t(R.string.app_name) + if (version.isEmpty()) "" else "  $version"
            textSize = 16f
            setTextColor(p.text)
            setTypeface(typeface, Typeface.BOLD)
            setPadding(0, 0, 0, dp(8f))
            applyBidi()
        })
        fun para(t: String, color: Int = p.text, size: Float = 13f) = card.addView(AppCompatTextView(this).apply {
            text = t; textSize = size; setTextColor(color)
            includeFontPadding = false
            setLineSpacing(dp(2f).toFloat(), 1f)
            setPadding(0, dp(4f), 0, dp(4f))
            applyBidi()
        })
        para(t(R.string.l_offline_no_ads_no_internet))
        para(t(R.string.l_keys), p.sub, 11f)
        // One key per line: what it does on the reading side, the key itself on the far side.
        for ((action, key) in listOf(
            t(R.string.l_next_previous_month) to "4  6",
            t(R.string.l_next_previous_year) to "1  3",
            t(R.string.l_today) to "0",
            t(R.string.l_go_to_date) to "*",
            t(R.string.l_hebrew_gregorian) to "#",
        )) {
            card.addView(LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutDirection = if (prefs.language.rtl) android.view.View.LAYOUT_DIRECTION_RTL else android.view.View.LAYOUT_DIRECTION_LTR
                setPadding(0, dp(2f), 0, dp(2f))
                addView(AppCompatTextView(this@AboutActivity).apply {
                    text = action; textSize = 13f; setTextColor(p.text); maxLines = 1; applyBidi()
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                })
                addView(AppCompatTextView(this@AboutActivity).apply {
                    text = key; textSize = 13f; setTextColor(p.text); setTypeface(typeface, Typeface.BOLD); maxLines = 1
                    textDirection = android.view.View.TEXT_DIRECTION_LTR
                    layoutParams = LinearLayout.LayoutParams(dp(34f), LinearLayout.LayoutParams.WRAP_CONTENT)
                    gravity = android.view.Gravity.CENTER
                })
            })
        }
        para(t(R.string.l_language), p.sub, 11f)
        para(t(R.string.l_settings_top_row))
        para(t(R.string.l_credits), p.sub, 11f)
        para("KosherJava (LGPL)")
        para("Calendar by kizitonwose (MIT)")
        para("Noto Sans Hebrew (OFL)")
        para("Hebcal.com (CC BY 4.0)")
        scroll.requestFocus()
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (Dpad.scrollPage(scroll, event)) return true
        return super.dispatchKeyEvent(event)
    }

    /** Left soft key (debug builds): key test, so testers can report what their phone's keys send. */
    override fun onLeftSoft() {
        if (BuildConfig.DEBUG) startActivity(android.content.Intent(this, KeyTestActivity::class.java))
    }
}

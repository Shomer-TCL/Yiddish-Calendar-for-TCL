package com.shomer.calendar

import androidx.appcompat.widget.AppCompatTextView
import android.content.Intent
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import com.shomer.calendar.dpad.Dpad
import android.widget.TextView
import java.time.LocalDate

/**
 * All zmanim for one day (opened from the Zmanim row on the day screen).
 * Up/Down move row by row, OK shows the opinion behind a time, Left/Right change the day, 0 = today.
 * Left soft = Menu (Zmanim settings, Today), right soft = Back.
 */
open class ZmanimActivity : BaseActivity() {
    companion object {
        const val EXTRA_DATE = "date"
        private const val STATE_FOCUS_ID = "zmanim.focus.id"
        private const val STATE_FOCUS_INDEX = "zmanim.focus.index"
    }

    private lateinit var date: LocalDate
    private lateinit var scroll: ScrollView
    private lateinit var rows: LinearLayout
    private val focusRows = mutableListOf<View>()
    private var index = 0
    private var restoredFocusId: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_list)
        date = readable(savedInstanceState?.getLong(EXTRA_DATE) ?: askedDate(intent))
        index = savedInstanceState?.getInt(STATE_FOCUS_INDEX)?.coerceAtLeast(0) ?: 0
        restoredFocusId = savedInstanceState?.getString(STATE_FOCUS_ID)
        scroll = findViewById(R.id.scroll)
        scroll.isFocusable = false
        rows = findViewById(R.id.rows)
    }

    private fun askedDate(from: Intent) = from.getLongExtra(EXTRA_DATE, LocalDate.now().toEpochDay())

    /** The launcher's card can send any number: an odd date falls back to today. */
    private fun readable(day: Long): LocalDate =
        LocalDate.ofEpochDay(if (day in -200_000L..200_000L) day else LocalDate.now().toEpochDay())

    /** Shows the day `from` asks for, from the top, as if just opened. onResume draws it. */
    protected fun startOver(from: Intent) {
        date = readable(askedDate(from))
        index = 0
        restoredFocusId = null
        focusRows.clear()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putLong(EXTRA_DATE, date.toEpochDay())
        outState.putInt(STATE_FOCUS_INDEX, index)
        val focused = focusRows.firstOrNull { it.isFocused } ?: focusRows.getOrNull(index)
        outState.putString(STATE_FOCUS_ID, focused?.tag as? String ?: restoredFocusId)
    }

    override fun onResume() {
        super.onResume()
        render()
    }

    private val heUi get() = prefs.hebrewText >= 2

    private fun render(keepFocusedTime: Boolean = true) {
        val wanted = if (keepFocusedTime) {
            focusRows.firstOrNull { it.isFocused }?.tag ?: restoredFocusId
        } else null
        restoredFocusId = null
        val keep = index
        rows.removeAllViews()
        focusRows.clear()
        val p = palette
        setHeader(luach.fullHebrewDate(date).substringBeforeLast(' '), luach.gregShort(date).substringAfter(' '))
        findViewById<TextView>(R.id.headerRight).textSize = 14f

        val place = prefs.zmPlace
        val hint = findViewById<TextView>(R.id.hint)
        // Weekday + full date line, like the day screen.
        rows.addView(line(luach.gregLong(date), "", p.sub, 12f))
        if (prefs.zmShowPlace) {
            hint.visibility = View.GONE
            val card = sectionCard(this).apply { (layoutParams as LinearLayout.LayoutParams).topMargin = dp(4f) }
            card.addView(line(tr("Place"), place.name, p.text, 12f))
            card.addView(line(tr("Time zone"), place.tz, p.text, 12f))
            val elev = if (prefs.zmElevation > 0) " · ${prefs.zmElevation.toInt()} m" else ""
            card.addView(line(tr("Location"), "\u2066%.4f, %.4f\u2069".format(java.util.Locale.US, place.lat, place.lon) + elev, p.text, 12f))
            rows.addView(card)
        } else {
            hint.visibility = View.VISIBLE
            hint.text = place.name
        }

        val items = Zmanim.forDay(prefs, date)
        val groups = if (heUi || Zmanim.hebrewNames(prefs)) Zmanim.GROUPS_HE else Zmanim.GROUPS
        var lastGroup = -1
        if (items.isEmpty()) rows.addView(line(tr("No times. Sun does not rise or set here today, or all are hidden."), "", p.sub, 13f))
        for (it in items) {
            if (prefs.zmGrouped && it.def.group != lastGroup) {
                lastGroup = it.def.group
                rows.addView(sectionHeader(this, groups[lastGroup], first = false))
            }
            rows.addView(zmanRow(it))
        }
        val hasTimes = focusRows.isNotEmpty()
        setSoftKeys(getString(R.string.sk_menu), if (hasTimes) getString(R.string.sk_open) else "", getString(R.string.sk_back))
        scroll.isFocusable = !hasTimes
        if (hasTimes) {
            val matching = wanted?.let { id -> focusRows.indexOfFirst { it.tag == id } } ?: -1
            index = if (matching >= 0) matching else keep.coerceIn(0, focusRows.lastIndex)
            focusRows[index].requestFocus()
        } else scroll.requestFocus()
    }

    /** The name reads from its own side of the row and the time sits at the far end, bold: never "9:30AMSunset". */
    private fun zmanRow(item: Zmanim.Item): View = LinearLayout(this).apply {
        tag = item.def.id
        layoutDirection = if (startsRtl(item.label)) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        isFocusable = true
        isClickable = true
        minimumHeight = dp(34f)
        setBackgroundResource(R.drawable.row_bg_ripple)
        setPadding(dp(10f), dp(4f), dp(10f), dp(4f))
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            .also { it.setMargins(dp(6f), dp(1f), dp(6f), 0) }
        addView(AppCompatTextView(this@ZmanimActivity).apply {
            text = item.label; textSize = 14f; setTextColor(palette.sub); maxLines = 2; applyBidi()
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        addView(AppCompatTextView(this@ZmanimActivity).apply {
            text = Zmanim.format(prefs, item.time, item.def.late); textSize = 15f; setTextColor(palette.text)
            setTypeface(typeface, Typeface.BOLD); maxLines = 1
            textDirection = View.TEXT_DIRECTION_LTR
            // The gap goes on the name's side, set outright: a start padding stayed on the left in Hebrew rows.
            if (startsRtl(item.label)) setPadding(0, 0, dp(12f), 0) else setPadding(dp(12f), 0, 0, 0)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        })
        val me = this
        focusRows += me
        setOnFocusChangeListener { _, has ->
            if (has) { index = focusRows.indexOf(me).coerceAtLeast(0); FocusNav.ensureVisible(scroll, me, dp(24f)) }
        }
        setOnClickListener { details(item) }
        Dpad.installOkPress(this, onClick = { details(item) })
    }

    /** OK on a time: its name in both scripts, the exact time with seconds, and the opinion it follows. */
    private fun details(item: Zmanim.Item) {
        KeyDialog(this).title(Zmanim.format(prefs, item.time, item.def.late, seconds = true))
            .line(item.label)
            .line(if (Zmanim.hebrewNames(prefs)) item.def.en else item.def.he)
            .line(item.def.note)
            .show()
    }

    private fun line(a: String, b: String, color: Int, size: Float) = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        isFocusable = false
        setPaddingRelative(dp(12f), dp(2f), dp(12f), dp(2f))
        addView(AppCompatTextView(this@ZmanimActivity).apply {
            text = a; textSize = size; setTextColor(color); applyBidi()
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        })
        if (b.isNotEmpty()) addView(AppCompatTextView(this@ZmanimActivity).apply {
            text = b; textSize = size; setTextColor(color); maxLines = 2
            // Value at the far end of the row in both directions (RTL: left, LTR: right), whatever the
            // value's own language; the gap is on the label side. gravity=END followed the value's text
            // direction, so an English value in an RTL row sat right against its label ("...Park)Place").
            textDirection = View.TEXT_DIRECTION_FIRST_STRONG; textAlignment = View.TEXT_ALIGNMENT_VIEW_END
            setPaddingRelative(dp(8f), 0, 0, 0)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
    }

    override fun onLeftSoft() {
        KeyDialog(this)
            .item("Zmanim settings") { startActivity(Intent(this, ZmanimSettingsActivity::class.java)) }
            .item("Today") { date = luach.today(); index = 0; render(keepFocusedTime = false) }
            .show()
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        Dpad.interruptForDirection(currentFocus, event)
        val code = event.keyCode
        if (code == KeyEvent.KEYCODE_DPAD_LEFT || code == KeyEvent.KEYCODE_DPAD_RIGHT) {
            if (event.action == KeyEvent.ACTION_DOWN && !event.isCanceled && event.repeatCount == 0) {
                val forward = if (prefs.rtlGrid) KeyEvent.KEYCODE_DPAD_LEFT else KeyEvent.KEYCODE_DPAD_RIGHT
                date = date.plusDays(if (code == forward) 1 else -1)
                render()
            }
            return true
        }
        if (code == KeyEvent.KEYCODE_0) {
            if (event.action == KeyEvent.ACTION_DOWN && !event.isCanceled && event.repeatCount == 0) { date = luach.today(); index = 0; render(keepFocusedTime = false) }
            return true
        }
        if (code == KeyEvent.KEYCODE_DPAD_UP || code == KeyEvent.KEYCODE_DPAD_DOWN) {
            if (event.action == KeyEvent.ACTION_DOWN && !event.isCanceled) {
                // One row per press; at the top, Up still scrolls back to the place details above the first row.
                index = Dpad.stepRows(scroll, focusRows, index, code == KeyEvent.KEYCODE_DPAD_DOWN)
            }
            return true
        }
        return super.dispatchKeyEvent(event)
    }
}

package com.shomer.calendar

import androidx.appcompat.widget.AppCompatTextView
import android.content.Intent
import android.graphics.Typeface
import android.os.Bundle
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import com.shomer.calendar.dpad.Dpad
import android.widget.TextView
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * One day: dates, parsha / holiday, omer, daf yomi, and the day's events.
 * Up/Down move between events (OK opens one). Left soft = Menu, Right soft = Back.
 */
class DayActivity : BaseActivity() {
    companion object { const val EXTRA_DATE = "date" }

    private lateinit var date: LocalDate
    private lateinit var content: LinearLayout
    private lateinit var scroll: ScrollView
    private val eventRows = mutableListOf<View>()
    private var eventIndex = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_day)
        date = LocalDate.ofEpochDay(savedInstanceState?.getLong(EXTRA_DATE) ?: intent.getLongExtra(EXTRA_DATE, LocalDate.now().toEpochDay()))
        content = findViewById(R.id.content)
        scroll = findViewById(R.id.scroll)
        scroll.isFocusable = false
        content.setPadding(0, dp(4f), 0, dp(8f))
        setSoftKeys(t(R.string.sk_menu), t(R.string.sk_open), t(R.string.sk_back))
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putLong(EXTRA_DATE, date.toEpochDay())
    }

    override fun onResume() {
        super.onResume()
        render(restoreFocus = true)
    }

    private fun render(restoreFocus: Boolean = false) {
        val wanted = if (restoreFocus) eventRows.firstOrNull { it.isFocused }?.tag else null
        content.removeAllViews()
        val p = palette
        setSoftKeys(t(R.string.sk_menu), "", t(R.string.sk_back))
        // Top bar: Hebrew date on the reading side, Gregorian date on the other side (no repeated weekday;
        // the weekday/Shabbos is the first line of the card below).
        val hebShort = luach.fullHebrewDate(date).substringBeforeLast(' ')
        setHeader(hebShort, luach.gregMonthDay(date))
        findViewById<TextView>(R.id.headerRight).textSize = 14f

        // One line: full Hebrew date with year, and the Gregorian year/weekday on the far side.
        content.addView(twoCol(luach.fullHebrewDate(date), luach.gregLong(date), p.sub, p.sub, 12f))

        // Featured card: each item (שבת פרשת…, Yom Tov, special Shabbos, ר״ח) on its own line, so Hebrew
        // and English names never get mixed up on one line.
        content.addView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundResource(R.drawable.card_bg)
            setPadding(dp(12f), dp(8f), dp(12f), dp(8f))
            layoutParams = lp(top = 6f, side = 10f)
            luach.dayTitleParts(date).forEachIndexed { i, part ->
                addView(AppCompatTextView(this@DayActivity).apply {
                    text = part
                    textSize = if (i == 0) 16f else 14f
                    setTextColor(if (i == 0) p.text else p.sub)
                    setTypeface(typeface, Typeface.BOLD)
                    setPadding(0, if (i == 0) 0 else dp(2f), 0, 0)
                    applyBidi()
                })
            }
        })

        for ((k, v) in luach.dayFacts(date)) content.addView(factRow(k, v))

        content.addView(label(t(R.string.events)))
        eventRows.clear()
        eventIndex = 0
        val read = runCatching { events.readDay(date) }.getOrElse { EventRepository.DayRead(emptyList(), true) }
        val list = read.events
        // Zmanim: shown like the first event of the day; OK opens the full list (Settings → Zmanim).
        if (prefs.zmShow) zmanimRow()?.let { it.tag = "zmanim"; eventRows += it; content.addView(it) }
        if (read.sourceUnavailable || list.isEmpty()) {
            content.addView(AppCompatTextView(this).apply {
                text = if (read.sourceUnavailable) t(R.string.l_some_events_could_not_be_loaded) else t(R.string.l_no_events); textSize = 13f; setTextColor(p.sub)
                setPadding(dp(14f), dp(8f), dp(14f), dp(8f))
                isFocusable = false
                applyBidi()
            })
        }
        if (list.isNotEmpty()) {
            for (e in list) {
                val row = eventRow(e)
                row.tag = Triple(e.local, e.id, e.startMillis)
                eventRows += row
                content.addView(row)
            }
        }
        if (eventRows.isEmpty()) {
            scroll.isFocusable = true
            scroll.requestFocus()
        } else {
            setSoftKeys(t(R.string.sk_menu), t(R.string.sk_open), t(R.string.sk_back))
            scroll.isFocusable = false
            val target = wanted?.let { key -> eventRows.firstOrNull { it.tag == key } }
            (target ?: eventRows.first()).requestFocus()
        }
    }

    /** Event-style row: "Zmanim" / "זמנים" with sunrise and sunset (and candle lighting / havdalah on those days) under it. */
    private fun zmanimRow(): View? {
        val items = runCatching { Zmanim.forDay(prefs, date, all = true) }.getOrNull() ?: return null

        fun timeFor(id: String) = items.firstOrNull { it.def.id == id }?.let { Zmanim.format(prefs, it.time, it.def.late, seconds = false) }
        val parts = mutableListOf<Pair<String, String>>() // name, time
        timeFor("sunrise")?.let { parts += t(R.string.l_sunrise) to it }
        timeFor("sunset")?.let { parts += t(R.string.l_sunset) to it }
        items.firstOrNull { it.def.id == "candles" }?.let { parts += t(R.string.l_candles) to Zmanim.format(prefs, it.time, it.def.late, seconds = false) }
        items.firstOrNull { it.def.id == "havdalah" }?.let { parts += t(R.string.l_ends) to Zmanim.format(prefs, it.time, it.def.late, seconds = false) }
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            isFocusable = true
            isClickable = true
            minimumHeight = dp(44f)
            setBackgroundResource(R.drawable.tile_bg_ripple)
            setPadding(dp(12f), dp(6f), dp(12f), dp(6f))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                .also { it.setMargins(dp(10f), dp(3f), dp(10f), 0) }
            addView(AppCompatTextView(this@DayActivity).apply {
                text = t(R.string.l_zmanim); textSize = 15f; setTypeface(typeface, Typeface.BOLD)
                setTextColor(palette.text); applyBidi()
            })
            addView(AppCompatTextView(this@DayActivity).apply {
                text = nameAndTimeLine(parts)
                textSize = 12f; setTextColor(palette.sub); maxLines = 2; applyBidi()
            })
            val me = this
            setOnFocusChangeListener { _, has ->
                if (has) { eventIndex = eventRows.indexOf(me).coerceAtLeast(0); FocusNav.ensureVisible(scroll, me, dp(24f)) }
            }
            setOnClickListener { openZmanim() }
            // Act on OK's UP only after its DOWN reached this row, so the OK press that opened the day does not open Zmanim.
            Dpad.installOkPress(this, onClick = { openZmanim() })
        }
    }

    /**
     * "Sunrise  6:59 AM · Sunset  4:34 PM" with the times bold and brighter than the names. The whole line reads
     * in the names' own direction (its first letter decides, so no name sits inside an isolate): in the phone's direction
     * an English line on a right-to-left phone came out as "4:34 PMSunset". Each time always reads left to right.
     */
    private fun nameAndTimeLine(parts: List<Pair<String, String>>): CharSequence = SpannableStringBuilder().apply {
        for ((name, time) in parts) {
            if (isNotEmpty()) append(" · ")
            append(name).append("\u00A0\u00A0\u2066")
            val from = length
            append(time.replace(' ', '\u00A0'))
            setSpan(StyleSpan(Typeface.BOLD), from, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            setSpan(ForegroundColorSpan(palette.text), from, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            append("\u2069")
        }
    }

    private fun openZmanim() =
        startActivity(Intent(this, ZmanimActivity::class.java).putExtra(ZmanimActivity.EXTRA_DATE, date.toEpochDay()))

    /** Multi-day event: "Day 2 of 3" in the list; (first, last, total) or null for a one-day event. */
    private fun spanOf(e: Ev): Triple<LocalDate, LocalDate, Int>? {
        val (first, last) = EventDates.span(e.startMillis, e.endMillis, e.allDay, ZoneId.systemDefault())
        val n = (last.toEpochDay() - first.toEpochDay()).toInt() + 1
        return if (n > 1) Triple(first, last, n) else null
    }

    private fun dayOfText(e: Ev): String? = spanOf(e)?.let { (first, _, n) ->
        val k = (date.toEpochDay() - first.toEpochDay()).toInt() + 1
        t(R.string.l_day_1_d_of_2_d, k, n)
    }

    private fun timeText(e: Ev): String {
        dayOfText(e)?.let { return it }
        if (e.allDay) return t(R.string.l_all_day)
        return DateTimeFormatter.ofPattern("h:mm a", prefs.language.locale).format(Instant.ofEpochMilli(e.startMillis).atZone(ZoneId.systemDefault()))
    }

    private fun eventRow(e: Ev): View {
        val timeView: TextView
        val titleView: TextView
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            isFocusable = true
            isClickable = true
            minimumHeight = dp(44f)
            setBackgroundResource(R.drawable.tile_bg_ripple)
            setPadding(dp(12f), dp(8f), dp(12f), dp(8f))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                .also { it.setMargins(dp(10f), dp(3f), dp(10f), 0) }
            // Title at start (right in RTL), time at end (left in RTL).
            titleView = AppCompatTextView(this@DayActivity).apply {
                text = eventTitle(e); textSize = 15f; setTypeface(typeface, Typeface.BOLD)
                maxLines = 2; setTextColor(palette.text); applyBidi()
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            timeView = AppCompatTextView(this@DayActivity).apply {
                text = timeText(e); textSize = 12f; setTextColor(palette.sub); applyBidiEnd()
                layoutParams = LinearLayout.LayoutParams(dp(72f), ViewGroup.LayoutParams.WRAP_CONTENT)
            }
            addView(titleView); addView(timeView)
            setOnFocusChangeListener { _, has ->
                if (has) {
                    eventIndex = eventRows.indexOf(this).coerceAtLeast(0)
                    FocusNav.ensureVisible(scroll, this, dp(24f))
                }
            }
            setOnClickListener { showEvent(e) }
            // OK opens the event; holding OK goes straight to Delete (same as the event's Delete soft key).
            Dpad.installOkPress(this, onClick = { showEvent(e) },
                onHold = if (e.deletable) ({ confirmDelete(e) }) else null)
        }
    }

    private fun eventTitle(e: Ev) = e.title.ifBlank { t(R.string.l_no_title) }

    private fun showEvent(e: Ev) {
        val d = KeyDialog(this).title(timeText(e)).line(eventTitle(e))
        spanOf(e)?.let { (first, last, _) -> d.line(luach.gregShort(first) + " – " + luach.gregShort(last)) }
        if (e.location.isNotEmpty()) d.line(t(R.string.l_where), e.location)
        if (e.notes.isNotEmpty()) d.line(e.notes.take(200))
        d.line(if (e.local) t(R.string.l_saved_on_this_phone_only) else t(R.string.l_in_the_phone_calendar))
        if (e.deletable) d.left(t(R.string.sk_delete)) { confirmDelete(e) }
        d.show()
    }

    private fun deleteMessage(result: EventRepository.DeleteResult) = when (result) {
        EventRepository.DeleteResult.DELETED -> t(R.string.l_deleted)
        EventRepository.DeleteResult.NO_PERMISSION -> t(R.string.l_allow_phone_calendar_access_to_delete_this_event)
        EventRepository.DeleteResult.READ_ONLY -> t(R.string.l_this_event_cannot_be_deleted_from_a_read_only_calendar)
        EventRepository.DeleteResult.CHANGED -> t(R.string.l_event_changed_or_is_no_longer_available)
        else -> t(R.string.l_could_not_delete)
    }

    private fun confirmDelete(e: Ev) {
        val (result, ticket) = events.prepareDelete(e)
        if (ticket == null) {
            toast(deleteMessage(result))
            return
        }
        val dialog = KeyDialog(this).title(t(R.string.l_delete)).line(eventTitle(e)).line(timeText(e))
        val dates = spanOf(e)?.let { (first, last, _) -> luach.gregShort(first) + " – " + luach.gregShort(last) }
        dialog.line(dates ?: luach.gregShort(date))
        if (ticket.calendarLabel.isNotEmpty()) dialog.line(ticket.calendarLabel)
        if (e.location.isNotEmpty()) dialog.line(t(R.string.l_where), e.location)
        when {
            ticket.exception -> dialog.line(t(R.string.l_this_removes_the_changed_occurrence_the_original_occurrence_may_reappear))
            ticket.series -> dialog.line(t(R.string.l_this_deletes_the_whole_series))
            e.local -> dialog.line(t(R.string.l_for_repeating_events_this_deletes_the_whole_series))
        }
        dialog.center(t(R.string.sk_delete)) {
            toast(deleteMessage(events.commitDelete(ticket)))
            render()
        }.show()
    }

    override fun onLeftSoft() {
        KeyDialog(this)
            .item(t(R.string.l_add_event)) { addEvent() }
            .item(t(R.string.l_zmanim)) { openZmanim() }
            .item(settingsLabel()) { startActivity(Intent(this, SettingsActivity::class.java)) }
            .show()
    }

    private fun addEvent() =
        startActivity(Intent(this, EditEventActivity::class.java).putExtra(EditEventActivity.EXTRA_DATE, date.toEpochDay()))

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        Dpad.interruptForDirection(currentFocus, event)
        val code = event.keyCode
        // Left/Right = previous/next day (same screen, no need to go back to the grid).
        if (code == KeyEvent.KEYCODE_DPAD_LEFT || code == KeyEvent.KEYCODE_DPAD_RIGHT) {
            if (event.action == KeyEvent.ACTION_DOWN && !event.isCanceled && event.repeatCount == 0) {
                val forward = if (prefs.rtlGrid) KeyEvent.KEYCODE_DPAD_LEFT else KeyEvent.KEYCODE_DPAD_RIGHT
                date = date.plusDays(if (code == forward) 1 else -1)
                scroll.scrollTo(0, 0)
                render()
            }
            return true
        }
        if (code == KeyEvent.KEYCODE_DPAD_UP || code == KeyEvent.KEYCODE_DPAD_DOWN) {
            if (event.action == KeyEvent.ACTION_DOWN && !event.isCanceled) {
                // One row per press; the day's text above the first row (and below the last) can still be scrolled to.
                eventIndex = Dpad.stepRows(scroll, eventRows, eventIndex, code == KeyEvent.KEYCODE_DPAD_DOWN)
            }
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    // ---- small view helpers ----
    private fun lp(top: Float = 0f, side: Float = 10f) = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        .also { it.setMargins(dp(side), dp(top), dp(side), 0) }

    private fun label(t: String) = AppCompatTextView(this).apply {
        androidx.core.widget.TextViewCompat.setTextAppearance(this, R.style.YC_Label)
        text = t; setPadding(dp(14f), dp(12f), dp(14f), dp(2f))
        isFocusable = false
        applyBidi()
    }

    private fun twoCol(a: String, b: String, ca: Int, cb: Int, size: Float, boldValue: Boolean = false) =
        LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            isFocusable = false
            // Hebrew on the right and English on the left in both grid directions; the other way round they met in the middle.
            if (startsRtl(a) != startsRtl(b)) {
                layoutDirection = if (startsRtl(a)) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
            }
            setPadding(dp(14f), dp(3f), dp(14f), dp(3f))
            addView(AppCompatTextView(this@DayActivity).apply {
                text = a; textSize = size; setTextColor(ca); applyBidi()
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            })
            addView(AppCompatTextView(this@DayActivity).apply {
                text = b; textSize = size; setTextColor(cb); if (boldValue) setTypeface(typeface, Typeface.BOLD)
                applyBidiEnd()
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            })
        }

    /** One line, e.g. "Daf Yomi: Temurah 34"; aligned by its own language like all text. */
    private fun factRow(label: String, value: String) = AppCompatTextView(this).apply {
        text = "$label: \u2068$value\u2069"; textSize = 13f; setTextColor(palette.text)
        isFocusable = false
        setPadding(dp(14f), dp(4f), dp(14f), dp(3f))
        applyBidi()
    }
}

package com.shomer.calendar

import androidx.appcompat.widget.AppCompatEditText
import androidx.appcompat.widget.AppCompatTextView
import android.graphics.Typeface
import android.os.Bundle
import android.text.InputType
import android.view.KeyEvent
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.time.LocalDate

/**
 * New event form: Title, Date, Days, Time, Repeat, Reminder. No arrows: OK or a tap on a row opens a
 * small pop-up list (no clock dial). Left soft = Save, Right soft = Back.
 */
class EditEventActivity : BaseActivity() {
    companion object {
        const val EXTRA_DATE = "date"
        const val MAX_DAYS = 30
        val DAY_CHOICES = (1..14).toList() + listOf(21, 30)
    }

    private lateinit var title: EditText
    private lateinit var hint: TextView
    private var date: LocalDate = LocalDate.now()
    private var minutes: Int? = null // null = all day
    private var repeat = Repeat.NEVER
    private var reminder: Int? = 15
    /** How many days the event lasts (1 = a normal one-day event). */
    private var days = 1
    private val pickRows = mutableListOf<PickRow>()
    private val reminders = listOf<Int?>(null, 0, 5, 15, 30, 60, 120, 1440)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_list)
        date = LocalDate.ofEpochDay(savedInstanceState?.getLong(EXTRA_DATE) ?: intent.getLongExtra(EXTRA_DATE, LocalDate.now().toEpochDay()))
        savedInstanceState?.let {
            minutes = it.getInt("minutes", -1).takeIf { m -> m >= 0 }
            repeat = Repeat.entries[it.getInt("repeat", 0).coerceIn(0, Repeat.entries.size - 1)]
            reminder = it.getInt("reminder", -1).takeIf { m -> m >= 0 }
            days = it.getInt("days", 1).coerceIn(1, MAX_DAYS)
        }
        setHeader(t(R.string.new_event))
        hint = findViewById(R.id.hint)
        hint.visibility = android.view.View.GONE
        val scroll = findViewById<ScrollView>(R.id.scroll)
        scroll.isFocusable = false
        val rows = findViewById<LinearLayout>(R.id.rows)
        rows.setPadding(0, dp(6f), 0, dp(8f))
        val card = sectionCard(this)
        rows.addView(card)

        val titleBlock = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            isFocusable = false
            setBackgroundResource(R.drawable.row_bg_ripple)
            setPadding(dp(12f), dp(7f), dp(12f), dp(7f))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                .also { it.setMargins(dp(4f), dp(3f), dp(4f), 0) }
        }
        val titleLabel = AppCompatTextView(this).apply {
            text = t(R.string.l_title); textSize = 10f; setTypeface(typeface, android.graphics.Typeface.BOLD)
            isAllCaps = true; setTextColor(palette.sub); applyBidi()
        }
        title = AppCompatEditText(this).apply {
            hint = t(R.string.l_type_a_title)
            textSize = 16f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(palette.text); setHintTextColor(palette.dim)
            setSingleLine(true)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            imeOptions = EditorInfo.IME_ACTION_NEXT
            background = null
            setPadding(0, dp(2f), 0, 0)
            applyBidi()
            setOnFocusChangeListener { _, has ->
                titleBlock.isActivated = has
                titleLabel.setTextColor(if (has) palette.focusText else palette.sub)
                if (has) {
                    onRowFocus(t(R.string.sk_edit))
                    FocusNav.ensureVisible(scroll, titleBlock, dp(24f))
                }
            }
        }
        titleBlock.addView(titleLabel)
        titleBlock.addView(title)
        title.setText(savedInstanceState?.getString("title").orEmpty())
        card.addView(titleBlock)

        // No arrows: each row shows its value; OK or a tap opens a pop-up list sized to its contents.
        addRow(card, PickRow(this, t(R.string.l_date), value = { dateLabel(date) }) { pickDate() })
        addRow(card, PickRow(this, t(R.string.l_days), value = { daysLabel(days, withEnd = days > 1) }) { pickDays() })
        addRow(card, PickRow(this, t(R.string.l_time), value = { timeLabel(minutes) }) { pickHour() })
        addRow(card, PickRow(this, t(R.string.l_repeat), value = { t(repeat.labelRes) }) { pickRepeat() })
        addRow(card, PickRow(this, t(R.string.l_reminder), value = { reminderLabel(reminder) }) { pickReminder() })

        setSoftKeys(t(R.string.sk_save), t(R.string.sk_edit), t(R.string.sk_back))
        val focusIndex = savedInstanceState?.getInt("focusRow", -1) ?: -1
        val target = pickRows.getOrNull(focusIndex)?.view ?: title
        if (!target.requestFocus() && target !== title) title.requestFocus()
        val titleSelectionStart = savedInstanceState?.getInt("titleSelectionStart", -1) ?: -1
        val titleSelectionEnd = savedInstanceState?.getInt("titleSelectionEnd", -1) ?: -1
        if (titleSelectionStart in 0..title.length() && titleSelectionEnd in 0..title.length()) {
            title.setSelection(titleSelectionStart, titleSelectionEnd)
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putLong(EXTRA_DATE, date.toEpochDay())
        outState.putInt("minutes", minutes ?: -1)
        outState.putInt("repeat", repeat.ordinal)
        outState.putInt("reminder", reminder ?: -1)
        outState.putInt("days", days)
        outState.putString("title", title.text.toString())
        outState.putInt("titleSelectionStart", title.selectionStart)
        outState.putInt("titleSelectionEnd", title.selectionEnd)
        outState.putInt("focusRow", pickRows.indexOfFirst { it.view.hasFocus() })
    }

    private fun addRow(parent: LinearLayout, row: PickRow) {
        parent.addView(row.view)
        pickRows += row
        val scroll = findViewById<ScrollView>(R.id.scroll)
        row.onFocus = { has ->
            if (has) {
                onRowFocus(t(R.string.sk_change))
                FocusNav.ensureVisible(scroll, row.view, dp(24f))
            }
        }
    }

    private fun refreshRows() = pickRows.forEach { it.refresh() }

    // ---------- pop-ups (D-pad: up/down + OK or the item's number; touch: tap an item; Back cancels) ----------

    private fun dateLabel(d: LocalDate) = luach.mixed(luach.fullHebrewDate(d).substringBeforeLast(' '), luach.gregShort(d))

    fun daysLabel(n: Int, withEnd: Boolean, short: Boolean = false): String {
        val count = t(if (n == 1) R.string.l_1_d_day else R.string.l_1_d_days, n)
        if (!withEnd) return count
        val last = date.plusDays(n - 1L)
        // Short in the pop-up so each choice fits on one line; with the weekday on the row.
        val end = if (short) luach.gregMonthDay(last) else luach.gregShort(last)
        return t(R.string.l_1_s_to_2_s, count, end)
    }

    /** Dates two weeks back to two months ahead; left soft key "Type" for any other date (MMDDYYYY). */
    private fun pickDate() {
        val first = date.minusDays(14)
        val list = (0 until 75).map { first.plusDays(it.toLong()) }
        KeyDialog(this).title(t(R.string.l_date))
            .choices(list.map { dateLabel(it) }, list.indexOf(date)) { i -> date = list[i]; refreshRows() }
            .left(t(R.string.l_type)) { typeDate() }
            .show()
    }

    private fun typeDate() {
        KeyDialog(this).title(t(R.string.l_date))
            .numberInput("MMDDYYYY") { s -> parseDate(s)?.let { date = it; refreshRows() } }
            .validateInput { s -> if (parseDate(s) == null) t(R.string.l_not_a_date) else null }
            .preview { s -> parseDate(s)?.let { dateLabel(it) } ?: if (s.isBlank()) t(R.string.l_type_month_day_year_mmddyyyy) else "…" }
            .show()
    }

    private fun parseDate(s: String): LocalDate? {
        val d = s.filter { it.isDigit() }
        return runCatching {
            when (d.length) {
                8 -> LocalDate.of(d.substring(4).toInt(), d.substring(0, 2).toInt(), d.substring(2, 4).toInt())
                4 -> LocalDate.of(date.year, d.substring(0, 2).toInt(), d.substring(2, 4).toInt())
                else -> null
            }
        }.getOrNull()
    }

    private fun pickDays() {
        KeyDialog(this).title(t(R.string.l_days))
            .choices(DAY_CHOICES.map { daysLabel(it, withEnd = it > 1, short = true) }, DAY_CHOICES.indexOf(days)) { i -> days = DAY_CHOICES[i]; refreshRows() }
            .show()
    }

    /** Step 1: All day, or the hour. Step 2 (for an hour): :00 / :15 / :30 / :45. */
    private fun pickHour() {
        val options = listOf(t(R.string.l_all_day)) + (0..23).map { hourLabel(it) }
        val current = minutes?.let { it / 60 + 1 } ?: 0
        KeyDialog(this).title(t(R.string.l_time))
            .choices(options, current) { i -> if (i == 0) { minutes = null; refreshRows() } else pickMinutes(i - 1) }
            .show()
    }

    private fun pickMinutes(hour: Int) {
        val steps = listOf(0, 15, 30, 45)
        val current = minutes?.takeIf { it / 60 == hour }?.let { steps.indexOf(it % 60) } ?: 0
        KeyDialog(this).title(hourLabel(hour))
            .choices(steps.map { timeLabel(hour * 60 + it) }, current) { i -> minutes = hour * 60 + steps[i]; refreshRows() }
            .show()
    }

    private fun hourLabel(h: Int) = java.time.LocalTime.of(h, 0).format(java.time.format.DateTimeFormatter.ofPattern("h a", prefs.language.locale))

    private fun pickRepeat() {
        val all = Repeat.entries.toList()
        KeyDialog(this).title(t(R.string.l_repeat))
            .choices(all.map { t(it.labelRes) }, all.indexOf(repeat)) { i -> repeat = all[i]; refreshRows() }
            .show()
    }

    private fun pickReminder() {
        KeyDialog(this).title(t(R.string.l_reminder))
            .choices(reminders.map { reminderLabel(it) }, reminders.indexOf(reminder)) { i -> reminder = reminders[i]; refreshRows() }
            .show()
    }

    override fun onBackKey() { onRightSoft() }

    private fun onRowFocus(center: String) {
        setSoftKeys(t(R.string.sk_save), center, t(R.string.sk_back))
    }

    private fun timeLabel(m: Int?): String {
        if (m == null) return t(R.string.l_all_day)
        val h = m / 60; val mm = m % 60
        return java.time.LocalTime.of(h, mm).format(java.time.format.DateTimeFormatter.ofPattern("h:mm a", prefs.language.locale))
    }

    private fun reminderLabel(r: Int?) = when (r) {
        null -> t(R.string.l_none)
        0 -> t(R.string.l_at_start_time)
        in 1..59 -> t(R.string.l_1_d_minutes_before, r)
        60 -> t(R.string.l_1_hour_before)
        1440 -> t(R.string.l_1_day_before)
        else -> t(R.string.l_1_d_hours_before, r / 60)
    }

    override fun onLeftSoft() {
        if (isFinishing) return
        val eventTitle = title.text.toString().trim()
        if (eventTitle.isEmpty()) {
            toast(t(R.string.l_type_a_title_first))
            title.requestFocus()
            return
        }
        runCatching { events.add(eventTitle, date, minutes, repeat, reminder, days) }
            .onSuccess { result ->
                val message = when (result) {
                    SaveResult.PHONE -> t(R.string.l_saved)
                    SaveResult.PHONE_WITHOUT_REMINDER -> t(R.string.l_saved_but_the_phone_calendar_could_not_set_the_reminder)
                    SaveResult.LOCAL -> t(R.string.l_saved_on_this_phone_only_no_reminders)
                }
                toast(message, long = true)
                finish()
            }
            .onFailure { toast(t(R.string.l_could_not_save), long = true) }
    }

    override fun onRightSoft() {
        if (title.text.isNotBlank()) toast(t(R.string.l_not_saved))
        finish()
    }
}

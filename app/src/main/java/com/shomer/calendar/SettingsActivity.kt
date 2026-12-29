package com.shomer.calendar

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.KeyEvent
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import com.shomer.calendar.dpad.Dpad
import android.widget.TextView
import android.widget.Toast

/**
 * Settings, in three rounded section cards that match the calendar tiles.
 *  Display:  Hebrew text (pick list: Less/More/Everything), Theme (pick list: Follow system/Shomer Light/Shomer Dark), Right-to-left [ON/OFF]
 *  Calendar: In Israel, Date changes at night, Show parsha   (toggles)
 *  Zmanim:   opens Settings → Zmanim (place, opinions, which times)
 *  Other:    Save events to (pick list), About (opens a page)
 * Two-choice settings are toggles; only lists with 3+ options open a pick list.
 * D-pad up/down moves one row at a time and keeps the focused row on screen. No Left/Right cycling.
 */
class SettingsActivity : BaseActivity() {
    private val rowList = mutableListOf<SettingRow>()
    private lateinit var scroll: ScrollView
    private var focusIndex = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_list)
        setHeader(settingsLabel())
        setSoftKeys("", t(R.string.sk_select), t(R.string.sk_back))
        findViewById<TextView>(R.id.hint).visibility = View.GONE
        scroll = findViewById(R.id.scroll)
        scroll.isFocusable = false
        val rows = findViewById<LinearLayout>(R.id.rows)
        rows.setPadding(0, dp(2f), 0, dp(10f))

        section(rows, t(R.string.l_display), first = true) { card ->
            // Language is always first: self-names in the picker and 0 resets to English.
            choice(card, t(R.string.l_language), AppLanguage.entries.map { it.display }, { prefs.language.ordinal }) { prefs.language = AppLanguage.entries[it]; relabel() }
            choice(card, t(R.string.l_theme), listOf(t(R.string.l_follow_system), t(R.string.l_shomer_light), t(R.string.l_shomer_dark)), { prefs.theme }) { prefs.theme = it; relabel() }
            toggle(card, t(R.string.l_right_to_left), { prefs.rtlGrid }) { prefs.rtlGrid = !prefs.rtlGrid; relabel() }
        }

        section(rows, t(R.string.app_name)) { card ->
            // Same as the # key on the month screen (touch-only phones have no # key). ON = Hebrew (Yiddish) months.
            // Rebuild after the calendar system changes; grid direction stays independent.
            toggle(card, t(R.string.l_hebrew_months), { prefs.hebrewMonths }, note = t(R.string.l_off_gregorian_months)) {
                prefs.applyHebrewMonths(!prefs.hebrewMonths)
                relabel()
            }
            toggle(card, t(R.string.l_in_israel), { prefs.inIsrael }) { prefs.inIsrael = !prefs.inIsrael }
            toggle(card, t(R.string.l_date_at_nightfall), { prefs.nightfall }) { prefs.nightfall = !prefs.nightfall }
            add(card, SettingRow(this, t(R.string.l_nightfall_place), SettingRow.Kind.CHOICE, { luach.nightfallPlace().name }, onOk = {
                KeyDialog(this).title(t(R.string.l_nightfall_place)).choices(
                    listOf(t(R.string.l_use_zmanim_place), t(R.string.l_brooklyn), t(R.string.l_jerusalem)),
                    prefs.nightfallLocation.ordinal,
                    listOf(t(R.string.l_uses_the_last_saved_place), t(R.string.l_fixed_place), t(R.string.l_fixed_place)),
                ) { index ->
                    prefs.nightfallLocation = NightfallLocation.entries[index]
                    changed()
                }.show()
            }))
            toggle(card, t(R.string.l_show_parsha), { prefs.showParsha }) { prefs.showParsha = !prefs.showParsha }
            toggle(card, t(R.string.l_show_daf_yomi), { prefs.showDaf }) { prefs.showDaf = !prefs.showDaf }
            toggle(card, t(R.string.l_show_amud_yomi), { prefs.showAmud }) { prefs.showAmud = !prefs.showAmud }
        }

        section(rows, t(R.string.l_zmanim)) { card ->
            add(card, SettingRow(this, t(R.string.l_zmanim), SettingRow.Kind.CHOICE, { prefs.zmPlace.name }, onOk = {
                startActivity(android.content.Intent(this, ZmanimSettingsActivity::class.java))
            }))
        }

        section(rows, t(R.string.l_other)) { card ->
            add(card, SettingRow(this, t(R.string.l_save_events_to), SettingRow.Kind.CHOICE, { events.targetLabel() }, onOk = { pickTarget() }))
            add(card, SettingRow(this, t(R.string.l_about), SettingRow.Kind.ACTION, { "" }, onOk = { about() }))
        }

        focusIndex = savedInstanceState?.getInt(KEY_FOCUS, 0)?.coerceIn(0, rowList.lastIndex) ?: 0
        rowList[focusIndex].view.requestFocus()
    }

    override fun onResume() {
        super.onResume()
        rowList.forEach { it.refresh() }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(KEY_FOCUS, focusIndex)
    }

    private fun section(parent: LinearLayout, title: String, first: Boolean = false, fill: (LinearLayout) -> Unit) {
        parent.addView(sectionHeader(this, title, first))
        val card = sectionCard(this)
        fill(card)
        parent.addView(card)
    }

    private fun add(parent: LinearLayout, row: SettingRow) {
        row.onFocus = { has ->
            if (has) {
                focusIndex = rowList.indexOf(row).coerceAtLeast(0)
                setSoftKeys("", t(when (row.kind) {
                    SettingRow.Kind.TOGGLE -> R.string.sk_change
                    SettingRow.Kind.CHOICE -> R.string.sk_select
                    SettingRow.Kind.ACTION -> R.string.sk_open
                }), t(R.string.sk_back))
                FocusNav.ensureVisible(scroll, row.view, dp(24f))
            }
        }
        rowList += row
        parent.addView(row.view)
    }

    private fun toggle(parent: LinearLayout, title: String, on: () -> Boolean, note: String = "", flip: () -> Unit) =
        add(parent, SettingRow(this, title, SettingRow.Kind.TOGGLE, { "" }, on, note, onOk = { flip(); changed() }))

    private fun choice(
        parent: LinearLayout, title: String, options: List<String>, current: () -> Int,
        notes: List<String> = emptyList(), set: (Int) -> Unit,
    ) =
        add(parent, SettingRow(this, title, SettingRow.Kind.CHOICE, { options[current().coerceIn(0, options.size - 1)] }, onOk = {
            KeyDialog(this).title(title).choices(options, current(), notes) { i ->
                if (i != current()) { set(i); changed() }
            }.show()
        }))

    private fun changed() { prefs.bump(); rowList.forEach { it.refresh() } }

    /** Hebrew-text level, theme or direction changed: words, colours or layout change, so rebuild. */
    private fun relabel() { prefs.bump(); recreate() }

    /** Pick list of writable phone calendars, plus Automatic and This phone only. */
    private fun pickTarget() {
        if (!events.hasCalendarPermission()) {
            KeyDialog(this).title(t(R.string.l_save_events_to)).choices(
                listOf(t(R.string.l_this_phone_only), t(R.string.l_use_phone_calendar)),
                0,
                listOf(t(R.string.l_no_permission_needed), t(R.string.l_requires_calendar_access)),
            ) { index ->
                if (index == 0) {
                    prefs.saveCalendarId = -2L
                    changed()
                } else {
                    androidx.core.app.ActivityCompat.requestPermissions(
                        this, arrayOf(Manifest.permission.READ_CALENDAR, Manifest.permission.WRITE_CALENDAR), REQ_CAL,
                    )
                }
            }.show()
            return
        }
        val calendars = events.writableCalendars()
        val ids = listOf(-1L) + calendars.map { it.id } + listOf(-2L)
        val names = listOf(t(R.string.l_automatic)) + calendars.map { it.name } + listOf(t(R.string.l_this_phone_only))
        KeyDialog(this).title(t(R.string.l_save_events_to)).choices(names, ids.indexOf(prefs.saveCalendarId).takeIf { it >= 0 } ?: ids.lastIndex) { i ->
            prefs.saveCalendarId = ids[i]; changed()
        }.show()
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        Dpad.interruptForDirection(currentFocus, event)
        val code = event.keyCode
        if (code == KeyEvent.KEYCODE_DPAD_UP || code == KeyEvent.KEYCODE_DPAD_DOWN) {
            if (event.action == KeyEvent.ACTION_DOWN && !event.isCanceled) {
                // One row per press; a section's text is never skipped, the page stops at both ends.
                focusIndex = Dpad.stepRows(scroll, rowList.map { it.view }, focusIndex, code == KeyEvent.KEYCODE_DPAD_DOWN)
            }
            return true
        }
        if (code == KeyEvent.KEYCODE_DPAD_LEFT || code == KeyEvent.KEYCODE_DPAD_RIGHT) return true
        // Escape hatch: 0 in Settings switches the language back to English.
        if (code == KeyEvent.KEYCODE_0) {
            if (event.action == KeyEvent.ACTION_DOWN && !event.isCanceled && event.repeatCount == 0 && prefs.language != AppLanguage.ENGLISH) {
                prefs.language = AppLanguage.ENGLISH
                Toast.makeText(this, "Language: English", Toast.LENGTH_SHORT).show()
                relabel()
            }
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode != REQ_CAL) return
        val ok = grantResults.isNotEmpty() && grantResults.all { it == PackageManager.PERMISSION_GRANTED }
        if (ok && events.hasCalendarPermission()) pickTarget()
        else toast(t(R.string.l_no_calendar_permission_events_can_still_be_saved_on_this_phone))
        changed()
    }

    companion object {
        private const val REQ_CAL = 12
        private const val KEY_FOCUS = "focus"
        /** In the order of Prefs.THEME_*. */
    }
}

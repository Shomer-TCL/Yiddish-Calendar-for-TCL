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
        setSoftKeys("", getString(R.string.sk_select), getString(R.string.sk_back))
        findViewById<TextView>(R.id.hint).visibility = View.GONE
        scroll = findViewById(R.id.scroll)
        scroll.isFocusable = false
        val rows = findViewById<LinearLayout>(R.id.rows)
        rows.setPadding(0, dp(2f), 0, dp(10f))

        section(rows, "Display", first = true) { card ->
            // Language escape: this row is always the first row and its label/values are ALWAYS in both
            // English and Yiddish, so someone who switched to Yiddish by mistake can find the way back.
            choice(card, LANGUAGE_LABEL, LANGUAGE_LEVELS, { prefs.hebrewText }, HEBREW_LEVEL_NOTES) { prefs.hebrewText = it; relabel() }
            choice(card, "Theme", THEMES, { prefs.theme }) { prefs.theme = it; relabel() }
            toggle(card, "Right-to-left", { prefs.rtlGrid }) { prefs.rtlGrid = !prefs.rtlGrid; relabel() }
        }

        section(rows, "Calendar") { card ->
            // Same as the # key on the month screen (touch-only phones have no # key). ON = Hebrew (Yiddish) months.
            // Relabel: flipping months also flips right-to-left, so the whole screen has to rebuild.
            toggle(card, "Hebrew months", { prefs.hebrewMonths }, note = "Off: Gregorian months") {
                prefs.applyHebrewMonths(!prefs.hebrewMonths)
                relabel()
            }
            toggle(card, "In Israel", { prefs.inIsrael }) { prefs.inIsrael = !prefs.inIsrael }
            toggle(card, "Date at nightfall", { prefs.nightfall }) { prefs.nightfall = !prefs.nightfall }
            add(card, SettingRow(this, "Nightfall place", SettingRow.Kind.CHOICE, { luach.nightfallPlace().name }, onOk = {
                KeyDialog(this).title("Nightfall place").choices(
                    listOf("Use zmanim place", "Brooklyn", "Jerusalem"),
                    prefs.nightfallLocation.ordinal,
                    listOf("Uses the last saved place", "Fixed place", "Fixed place"),
                ) { index ->
                    prefs.nightfallLocation = NightfallLocation.entries[index]
                    changed()
                }.show()
            }))
            toggle(card, "Show parsha", { prefs.showParsha }) { prefs.showParsha = !prefs.showParsha }
        }

        section(rows, "Zmanim") { card ->
            add(card, SettingRow(this, "Zmanim", SettingRow.Kind.CHOICE, { prefs.zmPlace.name }, onOk = {
                startActivity(android.content.Intent(this, ZmanimSettingsActivity::class.java))
            }))
        }

        section(rows, "Other") { card ->
            add(card, SettingRow(this, "Save events to", SettingRow.Kind.CHOICE, { events.targetLabel() }, onOk = { pickTarget() }))
            add(card, SettingRow(this, "About", SettingRow.Kind.ACTION, { "" }, onOk = { about() }))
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
                setSoftKeys("", getString(when (row.kind) {
                    SettingRow.Kind.TOGGLE -> R.string.sk_change
                    SettingRow.Kind.CHOICE -> R.string.sk_select
                    SettingRow.Kind.ACTION -> R.string.sk_open
                }), getString(R.string.sk_back))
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
            KeyDialog(this).title("Save events to").choices(
                listOf("This phone only", "Use phone calendar"),
                0,
                listOf("No permission needed", "Requires calendar access"),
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
        val names = listOf("Automatic") + calendars.map { it.name } + listOf("This phone only")
        KeyDialog(this).title("Save events to").choices(names, ids.indexOf(prefs.saveCalendarId).takeIf { it >= 0 } ?: ids.lastIndex) { i ->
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
            if (event.action == KeyEvent.ACTION_DOWN && !event.isCanceled && event.repeatCount == 0 && prefs.hebrewText != 0) {
                prefs.hebrewText = 0
                Toast.makeText(this, "Language: English · שפראך: ענגליש", Toast.LENGTH_SHORT).show()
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
        else toast(tr("No calendar permission. Events can still be saved on this phone."))
        changed()
    }

    companion object {
        private const val REQ_CAL = 12
        private const val KEY_FOCUS = "focus"
        const val LANGUAGE_LABEL = "Language · שפראך"
        val LANGUAGE_LEVELS = listOf("English · ענגליש", "English + Hebrew names · מער עברית", "Yiddish · אידיש")
        /** In the order of Prefs.THEME_*. */
        val THEMES = listOf("Follow system", "Shomer Light", "Shomer Dark")
        val HEBREW_LEVEL_NOTES = listOf("Shabbos names + date", "+ holiday names", "all text")
    }
}

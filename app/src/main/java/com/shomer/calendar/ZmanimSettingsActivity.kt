package com.shomer.calendar

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.KeyEvent
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import com.shomer.calendar.dpad.Dpad
import android.widget.TextView
import java.time.ZoneId

/**
 * Settings → Zmanim. Same rows and keys as Settings: Up/Down move, OK changes or opens a pick list.
 *  Zmanim:      Show on day screen, Place (city list / type coordinates / GPS), Elevation, Candle lighting, Havdalah
 *  Display:     Zman names, Place details, Display mode, Seconds, 24-hour clock
 *  Times shown: one ON/OFF row per zman, plus Show all / Main ones only
 * Location never needs Google: the city list is built in, coordinates are typed on the keypad, and GPS uses
 * the plain Android LocationManager (asked for only when GPS is chosen).
 */
class ZmanimSettingsActivity : BaseActivity() {
    private val rowList = mutableListOf<SettingRow>()
    private lateinit var scroll: ScrollView
    private var focusIndex = 0
    private val handler = Handler(Looper.getMainLooper())
    private var gpsListener: LocationListener? = null
    private var gpsTimeout: Runnable? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_list)
        setHeader(t(R.string.l_zmanim))
        setSoftKeys("", t(R.string.sk_select), t(R.string.sk_back))
        findViewById<TextView>(R.id.hint).visibility = View.GONE
        scroll = findViewById(R.id.scroll)
        scroll.isFocusable = false
        val rows = findViewById<LinearLayout>(R.id.rows)
        rows.setPadding(0, dp(2f), 0, dp(10f))

        section(rows, t(R.string.l_zmanim), first = true) { card ->
            toggle(card, t(R.string.l_show_on_day_screen), { prefs.zmShow }) { prefs.zmShow = !prefs.zmShow }
            add(card, SettingRow(this, t(R.string.l_place), SettingRow.Kind.CHOICE, { prefs.zmPlace.name }, onOk = { pickSource() }))
            add(card, SettingRow(this, t(R.string.l_elevation), SettingRow.Kind.CHOICE,
                { if (prefs.zmElevation > 0) "${prefs.zmElevation.toInt()} m" else t(R.string.l_none) }, onOk = { pickElevation() }))
            choice(card, t(R.string.l_candle_lighting), Zmanim.CANDLE_CHOICES.map { "$it ${t(R.string.l_min_before_sunset)}" },
                { Zmanim.CANDLE_CHOICES.indexOf(prefs.zmCandle).coerceAtLeast(0) }) { prefs.zmCandle = Zmanim.CANDLE_CHOICES[it] }
            choice(card, t(R.string.l_havdalah), Zmanim.HAVDALAH_CHOICES.map { if (it == 0) t(R.string.l_nightfall_8_5) else "$it ${t(R.string.l_min_after_sunset)}" },
                { Zmanim.HAVDALAH_CHOICES.indexOf(prefs.zmHavdalah).coerceAtLeast(0) }) { prefs.zmHavdalah = Zmanim.HAVDALAH_CHOICES[it] }
        }

        section(rows, t(R.string.l_display)) { card ->
            toggle(card, t(R.string.l_show_place_details), { prefs.zmShowPlace }) { prefs.zmShowPlace = !prefs.zmShowPlace }
            choice(card, t(R.string.l_display_mode), listOf(t(R.string.l_simple_list), t(R.string.l_by_time_of_day)), { if (prefs.zmGrouped) 1 else 0 }) { prefs.zmGrouped = it == 1 }
            toggle(card, t(R.string.l_show_seconds), { prefs.zmSeconds }) { prefs.zmSeconds = !prefs.zmSeconds }
            toggle(card, t(R.string.l_24_hour_clock), { prefs.zm24h }) { prefs.zm24h = !prefs.zm24h }
        }

        section(rows, t(R.string.l_times_shown)) { card ->
            add(card, SettingRow(this, t(R.string.l_show_all), SettingRow.Kind.ACTION, { "" }, onOk = { prefs.zmHidden = emptySet(); changed() }))
            add(card, SettingRow(this, t(R.string.l_main_ones_only), SettingRow.Kind.ACTION, { "" }, onOk = {
                prefs.zmHidden = Zmanim.ALL.filter { !it.main }.map { it.id }.toSet(); changed()
            }))
            for (d in Zmanim.ALL) {
                toggle(card, Zmanim.name(prefs, d), { d.id !in prefs.zmHidden },
                    note = if (d.group == 4) t(R.string.l_only_on_its_day) else "") {
                    val h = prefs.zmHidden
                    prefs.zmHidden = if (d.id in h) h - d.id else h + d.id
                }
            }
        }

        focusIndex = savedInstanceState?.getInt("focus", 0)?.coerceIn(0, rowList.lastIndex) ?: 0
        rowList[focusIndex].view.requestFocus()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt("focus", focusIndex)
    }

    override fun onStop() {
        stopGps()
        super.onStop()
    }

    // ---- rows (same look and keys as SettingsActivity) ----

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

    private fun choice(parent: LinearLayout, title: String, options: List<String>, current: () -> Int, set: (Int) -> Unit) =
        add(parent, SettingRow(this, title, SettingRow.Kind.CHOICE, { options[current().coerceIn(0, options.size - 1)] }, onOk = {
            KeyDialog(this).title(title).choices(options, current()) { i ->
                if (i != current()) { set(i); changed() }
            }.show()
        }))

    private fun changed() { prefs.bump(); rowList.forEach { it.refresh() } }

    // ---- place ----

    private fun pickSource() {
        KeyDialog(this).title(t(R.string.l_place))
            .choices(listOf(t(R.string.l_city_list), t(R.string.l_type_coordinates), "GPS"), prefs.zmSource) { i ->
                if (i != 2) stopGps()
                when (i) { 0 -> pickRegion(); 1 -> typeLat(); else -> useGps() }
            }.show()
    }

    private fun pickRegion() {
        val names = Zmanim.regions(prefs)
        val cur = Zmanim.CITIES.firstOrNull { it.second == prefs.zmPlace }?.first ?: 0
        KeyDialog(this).title(t(R.string.l_city_list)).choices(names, cur) { r -> pickCity(r) }.show()
    }

    private fun pickCity(region: Int) {
        val list = Zmanim.CITIES.filter { it.first == region }.map { it.second }
        val cur = list.indexOf(prefs.zmPlace).coerceAtLeast(0)
        KeyDialog(this).title(Zmanim.regions(prefs)[region])
            .choices(list.map { it.name }, cur) { i -> setPlace(list[i], 0) }.show()
    }

    private fun setPlace(p: Place, source: Int) {
        stopGps()
        prefs.zmPlace = p
        prefs.zmSource = source
        changed()
    }

    /** Typed coordinates: latitude, then longitude, then time zone. On the keypad * types the dot and # the minus. */
    private fun typeLat() {
        val cur = prefs.zmPlace
        KeyDialog(this).title(t(R.string.l_latitude)).line("* = .   # = −", "")
            .decimalInput("40.6334", if (prefs.zmSource == 1) cur.lat.toString() else "") { s ->
                coordinateValue(s, 90.0)?.let(::typeLon)
            }.validateInput { s -> if (coordinateValue(s, 90.0) == null) t(R.string.l_latitude_90_to_90) else null }.show()
    }

    private fun typeLon(lat: Double) {
        val cur = prefs.zmPlace
        KeyDialog(this).title(t(R.string.l_longitude)).line("* = .   # = −", t(R.string.l_west_is_minus))
            .decimalInput("-73.9968", if (prefs.zmSource == 1) cur.lon.toString() else "") { s ->
                coordinateValue(s, 180.0)?.let { pickZone(lat, it) }
            }.validateInput { s -> if (coordinateValue(s, 180.0) == null) t(R.string.l_longitude_180_to_180) else null }.show()
    }

    private fun coordinateValue(input: String, limit: Double): Double? =
        input.toDoubleOrNull()?.takeIf { it.isFinite() && it in -limit..limit }

    private fun pickZone(lat: Double, lon: Double) {
        val phone = ZoneId.systemDefault().id
        val zones = listOf(phone) + Zmanim.ZONES.filter { it != phone }
        val labels = listOf("${t(R.string.l_phone)}: $phone") + zones.drop(1)
        KeyDialog(this).title(t(R.string.l_time_zone)).choices(labels, 0) { i ->
            setPlace(Place("%.4f, %.4f".format(java.util.Locale.US, lat, lon), lat, lon, zones[i]), 1)
        }.show()
    }

    // ---- GPS (plain Android LocationManager; no Google services) ----

    private fun hasLocationPermission() =
        androidx.core.content.ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            androidx.core.content.ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    @SuppressLint("MissingPermission")
    private fun useGps() {
        if (!hasLocationPermission()) {
            androidx.core.app.ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION), REQ_LOC)
            return
        }
        stopGps()
        val lm = getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val providers = runCatching { lm.getProviders(true) }.getOrDefault(emptyList())
        val last = providers.mapNotNull { runCatching { lm.getLastKnownLocation(it) }.getOrNull() }.maxByOrNull { it.elapsedRealtimeNanos }
        if (last != null && isRecentLocation(last.elapsedRealtimeNanos, android.os.SystemClock.elapsedRealtimeNanos())) {
            gotFix(last)
            return
        }
        val provider = when {
            LocationManager.GPS_PROVIDER in providers -> LocationManager.GPS_PROVIDER
            LocationManager.NETWORK_PROVIDER in providers -> LocationManager.NETWORK_PROVIDER
            else -> null
        }
        if (provider == null) {
            toast(t(R.string.l_location_is_off_turn_it_on_or_choose_a_city), long = true)
            return
        }
        val l = object : LocationListener {
            override fun onLocationChanged(location: Location) {
                if (gpsListener !== this) return
                stopGps()
                gotFix(location)
            }
            @Deprecated("old API") override fun onStatusChanged(p: String?, s: Int, e: Bundle?) {}
            override fun onProviderEnabled(p: String) {}
            override fun onProviderDisabled(p: String) {}
        }
        gpsListener = l
        toast(t(R.string.l_finding_your_location_up_to_2_minutes_best_outdoors), long = true)
        @Suppress("DEPRECATION")
        runCatching { lm.requestSingleUpdate(provider, l, Looper.getMainLooper()) }
            .onFailure { stopGps(); toast(t(R.string.l_gps_did_not_work_choose_a_city_or_type_coordinates), long = true); return }
        val timeout = Runnable {
            if (gpsListener === l) {
                stopGps()
                toast(t(R.string.l_no_gps_fix_choose_a_city_or_type_coordinates), long = true)
            }
        }
        gpsTimeout = timeout
        handler.postDelayed(timeout, 120_000L)
    }

    override fun canRedraw() = gpsListener == null

    private fun stopGps() {
        gpsTimeout?.let { handler.removeCallbacks(it) }
        gpsTimeout = null
        val l = gpsListener ?: return
        gpsListener = null
        runCatching { (getSystemService(Context.LOCATION_SERVICE) as LocationManager).removeUpdates(l) }
        window?.decorView?.post { redrawIfLookChanged() }
    }

    private fun gotFix(loc: Location) {
        val lat = Math.round(loc.latitude * 10000) / 10000.0
        val lon = Math.round(loc.longitude * 10000) / 10000.0
        setPlace(Place("GPS %.4f, %.4f".format(java.util.Locale.US, lat, lon), lat, lon, ZoneId.systemDefault().id), 2)
        toast("${t(R.string.l_place)}: ${prefs.zmPlace.name}")
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQ_LOC) {
            if (grantResults.any { it == PackageManager.PERMISSION_GRANTED }) useGps()
            else toast(t(R.string.l_no_location_permission_choose_a_city_or_type_coordinates), long = true)
        }
    }

    private fun pickElevation() {
        KeyDialog(this).title(t(R.string.l_elevation)).line(t(R.string.l_meters_above_sea_level_0_none), "")
            .numberInput("0") { s ->
                val m = s.toIntOrNull()
                if (m == null || m > 9000) toast(t(R.string.l_type_meters_0_to_9000)) else { prefs.zmElevation = m.toDouble(); changed() }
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
        return super.dispatchKeyEvent(event)
    }

    companion object { private const val REQ_LOC = 31 }
}

/** A cached position must be fresh on the same monotonic boot clock. */
internal fun isRecentLocation(fixNanos: Long, nowNanos: Long): Boolean =
    fixNanos > 0 && fixNanos <= nowNanos && nowNanos - fixNanos < 30L * 60 * 1_000_000_000

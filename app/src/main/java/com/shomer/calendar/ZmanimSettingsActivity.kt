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
        setHeader(if (prefs.hebrewText >= 2) "זמנים · Zmanim" else "Zmanim")
        setSoftKeys("", getString(R.string.sk_select), getString(R.string.sk_back))
        findViewById<TextView>(R.id.hint).visibility = View.GONE
        scroll = findViewById(R.id.scroll)
        scroll.isFocusable = false
        val rows = findViewById<LinearLayout>(R.id.rows)
        rows.setPadding(0, dp(2f), 0, dp(10f))

        section(rows, "Zmanim", first = true) { card ->
            toggle(card, "Show on day screen", { prefs.zmShow }) { prefs.zmShow = !prefs.zmShow }
            add(card, SettingRow(this, "Place", SettingRow.Kind.CHOICE, { prefs.zmPlace.name }, onOk = { pickSource() }))
            add(card, SettingRow(this, "Elevation", SettingRow.Kind.CHOICE,
                { if (prefs.zmElevation > 0) "${prefs.zmElevation.toInt()} m" else tr("None") }, onOk = { pickElevation() }))
            choice(card, "Candle lighting", Zmanim.CANDLE_CHOICES.map { "$it ${tr("min before sunset")}" },
                { Zmanim.CANDLE_CHOICES.indexOf(prefs.zmCandle).coerceAtLeast(0) }) { prefs.zmCandle = Zmanim.CANDLE_CHOICES[it] }
            choice(card, "Havdalah", Zmanim.HAVDALAH_CHOICES.map { if (it == 0) tr("Nightfall 8.5°") else "$it ${tr("min after sunset")}" },
                { Zmanim.HAVDALAH_CHOICES.indexOf(prefs.zmHavdalah).coerceAtLeast(0) }) { prefs.zmHavdalah = Zmanim.HAVDALAH_CHOICES[it] }
        }

        section(rows, "Display") { card ->
            choice(card, "Zman names", listOf("Follow language", "Hebrew · עברית", "English"), { prefs.zmNames }) {
                prefs.zmNames = it; recreate()
            }
            toggle(card, "Show place details", { prefs.zmShowPlace }) { prefs.zmShowPlace = !prefs.zmShowPlace }
            choice(card, "Display mode", listOf("Simple list", "By time of day"), { if (prefs.zmGrouped) 1 else 0 }) { prefs.zmGrouped = it == 1 }
            toggle(card, "Show seconds", { prefs.zmSeconds }) { prefs.zmSeconds = !prefs.zmSeconds }
            toggle(card, "24-hour clock", { prefs.zm24h }) { prefs.zm24h = !prefs.zm24h }
        }

        section(rows, "Times shown") { card ->
            add(card, SettingRow(this, "Show all", SettingRow.Kind.ACTION, { "" }, onOk = { prefs.zmHidden = emptySet(); changed() }))
            add(card, SettingRow(this, "Main ones only", SettingRow.Kind.ACTION, { "" }, onOk = {
                prefs.zmHidden = Zmanim.ALL.filter { !it.main }.map { it.id }.toSet(); changed()
            }))
            for (d in Zmanim.ALL) {
                toggle(card, Zmanim.name(prefs, d), { d.id !in prefs.zmHidden },
                    note = if (d.group == 4) tr("Only on its day") else "") {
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

    private fun choice(parent: LinearLayout, title: String, options: List<String>, current: () -> Int, set: (Int) -> Unit) =
        add(parent, SettingRow(this, title, SettingRow.Kind.CHOICE, { options[current().coerceIn(0, options.size - 1)] }, onOk = {
            KeyDialog(this).title(title).choices(options, current()) { i ->
                if (i != current()) { set(i); changed() }
            }.show()
        }))

    private fun changed() { prefs.bump(); rowList.forEach { it.refresh() } }

    // ---- place ----

    private fun pickSource() {
        KeyDialog(this).title("Place")
            .choices(listOf("City list", "Type coordinates", "GPS"), prefs.zmSource) { i ->
                if (i != 2) stopGps()
                when (i) { 0 -> pickRegion(); 1 -> typeLat(); else -> useGps() }
            }.show()
    }

    private fun pickRegion() {
        val names = if (prefs.hebrewText >= 2) Zmanim.REGIONS_HE else Zmanim.REGIONS
        val cur = Zmanim.CITIES.firstOrNull { it.second == prefs.zmPlace }?.first ?: 0
        KeyDialog(this).title("City list").choices(names, cur) { r -> pickCity(r) }.show()
    }

    private fun pickCity(region: Int) {
        val list = Zmanim.CITIES.filter { it.first == region }.map { it.second }
        val cur = list.indexOf(prefs.zmPlace).coerceAtLeast(0)
        KeyDialog(this).title(if (prefs.hebrewText >= 2) Zmanim.REGIONS_HE[region] else Zmanim.REGIONS[region])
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
        KeyDialog(this).title("Latitude").line("* = .   # = −", "")
            .decimalInput("40.6334", if (prefs.zmSource == 1) cur.lat.toString() else "") { s ->
                coordinateValue(s, 90.0)?.let(::typeLon)
            }.validateInput { s -> if (coordinateValue(s, 90.0) == null) tr("Latitude: -90 to 90") else null }.show()
    }

    private fun typeLon(lat: Double) {
        val cur = prefs.zmPlace
        KeyDialog(this).title("Longitude").line("* = .   # = −", tr("West is minus"))
            .decimalInput("-73.9968", if (prefs.zmSource == 1) cur.lon.toString() else "") { s ->
                coordinateValue(s, 180.0)?.let { pickZone(lat, it) }
            }.validateInput { s -> if (coordinateValue(s, 180.0) == null) tr("Longitude: -180 to 180") else null }.show()
    }

    private fun coordinateValue(input: String, limit: Double): Double? =
        input.toDoubleOrNull()?.takeIf { it.isFinite() && it in -limit..limit }

    private fun pickZone(lat: Double, lon: Double) {
        val phone = ZoneId.systemDefault().id
        val zones = listOf(phone) + Zmanim.ZONES.filter { it != phone }
        val labels = listOf("${tr("Phone")}: $phone") + zones.drop(1)
        KeyDialog(this).title("Time zone").choices(labels, 0) { i ->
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
            toast(tr("Location is off. Turn it on, or choose a city."), long = true)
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
        toast(tr("Finding your location… (up to 2 minutes, best outdoors)"), long = true)
        @Suppress("DEPRECATION")
        runCatching { lm.requestSingleUpdate(provider, l, Looper.getMainLooper()) }
            .onFailure { stopGps(); toast(tr("GPS did not work. Choose a city or type coordinates."), long = true); return }
        val timeout = Runnable {
            if (gpsListener === l) {
                stopGps()
                toast(tr("No GPS fix. Choose a city or type coordinates."), long = true)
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
        toast("${tr("Place")}: ${prefs.zmPlace.name}")
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQ_LOC) {
            if (grantResults.any { it == PackageManager.PERMISSION_GRANTED }) useGps()
            else toast(tr("No location permission. Choose a city or type coordinates."), long = true)
        }
    }

    private fun pickElevation() {
        KeyDialog(this).title("Elevation").line(tr("Meters above sea level. 0 = none."), "")
            .numberInput("0") { s ->
                val m = s.toIntOrNull()
                if (m == null || m > 9000) toast(tr("Type meters, 0 to 9000")) else { prefs.zmElevation = m.toDouble(); changed() }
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

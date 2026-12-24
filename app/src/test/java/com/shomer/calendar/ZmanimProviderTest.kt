package com.shomer.calendar

import android.content.Context
import android.content.pm.PermissionInfo
import android.database.Cursor
import android.net.Uri
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.LocalDate

/** 0.1.2: the launcher's home card reads the calendar's own zmanim (enabled ones, its place and options). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30])
class ZmanimProviderTest {
    private val ctx: Context get() = ApplicationProvider.getApplicationContext()
    private lateinit var provider: ZmanimProvider
    private val friday = LocalDate.of(2026, 12, 25) // erev Shabbos: candle lighting is listed

    @Before fun setUp() {
        ctx.getSharedPreferences("yc_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        provider = Robolectric.buildContentProvider(ZmanimProvider::class.java).create(ZmanimProvider.AUTHORITY).get()
    }

    private fun idle() = shadowOf(Looper.getMainLooper()).idle()

    private fun query(path: String): Cursor =
        provider.query(Uri.parse("content://${ZmanimProvider.AUTHORITY}/$path"), null, null, null, null)!!

    private fun rows(c: Cursor): List<Map<String, String?>> {
        val out = mutableListOf<Map<String, String?>>()
        c.use {
            while (it.moveToNext()) out += it.columnNames.associateWith { name -> it.getString(it.getColumnIndexOrThrow(name)) }
        }
        return out
    }

    @Test fun rowsAreTheEnabledZmanimInTheCalendarsOrderNamesAndFormat() {
        val prefs = Prefs(ctx)
        prefs.zmPlace = Zmanim.CITIES.first { it.second.name == "Lakewood, NJ" }.second
        prefs.zmHidden = setOf("alos198", "sunrise", "chatzosLayla")
        val expected = Zmanim.forDay(prefs, friday)
        val got = rows(query("date/$friday"))

        assertEquals(expected.map { it.def.id }, got.map { it["key"] })
        assertEquals(expected.map { it.label }, got.map { it["label"] })
        assertEquals(expected.map { Zmanim.format(prefs, it.time, it.def.late) }, got.map { it["time_text"] })
        assertEquals(expected.map { it.time.toEpochMilli().toString() }, got.map { it["time_millis"] })
        val keys = got.map { it["key"] }
        assertFalse("hidden zman returned", "sunrise" in keys || "alos198" in keys || "chatzosLayla" in keys)
        assertTrue("candle lighting on Friday", "candles" in keys)
        assertTrue(got.all { it["place_name"] == "Lakewood, NJ" && it["date"] == friday.toString() })
        // Times in order, as the zmanim screen's simple list.
        val millis = got.map { it["time_millis"]!!.toLong() }
        assertEquals(millis.sorted(), millis)
    }

    @Test fun candleLightingMinutesHebrewNamesAndClockFollowTheCalendarSettings() {
        val prefs = Prefs(ctx)
        prefs.zmPlace = Zmanim.CITIES.first { it.second.name == "Monsey, NY" }.second
        prefs.zmCandle = 40
        prefs.zmNames = 1
        prefs.zm24h = true
        val got = rows(query("date/$friday")).associateBy { it["key"] }
        val sunset = Zmanim.calendar(prefs, friday).seaLevelSunset!!
        val candles = got.getValue("candles")["time_millis"]!!.toLong()
        assertTrue(kotlin.math.abs(sunset.minusSeconds(40 * 60).toEpochMilli() - candles) < 1000)
        assertEquals(Zmanim.ALL.first { it.id == "sunset" }.he, got.getValue("sunset")["label"])
        assertTrue(got.getValue("sunset")["time_text"]!!.matches(Regex("1\\d:\\d\\d")))
    }

    @Test fun placeRowTellsWhetherAPlaceWasChosen_coordinatesAndGpsCount() {
        var place = rows(query("place")).single()
        assertEquals("0", place["place_set"])
        assertEquals(Zmanim.DEFAULT_US.name, place["place_name"])

        val prefs = Prefs(ctx)
        prefs.zmPlace = Place("GPS 31.7683, 35.2137", 31.7683, 35.2137, "Asia/Jerusalem")
        prefs.zmSource = 2
        place = rows(query("place")).single()
        assertEquals("1", place["place_set"])
        assertEquals("2", place["source"])
        assertEquals("GPS 31.7683, 35.2137", place["place_name"])
        assertEquals("Asia/Jerusalem", place["tz"])
        assertTrue(rows(query("date/$friday")).all { it["place_name"] == "GPS 31.7683, 35.2137" })
    }

    @Test fun placeRowTellsWhichLanguageTheZmanNamesAreIn() {
        val prefs = Prefs(ctx)
        fun he() = rows(query("place")).single()["names_he"]
        prefs.zmNames = 2; prefs.hebrewText = 2
        assertEquals("English chosen for zmanim wins over a Hebrew calendar", "0", he())
        prefs.zmNames = 1; prefs.hebrewText = 0
        assertEquals("1", he())
        prefs.zmNames = 0
        assertEquals("follows the language", "0", he())
        prefs.hebrewText = 1
        assertEquals("1", he())
    }

    @Test fun todayIsThePhonesDateAndNothingEnabledGivesNoRows() {
        val today = rows(query("today"))
        assertTrue(today.isNotEmpty())
        assertTrue(today.all { it["date"] == LocalDate.now().toString() })
        Prefs(ctx).zmHidden = Zmanim.ALL.map { it.id }.toSet()
        assertEquals(0, query("today").use { it.count })
    }

    @Test fun badUrisAndWritesAreRefused() {
        for (path in listOf("date/tomorrow", "nothing")) {
            val r = runCatching { query(path) }
            assertTrue(path, r.exceptionOrNull() is IllegalArgumentException)
        }
        assertTrue(runCatching { provider.delete(ZmanimProvider.CONTENT_URI, null, null) }.exceptionOrNull() is UnsupportedOperationException)
    }

    @Test fun changingAZmanimSettingNotifiesTheLauncher_otherSettingsDoNot() {
        val resolver = shadowOf(ctx.contentResolver)
        idle()
        var mark = resolver.notifiedUris.size
        fun notifiedSinceMark() = resolver.notifiedUris.drop(mark).any { it.uri == ZmanimProvider.CONTENT_URI }
        Prefs(ctx).theme = 1
        idle()
        assertFalse(notifiedSinceMark())

        Prefs(ctx).zmHidden = setOf("sunrise")
        idle()
        assertTrue(notifiedSinceMark())
        mark = resolver.notifiedUris.size
        Prefs(ctx).zmPlace = Zmanim.DEFAULT_IL
        idle()
        assertTrue(notifiedSinceMark())
    }

    @Test fun manifestGuardsTheProviderWithASignaturePermission() {
        val pm = ctx.packageManager
        val perm = pm.getPermissionInfo(ZmanimProvider.PERMISSION, 0)
        assertEquals(PermissionInfo.PROTECTION_SIGNATURE, perm.protectionLevel and PermissionInfo.PROTECTION_MASK_BASE)
        val info = pm.resolveContentProvider(ZmanimProvider.AUTHORITY, 0)
        assertNotNull(info)
        assertTrue(info!!.exported)
        assertEquals(ZmanimProvider.PERMISSION, info.readPermission)
        assertEquals(ZmanimProvider::class.java.name, info.name)
    }

    @Test fun launcherCanOpenTheZmanimScreenAndAnOddDateFallsBackToToday() {
        val intent = android.content.Intent("com.shomer.calendar.action.ZMANIM").setPackage(ctx.packageName)
            .putExtra(ZmanimActivity.EXTRA_DATE, Long.MAX_VALUE)
        val a = Robolectric.buildActivity(ZmanimCardActivity::class.java, intent).setup().get()
        idle()
        assertFalse(a.isFinishing)
    }

    @Test fun theCardPressedAgainShowsItsOwnDayInTheScreenAlreadyOpen() {
        fun card(day: String) = android.content.Intent("com.shomer.calendar.action.ZMANIM").setPackage(ctx.packageName)
            .putExtra(ZmanimActivity.EXTRA_DATE, java.time.LocalDate.parse(day).toEpochDay())
        val found = ctx.packageManager.resolveActivity(card("2026-12-24"), 0)!!.activityInfo
        assertEquals(ZmanimCardActivity::class.java.name, found.name)
        assertEquals(android.content.pm.ActivityInfo.LAUNCH_SINGLE_TASK, found.launchMode)

        fun words(v: android.view.View): String = when (v) {
            is android.widget.TextView -> v.text.toString() + "\n"
            is android.view.ViewGroup -> (0 until v.childCount).joinToString("") { words(v.getChildAt(it)) }
            else -> ""
        }
        val screen = Robolectric.buildActivity(ZmanimCardActivity::class.java, card("2026-12-24")).setup()
        idle()
        val shown = { words(screen.get().window.decorView) }
        assertTrue(shown(), "24" in shown() && "25" !in shown().lines().first { "2026" in it })
        screen.pause().newIntent(card("2026-12-25")).resume()
        idle()
        assertTrue(shown(), "25" in shown().lines().first { "2026" in it })
    }
}

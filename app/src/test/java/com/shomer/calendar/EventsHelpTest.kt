package com.shomer.calendar

import android.content.Context
import android.content.Intent
import android.os.Looper
import android.os.SystemClock
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDialog
import org.robolectric.shadows.ShadowSystemClock
import java.time.Duration
import java.time.LocalDate
import java.time.ZoneOffset

/** 0.2.4 second round: multi-day events, New event without arrows (pop-ups), Help, month slide. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30], qualifiers = "w240dp-h296dp-port-xhdpi")
class EventsHelpTest {
    private val ctx: Context get() = ApplicationProvider.getApplicationContext()
    private val jan21 = LocalDate.of(2027, 1, 21)

    @Before fun prefs() {
        ctx.getSharedPreferences("yc_prefs", Context.MODE_PRIVATE).edit().clear()
            .putBoolean("asked_perms", true).putBoolean("nightfall", false).commit()
        ctx.deleteDatabase("local_events.db")
    }

    private fun idle() = shadowOf(Looper.getMainLooper()).idle()
    private fun repo() = EventRepository(ctx, Prefs(ctx))
    private fun views(v: View): List<View> = if (v is ViewGroup) listOf(v) + (0 until v.childCount).flatMap { views(v.getChildAt(it)) } else listOf(v)
    private fun texts(v: View) = views(v).filterIsInstance<TextView>().map { it.text.toString() }
    private fun press(dispatch: (KeyEvent) -> Boolean, code: Int) {
        ShadowSystemClock.advanceBy(Duration.ofMillis(40))
        val t = SystemClock.uptimeMillis()
        dispatch(KeyEvent(t, t, KeyEvent.ACTION_DOWN, code, 0)); dispatch(KeyEvent(t, t, KeyEvent.ACTION_UP, code, 0)); idle()
    }
    private fun dialog() = ShadowDialog.getLatestDialog() as KeyDialog
    private fun main(date: LocalDate = jan21): MainActivity = Robolectric.buildActivity(MainActivity::class.java,
        Intent(ctx, MainActivity::class.java).putExtra(MainActivity.EXTRA_TEST_DATE, date.toEpochDay())).setup().get()

    // ---- multi-day events ----
    @Test fun multiDayAllDayAndTimedEventsCoverEveryDay() {
        val r = repo()
        assertEquals(SaveResult.LOCAL, r.add("Trip", jan21, null, Repeat.NEVER, null, days = 3))
        assertEquals(SaveResult.LOCAL, r.add("Seminar", LocalDate.of(2027, 1, 30), 10 * 60, Repeat.NEVER, null, days = 4))
        val map = r.eventsBetween(LocalDate.of(2027, 1, 1), LocalDate.of(2027, 2, 28))
        fun daysOf(t: String) = map.filterValues { l -> l.any { it.title == t } }.keys.sorted()
        assertEquals((0L..2).map { jan21.plusDays(it) }, daysOf("Trip"))
        assertEquals((0L..3).map { LocalDate.of(2027, 1, 30).plusDays(it) }, daysOf("Seminar"))  // crosses into February
    }

    @Test fun deletingLocalEventReportsOnlyAnActualRemoval() {
        val r = repo()
        assertEquals(SaveResult.LOCAL, r.add("Trip", jan21, null, Repeat.NEVER, null))
        val entry = r.eventsOn(jan21).single()
        assertFalse(r.delete(entry.copy(deletable = false)))
        assertEquals(entry, r.eventsOn(jan21).single())
        assertTrue(r.delete(entry))
        assertTrue(r.eventsOn(jan21).isEmpty())
        assertFalse(r.delete(entry))
    }

    @Test fun queuedGpsCallbackCannotReplaceManuallySelectedPlace() {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        shadowOf(app).grantPermissions(android.Manifest.permission.ACCESS_FINE_LOCATION)
        val activity = Robolectric.buildActivity(ZmanimSettingsActivity::class.java).setup().get()
        val locationManager = activity.getSystemService(Context.LOCATION_SERVICE) as android.location.LocationManager
        shadowOf(locationManager).setProviderEnabled(android.location.LocationManager.GPS_PROVIDER, true)
        val type = ZmanimSettingsActivity::class.java
        type.getDeclaredMethod("useGps").apply { isAccessible = true }.invoke(activity)
        val field = type.getDeclaredField("gpsListener").apply { isAccessible = true }
        val queued = field.get(activity) as android.location.LocationListener
        type.getDeclaredMethod("setPlace", Place::class.java, Integer.TYPE).apply { isAccessible = true }
            .invoke(activity, Zmanim.DEFAULT_IL, 0)
        assertNull(field.get(activity))
        queued.onLocationChanged(android.location.Location(android.location.LocationManager.GPS_PROVIDER).apply {
            latitude = 42.0
            longitude = -73.0
        })
        assertEquals(Zmanim.DEFAULT_IL, Prefs(ctx).zmPlace)
        assertEquals(0, Prefs(ctx).zmSource)
    }

    @Test fun unsupportedRestoredAndDebugLaunchDatesFallBackToToday() {
        val intent = Intent(ctx, MainActivity::class.java).putExtra(MainActivity.EXTRA_TEST_DATE, Long.MAX_VALUE)
        val state = android.os.Bundle().apply { putLong("sel", Long.MIN_VALUE) }
        val a = Robolectric.buildActivity(MainActivity::class.java, intent).create(state).start().resume().visible().get()
        assertEquals(a.luach.today(), a.selectedDate)
    }

    @Test fun denyingCalendarPermissionExplainsLocalEventsStillWork() {
        val a = Robolectric.buildActivity(SettingsActivity::class.java).setup().get()
        a.onRequestPermissionsResult(12, arrayOf(android.Manifest.permission.READ_CALENDAR),
            intArrayOf(android.content.pm.PackageManager.PERMISSION_DENIED))
        assertTrue(org.robolectric.shadows.ShadowToast.getTextOfLatestToast().contains(
            "No calendar permission. Events can still be saved on this phone."))
        assertEquals(SaveResult.LOCAL, repo().add("Trip", jan21, null, Repeat.NEVER, null))
    }

    @Test fun coordinateCorrectionKeepsLongitudeDialogAndAcceptedLatitude() {
        val a = Robolectric.buildActivity(ZmanimSettingsActivity::class.java).setup().get()
        ZmanimSettingsActivity::class.java.getDeclaredMethod("typeLat").apply { isAccessible = true }.invoke(a)
        val latitude = dialog()
        views(latitude.window!!.decorView).filterIsInstance<android.widget.EditText>().single().setText("40.5")
        press(latitude::dispatchKeyEvent, KeyEvent.KEYCODE_DPAD_CENTER)
        val longitude = dialog()
        assertNotSame(latitude, longitude)
        val input = views(longitude.window!!.decorView).filterIsInstance<android.widget.EditText>().single()
        input.setText("-181")
        press(longitude::dispatchKeyEvent, KeyEvent.KEYCODE_DPAD_CENTER)
        assertTrue(longitude.isShowing)
        assertEquals("-181", input.text.toString())
        input.setText("-73.5")
        press(longitude::dispatchKeyEvent, KeyEvent.KEYCODE_DPAD_CENTER)
        assertFalse(longitude.isShowing)
        press(dialog()::dispatchKeyEvent, KeyEvent.KEYCODE_1)
        val prefs = Prefs(ctx)
        assertEquals(1, prefs.zmSource)
        assertEquals(40.5, prefs.zmPlace.lat, 0.0)
        assertEquals(-73.5, prefs.zmPlace.lon, 0.0)
    }

    @Test fun eventDateCorrectionKeepsInvalidDraftOpen() {
        val a = Robolectric.buildActivity(EditEventActivity::class.java,
            Intent(ctx, EditEventActivity::class.java).putExtra(EditEventActivity.EXTRA_DATE, jan21.toEpochDay())).setup().get()
        EditEventActivity::class.java.getDeclaredMethod("typeDate").apply { isAccessible = true }.invoke(a)
        val d = dialog()
        val input = views(d.window!!.decorView).filterIsInstance<android.widget.EditText>().single()
        input.setText("02302027")
        press(d::dispatchKeyEvent, KeyEvent.KEYCODE_DPAD_CENTER)
        assertTrue(d.isShowing)
        assertEquals("02302027", input.text.toString())
        input.setText("02282027")
        press(d::dispatchKeyEvent, KeyEvent.KEYCODE_DPAD_CENTER)
        assertFalse(d.isShowing)
    }

    @Test fun activityConsumedDirectionInterruptsPendingSettingsOkAtTop() {
        androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().setInTouchMode(false)
        val a = Robolectric.buildActivity(SettingsActivity::class.java).setup().get()
        idle()
        val row = views(a.findViewById<View>(R.id.rows)).first {
            it.isFocusable && it.isClickable && Prefs(ctx).text(R.string.l_language) in texts(it)
        }
        assertTrue(row.requestFocus())
        assertTrue(row.isFocused)
        assertSame(row, a.window.decorView.findFocus())
        // Robolectric's Activity shadow tracks currentFocus separately from the real view tree.
        shadowOf(a).setCurrentFocus(row)
        assertSame(row, a.currentFocus)
        val before = ShadowDialog.getLatestDialog()
        val t = SystemClock.uptimeMillis()
        val ok = KeyEvent.KEYCODE_DPAD_CENTER
        a.dispatchKeyEvent(KeyEvent(t, t, KeyEvent.ACTION_DOWN, ok, 0))
        val up = KeyEvent.KEYCODE_DPAD_UP
        val directionTime = SystemClock.uptimeMillis()
        assertTrue(a.dispatchKeyEvent(KeyEvent(directionTime, directionTime, KeyEvent.ACTION_DOWN, up, 0)))
        assertTrue(a.dispatchKeyEvent(KeyEvent(directionTime, directionTime, KeyEvent.ACTION_UP, up, 0)))
        idle()
        assertTrue(row.isFocused)
        assertSame(row, a.window.decorView.findFocus())
        a.dispatchKeyEvent(KeyEvent(t, SystemClock.uptimeMillis(), KeyEvent.ACTION_UP, ok, 0))
        idle()
        assertSame(before, ShadowDialog.getLatestDialog())
        press(a::dispatchKeyEvent, ok)
        assertNotSame(before, ShadowDialog.getLatestDialog())
        assertTrue(dialog().isShowing)
    }

    @Test fun settingToggleExposesCheckedStateOnTheActionableRow() {
        val a = Robolectric.buildActivity(SettingsActivity::class.java).setup().get()
        var enabled = false
        val row = SettingRow(a, "Option", SettingRow.Kind.TOGGLE, { "" }, { enabled }, onOk = { enabled = !enabled })
        assertTrue(row.view.createAccessibilityNodeInfo().isCheckable)
        assertFalse(row.view.createAccessibilityNodeInfo().isChecked)
        assertTrue(row.view.performClick())
        assertTrue(row.view.createAccessibilityNodeInfo().isChecked)
    }

    @Test fun calendarPermissionAloneDoesNotOptIntoWritingAndOddInsertIdDoesNotDuplicate() {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        shadowOf(app).grantPermissions(android.Manifest.permission.READ_CALENDAR, android.Manifest.permission.WRITE_CALENDAR)
        var inserts = 0
        var throwOnInstances = false
        var throwOnSave = false
        var returnProviderEvent = false
        val provider = object : android.content.ContentProvider() {
            override fun onCreate() = true
            override fun getType(uri: android.net.Uri): String? = null
            override fun query(uri: android.net.Uri, projection: Array<out String>?, selection: String?,
                selectionArgs: Array<out String>?, sortOrder: String?): android.database.Cursor? {
                if (returnProviderEvent && uri.path.orEmpty().startsWith("/instances")) {
                    val begin = jan21.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
                    return android.database.MatrixCursor(requireNotNull(projection).toList().toTypedArray()).apply {
                        addRow(arrayOf<Any?>(41L, "Readable provider event", begin, begin + 86_400_000L, 1, null, null))
                    }
                }
                if (uri != android.provider.CalendarContract.Calendars.CONTENT_URI) {
                    if (throwOnInstances) throw IllegalStateException("Synthetic provider unavailable")
                    return null
                }
                return android.database.MatrixCursor(requireNotNull(projection).toList().toTypedArray()).apply {
                    addRow(arrayOf<Any>(12L, "Synthetic", "synthetic", "LOCAL"))
                }
            }
            override fun insert(uri: android.net.Uri, values: android.content.ContentValues?): android.net.Uri {
                assertEquals(android.provider.CalendarContract.Events.CONTENT_URI, uri)
                inserts++
                if (throwOnSave) throw IllegalStateException("synthetic lost reply")
                return uri.buildUpon().appendPath("unavailable").build()
            }
            override fun delete(uri: android.net.Uri, selection: String?, selectionArgs: Array<out String>?) = 0
            override fun update(uri: android.net.Uri, values: android.content.ContentValues?, selection: String?,
                selectionArgs: Array<out String>?) = 0
        }
        org.robolectric.shadows.ShadowContentResolver.registerProviderInternal(android.provider.CalendarContract.AUTHORITY, provider)
        val r = repo()
        assertTrue(r.hasCalendarPermission())
        assertEquals(SaveResult.LOCAL, r.add("Local entry", jan21, null, Repeat.NEVER, null))
        assertEquals(0, inserts)
        val prefs = Prefs(ctx)
        prefs.saveCalendarId = -1L
        assertEquals(SaveResult.PHONE_WITHOUT_REMINDER, r.add("Provider entry", jan21, null, Repeat.NEVER, 5))
        assertEquals(1, inserts)
        assertEquals("Local entry", r.eventsOn(jan21).single().title)
        assertTrue(prefs.ownEventIds.isEmpty())
        // The synthetic provider answers Calendars but returns no cursor for Instances.
        // Keep the local data rather than replacing it with either an empty list or a failure.
        val read = r.readDay(jan21)
        assertTrue(read.sourceUnavailable)
        assertEquals("Local entry", read.events.single().title)
        val day = Robolectric.buildActivity(DayActivity::class.java,
            Intent(ctx, DayActivity::class.java).putExtra(DayActivity.EXTRA_DATE, jan21.toEpochDay())).setup().get()
        assertTrue(texts(day.window.decorView).contains("Some events could not be loaded."))
        assertTrue(texts(day.window.decorView).contains("Local entry"))
        throwOnInstances = true
        assertTrue(r.readDay(jan21).sourceUnavailable)
        assertEquals("Local entry", r.readDay(jan21).events.single().title)

        throwOnSave = true
        val failure = runCatching { r.add("Unconfirmed save", jan21, null, Repeat.NEVER, null) }
        assertTrue(failure.exceptionOrNull()?.message.orEmpty().contains("Check the day"))
        assertEquals(2, inserts)
        assertEquals("Local entry", r.readDay(jan21).events.single().title)

        returnProviderEvent = true
        shadowOf(app).denyPermissions(android.Manifest.permission.WRITE_CALENDAR)
        assertFalse(r.hasCalendarPermission())
        val readOnly = r.readDay(jan21)
        assertFalse(readOnly.sourceUnavailable)
        assertEquals(setOf("Local entry", "Readable provider event"), readOnly.events.map { it.title }.toSet())
        shadowOf(app).denyPermissions(android.Manifest.permission.READ_CALENDAR, android.Manifest.permission.WRITE_CALENDAR)
        assertFalse(r.readDay(jan21).sourceUnavailable)
        assertEquals("Local entry", r.readDay(jan21).events.single().title)
    }

    @Test fun deleteConfirmationShowsTheSingleDayEvenForAllDayEvents() {
        val r = repo()
        r.add("Exact date", jan21, null, Repeat.NEVER, null)
        val a = Robolectric.buildActivity(DayActivity::class.java,
            Intent(ctx, DayActivity::class.java).putExtra(DayActivity.EXTRA_DATE, jan21.toEpochDay())).setup().get()
        DayActivity::class.java.getDeclaredMethod("confirmDelete", Ev::class.java)
            .apply { isAccessible = true }.invoke(a, r.eventsOn(jan21).single())
        val lines = texts(dialog().window!!.decorView)
        assertTrue(lines.contains("Exact date"))
        assertTrue(lines.contains("Thu Jan 21"))
    }

    @Test fun liveEditableProviderEventDeleteIsScopedAndNeverRetried() {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        val read = android.Manifest.permission.READ_CALENDAR
        val write = android.Manifest.permission.WRITE_CALENDAR
        shadowOf(app).grantPermissions(read, write)
        val eventsUri = android.provider.CalendarContract.Events.CONTENT_URI
        val calsUri = android.provider.CalendarContract.Calendars.CONTENT_URI
        val start = jan21.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        var title = "Existing event"
        var access = 600
        var zeroRows = false
        var deletes = 0
        val provider = object : android.content.ContentProvider() {
            override fun onCreate() = true
            override fun getType(uri: android.net.Uri): String? = null
            override fun query(uri: android.net.Uri, projection: Array<out String>?, selection: String?,
                selectionArgs: Array<out String>?, sortOrder: String?): android.database.Cursor {
                if (uri == calsUri && projection == null) {
                    assertTrue(requireNotNull(selection).contains("calendar_access_level = ?"))
                    assertTrue(requireNotNull(selectionArgs).contains("600"))
                    return android.database.MatrixCursor(arrayOf("_id")).apply { addRow(arrayOf(12)) }
                }
                val cols = requireNotNull(projection).toList()
                val fields: Map<String, Any> = if (uri == calsUri || uri.toString().startsWith("$calsUri/")) {
                    mapOf("_id" to 12, "calendar_access_level" to access, "account_name" to "synthetic",
                        "account_type" to "LOCAL", "calendar_displayName" to "Synthetic calendar")
                } else {
                    mapOf("_id" to 31, "event_id" to 31, "calendar_id" to 12, "title" to title,
                        "begin" to start, "end" to start + 86_400_000L, "dtstart" to start,
                        "dtend" to start + 86_400_000L, "allDay" to 1, "deleted" to 0, "isOrganizer" to 0)
                }
                return android.database.MatrixCursor(cols.toTypedArray()).apply {
                    addRow(cols.map { fields[it] }.toTypedArray())
                }
            }
            override fun insert(uri: android.net.Uri, values: android.content.ContentValues?): android.net.Uri? = null
            override fun update(uri: android.net.Uri, values: android.content.ContentValues?, selection: String?,
                selectionArgs: Array<out String>?) = 0
            override fun delete(uri: android.net.Uri, selection: String?, selectionArgs: Array<out String>?): Int {
                assertEquals(eventsUri, uri)
                assertTrue(requireNotNull(selection).contains("_id = ?"))
                assertTrue(selection.contains("calendar_id = ?"))
                assertTrue(selection.contains("title = ?"))
                assertTrue(requireNotNull(selectionArgs).contains("Existing event"))
                deletes++
                return if (zeroRows) 0 else 1
            }
        }
        org.robolectric.shadows.ShadowContentResolver.registerProviderInternal(android.provider.CalendarContract.AUTHORITY, provider)
        val r = repo()
        val entry = r.eventsOn(jan21).single()
        assertTrue(Prefs(ctx).ownEventIds.isEmpty())
        val (status, ticket) = r.prepareDelete(entry)
        assertEquals(EventRepository.DeleteResult.READY, status)
        val accepted = requireNotNull(ticket)

        title = "Rebuilt event"
        assertEquals(EventRepository.DeleteResult.CHANGED, r.commitDelete(accepted))
        title = "Existing event"
        access = 200
        assertEquals(EventRepository.DeleteResult.READ_ONLY, r.commitDelete(accepted))
        access = 600
        shadowOf(app).denyPermissions(write)
        assertEquals(EventRepository.DeleteResult.NO_PERMISSION, r.commitDelete(accepted))
        shadowOf(app).grantPermissions(write)
        assertEquals(0, deletes)

        zeroRows = true
        assertEquals(EventRepository.DeleteResult.FAILED, r.commitDelete(accepted))
        assertEquals(1, deletes)
        zeroRows = false
        assertEquals(EventRepository.DeleteResult.DELETED, r.commitDelete(accepted))
        assertEquals(2, deletes)
    }

    @Test fun localTimedRepeatsKeepTheirOriginalZoneAcrossTravelAndDst() {
        val saved = java.util.TimeZone.getDefault()
        val origin = java.time.ZoneId.of("America/New_York")
        val day = LocalDate.of(2027, 3, 21)
        try {
            java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone(origin.id))
            repo().add("Original-zone repeat", LocalDate.of(2027, 3, 7), 9 * 60, Repeat.WEEKLY, null)
            java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone("UTC"))
            val event = repo().eventsOn(day).single()
            assertEquals(EventDates.timedStart(day, 9 * 60, origin), event.startMillis)
        } finally {
            java.util.TimeZone.setDefault(saved)
        }
    }

    @Test fun legacyLocalDatabaseUpgradePreservesExistingRows() {
        val start = jan21.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        ctx.openOrCreateDatabase("local_events.db", Context.MODE_PRIVATE, null).use { db ->
            db.execSQL("CREATE TABLE events (_id INTEGER PRIMARY KEY AUTOINCREMENT, title TEXT NOT NULL, " +
                "start INTEGER NOT NULL, end_ INTEGER NOT NULL, all_day INTEGER NOT NULL, rrule TEXT)")
            db.execSQL("INSERT INTO events(title,start,end_,all_day) VALUES('Legacy',?, ?,1)",
                arrayOf<Any>(start, start + 86_400_000L))
            db.version = 1
        }
        assertEquals("Legacy", repo().eventsOn(jan21).single().title)
    }

    @Test fun gpsCacheUsesOnlyRecentSameBootFixes() {
        val minute = 60_000_000_000L
        val now = 80 * minute
        assertTrue(isRecentLocation(now - 29 * minute, now))
        assertFalse(isRecentLocation(now - 30 * minute, now))
        assertFalse(isRecentLocation(now + minute, now))
        assertFalse(isRecentLocation(0, now))
    }

    @Test fun oldOneDayEventsStillWork() {
        val r = repo()
        r.add("Old style", jan21, null, Repeat.NEVER, null)            // default days = 1 (old call)
        r.add("Old timed", jan21, 9 * 60, Repeat.NEVER, null)
        val map = r.eventsBetween(jan21.minusDays(3), jan21.plusDays(3))
        assertEquals(setOf(jan21), map.filterValues { l -> l.any { it.title == "Old style" } }.keys)
        assertEquals(setOf(jan21), map.filterValues { l -> l.any { it.title == "Old timed" } }.keys)
    }

    @Test fun repeatingMultiDayEventRepeatsWholeSpan() {
        repo().add("Week trip", jan21, null, Repeat.WEEKLY, null, days = 2)
        val days = repo().eventsBetween(jan21, jan21.plusDays(14)).filterValues { l -> l.any { it.title == "Week trip" } }.keys.sorted()
        assertEquals(listOf(0L, 1, 7, 8, 14).map { jan21.plusDays(it) }, days)
    }

    @Test fun newEventScreenSavesAMultiDayEventShownInGridAndDay() {
        val ctl = Robolectric.buildActivity(EditEventActivity::class.java,
            Intent(ctx, EditEventActivity::class.java).putExtra(EditEventActivity.EXTRA_DATE, jan21.toEpochDay())).setup()
        val a = ctl.get(); val root = a.window.decorView
        views(root).filterIsInstance<android.widget.EditText>().first().setText("Trip")
        // D-pad: OK on the Days row opens a pop-up; key 3 picks "3 days".
        val daysRow = views(root).first { v -> v.isFocusable && v is ViewGroup && texts(v).any { it == "Days" || it == "DAYS" } }
        daysRow.requestFocus()
        press(a::dispatchKeyEvent, KeyEvent.KEYCODE_DPAD_CENTER)
        val d = dialog(); assertTrue(d.isShowing)
        press(d::dispatchKeyEvent, KeyEvent.KEYCODE_3)
        assertFalse(d.isShowing)
        assertTrue(texts(root).toString(), texts(root).any { it == "3 days · to Sat Jan 23" })
        press(a::dispatchKeyEvent, KeyEvent.KEYCODE_SOFT_LEFT)            // Save
        assertTrue(a.isFinishing)
        // grid: dot on all three days
        val m = main()
        val dots = views(m.window.decorView).filterIsInstance<DayCellView>().filter { it.eventDot && it.mainColor == m.palette.text }
        assertEquals(3, dots.size)
        // day screen: "Day 2 of 3"
        val day = Robolectric.buildActivity(DayActivity::class.java,
            Intent(ctx, DayActivity::class.java).putExtra(DayActivity.EXTRA_DATE, jan21.plusDays(1).toEpochDay())).setup().get()
        assertTrue(texts(day.window.decorView).toString(), texts(day.window.decorView).contains("Day 2 of 3"))
    }

    @Test fun newEventScreenHasNoArrowsAndEveryRowOpensAPopUp() {
        val a = Robolectric.buildActivity(EditEventActivity::class.java).setup().get(); val root = a.window.decorView
        val all = texts(root)
        assertTrue(all.none { it.contains('‹') || it.contains('›') || it.contains('◀') || it.contains('▶') || it.contains('>') })
        assertTrue("no chevron images", views(root).filterIsInstance<ImageView>().none { it.isShown })
        val rows = views(root).filter { it.isFocusable && it is ViewGroup && it.isShown }
        assertEquals("Date, Days, Time, Repeat, Reminder", 5, rows.size)
        for (r in rows) {
            r.requestFocus()
            press(a::dispatchKeyEvent, KeyEvent.KEYCODE_DPAD_CENTER)
            val d = dialog(); assertTrue(d.isShowing)
            // pop-up wraps its contents: not taller than the screen, and Back closes it
            press(d::dispatchKeyEvent, KeyEvent.KEYCODE_SOFT_RIGHT); assertFalse(d.isShowing)
        }
        // no "OK to choose" (or any other key hint) under the form
        val hint = a.findViewById<TextView>(R.id.hint)
        assertEquals(android.view.View.GONE, hint.visibility)
        assertFalse(all.any { it.contains("OK to choose") || it.contains("Type with the keypad") })
    }

    @Test fun recreatedEventEditorRestoresPickerFocusWithoutSaving() {
        androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().setInTouchMode(false)
        val before = Robolectric.buildActivity(EditEventActivity::class.java).setup()
        idle()
        val activity = before.get()
        val root = activity.window.decorView
        val reminder = views(root).filterIsInstance<ViewGroup>()
            .filter { it.isFocusable && it.isShown }.last()
        assertTrue(texts(reminder).contains("Reminder"))
        assertTrue(reminder.requestFocus())
        assertSame(reminder, root.findFocus())

        val state = android.os.Bundle()
        before.pause().saveInstanceState(state).stop().destroy()
        val restored = Robolectric.buildActivity(EditEventActivity::class.java).setup(state).get()
        idle()
        val focused = checkNotNull(restored.window.decorView.findFocus())
        assertTrue(texts(focused).contains("Reminder"))
        assertEquals(restored.getString(R.string.sk_change),
            restored.findViewById<TextView>(R.id.skCenter).text.toString())
    }

    @Test fun dayResumeKeepsTheSameEventRowFocused() {
        androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().setInTouchMode(false)
        Prefs(ctx).saveCalendarId = -2L
        val repository = repo()
        assertEquals(SaveResult.LOCAL, repository.add("First synthetic row", jan21, 8 * 60, Repeat.NEVER, null))
        assertEquals(SaveResult.LOCAL, repository.add("Second synthetic row", jan21, 9 * 60, Repeat.NEVER, null))
        val controller = Robolectric.buildActivity(DayActivity::class.java,
            Intent(ctx, DayActivity::class.java).putExtra(DayActivity.EXTRA_DATE, jan21.toEpochDay())).setup()
        val root = controller.get().window.decorView
        idle()
        val row = views(root).filterIsInstance<ViewGroup>()
            .first { it.isFocusable && it.isClickable && texts(it).contains("Second synthetic row") }
        assertTrue(row.requestFocus())
        assertSame(row, root.findFocus())

        controller.pause().resume()
        idle()
        val focused = checkNotNull(root.findFocus())
        assertNotSame("the day rebuilt its rows", row, focused)
        assertTrue(texts(focused).contains("Second synthetic row"))
    }

    // ---- Help ----
    @Test fun menuItemFiveIsHelpAndOpensHelpScreen() {
        val m = main()
        press(m::dispatchKeyEvent, KeyEvent.KEYCODE_SOFT_LEFT)
        val d = dialog()
        val items = texts(d.window!!.decorView)
        assertTrue(items.toString(), items.contains("Help")); assertFalse(items.contains("About"))
        press(d::dispatchKeyEvent, KeyEvent.KEYCODE_5)
        assertEquals(HelpActivity::class.java.name, shadowOf(m).nextStartedActivity.component!!.className)
        val h = Robolectric.buildActivity(HelpActivity::class.java).setup().get()
        val t = texts(h.window.decorView)
        assertTrue(t.contains("Help")); assertTrue(t.contains("Change month")); assertTrue(t.contains("Open the selected day"))
        assertFalse("English only in English mode", t.any { it == "טוישן חודש" })
    }

    @Test fun helpInYiddishModeHasOnlyYiddish() {
        Prefs(ctx).language = AppLanguage.YIDDISH
        val t = texts(Robolectric.buildActivity(HelpActivity::class.java).setup().get().window.decorView)
        assertTrue(t.contains("טויש חודש")); assertFalse(t.contains("Change month")); assertTrue(t.contains("הילף"))
        val m = main(); press(m::dispatchKeyEvent, KeyEvent.KEYCODE_SOFT_LEFT)
        assertTrue(texts(dialog().window!!.decorView).contains("הילף"))
    }

    @Test fun aboutStaysInSettings() {
        val s = Robolectric.buildActivity(SettingsActivity::class.java).setup().get()
        assertTrue(texts(s.window.decorView).contains("About"))
    }

    // ---- month change: only the grid moves ----
    @Test fun monthChangeSlidesOnlyTheGridInTheRightDirection() {
        for (rtl in listOf(true, false)) {
            ctx.getSharedPreferences("yc_prefs", Context.MODE_PRIVATE).edit().putBoolean("rtl_grid", rtl).commit()
            val m = main()
            val cal = m.findViewById<androidx.recyclerview.widget.RecyclerView>(R.id.calendar)
            val fixed = listOf(R.id.header, R.id.weekdays, R.id.statusTitle, R.id.softBar).map { m.findViewById<View>(it) }
            val before = fixed.map { v -> IntArray(2).also { v.getLocationInWindow(it) }.toList() }
            assertTrue("header etc. are not inside the sliding grid", fixed.none { v -> generateSequence(v.parent) { it.parent }.any { it === cal } })
            val lm = cal.layoutManager as LinearLayoutManager
            val pos = lm.findFirstVisibleItemPosition()
            val vec = lm.computeScrollVectorForPosition(pos + 1)!!
            // next month is the page below, in both right-to-left and left-to-right
            assertEquals("rtl=$rtl no sideways scroll vector", 0f, vec.x)
            assertTrue("rtl=$rtl next month is below: ${vec.y}", vec.y > 0)
            val h0 = m.findViewById<TextView>(R.id.headerTitle).text.toString()
            press(m::dispatchKeyEvent, if (rtl) KeyEvent.KEYCODE_4 else KeyEvent.KEYCODE_6)  // the key on the "next" side
            assertNotEquals("header updates in place", h0, m.findViewById<TextView>(R.id.headerTitle).text.toString())
            assertEquals(before, fixed.map { v -> IntArray(2).also { v.getLocationInWindow(it) }.toList() })
        }
    }
}

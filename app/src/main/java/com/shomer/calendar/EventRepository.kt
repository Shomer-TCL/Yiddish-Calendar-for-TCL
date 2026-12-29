package com.shomer.calendar

import android.Manifest
import android.content.ContentProviderOperation
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.provider.CalendarContract
import android.provider.CalendarContract.Calendars
import android.provider.CalendarContract.Events
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

/** One event occurrence on a given day. */
data class Ev(
    val id: Long,
    val title: String,
    val startMillis: Long,
    val endMillis: Long,
    val allDay: Boolean,
    val location: String,
    val notes: String,
    val local: Boolean,      // stored only in this app (no phone calendar)
    val deletable: Boolean,  // may offer the Delete action; live access is checked separately
)

enum class SaveResult { PHONE, PHONE_WITHOUT_REMINDER, LOCAL }

enum class Repeat(val labelRes: Int, val rrule: String?) {
    NEVER(R.string.l_never, null), DAILY(R.string.l_every_day, "FREQ=DAILY"), WEEKLY(R.string.l_every_week, "FREQ=WEEKLY"),
    MONTHLY(R.string.l_every_month, "FREQ=MONTHLY"), YEARLY(R.string.l_every_year, "FREQ=YEARLY")
}

/**
 * Events live in the phone's calendar (CalendarContract) so they also show in TCL Calendar and its
 * reminders fire. If there is no permission or no writable calendar, they are kept in a small local
 * database instead ("This phone only"); local reminders are NOT implemented yet.
 */
class EventRepository(private val context: Context, private val prefs: Prefs) {
    private val zone: ZoneId get() = ZoneId.systemDefault()
    private val db by lazy { LocalDb(context) }

    private fun canReadCalendar(): Boolean =
        androidx.core.content.ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED

    fun hasCalendarPermission(): Boolean = canReadCalendar() &&
            androidx.core.content.ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_CALENDAR) == PackageManager.PERMISSION_GRANTED

    data class Cal(val id: Long, val name: String, val account: String)

    fun writableCalendars(): List<Cal> {
        if (!hasCalendarPermission()) return emptyList()
        val out = mutableListOf<Cal>()
        val proj = arrayOf(
            CalendarContract.Calendars._ID, CalendarContract.Calendars.CALENDAR_DISPLAY_NAME,
            CalendarContract.Calendars.ACCOUNT_NAME, CalendarContract.Calendars.ACCOUNT_TYPE,
        )
        val sel = "${CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL} >= ? AND ${CalendarContract.Calendars.VISIBLE} = 1"
        runCatching {
            context.contentResolver.query(
                CalendarContract.Calendars.CONTENT_URI, proj, sel,
                arrayOf(CalendarContract.Calendars.CAL_ACCESS_CONTRIBUTOR.toString()), null,
            )?.use { c ->
                while (c.moveToNext()) out += Cal(c.getLong(0), c.getString(1) ?: prefs.text(R.string.app_name), c.getString(2) ?: "")
            }
        }
        return out.sortedByDescending { it.account.contains("@") } // prefer a Google account calendar
    }

    /** Calendar new events go to, or null = this phone only. */
    fun targetCalendar(): Cal? {
        if (prefs.saveCalendarId == -2L) return null
        val cals = writableCalendars()
        return if (prefs.saveCalendarId >= 0) cals.firstOrNull { it.id == prefs.saveCalendarId } else cals.firstOrNull()
    }

    fun targetLabel(): String = targetCalendar()?.let { if (it.account.isNotEmpty()) "${it.name} (${it.account})" else it.name }
        ?: prefs.text(R.string.l_this_phone_only)

    // ---------- Reading ----------

    internal data class DayRead(val events: List<Ev>, val sourceUnavailable: Boolean)
    private data class RangeRead(val byDay: Map<LocalDate, List<Ev>>, val sourceUnavailable: Boolean)

    fun eventsOn(date: LocalDate): List<Ev> = readDay(date).events

    internal fun readDay(date: LocalDate): DayRead {
        val read = readRange(date, date)
        return DayRead(read.byDay[date].orEmpty().sortedWith(compareBy({ !it.allDay }, { it.startMillis })), read.sourceUnavailable)
    }

    /** Map of day -> events for [from]..[to] inclusive (used for the dots in the grid). */
    fun eventsBetween(from: LocalDate, to: LocalDate): Map<LocalDate, List<Ev>> = readRange(from, to).byDay

    private fun readRange(from: LocalDate, to: LocalDate): RangeRead {
        val zone = zone
        val begin = from.atStartOfDay(zone).toInstant().toEpochMilli() - 86_400_000L
        val end = to.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli() + 86_400_000L
        // All-day timestamps are UTC, timed events are local: widen query then filter by civil day.
        val phone = runCatching { providerInstances(begin, end) }
        val local = runCatching { db.instances(begin, end) }
        val map = HashMap<LocalDate, MutableList<Ev>>()
        for (e in phone.getOrDefault(emptyList()) + local.getOrDefault(emptyList())) {
            for (d in EventDates.daysTouched(e.startMillis, e.endMillis, e.allDay, from, to, zone)) {
                map.getOrPut(d) { mutableListOf() } += e
            }
        }
        return RangeRead(map, phone.isFailure || local.isFailure)
    }

    private fun providerInstances(begin: Long, end: Long): List<Ev> {
        if (!canReadCalendar()) return emptyList()
        val out = mutableListOf<Ev>()
        val uri = CalendarContract.Instances.CONTENT_URI.buildUpon().also {
            ContentUris.appendId(it, begin); ContentUris.appendId(it, end)
        }.build()
        val proj = arrayOf(
            CalendarContract.Instances.EVENT_ID, CalendarContract.Instances.TITLE,
            CalendarContract.Instances.BEGIN, CalendarContract.Instances.END,
            CalendarContract.Instances.ALL_DAY, CalendarContract.Instances.EVENT_LOCATION,
            CalendarContract.Instances.DESCRIPTION,
        )
        val cursor = checkNotNull(context.contentResolver.query(uri, proj, "${CalendarContract.Instances.VISIBLE} = 1", null, null))
        cursor.use { c ->
            while (c.moveToNext()) {
                val id = c.getLong(0)
                out += Ev(
                    id, c.getString(1) ?: "(no title)", c.getLong(2), c.getLong(3), c.getInt(4) == 1,
                    c.getString(5) ?: "", c.getString(6) ?: "", local = false, deletable = true,
                )
            }
        }
        return out
    }

    // ---------- Writing ----------

    /**
     * Saves an event. [startMinutes] null = all day. Reports the destination and any reminder failure.
     * Throws only if the event could not be saved anywhere.
     */
    fun add(title: String, date: LocalDate, startMinutes: Int?, repeat: Repeat, reminderMinutes: Int?, days: Int = 1): SaveResult {
        require(title.isNotBlank()) { "Type a title first" }
        require(days in 1..366) { "Invalid number of days" }
        require(startMinutes == null || startMinutes in 0..1439) { "Invalid time" }
        require(reminderMinutes == null || reminderMinutes >= 0) { "Invalid reminder" }
        val allDay = startMinutes == null
        val eventZone = if (allDay) ZoneOffset.UTC else zone
        val start: Long
        val end: Long
        if (allDay) {
            start = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
            end = date.plusDays(days.toLong()).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        } else {
            // Multi-day timed event: from the start time on the first day to one hour after it on the last day.
            start = EventDates.timedStart(date, startMinutes!!, eventZone)
            end = EventDates.timedStart(date.plusDays(days - 1L), startMinutes, eventZone) + 3_600_000L
        }
        val cal = targetCalendar()
        if (cal == null) {
            db.insert(title, start, end, allDay, repeat.rrule, eventZone)
            return SaveResult.LOCAL
        }
        val v = ContentValues().apply {
            put(CalendarContract.Events.CALENDAR_ID, cal.id)
            put(CalendarContract.Events.TITLE, title)
            put(CalendarContract.Events.DTSTART, start)
            put(CalendarContract.Events.ALL_DAY, if (allDay) 1 else 0)
            put(CalendarContract.Events.EVENT_TIMEZONE, if (allDay) "UTC" else eventZone.id)
            if (repeat.rrule != null) {
                put(CalendarContract.Events.RRULE, repeat.rrule)
                put(CalendarContract.Events.DURATION, if (allDay) "P${days}D" else "PT${(end - start) / 1000}S")
            } else {
                put(CalendarContract.Events.DTEND, end)
            }
            put(CalendarContract.Events.HAS_ALARM, if (reminderMinutes != null) 1 else 0)
        }
        val uri = try {
            context.contentResolver.insert(CalendarContract.Events.CONTENT_URI, v)
        } catch (e: Exception) {
            // The provider may have committed before losing its reply. Never create a local duplicate.
            throw IllegalStateException("Phone calendar did not confirm the save. Check the day before retrying.", e)
        }
        if (uri == null) {
            db.insert(title, start, end, allDay, repeat.rrule, eventZone)
            return SaveResult.LOCAL
        }
        // The successful insert has already written the event. If the provider does not return
        // a usable row ID, don't retry locally or report the save as failed.
        val id = runCatching { ContentUris.parseId(uri) }.getOrNull()?.takeIf { it >= 0 }
            ?: return if (reminderMinutes != null) SaveResult.PHONE_WITHOUT_REMINDER else SaveResult.PHONE
        if (reminderMinutes != null) {
            val reminderUri = runCatching {
                context.contentResolver.insert(CalendarContract.Reminders.CONTENT_URI, ContentValues().apply {
                    put(CalendarContract.Reminders.EVENT_ID, id)
                    put(CalendarContract.Reminders.MINUTES, reminderMinutes)
                    put(CalendarContract.Reminders.METHOD, CalendarContract.Reminders.METHOD_ALERT)
                })
            }.getOrNull()
            if (reminderUri == null) return SaveResult.PHONE_WITHOUT_REMINDER
        }
        return SaveResult.PHONE
    }

    internal enum class DeleteResult { DELETED, READY, NO_PERMISSION, READ_ONLY, CHANGED, FAILED }

    internal data class DeleteTicket(
        val event: Ev,
        val eventFields: Map<String, String?> = emptyMap(),
        val calendarFields: Map<String, String?> = emptyMap(),
    ) {
        val calendarLabel: String get() = listOfNotNull(
            calendarFields[Calendars.CALENDAR_DISPLAY_NAME], calendarFields[Calendars.ACCOUNT_NAME],
        ).filter { it.isNotBlank() }.joinToString(" · ")
        val exception: Boolean get() = !eventFields[Events.ORIGINAL_ID].isNullOrEmpty() ||
            !eventFields[Events.ORIGINAL_SYNC_ID].isNullOrEmpty()
        val series: Boolean get() = !eventFields[Events.RRULE].isNullOrEmpty() || !eventFields[Events.RDATE].isNullOrEmpty()
    }

    private val eventFields = arrayOf(Events._ID, Events.CALENDAR_ID, Events.TITLE, Events.DTSTART,
        Events.DTEND, Events.DURATION, Events.ALL_DAY, Events.EVENT_TIMEZONE, Events.EVENT_END_TIMEZONE,
        Events.EVENT_LOCATION, Events.DESCRIPTION, Events.RRULE, Events.RDATE, Events.EXRULE, Events.EXDATE,
        Events.ORIGINAL_ID, Events.ORIGINAL_SYNC_ID, Events.ORIGINAL_INSTANCE_TIME, Events._SYNC_ID,
        Events.UID_2445, Events.ORGANIZER, Events.IS_ORGANIZER, Events.DELETED)
    private val calendarFields = arrayOf(Calendars._ID, Calendars.ACCOUNT_NAME, Calendars.ACCOUNT_TYPE,
        Calendars.OWNER_ACCOUNT, Calendars.CALENDAR_DISPLAY_NAME, Calendars.CALENDAR_ACCESS_LEVEL)

    private fun snapshot(uri: android.net.Uri, columns: Array<String>): Map<String, String?>? =
        checkNotNull(context.contentResolver.query(uri, columns, null, null, null)).use { c ->
            if (!c.moveToFirst()) null else columns.associateWith { c.getString(c.getColumnIndexOrThrow(it)) }
                .also { check(!c.moveToNext()) }
        }

    internal fun prepareDelete(e: Ev): Pair<DeleteResult, DeleteTicket?> {
        if (!e.deletable) return DeleteResult.READ_ONLY to null
        if (e.local) return DeleteResult.READY to DeleteTicket(e)
        if (!hasCalendarPermission()) return DeleteResult.NO_PERMISSION to null
        return try {
            // Revalidate the exact occurrence the user saw; timestamps on a repeating master
            // are not the same as the occurrence timestamps shown in the day view.
            val uri = ContentUris.withAppendedId(Events.CONTENT_URI, e.id)
            val live = snapshot(uri, eventFields) ?: return DeleteResult.CHANGED to null
            if (live[Events.DELETED] != "0" ||
                e !in providerInstances(e.startMillis - 1, e.endMillis + 1) ||
                live != snapshot(uri, eventFields)) return DeleteResult.CHANGED to null
            val calendarId = live[Events.CALENDAR_ID]?.toLongOrNull() ?: return DeleteResult.FAILED to null
            val calendar = snapshot(ContentUris.withAppendedId(Calendars.CONTENT_URI, calendarId), calendarFields)
                ?: return DeleteResult.CHANGED to null
            val access = calendar[Calendars.CALENDAR_ACCESS_LEVEL]?.toIntOrNull() ?: return DeleteResult.FAILED to null
            if (access < Calendars.CAL_ACCESS_EDITOR &&
                !(access >= Calendars.CAL_ACCESS_CONTRIBUTOR && live[Events.IS_ORGANIZER] == "1")) {
                return DeleteResult.READ_ONLY to null
            }
            DeleteResult.READY to DeleteTicket(e, live, calendar)
        } catch (_: Exception) {
            (if (hasCalendarPermission()) DeleteResult.FAILED else DeleteResult.NO_PERMISSION) to null
        }
    }

    private fun predicate(fields: Map<String, String?>): Pair<String, Array<String>> =
        fields.entries.joinToString(" AND ") { (key, value) ->
            if (value == null) "$key IS NULL" else "$key = ?"
        } to fields.values.filterNotNull().toTypedArray()

    internal fun commitDelete(ticket: DeleteTicket): DeleteResult {
        if (ticket.event.local) return runCatching { db.delete(ticket.event.id) }
            .fold({ if (it) DeleteResult.DELETED else DeleteResult.CHANGED }, { DeleteResult.FAILED })
        val (state, fresh) = prepareDelete(ticket.event)
        if (state != DeleteResult.READY) return state
        if (fresh != ticket) return DeleteResult.CHANGED
        return try {
            val (calendarWhere, calendarArgs) = predicate(ticket.calendarFields)
            val (eventWhere, eventArgs) = predicate(ticket.eventFields)
            // CalendarProvider's item delete can ignore its WHERE clause. The collection branch
            // honors it. Assert the calendar in the same batch; no yield or alternate delete path.
            val ops = arrayListOf(
                ContentProviderOperation.newAssertQuery(Calendars.CONTENT_URI)
                    .withSelection(calendarWhere, calendarArgs).withExpectedCount(1).build(),
                ContentProviderOperation.newDelete(Events.CONTENT_URI)
                    .withSelection(eventWhere, eventArgs).withExpectedCount(1).build(),
            )
            val result = context.contentResolver.applyBatch(CalendarContract.AUTHORITY, ops)
            if (result.size == 2 && result[1].count == 1) DeleteResult.DELETED else DeleteResult.FAILED
        } catch (_: Exception) {
            if (hasCalendarPermission()) DeleteResult.FAILED else DeleteResult.NO_PERMISSION
        }
    }

    /** Legacy local-only helper; provider deletions always require a prepared confirmation ticket. */
    fun delete(e: Ev): Boolean = e.local && e.deletable && db.delete(e.id)

    // ---------- Local fallback store ----------

    private class LocalDb(context: Context) : SQLiteOpenHelper(context, "local_events.db", null, 2) {
        override fun onCreate(db: SQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE events (_id INTEGER PRIMARY KEY AUTOINCREMENT, title TEXT NOT NULL, " +
                    "start INTEGER NOT NULL, end_ INTEGER NOT NULL, all_day INTEGER NOT NULL, rrule TEXT, event_zone TEXT)",
            )
        }

        override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
            if (oldVersion < 2) db.execSQL("ALTER TABLE events ADD COLUMN event_zone TEXT")
        }

        fun insert(title: String, start: Long, end: Long, allDay: Boolean, rrule: String?, eventZone: ZoneId) {
            writableDatabase.insertOrThrow("events", null, ContentValues().apply {
                put("title", title); put("start", start); put("end_", end)
                put("all_day", if (allDay) 1 else 0); put("rrule", rrule); put("event_zone", eventZone.id)
            })
        }

        fun delete(id: Long): Boolean = writableDatabase.delete("events", "_id = ?", arrayOf(id.toString())) > 0

        /** Expands simple repeats (FREQ=DAILY/WEEKLY/MONTHLY/YEARLY) into occurrences in [begin, end). */
        fun instances(begin: Long, end: Long): List<Ev> {
            val out = mutableListOf<Ev>()
            readableDatabase.rawQuery("SELECT _id, title, start, end_, all_day, rrule, event_zone FROM events WHERE start < ?", arrayOf(end.toString())).use { c ->
                while (c.moveToNext()) {
                    val id = c.getLong(0); val title = c.getString(1); val s = c.getLong(2); val e = c.getLong(3)
                    val allDay = c.getInt(4) == 1; val rule = c.getString(5)
                    val z = if (allDay) ZoneOffset.UTC else c.getString(6)?.let {
                        runCatching { ZoneId.of(it) }.getOrNull()
                    } ?: ZoneId.systemDefault()
                    val anchor = Instant.ofEpochMilli(s).atZone(z)
                    for ((os, oe) in EventOccurrences.expand(anchor, e - s, rule, begin, end)) {
                        out += Ev(id, title, os, oe, allDay, "", "", local = true, deletable = true)
                    }
                }
            }
            return out
        }
    }
}

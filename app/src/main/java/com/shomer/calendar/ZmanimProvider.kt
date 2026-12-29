package com.shomer.calendar

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.content.UriMatcher
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import java.time.LocalDate

/**
 * The zmanim this calendar shows, for the Shomer launcher's home card (read-only).
 * Guarded by [PERMISSION] (signature level: only apps signed like this one may read it).
 *
 *  content://com.shomer.calendar.zmanim/place            one row: the zmanim place and whether the user chose one
 *  content://com.shomer.calendar.zmanim/today            the zmanim of today (phone's date)
 *  content://com.shomer.calendar.zmanim/date/2026-12-24  the zmanim of that civil date
 *
 * Zman rows are exactly the ones Settings → Zmanim → Times shown leaves on, in the order of the zmanim screen,
 * with its names, place, elevation, candle-lighting and havdalah choices and its time format.
 * The place row's names_he tells which language the zman names are in (1 Hebrew, 0 English), so the card can match.
 * Observers of [CONTENT_URI] (with descendants) hear every change to the zmanim settings (see CalendarApp).
 */
class ZmanimProvider : ContentProvider() {
    companion object {
        const val AUTHORITY = "com.shomer.calendar.zmanim"
        const val PERMISSION = "com.shomer.calendar.permission.READ_ZMANIM"
        val CONTENT_URI: Uri = Uri.parse("content://$AUTHORITY")

        val ZMAN_COLUMNS = arrayOf("key", "label", "time_millis", "time_text", "late", "grp", "date", "place_name")
        val PLACE_COLUMNS = arrayOf("place_name", "place_set", "lat", "lon", "tz", "elevation", "source", "names_he")

        private const val PLACE = 1
        private const val TODAY = 2
        private const val DATE = 3
        private val matcher = UriMatcher(UriMatcher.NO_MATCH).apply {
            addURI(AUTHORITY, "place", PLACE)
            addURI(AUTHORITY, "today", TODAY)
            addURI(AUTHORITY, "date/*", DATE)
        }

        /** Settings keys that change what the provider returns. */
        fun affects(key: String?): Boolean =
            key == null || key.startsWith("zm_") || key == "in_israel" || key == "app_language" || key == "hebrew_text"

        fun notifyChanged(context: Context) {
            runCatching { context.contentResolver.notifyChange(CONTENT_URI, null) }
        }

        /** The rows for [date], as the zmanim screen lists them. */
        internal fun zmanRows(prefs: Prefs, date: LocalDate): MatrixCursor {
            val c = MatrixCursor(ZMAN_COLUMNS)
            val place = prefs.zmPlace.name
            for (it in Zmanim.forDay(prefs, date)) {
                c.addRow(arrayOf<Any?>(
                    it.def.id, it.label, it.time.toEpochMilli(), Zmanim.format(prefs, it.time, it.def.late),
                    if (it.def.late) 1 else 0, it.def.group, date.toString(), place,
                ))
            }
            return c
        }

        internal fun placeRow(prefs: Prefs): MatrixCursor {
            val c = MatrixCursor(PLACE_COLUMNS)
            val p = prefs.zmPlace
            c.addRow(arrayOf<Any?>(
                p.name, if (prefs.chosenZmanimPlace != null) 1 else 0, p.lat, p.lon, p.tz, prefs.zmElevation, prefs.zmSource,
                if (Zmanim.hebrewNames(prefs)) 1 else 0,
            ))
            return c
        }
    }

    override fun onCreate(): Boolean = true

    override fun query(uri: Uri, projection: Array<out String>?, selection: String?, selectionArgs: Array<out String>?, sortOrder: String?): Cursor? {
        val ctx = context ?: return null
        val prefs = Prefs(ctx)
        val cursor = when (matcher.match(uri)) {
            PLACE -> placeRow(prefs)
            TODAY -> zmanRows(prefs, LocalDate.now())
            DATE -> {
                val date = runCatching { LocalDate.parse(uri.lastPathSegment) }.getOrNull()
                    ?: throw IllegalArgumentException("Date must be YYYY-MM-DD: $uri")
                zmanRows(prefs, date)
            }
            else -> throw IllegalArgumentException("Unknown zmanim URI: $uri")
        }
        cursor.setNotificationUri(ctx.contentResolver, CONTENT_URI)
        return cursor
    }

    override fun getType(uri: Uri): String? = when (matcher.match(uri)) {
        PLACE -> "vnd.android.cursor.item/vnd.com.shomer.calendar.zmanim.place"
        TODAY, DATE -> "vnd.android.cursor.dir/vnd.com.shomer.calendar.zman"
        else -> null
    }

    override fun insert(uri: Uri, values: ContentValues?): Uri? = throw UnsupportedOperationException("Read-only")
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = throw UnsupportedOperationException("Read-only")
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int =
        throw UnsupportedOperationException("Read-only")
}

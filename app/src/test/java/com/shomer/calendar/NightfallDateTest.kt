package com.shomer.calendar

import com.kosherjava.zmanim.ZmanimCalendar
import com.kosherjava.zmanim.util.GeoLocation
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class NightfallDateTest {
    private val ny = ZoneId.of("America/New_York")

    private fun nyNightfall(date: LocalDate): Instant? =
        ZmanimCalendar(GeoLocation("Brooklyn", 40.634, -73.996, 0.0, ny))
            .apply { setLocalDate(date) }.tzaisGeonim8Point5Degrees

    @Test fun beforeAndAtNightfallOnBothDstChanges() {
        for (date in listOf(LocalDate.of(2026, 3, 8), LocalDate.of(2026, 11, 1))) {
            val cutoff = nyNightfall(date)
            assertNotNull(cutoff)
            assertEquals(date, dateAtNightfall(cutoff!!.minusSeconds(1), ny, ::nyNightfall))
            assertEquals(date.plusDays(1), dateAtNightfall(cutoff, ny, ::nyNightfall))
        }
    }

    @Test fun travelUsesCivilDateInTheSelectedZone() {
        val instant = Instant.parse("2026-11-08T02:00:00Z")
        val tokyo = ZoneId.of("Asia/Tokyo")
        val losAngeles = ZoneId.of("America/Los_Angeles")
        assertEquals(LocalDate.of(2026, 11, 8), dateAtNightfall(instant, tokyo) { null })
        assertEquals(LocalDate.of(2026, 11, 7), dateAtNightfall(instant, losAngeles) { null })
    }

    @Test fun missingSolarTimeKeepsTheSelectedZonesMidnight() {
        val zone = ZoneId.of("Europe/Oslo")
        val geo = GeoLocation("Tromsø", 69.6492, 18.9553, 0.0, zone)
        val before = Instant.parse("2026-06-21T21:59:59Z")
        fun polarNightfall(date: LocalDate): Instant? =
            ZmanimCalendar(geo).apply { setLocalDate(date) }.tzaisGeonim8Point5Degrees
        assertEquals(null, polarNightfall(LocalDate.of(2026, 6, 21)))
        assertEquals(LocalDate.of(2026, 6, 21), dateAtNightfall(before, zone, ::polarNightfall))
        assertEquals(LocalDate.of(2026, 6, 22), dateAtNightfall(before.plusSeconds(1), zone, ::polarNightfall))
    }
}

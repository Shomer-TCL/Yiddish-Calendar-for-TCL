package com.shomer.calendar

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

internal enum class NightfallLocation { ZMANIM_PLACE, BROOKLYN, JERUSALEM }

/** Use the same zone for the civil date and its nightfall. An unavailable solar time means local midnight. */
internal fun dateAtNightfall(instant: Instant, zone: ZoneId, nightfall: (LocalDate) -> Instant?): LocalDate {
    val date = instant.atZone(zone).toLocalDate()
    val cutoff = nightfall(date) ?: return date
    return if (instant.isBefore(cutoff)) date else date.plusDays(1)
}

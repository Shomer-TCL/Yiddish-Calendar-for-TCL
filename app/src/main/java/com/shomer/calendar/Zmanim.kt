package com.shomer.calendar

import com.kosherjava.zmanim.ComprehensiveZmanimCalendar
import com.kosherjava.zmanim.hebrewcalendar.JewishCalendar
import com.kosherjava.zmanim.util.GeoLocation
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** A place for zmanim: name, latitude, longitude (degrees, west/south negative), IANA time zone. */
data class Place(val name: String, val lat: Double, val lon: Double, val tz: String) {
    fun zone(): ZoneId = runCatching { ZoneId.of(tz) }.getOrDefault(ZoneId.systemDefault())
}

/**
 * Zmanim for one day and place, all from KosherJava ComprehensiveZmanimCalendar (com.kosherjava:zmanim 3.0.0).
 * Fully offline: the place comes from the bundled city list, typed coordinates, or the phone's own GPS.
 */
object Zmanim {
    /** Groups, in order: 0 dawn, 1 morning, 2 afternoon, 3 evening/night, 4 Shabbos/Yom Tov/fast/chametz (only on those days). */
    fun groups(prefs: Prefs) = listOf(prefs.text(R.string.l_dawn), prefs.text(R.string.l_morning), prefs.text(R.string.l_afternoon), prefs.text(R.string.l_evening), prefs.text(R.string.l_shabbos_yom_tov))

    /**
     * One zman. [late] = round the minute UP when seconds are hidden (it is a start: alos, netz, mincha, tzeis);
     * otherwise DOWN (it is a deadline: sof zman, shkiah, candle lighting).
     */
    class Def(
        val id: String, val nameRes: Int, val group: Int, val late: Boolean,
        val noteRes: Int, val main: Boolean = false,
        val calc: (ComprehensiveZmanimCalendar, Prefs) -> Instant?,
    )

    private fun ComprehensiveZmanimCalendar.afterSunset(min: Long): Instant? = seaLevelSunset?.plusSeconds(min * 60)

    val ALL: List<Def> = listOf(
        Def("alos198", R.string.zm_alos198, 0, true, R.string.zm_note_alos198) { c, _ -> c.alos19Point8Degrees },
        Def("alos161", R.string.zm_alos161, 0, true, R.string.zm_note_alos161) { c, _ -> c.alos16Point1Degrees },
        Def("alos72", R.string.zm_alos72, 0, true, R.string.zm_note_alos72, main = true) { c, _ -> c.alos72Minutes },
        Def("mishey115", R.string.zm_mishey115, 0, true, R.string.zm_note_mishey115, main = true) { c, _ -> c.misheyakir11Point5Degrees },
        Def("mishey102", R.string.zm_mishey102, 0, true, R.string.zm_note_mishey102) { c, _ -> c.misheyakir10Point2Degrees },
        Def("civilDawn", R.string.zm_civildawn, 0, true, R.string.zm_note_civildawn) { c, _ -> c.beginCivilTwilight },
        Def("sunrise", R.string.zm_sunrise, 1, true, R.string.zm_note_sunrise, main = true) { c, _ -> c.sunrise },
        Def("shmaMga198", R.string.zm_shmamga198, 1, false, R.string.zm_note_shmamga198) { c, _ -> c.sofZmanShmaMGA19Point8Degrees },
        Def("shmaMga161", R.string.zm_shmamga161, 1, false, R.string.zm_note_shmamga161) { c, _ -> c.sofZmanShmaMGA16Point1Degrees },
        Def("shmaMga72", R.string.zm_shmamga72, 1, false, R.string.zm_note_shmamga72, main = true) { c, _ -> c.sofZmanShmaMGA72Minutes },
        Def("shmaGra", R.string.zm_shmagra, 1, false, R.string.zm_note_shmagra, main = true) { c, _ -> c.sofZmanShmaGRA },
        Def("tfilaMga198", R.string.zm_tfilamga198, 1, false, R.string.zm_note_tfilamga198) { c, _ -> c.sofZmanTfilaMGA19Point8Degrees },
        Def("tfilaMga161", R.string.zm_tfilamga161, 1, false, R.string.zm_note_tfilamga161) { c, _ -> c.sofZmanTfilaMGA16Point1Degrees },
        Def("tfilaMga72", R.string.zm_tfilamga72, 1, false, R.string.zm_note_tfilamga72, main = true) { c, _ -> c.sofZmanTfilaMGA72Minutes },
        Def("tfilaGra", R.string.zm_tfilagra, 1, false, R.string.zm_note_tfilagra, main = true) { c, _ -> c.sofZmanTfilaGRA },
        Def("chatzos", R.string.zm_chatzos, 2, true, R.string.zm_note_chatzos, main = true) { c, _ -> c.chatzosHayom },
        Def("minchaGedGra", R.string.zm_minchagedgra, 2, true, R.string.zm_note_minchagedgra, main = true) { c, _ -> c.minchaGedolaGRA },
        Def("minchaGed72", R.string.zm_minchaged72, 2, true, R.string.zm_note_minchaged72) { c, _ -> c.minchaGedola72Minutes },
        Def("minchaKetGra", R.string.zm_minchaketgra, 2, true, R.string.zm_note_minchaketgra, main = true) { c, _ -> c.minchaKetanaGRA },
        Def("minchaKet72", R.string.zm_minchaket72, 2, true, R.string.zm_note_minchaket72) { c, _ -> c.minchaKetana72Minutes },
        Def("plagGra", R.string.zm_plaggra, 2, true, R.string.zm_note_plaggra, main = true) { c, _ -> c.plagHaminchaGRA },
        Def("plag72", R.string.zm_plag72, 2, true, R.string.zm_note_plag72) { c, _ -> c.plagHamincha72Minutes },
        Def("sunset", R.string.zm_sunset, 3, false, R.string.zm_note_sunset, main = true) { c, _ -> c.sunset },
        Def("bhsRt1324", R.string.zm_bhsrt1324, 3, false, R.string.zm_note_bhsrt1324) { c, _ -> c.bainHashmashosRT13Point24Degrees },
        Def("bhsRt585", R.string.zm_bhsrt585, 3, false, R.string.zm_note_bhsrt585) { c, _ -> c.bainHashmashosRT58Point5Minutes },
        Def("civilDusk", R.string.zm_civildusk, 3, true, R.string.zm_note_civildusk) { c, _ -> c.endCivilTwilight },
        Def("tzeis7083", R.string.zm_tzeis7083, 3, true, R.string.zm_note_tzeis7083) { c, _ -> c.tzaisGeonim7Point083Degrees },
        Def("tzeis85", R.string.zm_tzeis85, 3, true, R.string.zm_note_tzeis85, main = true) { c, _ -> c.tzaisGeonim8Point5Degrees },
        Def("tzeis42", R.string.zm_tzeis42, 3, true, R.string.zm_note_tzeis42) { c, _ -> c.afterSunset(42) },
        Def("tzeis50", R.string.zm_tzeis50, 3, true, R.string.zm_note_tzeis50) { c, _ -> c.afterSunset(50) },
        Def("tzeis72", R.string.zm_tzeis72, 3, true, R.string.zm_note_tzeis72, main = true) { c, _ -> c.afterSunset(72) },
        Def("chatzosLayla", R.string.zm_chatzoslayla, 3, false, R.string.zm_note_chatzoslayla, main = true) { c, _ -> c.chatzosHalayla },
        // Group 4: only on the days they apply (see special()).
        Def("candles", R.string.zm_candles, 4, false, R.string.zm_note_candles, main = true) { c, _ -> c.candleLighting },
        Def("havdalah", R.string.zm_havdalah, 4, true, R.string.zm_note_havdalah, main = true) { c, p -> havdalah(c, p) },
        Def("fastBegins", R.string.zm_fastbegins, 4, false, R.string.zm_note_fastbegins, main = true) { c, _ -> c.alos16Point1Degrees },
        Def("fastEnds", R.string.zm_fastends, 4, true, R.string.zm_note_fastends, main = true) { c, _ -> c.tzaisGeonim7Point083Degrees },
        Def("chametzEatMga", R.string.zm_chametzeatmga, 4, false, R.string.zm_note_chametzeatmga, main = true) { c, _ -> c.sofZmanAchilasChametzMGA72Minutes },
        Def("chametzEatGra", R.string.zm_chametzeatgra, 4, false, R.string.zm_note_chametzeatgra, main = true) { c, _ -> c.sofZmanAchilasChametzGRA },
        Def("chametzBurnMga", R.string.zm_chametzburnmga, 4, false, R.string.zm_note_chametzburnmga, main = true) { c, _ -> c.sofZmanBiurChametzMGA72Minutes },
        Def("chametzBurnGra", R.string.zm_chametzburngra, 4, false, R.string.zm_note_chametzburngra, main = true) { c, _ -> c.sofZmanBiurChametzGRA },
    )

    val CANDLE_CHOICES = listOf(15, 18, 20, 22, 24, 30, 40)
    /** Havdalah: 0 = nightfall 8.5°, otherwise fixed minutes after sunset. */
    val HAVDALAH_CHOICES = listOf(0, 42, 50, 60, 72)

    private fun havdalah(c: ComprehensiveZmanimCalendar, p: Prefs): Instant? =
        if (p.zmHavdalah <= 0) c.tzaisGeonim8Point5Degrees else c.afterSunset(p.zmHavdalah.toLong())

    class Item(val def: Def, val time: Instant, val label: String)

    fun calendar(prefs: Prefs, date: LocalDate): ComprehensiveZmanimCalendar {
        val pl = prefs.zmPlace
        val elev = prefs.zmElevation.coerceAtLeast(0.0)
        val geo = GeoLocation(pl.name, pl.lat, pl.lon, elev, pl.zone())
        return ComprehensiveZmanimCalendar(geo).apply {
            setLocalDate(date)
            isUseElevation = elev > 0.0
            candleLightingOffset = prefs.zmCandle.toDouble()
        }
    }

    /** Hebrew-letter zman names? 0 = follow the language setting (Hebrew names from "English + Hebrew names" up), 1 Hebrew, 2 English. */
    fun hebrewNames(prefs: Prefs) = prefs.language.rtl

    fun name(prefs: Prefs, d: Def) = prefs.text(d.nameRes)
    fun note(prefs: Prefs, d: Def) = prefs.text(d.noteRes)

    /**
     * All zmanim to show for [date], in time order inside each group. Special entries (candles, havdalah, fast,
     * chametz) only on their days. Hidden ones (Settings → Zmanim → Times shown) are left out unless [all].
     */
    fun forDay(prefs: Prefs, date: LocalDate, all: Boolean = false): List<Item> {
        val c = calendar(prefs, date)
        val j = JewishCalendar(date).apply { inIsrael = prefs.inIsrael }
        val tomorrow = JewishCalendar(date.plusDays(1)).apply { inIsrael = prefs.inIsrael }
        val hidden = prefs.zmHidden
        val out = mutableListOf<Item>()
        fun add(d: Def, t: Instant?, label: String = name(prefs, d)) {
            if (t != null && (all || d.id !in hidden)) out += Item(d, t, label)
        }
        for (d in ALL) if (d.group < 4) add(d, runCatching { d.calc(c, prefs) }.getOrNull())
        val byId = ALL.associateBy { it.id }
        val sp = mutableListOf<Item>()
        val before = out.size
        // Candle lighting: erev Shabbos / Yom Tov. On a day that is itself Shabbos or Yom Tov (first day going into
        // the second, or Shabbos into Yom Tov) it is lit after nightfall, at the havdalah time.
        if (j.hasCandleLighting()) {
            val d = byId.getValue("candles")
            if (j.isAssurBemelacha) add(d, havdalah(c, prefs), prefs.text(R.string.l_candle_lighting_after_nightfall))
            else add(d, runCatching { c.candleLighting }.getOrNull())
        } else if (j.isAssurBemelacha) {
            val d = byId.getValue("havdalah")
            val label = if (j.dayOfWeek == 7) prefs.text(R.string.l_shabbos_ends) else prefs.text(R.string.l_yom_tov_ends)
            add(d, havdalah(c, prefs), label)
        }
        val tIdx = tomorrow.yomTovIndex
        if (j.yomTovIndex == JewishCalendar.EREV_YOM_KIPPUR || tIdx == JewishCalendar.TISHA_BEAV) {
            add(byId.getValue("fastBegins"), c.seaLevelSunset)
        } else if (j.isTaanis && j.yomTovIndex != JewishCalendar.YOM_KIPPUR && j.yomTovIndex != JewishCalendar.TISHA_BEAV) {
            add(byId.getValue("fastBegins"), runCatching { c.alos16Point1Degrees }.getOrNull())
        }
        if (j.isTaanis && j.yomTovIndex != JewishCalendar.YOM_KIPPUR) add(byId.getValue("fastEnds"), runCatching { c.tzaisGeonim7Point083Degrees }.getOrNull())
        if (j.yomTovIndex == JewishCalendar.EREV_PESACH) {
            for (id in listOf("chametzEatMga", "chametzEatGra", "chametzBurnMga", "chametzBurnGra")) {
                val d = byId.getValue(id); add(d, runCatching { d.calc(c, prefs) }.getOrNull())
            }
        }
        sp += out.subList(before, out.size); while (out.size > before) out.removeAt(out.size - 1)
        val main = out.sortedWith(compareBy({ it.def.group }, { it.time }))
        return if (prefs.zmGrouped) main + sp.sortedBy { it.time } else (main + sp).sortedBy { it.time }
    }

    /** "6:59 AM", "6:59:25 AM" or "18:59", from the settings; rounded the safe way when seconds are hidden. */
    fun format(prefs: Prefs, t: Instant, late: Boolean, seconds: Boolean = prefs.zmSeconds): String {
        val z = t.atZone(prefs.zmPlace.zone())
        val shown = if (seconds) z else {
            val floor = z.withSecond(0).withNano(0)
            if (late && floor != z) floor.plusMinutes(1) else floor
        }
        val pat = when {
            prefs.zm24h && seconds -> "H:mm:ss"
            prefs.zm24h -> "H:mm"
            seconds -> "h:mm:ss a"
            else -> "h:mm a"
        }
        return DateTimeFormatter.ofPattern(pat, prefs.language.locale).format(shown)
    }

    // ---- Bundled places (offline). Coordinates to 4 decimals; no elevation (set it in Settings if wanted). ----

    fun regions(prefs: Prefs) = listOf(prefs.text(R.string.l_usa_canada), prefs.text(R.string.l_israel), prefs.text(R.string.l_europe), prefs.text(R.string.l_other))

    private const val NY = "America/New_York"
    private const val IL = "Asia/Jerusalem"

    val CITIES: List<Pair<Int, Place>> = listOf(
        0 to Place("Brooklyn, NY (Boro Park)", 40.6334, -73.9968, NY),
        0 to Place("Williamsburg, NY", 40.7081, -73.9571, NY),
        0 to Place("Crown Heights, NY", 40.6694, -73.9422, NY),
        0 to Place("Flatbush, NY", 40.6409, -73.9615, NY),
        0 to Place("Manhattan, NY", 40.7831, -73.9712, NY),
        0 to Place("Queens, NY", 40.7290, -73.8210, NY),
        0 to Place("Far Rockaway, NY", 40.6054, -73.7551, NY),
        0 to Place("Five Towns, NY", 40.6157, -73.7296, NY),
        0 to Place("Staten Island, NY", 40.5795, -74.1502, NY),
        0 to Place("Monsey, NY", 41.1112, -74.0685, NY),
        0 to Place("New Square, NY", 41.1395, -74.0291, NY),
        0 to Place("Kiryas Joel, NY", 41.3420, -74.1676, NY),
        0 to Place("Lakewood, NJ", 40.0821, -74.2097, NY),
        0 to Place("Passaic, NJ", 40.8568, -74.1285, NY),
        0 to Place("Teaneck, NJ", 40.8976, -74.0160, NY),
        0 to Place("Waterbury, CT", 41.5582, -73.0515, NY),
        0 to Place("New Haven, CT", 41.3083, -72.9279, NY),
        0 to Place("Boston, MA", 42.3601, -71.0589, NY),
        0 to Place("Scranton, PA", 41.4090, -75.6624, NY),
        0 to Place("Philadelphia, PA", 39.9526, -75.1652, NY),
        0 to Place("Baltimore, MD", 39.3643, -76.7046, NY),
        0 to Place("Washington, DC", 38.9072, -77.0369, NY),
        0 to Place("Cleveland, OH", 41.4993, -81.6944, NY),
        0 to Place("Detroit, MI", 42.4595, -83.1827, "America/Detroit"),
        0 to Place("Miami Beach, FL", 25.7907, -80.1300, NY),
        0 to Place("Boca Raton, FL", 26.3683, -80.1289, NY),
        0 to Place("Atlanta, GA", 33.7490, -84.3880, NY),
        0 to Place("Chicago, IL", 42.0000, -87.7000, "America/Chicago"),
        0 to Place("Dallas, TX", 32.7767, -96.7970, "America/Chicago"),
        0 to Place("Houston, TX", 29.7604, -95.3698, "America/Chicago"),
        0 to Place("Denver, CO", 39.7392, -104.9903, "America/Denver"),
        0 to Place("Phoenix, AZ", 33.4484, -112.0740, "America/Phoenix"),
        0 to Place("Los Angeles, CA", 34.0522, -118.2437, "America/Los_Angeles"),
        0 to Place("Seattle, WA", 47.6062, -122.3321, "America/Los_Angeles"),
        0 to Place("Toronto, ON", 43.6532, -79.3832, "America/Toronto"),
        0 to Place("Montreal, QC", 45.5017, -73.5673, "America/Toronto"),
        1 to Place("Jerusalem", 31.7683, 35.2137, IL),
        1 to Place("Bnei Brak", 32.0807, 34.8338, IL),
        1 to Place("Beit Shemesh", 31.7470, 34.9881, IL),
        1 to Place("Modiin Illit", 31.9330, 35.0410, IL),
        1 to Place("Beitar Illit", 31.6967, 35.1186, IL),
        1 to Place("Elad", 32.0523, 34.9510, IL),
        1 to Place("Ashdod", 31.8014, 34.6435, IL),
        1 to Place("Tel Aviv", 32.0853, 34.7818, IL),
        1 to Place("Petah Tikva", 32.0840, 34.8878, IL),
        1 to Place("Netanya", 32.3215, 34.8532, IL),
        1 to Place("Haifa", 32.7940, 34.9896, IL),
        1 to Place("Tiberias", 32.7959, 35.5300, IL),
        1 to Place("Tzfat", 32.9646, 35.4960, IL),
        2 to Place("London (Stamford Hill)", 51.5700, -0.0730, "Europe/London"),
        2 to Place("Manchester", 53.4808, -2.2426, "Europe/London"),
        2 to Place("Gateshead", 54.9527, -1.6034, "Europe/London"),
        2 to Place("Antwerp", 51.2194, 4.4025, "Europe/Brussels"),
        2 to Place("Amsterdam", 52.3676, 4.9041, "Europe/Amsterdam"),
        2 to Place("Paris", 48.8566, 2.3522, "Europe/Paris"),
        2 to Place("Zurich", 47.3769, 8.5417, "Europe/Zurich"),
        2 to Place("Vienna", 48.2082, 16.3738, "Europe/Vienna"),
        2 to Place("Budapest", 47.4979, 19.0402, "Europe/Budapest"),
        2 to Place("Kyiv", 50.4501, 30.5234, "Europe/Kyiv"),
        2 to Place("Uman", 48.7484, 30.2218, "Europe/Kyiv"),
        2 to Place("Moscow", 55.7558, 37.6173, "Europe/Moscow"),
        3 to Place("Johannesburg", -26.2041, 28.0473, "Africa/Johannesburg"),
        3 to Place("Melbourne", -37.8136, 144.9631, "Australia/Melbourne"),
        3 to Place("Sydney", -33.8688, 151.2093, "Australia/Sydney"),
        3 to Place("Buenos Aires", -34.6037, -58.3816, "America/Argentina/Buenos_Aires"),
        3 to Place("Sao Paulo", -23.5505, -46.6333, "America/Sao_Paulo"),
        3 to Place("Mexico City", 19.4326, -99.1332, "America/Mexico_City"),
    )

    /** Time zones offered for typed coordinates (plus the phone's own zone, offered first). */
    val ZONES = listOf(
        NY, "America/Chicago", "America/Denver", "America/Phoenix", "America/Los_Angeles", "America/Toronto",
        IL, "Europe/London", "Europe/Paris", "Europe/Brussels", "Europe/Kyiv", "Europe/Moscow",
        "Africa/Johannesburg", "Australia/Sydney", "America/Argentina/Buenos_Aires",
    )

    val DEFAULT_US = CITIES[0].second
    val DEFAULT_IL = CITIES.first { it.first == 1 }.second
}

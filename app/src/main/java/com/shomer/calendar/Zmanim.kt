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
    val GROUPS = listOf("Dawn", "Morning", "Afternoon", "Evening", "Shabbos & Yom Tov")
    val GROUPS_HE = listOf("פארטאג", "פרימארגן", "נאכמיטאג", "אוונט", "שבת און יום טוב")

    /**
     * One zman. [late] = round the minute UP when seconds are hidden (it is a start: alos, netz, mincha, tzeis);
     * otherwise DOWN (it is a deadline: sof zman, shkiah, candle lighting).
     */
    class Def(
        val id: String, val en: String, val he: String, val group: Int, val late: Boolean,
        val note: String, val main: Boolean = false,
        val calc: (ComprehensiveZmanimCalendar, Prefs) -> Instant?,
    )

    private fun ComprehensiveZmanimCalendar.afterSunset(min: Long): Instant? = seaLevelSunset?.plusSeconds(min * 60)

    val ALL: List<Def> = listOf(
        Def("alos198", "Dawn 19.8°", "עלות השחר 19.8°", 0, true, "Sun 19.8° below the horizon (90 min. in Jerusalem, equinox)") { c, _ -> c.alos19Point8Degrees },
        Def("alos161", "Dawn 16.1°", "עלות השחר 16.1°", 0, true, "Sun 16.1° below the horizon (72 min. in Jerusalem, equinox)") { c, _ -> c.alos16Point1Degrees },
        Def("alos72", "Dawn 72 min", "עלות השחר 72'", 0, true, "72 fixed minutes before sunrise", main = true) { c, _ -> c.alos72Minutes },
        Def("mishey115", "Misheyakir 11.5°", "משיכיר 11.5° (טלית)", 0, true, "Earliest talis and tefillin, sun 11.5° below the horizon", main = true) { c, _ -> c.misheyakir11Point5Degrees },
        Def("mishey102", "Misheyakir 10.2°", "משיכיר 10.2° (מחמיר)", 0, true, "Stricter misheyakir, sun 10.2° below the horizon") { c, _ -> c.misheyakir10Point2Degrees },
        Def("civilDawn", "Civil dawn", "שחר אזרחי", 0, true, "Sun 6° below the horizon") { c, _ -> c.beginCivilTwilight },
        Def("sunrise", "Sunrise (Netz)", "הנץ החמה (נץ)", 1, true, "Sunrise; uses elevation if set", main = true) { c, _ -> c.sunrise },
        Def("shmaMga198", "Shma MGA 19.8°", "קריאת שמע: מג״א 19.8°", 1, false, "Latest Shma, Magen Avraham, day from dawn 19.8° to nightfall 19.8°") { c, _ -> c.sofZmanShmaMGA19Point8Degrees },
        Def("shmaMga161", "Shma MGA 16.1°", "קריאת שמע: מג״א 16.1°", 1, false, "Latest Shma, Magen Avraham, day from dawn 16.1° to nightfall 16.1°") { c, _ -> c.sofZmanShmaMGA16Point1Degrees },
        Def("shmaMga72", "Shma MGA 72 min", "קריאת שמע: מג״א 72'", 1, false, "Latest Shma, Magen Avraham, day from 72 min before sunrise to 72 min after sunset", main = true) { c, _ -> c.sofZmanShmaMGA72Minutes },
        Def("shmaGra", "Shma GRA", "קריאת שמע: גר״א", 1, false, "Latest Shma, Gra and Baal Hatanya: 3 hours (zmaniyos) after sunrise", main = true) { c, _ -> c.sofZmanShmaGRA },
        Def("tfilaMga198", "Tefila MGA 19.8°", "תפילה: מג״א 19.8°", 1, false, "Latest Shacharis, Magen Avraham 19.8°") { c, _ -> c.sofZmanTfilaMGA19Point8Degrees },
        Def("tfilaMga161", "Tefila MGA 16.1°", "תפילה: מג״א 16.1°", 1, false, "Latest Shacharis, Magen Avraham 16.1°") { c, _ -> c.sofZmanTfilaMGA16Point1Degrees },
        Def("tfilaMga72", "Tefila MGA 72 min", "תפילה: מג״א 72'", 1, false, "Latest Shacharis, Magen Avraham 72 min", main = true) { c, _ -> c.sofZmanTfilaMGA72Minutes },
        Def("tfilaGra", "Tefila GRA", "תפילה: גר״א", 1, false, "Latest Shacharis, Gra: 4 hours (zmaniyos) after sunrise", main = true) { c, _ -> c.sofZmanTfilaGRA },
        Def("chatzos", "Midday (Chatzos)", "חצות היום", 2, true, "Halfway between sunrise and sunset", main = true) { c, _ -> c.chatzosHayom },
        Def("minchaGedGra", "Mincha gedola GRA", "מנחה גדולה: גר״א", 2, true, "Earliest Mincha: half an hour (zmanis) after midday", main = true) { c, _ -> c.minchaGedolaGRA },
        Def("minchaGed72", "Mincha gedola MGA 72", "מנחה גדולה: מג״א 72'", 2, true, "Earliest Mincha, Magen Avraham 72 min") { c, _ -> c.minchaGedola72Minutes },
        Def("minchaKetGra", "Mincha ketana GRA", "מנחה קטנה: גר״א", 2, true, "9.5 hours (zmaniyos) after sunrise", main = true) { c, _ -> c.minchaKetanaGRA },
        Def("minchaKet72", "Mincha ketana MGA 72", "מנחה קטנה: מג״א 72'", 2, true, "Mincha ketana, Magen Avraham 72 min") { c, _ -> c.minchaKetana72Minutes },
        Def("plagGra", "Plag hamincha GRA", "פלג המנחה: גר״א", 2, true, "10.75 hours (zmaniyos) after sunrise", main = true) { c, _ -> c.plagHaminchaGRA },
        Def("plag72", "Plag hamincha MGA 72", "פלג המנחה: מג״א 72'", 2, true, "Plag hamincha, Magen Avraham 72 min") { c, _ -> c.plagHamincha72Minutes },
        Def("sunset", "Sunset (Shkiah)", "שקיעת החמה (שקיעה)", 3, false, "Sunset; uses elevation if set", main = true) { c, _ -> c.sunset },
        Def("bhsRt1324", "Bein hashmashos 13.24°", "בין השמשות 13.24°", 3, false, "Rabbeinu Tam bein hashmashos, sun 13.24° below") { c, _ -> c.bainHashmashosRT13Point24Degrees },
        Def("bhsRt585", "Bein hashmashos 58.5 min", "בין השמשות 58.5'", 3, false, "Rabbeinu Tam bein hashmashos, 58.5 min after sunset") { c, _ -> c.bainHashmashosRT58Point5Minutes },
        Def("civilDusk", "Civil dusk", "דמדומים אזרחיים", 3, true, "Sun 6° below the horizon") { c, _ -> c.endCivilTwilight },
        Def("tzeis7083", "Nightfall 7.083°", "צאת הכוכבים 7.083°", 3, true, "3 medium stars, sun 7.083° below") { c, _ -> c.tzaisGeonim7Point083Degrees },
        Def("tzeis85", "Nightfall 8.5°", "צאת הכוכבים 8.5°", 3, true, "3 small stars, sun 8.5° below", main = true) { c, _ -> c.tzaisGeonim8Point5Degrees },
        Def("tzeis42", "Nightfall 42 min", "צאת הכוכבים 42'", 3, true, "42 fixed minutes after sunset") { c, _ -> c.afterSunset(42) },
        Def("tzeis50", "Nightfall 50 min", "צאת הכוכבים 50'", 3, true, "50 fixed minutes after sunset") { c, _ -> c.afterSunset(50) },
        Def("tzeis72", "Nightfall 72 min (R\"T)", "צאת הכוכבים 72' (ר״ת)", 3, true, "Rabbeinu Tam: 72 fixed minutes after sunset", main = true) { c, _ -> c.afterSunset(72) },
        Def("chatzosLayla", "Midnight (Chatzos)", "חצות הלילה", 3, false, "Halfway between sunset and the next sunrise", main = true) { c, _ -> c.chatzosHalayla },
        // Group 4: only on the days they apply (see special()).
        Def("candles", "Candle lighting", "הדלקת נרות", 4, false, "Minutes before sunset: Settings → Zmanim → Candle lighting", main = true) { c, _ -> c.candleLighting },
        Def("havdalah", "Shabbos / Yom Tov ends", "מוצאי שבת / יום טוב", 4, true, "Settings → Zmanim → Havdalah", main = true) { c, p -> havdalah(c, p) },
        Def("fastBegins", "Fast begins", "התחלת התענית", 4, false, "Dawn 16.1° (Yom Kippur and Tisha B'Av: sunset before)", main = true) { c, _ -> c.alos16Point1Degrees },
        Def("fastEnds", "Fast ends", "סוף התענית", 4, true, "Nightfall 7.083°", main = true) { c, _ -> c.tzaisGeonim7Point083Degrees },
        Def("chametzEatMga", "Eat chametz until MGA", "סוף זמן אכילת חמץ: מג״א", 4, false, "Erev Pesach, Magen Avraham 72 min", main = true) { c, _ -> c.sofZmanAchilasChametzMGA72Minutes },
        Def("chametzEatGra", "Eat chametz until GRA", "סוף זמן אכילת חמץ: גר״א", 4, false, "Erev Pesach, Gra", main = true) { c, _ -> c.sofZmanAchilasChametzGRA },
        Def("chametzBurnMga", "Burn chametz until MGA", "סוף זמן ביעור חמץ: מג״א", 4, false, "Erev Pesach, Magen Avraham 72 min", main = true) { c, _ -> c.sofZmanBiurChametzMGA72Minutes },
        Def("chametzBurnGra", "Burn chametz until GRA", "סוף זמן ביעור חמץ: גר״א", 4, false, "Erev Pesach, Gra", main = true) { c, _ -> c.sofZmanBiurChametzGRA },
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
    fun hebrewNames(prefs: Prefs) = when (prefs.zmNames) { 1 -> true; 2 -> false; else -> prefs.hebrewText >= 1 }

    fun name(prefs: Prefs, d: Def) = if (hebrewNames(prefs)) d.he else d.en

    /**
     * All zmanim to show for [date], in time order inside each group. Special entries (candles, havdalah, fast,
     * chametz) only on their days. Hidden ones (Settings → Zmanim → Times shown) are left out unless [all].
     */
    fun forDay(prefs: Prefs, date: LocalDate, all: Boolean = false): List<Item> {
        val c = calendar(prefs, date)
        val j = JewishCalendar(date).apply { inIsrael = prefs.inIsrael }
        val tomorrow = JewishCalendar(date.plusDays(1)).apply { inIsrael = prefs.inIsrael }
        val hidden = prefs.zmHidden
        val he = hebrewNames(prefs)
        val out = mutableListOf<Item>()
        fun add(d: Def, t: Instant?, label: String = if (he) d.he else d.en) {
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
            if (j.isAssurBemelacha) add(d, havdalah(c, prefs), if (he) "הדלקת נרות (נאך צאת)" else "Candle lighting (after nightfall)")
            else add(d, runCatching { c.candleLighting }.getOrNull())
        } else if (j.isAssurBemelacha) {
            val d = byId.getValue("havdalah")
            val label = if (j.dayOfWeek == 7) (if (he) "מוצאי שבת" else "Shabbos ends") else (if (he) "מוצאי יום טוב" else "Yom Tov ends")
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
        return DateTimeFormatter.ofPattern(pat, Locale.US).format(shown)
    }

    // ---- Bundled places (offline). Coordinates to 4 decimals; no elevation (set it in Settings if wanted). ----

    val REGIONS = listOf("USA & Canada", "Israel", "Europe", "Other")
    val REGIONS_HE = listOf("אמעריקע און קאנאדע", "ארץ ישראל", "אייראפע", "אנדערע")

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

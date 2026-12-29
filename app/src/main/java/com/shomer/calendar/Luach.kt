package com.shomer.calendar

import android.content.Context
import com.kosherjava.zmanim.ZmanimCalendar
import com.kosherjava.zmanim.hebrewcalendar.HebrewDateFormatter
import com.kosherjava.zmanim.hebrewcalendar.JewishCalendar
import com.kosherjava.zmanim.util.GeoLocation
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

/**
 * All Jewish-calendar text, from KosherJava (com.kosherjava:zmanim 3.0.0), HebrewDateFormatter.setHebrewFormat(true).
 * Settings → "Hebrew text" picks how much is in Hebrew letters:
 *  Every level: the Hebrew date (cell numbers, "כ׳ חשון תשפ״ז", month headers "חשון תשפ״ז"), parsha names
 *  ("וירא") and short markers (ר״ח). Gregorian dates stay English.
 *  More: also Yom Tov / Rosh Chodesh / special Shabbos names.
 *  Everything: also weekday names/headers and menus (see [Ui]). שבת פרשת is always Hebrew.
 */
class Luach(private val context: Context, private val prefs: Prefs) {
    private val en = HebrewDateFormatter()
    private val he = HebrewDateFormatter().apply { isHebrewFormat = true }
    /** Level 1+: holiday names in Hebrew. */
    private val names get() = prefs.language.rtl
    /** Level 2: everything, including weekdays and labels. */
    private val lang get() = prefs.language
    /** Formatter for holiday names. Dates, month names, years and parshiyos always use [he]. */
    private val fmt get() = if (names) he else en

    fun jc(date: LocalDate): JewishCalendar = JewishCalendar(date).apply { inIsrael = prefs.inIsrael }

    // ---- Month grid ----

    /** Weekday header row, Sunday first. */
    fun weekdayLabels(): List<String> =
        when (lang) {
            AppLanguage.ENGLISH -> listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")
            AppLanguage.HEBREW -> listOf("א׳", "ב׳", "ג׳", "ד׳", "ה׳", "ו׳", "שבת")
            AppLanguage.YIDDISH -> listOf("זון", "מאן", "דינ", "מיט", "דאנ", "פריי", "שבת")
        }

    /** Big number in a day cell, always Hebrew letters: כ״ז (geresh dropped on single letters). */
    fun cellNumber(date: LocalDate): String {
        val day = jc(date).jewishDayOfMonth
        return if (names) he.formatHebrewNumber(day).replace("׳", "").replace("״", "") else day.toString()
    }

    /** Short text at the bottom of a cell (parsha on Shabbos, Yom Tov, Rosh Chodesh) or null. */
    fun cellMark(date: LocalDate): String? {
        val j = jc(date)
        if (prefs.showParsha && j.parshah != JewishCalendar.Parshah.NONE) return fmt.formatParshah(j)
        val yt = fmt.formatYomTov(j)
        if (yt.isNotEmpty()) return yt
        // Short cell markers for Jewish terms are always Hebrew letters, in every Hebrew-text level.
        if (j.isRoshChodesh) return if (names) "ר״ח" else "RC"
        return null
    }

    /**
     * Always-visible short Hebrew label for the month grid (fits a ~30dp cell): Yom Tov, Chol Hamoed,
     * fasts, Chanukah, Purim, Rosh Chodesh. Like ר״ח, these short markers are Hebrew letters in every
     * Hebrew-text level; the full name (in the chosen level) is in the footer and on the day screen.
     * Parsha names are NOT put in cells (they stay in the footer), so cells don't get crowded.
     */
    fun cellLabel(date: LocalDate): String? = shortLabel(jc(date))

    private fun shortLabel(j: JewishCalendar): String? {
        if (!names) {
            val label = when (j.yomTovIndex) {
                JewishCalendar.EREV_PESACH -> "E. Pes"
                JewishCalendar.PESACH -> "Pes"
                JewishCalendar.CHOL_HAMOED_PESACH, JewishCalendar.CHOL_HAMOED_SUCCOS -> "Ch.M."
                JewishCalendar.PESACH_SHENI -> "Pes 2"
                JewishCalendar.SHAVUOS -> "Shav"
                JewishCalendar.SEVENTEEN_OF_TAMMUZ, JewishCalendar.FAST_OF_GEDALYAH, JewishCalendar.TENTH_OF_TEVES, JewishCalendar.FAST_OF_ESTHER -> "Fast"
                JewishCalendar.TISHA_BEAV -> "9 Av"
                JewishCalendar.TU_BEAV -> "15 Av"
                JewishCalendar.EREV_ROSH_HASHANA -> "E. RH"
                JewishCalendar.ROSH_HASHANA -> "RH"
                JewishCalendar.EREV_YOM_KIPPUR -> "E. YK"
                JewishCalendar.YOM_KIPPUR -> "YK"
                JewishCalendar.SUCCOS -> "Suk"
                JewishCalendar.HOSHANA_RABBA -> "HR"
                JewishCalendar.SHEMINI_ATZERES -> "Sh A"
                JewishCalendar.SIMCHAS_TORAH -> "ST"
                JewishCalendar.CHANUKAH -> "Chan"
                JewishCalendar.TU_BESHVAT -> "Tu B"
                JewishCalendar.PURIM -> "Pur"
                JewishCalendar.SHUSHAN_PURIM -> "Sh P"
                JewishCalendar.PURIM_KATAN -> "PK"
                JewishCalendar.LAG_BAOMER -> "Lag"
                else -> null
            }
            return label ?: if (j.isRoshChodesh) "RC" else null
        }
        val label = when (j.yomTovIndex) {
            JewishCalendar.EREV_PESACH -> "ע״פ"
            JewishCalendar.PESACH -> "פסח"
            JewishCalendar.CHOL_HAMOED_PESACH -> "חוה״מ"
            JewishCalendar.PESACH_SHENI -> "פ״ש"
            JewishCalendar.SHAVUOS -> "שבועות"
            JewishCalendar.SEVENTEEN_OF_TAMMUZ -> "צום"
            JewishCalendar.TISHA_BEAV -> "ט׳ באב"
            JewishCalendar.TU_BEAV -> "ט״ו באב"
            JewishCalendar.EREV_ROSH_HASHANA -> "ער״ה"
            JewishCalendar.ROSH_HASHANA -> "ר״ה"
            JewishCalendar.FAST_OF_GEDALYAH -> "צום"
            JewishCalendar.EREV_YOM_KIPPUR -> "עיו״כ"
            JewishCalendar.YOM_KIPPUR -> "יו״כ"
            JewishCalendar.SUCCOS -> "סוכות"
            JewishCalendar.CHOL_HAMOED_SUCCOS -> "חוה״מ"
            JewishCalendar.HOSHANA_RABBA -> "הו״ר"
            JewishCalendar.SHEMINI_ATZERES -> "שמ״ע"
            JewishCalendar.SIMCHAS_TORAH -> "שמח״ת"
            JewishCalendar.CHANUKAH -> "חנוכה"
            JewishCalendar.TENTH_OF_TEVES -> "צום"
            JewishCalendar.TU_BESHVAT -> "ט״ו בש׳"
            JewishCalendar.FAST_OF_ESTHER -> "תענית"
            JewishCalendar.PURIM -> "פורים"
            JewishCalendar.SHUSHAN_PURIM -> "שושן"
            JewishCalendar.PURIM_KATAN -> "פ״ק"
            JewishCalendar.LAG_BAOMER -> "ל״ג"
            else -> null
        }
        return label ?: if (j.isRoshChodesh) "ר״ח" else null
    }

    fun isSpecialDay(date: LocalDate): Boolean { val j = jc(date); return j.isYomTov || j.isRoshChodesh }

    /** Header title for a page: Hebrew mode "חשון תשפ״ז" (always Hebrew letters); Gregorian mode "October 2026". */
    fun pageTitle(first: LocalDate, hebrewPage: Boolean): String =
        if (hebrewPage) monthName(first) else gregMonth(YearMonth.from(first), long = true)

    /** Header right side: the other calendar's months covered by the page. */
    fun pageSubtitle(first: LocalDate, len: Int, hebrewPage: Boolean): String {
        val last = first.plusDays((len - 1).toLong())
        return if (hebrewPage) {
            val a = YearMonth.from(first); val b = YearMonth.from(last)
            when {
                a == b -> gregMonth(a, long = false) + " " + a.year
                a.year == b.year -> shortMonth(a) + "–" + shortMonth(b) + " " + b.year
                else -> shortMonth(a) + " " + a.year + "–" + shortMonth(b) + " " + b.year
            }
        } else {
            val a = jc(first); val b = jc(last)
            val am = fmt.formatMonth(a); val bm = fmt.formatMonth(b)
            if (am == bm) "$am ${year(b.jewishYear)}" else "$am–$bm ${year(b.jewishYear)}"
        }
    }

    /** Hebrew-date pieces (day, month, year) are always Hebrew letters, in every Hebrew-text level. */
    fun monthName(date: LocalDate): String { val j = jc(date); return fmt.formatMonth(j) + " " + year(j.jewishYear) }

    private fun year(y: Int) = if (names) he.formatHebrewNumber(y % 1000) else y.toString()
    private val gregMonthsHe = listOf("ינואר", "פברואר", "מרץ", "אפריל", "מאי", "יוני", "יולי", "אוגוסט", "ספטמבר", "אוקטובר", "נובמבר", "דצמבר")
    private val gregMonthsYi = listOf("יאנואר", "פעברואר", "מערץ", "אפריל", "מאי", "יוני", "יולי", "אויגוסט", "סעפטעמבער", "אקטאבער", "נאוועמבער", "דעצעמבער")
    private val gregMonthsShortHe = listOf("ינו׳", "פבר׳", "מרץ", "אפר׳", "מאי", "יוני", "יולי", "אוג׳", "ספט׳", "אוק׳", "נוב׳", "דצמ׳")
    private val gregMonthsShortYi = listOf("יאנ׳", "פעב׳", "מערץ", "אפר׳", "מאי", "יוני", "יולי", "אויג׳", "סעפ׳", "אקט׳", "נאוו׳", "דעצ׳")
    private fun shortMonth(m: YearMonth) = monthText(m, false)
    private fun monthText(m: YearMonth, long: Boolean) = when (lang) {
        AppLanguage.ENGLISH -> m.month.getDisplayName(if (long) TextStyle.FULL else TextStyle.SHORT, Locale.US)
        AppLanguage.HEBREW -> (if (long) gregMonthsHe else gregMonthsShortHe)[m.monthValue - 1]
        AppLanguage.YIDDISH -> (if (long) gregMonthsYi else gregMonthsShortYi)[m.monthValue - 1]
    }

    private fun gregMonth(m: YearMonth, long: Boolean) = monthText(m, long) + if (long) " " + m.year else ""
    fun gregHeader(m: YearMonth, long: Boolean) = monthText(m, long) + " " + m.year

    // ---- Status line / day detail ----

    fun weekdayName(date: LocalDate): String {
        val i = date.dayOfWeek.value % 7 // Sunday = 0
        // Plain English below Everything; Hebrew day names in Everything. "Shabbos" kept for Saturday.
        return when (lang) {
            AppLanguage.ENGLISH -> listOf("Sunday", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Shabbos")[i]
            AppLanguage.HEBREW -> listOf("יום ראשון", "יום שני", "יום שלישי", "יום רביעי", "יום חמישי", "יום שישי", "שבת")[i]
            AppLanguage.YIDDISH -> listOf("זונטאג", "מאנטאג", "דינסטאג", "מיטוואך", "דאנערשטאג", "פרייטאג", "שבת")[i]
        }
    }

    /** Main line: שבת פרשת, a holiday, ר״ח, ערב שבת, or the weekday. Items joined in reading order. */
    fun dayTitle(date: LocalDate): String = join(dayTitleParts(date))

    /** The separate items of [dayTitle] (the day screen shows one per line). */
    fun dayTitleParts(date: LocalDate): List<String> {
        val j = jc(date)
        val parts = mutableListOf<String>()
        if (j.parshah != JewishCalendar.Parshah.NONE && prefs.showParsha) {
            parts += (if (names) "שבת פרשת " else "Shabbos Parshas ") + fmt.formatParshah(j)
        }
        val yt = fmt.formatYomTov(j)
        if (yt.isNotEmpty()) parts += yt
        // The month name is a Hebrew-date piece, so it is Hebrew even in Less: "Rosh Chodesh חשון".
        if (j.isRoshChodesh) parts += if (names) "ר״ח " + he.formatRoshChodesh(j).removePrefix("ראש חודש").trim() else en.formatRoshChodesh(j)
        val special = if (j.specialShabbos != JewishCalendar.Parshah.NONE) fmt.formatSpecialParshah(j) else ""
        if (special.isNotEmpty()) parts += special
        if (parts.isEmpty()) {
            parts += if (j.dayOfWeek == 6 && !j.isErevYomTov) { if (names) "ערב שבת" else "Erev Shabbos" } else weekdayName(date)
        }
        return parts.distinct()
    }

    /** Second line: "כ׳ חשון תשפ״ז · Sat Oct 31" (Hebrew on the reading side). */
    fun daySubtitle(date: LocalDate): String = mixed(fullHebrewDate(date), gregShort(date))

    /**
     * Joins a Hebrew and an English part. Hebrew first in right-to-left mode or Everything (the line then
     * reads right-to-left from the right edge); English first in left-to-right mode.
     */
    fun mixed(hebrew: String, english: String): String =
        if (lang.rtl) join(listOf(hebrew, english)) else join(listOf(english, hebrew))

    /**
     * Joins items (Hebrew, English or mixed) into one line. The line follows its FIRST item's language
     * (first strong character): the first item is plain text, the separator carries a matching direction
     * mark (RLM after Hebrew, LRM after English), and every later item is wrapped in a first-strong
     * isolate (FSI…PDI) so its own words keep their order. "שבת פרשת בשלח · Tu B'Shvat · שירה" reads
     * right-to-left with the items in order; an English-first line reads left-to-right.
     */
    fun join(items: List<String>): String {
        if (items.isEmpty()) return ""
        if (items.size == 1) return items[0]
        val mark = if (startsHebrew(items[0])) "\u200F" else "\u200E"
        return items[0] + items.drop(1).joinToString("") { " $mark·$mark \u2068$it\u2069" }
    }

    private fun startsHebrew(s: String): Boolean {
        for (c in s) {
            if (c in '\u0590'..'\u05FF') return true
            if (Character.isLetter(c)) return false
        }
        return false
    }


    /** Calendar facts use one language; only the underlying date determines which facts apply. */
    fun fullHebrewDate(date: LocalDate): String {
        val j = jc(date)
        val day = if (names) he.formatHebrewNumber(j.jewishDayOfMonth) else j.jewishDayOfMonth.toString()
        return "$day ${fmt.formatMonth(j)} ${year(j.jewishYear)}"
    }
    fun gregMonthDay(date: LocalDate): String {
        val m = shortMonth(YearMonth.from(date))
        return if (names) "${date.dayOfMonth} $m" else "$m ${date.dayOfMonth}"
    }
    fun gregShort(date: LocalDate): String {
        val weekday = if (lang == AppLanguage.ENGLISH) date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.US)
            else weekdayLabels()[date.dayOfWeek.value % 7]
        return "$weekday ${gregMonthDay(date)}"
    }
    fun gregLong(date: LocalDate): String = gregShort(date) + if (names) " ${date.year}" else ", ${date.year}"

    private val learning by lazy { LearningSchedules(context) }
    private val ashkenazi = mapOf(
        "Berachot" to "Berachos", "Shabbat" to "Shabbos", "Yevamot" to "Yevamos",
        "Ketubot" to "Kesubos", "Makkot" to "Makkos", "Shevuot" to "Shevuos",
        "Menachot" to "Menachos", "Bechorot" to "Bechoros", "Keritot" to "Kerisos",
        "Midot" to "Middos", "Taanit" to "Taanis", "Tamid" to "Tamid"
    )
    private fun learningName(r: LearningReading): String = if (names) {
        val side = when (r.side) { 'a' -> " ע״א"; 'b' -> " ע״ב"; else -> "" }
        "${r.hebrew} ${he.formatHebrewNumber(r.page)}$side"
    } else {
        "${ashkenazi[r.tractate] ?: r.tractate} ${r.page}${r.side ?: ""}"
    }
    fun dayFacts(date: LocalDate): List<Pair<String, String>> {
        val j = jc(date)
        val out = mutableListOf<Pair<String, String>>()
        if (j.dayOfOmer > 0) out += prefs.text(R.string.l_omer) to fmt.formatOmer(j)
        if (prefs.showDaf) {
            val daf = learning.daf(date)?.let(::learningName)
                ?: runCatching { j.dafYomiBavli?.let { fmt.formatDafYomiBavli(it) } }.getOrNull()
            if (daf != null) out += prefs.text(R.string.l_daf_yomi) to daf
        }
        if (prefs.showAmud) learning.amud(date)?.let { out += prefs.text(R.string.l_amud_yomi_dirshu) to learningName(it) }
        return out
    }

    /** Festival rules do not override a chosen location. Preserve the old defaults only when no location is saved. */
    internal fun nightfallPlace(): Place = when (prefs.nightfallLocation) {
        NightfallLocation.BROOKLYN -> BROOKLYN_NIGHTFALL
        NightfallLocation.JERUSALEM -> JERUSALEM_NIGHTFALL
        NightfallLocation.ZMANIM_PLACE -> prefs.chosenZmanimPlace
            ?: if (prefs.inIsrael) JERUSALEM_NIGHTFALL else BROOKLYN_NIGHTFALL
    }

    /** "Today" for the grid. With the nightfall option, after nightfall (tzeis, 8.5°) it is already tomorrow's Hebrew date. */
    fun today(instant: Instant = Instant.now()): LocalDate {
        if (!prefs.nightfall) return instant.atZone(ZoneId.systemDefault()).toLocalDate()
        val place = nightfallPlace()
        val zone = place.zone()
        return dateAtNightfall(instant, zone) { date ->
            runCatching {
                val geo = GeoLocation(place.name, place.lat, place.lon, 0.0, zone)
                ZmanimCalendar(geo).apply { setLocalDate(date) }.tzaisGeonim8Point5Degrees
            }.getOrNull()
        }
    }
}

private val BROOKLYN_NIGHTFALL = Place("Brooklyn", 40.634, -73.996, "America/New_York")
private val JERUSALEM_NIGHTFALL = Place("Jerusalem", 31.7683, 35.2137, "Asia/Jerusalem")

package com.shomer.calendar

import android.content.Context
import android.content.SharedPreferences
import android.content.res.Configuration

/** All user settings in one place. Defaults suit a Yiddish-speaking user in the US. */
class Prefs(private val context: Context) {
    private val sp: SharedPreferences = context.getSharedPreferences("yc_prefs", Context.MODE_PRIVATE)

    var inIsrael: Boolean
        get() = sp.getBoolean("in_israel", false)
        set(v) = sp.edit().putBoolean("in_israel", v).apply()

    var language: AppLanguage
        get() = AppLanguage.entries.firstOrNull { it.tag == sp.getString("app_language", null) }
            ?: if (sp.getInt("hebrew_text", 0) == 2) AppLanguage.YIDDISH else AppLanguage.ENGLISH
        set(v) = sp.edit().putString("app_language", v.tag).apply()

    private var localized: Pair<AppLanguage, Context>? = null
    fun text(id: Int, vararg args: Any): String {
        val lang = language
        val ctx = localized?.takeIf { it.first == lang }?.second ?: Ui.localized(context, lang).also {
            localized = lang to it
        }
        return if (args.isEmpty()) ctx.resources.getString(id) else ctx.resources.getString(id, *args)
    }

    var showDaf: Boolean
        get() = sp.getBoolean("show_daf", true)
        set(v) = sp.edit().putBoolean("show_daf", v).apply()
    var showAmud: Boolean
        get() = sp.getBoolean("show_amud", true)
        set(v) = sp.edit().putBoolean("show_amud", v).apply()

    var showParsha: Boolean
        get() = sp.getBoolean("show_parsha", true)
        set(v) = sp.edit().putBoolean("show_parsha", v).apply()

    /** true = one page per Hebrew month, false = per Gregorian month. */
    var hebrewMonths: Boolean
        get() = sp.getBoolean("hebrew_months", true)
        set(v) = sp.edit().putBoolean("hebrew_months", v).apply()

    /**
     * Switch calendar system without changing language or direction.
     */
    fun applyHebrewMonths(on: Boolean) {
        hebrewMonths = on
    }

    /** Hebrew date (and "today") changes at nightfall instead of midnight (internal tzeis; see Luach.today). */
    var nightfall: Boolean
        get() = sp.getBoolean("nightfall", true)
        set(v) = sp.edit().putBoolean("nightfall", v).apply()

    internal var nightfallLocation: NightfallLocation
        get() = NightfallLocation.entries.firstOrNull { it.name == sp.getString("nightfall_location", null) }
            ?: NightfallLocation.ZMANIM_PLACE
        set(v) = sp.edit().putString("nightfall_location", v.name).apply()

    /** Month-grid direction: true (default) = right-to-left (Sunday on the right, titles on the right); false = left-to-right. */
    var rtlGrid: Boolean
        get() = sp.getBoolean("rtl_grid", true)
        set(v) = sp.edit().putBoolean("rtl_grid", v).apply()

    /**
     * [THEME_SYSTEM] (default), [THEME_LIGHT] or [THEME_DARK]. Versions before there was a "Follow
     * system" kept 0 = Dark or 1 = Light in "theme" and stored Dark by themselves, so only a Light
     * found there was somebody's choice.
     */
    var theme: Int
        get() = when {
            sp.contains("theme_choice") -> sp.getInt("theme_choice", THEME_SYSTEM).coerceIn(THEME_SYSTEM, THEME_DARK)
            sp.getBoolean("shomer_modern_applied", false) && sp.getInt("theme", 0) == 1 -> THEME_LIGHT
            else -> THEME_SYSTEM
        }
        set(v) = sp.edit().putInt("theme_choice", v).apply()

    /** Whether to draw in the light look now. [context] is the screen, whose configuration says what the phone is set to. */
    fun isLight(context: Context): Boolean = when (theme) {
        THEME_LIGHT -> true
        THEME_DARK -> false
        else -> context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK != Configuration.UI_MODE_NIGHT_YES
    }

    /** Calendar id to save to; default is local only. Automatic (-1) must be chosen explicitly. */
    var saveCalendarId: Long
        get() = sp.getLong("save_cal", -2L)
        set(v) = sp.edit().putLong("save_cal", v).apply()

    /** Event ids this app created in the phone calendar (only those may be deleted here). */
    var ownEventIds: Set<String>
        get() = sp.getStringSet("own_ids", emptySet()) ?: emptySet()
        set(v) = sp.edit().putStringSet("own_ids", v).apply()

    // ---- Zmanim (Settings → Zmanim) ----

    /** Show the Zmanim row on the day screen. */
    var zmShow: Boolean
        get() = sp.getBoolean("zm_show", true)
        set(v) = sp.edit().putBoolean("zm_show", v).apply()

    /** 0 = city from the list, 1 = typed coordinates, 2 = the phone's GPS. */
    var zmSource: Int
        get() = sp.getInt("zm_source", 0)
        set(v) = sp.edit().putInt("zm_source", v).apply()

    /** The saved city, coordinates or last GPS fix; null before selection or if the saved fields are invalid. */
    internal val chosenZmanimPlace: Place?
        get() {
            val lat = sp.getString("zm_lat", null)?.toDoubleOrNull()?.takeIf { it in -90.0..90.0 } ?: return null
            val lon = sp.getString("zm_lon", null)?.toDoubleOrNull()?.takeIf { it in -180.0..180.0 } ?: return null
            val tz = sp.getString("zm_tz", null) ?: return null
            if (runCatching { java.time.ZoneId.of(tz) }.isFailure) return null
            return Place(
                sp.getString("zm_name", "") ?: "",
                lat, lon, tz,
            )
        }

    /** Place for zmanim. Until one is chosen: Jerusalem when In Israel is on, else Brooklyn (Boro Park). */
    var zmPlace: Place
        get() = chosenZmanimPlace ?: if (inIsrael) Zmanim.DEFAULT_IL else Zmanim.DEFAULT_US
        set(v) = sp.edit().putString("zm_name", v.name).putString("zm_lat", v.lat.toString())
            .putString("zm_lon", v.lon.toString()).putString("zm_tz", v.tz).apply()

    /** Meters above sea level; 0 = none (sea-level sunrise/sunset). */
    var zmElevation: Double
        get() = sp.getFloat("zm_elev", 0f).toDouble()
        set(v) = sp.edit().putFloat("zm_elev", v.toFloat()).apply()

    /** Candle lighting, minutes before sunset. */
    var zmCandle: Int
        get() = sp.getInt("zm_candle", 18)
        set(v) = sp.edit().putInt("zm_candle", v).apply()

    /** Havdalah / Shabbos ends: 0 = nightfall 8.5°, otherwise minutes after sunset. */
    var zmHavdalah: Int
        get() = sp.getInt("zm_havdalah", 0)
        set(v) = sp.edit().putInt("zm_havdalah", v).apply()

    var zmShowPlace: Boolean
        get() = sp.getBoolean("zm_show_place", true)
        set(v) = sp.edit().putBoolean("zm_show_place", v).apply()

    /** false = one list by time; true = grouped (dawn, morning, afternoon, evening, Shabbos/Yom Tov). */
    var zmGrouped: Boolean
        get() = sp.getBoolean("zm_grouped", false)
        set(v) = sp.edit().putBoolean("zm_grouped", v).apply()

    var zmSeconds: Boolean
        get() = sp.getBoolean("zm_seconds", false)
        set(v) = sp.edit().putBoolean("zm_seconds", v).apply()

    var zm24h: Boolean
        get() = sp.getBoolean("zm_24h", false)
        set(v) = sp.edit().putBoolean("zm_24h", v).apply()

    /** Ids of zmanim the user turned off (Zmanim.Def.id). Empty = all shown. */
    var zmHidden: Set<String>
        get() = sp.getStringSet("zm_hidden", emptySet())?.toSet() ?: emptySet()
        set(v) = sp.edit().putStringSet("zm_hidden", HashSet(v)).apply()

    /** Bumped on every settings change so open screens know to redraw. */
    var revision: Int
        get() = sp.getInt("rev", 0)
        set(v) = sp.edit().putInt("rev", v).apply()

    fun bump() { revision = revision + 1 }

    companion object {
        const val THEME_SYSTEM = 0
        const val THEME_LIGHT = 1
        const val THEME_DARK = 2
    }
}

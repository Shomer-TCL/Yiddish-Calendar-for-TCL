package com.shomer.calendar

import android.content.Context
import android.content.Intent
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30], qualifiers = "w240dp-h320dp-port-mdpi")
class ThreeLanguagesTest {
    private val ctx: Context get() = ApplicationProvider.getApplicationContext()
    private val date = LocalDate.of(2026,12,29)
    @Before fun reset() { ctx.getSharedPreferences("yc_prefs", Context.MODE_PRIVATE).edit().clear().commit() }
    private fun visible(v: View): List<String> = when (v) {
        is TextView -> listOf(v.text.toString())
        is ViewGroup -> (0 until v.childCount).flatMap { visible(v.getChildAt(it)) }
        else -> emptyList()
    }

    @Test fun distinctLanguageResourcesAndLegacyMigration() {
        val stored = ctx.getSharedPreferences("yc_prefs", Context.MODE_PRIVATE)
        val p = Prefs(ctx)
        for (old in 0..2) {
            stored.edit().remove("app_language").putInt("hebrew_text", old).commit()
            assertEquals(if (old == 2) AppLanguage.YIDDISH else AppLanguage.ENGLISH, p.language)
        }
        val settings = listOf("Settings", "הגדרות", "איינשטעלונגען")
        val save = listOf("Save", "שמור", "Save")
        for (lang in AppLanguage.entries) {
            p.language = lang
            assertEquals(lang, Prefs(ctx).language)
            assertEquals(settings[lang.ordinal], p.text(R.string.settings))
            assertEquals(save[lang.ordinal], p.text(R.string.sk_save))
            assertTrue(p.text(R.string.l_1_d_days, 12).contains("12"))
            assertEquals(lang.rtl, Zmanim.hebrewNames(p))
        }
    }

    @Test fun actualLearningAssignmentsAndIndependentSwitchesInAllLanguages() {
        val p = Prefs(ctx)
        val l = Luach(ctx,p)
        for (lang in AppLanguage.entries) {
            p.language = lang
            val facts = l.dayFacts(date).toMap()
            val daf = facts.getValue(p.text(R.string.l_daf_yomi))
            val amud = facts.getValue(p.text(R.string.l_amud_yomi_dirshu))
            if (lang == AppLanguage.ENGLISH) {
                assertEquals("Temurah 9", daf); assertEquals("Sukkah 37b", amud)
                assertEquals("Sukkah 38a", l.dayFacts(date.plusDays(1)).toMap()[p.text(R.string.l_amud_yomi_dirshu)])
            } else {
                assertTrue(daf.startsWith("תמורה ")); assertTrue(amud.startsWith("סוכה ")); assertTrue(amud.endsWith("ע״ב"))
                assertTrue(l.dayFacts(date.plusDays(1)).toMap().getValue(p.text(R.string.l_amud_yomi_dirshu)).endsWith("ע״א"))
            }
            assertFalse(l.dayFacts(LocalDate.of(2023,10,15)).toMap().containsKey(p.text(R.string.l_amud_yomi_dirshu)))
            p.showDaf = false
            assertFalse(l.dayFacts(date).toMap().containsKey(p.text(R.string.l_daf_yomi)))
            assertTrue(l.dayFacts(date).toMap().containsKey(p.text(R.string.l_amud_yomi_dirshu)))
            p.showDaf = true; p.showAmud = false
            assertTrue(l.dayFacts(date).toMap().containsKey(p.text(R.string.l_daf_yomi)))
            assertFalse(l.dayFacts(date).toMap().containsKey(p.text(R.string.l_amud_yomi_dirshu)))
            p.showAmud = true
        }
    }

    @Test fun everyScreenOwnLanguageAndThemesAndLearningRows() {
        val p = Prefs(ctx)
        for (lang in AppLanguage.entries) for (theme in listOf(Prefs.THEME_LIGHT, Prefs.THEME_DARK)) {
            p.language = lang; p.theme = theme
            val d = Robolectric.buildActivity(DayActivity::class.java,
                Intent(ctx, DayActivity::class.java).putExtra(DayActivity.EXTRA_DATE,date.toEpochDay())).setup().get()
            val all = visible(d.window.decorView)
            assertTrue(all.any { it.startsWith(p.text(R.string.l_daf_yomi) + ":") })
            assertTrue(all.any { it.startsWith(p.text(R.string.l_amud_yomi_dirshu) + ":") })
            assertEquals(if (lang.rtl) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR, d.window.decorView.layoutDirection)
            assertEquals(View.LAYOUT_DIRECTION_LTR, d.findViewById<View>(R.id.softBar).layoutDirection)
            val settings = Robolectric.buildActivity(SettingsActivity::class.java).setup().get()
            assertTrue(visible(settings.window.decorView).contains(p.text(R.string.l_language)))
            val help = Robolectric.buildActivity(HelpActivity::class.java).setup().get()
            assertTrue(visible(help.window.decorView).contains(p.text(R.string.l_help)))
            if (lang.rtl) assertFalse(visible(help.window.decorView).contains("Open the selected day"))
            val form = Robolectric.buildActivity(EditEventActivity::class.java).setup().get()
            assertEquals(p.text(R.string.sk_save), form.findViewById<TextView>(R.id.skLeft).text.toString())
        }
    }
    @Test fun duplicateSoftEditorAdmissionIsBlockedUntilReturning() {
        val ctl = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = ctl.get()
        activity.onRightSoft()
        activity.onRightSoft()
        assertEquals(EditEventActivity::class.java.name, shadowOf(activity).nextStartedActivity.component!!.className)
        // A late release may arrive at the month activity after onPause cleared its soft-key state.
        ctl.pause()
        activity.onRightSoft()
        assertNull(shadowOf(activity).nextStartedActivity)
        ctl.resume()
        activity.onRightSoft()
        assertEquals(EditEventActivity::class.java.name, shadowOf(activity).nextStartedActivity.component!!.className)
    }
}

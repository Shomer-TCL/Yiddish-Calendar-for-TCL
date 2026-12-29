package com.shomer.calendar

import android.content.Context
import android.content.res.Configuration
import java.util.Locale

/** App language is independent of the system locale and calendar grid direction. */
enum class AppLanguage(val tag: String, val display: String, val rtl: Boolean) {
    ENGLISH("en-US", "English", false),
    HEBREW("he", "עברית", true),
    YIDDISH("yi", "אידיש", true);

    val locale: Locale get() = Locale.forLanguageTag(tag)
}

object Ui {
    fun localized(context: Context, lang: AppLanguage): Context = context.createConfigurationContext(
        Configuration(context.resources.configuration).apply { setLocale(lang.locale) }
    )
}

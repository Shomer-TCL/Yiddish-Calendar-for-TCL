package com.shomer.calendar

import android.app.Application
import android.content.Context
import android.content.SharedPreferences

class CalendarApp : Application() {
    // Held here: SharedPreferences keeps its listeners only weakly.
    private val zmanimChanged = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (ZmanimProvider.affects(key)) ZmanimProvider.notifyChanged(this)
    }

    override fun onCreate() {
        super.onCreate()
        // TCL's soft-key strip (MenuBar) is kept out of every window: built for that phone only.
        TclMenuBar.install(this)
        // The launcher's home card follows Settings → Zmanim: tell it when any of those settings change.
        getSharedPreferences("yc_prefs", Context.MODE_PRIVATE).registerOnSharedPreferenceChangeListener(zmanimChanged)
    }
}

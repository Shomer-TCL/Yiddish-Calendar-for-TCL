package com.shomer.calendar

import android.app.Application

class CalendarApp : Application() {
    override fun onCreate() {
        super.onCreate()
        // TCL's soft-key strip (MenuBar) is kept out of every window: built for that phone only.
        TclMenuBar.install(this)
    }
}

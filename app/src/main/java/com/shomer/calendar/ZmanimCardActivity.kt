package com.shomer.calendar

import android.content.Intent

/**
 * The zmanim opened by the launcher's zmanim card (action com.shomer.calendar.action.ZMANIM).
 * It lives in a task of its own, once: the card never stacks a second zmanim screen on an open calendar,
 * one Back goes home, and the calendar's icon still opens the calendar.
 */
class ZmanimCardActivity : ZmanimActivity() {
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        startOver(intent)
    }
}

package com.shomer.calendar.dpad

import org.junit.Assert.assertEquals
import org.junit.Test

class RowPressTest {
    private val key = RowPress.Key(23, 1, 100L)
    private val none = RowPress.Action.NONE
    private val click = RowPress.Action.CLICK
    private val hold = RowPress.Action.HOLD

    @Test fun anotherCenterAliasDeviceOrOriginalDownTimeCannotActOnArmedRow() {
        val press = RowPress()
        press.down(key, 0, cancelled = false, supportsHold = true)
        for (other in listOf(key.copy(code = 66), key.copy(deviceId = 2), key.copy(downTime = 110L))) {
            assertEquals(none, press.up(other, cancelled = false))
            assertEquals(none, press.down(other, 1, cancelled = false, supportsHold = true))
        }
        assertEquals(click, press.up(key, cancelled = false))
        assertEquals(none, press.up(key, cancelled = false))
    }

    @Test fun aMatchingHoldRunsOnceAndNeverAlsoClicks() {
        val press = RowPress()
        press.down(key, 0, cancelled = false, supportsHold = true)
        assertEquals(hold, press.down(key, 1, cancelled = false, supportsHold = true))
        assertEquals(none, press.down(key, 2, cancelled = false, supportsHold = true))
        assertEquals(none, press.up(key, cancelled = false))
    }

    @Test fun cancellingOrLosingFocusRequiresAFreshDown() {
        val press = RowPress()
        press.down(key, 0, cancelled = false, supportsHold = true)
        assertEquals(none, press.up(key, cancelled = true))
        assertEquals(none, press.up(key, cancelled = false))
        press.down(key, 0, cancelled = false, supportsHold = true)
        press.clear()
        assertEquals(none, press.down(key, 1, cancelled = false, supportsHold = true))
        assertEquals(none, press.up(key, cancelled = false))
        val new = key.copy(downTime = 300L)
        press.down(new, 0, cancelled = false, supportsHold = false)
        assertEquals(none, press.down(new, 1, cancelled = false, supportsHold = false))
        assertEquals(click, press.up(new, cancelled = false))
    }
}

package com.shomer.calendar.dpad

/** A row may act only for the physical key press that armed that row. */
internal class RowPress {
    data class Key(val code: Int, val deviceId: Int, val downTime: Long)
    enum class Action { NONE, CLICK, HOLD }

    private var active: Key? = null
    private var held = false

    fun clear() {
        active = null
        held = false
    }

    fun down(key: Key, repeat: Int, cancelled: Boolean, supportsHold: Boolean): Action {
        if (cancelled) {
            if (active == key) clear()
        } else if (repeat == 0) {
            active = key
            held = false
        } else if (active == key && !held && supportsHold) {
            held = true
            return Action.HOLD
        }
        return Action.NONE
    }

    fun up(key: Key, cancelled: Boolean): Action {
        if (active != key) return Action.NONE
        val click = !held && !cancelled
        clear()
        return if (click) Action.CLICK else Action.NONE
    }
}

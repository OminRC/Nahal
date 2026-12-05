package com.ominrc.scrlock.data

/**
 * In-memory mirror of the active lock session, kept in sync by
 * [com.ominrc.scrlock.service.LockForegroundService]. The accessibility
 * service reads this on every window-change event, so it must stay a plain
 * volatile field rather than a suspend/DataStore read — that latency would
 * let a blocked app stay on screen for a noticeable moment.
 */
object LockStateHolder {
    @Volatile
    var activeSession: LockSession? = null

    @Volatile
    var emergencyScreenOpen: Boolean = false

    fun isLocked(): Boolean {
        val session = activeSession ?: return false
        return !session.isFinished()
    }
}

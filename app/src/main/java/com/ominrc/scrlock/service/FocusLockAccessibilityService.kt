package com.ominrc.scrlock.service

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.view.accessibility.AccessibilityEvent
import com.ominrc.scrlock.data.LockStateHolder
import com.ominrc.scrlock.ui.MainActivity
import com.ominrc.scrlock.util.AllowedAppsUtil

/**
 * While a lock session is active, every time the foreground window
 * changes to a package that is not the phone app, the SMS app, or this
 * app itself, we immediately bring [MainActivity] back to the front —
 * which, per its own lock-aware start logic, re-shows the tree lock
 * screen rather than the setup screen. This is what makes the lock real
 * even though the system Home/Recents buttons can't be disabled outright
 * without a device-owner-level setup.
 */
class FocusLockAccessibilityService : AccessibilityService() {

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        if (event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        if (!LockStateHolder.isLocked()) return
        if (LockStateHolder.emergencyScreenOpen) return

        val packageName = event.packageName?.toString() ?: return
        if (AllowedAppsUtil.isAllowed(this, packageName)) return

        bringLockScreenToFront()
    }

    private fun bringLockScreenToFront() {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                Intent.FLAG_ACTIVITY_NO_ANIMATION
        }
        startActivity(intent)
    }

    override fun onInterrupt() = Unit
}

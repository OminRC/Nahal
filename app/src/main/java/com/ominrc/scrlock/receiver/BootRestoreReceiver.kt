package com.ominrc.scrlock.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.ominrc.scrlock.ScrLockApp
import com.ominrc.scrlock.service.LockForegroundService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * A reboot must never be a free bypass: if a lock session was still
 * running when the phone went down, this brings the foreground service
 * (and with it, the accessibility redirect) straight back up.
 */
class BootRestoreReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return

        val pendingResult = goAsync()
        val app = context.applicationContext as ScrLockApp
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val session = app.preferences.currentLockSession()
                if (session != null && !session.isFinished()) {
                    LockForegroundService.start(context)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}

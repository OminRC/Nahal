package com.ominrc.scrlock.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import android.widget.Toast
import com.ominrc.scrlock.R
import com.ominrc.scrlock.ScrLockApp
import com.ominrc.scrlock.data.LockStateHolder
import com.ominrc.scrlock.unlock.EmergencyUnlockManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Only relevant while a trusted-contact unlock request is pending; every
 * other incoming SMS is ignored and left for the user's normal SMS app to
 * handle as usual (this receiver never calls abortBroadcast).
 */
class SmsUnlockReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return
        if (!LockStateHolder.isLocked()) return

        val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent)
        if (messages.isNullOrEmpty()) return

        val sender = messages.first().originatingAddress ?: return
        val body = messages.joinToString(separator = "") { it.messageBody ?: "" }

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val app = context.applicationContext as ScrLockApp
                val manager = EmergencyUnlockManager(app)
                val confirmed = manager.tryConfirmFromIncomingSms(sender, body)
                if (confirmed) {
                    val contactName = app.preferences.currentTrustedContact()?.name ?: sender
                    android.os.Handler(android.os.Looper.getMainLooper()).post {
                        Toast.makeText(
                            context,
                            context.getString(R.string.sms_unlock_confirmed_toast, contactName),
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}

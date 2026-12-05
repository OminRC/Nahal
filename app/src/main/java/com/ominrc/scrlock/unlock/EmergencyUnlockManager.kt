package com.ominrc.scrlock.unlock

import android.content.Context
import android.telephony.SmsManager
import com.ominrc.scrlock.ScrLockApp
import com.ominrc.scrlock.data.LockStateHolder
import com.ominrc.scrlock.service.LockForegroundService
import com.ominrc.scrlock.util.HashUtil
import kotlin.random.Random

/**
 * Both emergency-unlock paths live here:
 *
 * 1. Trusted contact — an SMS with a random code goes out over the carrier
 *    network (no internet involved) to a number the user picked while
 *    setting up the lock. Only a reply from that same number containing
 *    that code unlocks the phone, so a second person is genuinely in the
 *    loop, not just a self-serve code the user could read on screen.
 * 2. Personal PIN — a deliberately slower fallback, gated by a mandatory
 *    waiting period, for when the trusted contact cannot be reached.
 */
class EmergencyUnlockManager(private val context: Context) {

    private val app get() = context.applicationContext as ScrLockApp
    private val prefs get() = app.preferences

    companion object {
        const val SMS_CHALLENGE_VALID_MINUTES = 10
        const val PIN_CONFIRM_DELAY_SECONDS = 30
    }

    suspend fun sendTrustedContactChallenge(): Boolean {
        val contact = prefs.currentTrustedContact() ?: return false
        val code = Random.nextInt(100_000, 999_999).toString()
        val now = System.currentTimeMillis()
        val expiry = now + SMS_CHALLENGE_VALID_MINUTES * 60_000L

        val message = context.getString(com.ominrc.scrlock.R.string.sms_unlock_request_body, code.toInt())
        runCatching {
            val smsManager = context.getSystemService(SmsManager::class.java)
                ?: SmsManager.getDefault()
            smsManager.sendTextMessage(contact.phone, null, message, null, null)
        }.onFailure { return false }

        prefs.savePendingSmsChallenge(code = code, sentAt = now, expiry = expiry)
        return true
    }

    suspend fun cancelTrustedContactChallenge() {
        prefs.clearPendingSmsChallenge()
    }

    /** Called by [com.ominrc.scrlock.receiver.SmsUnlockReceiver] for every inbound SMS. */
    suspend fun tryConfirmFromIncomingSms(fromNumber: String, body: String): Boolean {
        val contact = prefs.currentTrustedContact() ?: return false
        val pending = prefs.currentPendingSmsChallenge() ?: return false

        if (pending.isExpired()) {
            prefs.clearPendingSmsChallenge()
            return false
        }
        if (!phoneNumbersMatch(fromNumber, contact.phone)) return false
        if (!body.contains(pending.code)) return false

        prefs.clearPendingSmsChallenge()
        unlockNow()
        return true
    }

    suspend fun setupPin(pin: String) {
        val salt = HashUtil.randomSalt()
        val hash = HashUtil.hash(pin, salt)
        prefs.savePin(hash, salt)
    }

    suspend fun verifyPin(pin: String): Boolean {
        val (hash, salt) = prefs.pinHashAndSalt() ?: return false
        return HashUtil.matches(pin, salt, hash)
    }

    suspend fun unlockNow() {
        prefs.clearLock()
        prefs.clearPendingSmsChallenge()
        LockStateHolder.activeSession = null
        LockStateHolder.emergencyScreenOpen = false
        LockForegroundService.stop(context)
    }

    /** Compares only the trailing digits so "+98912..." and "0912..." are treated as the same number. */
    private fun phoneNumbersMatch(a: String, b: String): Boolean {
        val digitsA = a.filter { it.isDigit() }
        val digitsB = b.filter { it.isDigit() }
        if (digitsA.isEmpty() || digitsB.isEmpty()) return false
        val tailLength = minOf(10, digitsA.length, digitsB.length)
        return digitsA.takeLast(tailLength) == digitsB.takeLast(tailLength)
    }
}

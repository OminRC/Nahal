package com.ominrc.scrlock.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "scr_lock_prefs")

/**
 * Single source of truth, persisted with DataStore, for everything the lock
 * needs to survive process death / reboot: session timing, the trusted
 * contact, the personal PIN hash, and the pending SMS-unlock challenge.
 */
class LockPreferences(private val context: Context) {

    private object Keys {
        val LOCK_START = longPreferencesKey("lock_start_millis")
        val LOCK_END = longPreferencesKey("lock_end_millis")
        val LAST_DURATION_MINUTES = intPreferencesKey("last_duration_minutes")

        val CONTACT_NAME = stringPreferencesKey("trusted_contact_name")
        val CONTACT_PHONE = stringPreferencesKey("trusted_contact_phone")

        val PIN_HASH = stringPreferencesKey("pin_hash")
        val PIN_SALT = stringPreferencesKey("pin_salt")

        val PENDING_CODE = stringPreferencesKey("pending_sms_code")
        val PENDING_EXPIRY = longPreferencesKey("pending_sms_expiry_millis")
        val PENDING_SENT_AT = longPreferencesKey("pending_sms_sent_at_millis")

        val COMPLETED_SESSIONS = intPreferencesKey("completed_sessions")
        val SETUP_DONE_ONCE = booleanPreferencesKey("setup_done_once")
    }

    val lockState: Flow<LockSession?> = context.dataStore.data.map { prefs ->
        val start = prefs[Keys.LOCK_START] ?: return@map null
        val end = prefs[Keys.LOCK_END] ?: return@map null
        if (end <= start) null else LockSession(start, end)
    }

    suspend fun currentLockSession(): LockSession? = lockState.first()

    suspend fun startLock(durationMinutes: Int) {
        val start = System.currentTimeMillis()
        val end = start + durationMinutes * 60_000L
        context.dataStore.edit { prefs ->
            prefs[Keys.LOCK_START] = start
            prefs[Keys.LOCK_END] = end
            prefs[Keys.LAST_DURATION_MINUTES] = durationMinutes
        }
    }

    suspend fun clearLock() {
        context.dataStore.edit { prefs ->
            prefs.remove(Keys.LOCK_START)
            prefs.remove(Keys.LOCK_END)
            prefs.remove(Keys.PENDING_CODE)
            prefs.remove(Keys.PENDING_EXPIRY)
            prefs.remove(Keys.PENDING_SENT_AT)
            val previous = prefs[Keys.COMPLETED_SESSIONS] ?: 0
            prefs[Keys.COMPLETED_SESSIONS] = previous + 1
        }
    }

    suspend fun lastDurationMinutes(): Int =
        context.dataStore.data.first()[Keys.LAST_DURATION_MINUTES] ?: 50

    suspend fun completedSessions(): Int =
        context.dataStore.data.first()[Keys.COMPLETED_SESSIONS] ?: 0

    val trustedContact: Flow<TrustedContact?> = context.dataStore.data.map { prefs ->
        val name = prefs[Keys.CONTACT_NAME]
        val phone = prefs[Keys.CONTACT_PHONE]
        if (name.isNullOrBlank() || phone.isNullOrBlank()) null else TrustedContact(name, phone)
    }

    suspend fun saveTrustedContact(name: String, phone: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.CONTACT_NAME] = name
            prefs[Keys.CONTACT_PHONE] = phone
        }
    }

    suspend fun currentTrustedContact(): TrustedContact? = trustedContact.first()

    suspend fun savePin(hash: String, salt: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.PIN_HASH] = hash
            prefs[Keys.PIN_SALT] = salt
        }
    }

    suspend fun pinHashAndSalt(): Pair<String, String>? {
        val prefs = context.dataStore.data.first()
        val hash = prefs[Keys.PIN_HASH] ?: return null
        val salt = prefs[Keys.PIN_SALT] ?: return null
        return hash to salt
    }

    suspend fun savePendingSmsChallenge(code: String, sentAt: Long, expiry: Long) {
        context.dataStore.edit { prefs ->
            prefs[Keys.PENDING_CODE] = code
            prefs[Keys.PENDING_SENT_AT] = sentAt
            prefs[Keys.PENDING_EXPIRY] = expiry
        }
    }

    suspend fun clearPendingSmsChallenge() {
        context.dataStore.edit { prefs ->
            prefs.remove(Keys.PENDING_CODE)
            prefs.remove(Keys.PENDING_SENT_AT)
            prefs.remove(Keys.PENDING_EXPIRY)
        }
    }

    val pendingSmsChallenge: Flow<PendingSmsChallenge?> = context.dataStore.data.map { prefs ->
        val code = prefs[Keys.PENDING_CODE] ?: return@map null
        val sentAt = prefs[Keys.PENDING_SENT_AT] ?: return@map null
        val expiry = prefs[Keys.PENDING_EXPIRY] ?: return@map null
        PendingSmsChallenge(code, sentAt, expiry)
    }

    suspend fun currentPendingSmsChallenge(): PendingSmsChallenge? = pendingSmsChallenge.first()

    suspend fun markSetupDoneOnce() {
        context.dataStore.edit { prefs -> prefs[Keys.SETUP_DONE_ONCE] = true }
    }

    suspend fun isSetupDoneOnce(): Boolean =
        context.dataStore.data.first()[Keys.SETUP_DONE_ONCE] ?: false
}

data class LockSession(val startMillis: Long, val endMillis: Long) {
    fun progress(nowMillis: Long = System.currentTimeMillis()): Float {
        val total = (endMillis - startMillis).toFloat()
        if (total <= 0f) return 1f
        val elapsed = (nowMillis - startMillis).toFloat()
        return (elapsed / total).coerceIn(0f, 1f)
    }

    fun remainingMillis(nowMillis: Long = System.currentTimeMillis()): Long =
        (endMillis - nowMillis).coerceAtLeast(0L)

    fun isFinished(nowMillis: Long = System.currentTimeMillis()): Boolean = nowMillis >= endMillis
}

data class TrustedContact(val name: String, val phone: String)

data class PendingSmsChallenge(val code: String, val sentAtMillis: Long, val expiryMillis: Long) {
    fun isExpired(nowMillis: Long = System.currentTimeMillis()): Boolean = nowMillis >= expiryMillis
    fun remainingMillis(nowMillis: Long = System.currentTimeMillis()): Long =
        (expiryMillis - nowMillis).coerceAtLeast(0L)
}

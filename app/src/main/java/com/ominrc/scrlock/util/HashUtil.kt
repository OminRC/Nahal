package com.ominrc.scrlock.util

import java.security.MessageDigest
import java.security.SecureRandom

/**
 * Salted SHA-256 for the personal emergency PIN. This app only needs to
 * stop a quick glance from recovering the PIN from local storage — it is
 * not guarding a financial secret — so a salted digest is proportionate;
 * no extra crypto dependency is pulled in for it.
 */
object HashUtil {

    fun randomSalt(): String {
        val bytes = ByteArray(16)
        SecureRandom().nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun hash(value: String, salt: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        digest.update(salt.toByteArray(Charsets.UTF_8))
        val bytes = digest.digest(value.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun matches(value: String, salt: String, expectedHash: String): Boolean =
        hash(value, salt) == expectedHash
}

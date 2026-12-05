package com.ominrc.scrlock.util

import android.content.Context
import android.provider.Telephony
import android.telecom.TelecomManager

/**
 * Resolves which packages stay reachable while the lock is active: this
 * app itself, the system's default phone app, and the system's default
 * SMS app. Notifications are not a "package" the user switches into, so
 * they are left untouched by design — the lock never needs to fight the
 * status bar or notification shade.
 */
object AllowedAppsUtil {

    private const val SELF_PACKAGE = "com.ominrc.scrlock"

    /** Common system-UI packages that must never be treated as "the user escaped". */
    private val SYSTEM_PACKAGES = setOf(
        "com.android.systemui",
        "android",
    )

    fun allowedPackages(context: Context): Set<String> {
        val result = mutableSetOf(SELF_PACKAGE)
        result.addAll(SYSTEM_PACKAGES)

        val telecomManager = context.getSystemService(Context.TELECOM_SERVICE) as? TelecomManager
        telecomManager?.defaultDialerPackage?.let { result.add(it) }

        Telephony.Sms.getDefaultSmsPackage(context)?.let { result.add(it) }

        return result
    }

    fun isAllowed(context: Context, packageName: String?): Boolean {
        if (packageName.isNullOrBlank()) return true
        return packageName in allowedPackages(context)
    }
}

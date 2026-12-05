package com.ominrc.scrlock.util

import android.Manifest
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import android.text.TextUtils
import androidx.core.content.ContextCompat
import com.ominrc.scrlock.receiver.AppDeviceAdminReceiver
import com.ominrc.scrlock.service.FocusLockAccessibilityService

object PermissionsUtil {

    fun isAccessibilityServiceEnabled(context: Context): Boolean {
        val expected = ComponentName(context, FocusLockAccessibilityService::class.java).flattenToString()
        val enabledServices = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false

        val splitter = TextUtils.SimpleStringSplitter(':')
        splitter.setString(enabledServices)
        for (component in splitter) {
            if (component.equals(expected, ignoreCase = true)) return true
        }
        return false
    }

    fun isDeviceAdminActive(context: Context): Boolean {
        val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
        val admin = ComponentName(context, AppDeviceAdminReceiver::class.java)
        return dpm.isAdminActive(admin)
    }

    fun hasSmsPermissions(context: Context): Boolean {
        val send = ContextCompat.checkSelfPermission(context, Manifest.permission.SEND_SMS)
        val receive = ContextCompat.checkSelfPermission(context, Manifest.permission.RECEIVE_SMS)
        return send == PackageManager.PERMISSION_GRANTED && receive == PackageManager.PERMISSION_GRANTED
    }

    fun hasNotificationPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun allPermissionsGranted(context: Context): Boolean =
        isAccessibilityServiceEnabled(context) &&
            isDeviceAdminActive(context) &&
            hasSmsPermissions(context) &&
            hasNotificationPermission(context)

    fun deviceAdminComponent(context: Context): ComponentName =
        ComponentName(context, AppDeviceAdminReceiver::class.java)
}

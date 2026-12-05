package com.ominrc.scrlock.receiver

import android.app.admin.DeviceAdminReceiver

/**
 * Being an active device administrator does not give this app any
 * special control over the phone beyond what [app/src/main/res/xml/device_admin.xml]
 * declares. Its real purpose here is friction: Android requires the user
 * to actively deactivate an admin app (Settings → Security → Device admin
 * apps) before it can be uninstalled, which is exactly the "not a single
 * accidental tap" barrier a focus lock should have.
 */
class AppDeviceAdminReceiver : DeviceAdminReceiver()

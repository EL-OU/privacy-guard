package com.privacyguard.app.admin

import android.app.admin.DeviceAdminReceiver
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context

/** Only does anything once the owner provisions the app with `adb shell dpm set-device-owner`. */
class PrivacyGuardAdminReceiver : DeviceAdminReceiver()

enum class PolicyResult { APPLIED, REJECTED, NOT_DEVICE_OWNER }

/**
 * Policy-based permission control. Ordinary apps can never revoke another app's permissions;
 * a Device Owner can, through the official DevicePolicyManager API. The result is always read
 * back from the system so the UI never claims a change that did not happen.
 */
class DeviceOwnerController(private val context: Context) {
    private val dpm = context.getSystemService(DevicePolicyManager::class.java)
    private val admin = ComponentName(context, PrivacyGuardAdminReceiver::class.java)

    val isDeviceOwner: Boolean get() = runCatching { dpm.isDeviceOwnerApp(context.packageName) }.getOrDefault(false)

    fun grantState(packageName: String, permission: String): Int =
        if (!isDeviceOwner) DevicePolicyManager.PERMISSION_GRANT_STATE_DEFAULT
        else runCatching { dpm.getPermissionGrantState(admin, packageName, permission) }
            .getOrDefault(DevicePolicyManager.PERMISSION_GRANT_STATE_DEFAULT)

    fun deny(packageName: String, permission: String): PolicyResult =
        apply(packageName, permission, DevicePolicyManager.PERMISSION_GRANT_STATE_DENIED)

    /** Returns control of the permission to the user. */
    fun reset(packageName: String, permission: String): PolicyResult =
        apply(packageName, permission, DevicePolicyManager.PERMISSION_GRANT_STATE_DEFAULT)

    private fun apply(packageName: String, permission: String, state: Int): PolicyResult {
        if (!isDeviceOwner) return PolicyResult.NOT_DEVICE_OWNER
        val accepted = try {
            dpm.setPermissionGrantState(admin, packageName, permission, state)
        } catch (_: Exception) {
            false
        }
        return if (accepted && grantState(packageName, permission) == state) PolicyResult.APPLIED else PolicyResult.REJECTED
    }

    /** Relinquish Device Owner status (cannot be undone without adb). */
    fun clearDeviceOwner() {
        if (isDeviceOwner) {
            @Suppress("DEPRECATION")
            runCatching { dpm.clearDeviceOwnerApp(context.packageName) }
        }
    }
}

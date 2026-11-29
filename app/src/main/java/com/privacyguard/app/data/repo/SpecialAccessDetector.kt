package com.privacyguard.app.data.repo

import android.Manifest
import android.accessibilityservice.AccessibilityServiceInfo
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.VpnService
import android.os.PowerManager
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import androidx.core.app.NotificationManagerCompat

/** Holders of special access, read once per scan through public APIs only. */
data class SpecialAccessSnapshot(
    val accessibility: Set<String>,
    val notificationListeners: Set<String>,
    val deviceAdmins: Set<String>,
    val vpnProviders: Set<String>,
)

class SpecialAccessDetector(private val context: Context) {

    private val power = context.getSystemService(PowerManager::class.java)

    fun snapshot(): SpecialAccessSnapshot = SpecialAccessSnapshot(
        accessibility = enabledAccessibilityPackages(),
        notificationListeners = runCatching { NotificationManagerCompat.getEnabledListenerPackages(context) }
            .getOrDefault(emptySet()),
        deviceAdmins = runCatching {
            context.getSystemService(DevicePolicyManager::class.java)
                .activeAdmins.orEmpty().map { it.packageName }.toSet()
        }.getOrDefault(emptySet()),
        vpnProviders = runCatching {
            context.packageManager.queryIntentServices(Intent(VpnService.SERVICE_INTERFACE), 0)
                .filter { it.serviceInfo.permission == Manifest.permission.BIND_VPN_SERVICE }
                .map { it.serviceInfo.packageName }
                .toSet()
        }.getOrDefault(emptySet()),
    )

    fun isIgnoringBatteryOptimizations(packageName: String): Boolean =
        runCatching { power.isIgnoringBatteryOptimizations(packageName) }.getOrDefault(false)

    private fun enabledAccessibilityPackages(): Set<String> {
        val result = mutableSetOf<String>()
        runCatching {
            context.getSystemService(AccessibilityManager::class.java)
                .getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
                .mapNotNullTo(result) { it.resolveInfo?.serviceInfo?.packageName }
        }
        // Public secure setting; also covers services enabled while accessibility is paused.
        runCatching {
            Settings.Secure.getString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
                ?.split(':')
                ?.mapNotNull { ComponentName.unflattenFromString(it)?.packageName }
                ?.let(result::addAll)
        }
        return result
    }
}

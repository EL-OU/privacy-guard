package com.privacyguard.app.ui.util

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.text.format.DateFormat
import android.text.format.Formatter
import java.util.Date

/** Official system settings screens. The user always makes the final change there. */
object SystemIntents {
    private fun pkgUri(pkg: String) = Uri.fromParts("package", pkg, null)

    fun appDetails(pkg: String) = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pkgUri(pkg))
    fun uninstall(pkg: String) = Intent(Intent.ACTION_DELETE, pkgUri(pkg))
    fun usageAccess() = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)
    fun accessibility() = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
    fun notificationListeners() = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
    fun security() = Intent(Settings.ACTION_SECURITY_SETTINGS)
    fun vpnSettings() = Intent(Settings.ACTION_VPN_SETTINGS)
    fun privacy() = Intent(Settings.ACTION_PRIVACY_SETTINGS)
    fun location() = Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)
    fun appNotifications(pkg: String) =
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, pkg)
    fun allFilesAccess(pkg: String) =
        Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:$pkg"))
    fun overlay(pkg: String) = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$pkg"))
    fun unknownSources(pkg: String) = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:$pkg"))
    fun batteryOptimization() = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
}

/** Starts a settings screen, falling back to the general settings page if the OEM removed it. */
fun Context.openSafely(intent: Intent, fallback: Intent? = Intent(Settings.ACTION_SETTINGS)): Boolean {
    val i = Intent(intent).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    return try {
        startActivity(i); true
    } catch (_: ActivityNotFoundException) {
        if (fallback != null) runCatching { startActivity(Intent(fallback).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        false
    } catch (_: SecurityException) {
        false
    }
}

fun Context.formatDateTime(ts: Long): String {
    if (ts <= 0) return "—"
    val d = Date(ts)
    return DateFormat.getMediumDateFormat(this).format(d) + " " + DateFormat.getTimeFormat(this).format(d)
}

fun Context.formatDate(ts: Long): String = if (ts <= 0) "—" else DateFormat.getMediumDateFormat(this).format(Date(ts))

fun Context.formatBytes(bytes: Long): String = Formatter.formatShortFileSize(this, bytes)

fun formatDuration(ms: Long): String {
    val minutes = ms / 60_000
    return if (minutes < 60) "${minutes}m" else "${minutes / 60}h ${minutes % 60}m"
}

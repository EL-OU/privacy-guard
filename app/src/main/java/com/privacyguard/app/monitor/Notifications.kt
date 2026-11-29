package com.privacyguard.app.monitor

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.privacyguard.app.R
import com.privacyguard.app.domain.PermissionCatalog
import com.privacyguard.app.ui.MainActivity

object Notifications {
    const val CHANNEL_FIREWALL = "firewall"
    const val CHANNEL_ALERTS = "privacy_alerts"
    const val ID_FIREWALL = 1001
    private const val ID_REVOKED = 1002

    fun createChannels(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_FIREWALL, context.getString(R.string.channel_firewall), NotificationManager.IMPORTANCE_LOW)
                .apply { description = context.getString(R.string.channel_firewall_desc); setShowBadge(false) },
        )
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_ALERTS, context.getString(R.string.channel_alerts), NotificationManager.IMPORTANCE_DEFAULT)
                .apply { description = context.getString(R.string.channel_alerts_desc) },
        )
    }

    fun openAppIntent(context: Context, packageName: String? = null, requestCode: Int = 0): PendingIntent {
        val intent = Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        if (packageName != null) intent.putExtra(MainActivity.EXTRA_PACKAGE, packageName)
        return PendingIntent.getActivity(
            context, requestCode, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }

    fun permissionChange(context: Context, packageName: String, label: String, permissions: List<String>) {
        val names = permissions.joinToString(", ") { PermissionCatalog.shortName(it) }
        post(
            context, packageName.hashCode(),
            NotificationCompat.Builder(context, CHANNEL_ALERTS)
                .setSmallIcon(R.drawable.ic_shield)
                .setContentTitle(context.getString(R.string.alert_permission_title, label))
                .setContentText(context.getString(R.string.alert_permission_text, names))
                .setStyle(NotificationCompat.BigTextStyle().bigText(context.getString(R.string.alert_permission_text, names)))
                .setContentIntent(openAppIntent(context, packageName, packageName.hashCode()))
                .setAutoCancel(true)
                .build(),
        )
    }

    fun riskyInstall(context: Context, packageName: String, label: String, score: Int) {
        post(
            context, packageName.hashCode() + 7,
            NotificationCompat.Builder(context, CHANNEL_ALERTS)
                .setSmallIcon(R.drawable.ic_shield)
                .setContentTitle(context.getString(R.string.alert_install_title, label))
                .setContentText(context.getString(R.string.alert_install_text, score))
                .setContentIntent(openAppIntent(context, packageName, packageName.hashCode() + 7))
                .setAutoCancel(true)
                .build(),
        )
    }

    fun firewallRevoked(context: Context) {
        post(
            context, ID_REVOKED,
            NotificationCompat.Builder(context, CHANNEL_ALERTS)
                .setSmallIcon(R.drawable.ic_shield)
                .setContentTitle(context.getString(R.string.alert_firewall_revoked_title))
                .setContentText(context.getString(R.string.alert_firewall_revoked_text))
                .setStyle(NotificationCompat.BigTextStyle().bigText(context.getString(R.string.alert_firewall_revoked_text)))
                .setContentIntent(openAppIntent(context))
                .setAutoCancel(true)
                .build(),
        )
    }

    private fun post(context: Context, id: Int, notification: android.app.Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return
        try {
            NotificationManagerCompat.from(context).notify(id, notification)
        } catch (_: SecurityException) {
        }
    }
}

package com.privacyguard.app.monitor

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap
import com.privacyguard.app.R
import com.privacyguard.app.data.db.AlertEntry
import com.privacyguard.app.ui.MainActivity

object Notifications {
    const val CHANNEL_FIREWALL = "firewall"
    const val CHANNEL_ALERTS = "privacy_alerts"
    const val ID_FIREWALL = 1001
    private const val ALERT_ID_BASE = 2000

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

    /** Opens the app; optionally on an app's privacy report or on a named screen. */
    fun openAppIntent(context: Context, packageName: String? = null, route: String? = null, requestCode: Int = 0): PendingIntent {
        val intent = Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        if (packageName != null) intent.putExtra(MainActivity.EXTRA_PACKAGE, packageName)
        if (route != null) intent.putExtra(MainActivity.EXTRA_ROUTE, route)
        return PendingIntent.getActivity(
            context, requestCode, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }

    fun wardrionAvatar(context: Context): Bitmap? =
        runCatching { ContextCompat.getDrawable(context, R.drawable.wardrion_avatar)?.toBitmap(192, 192) }.getOrNull()

    fun showAlert(context: Context, alert: AlertEntry) {
        val id = ALERT_ID_BASE + (alert.id % 100_000).toInt()
        val title = AlertText.title(context, alert)
        val body = AlertText.body(context, alert)
        val target = if (alert.packageName != null && alert.type != AlertEntry.FIREWALL_STOPPED) {
            openAppIntent(context, packageName = alert.packageName, requestCode = id)
        } else {
            openAppIntent(context, route = MainActivity.ROUTE_ALERTS, requestCode = id)
        }
        post(
            context, id,
            NotificationCompat.Builder(context, CHANNEL_ALERTS)
                .setSmallIcon(R.drawable.ic_stat_wardrion)
                .setLargeIcon(wardrionAvatar(context))
                .setColor(ContextCompat.getColor(context, R.color.teal_500))
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setSubText(context.getString(R.string.app_name))
                .setPriority(if (alert.severity == AlertEntry.DANGER) NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_DEFAULT)
                .setContentIntent(target)
                .setAutoCancel(true)
                .build(),
        )
    }

    private fun post(context: Context, id: Int, notification: Notification) {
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

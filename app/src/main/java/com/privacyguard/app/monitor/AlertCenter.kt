package com.privacyguard.app.monitor

import android.content.Context
import com.privacyguard.app.R
import com.privacyguard.app.data.db.AlertDao
import com.privacyguard.app.data.db.AlertEntry
import com.privacyguard.app.data.repo.SettingsRepository
import com.privacyguard.app.domain.PermissionCatalog
import com.privacyguard.app.domain.SpecialTokens
import kotlinx.coroutines.flow.Flow

/**
 * Wardrion's alerts: every alert is stored in the in-app inbox and, when alerts are enabled,
 * also shown as a system notification.
 */
class AlertCenter(
    private val context: Context,
    private val dao: AlertDao,
    private val settings: SettingsRepository,
) {
    val alerts: Flow<List<AlertEntry>> = dao.observe(200)
    val unreadCount: Flow<Int> = dao.observeUnread()

    suspend fun raise(alert: AlertEntry, postNotification: Boolean = true) {
        val id = dao.insert(alert)
        if (postNotification && settings.current.alertsEnabled) {
            Notifications.showAlert(context, alert.copy(id = id))
        }
    }

    suspend fun markAllRead() = dao.markAllRead()
    suspend fun clear() = dao.clear()
    suspend fun prune(before: Long) = dao.prune(before)
}

/** Localized text for an alert, shared by the inbox and notifications. */
object AlertText {
    fun title(c: Context, a: AlertEntry): String = when (a.type) {
        AlertEntry.PERMISSION_GAINED -> c.getString(R.string.alert_permission_title, a.label ?: a.packageName)
        AlertEntry.SPECIAL_ACCESS -> c.getString(R.string.alert_special_title, a.label ?: a.packageName)
        AlertEntry.RISKY_INSTALL -> c.getString(R.string.alert_install_title, a.label ?: a.packageName)
        AlertEntry.RISK_RISING -> c.getString(R.string.alert_risk_rising_title)
        AlertEntry.FIREWALL_STOPPED -> c.getString(R.string.alert_firewall_revoked_title)
        else -> c.getString(R.string.app_name)
    }

    fun body(c: Context, a: AlertEntry): String = when (a.type) {
        AlertEntry.PERMISSION_GAINED -> c.getString(
            R.string.alert_permission_text,
            a.detail.orEmpty().split(',').filter { it.isNotBlank() }.joinToString(", ") { PermissionCatalog.shortName(it) },
        )
        AlertEntry.SPECIAL_ACCESS -> c.getString(R.string.alert_special_text, c.getString(specialLabel(a.detail)))
        AlertEntry.RISKY_INSTALL -> c.getString(R.string.alert_install_text, a.detail?.toIntOrNull() ?: 0)
        AlertEntry.RISK_RISING -> {
            val parts = a.detail.orEmpty().split(',')
            c.getString(R.string.alert_risk_rising_text, parts.getOrNull(0)?.toIntOrNull() ?: 0, parts.getOrNull(1)?.toIntOrNull() ?: 0)
        }
        AlertEntry.FIREWALL_STOPPED -> c.getString(R.string.alert_firewall_revoked_text)
        else -> ""
    }

    private fun specialLabel(token: String?) = when (token) {
        SpecialTokens.ACCESSIBILITY -> R.string.sa_accessibility
        SpecialTokens.NOTIFICATION_LISTENER -> R.string.sa_notification_listener
        else -> R.string.sa_device_admin
    }
}

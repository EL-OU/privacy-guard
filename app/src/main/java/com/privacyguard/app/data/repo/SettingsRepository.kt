package com.privacyguard.app.data.repo

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ThemeMode { SYSTEM, DARK, LIGHT }

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val consentAccepted: Boolean = false,
    val firewallEnabled: Boolean = false,
    val firewallLogging: Boolean = true,
    val logRetentionDays: Int = 7,
    val alertsEnabled: Boolean = true,
    val scanIntervalHours: Int = 12,
    val includeSystemApps: Boolean = false,
    val vpnExplained: Boolean = false,
    val notificationsAsked: Boolean = false,
)

class SettingsRepository(context: Context) {
    private val prefs = context.getSharedPreferences("privacy_guard_settings", Context.MODE_PRIVATE)
    private val _state = MutableStateFlow(read())
    val state: StateFlow<AppSettings> = _state.asStateFlow()
    val current: AppSettings get() = _state.value

    @Synchronized
    fun update(transform: (AppSettings) -> AppSettings) {
        val next = transform(_state.value)
        write(next)
        _state.value = next
    }

    private fun read(): AppSettings {
        val d = AppSettings()
        return AppSettings(
            themeMode = runCatching { ThemeMode.valueOf(prefs.getString(K_THEME, d.themeMode.name)!!) }.getOrDefault(d.themeMode),
            consentAccepted = prefs.getBoolean(K_CONSENT, d.consentAccepted),
            firewallEnabled = prefs.getBoolean(K_FIREWALL, d.firewallEnabled),
            firewallLogging = prefs.getBoolean(K_FW_LOG, d.firewallLogging),
            logRetentionDays = prefs.getInt(K_RETENTION, d.logRetentionDays),
            alertsEnabled = prefs.getBoolean(K_ALERTS, d.alertsEnabled),
            scanIntervalHours = prefs.getInt(K_INTERVAL, d.scanIntervalHours),
            includeSystemApps = prefs.getBoolean(K_SYSTEM, d.includeSystemApps),
            vpnExplained = prefs.getBoolean(K_VPN_EXPLAINED, d.vpnExplained),
            notificationsAsked = prefs.getBoolean(K_NOTIF_ASKED, d.notificationsAsked),
        )
    }

    private fun write(s: AppSettings) {
        prefs.edit()
            .putString(K_THEME, s.themeMode.name)
            .putBoolean(K_CONSENT, s.consentAccepted)
            .putBoolean(K_FIREWALL, s.firewallEnabled)
            .putBoolean(K_FW_LOG, s.firewallLogging)
            .putInt(K_RETENTION, s.logRetentionDays)
            .putBoolean(K_ALERTS, s.alertsEnabled)
            .putInt(K_INTERVAL, s.scanIntervalHours)
            .putBoolean(K_SYSTEM, s.includeSystemApps)
            .putBoolean(K_VPN_EXPLAINED, s.vpnExplained)
            .putBoolean(K_NOTIF_ASKED, s.notificationsAsked)
            .apply()
    }

    private companion object {
        const val K_THEME = "theme"
        const val K_CONSENT = "consent"
        const val K_FIREWALL = "firewall_enabled"
        const val K_FW_LOG = "firewall_logging"
        const val K_RETENTION = "log_retention_days"
        const val K_ALERTS = "alerts"
        const val K_INTERVAL = "scan_interval_hours"
        const val K_SYSTEM = "include_system"
        const val K_VPN_EXPLAINED = "vpn_explained"
        const val K_NOTIF_ASKED = "notifications_asked"
    }
}

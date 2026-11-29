package com.privacyguard.app.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** Per-app firewall rule. A row exists only while at least one network is blocked. */
@Entity(tableName = "firewall_rules")
data class FirewallRule(
    @PrimaryKey val packageName: String,
    val blockWifi: Boolean,
    val blockMobile: Boolean,
    val updatedAt: Long = System.currentTimeMillis(),
) {
    val blocksAll get() = blockWifi && blockMobile
}

/** A connection attempt or DNS query that the firewall dropped. */
@Entity(tableName = "firewall_log", indices = [Index("timestamp")])
data class FirewallLogEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestamp: Long,
    val uid: Int,
    val packageName: String?,
    val protocol: Int,
    val destination: String,
    val destinationPort: Int,
    val dnsQuery: String?,
    val network: String,
)

@Entity(tableName = "audit_records", indices = [Index("timestamp")])
data class AuditRecord(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestamp: Long,
    val totalApps: Int,
    val deviceScore: Int,
    val lowCount: Int,
    val mediumCount: Int,
    val highCount: Int,
    val criticalCount: Int,
    val specialAccessCount: Int,
)

/** Last known granted permissions per package, used to detect changes. */
@Entity(tableName = "permission_snapshots")
data class PermissionSnapshot(
    @PrimaryKey val packageName: String,
    val label: String,
    val versionCode: Long,
    /** Newline-separated permission names. */
    val granted: String,
    val updatedAt: Long,
)

@Entity(tableName = "permission_changes", indices = [Index("timestamp")])
data class PermissionChange(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestamp: Long,
    val packageName: String,
    val label: String,
    val permission: String,
    val granted: Boolean,
    val sensitive: Boolean,
)

@Entity(tableName = "app_events", indices = [Index("timestamp")])
data class AppEvent(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestamp: Long,
    val packageName: String,
    val label: String,
    val type: String,
) {
    companion object {
        const val INSTALLED = "INSTALLED"
        const val UPDATED = "UPDATED"
        const val REMOVED = "REMOVED"
    }
}

/** In-app alert inbox. Text is rendered at display time so it follows the current language. */
@Entity(tableName = "alerts", indices = [Index("timestamp")])
data class AlertEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestamp: Long = System.currentTimeMillis(),
    val type: String,
    val packageName: String? = null,
    val label: String? = null,
    val detail: String? = null,
    val severity: String = WARN,
    val isRead: Boolean = false,
) {
    companion object {
        const val PERMISSION_GAINED = "PERMISSION_GAINED"
        const val SPECIAL_ACCESS = "SPECIAL_ACCESS"
        const val RISKY_INSTALL = "RISKY_INSTALL"
        const val RISK_RISING = "RISK_RISING"
        const val FIREWALL_STOPPED = "FIREWALL_STOPPED"
        const val INFO = "INFO"
        const val WARN = "WARN"
        const val DANGER = "DANGER"
    }
}

/** Trusted and excluded application lists. */
@Entity(tableName = "app_lists", primaryKeys = ["packageName", "listType"])
data class AppListEntry(
    val packageName: String,
    val listType: String,
    val addedAt: Long = System.currentTimeMillis(),
) {
    companion object {
        const val TRUSTED = "TRUSTED"
        const val EXCLUDED = "EXCLUDED"
    }
}

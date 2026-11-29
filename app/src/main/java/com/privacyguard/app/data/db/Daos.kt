package com.privacyguard.app.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface FirewallDao {
    @Query("SELECT * FROM firewall_rules")
    fun observeRules(): Flow<List<FirewallRule>>

    @Query("SELECT * FROM firewall_rules")
    suspend fun rules(): List<FirewallRule>

    @Upsert
    suspend fun upsert(rule: FirewallRule)

    @Upsert
    suspend fun upsertAll(rules: List<FirewallRule>)

    @Query("DELETE FROM firewall_rules WHERE packageName = :packageName")
    suspend fun deleteRule(packageName: String)

    @Query("DELETE FROM firewall_rules")
    suspend fun clearRules()

    @Insert
    suspend fun insertLogs(entries: List<FirewallLogEntry>)

    @Query("SELECT * FROM firewall_log ORDER BY timestamp DESC LIMIT :limit")
    fun observeLogs(limit: Int): Flow<List<FirewallLogEntry>>

    @Query("SELECT COUNT(*) FROM firewall_log WHERE timestamp >= :since")
    fun observeLogCountSince(since: Long): Flow<Int>

    @Query("DELETE FROM firewall_log")
    suspend fun clearLogs()

    @Query("DELETE FROM firewall_log WHERE timestamp < :before")
    suspend fun pruneLogs(before: Long)
}

@Dao
interface MonitorDao {
    @Insert
    suspend fun insertAudit(record: AuditRecord): Long

    @Query("SELECT * FROM audit_records ORDER BY timestamp DESC LIMIT :limit")
    fun observeAudits(limit: Int): Flow<List<AuditRecord>>

    @Query("SELECT * FROM audit_records ORDER BY timestamp DESC LIMIT 1")
    suspend fun latestAudit(): AuditRecord?

    @Query("SELECT * FROM permission_snapshots")
    suspend fun snapshots(): List<PermissionSnapshot>

    @Query("DELETE FROM permission_snapshots")
    suspend fun clearSnapshots()

    @Insert
    suspend fun insertSnapshots(items: List<PermissionSnapshot>)

    @Transaction
    suspend fun replaceSnapshots(items: List<PermissionSnapshot>) {
        clearSnapshots()
        insertSnapshots(items)
    }

    @Insert
    suspend fun insertChanges(items: List<PermissionChange>)

    @Query("SELECT * FROM permission_changes ORDER BY timestamp DESC LIMIT :limit")
    fun observeChanges(limit: Int): Flow<List<PermissionChange>>

    @Insert
    suspend fun insertEvents(items: List<AppEvent>)

    @Query("SELECT * FROM app_events ORDER BY timestamp DESC LIMIT :limit")
    fun observeEvents(limit: Int): Flow<List<AppEvent>>

    @Query("DELETE FROM audit_records WHERE timestamp < :before")
    suspend fun pruneAudits(before: Long)

    @Query("DELETE FROM permission_changes WHERE timestamp < :before")
    suspend fun pruneChanges(before: Long)

    @Query("DELETE FROM app_events WHERE timestamp < :before")
    suspend fun pruneEvents(before: Long)

    @Query("DELETE FROM audit_records")
    suspend fun clearAudits()

    @Query("DELETE FROM permission_changes")
    suspend fun clearChanges()

    @Query("DELETE FROM app_events")
    suspend fun clearEvents()
}

@Dao
interface AlertDao {
    @Insert
    suspend fun insert(alert: AlertEntry): Long

    @Query("SELECT * FROM alerts ORDER BY timestamp DESC LIMIT :limit")
    fun observe(limit: Int): Flow<List<AlertEntry>>

    @Query("SELECT COUNT(*) FROM alerts WHERE isRead = 0")
    fun observeUnread(): Flow<Int>

    @Query("UPDATE alerts SET isRead = 1 WHERE isRead = 0")
    suspend fun markAllRead()

    @Query("DELETE FROM alerts")
    suspend fun clear()

    @Query("DELETE FROM alerts WHERE timestamp < :before")
    suspend fun prune(before: Long)
}

@Dao
interface AppListDao {
    @Query("SELECT packageName FROM app_lists WHERE listType = :type")
    fun observePackages(type: String): Flow<List<String>>

    @Query("SELECT packageName FROM app_lists WHERE listType = :type")
    suspend fun packages(type: String): List<String>

    @Query("SELECT * FROM app_lists WHERE listType = :type ORDER BY addedAt DESC")
    fun observeEntries(type: String): Flow<List<AppListEntry>>

    @Upsert
    suspend fun add(entry: AppListEntry)

    @Query("DELETE FROM app_lists WHERE packageName = :packageName AND listType = :type")
    suspend fun remove(packageName: String, type: String)
}

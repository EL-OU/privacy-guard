package com.privacyguard.app.data.repo

import com.privacyguard.app.data.db.AppDatabase
import com.privacyguard.app.data.db.AppEvent
import com.privacyguard.app.data.db.AuditRecord
import com.privacyguard.app.data.db.PermissionChange
import com.privacyguard.app.data.db.PermissionSnapshot
import com.privacyguard.app.domain.AppReport
import com.privacyguard.app.domain.ChangeDetector
import com.privacyguard.app.domain.DiffResult
import com.privacyguard.app.domain.InstalledApp
import com.privacyguard.app.domain.PermissionCatalog
import com.privacyguard.app.domain.RiskEngine
import com.privacyguard.app.domain.RiskLevel
import com.privacyguard.app.domain.SnapshotData
import com.privacyguard.app.domain.SpecialTokens
import androidx.room.withTransaction

class MonitorRepository(private val db: AppDatabase) {
    private val dao = db.monitorDao()

    val audits = dao.observeAudits(200)
    val permissionChanges = dao.observeChanges(500)
    val appEvents = dao.observeEvents(500)

    /**
     * Compares the current scan with the stored snapshot, records install/update/removal events and
     * permission changes, then stores the new snapshot. The very first run only creates a baseline.
     */
    suspend fun detectChanges(apps: List<InstalledApp>): DiffResult {
        val now = System.currentTimeMillis()
        val previous = dao.snapshots().associate {
            it.packageName to SnapshotData(it.packageName, it.label, it.versionCode, it.granted.toPermissionSet())
        }
        val current = apps.map { SnapshotData(it.packageName, it.label, it.versionCode, it.grantedPermissions + SpecialTokens.of(it.special)) }
        val diff = if (previous.isEmpty()) DiffResult.EMPTY else ChangeDetector.diff(previous, current)

        db.withTransaction {
            if (!diff.isEmpty) {
                dao.insertEvents(
                    diff.installed.map { AppEvent(timestamp = now, packageName = it.packageName, label = it.label, type = AppEvent.INSTALLED) } +
                        diff.updated.map { AppEvent(timestamp = now, packageName = it.packageName, label = it.label, type = AppEvent.UPDATED) } +
                        diff.removed.map { AppEvent(timestamp = now, packageName = it.packageName, label = it.label, type = AppEvent.REMOVED) },
                )
                dao.insertChanges(diff.permissionChanges.map {
                    PermissionChange(
                        timestamp = now, packageName = it.packageName, label = it.label,
                        permission = it.permission, granted = it.granted,
                        sensitive = PermissionCatalog.isSensitive(it.permission),
                    )
                })
            }
            dao.replaceSnapshots(current.map {
                PermissionSnapshot(it.packageName, it.label, it.versionCode, it.granted.sorted().joinToString("\n"), now)
            })
        }
        return diff
    }

    suspend fun latestAudit(): AuditRecord? = dao.latestAudit()

    suspend fun recordAudit(reports: List<AppReport>): AuditRecord {
        val counts = reports.groupingBy { it.risk.level }.eachCount()
        val record = AuditRecord(
            timestamp = System.currentTimeMillis(),
            totalApps = reports.size,
            deviceScore = RiskEngine.deviceScore(reports.map { it.risk.score }),
            lowCount = counts[RiskLevel.LOW] ?: 0,
            mediumCount = counts[RiskLevel.MEDIUM] ?: 0,
            highCount = counts[RiskLevel.HIGH] ?: 0,
            criticalCount = counts[RiskLevel.CRITICAL] ?: 0,
            specialAccessCount = reports.count { it.app.special.activeCount > 0 },
        )
        return record.copy(id = dao.insertAudit(record))
    }

    suspend fun pruneHistory(before: Long) {
        dao.pruneAudits(before)
        dao.pruneChanges(before)
        dao.pruneEvents(before)
    }

    suspend fun clearHistory() {
        dao.clearAudits()
        dao.clearChanges()
        dao.clearEvents()
    }

    private fun String.toPermissionSet(): Set<String> =
        if (isEmpty()) emptySet() else split('\n').toSet()
}

package com.privacyguard.app.monitor

import android.content.Context
import com.privacyguard.app.AppContainer
import com.privacyguard.app.data.db.AlertEntry
import com.privacyguard.app.data.db.AuditRecord
import com.privacyguard.app.domain.AppReport
import com.privacyguard.app.domain.DiffResult
import com.privacyguard.app.domain.PermissionCatalog
import com.privacyguard.app.domain.RiskEngine
import com.privacyguard.app.domain.RiskLevel
import com.privacyguard.app.domain.SpecialTokens

data class AuditOutcome(val reports: List<AppReport>, val diff: DiffResult, val record: AuditRecord)

/** One complete local privacy audit, shared by the Privacy Scanner screen and the periodic worker. */
@Suppress("UNUSED_PARAMETER")
class AuditRunner(private val context: Context, private val c: AppContainer) {

    /**
     * @param notify post system notifications for new alerts (background runs). Alerts always go to
     *               the in-app inbox either way.
     */
    suspend fun run(notify: Boolean): AuditOutcome {
        val settings = c.settings.current
        val apps = c.appRepository.refresh()
        val trusted = c.appRepository.trustedNow()
        val excluded = c.appRepository.excludedNow()
        val previousAudit = c.monitorRepository.latestAudit()

        val diff = c.monitorRepository.detectChanges(apps)

        val reports = apps
            .filter { it.packageName !in excluded && (settings.includeSystemApps || !it.isSystem) }
            .map { AppReport(it, RiskEngine.assess(it), it.packageName in trusted, false) }
        val record = c.monitorRepository.recordAudit(reports)

        val quiet = { pkg: String -> pkg in trusted || pkg in excluded }

        // Newly granted sensitive permissions and newly enabled special access.
        diff.permissionChanges
            .filter { it.granted && PermissionCatalog.isSensitive(it.permission) && !quiet(it.packageName) }
            .groupBy { it.packageName }
            .forEach { (pkg, changes) ->
                val label = changes.first().label
                changes.filter { SpecialTokens.isToken(it.permission) }.forEach { ch ->
                    c.alerts.raise(
                        AlertEntry(type = AlertEntry.SPECIAL_ACCESS, packageName = pkg, label = label, detail = ch.permission, severity = AlertEntry.DANGER),
                        notify,
                    )
                }
                val perms = changes.filterNot { SpecialTokens.isToken(it.permission) }.map { it.permission }
                if (perms.isNotEmpty()) {
                    c.alerts.raise(
                        AlertEntry(type = AlertEntry.PERMISSION_GAINED, packageName = pkg, label = label, detail = perms.joinToString(","), severity = AlertEntry.WARN),
                        notify,
                    )
                }
            }

        // Risky new apps.
        diff.installed.forEach { installed ->
            val app = apps.firstOrNull { it.packageName == installed.packageName } ?: return@forEach
            if (quiet(app.packageName)) return@forEach
            val risk = RiskEngine.assess(app)
            if (risk.level >= RiskLevel.HIGH) {
                c.alerts.raise(
                    AlertEntry(
                        type = AlertEntry.RISKY_INSTALL, packageName = app.packageName, label = app.label, detail = risk.score.toString(),
                        severity = if (risk.level == RiskLevel.CRITICAL) AlertEntry.DANGER else AlertEntry.WARN,
                    ),
                    notify,
                )
            }
        }

        // More high/critical apps than at the previous audit.
        val nowRisky = record.highCount + record.criticalCount
        val before = previousAudit?.let { it.highCount + it.criticalCount }
        if (before != null && nowRisky > before) {
            c.alerts.raise(AlertEntry(type = AlertEntry.RISK_RISING, detail = "$nowRisky,$before", severity = AlertEntry.WARN), notify)
        }

        val dayMs = 24L * 60 * 60 * 1000
        val now = System.currentTimeMillis()
        c.firewallRepository.pruneLogs(now - settings.logRetentionDays * dayMs)
        c.monitorRepository.pruneHistory(now - HISTORY_RETENTION_DAYS * dayMs)
        c.alerts.prune(now - HISTORY_RETENTION_DAYS * dayMs)

        return AuditOutcome(reports, diff, record)
    }

    companion object {
        const val HISTORY_RETENTION_DAYS = 180L
    }
}

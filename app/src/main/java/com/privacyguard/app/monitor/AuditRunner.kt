package com.privacyguard.app.monitor

import android.content.Context
import com.privacyguard.app.AppContainer
import com.privacyguard.app.data.db.AuditRecord
import com.privacyguard.app.domain.AppReport
import com.privacyguard.app.domain.DiffResult
import com.privacyguard.app.domain.PermissionCatalog
import com.privacyguard.app.domain.RiskEngine
import com.privacyguard.app.domain.RiskLevel

data class AuditOutcome(val reports: List<AppReport>, val diff: DiffResult, val record: AuditRecord)

/** One complete local privacy audit, shared by the Privacy Scanner screen and the periodic worker. */
class AuditRunner(private val context: Context, private val c: AppContainer) {

    suspend fun run(notify: Boolean): AuditOutcome {
        val settings = c.settings.current
        val apps = c.appRepository.refresh()
        val trusted = c.appRepository.trustedNow()
        val excluded = c.appRepository.excludedNow()

        val diff = c.monitorRepository.detectChanges(apps)

        val reports = apps
            .filter { it.packageName !in excluded && (settings.includeSystemApps || !it.isSystem) }
            .map { AppReport(it, RiskEngine.assess(it), it.packageName in trusted, false) }
        val record = c.monitorRepository.recordAudit(reports)

        if (notify && settings.alertsEnabled) {
            diff.permissionChanges
                .filter { it.granted && PermissionCatalog.isSensitive(it.permission) }
                .filter { it.packageName !in trusted && it.packageName !in excluded }
                .groupBy { it.packageName }
                .forEach { (pkg, changes) ->
                    Notifications.permissionChange(context, pkg, changes.first().label, changes.map { it.permission })
                }
            diff.installed.forEach { installed ->
                val app = apps.firstOrNull { it.packageName == installed.packageName } ?: return@forEach
                if (app.packageName in trusted || app.packageName in excluded) return@forEach
                val risk = RiskEngine.assess(app)
                if (risk.level >= RiskLevel.HIGH) Notifications.riskyInstall(context, app.packageName, app.label, risk.score)
            }
        }

        val dayMs = 24L * 60 * 60 * 1000
        val now = System.currentTimeMillis()
        c.firewallRepository.pruneLogs(now - settings.logRetentionDays * dayMs)
        c.monitorRepository.pruneHistory(now - HISTORY_RETENTION_DAYS * dayMs)

        return AuditOutcome(reports, diff, record)
    }

    companion object {
        const val HISTORY_RETENTION_DAYS = 180L
    }
}

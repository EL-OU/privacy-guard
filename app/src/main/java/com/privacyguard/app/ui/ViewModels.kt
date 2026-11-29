package com.privacyguard.app.ui

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.privacyguard.app.AppContainer
import com.privacyguard.app.PrivacyGuardApp
import com.privacyguard.app.admin.PolicyResult
import com.privacyguard.app.data.db.AppListEntry
import com.privacyguard.app.data.db.FirewallRule
import com.privacyguard.app.data.repo.AppActivity
import com.privacyguard.app.data.repo.AppSettings
import com.privacyguard.app.data.repo.UidNetworkUsage
import com.privacyguard.app.domain.AppReport
import com.privacyguard.app.domain.DashboardStats
import com.privacyguard.app.domain.InstalledApp
import com.privacyguard.app.monitor.AuditOutcome
import com.privacyguard.app.monitor.AuditRunner
import com.privacyguard.app.monitor.MonitorScheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar

private fun CreationExtras.container(): AppContainer = (this[APPLICATION_KEY] as PrivacyGuardApp).container
private fun CreationExtras.app(): PrivacyGuardApp = this[APPLICATION_KEY] as PrivacyGuardApp

object PgViewModels {
    val Factory: ViewModelProvider.Factory = viewModelFactory {
        initializer { AppsViewModel(container(), app()) }
        initializer { FirewallViewModel(container(), app().packageName) }
        initializer { MonitorViewModel(container()) }
        initializer { SettingsViewModel(container(), app()) }
    }

    fun detailFactory(packageName: String): ViewModelProvider.Factory = viewModelFactory {
        initializer { AppDetailViewModel(container(), packageName) }
    }
}

private fun <T> kotlinx.coroutines.flow.Flow<T>.state(vm: ViewModel, initial: T): StateFlow<T> =
    stateIn(vm.viewModelScope, SharingStarted.WhileSubscribed(5_000), initial)

// ---------------------------------------------------------------------------------------------

class AppsViewModel(private val c: AppContainer, private val app: PrivacyGuardApp) : ViewModel() {
    val scanning = c.appRepository.scanning
    val lastScanAt = c.appRepository.lastScanAt
    val settings = c.settings.state

    /** Every installed app, including excluded and system apps (Applications screen). */
    val allReports: StateFlow<List<AppReport>?> = c.appRepository.reports.state(this, null)

    /** Apps included in statistics: no excluded apps; system apps only if enabled in Settings. */
    val analyzedReports: StateFlow<List<AppReport>?> =
        combine(c.appRepository.reports, c.settings.state) { reports, s ->
            reports.filter { !it.excluded && (s.includeSystemApps || !it.app.isSystem) }
        }.state(this, null)

    val dashboard: StateFlow<DashboardStats?> =
        analyzedReports.filterNotNull().map { DashboardStats.from(it, System.currentTimeMillis()) }.state(this, null)

    private val _lastAudit = MutableStateFlow<AuditOutcome?>(null)
    val lastAudit: StateFlow<AuditOutcome?> = _lastAudit.asStateFlow()

    private val _auditRunning = MutableStateFlow(false)
    val auditRunning: StateFlow<Boolean> = _auditRunning.asStateFlow()

    init {
        viewModelScope.launch { c.appRepository.ensureLoaded() }
    }

    fun refresh() = viewModelScope.launch { c.appRepository.refresh() }

    fun runAudit() {
        if (_auditRunning.value) return
        viewModelScope.launch {
            _auditRunning.value = true
            try {
                _lastAudit.value = AuditRunner(app, c).run(notify = false)
            } finally {
                _auditRunning.value = false
            }
        }
    }

    fun setTrusted(pkg: String, trusted: Boolean) =
        viewModelScope.launch { c.appRepository.setListed(pkg, AppListEntry.TRUSTED, trusted) }

    fun setExcluded(pkg: String, excluded: Boolean) =
        viewModelScope.launch { c.appRepository.setListed(pkg, AppListEntry.EXCLUDED, excluded) }
}

// ---------------------------------------------------------------------------------------------

data class AppUsageInfo(
    val accessGranted: Boolean,
    val network: UidNetworkUsage? = null,
    val activity: AppActivity? = null,
)

class AppDetailViewModel(private val c: AppContainer, val packageName: String) : ViewModel() {
    val report: StateFlow<AppReport?> =
        c.appRepository.reports.map { list -> list.firstOrNull { it.app.packageName == packageName } }.state(this, null)
    val rule: StateFlow<FirewallRule?> = c.firewallRepository.rules.map { it[packageName] }.state(this, null)
    val firewallEnabled: StateFlow<Boolean> = c.settings.state.map { it.firewallEnabled }.state(this, false)

    private val _usage = MutableStateFlow<AppUsageInfo?>(null)
    val usage: StateFlow<AppUsageInfo?> = _usage.asStateFlow()

    val isDeviceOwner: Boolean get() = c.deviceOwner.isDeviceOwner

    init {
        viewModelScope.launch { c.appRepository.ensureLoaded() }
        loadUsage()
    }

    fun loadUsage() = viewModelScope.launch {
        _usage.value = withContext(Dispatchers.IO) {
            if (!c.usageReader.hasUsageAccess()) return@withContext AppUsageInfo(false)
            val now = System.currentTimeMillis()
            val start = now - 30L * 24 * 60 * 60 * 1000
            val uid = c.appRepository.uidOf(packageName)
            AppUsageInfo(
                accessGranted = true,
                network = uid?.let { c.usageReader.networkUsage(start, now)[it] },
                activity = c.usageReader.activity(start, now)[packageName],
            )
        }
    }

    fun setRule(blockWifi: Boolean, blockMobile: Boolean) =
        viewModelScope.launch { c.firewallRepository.setRule(packageName, blockWifi, blockMobile) }

    fun setTrusted(v: Boolean) = viewModelScope.launch { c.appRepository.setListed(packageName, AppListEntry.TRUSTED, v) }
    fun setExcluded(v: Boolean) = viewModelScope.launch { c.appRepository.setListed(packageName, AppListEntry.EXCLUDED, v) }

    fun policyState(permission: String): Int = c.deviceOwner.grantState(packageName, permission)

    suspend fun denyByPolicy(permission: String): PolicyResult = withContext(Dispatchers.IO) {
        c.deviceOwner.deny(packageName, permission).also { c.appRepository.refresh() }
    }

    suspend fun resetPolicy(permission: String): PolicyResult = withContext(Dispatchers.IO) {
        c.deviceOwner.reset(packageName, permission).also { c.appRepository.refresh() }
    }

    fun refresh() = viewModelScope.launch { c.appRepository.refresh(); loadUsage() }
}

// ---------------------------------------------------------------------------------------------

data class FirewallRow(val app: InstalledApp, val rule: FirewallRule?)

class FirewallViewModel(private val c: AppContainer, private val ownPackage: String) : ViewModel() {
    val enabled: StateFlow<Boolean> = c.settings.state.map { it.firewallEnabled }.state(this, false)
    val settings = c.settings.state
    val query = MutableStateFlow("")
    val showSystem = MutableStateFlow(false)

    val rows: StateFlow<List<FirewallRow>?> =
        combine(c.appRepository.apps.filterNotNull(), c.firewallRepository.rules, query, showSystem) { apps, rules, q, sys ->
            apps.asSequence()
                .filter { it.hasInternet && it.packageName != ownPackage }
                .filter { sys || !it.isSystem || rules.containsKey(it.packageName) }
                .filter { q.isBlank() || it.label.contains(q, true) || it.packageName.contains(q, true) }
                .map { FirewallRow(it, rules[it.packageName]) }
                .sortedWith(compareByDescending<FirewallRow> { it.rule != null }.thenBy { it.app.label.lowercase() })
                .toList()
        }.state(this, null)

    val blockedToday: StateFlow<Int> = c.firewallRepository.blockedCountSince(startOfDay()).state(this, 0)
    val logs = c.firewallRepository.logs.state(this, null)
    val apps = c.appRepository.apps

    init {
        viewModelScope.launch { c.appRepository.ensureLoaded() }
    }

    fun setEnabledFlag(v: Boolean) = c.settings.update { it.copy(firewallEnabled = v) }
    fun markVpnExplained() = c.settings.update { it.copy(vpnExplained = true) }

    fun setRule(pkg: String, wifi: Boolean, mobile: Boolean) =
        viewModelScope.launch { c.firewallRepository.setRule(pkg, wifi, mobile) }

    fun blockAllVisible() = viewModelScope.launch {
        c.firewallRepository.blockAll(rows.value.orEmpty().map { it.app.packageName })
    }

    fun allowAll() = viewModelScope.launch { c.firewallRepository.allowAll() }
    fun clearLogs() = viewModelScope.launch { c.firewallRepository.clearLogs() }

    private fun startOfDay(): Long = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }.timeInMillis
}

// ---------------------------------------------------------------------------------------------

enum class UsagePeriod(val ms: Long) { DAY(24L * 3600_000), WEEK(7L * 24 * 3600_000), MONTH(30L * 24 * 3600_000) }

data class UsageRow(val uid: Int, val label: String, val packageName: String?, val usage: UidNetworkUsage)

class MonitorViewModel(private val c: AppContainer) : ViewModel() {
    val alerts = c.alerts.alerts.state(this, null)
    val unreadAlerts: StateFlow<Int> = c.alerts.unreadCount.state(this, 0)
    fun markAlertsRead() = c.appScope.launch { c.alerts.markAllRead() }
    fun clearAlerts() = viewModelScope.launch { c.alerts.clear() }

    val audits = c.monitorRepository.audits.state(this, null)
    val permissionChanges = c.monitorRepository.permissionChanges.state(this, null)
    val appEvents = c.monitorRepository.appEvents.state(this, null)

    val trustedEntries = c.appRepository.observeListEntries(AppListEntry.TRUSTED).state(this, null)
    val excludedEntries = c.appRepository.observeListEntries(AppListEntry.EXCLUDED).state(this, null)

    private val _hasUsageAccess = MutableStateFlow(c.usageReader.hasUsageAccess())
    val hasUsageAccess: StateFlow<Boolean> = _hasUsageAccess.asStateFlow()

    val period = MutableStateFlow(UsagePeriod.DAY)
    private val _usage = MutableStateFlow<List<UsageRow>?>(null)
    val usage: StateFlow<List<UsageRow>?> = _usage.asStateFlow()

    fun labelOf(pkg: String) = c.appRepository.labelOf(pkg)

    fun refreshAccess() {
        _hasUsageAccess.value = c.usageReader.hasUsageAccess()
        loadUsage()
    }

    fun setPeriod(p: UsagePeriod) {
        period.value = p
        loadUsage()
    }

    fun loadUsage() = viewModelScope.launch {
        if (!_hasUsageAccess.value) {
            _usage.value = emptyList(); return@launch
        }
        _usage.value = null
        c.appRepository.ensureLoaded()
        val apps = c.appRepository.apps.filterNotNull().first()
        val byUid = apps.groupBy { it.uid }
        _usage.value = withContext(Dispatchers.IO) {
            val now = System.currentTimeMillis()
            c.usageReader.networkUsage(now - period.value.ms, now)
                .filter { it.value.total > 0 }
                .map { (uid, u) ->
                    val owners = byUid[uid]
                    UsageRow(
                        uid = uid,
                        label = when {
                            owners.isNullOrEmpty() -> "UID $uid"
                            owners.size == 1 -> owners[0].label
                            else -> owners[0].label + " +" + (owners.size - 1)
                        },
                        packageName = owners?.firstOrNull()?.packageName,
                        usage = u,
                    )
                }
                .sortedByDescending { it.usage.total }
        }
    }

    fun removeFromList(pkg: String, type: String) =
        viewModelScope.launch { c.appRepository.setListed(pkg, type, false) }
}

// ---------------------------------------------------------------------------------------------

class SettingsViewModel(private val c: AppContainer, private val app: PrivacyGuardApp) : ViewModel() {
    val settings: StateFlow<AppSettings> = c.settings.state
    val hasUsageAccess = MutableStateFlow(c.usageReader.hasUsageAccess())
    val isDeviceOwner = MutableStateFlow(c.deviceOwner.isDeviceOwner)

    fun refreshStatus() {
        hasUsageAccess.value = c.usageReader.hasUsageAccess()
        isDeviceOwner.value = c.deviceOwner.isDeviceOwner
    }

    fun update(transform: (AppSettings) -> AppSettings) = c.settings.update(transform)

    fun setScanInterval(hours: Int) {
        c.settings.update { it.copy(scanIntervalHours = hours) }
        MonitorScheduler.schedule(app, hours)
    }

    fun acceptConsent() = c.settings.update { it.copy(consentAccepted = true) }
    fun markNotificationsAsked() = c.settings.update { it.copy(notificationsAsked = true) }

    suspend fun export(uri: Uri, json: Boolean): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            c.appRepository.ensureLoaded()
            val s = c.settings.current
            val reports = c.appRepository.reports.first().filter { !it.excluded && (s.includeSystemApps || !it.app.isSystem) }
            if (json) c.exporter.writeJson(uri, reports) else c.exporter.writeCsv(uri, reports)
        }.isSuccess
    }

    fun clearFirewallLogs() = viewModelScope.launch { c.firewallRepository.clearLogs() }
    fun clearHistory() = viewModelScope.launch { c.monitorRepository.clearHistory() }

    fun clearDeviceOwner() {
        c.deviceOwner.clearDeviceOwner()
        refreshStatus()
    }
}

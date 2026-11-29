package com.privacyguard.app.data.repo

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.content.pm.PermissionInfo
import android.os.Build
import androidx.core.content.pm.PackageInfoCompat
import com.privacyguard.app.data.db.AppListDao
import com.privacyguard.app.data.db.AppListEntry
import com.privacyguard.app.domain.AppCategory
import com.privacyguard.app.domain.AppReport
import com.privacyguard.app.domain.InstalledApp
import com.privacyguard.app.domain.Perm
import com.privacyguard.app.domain.PermissionCatalog
import com.privacyguard.app.domain.RiskEngine
import com.privacyguard.app.domain.SpecialAccess
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

/** Reads installed applications through PackageManager. All analysis stays on the device. */
class AppRepository(
    private val context: Context,
    private val detector: SpecialAccessDetector,
    private val listDao: AppListDao,
) {
    private val pm: PackageManager = context.packageManager
    private val mutex = Mutex()
    private val dangerousCache = ConcurrentHashMap<String, Boolean>()

    private val _apps = MutableStateFlow<List<InstalledApp>?>(null)
    val apps: StateFlow<List<InstalledApp>?> = _apps.asStateFlow()

    private val _scanning = MutableStateFlow(false)
    val scanning: StateFlow<Boolean> = _scanning.asStateFlow()

    private val _lastScanAt = MutableStateFlow(0L)
    val lastScanAt: StateFlow<Long> = _lastScanAt.asStateFlow()

    val trusted: Flow<Set<String>> = listDao.observePackages(AppListEntry.TRUSTED).map { it.toSet() }
    val excluded: Flow<Set<String>> = listDao.observePackages(AppListEntry.EXCLUDED).map { it.toSet() }

    val reports: Flow<List<AppReport>> =
        combine(_apps.filterNotNull(), trusted, excluded) { list, t, e ->
            list.map { AppReport(it, RiskEngine.assess(it), it.packageName in t, it.packageName in e) }
        }.flowOn(Dispatchers.Default)

    suspend fun ensureLoaded() {
        if (_apps.value == null) refresh()
    }

    suspend fun refresh(): List<InstalledApp> = mutex.withLock {
        withContext(Dispatchers.IO) {
            _scanning.value = true
            try {
                scan().also {
                    _apps.value = it
                    _lastScanAt.value = System.currentTimeMillis()
                }
            } finally {
                _scanning.value = false
            }
        }
    }

    suspend fun trustedNow(): Set<String> = listDao.packages(AppListEntry.TRUSTED).toSet()
    suspend fun excludedNow(): Set<String> = listDao.packages(AppListEntry.EXCLUDED).toSet()

    suspend fun setListed(packageName: String, listType: String, listed: Boolean) {
        if (listed) listDao.add(AppListEntry(packageName, listType)) else listDao.remove(packageName, listType)
    }

    fun observeListEntries(listType: String) = listDao.observeEntries(listType)

    fun uidOf(packageName: String): Int? =
        _apps.value?.firstOrNull { it.packageName == packageName }?.uid
            ?: runCatching { pm.getApplicationInfo(packageName, 0).uid }.getOrNull()

    fun labelOf(packageName: String): String =
        _apps.value?.firstOrNull { it.packageName == packageName }?.label
            ?: runCatching { pm.getApplicationInfo(packageName, 0).loadLabel(pm).toString() }.getOrDefault(packageName)

    private fun installedPackages(): List<PackageInfo> =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getInstalledPackages(PackageManager.PackageInfoFlags.of(PackageManager.GET_PERMISSIONS.toLong()))
        } else {
            @Suppress("DEPRECATION")
            pm.getInstalledPackages(PackageManager.GET_PERMISSIONS)
        }

    private fun scan(): List<InstalledApp> {
        val special = detector.snapshot()
        return installedPackages().mapNotNull { info ->
            val ai = info.applicationInfo ?: return@mapNotNull null
            val requested = info.requestedPermissions?.toList().orEmpty()
            val flags = info.requestedPermissionsFlags
            val granted = requested.filterIndexedTo(mutableSetOf()) { i, _ ->
                flags != null && i < flags.size && (flags[i] and PackageInfo.REQUESTED_PERMISSION_GRANTED) != 0
            }
            val pkg = info.packageName
            InstalledApp(
                packageName = pkg,
                label = runCatching { ai.loadLabel(pm).toString() }.getOrDefault(pkg),
                uid = ai.uid,
                versionName = info.versionName,
                versionCode = PackageInfoCompat.getLongVersionCode(info),
                firstInstallTime = info.firstInstallTime,
                lastUpdateTime = info.lastUpdateTime,
                isSystem = (ai.flags and ApplicationInfo.FLAG_SYSTEM) != 0,
                enabled = ai.enabled,
                targetSdk = ai.targetSdkVersion,
                category = mapCategory(ai.category),
                installerPackage = installerOf(pkg),
                requestedPermissions = requested,
                grantedPermissions = granted,
                dangerousPermissions = requested.filterTo(mutableSetOf()) { isDangerous(it) },
                special = SpecialAccess(
                    accessibilityEnabled = pkg in special.accessibility,
                    notificationListenerEnabled = pkg in special.notificationListeners,
                    deviceAdminActive = pkg in special.deviceAdmins,
                    providesVpnService = pkg in special.vpnProviders,
                    overlayRequested = Perm.SYSTEM_ALERT_WINDOW in requested,
                    allFilesAccessRequested = Perm.MANAGE_EXTERNAL_STORAGE in requested,
                    installPackagesRequested = Perm.REQUEST_INSTALL_PACKAGES in requested,
                    usageStatsRequested = Perm.PACKAGE_USAGE_STATS in requested,
                    batteryOptimizationIgnored = detector.isIgnoringBatteryOptimizations(pkg),
                ),
            )
        }.sortedBy { it.label.lowercase() }
    }

    private fun isDangerous(permission: String): Boolean = dangerousCache.getOrPut(permission) {
        try {
            pm.getPermissionInfo(permission, 0).protection == PermissionInfo.PROTECTION_DANGEROUS
        } catch (_: PackageManager.NameNotFoundException) {
            PermissionCatalog.isRuntimeFallback(permission)
        }
    }

    private fun installerOf(packageName: String): String? = try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            pm.getInstallSourceInfo(packageName).installingPackageName
        } else {
            @Suppress("DEPRECATION")
            pm.getInstallerPackageName(packageName)
        }
    } catch (_: Exception) {
        null
    }

    private fun mapCategory(c: Int): AppCategory = when (c) {
        ApplicationInfo.CATEGORY_GAME -> AppCategory.GAME
        ApplicationInfo.CATEGORY_AUDIO -> AppCategory.AUDIO
        ApplicationInfo.CATEGORY_VIDEO -> AppCategory.VIDEO
        ApplicationInfo.CATEGORY_IMAGE -> AppCategory.IMAGE
        ApplicationInfo.CATEGORY_SOCIAL -> AppCategory.SOCIAL
        ApplicationInfo.CATEGORY_NEWS -> AppCategory.NEWS
        ApplicationInfo.CATEGORY_MAPS -> AppCategory.MAPS
        ApplicationInfo.CATEGORY_PRODUCTIVITY -> AppCategory.PRODUCTIVITY
        ApplicationInfo.CATEGORY_ACCESSIBILITY -> AppCategory.ACCESSIBILITY
        else -> AppCategory.UNKNOWN
    }
}

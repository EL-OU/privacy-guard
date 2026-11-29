package com.privacyguard.app.domain

/** Play-store style category declared by the app (ApplicationInfo.category). */
enum class AppCategory { GAME, AUDIO, VIDEO, IMAGE, SOCIAL, NEWS, MAPS, PRODUCTIVITY, ACCESSIBILITY, UNKNOWN }

/**
 * Special access that is not a normal runtime permission.
 * "Enabled/active" values are read from public system APIs; "requested" values only mean the app
 * declares the capability, because Android does not let other apps read whether it was granted.
 */
data class SpecialAccess(
    val accessibilityEnabled: Boolean = false,
    val notificationListenerEnabled: Boolean = false,
    val deviceAdminActive: Boolean = false,
    val providesVpnService: Boolean = false,
    val overlayRequested: Boolean = false,
    val allFilesAccessRequested: Boolean = false,
    val installPackagesRequested: Boolean = false,
    val usageStatsRequested: Boolean = false,
    val batteryOptimizationIgnored: Boolean = false,
) {
    val activeCount: Int
        get() = listOf(accessibilityEnabled, notificationListenerEnabled, deviceAdminActive).count { it }
}

data class InstalledApp(
    val packageName: String,
    val label: String,
    val uid: Int,
    val versionName: String?,
    val versionCode: Long,
    val firstInstallTime: Long,
    val lastUpdateTime: Long,
    val isSystem: Boolean,
    val enabled: Boolean,
    val targetSdk: Int,
    val category: AppCategory,
    val installerPackage: String?,
    val requestedPermissions: List<String>,
    val grantedPermissions: Set<String>,
    /** Requested permissions whose protection level is "dangerous" (runtime permissions). */
    val dangerousPermissions: Set<String>,
    val special: SpecialAccess = SpecialAccess(),
) {
    val hasInternet: Boolean get() = Perm.INTERNET in requestedPermissions
    val grantedDangerous: Set<String> get() = dangerousPermissions intersect grantedPermissions
    val deniedDangerous: Set<String> get() = dangerousPermissions - grantedPermissions

    val grantedGroups: Set<PermissionGroup> by lazy {
        grantedPermissions.mapNotNullTo(mutableSetOf()) { PermissionCatalog.groupOf(it) }
    }
    val requestedGroups: Set<PermissionGroup> by lazy {
        requestedPermissions.mapNotNullTo(mutableSetOf()) { PermissionCatalog.groupOf(it) }
    }

    fun isGranted(permission: String) = permission in grantedPermissions
}

data class AppReport(
    val app: InstalledApp,
    val risk: RiskAssessment,
    val trusted: Boolean,
    val excluded: Boolean,
)

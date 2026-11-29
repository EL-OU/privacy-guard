package com.privacyguard.app.domain

fun testApp(
    pkg: String = "com.example.app",
    granted: Set<String> = emptySet(),
    requested: List<String> = granted.toList(),
    dangerous: Set<String> = granted.filter { PermissionCatalog.isRuntimeFallback(it) }.toSet(),
    special: SpecialAccess = SpecialAccess(),
    system: Boolean = false,
    category: AppCategory = AppCategory.UNKNOWN,
    installer: String? = "com.android.vending",
    targetSdk: Int = 34,
    firstInstall: Long = 0L,
) = InstalledApp(
    packageName = pkg, label = pkg.substringAfterLast('.'), uid = 10_000 + pkg.hashCode().and(0xFFF),
    versionName = "1.0", versionCode = 1, firstInstallTime = firstInstall, lastUpdateTime = firstInstall,
    isSystem = system, enabled = true, targetSdk = targetSdk, category = category, installerPackage = installer,
    requestedPermissions = requested, grantedPermissions = granted, dangerousPermissions = dangerous, special = special,
)

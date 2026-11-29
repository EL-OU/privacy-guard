package com.privacyguard.app.domain

data class DashboardStats(
    val totalApps: Int,
    val camera: Int,
    val microphone: Int,
    val location: Int,
    val contactsOrSms: Int,
    val storage: Int,
    val backgroundLocation: Int,
    val internet: Int,
    val excessive: Int,
    val recentlyInstalled: Int,
    val deviceScore: Int,
    val deviceLevel: RiskLevel,
    val levelCounts: Map<RiskLevel, Int>,
    val groupCounts: Map<PermissionGroup, Int>,
    val topRisks: List<AppReport>,
) {
    companion object {
        const val RECENT_WINDOW_MS = 7L * 24 * 60 * 60 * 1000

        fun from(reports: List<AppReport>, now: Long): DashboardStats {
            fun count(predicate: (InstalledApp) -> Boolean) = reports.count { predicate(it.app) }
            fun granted(g: PermissionGroup) = count { g in it.grantedGroups }
            val score = RiskEngine.deviceScore(reports.map { it.risk.score })
            return DashboardStats(
                totalApps = reports.size,
                camera = granted(PermissionGroup.CAMERA),
                microphone = granted(PermissionGroup.MICROPHONE),
                location = granted(PermissionGroup.LOCATION),
                contactsOrSms = count {
                    PermissionGroup.CONTACTS in it.grantedGroups || PermissionGroup.SMS in it.grantedGroups
                },
                storage = count {
                    PermissionGroup.STORAGE in it.grantedGroups || PermissionGroup.MEDIA in it.grantedGroups ||
                        it.special.allFilesAccessRequested
                },
                backgroundLocation = count { it.isGranted(Perm.BACKGROUND_LOCATION) },
                internet = count { it.hasInternet },
                excessive = reports.count { r -> r.risk.factors.any { it.reason == RiskReason.EXCESSIVE_PERMISSIONS } },
                recentlyInstalled = count { now - it.firstInstallTime in 0..RECENT_WINDOW_MS },
                deviceScore = score,
                deviceLevel = RiskLevel.fromScore(score),
                levelCounts = RiskLevel.entries.associateWith { l -> reports.count { it.risk.level == l } },
                groupCounts = PermissionGroup.entries
                    .filter { it != PermissionGroup.CLIPBOARD }
                    .associateWith { granted(it) },
                topRisks = reports.sortedByDescending { it.risk.score }.take(5),
            )
        }
    }
}

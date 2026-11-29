package com.privacyguard.app.domain

import kotlin.math.roundToInt

enum class RiskLevel {
    LOW, MEDIUM, HIGH, CRITICAL;

    companion object {
        fun fromScore(score: Int): RiskLevel = when {
            score >= 70 -> CRITICAL
            score >= 45 -> HIGH
            score >= 20 -> MEDIUM
            else -> LOW
        }
    }
}

/** Every reason maps to a localized title, explanation and recommendation in the UI. */
enum class RiskReason {
    CAMERA, MICROPHONE, CAMERA_AND_MICROPHONE,
    PRECISE_LOCATION, APPROXIMATE_LOCATION, BACKGROUND_LOCATION,
    CONTACTS, SMS, CALL_LOG, PHONE, CALENDAR, BODY_SENSORS, PHYSICAL_ACTIVITY,
    MEDIA, BROAD_STORAGE, ALL_FILES_ACCESS, NEARBY_DEVICES,
    ACCESSIBILITY_SERVICE, NOTIFICATION_LISTENER, DEVICE_ADMIN, VPN_SERVICE,
    OVERLAY, INSTALL_PACKAGES, USAGE_STATS,
    SURVEILLANCE_COMBINATION, COMMUNICATION_COMBINATION, EXCESSIVE_PERMISSIONS,
    UNEXPECTED_FOR_CATEGORY, LEGACY_TARGET_SDK, SIDELOADED, SYSTEM_APP,
}

data class RiskFactor(
    val reason: RiskReason,
    val points: Int,
    /** Permission groups involved, used by UNEXPECTED_FOR_CATEGORY. */
    val groups: Set<PermissionGroup> = emptySet(),
)

data class RiskAssessment(val score: Int, val level: RiskLevel, val factors: List<RiskFactor>)

/**
 * Transparent, deterministic, fully local risk heuristic.
 *
 * It measures *privacy exposure* (what an app is able to access), NOT whether an app is malicious.
 * A high score means "worth reviewing", never "malware".
 */
object RiskEngine {

    const val EXCESSIVE_THRESHOLD = 7

    /** Installers that indicate a manual APK install rather than an app store. */
    private val manualInstallers = setOf(
        "com.google.android.packageinstaller",
        "com.android.packageinstaller",
        "com.android.shell",
    )

    fun assess(app: InstalledApp): RiskAssessment {
        val f = mutableListOf<RiskFactor>()
        val g = app.grantedPermissions
        fun has(vararg p: String) = p.any { it in g }

        val camera = has(Perm.CAMERA)
        val mic = has(Perm.RECORD_AUDIO)
        val fine = has(Perm.FINE_LOCATION)
        val coarse = has(Perm.COARSE_LOCATION)
        val background = has(Perm.BACKGROUND_LOCATION) && (fine || coarse)
        val contacts = has(Perm.READ_CONTACTS, Perm.WRITE_CONTACTS)
        val sms = has(Perm.READ_SMS, Perm.RECEIVE_SMS, Perm.SEND_SMS, Perm.RECEIVE_MMS, Perm.RECEIVE_WAP_PUSH)
        val callLog = has(Perm.READ_CALL_LOG, Perm.WRITE_CALL_LOG, Perm.PROCESS_OUTGOING_CALLS)

        if (camera) f += RiskFactor(RiskReason.CAMERA, 10)
        if (mic) f += RiskFactor(RiskReason.MICROPHONE, 10)
        if (camera && mic) f += RiskFactor(RiskReason.CAMERA_AND_MICROPHONE, 5)
        if (fine) f += RiskFactor(RiskReason.PRECISE_LOCATION, 8)
        else if (coarse) f += RiskFactor(RiskReason.APPROXIMATE_LOCATION, 4)
        if (background) f += RiskFactor(RiskReason.BACKGROUND_LOCATION, 15)
        if (contacts) f += RiskFactor(RiskReason.CONTACTS, 8)
        if (sms) f += RiskFactor(RiskReason.SMS, 12)
        if (callLog) f += RiskFactor(RiskReason.CALL_LOG, 10)
        if (has(Perm.READ_PHONE_STATE, Perm.READ_PHONE_NUMBERS, Perm.CALL_PHONE, Perm.ANSWER_PHONE_CALLS)) {
            f += RiskFactor(RiskReason.PHONE, 4)
        }
        if (has(Perm.READ_CALENDAR, Perm.WRITE_CALENDAR)) f += RiskFactor(RiskReason.CALENDAR, 5)
        if (has(Perm.BODY_SENSORS, Perm.BODY_SENSORS_BACKGROUND)) f += RiskFactor(RiskReason.BODY_SENSORS, 6)
        if (has(Perm.ACTIVITY_RECOGNITION)) f += RiskFactor(RiskReason.PHYSICAL_ACTIVITY, 3)
        if (has(Perm.READ_MEDIA_IMAGES, Perm.READ_MEDIA_VIDEO, Perm.READ_MEDIA_AUDIO, Perm.ACCESS_MEDIA_LOCATION)) {
            f += RiskFactor(RiskReason.MEDIA, 4)
        }
        if (has(Perm.READ_EXTERNAL_STORAGE, Perm.WRITE_EXTERNAL_STORAGE)) f += RiskFactor(RiskReason.BROAD_STORAGE, 5)
        if (has(Perm.BLUETOOTH_SCAN, Perm.NEARBY_WIFI_DEVICES, Perm.UWB_RANGING)) f += RiskFactor(RiskReason.NEARBY_DEVICES, 3)

        val s = app.special
        if (s.allFilesAccessRequested) f += RiskFactor(RiskReason.ALL_FILES_ACCESS, 12)
        if (s.accessibilityEnabled) f += RiskFactor(RiskReason.ACCESSIBILITY_SERVICE, 25)
        if (s.notificationListenerEnabled) f += RiskFactor(RiskReason.NOTIFICATION_LISTENER, 18)
        if (s.deviceAdminActive) f += RiskFactor(RiskReason.DEVICE_ADMIN, 20)
        if (s.providesVpnService) f += RiskFactor(RiskReason.VPN_SERVICE, 8)
        if (s.overlayRequested) f += RiskFactor(RiskReason.OVERLAY, 6)
        if (s.installPackagesRequested) f += RiskFactor(RiskReason.INSTALL_PACKAGES, 6)
        if (s.usageStatsRequested) f += RiskFactor(RiskReason.USAGE_STATS, 4)

        // Combinations that together enable profiling of the user.
        if (app.hasInternet && mic && (fine || coarse) && (background || s.accessibilityEnabled)) {
            f += RiskFactor(RiskReason.SURVEILLANCE_COMBINATION, 10)
        }
        if (app.hasInternet && contacts && (sms || callLog)) {
            f += RiskFactor(RiskReason.COMMUNICATION_COMBINATION, 8)
        }
        if (app.grantedDangerous.size >= EXCESSIVE_THRESHOLD) {
            f += RiskFactor(RiskReason.EXCESSIVE_PERMISSIONS, 10)
        }

        val unexpected = CategoryExpectations.unexpectedGroups(app.category, app.grantedGroups)
        if (unexpected.isNotEmpty()) {
            f += RiskFactor(RiskReason.UNEXPECTED_FOR_CATEGORY, (4 * unexpected.size).coerceAtMost(12), unexpected)
        }

        if (!app.isSystem) {
            if (app.targetSdk in 1 until 29) f += RiskFactor(RiskReason.LEGACY_TARGET_SDK, 5)
            if (app.installerPackage == null || app.installerPackage in manualInstallers) {
                f += RiskFactor(RiskReason.SIDELOADED, 4)
            }
        }

        var raw = f.sumOf { it.points }
        // Preinstalled system components legitimately hold broad access; weigh them at half.
        if (app.isSystem && raw > 0) {
            val discount = raw / 2
            f += RiskFactor(RiskReason.SYSTEM_APP, -discount)
            raw -= discount
        }
        val score = raw.coerceIn(0, 100)
        return RiskAssessment(score, RiskLevel.fromScore(score), f.sortedByDescending { it.points })
    }

    /** Device score blends the average exposure with the worst apps so outliers stay visible. */
    fun deviceScore(appScores: List<Int>): Int {
        if (appScores.isEmpty()) return 0
        val average = appScores.average()
        val worst = appScores.sortedDescending().take(5).average()
        return (0.4 * average + 0.6 * worst).roundToInt().coerceIn(0, 100)
    }
}

/** Which sensitive groups are plausible for a declared category. Heuristic only. */
object CategoryExpectations {
    private val sensitive = setOf(
        PermissionGroup.CAMERA, PermissionGroup.MICROPHONE, PermissionGroup.LOCATION,
        PermissionGroup.CONTACTS, PermissionGroup.PHONE, PermissionGroup.SMS,
        PermissionGroup.CALENDAR, PermissionGroup.SENSORS,
    )

    private val expected: Map<AppCategory, Set<PermissionGroup>> = mapOf(
        AppCategory.GAME to setOf(PermissionGroup.MICROPHONE),
        AppCategory.AUDIO to setOf(PermissionGroup.MICROPHONE, PermissionGroup.PHONE),
        AppCategory.VIDEO to setOf(PermissionGroup.CAMERA, PermissionGroup.MICROPHONE),
        AppCategory.IMAGE to setOf(PermissionGroup.CAMERA, PermissionGroup.LOCATION),
        AppCategory.SOCIAL to setOf(
            PermissionGroup.CAMERA, PermissionGroup.MICROPHONE, PermissionGroup.CONTACTS,
            PermissionGroup.LOCATION, PermissionGroup.PHONE,
        ),
        AppCategory.NEWS to setOf(PermissionGroup.LOCATION),
        AppCategory.MAPS to setOf(PermissionGroup.LOCATION, PermissionGroup.MICROPHONE, PermissionGroup.CONTACTS),
        AppCategory.PRODUCTIVITY to setOf(
            PermissionGroup.CAMERA, PermissionGroup.MICROPHONE, PermissionGroup.CONTACTS,
            PermissionGroup.CALENDAR, PermissionGroup.LOCATION, PermissionGroup.PHONE,
        ),
        AppCategory.ACCESSIBILITY to sensitive,
    )

    fun unexpectedGroups(category: AppCategory, granted: Set<PermissionGroup>): Set<PermissionGroup> {
        if (category == AppCategory.UNKNOWN) return emptySet()
        return (granted intersect sensitive) - expected[category].orEmpty()
    }
}

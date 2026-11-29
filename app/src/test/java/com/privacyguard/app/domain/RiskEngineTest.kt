package com.privacyguard.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RiskEngineTest {

    private fun reasons(a: RiskAssessment) = a.factors.map { it.reason }.toSet()

    @Test
    fun appWithoutSensitiveAccessIsLowZero() {
        val r = RiskEngine.assess(testApp(granted = setOf(Perm.INTERNET), dangerous = emptySet()))
        assertEquals(0, r.score)
        assertEquals(RiskLevel.LOW, r.level)
        assertTrue(r.factors.isEmpty())
    }

    @Test
    fun cameraAndMicrophoneAddComboFactor() {
        val r = RiskEngine.assess(testApp(granted = setOf(Perm.CAMERA, Perm.RECORD_AUDIO)))
        assertEquals(25, r.score)
        assertEquals(RiskLevel.MEDIUM, r.level)
        assertTrue(RiskReason.CAMERA_AND_MICROPHONE in reasons(r))
    }

    @Test
    fun backgroundLocationRequiresForegroundLocation() {
        val onlyBg = RiskEngine.assess(testApp(granted = setOf(Perm.BACKGROUND_LOCATION)))
        assertFalse(RiskReason.BACKGROUND_LOCATION in reasons(onlyBg))
        val both = RiskEngine.assess(testApp(granted = setOf(Perm.FINE_LOCATION, Perm.BACKGROUND_LOCATION)))
        assertEquals(8 + 15, both.score)
    }

    @Test
    fun preciseLocationSupersedesApproximate() {
        val r = RiskEngine.assess(testApp(granted = setOf(Perm.FINE_LOCATION, Perm.COARSE_LOCATION)))
        assertTrue(RiskReason.PRECISE_LOCATION in reasons(r))
        assertFalse(RiskReason.APPROXIMATE_LOCATION in reasons(r))
    }

    @Test
    fun surveillanceCombinationReachesCritical() {
        val app = testApp(
            granted = setOf(Perm.INTERNET, Perm.RECORD_AUDIO, Perm.FINE_LOCATION, Perm.BACKGROUND_LOCATION),
            special = SpecialAccess(accessibilityEnabled = true, notificationListenerEnabled = true),
        )
        val r = RiskEngine.assess(app)
        // 10 mic + 8 fine + 15 bg + 25 a11y + 18 notif + 10 combo = 86
        assertEquals(86, r.score)
        assertEquals(RiskLevel.CRITICAL, r.level)
        assertTrue(RiskReason.SURVEILLANCE_COMBINATION in reasons(r))
    }

    @Test
    fun communicationCombinationNeedsInternet() {
        val g = setOf(Perm.READ_CONTACTS, Perm.READ_SMS)
        assertFalse(RiskReason.COMMUNICATION_COMBINATION in reasons(RiskEngine.assess(testApp(granted = g))))
        assertTrue(RiskReason.COMMUNICATION_COMBINATION in reasons(RiskEngine.assess(testApp(granted = g + Perm.INTERNET))))
    }

    @Test
    fun excessivePermissionsThreshold() {
        val seven = setOf(
            Perm.CAMERA, Perm.RECORD_AUDIO, Perm.FINE_LOCATION, Perm.READ_CONTACTS,
            Perm.READ_SMS, Perm.READ_CALENDAR, Perm.READ_CALL_LOG,
        )
        assertTrue(RiskReason.EXCESSIVE_PERMISSIONS in reasons(RiskEngine.assess(testApp(granted = seven))))
        assertFalse(RiskReason.EXCESSIVE_PERMISSIONS in reasons(RiskEngine.assess(testApp(granted = seven - Perm.CAMERA))))
    }

    @Test
    fun gameWithSmsIsUnexpectedForCategory() {
        val r = RiskEngine.assess(testApp(granted = setOf(Perm.READ_SMS, Perm.RECORD_AUDIO), category = AppCategory.GAME))
        val f = r.factors.first { it.reason == RiskReason.UNEXPECTED_FOR_CATEGORY }
        assertEquals(setOf(PermissionGroup.SMS), f.groups) // microphone is plausible for games
    }

    @Test
    fun unknownCategoryNeverFlagsUnexpected() {
        val r = RiskEngine.assess(testApp(granted = setOf(Perm.READ_SMS)))
        assertFalse(RiskReason.UNEXPECTED_FOR_CATEGORY in reasons(r))
    }

    @Test
    fun systemAppsAreDiscountedAndExplained() {
        val user = RiskEngine.assess(testApp(granted = setOf(Perm.CAMERA, Perm.RECORD_AUDIO)))
        val sys = RiskEngine.assess(testApp(granted = setOf(Perm.CAMERA, Perm.RECORD_AUDIO), system = true, installer = null))
        assertEquals(25, user.score)
        assertEquals(13, sys.score)
        assertTrue(RiskReason.SYSTEM_APP in reasons(sys))
        assertFalse(RiskReason.SIDELOADED in reasons(sys))
        assertEquals(RiskReason.SYSTEM_APP, sys.factors.last().reason) // negative factor sorted last
    }

    @Test
    fun sideloadedAndLegacyTargetForUserApps() {
        val r = RiskEngine.assess(testApp(installer = "com.google.android.packageinstaller", targetSdk = 26))
        assertEquals(setOf(RiskReason.SIDELOADED, RiskReason.LEGACY_TARGET_SDK), reasons(r))
    }

    @Test
    fun scoreIsCappedAt100() {
        val all = PermissionCatalog.permissionsIn(PermissionGroup.SMS) + PermissionCatalog.permissionsIn(PermissionGroup.PHONE) +
            setOf(Perm.CAMERA, Perm.RECORD_AUDIO, Perm.FINE_LOCATION, Perm.BACKGROUND_LOCATION, Perm.READ_CONTACTS, Perm.INTERNET)
        val r = RiskEngine.assess(
            testApp(
                granted = all,
                special = SpecialAccess(true, true, true, true, true, true, true, true),
                installer = null, targetSdk = 23,
            ),
        )
        assertEquals(100, r.score)
        assertEquals(RiskLevel.CRITICAL, r.level)
    }

    @Test
    fun levelBoundaries() {
        assertEquals(RiskLevel.LOW, RiskLevel.fromScore(19))
        assertEquals(RiskLevel.MEDIUM, RiskLevel.fromScore(20))
        assertEquals(RiskLevel.HIGH, RiskLevel.fromScore(45))
        assertEquals(RiskLevel.CRITICAL, RiskLevel.fromScore(70))
    }

    @Test
    fun deviceScoreWeighsWorstApps() {
        assertEquals(0, RiskEngine.deviceScore(emptyList()))
        // avg = 10, worst5 avg = (90+0+0+0+0)/5 = 18 -> 0.4*10 + 0.6*18 = 14.8 -> 15
        assertEquals(15, RiskEngine.deviceScore(listOf(90) + List(8) { 0 }))
        assertEquals(50, RiskEngine.deviceScore(List(10) { 50 }))
    }
}

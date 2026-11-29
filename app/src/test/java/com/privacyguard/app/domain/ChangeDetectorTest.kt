package com.privacyguard.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ChangeDetectorTest {

    private fun snap(pkg: String, version: Long = 1, vararg granted: String) = SnapshotData(pkg, pkg, version, granted.toSet())

    @Test
    fun detectsInstallRemovalUpdateAndPermissionChanges() {
        val previous = listOf(
            snap("a", 1, Perm.CAMERA),
            snap("b", 1),
            snap("c", 1, Perm.READ_SMS),
        ).associateBy { it.packageName }
        val current = listOf(
            snap("a", 1, Perm.CAMERA, Perm.RECORD_AUDIO), // gained mic
            snap("c", 2), // updated and lost SMS
            snap("d", 1, Perm.FINE_LOCATION), // new install
        )
        val d = ChangeDetector.diff(previous, current)
        assertEquals(listOf("d"), d.installed.map { it.packageName })
        assertEquals(listOf("b"), d.removed.map { it.packageName })
        assertEquals(listOf("c"), d.updated.map { it.packageName })
        assertEquals(
            listOf(PermissionDelta("a", "a", Perm.RECORD_AUDIO, true), PermissionDelta("c", "c", Perm.READ_SMS, false)),
            d.permissionChanges,
        )
    }

    @Test
    fun newInstallsDoNotReportPermissionChanges() {
        val d = ChangeDetector.diff(emptyMap(), listOf(snap("x", 1, Perm.CAMERA)))
        assertTrue(d.permissionChanges.isEmpty())
        assertEquals(1, d.installed.size)
    }

    @Test
    fun identicalSnapshotsAreEmpty() {
        val s = listOf(snap("a", 3, Perm.CAMERA))
        assertTrue(ChangeDetector.diff(s.associateBy { it.packageName }, s).isEmpty)
    }
}

class SpecialTokensTest {
    @Test
    fun specialAccessBecomesSensitiveTokens() {
        val t = SpecialTokens.of(SpecialAccess(accessibilityEnabled = true, deviceAdminActive = true))
        assertEquals(setOf(SpecialTokens.ACCESSIBILITY, SpecialTokens.DEVICE_ADMIN), t)
        assertTrue(t.all { PermissionCatalog.isSensitive(it) })
        val d = ChangeDetector.diff(
            mapOf("a" to SnapshotData("a", "A", 1, emptySet())),
            listOf(SnapshotData("a", "A", 1, setOf(SpecialTokens.NOTIFICATION_LISTENER))),
        )
        assertEquals(SpecialTokens.NOTIFICATION_LISTENER, d.permissionChanges.single().permission)
    }
}

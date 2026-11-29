package com.privacyguard.app.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class DashboardStatsTest {

    private fun report(app: InstalledApp) = AppReport(app, RiskEngine.assess(app), trusted = false, excluded = false)

    @Test
    fun countsEachCategory() {
        val now = 100L * 24 * 3600 * 1000
        val reports = listOf(
            report(testApp("a", granted = setOf(Perm.CAMERA, Perm.INTERNET), firstInstall = now - 1000)),
            report(testApp("b", granted = setOf(Perm.FINE_LOCATION, Perm.BACKGROUND_LOCATION))),
            report(testApp("c", granted = setOf(Perm.READ_SMS))),
            report(testApp("d", special = SpecialAccess(allFilesAccessRequested = true))),
        )
        val s = DashboardStats.from(reports, now)
        assertEquals(4, s.totalApps)
        assertEquals(1, s.camera)
        assertEquals(1, s.location)
        assertEquals(1, s.backgroundLocation)
        assertEquals(1, s.contactsOrSms)
        assertEquals(1, s.storage)
        assertEquals(1, s.internet)
        assertEquals(1, s.recentlyInstalled)
        assertEquals(4, s.levelCounts.values.sum())
        assertEquals(s.topRisks.first().app.packageName, "b")
    }
}

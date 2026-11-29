package com.privacyguard.app

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.privacyguard.app.data.db.AppDatabase
import com.privacyguard.app.data.db.AppListEntry
import com.privacyguard.app.data.db.FirewallLogEntry
import com.privacyguard.app.data.repo.FirewallRepository
import com.privacyguard.app.data.repo.MonitorRepository
import com.privacyguard.app.domain.Perm
import com.privacyguard.app.domain.SpecialAccess
import com.privacyguard.app.domain.AppCategory
import com.privacyguard.app.domain.InstalledApp
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DatabaseTest {
    private lateinit var db: AppDatabase

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), AppDatabase::class.java).build()
    }

    @After
    fun tearDown() = db.close()

    @Test
    fun firewallRuleLifecycle() = runTest {
        val repo = FirewallRepository(db.firewallDao())
        repo.setRule("com.a", blockWifi = true, blockMobile = false)
        assertEquals(true, repo.rules.first()["com.a"]?.blockWifi)
        repo.setRule("com.a", blockWifi = false, blockMobile = false) // unblocking removes the row
        assertNull(repo.rules.first()["com.a"])
        repo.blockAll(listOf("com.b", "com.c"))
        assertEquals(2, repo.rules.first().size)
        repo.allowAll()
        assertTrue(repo.rules.first().isEmpty())
    }

    @Test
    fun logPruning() = runTest {
        val dao = db.firewallDao()
        dao.insertLogs(
            listOf(
                FirewallLogEntry(timestamp = 1_000, uid = 10001, packageName = "a", protocol = 6, destination = "1.1.1.1", destinationPort = 443, dnsQuery = null, network = "wifi"),
                FirewallLogEntry(timestamp = 9_000, uid = 10001, packageName = "a", protocol = 17, destination = "10.111.222.2", destinationPort = 53, dnsQuery = "x.com", network = "wifi"),
            ),
        )
        dao.pruneLogs(5_000)
        val left = dao.observeLogs(10).first()
        assertEquals(1, left.size)
        assertEquals("x.com", left[0].dnsQuery)
    }

    @Test
    fun changeDetectionBaselineThenDiff() = runTest {
        val monitor = MonitorRepository(db)
        fun app(granted: Set<String>) = InstalledApp(
            "com.x", "X", 10050, "1", 1, 0, 0, false, true, 34, AppCategory.UNKNOWN, null,
            granted.toList(), granted, granted, SpecialAccess(),
        )
        assertTrue(monitor.detectChanges(listOf(app(setOf(Perm.CAMERA)))).isEmpty) // first run = baseline
        val diff = monitor.detectChanges(listOf(app(setOf(Perm.CAMERA, Perm.RECORD_AUDIO))))
        assertEquals(1, diff.permissionChanges.size)
        assertEquals(1, monitor.permissionChanges.first().size)
    }

    @Test
    fun trustedList() = runTest {
        val dao = db.appListDao()
        dao.add(AppListEntry("com.t", AppListEntry.TRUSTED))
        assertEquals(listOf("com.t"), dao.packages(AppListEntry.TRUSTED))
        assertTrue(dao.packages(AppListEntry.EXCLUDED).isEmpty())
        dao.remove("com.t", AppListEntry.TRUSTED)
        assertTrue(dao.packages(AppListEntry.TRUSTED).isEmpty())
    }
}

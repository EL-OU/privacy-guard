package com.privacyguard.app

import android.content.Context
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.privacyguard.app.data.repo.SpecialAccessDetector
import com.privacyguard.app.data.repo.UsageReader
import com.privacyguard.app.domain.Perm
import com.privacyguard.app.ui.screens.ConsentScreen
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Runs against real Android APIs on a device or emulator. */
@RunWith(AndroidJUnit4::class)
class DeviceIntegrationTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun scannerSeesInstalledAppsIncludingItself() = runTest {
        val c = context.appContainer
        val apps = c.appRepository.refresh()
        assertTrue("expected many installed packages", apps.size > 10)
        val self = apps.firstOrNull { it.packageName == context.packageName }
        assertNotNull(self)
        // Privacy guarantee: the app must never hold the INTERNET permission.
        assertFalse(self!!.requestedPermissions.contains(Perm.INTERNET))
        assertFalse(self.hasInternet)
    }

    @Test
    fun specialAccessSnapshotDoesNotThrow() {
        val s = SpecialAccessDetector(context).snapshot()
        assertNotNull(s.vpnProviders)
        assertTrue(context.packageName in s.vpnProviders) // our own firewall service is declared
    }

    @Test
    fun usageReaderDegradesGracefullyWithoutAccess() {
        val r = UsageReader(context)
        if (!r.hasUsageAccess()) {
            assertTrue(r.networkUsage(0, System.currentTimeMillis()).isEmpty())
            assertTrue(r.activity(0, System.currentTimeMillis()).isEmpty())
        }
    }

    @Test
    fun consentScreenAccepts() {
        var accepted = false
        compose.setContent { ConsentScreen(onAccept = { accepted = true }) }
        compose.onNodeWithText(context.getString(R.string.consent_accept)).performClick()
        assertTrue(accepted)
    }
}

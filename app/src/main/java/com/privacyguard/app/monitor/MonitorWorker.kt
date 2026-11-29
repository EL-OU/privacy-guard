package com.privacyguard.app.monitor

import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.VpnService
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.privacyguard.app.appContainer
import com.privacyguard.app.firewall.FirewallVpnService
import java.util.concurrent.TimeUnit

/** Periodic local audit: detects installs, updates, removals and permission changes. */
class MonitorWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = try {
        AuditRunner(applicationContext, applicationContext.appContainer).run(notify = true)
        Result.success()
    } catch (e: Exception) {
        if (runAttemptCount < 3) Result.retry() else Result.failure()
    }
}

object MonitorScheduler {
    private const val PERIODIC = "privacy_guard_periodic_audit"
    private const val IMMEDIATE = "privacy_guard_package_change_audit"

    fun schedule(context: Context, intervalHours: Int) {
        val request = PeriodicWorkRequestBuilder<MonitorWorker>(intervalHours.toLong().coerceAtLeast(1), TimeUnit.HOURS)
            .setConstraints(Constraints.Builder().setRequiresBatteryNotLow(true).build())
            .build()
        WorkManager.getInstance(context)
            .enqueueUniquePeriodicWork(PERIODIC, ExistingPeriodicWorkPolicy.UPDATE, request)
    }

    /** Debounced audit after a package change (bursts of updates collapse into one run). */
    fun runSoon(context: Context) {
        val request = OneTimeWorkRequestBuilder<MonitorWorker>()
            .setInitialDelay(30, TimeUnit.SECONDS)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(IMMEDIATE, ExistingWorkPolicy.REPLACE, request)
    }
}

/**
 * Package broadcasts are no longer delivered to manifest receivers (Android 8+), so this receiver is
 * registered at runtime while the process is alive. The periodic worker covers the rest.
 */
class PackageEventsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.getBooleanExtra(Intent.EXTRA_REPLACING, false) && intent.action == Intent.ACTION_PACKAGE_REMOVED) return
        MonitorScheduler.runSoon(context)
    }

    companion object {
        fun register(app: Application) {
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_PACKAGE_ADDED)
                addAction(Intent.ACTION_PACKAGE_REMOVED)
                addAction(Intent.ACTION_PACKAGE_REPLACED)
                addDataScheme("package")
            }
            ContextCompat.registerReceiver(app, PackageEventsReceiver(), filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        }
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED && intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        val c = context.appContainer
        MonitorScheduler.schedule(context, c.settings.current.scanIntervalHours)
        // Restart only if the user enabled the firewall and VPN consent is still valid.
        if (c.settings.current.firewallEnabled && VpnService.prepare(context) == null) {
            FirewallVpnService.start(context)
        }
    }
}

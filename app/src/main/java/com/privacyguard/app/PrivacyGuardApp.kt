package com.privacyguard.app

import android.app.Application
import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import com.privacyguard.app.admin.DeviceOwnerController
import com.privacyguard.app.data.db.AppDatabase
import com.privacyguard.app.data.repo.AppRepository
import com.privacyguard.app.data.repo.FirewallRepository
import com.privacyguard.app.data.repo.MonitorRepository
import com.privacyguard.app.data.repo.SettingsRepository
import com.privacyguard.app.data.repo.SpecialAccessDetector
import com.privacyguard.app.data.repo.UsageReader
import com.privacyguard.app.export.ReportExporter
import com.privacyguard.app.monitor.AlertCenter
import com.privacyguard.app.monitor.MonitorScheduler
import com.privacyguard.app.monitor.Notifications
import com.privacyguard.app.monitor.PackageEventsReceiver

class PrivacyGuardApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        Notifications.createChannels(this)
        MonitorScheduler.schedule(this, container.settings.current.scanIntervalHours)
        PackageEventsReceiver.register(this)
    }
}

/** Manual dependency container (no reflection-based DI framework needed for this size). */
class AppContainer(context: Context) {
    /** Scope for short background work that must outlive a screen or a service (e.g. raising an alert). */
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    val db = AppDatabase.get(context)
    val settings = SettingsRepository(context)
    val specialAccess = SpecialAccessDetector(context)
    val appRepository = AppRepository(context, specialAccess, db.appListDao())
    val firewallRepository = FirewallRepository(db.firewallDao())
    val monitorRepository = MonitorRepository(db)
    val usageReader = UsageReader(context)
    val deviceOwner = DeviceOwnerController(context)
    val exporter = ReportExporter(context)
    val alerts = AlertCenter(context, db.alertDao(), settings)
}

val Context.appContainer: AppContainer
    get() = (applicationContext as PrivacyGuardApp).container

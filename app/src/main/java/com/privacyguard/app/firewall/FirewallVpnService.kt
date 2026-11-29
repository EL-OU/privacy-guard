package com.privacyguard.app.firewall

import android.app.Notification
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.privacyguard.app.R
import com.privacyguard.app.appContainer
import com.privacyguard.app.data.db.AlertEntry
import com.privacyguard.app.data.db.FirewallRule
import com.privacyguard.app.firewall.packet.DnsBlockResponder
import com.privacyguard.app.firewall.packet.DnsParser
import com.privacyguard.app.firewall.packet.PacketParser
import com.privacyguard.app.monitor.Notifications
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException

data class FirewallStatus(
    val running: Boolean = false,
    val tunnelActive: Boolean = false,
    val network: NetworkKind = NetworkKind.NONE,
    val blockedOnNetwork: Int = 0,
    val error: String? = null,
)

/**
 * No-root, on-device firewall built on the official VpnService API.
 *
 * Design ("selective black hole"):
 *  - Only the apps blocked on the current network are routed into the VPN, using
 *    Builder.addAllowedApplication(). Every other app keeps using the network directly and its
 *    traffic never touches this service, so there is no performance or privacy cost for them.
 *  - Packets from blocked apps are read from the TUN interface and dropped. Nothing is forwarded,
 *    there is no remote server, and this app does not even hold the INTERNET permission.
 *  - DNS queries from blocked apps get an immediate locally generated NXDOMAIN reply.
 *  - Connection attempts and DNS lookups are attributed to apps with
 *    ConnectivityManager.getConnectionOwnerUid() and stored in the local firewall log.
 *  - When the device switches between Wi-Fi and mobile data, the tunnel is rebuilt with the
 *    set of apps blocked on the new network.
 */
class FirewallVpnService : VpnService() {

    companion object {
        const val ACTION_START = "com.privacyguard.app.firewall.START"
        const val ACTION_STOP = "com.privacyguard.app.firewall.STOP"
        private const val MTU = 1500
        private const val TUN_V4 = "10.111.222.1"
        private const val TUN_DNS_V4 = "10.111.222.2"
        private const val TUN_V6 = "fd00:7067:6661::1"

        private val _status = MutableStateFlow(FirewallStatus())
        val status: StateFlow<FirewallStatus> = _status.asStateFlow()

        fun start(context: Context) {
            ContextCompat.startForegroundService(
                context, Intent(context, FirewallVpnService::class.java).setAction(ACTION_START),
            )
        }

        fun stop(context: Context) {
            if (!_status.value.running) return
            context.startService(Intent(context, FirewallVpnService::class.java).setAction(ACTION_STOP))
        }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var tracker: NetworkTypeTracker
    private lateinit var logger: BlockedTrafficLogger

    private var configJob: Job? = null
    private var readerJob: Job? = null
    @Volatile private var tunnel: ParcelFileDescriptor? = null
    private var appliedSet: Set<String>? = null

    override fun onCreate() {
        super.onCreate()
        tracker = NetworkTypeTracker(this)
        logger = BlockedTrafficLogger(this, appContainer.db.firewallDao(), scope)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val settings = appContainer.settings
        when (intent?.action) {
            ACTION_STOP -> {
                settings.update { it.copy(firewallEnabled = false) }
                shutdown()
                return START_NOT_STICKY
            }
            SERVICE_INTERFACE -> settings.update { it.copy(firewallEnabled = true) } // always-on VPN start
            null -> if (!settings.current.firewallEnabled) { // sticky restart after process death
                shutdown()
                return START_NOT_STICKY
            }
        }
        goForeground(buildNotification(NetworkKind.NONE, 0))
        if (configJob == null) startConfiguring()
        return START_STICKY
    }

    private fun startConfiguring() {
        _status.value = FirewallStatus(running = true)
        tracker.start()
        val c = appContainer
        configJob = scope.launch {
            combine(
                c.firewallRepository.rules,
                tracker.kind,
                c.settings.state.map { it.firewallLogging }.distinctUntilChanged(),
            ) { rules, kind, logging -> Triple(rules, kind, logging) }
                .collect { (rules, kind, logging) ->
                    logger.enabled = logging
                    logger.networkLabel = kind.name.lowercase()
                    val blocked = rules.values
                        .filter { it.appliesTo(kind) }
                        .map { it.packageName }
                        .filter { it != packageName && isInstalled(it) }
                        .toSet()
                    applyConfiguration(blocked, kind)
                }
        }
    }

    private fun FirewallRule.appliesTo(kind: NetworkKind) = when (kind) {
        NetworkKind.WIFI -> blockWifi
        NetworkKind.MOBILE -> blockMobile
        NetworkKind.OTHER, NetworkKind.NONE -> blockWifi && blockMobile
    }

    @Synchronized
    private fun applyConfiguration(blocked: Set<String>, kind: NetworkKind) {
        val unchanged = blocked == appliedSet && (tunnel != null) == blocked.isNotEmpty()
        if (!unchanged) {
            if (blocked.isEmpty()) {
                closeTunnel()
                appliedSet = blocked
            } else if (!establish(blocked)) {
                return
            }
        }
        _status.update { it.copy(running = true, tunnelActive = tunnel != null, network = kind, blockedOnNetwork = blocked.size, error = null) }
        updateNotification(kind, blocked.size)
    }

    /** Returns false if the tunnel could not be created (consent revoked or another VPN active). */
    private fun establish(blocked: Set<String>): Boolean {
        val builder = Builder()
            .setSession(getString(R.string.vpn_session_name))
            .setMtu(MTU)
            .addAddress(TUN_V4, 32)
            .addRoute("0.0.0.0", 0)
            .addAddress(TUN_V6, 128)
            .addRoute("::", 0)
            .addDnsServer(TUN_DNS_V4)
            .setBlocking(false)
            .setConfigureIntent(Notifications.openAppIntent(this))
        builder.setMetered(false)

        var added = 0
        for (pkg in blocked) {
            try {
                builder.addAllowedApplication(pkg)
                added++
            } catch (_: PackageManager.NameNotFoundException) {
            }
        }
        if (added == 0) {
            closeTunnel()
            appliedSet = emptySet()
            return true
        }

        val newTunnel = try {
            builder.establish()
        } catch (e: Exception) {
            null
        }
        if (newTunnel == null) {
            _status.update { it.copy(error = "establish_failed") }
            appContainer.settings.update { it.copy(firewallEnabled = false) }
            shutdown()
            return false
        }

        // Swap tunnels: the new one is live before the old one closes, so blocked apps never leak.
        val oldTunnel = tunnel
        val oldReader = readerJob
        tunnel = newTunnel
        appliedSet = blocked
        logger.singleBlockedUid = if (blocked.size == 1) appContainer.appRepository.uidOf(blocked.first()) else null
        readerJob = startReader(newTunnel)
        oldReader?.cancel()
        closeQuietly(oldTunnel)
        return true
    }

    private fun startReader(pfd: ParcelFileDescriptor): Job = scope.launch {
        val input = FileInputStream(pfd.fileDescriptor)
        val output = FileOutputStream(pfd.fileDescriptor)
        val buffer = ByteArray(32 * 1024)
        var idle = 0
        while (isActive) {
            val n = try {
                input.read(buffer)
            } catch (_: IOException) {
                break
            }
            if (n < 0) break
            if (n == 0) {
                // Non-blocking fd: back off gradually while idle to save battery.
                idle = (idle + 1).coerceAtMost(5)
                delay(10L shl idle)
                continue
            }
            idle = 0
            handlePacket(buffer, n, output)
        }
    }

    /** Every packet that reaches this point belongs to a blocked app and is dropped. */
    private fun handlePacket(buffer: ByteArray, length: Int, output: FileOutputStream) {
        val pkt = PacketParser.parse(buffer, length) ?: return
        if (pkt.isDnsQuery) {
            val query = DnsParser.parseQuery(buffer, pkt.payloadOffset, pkt.payloadLength)
            logger.record(pkt, query?.name)
            if (query != null) {
                DnsBlockResponder.build(buffer, pkt, query)?.let { reply ->
                    try {
                        output.write(reply)
                    } catch (_: IOException) {
                    }
                }
            }
            return
        }
        if (pkt.isConnectionAttempt) logger.record(pkt, null)
    }

    private fun isInstalled(pkg: String): Boolean =
        runCatching { packageManager.getApplicationInfo(pkg, 0); true }.getOrDefault(false)

    private fun closeTunnel() {
        readerJob?.cancel()
        readerJob = null
        closeQuietly(tunnel)
        tunnel = null
    }

    private fun closeQuietly(pfd: ParcelFileDescriptor?) {
        try {
            pfd?.close()
        } catch (_: IOException) {
        }
    }

    private fun shutdown() {
        configJob?.cancel()
        configJob = null
        closeTunnel()
        appliedSet = null
        if (::tracker.isInitialized) tracker.stop()
        _status.value = FirewallStatus(running = false)
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    /** Called when the user revokes VPN consent or another VPN app takes over the VPN slot. */
    override fun onRevoke() {
        val c = appContainer
        c.settings.update { it.copy(firewallEnabled = false) }
        c.appScope.launch {
            c.alerts.raise(AlertEntry(type = AlertEntry.FIREWALL_STOPPED, severity = AlertEntry.DANGER))
        }
        shutdown()
        super.onRevoke()
    }

    override fun onDestroy() {
        configJob?.cancel()
        closeTunnel()
        if (::tracker.isInitialized) tracker.stop()
        if (::logger.isInitialized) logger.close()
        scope.cancel()
        _status.value = FirewallStatus(running = false)
        super.onDestroy()
    }

    // ---- Foreground notification ----

    private fun goForeground(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceCompat.startForeground(this, Notifications.ID_FIREWALL, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(Notifications.ID_FIREWALL, notification)
        }
    }

    private fun buildNotification(kind: NetworkKind, blocked: Int): Notification {
        val network = getString(
            when (kind) {
                NetworkKind.WIFI -> R.string.network_wifi
                NetworkKind.MOBILE -> R.string.network_mobile
                NetworkKind.OTHER -> R.string.network_other
                NetworkKind.NONE -> R.string.network_none
            },
        )
        return NotificationCompat.Builder(this, Notifications.CHANNEL_FIREWALL)
            .setSmallIcon(R.drawable.ic_stat_wardrion)
            .setColor(androidx.core.content.ContextCompat.getColor(this, R.color.teal_500))
            .setContentTitle(getString(R.string.fw_notification_title))
            .setContentText(getString(R.string.fw_notification_text, blocked, network))
            .setContentIntent(Notifications.openAppIntent(this))
            .setOngoing(true)
            .setSilent(true)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .build()
    }

    private fun updateNotification(kind: NetworkKind, blocked: Int) {
        try {
            NotificationManagerCompat.from(this).notify(Notifications.ID_FIREWALL, buildNotification(kind, blocked))
        } catch (_: SecurityException) {
        }
    }
}

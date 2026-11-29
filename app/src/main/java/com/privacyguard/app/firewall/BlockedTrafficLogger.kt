package com.privacyguard.app.firewall

import android.content.Context
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.os.Process
import com.privacyguard.app.data.db.FirewallDao
import com.privacyguard.app.data.db.FirewallLogEntry
import com.privacyguard.app.firewall.packet.IpProtocol
import com.privacyguard.app.firewall.packet.PacketInfo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.net.InetSocketAddress

/**
 * Attributes dropped packets to apps and writes them to the local log in batches.
 * Identical attempts within 10 s are merged to keep the log readable and cheap.
 */
class BlockedTrafficLogger(context: Context, private val dao: FirewallDao, scope: CoroutineScope) {
    private val cm = context.getSystemService(ConnectivityManager::class.java)
    private val pm: PackageManager = context.packageManager
    private val channel = Channel<FirewallLogEntry>(capacity = 512, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    private val recent = object : LinkedHashMap<String, Long>(256, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Long>?) = size > 1024
    }
    private val packageCache = HashMap<Int, String?>()

    @Volatile var enabled: Boolean = true
    @Volatile var networkLabel: String = "none"
    /** When exactly one app is routed into the tunnel, every packet must belong to it. */
    @Volatile var singleBlockedUid: Int? = null

    init {
        scope.launch {
            val batch = ArrayList<FirewallLogEntry>(64)
            for (first in channel) {
                batch += first
                while (batch.size < 200) batch += channel.tryReceive().getOrNull() ?: break
                runCatching { dao.insertLogs(batch.toList()) }
                batch.clear()
                delay(500)
            }
        }
    }

    fun record(pkt: PacketInfo, dnsName: String?) {
        if (!enabled) return
        val destination = pkt.destinationString()
        val key = if (dnsName != null) "dns|$dnsName" else "${pkt.protocol}|${pkt.sourcePort}|$destination|${pkt.destinationPort}"
        val now = System.currentTimeMillis()
        synchronized(recent) {
            val last = recent[key]
            if (last != null && now - last < DEDUPE_WINDOW_MS) return
            recent[key] = now
        }
        val uid = resolveUid(pkt)
        channel.trySend(
            FirewallLogEntry(
                timestamp = now,
                uid = uid,
                packageName = packageFor(uid),
                protocol = pkt.protocol,
                destination = destination,
                destinationPort = pkt.destinationPort,
                dnsQuery = dnsName,
                network = networkLabel,
            ),
        )
    }

    fun close() = channel.close()

    private fun resolveUid(pkt: PacketInfo): Int {
        if (pkt.protocol == IpProtocol.TCP || pkt.protocol == IpProtocol.UDP) {
            try {
                // Official API (Android 10+), callable by the active VPN app.
                val uid = cm.getConnectionOwnerUid(
                    pkt.protocol,
                    InetSocketAddress(pkt.sourceAddress(), pkt.sourcePort),
                    InetSocketAddress(pkt.destinationAddress(), pkt.destinationPort),
                )
                if (uid != Process.INVALID_UID) return uid
            } catch (_: Exception) {
            }
        }
        return singleBlockedUid ?: Process.INVALID_UID
    }

    private fun packageFor(uid: Int): String? {
        if (uid < 0) return null
        synchronized(packageCache) {
            return packageCache.getOrPut(uid) { pm.getPackagesForUid(uid)?.firstOrNull() }
        }
    }

    private companion object {
        const val DEDUPE_WINDOW_MS = 10_000L
    }
}

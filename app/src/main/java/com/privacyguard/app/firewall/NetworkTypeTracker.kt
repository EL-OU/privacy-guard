package com.privacyguard.app.firewall

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.ConcurrentHashMap

enum class NetworkKind { WIFI, MOBILE, OTHER, NONE }

/**
 * Tracks the underlying (non-VPN) networks so Wi-Fi and mobile rules can be applied separately.
 * Ethernet is treated like Wi-Fi. When both are up, Wi-Fi wins, matching Android's default routing.
 */
class NetworkTypeTracker(context: Context) {
    private val cm = context.getSystemService(ConnectivityManager::class.java)
    private val networks = ConcurrentHashMap<Network, NetworkCapabilities>()
    private val _kind = MutableStateFlow(NetworkKind.NONE)
    val kind: StateFlow<NetworkKind> = _kind.asStateFlow()
    private var registered = false

    private val callback = object : ConnectivityManager.NetworkCallback() {
        override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
            networks[network] = caps
            recompute()
        }

        override fun onLost(network: Network) {
            networks.remove(network)
            recompute()
        }
    }

    @Synchronized
    fun start() {
        if (registered) return
        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .addCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN)
            .build()
        cm.registerNetworkCallback(request, callback)
        registered = true
    }

    @Synchronized
    fun stop() {
        if (!registered) return
        runCatching { cm.unregisterNetworkCallback(callback) }
        registered = false
        networks.clear()
        _kind.value = NetworkKind.NONE
    }

    private fun recompute() {
        val all = networks.values
        _kind.value = when {
            all.any { it.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) || it.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) } -> NetworkKind.WIFI
            all.any { it.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) } -> NetworkKind.MOBILE
            all.isNotEmpty() -> NetworkKind.OTHER
            else -> NetworkKind.NONE
        }
    }
}

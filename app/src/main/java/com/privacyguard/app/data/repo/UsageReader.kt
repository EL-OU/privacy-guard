package com.privacyguard.app.data.repo

import android.Manifest
import android.app.AppOpsManager
import android.app.usage.NetworkStats
import android.app.usage.NetworkStatsManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.os.Process

class UidNetworkUsage {
    var wifiRx = 0L
    var wifiTx = 0L
    var mobileRx = 0L
    var mobileTx = 0L
    /** Bytes transferred while the app was not in the foreground (bucket state DEFAULT). */
    var backgroundBytes = 0L
    val wifiTotal get() = wifiRx + wifiTx
    val mobileTotal get() = mobileRx + mobileTx
    val total get() = wifiTotal + mobileTotal
}

data class AppActivity(
    val lastTimeUsed: Long,
    val foregroundMs: Long,
    val foregroundServiceMs: Long,
    val lastForegroundServiceUsed: Long,
)

/**
 * Reads per-UID data usage (NetworkStatsManager) and app activity (UsageStatsManager).
 * Both require the user to grant "Usage access" in system settings; without it the methods
 * return empty results and the UI explains how to grant access.
 */
class UsageReader(private val context: Context) {

    fun hasUsageAccess(): Boolean {
        val ops = context.getSystemService(AppOpsManager::class.java)
        val mode = ops.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
        return if (mode == AppOpsManager.MODE_DEFAULT) {
            context.checkSelfPermission(Manifest.permission.PACKAGE_USAGE_STATS) == PackageManager.PERMISSION_GRANTED
        } else {
            mode == AppOpsManager.MODE_ALLOWED
        }
    }

    fun networkUsage(start: Long, end: Long): Map<Int, UidNetworkUsage> {
        if (!hasUsageAccess()) return emptyMap()
        val nsm = context.getSystemService(NetworkStatsManager::class.java)
        val result = HashMap<Int, UidNetworkUsage>()
        accumulate(nsm, ConnectivityManager.TYPE_WIFI, start, end, result, wifi = true)
        accumulate(nsm, ConnectivityManager.TYPE_MOBILE, start, end, result, wifi = false)
        return result
    }

    @Suppress("DEPRECATION") // TYPE_WIFI/TYPE_MOBILE remain the NetworkStatsManager query keys.
    private fun accumulate(
        nsm: NetworkStatsManager, type: Int, start: Long, end: Long,
        into: MutableMap<Int, UidNetworkUsage>, wifi: Boolean,
    ) {
        val stats: NetworkStats = try {
            nsm.querySummary(type, null, start, end)
        } catch (_: Exception) {
            return
        }
        try {
            val bucket = NetworkStats.Bucket()
            while (stats.hasNextBucket()) {
                stats.getNextBucket(bucket)
                val usage = into.getOrPut(bucket.uid) { UidNetworkUsage() }
                if (wifi) {
                    usage.wifiRx += bucket.rxBytes; usage.wifiTx += bucket.txBytes
                } else {
                    usage.mobileRx += bucket.rxBytes; usage.mobileTx += bucket.txBytes
                }
                if (bucket.state == NetworkStats.Bucket.STATE_DEFAULT) {
                    usage.backgroundBytes += bucket.rxBytes + bucket.txBytes
                }
            }
        } finally {
            stats.close()
        }
    }

    fun activity(start: Long, end: Long): Map<String, AppActivity> {
        if (!hasUsageAccess()) return emptyMap()
        val usm = context.getSystemService(UsageStatsManager::class.java)
        return runCatching {
            usm.queryAndAggregateUsageStats(start, end).mapValues { (_, s) ->
                AppActivity(
                    lastTimeUsed = s.lastTimeUsed,
                    foregroundMs = s.totalTimeInForeground,
                    foregroundServiceMs = s.totalTimeForegroundServiceUsed,
                    lastForegroundServiceUsed = s.lastTimeForegroundServiceUsed,
                )
            }
        }.getOrDefault(emptyMap())
    }
}

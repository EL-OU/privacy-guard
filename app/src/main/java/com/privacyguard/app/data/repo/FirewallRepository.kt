package com.privacyguard.app.data.repo

import com.privacyguard.app.data.db.FirewallDao
import com.privacyguard.app.data.db.FirewallLogEntry
import com.privacyguard.app.data.db.FirewallRule
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class FirewallRepository(private val dao: FirewallDao) {

    val rules: Flow<Map<String, FirewallRule>> = dao.observeRules().map { list -> list.associateBy { it.packageName } }

    val logs: Flow<List<FirewallLogEntry>> = dao.observeLogs(1000)

    fun blockedCountSince(since: Long): Flow<Int> = dao.observeLogCountSince(since)

    suspend fun setRule(packageName: String, blockWifi: Boolean, blockMobile: Boolean) {
        if (!blockWifi && !blockMobile) dao.deleteRule(packageName)
        else dao.upsert(FirewallRule(packageName, blockWifi, blockMobile))
    }

    suspend fun blockAll(packageNames: Collection<String>) =
        dao.upsertAll(packageNames.map { FirewallRule(it, blockWifi = true, blockMobile = true) })

    suspend fun allowAll() = dao.clearRules()

    suspend fun clearLogs() = dao.clearLogs()

    suspend fun pruneLogs(before: Long) = dao.pruneLogs(before)
}

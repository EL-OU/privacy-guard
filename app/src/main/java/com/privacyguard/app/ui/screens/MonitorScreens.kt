@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.privacyguard.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.privacyguard.app.R
import com.privacyguard.app.data.db.AppEvent
import com.privacyguard.app.data.db.AppListEntry
import com.privacyguard.app.domain.PermissionCatalog
import com.privacyguard.app.domain.RiskLevel
import com.privacyguard.app.firewall.packet.IpProtocol
import com.privacyguard.app.ui.FirewallViewModel
import com.privacyguard.app.ui.MonitorViewModel
import com.privacyguard.app.ui.UsagePeriod
import com.privacyguard.app.ui.components.AppIcon
import com.privacyguard.app.ui.components.EmptyState
import com.privacyguard.app.ui.components.WardrionMood
import com.privacyguard.app.ui.components.LoadingBox
import com.privacyguard.app.ui.components.PgCard
import com.privacyguard.app.ui.components.RiskBadge
import com.privacyguard.app.ui.components.ScreenScaffold
import com.privacyguard.app.ui.components.Tag
import com.privacyguard.app.ui.theme.MonoSmall
import com.privacyguard.app.ui.theme.PgColors
import com.privacyguard.app.ui.util.SystemIntents
import com.privacyguard.app.ui.util.formatBytes
import com.privacyguard.app.ui.util.formatDateTime
import com.privacyguard.app.ui.util.openSafely

// ------------------------------------------------------------------ Firewall activity log

@Composable
fun FirewallLogScreen(vm: FirewallViewModel, onBack: () -> Unit) {
    val logs by vm.logs.collectAsStateWithLifecycle()
    val apps by vm.apps.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var confirm by remember { mutableStateOf(false) }
    val labels = remember(apps) { apps.orEmpty().associate { it.packageName to it.label } }

    if (confirm) {
        ConfirmDialog(R.string.clear_logs_confirm, onConfirm = { vm.clearLogs(); confirm = false }, onDismiss = { confirm = false })
    }

    ScreenScaffold(
        title = stringResource(R.string.activity_log),
        onBack = onBack,
        actions = { IconButton(onClick = { confirm = true }) { Icon(Icons.Outlined.DeleteSweep, stringResource(R.string.clear)) } },
    ) {
        val list = logs
        if (list == null) {
            LoadingBox(); return@ScreenScaffold
        }
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item { Text(stringResource(R.string.log_explanation), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            if (list.isEmpty()) item { EmptyState(stringResource(R.string.no_blocked_attempts), mood = WardrionMood.SLEEPING) }
            items(list, key = { it.id }) { e ->
                PgCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (e.packageName != null) AppIcon(e.packageName, 32.dp)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                e.packageName?.let { labels[it] ?: it } ?: stringResource(R.string.unknown_app_uid, e.uid),
                                style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                e.dnsQuery?.let { stringResource(R.string.dns_lookup, it) }
                                    ?: "${IpProtocol.name(e.protocol)} → ${e.destination}:${e.destinationPort}",
                                style = MonoSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(context.formatDateTime(e.timestamp) + " · " + e.network, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Tag(stringResource(R.string.blocked), PgColors.Red)
                    }
                }
            }
        }
    }
}

// ------------------------------------------------------------------ Network & data usage monitor

@Composable
fun NetworkMonitorScreen(vm: MonitorViewModel, onBack: () -> Unit, onOpenApp: (String) -> Unit) {
    val access by vm.hasUsageAccess.collectAsStateWithLifecycle()
    val usage by vm.usage.collectAsStateWithLifecycle()
    val period by vm.period.collectAsStateWithLifecycle()
    val context = LocalContext.current

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { vm.refreshAccess() }

    ScreenScaffold(title = stringResource(R.string.network_monitor), onBack = onBack) {
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item { Text(stringResource(R.string.network_monitor_desc), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            if (!access) {
                item { PgCard { UsageAccessPrompt { context.openSafely(SystemIntents.usageAccess()) } } }
                return@LazyColumn
            }
            item {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    UsagePeriod.entries.forEach { p ->
                        FilterChip(
                            selected = p == period, onClick = { vm.setPeriod(p) },
                            label = {
                                Text(stringResource(when (p) { UsagePeriod.DAY -> R.string.period_day; UsagePeriod.WEEK -> R.string.period_week; UsagePeriod.MONTH -> R.string.period_month }))
                            },
                        )
                    }
                }
            }
            val rows = usage
            when {
                rows == null -> item { LoadingBox(Modifier.padding(32.dp)) }
                rows.isEmpty() -> item { EmptyState(stringResource(R.string.no_usage_data)) }
                else -> {
                    item {
                        val wifi = rows.sumOf { it.usage.wifiTotal }
                        val mobile = rows.sumOf { it.usage.mobileTotal }
                        val bg = rows.sumOf { it.usage.backgroundBytes }
                        PgCard {
                            Row {
                                UsageTotal(stringResource(R.string.wifi), context.formatBytes(wifi), Modifier.weight(1f))
                                UsageTotal(stringResource(R.string.mobile_data), context.formatBytes(mobile), Modifier.weight(1f))
                                UsageTotal(stringResource(R.string.background_data), context.formatBytes(bg), Modifier.weight(1f))
                            }
                        }
                    }
                    items(rows, key = { it.uid }) { r ->
                        PgCard(onClick = r.packageName?.let { p -> { onOpenApp(p) } }) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (r.packageName != null) AppIcon(r.packageName, 32.dp)
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(r.label, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        stringResource(R.string.usage_line, context.formatBytes(r.usage.wifiTotal), context.formatBytes(r.usage.mobileTotal), context.formatBytes(r.usage.backgroundBytes)),
                                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Text(context.formatBytes(r.usage.total), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun UsageTotal(label: String, value: String, modifier: Modifier) {
    Column(modifier) {
        Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

// ------------------------------------------------------------------ Audit history

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(vm: MonitorViewModel, onBack: () -> Unit, onOpenApp: (String) -> Unit) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val audits by vm.audits.collectAsStateWithLifecycle()
    val changes by vm.permissionChanges.collectAsStateWithLifecycle()
    val events by vm.appEvents.collectAsStateWithLifecycle()
    val context = LocalContext.current

    ScreenScaffold(title = stringResource(R.string.audit_history), onBack = onBack) {
        Column {
            PrimaryTabRow(selectedTabIndex = tab) {
                listOf(R.string.tab_audits, R.string.tab_permission_changes, R.string.tab_installs).forEachIndexed { i, res ->
                    Tab(selected = tab == i, onClick = { tab = i }, text = { Text(stringResource(res), maxLines = 1) })
                }
            }
            LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                when (tab) {
                    0 -> {
                        val list = audits
                        if (list.isNullOrEmpty()) item { EmptyState(stringResource(R.string.no_history)) }
                        else items(list, key = { it.id }) { a ->
                            PgCard {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text(context.formatDateTime(a.timestamp), style = MaterialTheme.typography.bodyMedium)
                                        Text(
                                            stringResource(R.string.audit_line, a.totalApps, a.highCount + a.criticalCount, a.specialAccessCount),
                                            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    RiskBadge(RiskLevel.fromScore(a.deviceScore), a.deviceScore)
                                }
                            }
                        }
                    }
                    1 -> {
                        val list = changes
                        if (list.isNullOrEmpty()) item { EmptyState(stringResource(R.string.no_permission_changes)) }
                        else items(list, key = { it.id }) { ch ->
                            PgCard(onClick = { onOpenApp(ch.packageName) }) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    AppIcon(ch.packageName, 32.dp)
                                    Spacer(Modifier.width(10.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(ch.label, style = MaterialTheme.typography.bodyMedium)
                                        Text(PermissionCatalog.shortName(ch.permission), style = MonoSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text(context.formatDateTime(ch.timestamp), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Tag(
                                        stringResource(if (ch.granted) R.string.granted else R.string.revoked),
                                        if (ch.granted && ch.sensitive) PgColors.Orange else PgColors.Green400,
                                    )
                                }
                            }
                        }
                    }
                    else -> {
                        val list = events
                        if (list.isNullOrEmpty()) item { EmptyState(stringResource(R.string.no_install_events)) }
                        else items(list, key = { it.id }) { ev ->
                            PgCard(onClick = if (ev.type != AppEvent.REMOVED) ({ onOpenApp(ev.packageName) }) else null) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text(ev.label, style = MaterialTheme.typography.bodyMedium)
                                        Text(ev.packageName, style = MonoSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text(context.formatDateTime(ev.timestamp), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Tag(
                                        stringResource(
                                            when (ev.type) {
                                                AppEvent.INSTALLED -> R.string.event_installed
                                                AppEvent.UPDATED -> R.string.event_updated
                                                else -> R.string.event_removed
                                            },
                                        ),
                                        if (ev.type == AppEvent.INSTALLED) PgColors.Blue300 else MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// ------------------------------------------------------------------ Trusted / excluded lists

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppListsScreen(vm: MonitorViewModel, onBack: () -> Unit, onOpenApp: (String) -> Unit) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val trusted by vm.trustedEntries.collectAsStateWithLifecycle()
    val excluded by vm.excludedEntries.collectAsStateWithLifecycle()

    ScreenScaffold(title = stringResource(R.string.app_lists), onBack = onBack) {
        Column {
            PrimaryTabRow(selectedTabIndex = tab) {
                Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text(stringResource(R.string.trusted_apps)) })
                Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text(stringResource(R.string.excluded_apps)) })
            }
            val type = if (tab == 0) AppListEntry.TRUSTED else AppListEntry.EXCLUDED
            val list = if (tab == 0) trusted else excluded
            LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    Text(
                        stringResource(if (tab == 0) R.string.trusted_desc else R.string.excluded_desc),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (list.isNullOrEmpty()) item { EmptyState(stringResource(R.string.list_empty)) }
                else items(list, key = { it.packageName + it.listType }) { e ->
                    PgCard(onClick = { onOpenApp(e.packageName) }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            AppIcon(e.packageName, 32.dp)
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(vm.labelOf(e.packageName), style = MaterialTheme.typography.bodyMedium)
                                Text(e.packageName, style = MonoSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            TextButton(onClick = { vm.removeFromList(e.packageName, type) }) { Text(stringResource(R.string.remove)) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ConfirmDialog(message: Int, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        text = { Text(stringResource(message)) },
        confirmButton = { TextButton(onClick = onConfirm) { Text(stringResource(R.string.confirm)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}


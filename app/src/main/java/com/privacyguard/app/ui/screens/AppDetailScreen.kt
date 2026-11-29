@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.privacyguard.app.ui.screens

import android.app.admin.DevicePolicyManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.privacyguard.app.R
import com.privacyguard.app.admin.PolicyResult
import com.privacyguard.app.domain.PermissionCatalog
import com.privacyguard.app.domain.RiskReason
import com.privacyguard.app.ui.AppDetailViewModel
import com.privacyguard.app.ui.PgViewModels
import com.privacyguard.app.ui.components.AppIcon
import com.privacyguard.app.ui.components.InfoBanner
import com.privacyguard.app.ui.components.KeyValueRow
import com.privacyguard.app.ui.components.LoadingBox
import com.privacyguard.app.ui.components.PgCard
import com.privacyguard.app.ui.components.RiskBadge
import com.privacyguard.app.ui.components.ScoreGauge
import com.privacyguard.app.ui.components.ScreenScaffold
import com.privacyguard.app.ui.components.SectionHeader
import com.privacyguard.app.ui.components.Tag
import com.privacyguard.app.ui.components.rememberSnackbarHost
import com.privacyguard.app.ui.theme.MonoSmall
import com.privacyguard.app.ui.theme.PgColors
import com.privacyguard.app.ui.util.SystemIntents
import com.privacyguard.app.ui.util.explanationRes
import com.privacyguard.app.ui.util.formatBytes
import com.privacyguard.app.ui.util.formatDate
import com.privacyguard.app.ui.util.formatDateTime
import com.privacyguard.app.ui.util.formatDuration
import com.privacyguard.app.ui.util.icon
import com.privacyguard.app.ui.util.labelRes
import com.privacyguard.app.ui.util.openSafely
import com.privacyguard.app.ui.util.recommendationRes
import com.privacyguard.app.ui.util.titleRes
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AppDetailScreen(packageName: String, onBack: () -> Unit) {
    val vm: AppDetailViewModel = viewModel(key = "detail_$packageName", factory = PgViewModels.detailFactory(packageName))
    val report by vm.report.collectAsStateWithLifecycle()
    val rule by vm.rule.collectAsStateWithLifecycle()
    val firewallEnabled by vm.firewallEnabled.collectAsStateWithLifecycle()
    val usage by vm.usage.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbar = rememberSnackbarHost()
    val scope = rememberCoroutineScope()

    ScreenScaffold(
        title = report?.app?.label ?: packageName,
        onBack = onBack,
        snackbarHost = snackbar,
        actions = {
            IconButton(onClick = { vm.refresh() }) { Icon(Icons.Outlined.Refresh, stringResource(R.string.refresh)) }
        },
    ) {
        val r = report
        if (r == null) {
            LoadingBox(); return@ScreenScaffold
        }
        val app = r.app
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {

            // ---- Identity ----
            item {
                PgCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        AppIcon(app.packageName, 56.dp)
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(app.label, style = MaterialTheme.typography.titleLarge)
                            Text(app.packageName, style = MonoSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                stringResource(R.string.version_fmt, app.versionName ?: "?", app.versionCode),
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Tag(stringResource(if (app.isSystem) R.string.system else R.string.user_app))
                        if (!app.enabled) Tag(stringResource(R.string.disabled_app), PgColors.Amber)
                        if (r.trusted) Tag(stringResource(R.string.trusted), PgColors.Amber)
                        if (r.excluded) Tag(stringResource(R.string.excluded))
                    }
                }
            }

            // ---- Risk score and explanation ----
            item {
                PgCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ScoreGauge(r.risk.score, r.risk.level, size = 104.dp, stroke = 10.dp)
                        Spacer(Modifier.width(14.dp))
                        Column {
                            Text(stringResource(R.string.privacy_risk), style = MaterialTheme.typography.titleMedium)
                            RiskBadge(r.risk.level)
                            Spacer(Modifier.height(6.dp))
                            Text(stringResource(R.string.score_disclaimer), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    if (r.risk.factors.isNotEmpty()) {
                        Spacer(Modifier.height(12.dp))
                        Text(stringResource(R.string.why_this_score), style = MaterialTheme.typography.titleSmall)
                        r.risk.factors.forEach { f ->
                            Spacer(Modifier.height(8.dp))
                            Row {
                                Text(
                                    if (f.points >= 0) "+${f.points}" else "${f.points}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (f.points >= 0) PgColors.Orange else PgColors.Green400,
                                    modifier = Modifier.width(40.dp),
                                )
                                Column(Modifier.weight(1f)) {
                                    Text(stringResource(f.reason.titleRes()), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                    val extra = if (f.reason == RiskReason.UNEXPECTED_FOR_CATEGORY) {
                                        " (" + f.groups.map { stringResource(it.labelRes()) }.joinToString(", ") + ")"
                                    } else ""
                                    Text(stringResource(f.reason.explanationRes()) + extra, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    } else {
                        Spacer(Modifier.height(8.dp))
                        Text(stringResource(R.string.no_risk_factors), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }

            // ---- Recommended actions ----
            item {
                val recs = r.risk.factors.mapNotNull { it.reason.recommendationRes() }.distinct()
                PgCard {
                    Text(stringResource(R.string.recommended_actions), style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    if (recs.isEmpty() || r.trusted) {
                        Text(
                            stringResource(if (r.trusted) R.string.rec_trusted else R.string.rec_none),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    if (!r.trusted) recs.forEach { res ->
                        Row(Modifier.padding(vertical = 3.dp)) {
                            Icon(Icons.Outlined.CheckCircle, null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(res), style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }

            // ---- Quick actions ----
            item {
                PgCard {
                    Text(stringResource(R.string.quick_actions), style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        ActionChip(R.string.action_app_settings, Icons.Outlined.Settings) { context.openSafely(SystemIntents.appDetails(app.packageName)) }
                        ActionChip(R.string.action_permission_settings, Icons.Outlined.Lock) { context.openSafely(SystemIntents.appDetails(app.packageName)) }
                        if (app.hasInternet) {
                            ActionChip(if (rule?.blocksAll == true) R.string.action_unblock_network else R.string.action_block_network, Icons.Outlined.Block) {
                                if (rule?.blocksAll == true) vm.setRule(false, false) else vm.setRule(true, true)
                            }
                        }
                        if (!app.isSystem) {
                            ActionChip(R.string.action_uninstall, Icons.Outlined.Delete) { context.openSafely(SystemIntents.uninstall(app.packageName), null) }
                        }
                        ActionChip(if (r.trusted) R.string.action_untrust else R.string.action_trust, if (r.trusted) Icons.Outlined.StarBorder else Icons.Outlined.Star) { vm.setTrusted(!r.trusted) }
                        ActionChip(if (r.excluded) R.string.action_include else R.string.action_exclude, Icons.Outlined.VisibilityOff) { vm.setExcluded(!r.excluded) }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(stringResource(R.string.permission_settings_note), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            // ---- Permissions ----
            item {
                PgCard {
                    Text(stringResource(R.string.permissions), style = MaterialTheme.typography.titleMedium)
                    Text(
                        stringResource(R.string.perm_summary, app.requestedPermissions.size, app.grantedPermissions.size, app.dangerousPermissions.size),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    SectionHeader(stringResource(R.string.granted_sensitive))
                    if (app.grantedDangerous.isEmpty()) Text(stringResource(R.string.none), style = MaterialTheme.typography.bodySmall)
                    app.grantedDangerous.sorted().forEach { PermissionLine(it, granted = true) }
                    if (app.deniedDangerous.isNotEmpty()) {
                        SectionHeader(stringResource(R.string.requested_not_granted))
                        app.deniedDangerous.sorted().forEach { PermissionLine(it, granted = false) }
                    }
                    var showAll by remember { mutableStateOf(false) }
                    val others = app.requestedPermissions.filter { it !in app.dangerousPermissions }.sorted()
                    if (others.isNotEmpty()) {
                        TextButton(onClick = { showAll = !showAll }) {
                            Text(stringResource(if (showAll) R.string.hide_other_permissions else R.string.show_other_permissions, others.size))
                        }
                        if (showAll) others.forEach {
                            Text(it, style = MonoSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 1.dp))
                        }
                    }
                }
            }

            // ---- Special access ----
            item {
                val s = app.special
                PgCard {
                    Text(stringResource(R.string.special_access), style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(4.dp))
                    SpecialLine(R.string.sa_accessibility, s.accessibilityEnabled, true) { context.openSafely(SystemIntents.accessibility()) }
                    SpecialLine(R.string.sa_notification_listener, s.notificationListenerEnabled, true) { context.openSafely(SystemIntents.notificationListeners()) }
                    SpecialLine(R.string.sa_device_admin, s.deviceAdminActive, true) { context.openSafely(SystemIntents.security()) }
                    SpecialLine(R.string.sa_vpn, s.providesVpnService, false) { context.openSafely(SystemIntents.vpnSettings()) }
                    SpecialLine(R.string.sa_all_files, s.allFilesAccessRequested, false) { context.openSafely(SystemIntents.allFilesAccess(app.packageName)) }
                    SpecialLine(R.string.sa_overlay, s.overlayRequested, false) { context.openSafely(SystemIntents.overlay(app.packageName)) }
                    SpecialLine(R.string.sa_install_packages, s.installPackagesRequested, false) { context.openSafely(SystemIntents.unknownSources(app.packageName)) }
                    SpecialLine(R.string.sa_usage_stats, s.usageStatsRequested, false) { context.openSafely(SystemIntents.usageAccess()) }
                    Spacer(Modifier.height(4.dp))
                    Text(stringResource(R.string.special_access_note), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            // ---- Network ----
            item {
                PgCard {
                    Text(stringResource(R.string.network_access), style = MaterialTheme.typography.titleMedium)
                    KeyValueRow(stringResource(R.string.internet_permission), stringResource(if (app.hasInternet) R.string.yes else R.string.no))
                    if (app.hasInternet) {
                        Spacer(Modifier.height(6.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = rule?.blockWifi == true,
                                onClick = { vm.setRule(!(rule?.blockWifi ?: false), rule?.blockMobile ?: false) },
                                label = { Text(stringResource(R.string.block_wifi)) },
                                leadingIcon = { Icon(Icons.Outlined.Block, null, Modifier.size(16.dp)) },
                            )
                            FilterChip(
                                selected = rule?.blockMobile == true,
                                onClick = { vm.setRule(rule?.blockWifi ?: false, !(rule?.blockMobile ?: false)) },
                                label = { Text(stringResource(R.string.block_mobile)) },
                                leadingIcon = { Icon(Icons.Outlined.Block, null, Modifier.size(16.dp)) },
                            )
                        }
                        if (rule != null && !firewallEnabled) {
                            Spacer(Modifier.height(6.dp))
                            InfoBanner(stringResource(R.string.rule_inactive_firewall_off), icon = Icons.Outlined.WarningAmber, tint = PgColors.Amber)
                        }
                    }
                    val u = usage
                    Spacer(Modifier.height(8.dp))
                    when {
                        u == null -> Unit
                        !u.accessGranted -> UsageAccessPrompt { context.openSafely(SystemIntents.usageAccess()) }
                        else -> {
                            SectionHeader(stringResource(R.string.data_usage_30d))
                            val n = u.network
                            KeyValueRow(stringResource(R.string.wifi), if (n == null) "—" else "↓ ${context.formatBytes(n.wifiRx)}  ↑ ${context.formatBytes(n.wifiTx)}")
                            KeyValueRow(stringResource(R.string.mobile_data), if (n == null) "—" else "↓ ${context.formatBytes(n.mobileRx)}  ↑ ${context.formatBytes(n.mobileTx)}")
                            KeyValueRow(stringResource(R.string.background_data), if (n == null) "—" else context.formatBytes(n.backgroundBytes))
                        }
                    }
                }
            }

            // ---- Background activity ----
            item {
                val a = usage?.activity
                PgCard {
                    Text(stringResource(R.string.background_activity), style = MaterialTheme.typography.titleMedium)
                    KeyValueRow(stringResource(R.string.battery_unrestricted), stringResource(if (app.special.batteryOptimizationIgnored) R.string.yes else R.string.no))
                    if (usage?.accessGranted == true) {
                        KeyValueRow(stringResource(R.string.last_used), a?.let { context.formatDateTime(it.lastTimeUsed) } ?: "—")
                        KeyValueRow(stringResource(R.string.foreground_time_30d), a?.let { formatDuration(it.foregroundMs) } ?: "—")
                        KeyValueRow(stringResource(R.string.fgs_time_30d), a?.let { formatDuration(it.foregroundServiceMs) } ?: "—")
                        KeyValueRow(stringResource(R.string.last_fgs), a?.let { context.formatDateTime(it.lastForegroundServiceUsed) } ?: "—")
                    }
                    Text(stringResource(R.string.background_note), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            // ---- Technical identity ----
            item {
                PgCard {
                    Text(stringResource(R.string.app_identity), style = MaterialTheme.typography.titleMedium)
                    KeyValueRow(stringResource(R.string.installed_on), context.formatDate(app.firstInstallTime))
                    KeyValueRow(stringResource(R.string.updated_on), context.formatDate(app.lastUpdateTime))
                    KeyValueRow(stringResource(R.string.installer), app.installerPackage ?: stringResource(R.string.unknown_installer))
                    KeyValueRow("UID", app.uid.toString())
                    KeyValueRow(stringResource(R.string.target_sdk), app.targetSdk.toString())
                    KeyValueRow(stringResource(R.string.category), app.category.name.lowercase().replaceFirstChar { it.uppercase() })
                }
            }

            // ---- Device Owner policy controls ----
            if (vm.isDeviceOwner && !app.isSystem && app.grantedDangerous.isNotEmpty()) {
                item {
                    PgCard {
                        Text(stringResource(R.string.device_owner_controls), style = MaterialTheme.typography.titleMedium)
                        Text(stringResource(R.string.device_owner_controls_desc), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        HorizontalDivider(Modifier.padding(vertical = 8.dp))
                        (app.dangerousPermissions).sorted().forEach { perm ->
                            var state by remember(perm) { mutableIntStateOf(vm.policyState(perm)) }
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                                Text(PermissionCatalog.shortName(perm), style = MonoSmall, modifier = Modifier.weight(1f))
                                if (state == DevicePolicyManager.PERMISSION_GRANT_STATE_DENIED) {
                                    TextButton(onClick = {
                                        scope.launch {
                                            val res = vm.resetPolicy(perm)
                                            state = vm.policyState(perm)
                                            snackbar.showSnackbar(context.getString(policyMessage(res)))
                                        }
                                    }) { Text(stringResource(R.string.policy_reset)) }
                                } else {
                                    TextButton(onClick = {
                                        scope.launch {
                                            val res = vm.denyByPolicy(perm)
                                            state = vm.policyState(perm)
                                            snackbar.showSnackbar(context.getString(policyMessage(res)))
                                        }
                                    }) { Text(stringResource(R.string.policy_deny)) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun policyMessage(r: PolicyResult) = when (r) {
    PolicyResult.APPLIED -> R.string.policy_applied
    PolicyResult.REJECTED -> R.string.policy_rejected
    PolicyResult.NOT_DEVICE_OWNER -> R.string.policy_not_owner
}

@Composable
private fun ActionChip(label: Int, icon: ImageVector, onClick: () -> Unit) {
    AssistChip(onClick = onClick, label = { Text(stringResource(label)) }, leadingIcon = { Icon(icon, null, Modifier.size(18.dp)) })
}

@Composable
private fun PermissionLine(permission: String, granted: Boolean) {
    val group = PermissionCatalog.groupOf(permission)
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 3.dp)) {
        if (group != null) {
            Icon(group.icon(), null, tint = if (granted) PgColors.Orange else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
        } else {
            Spacer(Modifier.size(18.dp))
        }
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            Text(group?.let { stringResource(it.labelRes()) } ?: PermissionCatalog.shortName(permission), style = MaterialTheme.typography.bodyMedium)
            Text(permission, style = MonoSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Tag(stringResource(if (granted) R.string.granted else R.string.denied), if (granted) PgColors.Orange else PgColors.Green400)
    }
}

@Composable
private fun SpecialLine(label: Int, active: Boolean, isActiveState: Boolean, onOpen: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
        Text(stringResource(label), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Tag(
            stringResource(
                when {
                    !active -> R.string.no
                    isActiveState -> R.string.enabled
                    else -> R.string.requested
                },
            ),
            if (active) PgColors.Orange else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (active) {
            IconButton(onClick = onOpen) { Icon(Icons.AutoMirrored.Outlined.OpenInNew, stringResource(R.string.open_settings), Modifier.size(18.dp)) }
        } else {
            Spacer(Modifier.width(48.dp))
        }
    }
}

@Composable
fun UsageAccessPrompt(onGrant: () -> Unit) {
    InfoBanner(stringResource(R.string.usage_access_needed))
    Spacer(Modifier.height(6.dp))
    OutlinedButton(onClick = onGrant) { Text(stringResource(R.string.grant_usage_access)) }
}

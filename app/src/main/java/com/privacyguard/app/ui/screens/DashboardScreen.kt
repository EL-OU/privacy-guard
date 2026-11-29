package com.privacyguard.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Contacts
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.NewReleases
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.Policy
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.privacyguard.app.R
import com.privacyguard.app.domain.PermissionGroup
import com.privacyguard.app.domain.RiskLevel
import com.privacyguard.app.firewall.FirewallVpnService
import com.privacyguard.app.ui.AppsViewModel
import com.privacyguard.app.ui.components.DonutChart
import com.privacyguard.app.ui.components.HorizontalBars
import com.privacyguard.app.ui.components.IconBubble
import com.privacyguard.app.ui.components.LoadingBox
import com.privacyguard.app.ui.components.PgCard
import com.privacyguard.app.ui.components.ScoreGauge
import com.privacyguard.app.ui.components.ScreenScaffold
import com.privacyguard.app.ui.components.SectionHeader
import com.privacyguard.app.ui.components.StatCard
import com.privacyguard.app.ui.theme.PgColors
import com.privacyguard.app.ui.theme.color
import com.privacyguard.app.ui.util.icon
import com.privacyguard.app.ui.util.labelRes

@Composable
fun DashboardScreen(
    vm: AppsViewModel,
    onOpenGroup: (PermissionGroup) -> Unit,
    onOpenApps: (String?) -> Unit,
    onOpenApp: (String) -> Unit,
    onOpenScanner: () -> Unit,
    onOpenFirewall: () -> Unit,
) {
    val stats by vm.dashboard.collectAsStateWithLifecycle()
    val scanning by vm.scanning.collectAsStateWithLifecycle()
    val fw by FirewallVpnService.status.collectAsStateWithLifecycle()

    ScreenScaffold(
        title = stringResource(R.string.app_name),
        actions = {
            IconButton(onClick = { vm.refresh() }, enabled = !scanning) {
                Icon(Icons.Outlined.Refresh, contentDescription = stringResource(R.string.refresh))
            }
        },
    ) {
        val s = stats
        if (s == null) {
            LoadingBox(); return@ScreenScaffold
        }
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (scanning) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }

            item {
                Text(stringResource(R.string.app_tagline), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary)
            }
            item {
                PgCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ScoreGauge(s.deviceScore, s.deviceLevel)
                        Spacer(Modifier.width(16.dp))
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(R.string.device_risk_score), style = MaterialTheme.typography.titleMedium)
                            Text(
                                stringResource(R.string.apps_analyzed, s.totalApps),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(10.dp))
                            Button(onClick = onOpenScanner) {
                                Icon(Icons.Outlined.Policy, null)
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.run_privacy_scan))
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(stringResource(R.string.score_disclaimer), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            item {
                PgCard(onClick = onOpenFirewall) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconBubble(Icons.Outlined.Shield, if (fw.running) PgColors.Green400 else MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(R.string.firewall), style = MaterialTheme.typography.titleMedium)
                            Text(
                                if (fw.running) stringResource(R.string.fw_status_active_short, fw.blockedOnNetwork)
                                else stringResource(R.string.fw_status_off),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            item { SectionHeader(stringResource(R.string.overview)) }

            val cards: List<StatSpec> = listOf(
                StatSpec(R.string.stat_total_apps, s.totalApps, Icons.Outlined.Apps, MaterialThemeColor.Primary) { onOpenApps(null) },
                StatSpec(R.string.stat_camera, s.camera, Icons.Outlined.PhotoCamera, MaterialThemeColor.Primary) { onOpenGroup(PermissionGroup.CAMERA) },
                StatSpec(R.string.stat_microphone, s.microphone, Icons.Outlined.Mic, MaterialThemeColor.Primary) { onOpenGroup(PermissionGroup.MICROPHONE) },
                StatSpec(R.string.stat_location, s.location, Icons.Outlined.LocationOn, MaterialThemeColor.Primary) { onOpenGroup(PermissionGroup.LOCATION) },
                StatSpec(R.string.stat_background_location, s.backgroundLocation, Icons.Outlined.MyLocation, MaterialThemeColor.Warning) { onOpenGroup(PermissionGroup.LOCATION) },
                StatSpec(R.string.stat_contacts_sms, s.contactsOrSms, Icons.Outlined.Contacts, MaterialThemeColor.Primary) { onOpenGroup(PermissionGroup.CONTACTS) },
                StatSpec(R.string.stat_storage, s.storage, Icons.Outlined.Folder, MaterialThemeColor.Primary) { onOpenGroup(PermissionGroup.STORAGE) },
                StatSpec(R.string.stat_internet, s.internet, Icons.Outlined.Public, MaterialThemeColor.Primary, onOpenFirewall),
                StatSpec(R.string.stat_excessive, s.excessive, Icons.Outlined.WarningAmber, MaterialThemeColor.Danger, onOpenScanner),
                StatSpec(R.string.stat_recent, s.recentlyInstalled, Icons.Outlined.NewReleases, MaterialThemeColor.Secondary) { onOpenApps(AppFilter.RECENT.name) },
            )
            items(cards.chunked(2)) { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    row.forEach { spec ->
                        StatCard(
                            title = stringResource(spec.title),
                            value = spec.value.toString(),
                            icon = spec.icon,
                            tint = spec.tint.resolve(),
                            onClick = spec.onClick,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (row.size == 1) Spacer(Modifier.weight(1f))
                }
            }

            item { SectionHeader(stringResource(R.string.risk_distribution)) }
            item {
                PgCard {
                    DonutChart(
                        RiskLevel.entries.reversed().map { level ->
                            stringResource(level.labelRes()) to ((s.levelCounts[level] ?: 0) to level.color())
                        },
                    )
                }
            }

            item { SectionHeader(stringResource(R.string.permission_exposure)) }
            item {
                val groups = s.groupCounts.entries.sortedByDescending { it.value }.take(8)
                PgCard {
                    HorizontalBars(
                        rows = groups.map { Triple(stringResource(it.key.labelRes()), it.value, it.key.icon()) },
                        max = s.totalApps,
                        onClick = { index -> onOpenGroup(groups[index].key) },
                    )
                }
            }

            if (s.topRisks.isNotEmpty()) {
                item { SectionHeader(stringResource(R.string.top_risks)) }
                items(s.topRisks, key = { it.app.packageName }) { r -> AppRow(r, onClick = { onOpenApp(r.app.packageName) }) }
            }
        }
    }
}

private enum class MaterialThemeColor { Primary, Secondary, Warning, Danger }

@Composable
private fun MaterialThemeColor.resolve() = when (this) {
    MaterialThemeColor.Primary -> MaterialTheme.colorScheme.primary
    MaterialThemeColor.Secondary -> MaterialTheme.colorScheme.secondary
    MaterialThemeColor.Warning -> PgColors.Amber
    MaterialThemeColor.Danger -> PgColors.Red
}

private class StatSpec(
    val title: Int,
    val value: Int,
    val icon: ImageVector,
    val tint: MaterialThemeColor,
    val onClick: () -> Unit,
)


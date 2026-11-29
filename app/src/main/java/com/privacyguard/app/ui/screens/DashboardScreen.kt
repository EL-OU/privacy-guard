package com.privacyguard.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Contacts
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.NewReleases
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.Policy
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.privacyguard.app.R
import com.privacyguard.app.domain.PermissionGroup
import com.privacyguard.app.domain.RiskLevel
import com.privacyguard.app.firewall.FirewallVpnService
import com.privacyguard.app.ui.AppsViewModel
import com.privacyguard.app.ui.MonitorViewModel
import com.privacyguard.app.ui.components.DonutChart
import com.privacyguard.app.ui.components.HorizontalBars
import com.privacyguard.app.ui.components.LoadingBox
import com.privacyguard.app.ui.components.PgCard
import com.privacyguard.app.ui.components.ScreenScaffold
import com.privacyguard.app.ui.components.SectionHeader
import com.privacyguard.app.ui.components.SpeechBubble
import com.privacyguard.app.ui.components.StatCard
import com.privacyguard.app.ui.components.Wardrion
import com.privacyguard.app.ui.components.WardrionMood
import com.privacyguard.app.ui.components.realmDoodles
import com.privacyguard.app.ui.theme.PgColors
import com.privacyguard.app.ui.theme.color
import com.privacyguard.app.ui.util.icon
import com.privacyguard.app.ui.util.labelRes
import java.util.Calendar

@Composable
fun DashboardScreen(
    vm: AppsViewModel,
    monitor: MonitorViewModel,
    onOpenGroup: (PermissionGroup) -> Unit,
    onOpenApps: (String?) -> Unit,
    onOpenApp: (String) -> Unit,
    onOpenScanner: () -> Unit,
    onOpenFirewall: () -> Unit,
    onOpenPermissions: () -> Unit,
    onOpenAlerts: () -> Unit,
) {
    val stats by vm.dashboard.collectAsStateWithLifecycle()
    val scanning by vm.scanning.collectAsStateWithLifecycle()
    val fw by FirewallVpnService.status.collectAsStateWithLifecycle()
    val unread by monitor.unreadAlerts.collectAsStateWithLifecycle()
    val alerts by monitor.alerts.collectAsStateWithLifecycle()
    val greeting = remember {
        when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
            in 5..11 -> R.string.greeting_morning
            in 12..17 -> R.string.greeting_afternoon
            else -> R.string.greeting_evening
        }
    }

    ScreenScaffold(
        title = stringResource(greeting),
        actions = {
            IconButton(onClick = onOpenAlerts) {
                BadgedBox(badge = { if (unread > 0) Badge { Text(if (unread > 9) "9+" else "$unread") } }) {
                    Icon(Icons.Outlined.Notifications, contentDescription = stringResource(R.string.alerts_title))
                }
            }
            IconButton(onClick = { vm.refresh() }, enabled = !scanning) {
                Icon(Icons.Outlined.Refresh, contentDescription = stringResource(R.string.refresh))
            }
        },
    ) {
        val s = stats
        if (s == null) {
            LoadingBox(); return@ScreenScaffold
        }
        val critical = s.levelCounts[RiskLevel.CRITICAL] ?: 0
        val high = s.levelCounts[RiskLevel.HIGH] ?: 0
        val mood = when {
            scanning -> WardrionMood.SCANNING
            critical > 0 || unread > 0 -> WardrionMood.ALERT
            fw.running -> WardrionMood.GUARDING
            high > 0 -> WardrionMood.CALM
            else -> WardrionMood.CHEER
        }
        val message = when {
            scanning -> stringResource(R.string.msg_scanning)
            critical > 0 -> stringResource(R.string.msg_critical, critical)
            unread > 0 -> stringResource(R.string.msg_new_alerts, unread)
            high > 0 -> stringResource(R.string.msg_review_high, high)
            else -> stringResource(R.string.msg_all_clear)
        }

        LazyColumn(contentPadding = PaddingValues(16.dp, 0.dp, 16.dp, 16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            item {
                Text(stringResource(R.string.app_tagline), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary)
            }
            if (scanning) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }

            // ---- Hero: Wardrion and the realm's risk score ----
            item {
                Surface(color = PgColors.Teal, shape = RoundedCornerShape(28.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.realmDoodles().padding(18.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(stringResource(R.string.device_risk_score), style = MaterialTheme.typography.labelLarge, color = PgColors.Sand)
                                Text("${s.deviceScore}", style = MaterialTheme.typography.displayMedium, fontWeight = FontWeight.Bold, color = Color.White)
                                Surface(color = PgColors.Ink.copy(alpha = 0.35f), shape = RoundedCornerShape(50)) {
                                    Text(
                                        stringResource(s.deviceLevel.labelRes()),
                                        color = s.deviceLevel.color(),
                                        style = MaterialTheme.typography.labelLarge,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                                    )
                                }
                                Spacer(Modifier.height(6.dp))
                                Text(stringResource(R.string.apps_analyzed, s.totalApps), style = MaterialTheme.typography.bodySmall, color = PgColors.Sand)
                            }
                            Wardrion(mood, size = 136.dp)
                        }
                        Spacer(Modifier.height(10.dp))
                        SpeechBubble(message, Modifier.fillMaxWidth())
                        Spacer(Modifier.height(12.dp))
                        Button(
                            onClick = onOpenScanner,
                            colors = ButtonDefaults.buttonColors(containerColor = PgColors.Ink, contentColor = PgColors.Sand),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(Icons.Outlined.Policy, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.run_privacy_scan))
                        }
                    }
                }
            }

            // ---- Quick actions ----
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    QuickAction(Icons.Outlined.Policy, R.string.qa_scan, onClick = onOpenScanner)
                    QuickAction(Icons.Outlined.Shield, R.string.qa_firewall, active = fw.running, onClick = onOpenFirewall)
                    QuickAction(Icons.Outlined.AdminPanelSettings, R.string.qa_permissions, onClick = onOpenPermissions)
                    QuickAction(Icons.Outlined.Notifications, R.string.qa_alerts, badge = unread, onClick = onOpenAlerts)
                }
            }

            // ---- Recent alerts ----
            val recent = alerts.orEmpty().take(3)
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SectionHeader(stringResource(R.string.recent_alerts), Modifier.weight(1f))
                    TextButton(onClick = onOpenAlerts) { Text(stringResource(R.string.see_all)) }
                }
            }
            if (recent.isEmpty()) {
                item {
                    PgCard {
                        Text(stringResource(R.string.alerts_empty), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            } else {
                items(recent, key = { "alert_${it.id}" }) { a -> AlertRow(a, onOpenApp) }
            }

            item { SectionHeader(stringResource(R.string.overview)) }
            val cards: List<StatSpec> = listOf(
                StatSpec(R.string.stat_total_apps, s.totalApps, Icons.Outlined.Apps, Tone.Primary) { onOpenApps(null) },
                StatSpec(R.string.stat_camera, s.camera, Icons.Outlined.PhotoCamera, Tone.Primary) { onOpenGroup(PermissionGroup.CAMERA) },
                StatSpec(R.string.stat_microphone, s.microphone, Icons.Outlined.Mic, Tone.Primary) { onOpenGroup(PermissionGroup.MICROPHONE) },
                StatSpec(R.string.stat_location, s.location, Icons.Outlined.LocationOn, Tone.Primary) { onOpenGroup(PermissionGroup.LOCATION) },
                StatSpec(R.string.stat_background_location, s.backgroundLocation, Icons.Outlined.MyLocation, Tone.Warning) { onOpenGroup(PermissionGroup.LOCATION) },
                StatSpec(R.string.stat_contacts_sms, s.contactsOrSms, Icons.Outlined.Contacts, Tone.Primary) { onOpenGroup(PermissionGroup.CONTACTS) },
                StatSpec(R.string.stat_storage, s.storage, Icons.Outlined.Folder, Tone.Primary) { onOpenGroup(PermissionGroup.STORAGE) },
                StatSpec(R.string.stat_internet, s.internet, Icons.Outlined.Public, Tone.Primary, onOpenFirewall),
                StatSpec(R.string.stat_excessive, s.excessive, Icons.Outlined.WarningAmber, Tone.Danger, onOpenScanner),
                StatSpec(R.string.stat_recent, s.recentlyInstalled, Icons.Outlined.NewReleases, Tone.Secondary) { onOpenApps(AppFilter.RECENT.name) },
            )
            items(cards.chunked(2)) { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    row.forEach { spec ->
                        StatCard(
                            title = stringResource(spec.title),
                            value = spec.value.toString(),
                            icon = spec.icon,
                            tint = spec.tone.resolve(),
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

/** Tall rounded quick-action button, in the style of the reference design. */
@Composable
private fun QuickAction(icon: ImageVector, label: Int, active: Boolean = false, badge: Int = 0, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(76.dp)) {
        Surface(
            onClick = onClick,
            shape = RoundedCornerShape(30.dp),
            color = if (active) PgColors.Teal else MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.5.dp, PgColors.Teal),
            modifier = Modifier.size(width = 62.dp, height = 72.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                BadgedBox(badge = { if (badge > 0) Badge { Text(if (badge > 9) "9+" else "$badge") } }) {
                    Icon(icon, contentDescription = null, tint = if (active) Color.White else MaterialTheme.colorScheme.primary, modifier = Modifier.size(26.dp))
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(stringResource(label), style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

private enum class Tone { Primary, Secondary, Warning, Danger }

@Composable
private fun Tone.resolve() = when (this) {
    Tone.Primary -> MaterialTheme.colorScheme.primary
    Tone.Secondary -> MaterialTheme.colorScheme.secondary
    Tone.Warning -> PgColors.Amber
    Tone.Danger -> PgColors.Red
}

private class StatSpec(
    val title: Int,
    val value: Int,
    val icon: ImageVector,
    val tone: Tone,
    val onClick: () -> Unit,
)


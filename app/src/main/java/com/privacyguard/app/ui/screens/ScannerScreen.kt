package com.privacyguard.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Accessibility
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Policy
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material.icons.outlined.VpnKey
import androidx.compose.material3.AssistChip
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.privacyguard.app.R
import com.privacyguard.app.domain.AppReport
import com.privacyguard.app.domain.Perm
import com.privacyguard.app.domain.RiskLevel
import com.privacyguard.app.ui.AppsViewModel
import com.privacyguard.app.ui.components.AppIcon
import com.privacyguard.app.ui.components.DonutChart
import com.privacyguard.app.ui.components.IconBubble
import com.privacyguard.app.ui.components.InfoBanner
import com.privacyguard.app.ui.components.LoadingBox
import com.privacyguard.app.ui.components.PgCard
import com.privacyguard.app.ui.components.RiskBadge
import com.privacyguard.app.ui.components.ScreenScaffold
import com.privacyguard.app.ui.components.SectionHeader
import com.privacyguard.app.ui.components.WardrionMood
import com.privacyguard.app.ui.components.WardrionSays
import com.privacyguard.app.ui.theme.PgColors
import com.privacyguard.app.ui.theme.color
import com.privacyguard.app.ui.util.SystemIntents
import com.privacyguard.app.ui.util.formatDateTime
import com.privacyguard.app.ui.util.labelRes
import com.privacyguard.app.ui.util.openSafely
import com.privacyguard.app.ui.util.titleRes

private class Finding(
    val title: Int,
    val icon: ImageVector,
    val apps: List<AppReport>,
    val settings: (() -> android.content.Intent)?,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ScannerScreen(vm: AppsViewModel, onOpenApp: (String) -> Unit, onOpenHistory: () -> Unit) {
    val reports by vm.analyzedReports.collectAsStateWithLifecycle()
    val running by vm.auditRunning.collectAsStateWithLifecycle()
    val lastAudit by vm.lastAudit.collectAsStateWithLifecycle()
    val context = LocalContext.current

    ScreenScaffold(
        title = stringResource(R.string.nav_scanner),
        actions = { IconButton(onClick = onOpenHistory) { Icon(Icons.Outlined.History, stringResource(R.string.audit_history)) } },
    ) {
        val all = reports
        if (all == null) {
            LoadingBox(); return@ScreenScaffold
        }
        val findings = listOf(
            Finding(R.string.finding_accessibility, Icons.Outlined.Accessibility, all.filter { it.app.special.accessibilityEnabled }) { SystemIntents.accessibility() },
            Finding(R.string.finding_notification_access, Icons.Outlined.NotificationsActive, all.filter { it.app.special.notificationListenerEnabled }) { SystemIntents.notificationListeners() },
            Finding(R.string.finding_device_admin, Icons.Outlined.AdminPanelSettings, all.filter { it.app.special.deviceAdminActive }) { SystemIntents.security() },
            Finding(R.string.finding_vpn, Icons.Outlined.VpnKey, all.filter { it.app.special.providesVpnService }) { SystemIntents.vpnSettings() },
            Finding(R.string.finding_background_location, Icons.Outlined.MyLocation, all.filter { it.app.isGranted(Perm.BACKGROUND_LOCATION) }) { SystemIntents.location() },
            Finding(R.string.finding_camera_mic, Icons.Outlined.Videocam, all.filter { it.app.isGranted(Perm.CAMERA) && it.app.isGranted(Perm.RECORD_AUDIO) }, null),
            Finding(R.string.finding_broad_files, Icons.Outlined.Folder, all.filter { it.app.special.allFilesAccessRequested || it.app.isGranted(Perm.WRITE_EXTERNAL_STORAGE) }, null),
            Finding(R.string.finding_overlay, Icons.Outlined.Layers, all.filter { it.app.special.overlayRequested && !it.app.isSystem }, null),
        )
        val review = all.filter { it.risk.level >= RiskLevel.HIGH && !it.trusted }.sortedByDescending { it.risk.score }

        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                val audit = lastAudit
                val mood = when {
                    running -> WardrionMood.SCANNING
                    audit == null -> WardrionMood.CALM
                    review.isEmpty() -> WardrionMood.CHEER
                    else -> WardrionMood.ALERT
                }
                val message = when {
                    running -> stringResource(R.string.msg_scanning)
                    audit == null -> stringResource(R.string.msg_scan_intro)
                    review.isEmpty() -> stringResource(R.string.msg_scan_done_clear)
                    else -> stringResource(R.string.msg_scan_done_issues, review.size)
                }
                PgCard {
                    WardrionSays(mood, message, size = 110.dp)
                    Spacer(Modifier.height(8.dp))
                    Text(stringResource(R.string.scanner_title), style = MaterialTheme.typography.titleMedium)
                    Text(stringResource(R.string.scanner_desc), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(12.dp))
                    if (running) LinearProgressIndicator(Modifier.fillMaxWidth())
                    else Button(onClick = { vm.runAudit() }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.start_scan)) }
                    lastAudit?.let { a ->
                        Spacer(Modifier.height(8.dp))
                        Text(
                            stringResource(R.string.last_scan_fmt, context.formatDateTime(a.record.timestamp)),
                            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (!a.diff.isEmpty) {
                            Text(
                                stringResource(R.string.changes_since_last, a.diff.installed.size, a.diff.removed.size, a.diff.permissionChanges.size),
                                style = MaterialTheme.typography.bodySmall, color = PgColors.Amber,
                            )
                        }
                    }
                }
            }
            item { InfoBanner(stringResource(R.string.not_malware_disclaimer)) }

            item {
                PgCard {
                    DonutChart(RiskLevel.entries.reversed().map { l -> stringResource(l.labelRes()) to (all.count { it.risk.level == l } to l.color()) })
                }
            }

            item { SectionHeader(stringResource(R.string.special_access_findings)) }
            items(findings, key = { it.title }) { f ->
                PgCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconBubble(f.icon, if (f.apps.isEmpty()) PgColors.Green400 else PgColors.Orange, 36.dp)
                        Spacer(Modifier.width(10.dp))
                        Text(stringResource(f.title), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                        Text("${f.apps.size}", style = MaterialTheme.typography.titleMedium)
                        val s = f.settings
                        if (s != null && f.apps.isNotEmpty()) {
                            IconButton(onClick = { context.openSafely(s()) }) { Icon(Icons.AutoMirrored.Outlined.OpenInNew, stringResource(R.string.open_settings), Modifier.size(18.dp)) }
                        }
                    }
                    if (f.apps.isNotEmpty()) {
                        Spacer(Modifier.height(6.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            f.apps.take(12).forEach { r ->
                                AssistChip(
                                    onClick = { onOpenApp(r.app.packageName) },
                                    label = { Text(r.app.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                    leadingIcon = { AppIcon(r.app.packageName, 18.dp) },
                                )
                            }
                            if (f.apps.size > 12) Text("+${f.apps.size - 12}", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }

            item { SectionHeader(stringResource(R.string.apps_to_review, review.size)) }
            if (review.isEmpty()) item { Text(stringResource(R.string.nothing_to_review), style = MaterialTheme.typography.bodySmall) }
            items(review, key = { "review_" + it.app.packageName }) { r ->
                PgCard(onClick = { onOpenApp(r.app.packageName) }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        AppIcon(r.app.packageName, 36.dp)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(r.app.label, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                r.risk.factors.filter { it.points > 0 }.take(3).map { stringResource(it.reason.titleRes()) }.joinToString(" · "),
                                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2,
                            )
                        }
                        RiskBadge(r.risk.level, r.risk.score)
                    }
                }
            }
        }
    }
}

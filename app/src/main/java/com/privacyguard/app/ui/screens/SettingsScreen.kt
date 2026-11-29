@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.privacyguard.app.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.privacyguard.app.BuildConfig
import com.privacyguard.app.R
import com.privacyguard.app.data.repo.ThemeMode
import com.privacyguard.app.ui.SettingsViewModel
import com.privacyguard.app.ui.components.InfoBanner
import com.privacyguard.app.ui.components.PgCard
import com.privacyguard.app.ui.components.ScreenScaffold
import com.privacyguard.app.ui.components.SectionHeader
import com.privacyguard.app.ui.components.Tag
import com.privacyguard.app.ui.components.rememberSnackbarHost
import com.privacyguard.app.ui.theme.MonoSmall
import com.privacyguard.app.ui.theme.PgColors
import com.privacyguard.app.ui.util.SystemIntents
import com.privacyguard.app.ui.util.openSafely
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    vm: SettingsViewModel,
    onOpenHistory: () -> Unit,
    onOpenLists: () -> Unit,
    onOpenLog: () -> Unit,
) {
    val s by vm.settings.collectAsStateWithLifecycle()
    val usageAccess by vm.hasUsageAccess.collectAsStateWithLifecycle()
    val deviceOwner by vm.isDeviceOwner.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbar = rememberSnackbarHost()
    val scope = rememberCoroutineScope()
    var confirm by remember { mutableStateOf<Int?>(null) }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { vm.refreshStatus() }

    fun exportDone(ok: Boolean) {
        scope.launch { snackbar.showSnackbar(context.getString(if (ok) R.string.export_done else R.string.export_failed)) }
    }
    val jsonLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) scope.launch { exportDone(vm.export(uri, json = true)) }
    }
    val csvLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) scope.launch { exportDone(vm.export(uri, json = false)) }
    }
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    val stamp = remember { SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(Date()) }

    confirm?.let { msg ->
        ConfirmDialog(msg, onConfirm = {
            if (msg == R.string.clear_logs_confirm) vm.clearFirewallLogs()
            if (msg == R.string.clear_history_confirm) vm.clearHistory()
            if (msg == R.string.clear_device_owner_confirm) vm.clearDeviceOwner()
            confirm = null
        }, onDismiss = { confirm = null })
    }

    ScreenScaffold(title = stringResource(R.string.nav_settings), snackbarHost = snackbar) {
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {

            item { SectionHeader(stringResource(R.string.appearance)) }
            item {
                PgCard {
                    Text(stringResource(R.string.theme), style = MaterialTheme.typography.titleSmall)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(ThemeMode.DARK to R.string.theme_dark, ThemeMode.LIGHT to R.string.theme_light, ThemeMode.SYSTEM to R.string.theme_system).forEach { (m, res) ->
                            FilterChip(selected = s.themeMode == m, onClick = { vm.update { it.copy(themeMode = m) } }, label = { Text(stringResource(res)) })
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(stringResource(R.string.language), style = MaterialTheme.typography.titleSmall)
                    val current = AppCompatDelegate.getApplicationLocales().toLanguageTags().substringBefore('-').ifEmpty { null }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(null to R.string.language_system, "en" to R.string.language_en, "fr" to R.string.language_fr, "ar" to R.string.language_ar).forEach { (tag, res) ->
                            FilterChip(
                                selected = current == tag,
                                onClick = {
                                    AppCompatDelegate.setApplicationLocales(
                                        if (tag == null) LocaleListCompat.getEmptyLocaleList() else LocaleListCompat.forLanguageTags(tag),
                                    )
                                },
                                label = { Text(stringResource(res)) },
                            )
                        }
                    }
                }
            }

            item { SectionHeader(stringResource(R.string.scanning)) }
            item {
                PgCard {
                    SwitchRow(R.string.include_system_apps, R.string.include_system_apps_desc, s.includeSystemApps) { v -> vm.update { it.copy(includeSystemApps = v) } }
                    HorizontalDivider(Modifier.padding(vertical = 8.dp))
                    SwitchRow(R.string.alerts, R.string.alerts_desc, s.alertsEnabled) { v -> vm.update { it.copy(alertsEnabled = v) } }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        TextButton(onClick = { notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }) { Text(stringResource(R.string.allow_notifications)) }
                    }
                    HorizontalDivider(Modifier.padding(vertical = 8.dp))
                    Text(stringResource(R.string.scan_interval), style = MaterialTheme.typography.titleSmall)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(6, 12, 24).forEach { h ->
                            FilterChip(selected = s.scanIntervalHours == h, onClick = { vm.setScanInterval(h) }, label = { Text(stringResource(R.string.hours_fmt, h)) })
                        }
                    }
                }
            }

            item { SectionHeader(stringResource(R.string.firewall)) }
            item {
                PgCard {
                    SwitchRow(R.string.firewall_logging, R.string.firewall_logging_desc, s.firewallLogging) { v -> vm.update { it.copy(firewallLogging = v) } }
                    HorizontalDivider(Modifier.padding(vertical = 8.dp))
                    Text(stringResource(R.string.log_retention), style = MaterialTheme.typography.titleSmall)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(1, 7, 30).forEach { d ->
                            FilterChip(selected = s.logRetentionDays == d, onClick = { vm.update { it.copy(logRetentionDays = d) } }, label = { Text(stringResource(R.string.days_fmt, d)) })
                        }
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = onOpenLog) { Text(stringResource(R.string.activity_log)) }
                        TextButton(onClick = { context.openSafely(SystemIntents.vpnSettings()) }) { Text(stringResource(R.string.always_on)) }
                    }
                }
            }

            item { SectionHeader(stringResource(R.string.authorizations)) }
            item {
                PgCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(R.string.usage_access), style = MaterialTheme.typography.titleSmall)
                            Text(stringResource(R.string.usage_access_desc), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Tag(stringResource(if (usageAccess) R.string.granted else R.string.not_granted), if (usageAccess) PgColors.Green400 else PgColors.Amber)
                    }
                    TextButton(onClick = { context.openSafely(SystemIntents.usageAccess()) }) { Text(stringResource(R.string.open_settings)) }
                    HorizontalDivider(Modifier.padding(vertical = 8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(R.string.device_owner_mode), style = MaterialTheme.typography.titleSmall)
                            Text(stringResource(R.string.device_owner_desc), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Tag(stringResource(if (deviceOwner) R.string.enabled else R.string.not_enabled), if (deviceOwner) PgColors.Green400 else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (!deviceOwner) {
                        Text("adb shell dpm set-device-owner ${BuildConfig.APPLICATION_ID}/com.privacyguard.app.admin.PrivacyGuardAdminReceiver", style = MonoSmall, modifier = Modifier.padding(top = 6.dp))
                    } else {
                        TextButton(onClick = { confirm = R.string.clear_device_owner_confirm }) { Text(stringResource(R.string.clear_device_owner)) }
                    }
                }
            }

            item { SectionHeader(stringResource(R.string.data_and_reports)) }
            item {
                PgCard {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { jsonLauncher.launch("wardrion-report-$stamp.json") }) { Text(stringResource(R.string.export_json)) }
                        OutlinedButton(onClick = { csvLauncher.launch("wardrion-report-$stamp.csv") }) { Text(stringResource(R.string.export_csv)) }
                    }
                    Text(stringResource(R.string.export_note), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    HorizontalDivider(Modifier.padding(vertical = 8.dp))
                    LinkRow(R.string.audit_history, onOpenHistory)
                    LinkRow(R.string.app_lists, onOpenLists)
                    HorizontalDivider(Modifier.padding(vertical = 8.dp))
                    TextButton(onClick = { confirm = R.string.clear_logs_confirm }) { Text(stringResource(R.string.clear_firewall_logs), color = PgColors.Red) }
                    TextButton(onClick = { confirm = R.string.clear_history_confirm }) { Text(stringResource(R.string.clear_history), color = PgColors.Red) }
                }
            }

            item { SectionHeader(stringResource(R.string.privacy_of_this_app)) }
            item {
                Text(stringResource(R.string.app_name) + " · " + stringResource(R.string.app_tagline), style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(8.dp))
                InfoBanner(stringResource(R.string.privacy_statement))
                Spacer(Modifier.height(8.dp))
                Text(stringResource(R.string.version_label, BuildConfig.VERSION_NAME), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun SwitchRow(title: Int, desc: Int, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(title), style = MaterialTheme.typography.titleSmall)
            Text(stringResource(desc), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun LinkRow(title: Int, onClick: () -> Unit) {
    Text(
        stringResource(title),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 10.dp),
    )
}

@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.privacyguard.app.ui.screens

import android.app.Activity
import android.net.VpnService
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.DataUsage
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.VpnKey
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.privacyguard.app.R
import com.privacyguard.app.firewall.FirewallVpnService
import com.privacyguard.app.firewall.NetworkKind
import com.privacyguard.app.ui.FirewallRow
import com.privacyguard.app.ui.FirewallViewModel
import com.privacyguard.app.ui.components.AppIcon
import com.privacyguard.app.ui.components.EmptyState
import com.privacyguard.app.ui.components.IconBubble
import com.privacyguard.app.ui.components.InfoBanner
import com.privacyguard.app.ui.components.LoadingBox
import com.privacyguard.app.ui.components.PgCard
import com.privacyguard.app.ui.components.ScreenScaffold
import com.privacyguard.app.ui.components.Tag
import com.privacyguard.app.ui.components.SpeechBubble
import com.privacyguard.app.ui.components.Wardrion
import com.privacyguard.app.ui.components.WardrionMood
import com.privacyguard.app.ui.components.rememberSnackbarHost
import com.privacyguard.app.ui.theme.PgColors
import com.privacyguard.app.ui.util.SystemIntents
import com.privacyguard.app.ui.util.openSafely

@Composable
fun FirewallScreen(vm: FirewallViewModel, onOpenLog: () -> Unit, onOpenNetwork: () -> Unit, onOpenApp: (String) -> Unit) {
    val context = LocalContext.current
    val enabled by vm.enabled.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val status by FirewallVpnService.status.collectAsStateWithLifecycle()
    val rows by vm.rows.collectAsStateWithLifecycle()
    val blockedToday by vm.blockedToday.collectAsStateWithLifecycle()
    val query by vm.query.collectAsStateWithLifecycle()
    val showSystem by vm.showSystem.collectAsStateWithLifecycle()
    val snackbar = rememberSnackbarHost()
    var showExplain by remember { mutableStateOf(false) }
    var showLimits by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    var consentDenied by remember { mutableStateOf(false) }

    val consentLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            vm.setEnabledFlag(true)
            FirewallVpnService.start(context)
        } else {
            consentDenied = true
        }
    }

    fun turnOn() {
        consentDenied = false
        val intent = VpnService.prepare(context)
        if (intent == null) {
            vm.setEnabledFlag(true)
            FirewallVpnService.start(context)
        } else {
            consentLauncher.launch(intent)
        }
    }

    // Keep the service in sync with the saved setting (e.g. after the app was force-stopped).
    LaunchedEffect(enabled, status.running) {
        if (enabled && !status.running && VpnService.prepare(context) == null) FirewallVpnService.start(context)
    }

    if (showExplain) {
        AlertDialog(
            onDismissRequest = { showExplain = false },
            icon = { Icon(Icons.Outlined.VpnKey, null) },
            title = { Text(stringResource(R.string.vpn_explain_title)) },
            text = { Text(stringResource(R.string.vpn_explain_text)) },
            confirmButton = {
                TextButton(onClick = { showExplain = false; vm.markVpnExplained(); turnOn() }) { Text(stringResource(R.string.continue_label)) }
            },
            dismissButton = { TextButton(onClick = { showExplain = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }

    ScreenScaffold(
        title = stringResource(R.string.nav_firewall),
        snackbarHost = snackbar,
        actions = {
            Box {
                IconButton(onClick = { menu = true }) { Icon(Icons.Outlined.MoreVert, stringResource(R.string.more)) }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(text = { Text(stringResource(R.string.block_all_listed)) }, onClick = { menu = false; vm.blockAllVisible() })
                    DropdownMenuItem(text = { Text(stringResource(R.string.allow_all)) }, onClick = { menu = false; vm.allowAll() })
                    DropdownMenuItem(
                        text = { Text(stringResource(if (showSystem) R.string.hide_system_apps else R.string.show_system_apps)) },
                        onClick = { menu = false; vm.showSystem.value = !showSystem },
                    )
                }
            }
        },
    ) {
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                PgCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Wardrion(if (status.running) WardrionMood.GUARDING else WardrionMood.SLEEPING, size = 88.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(R.string.firewall_protection), style = MaterialTheme.typography.titleMedium)
                            Text(
                                when {
                                    !status.running -> stringResource(R.string.fw_status_off)
                                    status.tunnelActive -> stringResource(R.string.fw_status_active, status.blockedOnNetwork, networkLabel(status.network))
                                    else -> stringResource(R.string.fw_status_idle, networkLabel(status.network))
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = enabled && status.running,
                            onCheckedChange = { on ->
                                if (on) {
                                    if (settings.vpnExplained) turnOn() else showExplain = true
                                } else {
                                    vm.setEnabledFlag(false)
                                    FirewallVpnService.stop(context)
                                }
                            },
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    SpeechBubble(
                        when {
                            !status.running -> stringResource(R.string.msg_fw_off)
                            status.blockedOnNetwork == 0 -> stringResource(R.string.msg_fw_ready)
                            else -> stringResource(R.string.msg_fw_on, status.blockedOnNetwork)
                        },
                        Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(10.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Tag(stringResource(R.string.blocked_today, blockedToday), PgColors.Orange)
                        Tag(stringResource(R.string.no_external_server), PgColors.Green400)
                    }
                    Spacer(Modifier.height(10.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        AssistChip(onClick = onOpenLog, label = { Text(stringResource(R.string.activity_log)) }, leadingIcon = { Icon(Icons.Outlined.History, null, Modifier.size(18.dp)) })
                        AssistChip(onClick = onOpenNetwork, label = { Text(stringResource(R.string.network_monitor)) }, leadingIcon = { Icon(Icons.Outlined.DataUsage, null, Modifier.size(18.dp)) })
                        AssistChip(onClick = { context.openSafely(SystemIntents.vpnSettings()) }, label = { Text(stringResource(R.string.always_on)) }, leadingIcon = { Icon(Icons.Outlined.VpnKey, null, Modifier.size(18.dp)) })
                    }
                    if (consentDenied) {
                        Spacer(Modifier.height(8.dp))
                        InfoBanner(stringResource(R.string.vpn_consent_denied), tint = PgColors.Red)
                    }
                    if (status.error != null) {
                        Spacer(Modifier.height(8.dp))
                        InfoBanner(stringResource(R.string.vpn_establish_failed), tint = PgColors.Red)
                    }
                }
            }

            item {
                PgCard(onClick = { showLimits = !showLimits }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.fw_how_it_works), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                        Icon(if (showLimits) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore, null)
                    }
                    AnimatedVisibility(showLimits) {
                        Text(stringResource(R.string.fw_limitations), style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 8.dp))
                    }
                }
            }

            item {
                OutlinedTextField(
                    value = query,
                    onValueChange = { vm.query.value = it },
                    leadingIcon = { Icon(Icons.Outlined.Search, null) },
                    placeholder = { Text(stringResource(R.string.search_apps)) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            val list = rows
            when {
                list == null -> item { LoadingBox(Modifier.height(200.dp)) }
                list.isEmpty() -> item { EmptyState(stringResource(R.string.no_apps_match)) }
                else -> items(list, key = { it.app.packageName }) { row ->
                    FirewallAppRow(row, onOpenApp = { onOpenApp(row.app.packageName) }) { wifi, mobile ->
                        vm.setRule(row.app.packageName, wifi, mobile)
                    }
                }
            }
        }
    }
}

@Composable
fun networkLabel(kind: NetworkKind): String = stringResource(
    when (kind) {
        NetworkKind.WIFI -> R.string.network_wifi
        NetworkKind.MOBILE -> R.string.network_mobile
        NetworkKind.OTHER -> R.string.network_other
        NetworkKind.NONE -> R.string.network_none
    },
)

@Composable
private fun FirewallAppRow(row: FirewallRow, onOpenApp: () -> Unit, onChange: (Boolean, Boolean) -> Unit) {
    val wifi = row.rule?.blockWifi == true
    val mobile = row.rule?.blockMobile == true
    PgCard(onClick = onOpenApp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AppIcon(row.app.packageName, 36.dp)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(row.app.label, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    stringResource(
                        when {
                            wifi && mobile -> R.string.fw_blocked_all
                            wifi -> R.string.fw_blocked_wifi
                            mobile -> R.string.fw_blocked_mobile
                            else -> R.string.fw_allowed
                        },
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (wifi || mobile) PgColors.Red else PgColors.Green400,
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = wifi, onClick = { onChange(!wifi, mobile) },
                label = { Text(stringResource(R.string.block_wifi)) },
                leadingIcon = if (wifi) ({ Icon(Icons.Outlined.Block, null, Modifier.size(16.dp)) }) else null,
            )
            FilterChip(
                selected = mobile, onClick = { onChange(wifi, !mobile) },
                label = { Text(stringResource(R.string.block_mobile)) },
                leadingIcon = if (mobile) ({ Icon(Icons.Outlined.Block, null, Modifier.size(16.dp)) }) else null,
            )
        }
    }
}

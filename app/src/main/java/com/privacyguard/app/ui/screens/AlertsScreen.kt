package com.privacyguard.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.NewReleases
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material.icons.outlined.VpnKey
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.privacyguard.app.R
import com.privacyguard.app.data.db.AlertEntry
import com.privacyguard.app.monitor.AlertText
import com.privacyguard.app.ui.MonitorViewModel
import com.privacyguard.app.ui.components.EmptyState
import com.privacyguard.app.ui.components.IconBubble
import com.privacyguard.app.ui.components.LoadingBox
import com.privacyguard.app.ui.components.PgCard
import com.privacyguard.app.ui.components.ScreenScaffold
import com.privacyguard.app.ui.components.WardrionMood
import com.privacyguard.app.ui.components.WardrionSays
import com.privacyguard.app.ui.theme.PgColors
import com.privacyguard.app.ui.util.formatDateTime

@Composable
fun AlertsScreen(vm: MonitorViewModel, onBack: () -> Unit, onOpenApp: (String) -> Unit) {
    val alerts by vm.alerts.collectAsStateWithLifecycle()
    val unread by vm.unreadAlerts.collectAsStateWithLifecycle()
    var confirm by remember { mutableStateOf(false) }

    // Alerts stay highlighted while the screen is open and count as read once you leave it.
    DisposableEffect(Unit) { onDispose { vm.markAlertsRead() } }

    if (confirm) {
        ConfirmDialog(R.string.clear_alerts_confirm, onConfirm = { vm.clearAlerts(); confirm = false }, onDismiss = { confirm = false })
    }

    ScreenScaffold(
        title = stringResource(R.string.alerts_title),
        onBack = onBack,
        actions = { IconButton(onClick = { confirm = true }) { Icon(Icons.Outlined.DeleteSweep, stringResource(R.string.clear)) } },
    ) {
        val list = alerts
        if (list == null) {
            LoadingBox(); return@ScreenScaffold
        }
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                WardrionSays(
                    mood = if (unread > 0) WardrionMood.ALERT else WardrionMood.CALM,
                    message = if (unread > 0) stringResource(R.string.msg_new_alerts, unread) else stringResource(R.string.msg_alerts_quiet),
                )
            }
            if (list.isEmpty()) item { EmptyState(stringResource(R.string.alerts_empty), mood = WardrionMood.SLEEPING) }
            items(list, key = { it.id }) { a -> AlertRow(a, onOpenApp) }
        }
    }
}

/** One alert, used in the inbox and on the dashboard. */
@Composable
fun AlertRow(a: AlertEntry, onOpenApp: (String) -> Unit) {
    val context = LocalContext.current
    val tint = when (a.severity) {
        AlertEntry.DANGER -> PgColors.Red
        AlertEntry.WARN -> PgColors.Amber
        else -> PgColors.Green400
    }
    val icon = when (a.type) {
        AlertEntry.PERMISSION_GAINED -> Icons.Outlined.AdminPanelSettings
        AlertEntry.SPECIAL_ACCESS -> Icons.Outlined.VpnKey
        AlertEntry.RISKY_INSTALL -> Icons.Outlined.NewReleases
        AlertEntry.RISK_RISING -> Icons.AutoMirrored.Outlined.TrendingUp
        else -> Icons.Outlined.Shield
    }
    val pkg = a.packageName
    PgCard(onClick = if (pkg != null && a.type != AlertEntry.FIREWALL_STOPPED) ({ onOpenApp(pkg) }) else null) {
        Row(verticalAlignment = Alignment.Top) {
            IconBubble(icon, tint, 38.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    AlertText.title(context, a),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = if (a.isRead) FontWeight.Medium else FontWeight.Bold,
                )
                Text(AlertText.body(context, a), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(context.formatDateTime(a.timestamp), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (!a.isRead) {
                Box(Modifier.size(9.dp).clip(CircleShape).background(tint))
            }
        }
    }
}

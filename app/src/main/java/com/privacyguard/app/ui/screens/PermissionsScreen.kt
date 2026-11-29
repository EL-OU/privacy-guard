package com.privacyguard.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.privacyguard.app.R
import com.privacyguard.app.domain.AppReport
import com.privacyguard.app.domain.Perm
import com.privacyguard.app.domain.PermissionCatalog
import com.privacyguard.app.domain.PermissionGroup
import com.privacyguard.app.ui.AppsViewModel
import com.privacyguard.app.ui.components.AppIcon
import com.privacyguard.app.ui.components.IconBubble
import com.privacyguard.app.ui.components.InfoBanner
import com.privacyguard.app.ui.components.LoadingBox
import com.privacyguard.app.ui.components.PgCard
import com.privacyguard.app.ui.components.ScreenScaffold
import com.privacyguard.app.ui.components.Tag
import com.privacyguard.app.ui.theme.MonoSmall
import com.privacyguard.app.ui.theme.PgColors
import com.privacyguard.app.ui.util.SystemIntents
import com.privacyguard.app.ui.util.icon
import com.privacyguard.app.ui.util.labelRes
import com.privacyguard.app.ui.util.openSafely

@Composable
fun PermissionsScreen(vm: AppsViewModel, initialGroup: PermissionGroup?, onOpenApp: (String) -> Unit) {
    val reports by vm.analyzedReports.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var expanded by rememberSaveable { mutableStateOf(initialGroup?.name) }

    ScreenScaffold(title = stringResource(R.string.nav_permissions)) {
        val all = reports
        if (all == null) {
            LoadingBox(); return@ScreenScaffold
        }
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                InfoBanner(stringResource(R.string.permission_center_banner))
                Spacer(Modifier.height(6.dp))
                OutlinedButton(onClick = { context.openSafely(SystemIntents.privacy()) }) {
                    Text(stringResource(R.string.open_permission_manager))
                }
            }
            items(PermissionGroup.entries, key = { it.name }) { group ->
                val holders = all.filter { holds(it, group) }
                val requestedOnly = all.count { group in it.app.requestedGroups && !holds(it, group) }
                val isOpen = expanded == group.name
                PgCard(onClick = { expanded = if (isOpen) null else group.name }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconBubble(group.icon(), if (holders.isNotEmpty() && group != PermissionGroup.NOTIFICATIONS) PgColors.Orange else MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(group.labelRes()), style = MaterialTheme.typography.titleMedium)
                            Text(
                                if (group == PermissionGroup.CLIPBOARD) stringResource(R.string.clipboard_not_observable_short)
                                else stringResource(R.string.group_summary, holders.size, requestedOnly),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Icon(if (isOpen) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore, null)
                    }
                    AnimatedVisibility(isOpen) {
                        Column(Modifier.padding(top = 8.dp)) {
                            when {
                                group == PermissionGroup.CLIPBOARD -> Text(stringResource(R.string.clipboard_explanation), style = MaterialTheme.typography.bodySmall)
                                holders.isEmpty() -> Text(stringResource(R.string.no_apps_have_access), style = MaterialTheme.typography.bodySmall)
                                else -> {
                                    if (group == PermissionGroup.LOCATION) {
                                        val bg = holders.count { it.app.isGranted(Perm.BACKGROUND_LOCATION) }
                                        if (bg > 0) InfoBanner(stringResource(R.string.background_location_count, bg), tint = PgColors.Amber)
                                    }
                                    holders.sortedBy { it.app.label.lowercase() }.forEach { r ->
                                        HorizontalDivider(Modifier.padding(vertical = 6.dp))
                                        GroupAppRow(r, group, onOpenApp = { onOpenApp(r.app.packageName) }) {
                                            context.openSafely(
                                                if (group == PermissionGroup.NOTIFICATIONS) SystemIntents.appNotifications(r.app.packageName)
                                                else SystemIntents.appDetails(r.app.packageName),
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
    }
}

private fun holds(r: AppReport, g: PermissionGroup): Boolean =
    g in r.app.grantedGroups || (g == PermissionGroup.STORAGE && r.app.special.allFilesAccessRequested)

@Composable
private fun GroupAppRow(r: AppReport, group: PermissionGroup, onOpenApp: () -> Unit, onManage: () -> Unit) {
    val perms = r.app.grantedPermissions.filter { PermissionCatalog.groupOf(it) == group }.map { PermissionCatalog.shortName(it) } +
        (if (group == PermissionGroup.STORAGE && r.app.special.allFilesAccessRequested && Perm.MANAGE_EXTERNAL_STORAGE !in r.app.grantedPermissions) listOf("MANAGE_EXTERNAL_STORAGE*") else emptyList())
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        TextButton(onClick = onOpenApp, modifier = Modifier.weight(1f), contentPadding = PaddingValues(0.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                AppIcon(r.app.packageName, 32.dp)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(r.app.label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(perms.joinToString(", "), style = MonoSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
                }
                if (r.app.isSystem) Tag(stringResource(R.string.system))
            }
        }
        TextButton(onClick = onManage) { Text(stringResource(R.string.manage)) }
    }
}

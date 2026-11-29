@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.privacyguard.app.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.privacyguard.app.R
import com.privacyguard.app.domain.AppReport
import com.privacyguard.app.domain.DashboardStats
import com.privacyguard.app.domain.RiskLevel
import com.privacyguard.app.ui.AppsViewModel
import com.privacyguard.app.ui.components.AppIcon
import com.privacyguard.app.ui.components.EmptyState
import com.privacyguard.app.ui.components.LoadingBox
import com.privacyguard.app.ui.components.PgCard
import com.privacyguard.app.ui.components.RiskBadge
import com.privacyguard.app.ui.components.ScreenScaffold
import com.privacyguard.app.ui.components.Tag
import com.privacyguard.app.ui.theme.PgColors

enum class AppFilter(val label: Int) {
    USER(R.string.filter_user), ALL(R.string.filter_all), SYSTEM(R.string.filter_system),
    HIGH_RISK(R.string.filter_high_risk), INTERNET(R.string.filter_internet), RECENT(R.string.filter_recent),
    TRUSTED(R.string.filter_trusted), EXCLUDED(R.string.filter_excluded),
}

enum class AppSort(val label: Int) {
    RISK(R.string.sort_risk), NAME(R.string.sort_name), INSTALL_DATE(R.string.sort_install_date), PERMISSIONS(R.string.sort_permissions),
}

@Composable
fun AppsScreen(vm: AppsViewModel, initialFilter: String?, onOpenApp: (String) -> Unit) {
    val reports by vm.allReports.collectAsStateWithLifecycle()
    val scanning by vm.scanning.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable {
        mutableStateOf(initialFilter?.let { runCatching { AppFilter.valueOf(it) }.getOrNull() } ?: AppFilter.USER)
    }
    var sort by rememberSaveable { mutableStateOf(AppSort.RISK) }
    var sortMenu by remember { mutableStateOf(false) }

    ScreenScaffold(
        title = stringResource(R.string.nav_apps),
        actions = {
            Box {
                IconButton(onClick = { sortMenu = true }) {
                    Icon(Icons.AutoMirrored.Outlined.Sort, contentDescription = stringResource(R.string.sort))
                }
                DropdownMenu(expanded = sortMenu, onDismissRequest = { sortMenu = false }) {
                    AppSort.entries.forEach { s ->
                        DropdownMenuItem(
                            text = { Text(stringResource(s.label), fontWeight = if (s == sort) FontWeight.Bold else null) },
                            onClick = { sort = s; sortMenu = false },
                        )
                    }
                }
            }
        },
    ) {
        val all = reports
        if (all == null) {
            LoadingBox(); return@ScreenScaffold
        }
        val now = System.currentTimeMillis()
        val visible = all.asSequence()
            .filter { r ->
                when (filter) {
                    AppFilter.USER -> !r.app.isSystem
                    AppFilter.ALL -> true
                    AppFilter.SYSTEM -> r.app.isSystem
                    AppFilter.HIGH_RISK -> r.risk.level >= RiskLevel.HIGH
                    AppFilter.INTERNET -> r.app.hasInternet
                    AppFilter.RECENT -> now - r.app.firstInstallTime in 0..DashboardStats.RECENT_WINDOW_MS
                    AppFilter.TRUSTED -> r.trusted
                    AppFilter.EXCLUDED -> r.excluded
                }
            }
            .filter { query.isBlank() || it.app.label.contains(query, true) || it.app.packageName.contains(query, true) }
            .sortedWith(
                when (sort) {
                    AppSort.RISK -> compareByDescending<AppReport> { it.risk.score }
                    AppSort.NAME -> compareBy<AppReport> { it.app.label.lowercase() }
                    AppSort.INSTALL_DATE -> compareByDescending<AppReport> { it.app.firstInstallTime }
                    AppSort.PERMISSIONS -> compareByDescending<AppReport> { it.app.grantedDangerous.size }
                },
            )
            .toList()

        Column {
            if (scanning) LinearProgressIndicator(Modifier.fillMaxWidth())
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                leadingIcon = { Icon(Icons.Outlined.Search, null) },
                placeholder = { Text(stringResource(R.string.search_apps)) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
            )
            Row(
                Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AppFilter.entries.forEach { f ->
                    FilterChip(selected = f == filter, onClick = { filter = f }, label = { Text(stringResource(f.label)) })
                }
            }
            Text(
                stringResource(R.string.apps_shown, visible.size),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
            LazyColumn(contentPadding = PaddingValues(16.dp, 4.dp, 16.dp, 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (visible.isEmpty()) item { EmptyState(stringResource(R.string.no_apps_match)) }
                items(visible, key = { it.app.packageName }) { r -> AppRow(r) { onOpenApp(r.app.packageName) } }
            }
        }
    }
}

@Composable
fun AppRow(r: AppReport, onClick: () -> Unit) {
    PgCard(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AppIcon(r.app.packageName)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(r.app.label, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                    if (r.trusted) {
                        Spacer(Modifier.width(4.dp))
                        Icon(Icons.Outlined.Star, stringResource(R.string.trusted), tint = PgColors.Amber, modifier = Modifier.size(16.dp))
                    }
                    if (r.excluded) {
                        Spacer(Modifier.width(4.dp))
                        Icon(Icons.Outlined.VisibilityOff, stringResource(R.string.excluded), tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                    }
                }
                Text(r.app.packageName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 4.dp)) {
                    Tag(stringResource(R.string.granted_count, r.app.grantedDangerous.size))
                    if (r.app.isSystem) Tag(stringResource(R.string.system))
                    if (r.app.special.activeCount > 0) Tag(stringResource(R.string.special_access), PgColors.Orange)
                }
            }
            Spacer(Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                RiskBadge(r.risk.level, r.risk.score)
                if (r.app.hasInternet) {
                    Icon(Icons.Outlined.Public, stringResource(R.string.internet_access), tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp).size(16.dp))
                }
            }
        }
    }
}

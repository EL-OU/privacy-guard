package com.privacyguard.app.ui.navigation

import android.net.Uri
import androidx.annotation.StringRes
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Policy
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Shield
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.TextButton
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.privacyguard.app.ui.components.Wardrion
import com.privacyguard.app.ui.components.WardrionMood
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.privacyguard.app.R
import com.privacyguard.app.domain.PermissionGroup
import com.privacyguard.app.ui.AppsViewModel
import com.privacyguard.app.ui.FirewallViewModel
import com.privacyguard.app.ui.MonitorViewModel
import com.privacyguard.app.ui.PgViewModels
import com.privacyguard.app.ui.SettingsViewModel
import com.privacyguard.app.ui.screens.AlertsScreen
import com.privacyguard.app.ui.screens.AppDetailScreen
import com.privacyguard.app.ui.screens.AppListsScreen
import com.privacyguard.app.ui.screens.AppsScreen
import com.privacyguard.app.ui.screens.DashboardScreen
import com.privacyguard.app.ui.screens.FirewallLogScreen
import com.privacyguard.app.ui.screens.FirewallScreen
import com.privacyguard.app.ui.screens.HistoryScreen
import com.privacyguard.app.ui.screens.NetworkMonitorScreen
import com.privacyguard.app.ui.screens.PermissionsScreen
import com.privacyguard.app.ui.screens.ScannerScreen
import com.privacyguard.app.ui.screens.SettingsScreen

object Routes {
    const val DASHBOARD = "dashboard"
    const val APPS = "apps"
    const val PERMISSIONS = "permissions"
    const val FIREWALL = "firewall"
    const val SCANNER = "scanner"
    const val SETTINGS = "settings"
    const val APP_DETAIL = "app/{pkg}"
    const val FIREWALL_LOG = "firewall_log"
    const val NETWORK = "network"
    const val HISTORY = "history"
    const val LISTS = "lists"
    const val ALERTS = "alerts"

    fun appDetail(pkg: String) = "app/${Uri.encode(pkg)}"
    fun apps(filter: String?) = if (filter == null) APPS else "$APPS?filter=$filter"
    fun permissions(group: PermissionGroup?) = if (group == null) PERMISSIONS else "$PERMISSIONS?group=${group.name}"
}

enum class TopDestination(val route: String, @StringRes val label: Int, val icon: ImageVector) {
    DASHBOARD(Routes.DASHBOARD, R.string.nav_dashboard, Icons.Outlined.Dashboard),
    APPS(Routes.APPS, R.string.nav_apps, Icons.Outlined.Apps),
    PERMISSIONS(Routes.PERMISSIONS, R.string.nav_permissions, Icons.Outlined.AdminPanelSettings),
    FIREWALL(Routes.FIREWALL, R.string.nav_firewall, Icons.Outlined.Shield),
    SCANNER(Routes.SCANNER, R.string.nav_scanner, Icons.Outlined.Policy),
    SETTINGS(Routes.SETTINGS, R.string.nav_settings, Icons.Outlined.Settings),
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PrivacyGuardRoot(openPackage: String?, openRoute: String?, onOpened: () -> Unit) {
    val nav = rememberNavController()
    val appsVm: AppsViewModel = viewModel(factory = PgViewModels.Factory)
    val firewallVm: FirewallViewModel = viewModel(factory = PgViewModels.Factory)
    val monitorVm: MonitorViewModel = viewModel(factory = PgViewModels.Factory)
    val settingsVm: SettingsViewModel = viewModel(factory = PgViewModels.Factory)

    val backStack by nav.currentBackStackEntryAsState()
    val currentBase = backStack?.destination?.route?.substringBefore('?')
    val showBar = TopDestination.entries.any { it.route == currentBase }

    LaunchedEffect(openPackage, openRoute) {
        when {
            openPackage != null -> nav.navigate(Routes.appDetail(openPackage))
            openRoute == Routes.ALERTS -> nav.navigate(Routes.ALERTS)
            else -> return@LaunchedEffect
        }
        onOpened()
    }

    NotificationPermissionPrompt(settingsVm)

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        bottomBar = {
            if (showBar) {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
                    TopDestination.entries.forEach { d ->
                        val selected = currentBase == d.route
                        NavigationBarItem(
                            selected = selected,
                            onClick = { nav.navigateTop(d.route) },
                            icon = { Icon(d.icon, contentDescription = null) },
                            label = { Text(stringResource(d.label), maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelSmall) },
                            alwaysShowLabel = false,
                        )
                    }
                }
            }
        },
    ) { padding ->
        NavHost(
            navController = nav,
            startDestination = Routes.DASHBOARD,
            modifier = Modifier.padding(padding).consumeWindowInsets(padding),
            enterTransition = { fadeIn() },
            exitTransition = { fadeOut() },
        ) {
            val openApp: (String) -> Unit = { nav.navigate(Routes.appDetail(it)) }

            composable(Routes.DASHBOARD) {
                DashboardScreen(
                    vm = appsVm,
                    monitor = monitorVm,
                    onOpenPermissions = { nav.navigateTop(Routes.PERMISSIONS) },
                    onOpenAlerts = { nav.navigate(Routes.ALERTS) },
                    onOpenGroup = { nav.navigateTop(Routes.permissions(it)) },
                    onOpenApps = { nav.navigateTop(Routes.apps(it)) },
                    onOpenApp = openApp,
                    onOpenScanner = { nav.navigateTop(Routes.SCANNER) },
                    onOpenFirewall = { nav.navigateTop(Routes.FIREWALL) },
                )
            }
            composable(
                "${Routes.APPS}?filter={filter}",
                arguments = listOf(navArgument("filter") { type = NavType.StringType; nullable = true; defaultValue = null }),
            ) { entry ->
                AppsScreen(appsVm, entry.arguments?.getString("filter"), openApp)
            }
            composable(
                "${Routes.PERMISSIONS}?group={group}",
                arguments = listOf(navArgument("group") { type = NavType.StringType; nullable = true; defaultValue = null }),
            ) { entry ->
                val group = entry.arguments?.getString("group")?.let { runCatching { PermissionGroup.valueOf(it) }.getOrNull() }
                PermissionsScreen(appsVm, group, openApp)
            }
            composable(Routes.FIREWALL) {
                FirewallScreen(firewallVm, onOpenLog = { nav.navigate(Routes.FIREWALL_LOG) }, onOpenNetwork = { nav.navigate(Routes.NETWORK) }, onOpenApp = openApp)
            }
            composable(Routes.SCANNER) {
                ScannerScreen(appsVm, openApp, onOpenHistory = { nav.navigate(Routes.HISTORY) })
            }
            composable(Routes.SETTINGS) {
                SettingsScreen(
                    settingsVm,
                    onOpenHistory = { nav.navigate(Routes.HISTORY) },
                    onOpenLists = { nav.navigate(Routes.LISTS) },
                    onOpenLog = { nav.navigate(Routes.FIREWALL_LOG) },
                )
            }
            composable(Routes.APP_DETAIL, arguments = listOf(navArgument("pkg") { type = NavType.StringType })) { entry ->
                AppDetailScreen(entry.arguments?.getString("pkg").orEmpty(), onBack = { nav.popBackStack() })
            }
            composable(Routes.FIREWALL_LOG) { FirewallLogScreen(firewallVm, onBack = { nav.popBackStack() }) }
            composable(Routes.NETWORK) { NetworkMonitorScreen(monitorVm, onBack = { nav.popBackStack() }, onOpenApp = openApp) }
            composable(Routes.HISTORY) { HistoryScreen(monitorVm, onBack = { nav.popBackStack() }, onOpenApp = openApp) }
            composable(Routes.ALERTS) { AlertsScreen(monitorVm, onBack = { nav.popBackStack() }, onOpenApp = openApp) }
            composable(Routes.LISTS) { AppListsScreen(monitorVm, onBack = { nav.popBackStack() }, onOpenApp = openApp) }
        }
    }
}

/** Bottom-navigation style navigation: single top, state restored per tab. */
private fun NavHostController.navigateTop(route: String) {
    val hasArgs = route.contains('?')
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = !hasArgs }
        launchSingleTop = true
        restoreState = !hasArgs
    }
}

/** Android 13+: Wardrion explains why it wants to notify you, then the system asks once. */
@Composable
private fun NotificationPermissionPrompt(settingsVm: SettingsViewModel) {
    if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.TIRAMISU) return
    val context = androidx.compose.ui.platform.LocalContext.current
    val settings by settingsVm.settings.collectAsStateWithLifecycle()
    val granted = androidx.core.content.ContextCompat.checkSelfPermission(
        context, android.Manifest.permission.POST_NOTIFICATIONS,
    ) == android.content.pm.PackageManager.PERMISSION_GRANTED
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    if (granted || settings.notificationsAsked) return
    AlertDialog(
        onDismissRequest = { settingsVm.markNotificationsAsked() },
        icon = { Wardrion(WardrionMood.CALM, size = 96.dp) },
        title = { Text(stringResource(R.string.notif_permission_title)) },
        text = { Text(stringResource(R.string.notif_permission_text)) },
        confirmButton = {
            TextButton(onClick = {
                settingsVm.markNotificationsAsked()
                launcher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
            }) { Text(stringResource(R.string.allow)) }
        },
        dismissButton = { TextButton(onClick = { settingsVm.markNotificationsAsked() }) { Text(stringResource(R.string.not_now)) } },
    )
}

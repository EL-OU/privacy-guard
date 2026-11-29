# Architecture

## Layers

```
UI (Compose screens) ──observe StateFlow──▶ ViewModels ──▶ Repositories ──▶ Android APIs / Room
                                               │                │
                                               └──▶ domain (pure Kotlin: RiskEngine, ChangeDetector, DashboardStats)
Background: MonitorWorker (WorkManager) ─▶ AuditRunner ─▶ same repositories
            FirewallVpnService (foreground) ─▶ FirewallRepository rules (Flow) + NetworkTypeTracker
```

- **MVVM with unidirectional data flow.** Repositories expose `Flow`s; ViewModels combine them into
  `StateFlow`s with `stateIn(WhileSubscribed(5s))`; screens collect with `collectAsStateWithLifecycle`.
- **Domain is Android-free.** `domain/` and `firewall/packet/` compile and test on a plain JVM.
- **Manual DI.** `AppContainer` (in `PrivacyGuardApp.kt`) builds singletons once. ViewModels are created by
  `PgViewModels.Factory` from `CreationExtras`.

## Application scanning

`AppRepository.scan()` calls `PackageManager.getInstalledPackages(GET_PERMISSIONS)` (visibility via
`QUERY_ALL_PACKAGES`). For each package it reads:

- requested permissions and `REQUESTED_PERMISSION_GRANTED` flags → granted set;
- each permission's protection level via `getPermissionInfo().protection` → dangerous set (cached);
- `ApplicationInfo` flags, target SDK, category; installer via `getInstallSourceInfo`;
- special access from `SpecialAccessDetector`, one snapshot per scan:
  - enabled accessibility services: `AccessibilityManager.getEnabledAccessibilityServiceList` + `Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES`
  - enabled notification listeners: `NotificationManagerCompat.getEnabledListenerPackages`
  - active device admins: `DevicePolicyManager.getActiveAdmins`
  - VPN providers: services filtering `android.net.VpnService` protected by `BIND_VPN_SERVICE`
  - battery-optimization exemption: `PowerManager.isIgnoringBatteryOptimizations(pkg)`
  - overlay / all-files / install-packages / usage-stats: *declared* (Android hides the grant state of these app-ops from other apps)

Reports (`AppReport = app + RiskAssessment + trusted/excluded`) are recomputed reactively when the app list or
trusted/excluded tables change.

## Risk scoring (`domain/RiskEngine.kt`)

Additive, deterministic, explainable. Each factor carries a reason code that the UI maps to a localized title,
explanation and recommendation.

| Factor | Points |
|---|---|
| Accessibility service enabled | 25 |
| Device administrator active | 20 |
| Notification listener enabled | 18 |
| Background location (with foreground location) | 15 |
| SMS · All-files access | 12 each |
| Camera · Microphone · Call log · Excessive (≥7 sensitive granted) · Surveillance combo* | 10 each |
| Precise location · Contacts · VPN provider · Communication combo** | 8 each |
| Overlay · Install packages · Body sensors | 6 each |
| Camera+mic together · Calendar · Legacy target SDK (<29) · Broad storage | 5 each |
| Approximate location · Phone · Media · Usage stats · Sideloaded | 4 each |
| Physical activity · Nearby devices | 3 each |
| Unexpected for declared category | 4 per group, max 12 |
| System app | −50 % of the total |

\* internet + microphone + location + (background location or accessibility) · \*\* internet + contacts + (SMS or call log)

Score is capped at 100. Levels: **Low** < 20 ≤ **Medium** < 45 ≤ **High** < 70 ≤ **Critical**.
Device score = 0.4 × mean(app scores) + 0.6 × mean(top 5) so one dangerous app is not averaged away.

The engine measures *exposure*, never maliciousness. The UI states this on every score.

## Firewall (`firewall/`)

Design goal: real per-app blocking without root, without forwarding anyone's traffic, and without the
`INTERNET` permission.

1. `FirewallVpnService` combines three flows: firewall rules (Room), current network type
   (`NetworkTypeTracker`, Wi-Fi/Ethernet vs cellular, ignoring VPN networks) and the logging setting.
2. For the current network it computes the set of apps to block and builds a tunnel with
   `VpnService.Builder.addAllowedApplication(pkg)` for **only those apps**, routes `0.0.0.0/0` and `::/0`,
   and sets a private DNS address inside the tunnel. Unblocked apps are never routed into the VPN.
3. A coroutine reads the non-blocking TUN fd (adaptive back-off when idle). Every packet belongs to a
   blocked app and is dropped. For each new TCP SYN / UDP datagram, `BlockedTrafficLogger` resolves the
   owning UID with `ConnectivityManager.getConnectionOwnerUid` (API 29+, available to the active VPN),
   de-duplicates for 10 s, and batch-inserts into Room.
4. DNS queries (UDP/53) are parsed; the service writes back a locally built **NXDOMAIN** IPv4/IPv6 packet
   with correct IP and UDP checksums so blocked apps fail immediately rather than timing out.
5. On rule or network changes the tunnel is rebuilt; the new tunnel is established before the old one
   is closed, so blocked apps never get a leak window. When nothing is blocked on the current network the
   tunnel is closed entirely and the service idles.
6. `onRevoke()` (another VPN took the slot, or the user revoked consent) disables the setting and notifies.
   Boot and always-on restarts are supported (`SUPPORTS_ALWAYS_ON`, `BootReceiver`).

Foreground service type is `systemExempted` (VPN apps) with a `specialUse` fallback, as required on Android 14+.

## Monitoring

- `AuditRunner` = scan → `MonitorRepository.detectChanges` (compare with stored `permission_snapshots`
  using the pure `ChangeDetector`) → audit record → alerts → pruning.
- `MonitorWorker` runs it every 6/12/24 h (`ExistingPeriodicWorkPolicy.UPDATE`, battery-not-low).
- `PackageEventsReceiver` (registered at runtime; manifest receivers no longer get package broadcasts)
  triggers a debounced run 30 s after installs/updates/removals while the process is alive.
- Alerts: newly granted sensitive permissions and newly installed High/Critical apps, except trusted or
  excluded apps.

## Persistence

Room database `privacy_guard.db` (v1, schema exported to `app/schemas/`):
`firewall_rules`, `firewall_log`, `audit_records`, `permission_snapshots`, `permission_changes`,
`app_events`, `app_lists`. Settings in private `SharedPreferences`. All data sits in the app sandbox
(file-based encryption at rest), is excluded from cloud backup and device transfer, and can be erased in Settings.

## UI

Material 3 with a custom navy/blue/green dark scheme and a matching light scheme. Six-item bottom navigation,
nested detail routes, edge-to-edge with inset consumption, animated gauge/donut/bars drawn on Canvas
(no chart library). Language switching uses `AppCompatDelegate.setApplicationLocales` (works on Android 10–12
and integrates with Android 13+ per-app language settings via the generated locale config).

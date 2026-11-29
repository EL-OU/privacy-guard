# Feature matrix

Legend:
**✅ Fully functional** — works for every user with no extra step.
**🔑 Functional with user authorization** — works after the user grants a system authorization.
**⚠️ Limited by Android** — implemented as far as public APIs allow; the limit is stated in the app.
**🛡️ Requires Device Owner** — implemented, active only when provisioned via `adb` (root is never required or used).

## 1. Dashboard

| Feature | Status | Notes |
|---|---|---|
| Total apps, camera, microphone, location, contacts/SMS, storage, background location, internet, excessive, recent | ✅ | From `PackageManager` grant flags |
| Device privacy risk score, risk distribution, exposure chart, top risks | ✅ | Local `RiskEngine` |
| Firewall status card | ✅ | |

## 2. Application manager

| Feature | Status | Notes |
|---|---|---|
| Name, icon, package, install/update date, version, installer | ✅ | |
| Requested, granted, dangerous permissions | ✅ | Protection level resolved per permission |
| Internet access status | ✅ | Declared `INTERNET` permission (normal permission, always granted) |
| Background activity | 🔑 | Last used, foreground and foreground-service time need Usage access. Battery exemption is ✅. Other apps' live processes are ⚠️ not visible on Android 10+ |
| Search, filters, sorting, detailed report | ✅ | |

## 3. Permission Control Center

| Feature | Status | Notes |
|---|---|---|
| 13 groups with apps holding each permission | ✅ | |
| Open the right system screen to change a permission | ✅ | App details / app notification settings / privacy settings |
| Revoke another app's permission directly | ⚠️ / 🛡️ | Impossible for ordinary apps (requires the signature permission `REVOKE_RUNTIME_PERMISSIONS`). As Device Owner, Privacy Guard denies via `setPermissionGrantState` and verifies the result |
| Clipboard access | ⚠️ | Android 10+ blocks background reads; Android 12+ shows its own toast. No API reveals which app read it, so the app explains this instead of showing fake data |

The app never claims a permission was revoked: without Device Owner it only opens the settings page; with
Device Owner it reads the state back and reports *applied* or *rejected*.

## 4. Internet & network control

| Feature | Status | Notes |
|---|---|---|
| Per-app internet blocking (Wi-Fi, mobile, both) | 🔑 | Requires one-time VPN consent. Real packet dropping in the TUN interface |
| Restore internet access, allow all, block all listed | 🔑 | |
| DNS handling | 🔑 | Locally generated NXDOMAIN for blocked apps (IPv4 and IPv6) |
| Blocked connection attempts log | 🔑 | UID attribution via `getConnectionOwnerUid`; DNS names recorded |
| Enable/disable, always-on, restart after reboot | 🔑 | |
| No external server | ✅ | Privacy Guard has no `INTERNET` permission |
| Wi-Fi / mobile / background data per app | 🔑 | `NetworkStatsManager` with Usage access |
| Running alongside another VPN | ⚠️ | Android allows one active VPN; enabling another one stops the firewall (`onRevoke`) and the user is notified |
| Blocking certain system traffic | ⚠️ | Traffic sent by shared system UIDs (e.g. download manager, media server) or by the OS itself cannot be attributed to the requesting app. Some OEMs exempt specific system apps from VPN routing |
| Private DNS (DoT) used by blocked apps | ⚠️ | Still blocked (all traffic is dropped); appears in the log as TCP 853 instead of a DNS name |

## 5. Privacy scanner

| Feature | Status | Notes |
|---|---|---|
| Unnecessary sensitive permissions (vs declared category) | ✅ | Heuristic using `ApplicationInfo.category`; apps without a category are not flagged |
| Camera + microphone, background location, broad file access, excessive combinations | ✅ | |
| Accessibility services, notification access, device admins, VPN providers | ✅ | Public APIs return the *enabled* state |
| All-files access, overlay, install-unknown-apps grant state | ⚠️ | Android hides other apps' app-op state, so the scanner reports what is *requested* and links to the settings page |
| Low/Medium/High/Critical with explanation; no malware verdicts | ✅ | |
| Local-only analysis | ✅ | |

## 6. Application privacy report

All sections ✅, except data usage and activity times (🔑 Usage access) and policy controls (🛡️).
Quick actions: app settings ✅, permission settings ✅, block network 🔑, uninstall ✅ (system dialog,
user confirms), trust/exclude ✅.

## 7. Additional tools

| Feature | Status | Notes |
|---|---|---|
| Privacy audit history | ✅ | Every manual and scheduled scan |
| Permission change monitoring and suspicious-change alerts | ✅ | Periodic snapshot comparison (no public real-time API); notifications need the notification permission on Android 13+ |
| App installation monitoring | ✅ | Debounced on package broadcasts while running + periodic diff |
| Network activity monitor, data usage monitor | 🔑 | Usage access |
| Firewall activity logs | 🔑 | VPN consent |
| Exportable reports (JSON, CSV) | ✅ | Storage Access Framework, user picks the location |
| Trusted and excluded lists | ✅ | |

## 8–9. UI and architecture

Dark/light/system themes, bottom navigation, charts, search, responsive layouts, EN/FR/AR with RTL: ✅.
Kotlin, Compose, MVVM, Room, Coroutines/Flow, PackageManager, AppOpsManager (own usage-access check),
UsageStatsManager, NetworkStatsManager, VpnService, WorkManager: ✅.

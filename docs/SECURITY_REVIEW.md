# Security and privacy review

## Principles

1. **No network capability.** The manifest has no `INTERNET` permission. A test (`DeviceIntegrationTest`)
   asserts this on a real device. The VPN tunnel is never connected to anything: packets are dropped and the
   only data written back is a locally generated DNS NXDOMAIN reply to the app that sent the query.
2. **Official APIs only.** No reflection, hidden APIs, `Runtime.exec`, root, or exploits. Every capability that
   Android reserves for the system is either delegated to a system settings screen or, for permission denial,
   to the documented Device Owner API.
3. **Honest UI.** Toggles reflect stored rules and the service's real state (`FirewallStatus`). Policy changes are
   verified by reading back `getPermissionGrantState`. Unobservable data (clipboard, other apps' app-ops) is
   explained rather than faked.

## Permissions requested by Privacy Guard

| Permission | Why | Risk & mitigation |
|---|---|---|
| `QUERY_ALL_PACKAGES` | Enumerate installed apps (core purpose) | App list never leaves the device; no network permission |
| `ACCESS_NETWORK_STATE` | Wi-Fi vs mobile rules | Read-only |
| `FOREGROUND_SERVICE`, `…_SYSTEM_EXEMPTED`, `…_SPECIAL_USE` | Keep the firewall running | Visible ongoing notification |
| `POST_NOTIFICATIONS` | Alerts | Optional; requested from Settings |
| `RECEIVE_BOOT_COMPLETED` | Re-arm checks / firewall | Starts the VPN only if the user enabled it and consent is still valid |
| `REQUEST_DELETE_PACKAGES` | Open the system uninstall dialog | The user always confirms in the system UI |
| `PACKAGE_USAGE_STATS` | Data usage & activity | Special access granted manually by the user; optional |

Components: the VPN service is exported only behind `BIND_VPN_SERVICE` (system-only); the device-admin
receiver behind `BIND_DEVICE_ADMIN`; the boot receiver handles only protected system broadcasts; the package
receiver is registered `RECEIVER_NOT_EXPORTED`; the notification `PendingIntent`s are `FLAG_IMMUTABLE`.

## Data handling

| Data | Where | Retention | User control |
|---|---|---|---|
| Firewall rules | Room | Until changed | Allow all |
| Firewall log (UID, package, destination IP/port, DNS name, network) | Room | 1 / 7 / 30 days (default 7) | Toggle logging; clear |
| Permission snapshots, changes, app events, audits | Room | 180 days | Clear history |
| Trusted / excluded lists, settings | Room / SharedPreferences | Until changed | Settings |
| Exported reports | Location the user picks | User-managed | — |

`android:allowBackup="false"` and `data_extraction_rules.xml` exclude every domain from cloud backup and
device-to-device transfer. Data is in the app sandbox, encrypted at rest by Android file-based encryption.
An additional SQLCipher layer was deliberately not added: it would need a key stored in the same sandbox and
adds a native dependency, for little gain against the realistic threat (another app on the device, which the
sandbox already stops).

CSV export neutralises spreadsheet formula injection (values starting with `= + - @` are prefixed with `'`).

## Packet-handling robustness

The parser treats every TUN packet as untrusted: all reads are bounds-checked, IPv6 extension-header walking is
capped, IPv4 non-first fragments are not parsed for ports, DNS name parsing rejects compression pointers and
over-long names, and any `IndexOutOfBounds` results in the packet being dropped. Unit tests cover truncated
and malformed input and verify IP/UDP checksums of generated replies.

## Threats considered

| Threat | Mitigation |
|---|---|
| Privacy Guard itself leaking data | No network permission; no third-party SDKs; backups disabled |
| Another app reading Privacy Guard's data | Sandbox; no exported providers; no world-readable files |
| Spoofed intents to the VPN service | Exported only with `BIND_VPN_SERVICE` |
| Firewall bypass during reconfiguration | New tunnel established before the old one closes |
| Firewall silently stopping | `onRevoke` disables the setting, updates status and notifies the user |
| Misleading users about risk | Every score is explained per factor and labelled "not a malware verdict" |

## Test plan

- **Unit (JVM):** `./gradlew testDebugUnitTest` — risk engine (levels, combinations, caps, system discount),
  change detector, dashboard statistics, IPv4/IPv6/TCP/UDP parsing, DNS parsing, NXDOMAIN reply checksums, CSV escaping.
- **Instrumented:** `./gradlew connectedDebugAndroidTest` — Room DAOs and pruning, change-detection baseline,
  real `PackageManager` scan (and the no-INTERNET assertion), special-access snapshot, usage reader degradation,
  consent screen.
- **Manual firewall checks** (on device):
  1. Enable firewall → accept VPN dialog → key icon appears.
  2. Block a browser on Wi-Fi → pages fail immediately; log shows DNS lookups attributed to the browser.
  3. Switch to mobile data → browser works (rule is Wi-Fi only); block mobile too → fails.
  4. Unblocked apps keep working throughout; `adb shell dumpsys connectivity` shows the VPN applies only to blocked UIDs.
  5. Turn on another VPN app → Privacy Guard notifies that the firewall stopped.
  6. Reboot with Always-on VPN enabled → firewall restarts.
- **Lint:** `./gradlew lintDebug`.

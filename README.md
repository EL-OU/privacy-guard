# Wardrion

*Guardian of the digital realm*


An Android privacy and permission manager with a no-root, on-device firewall.
Kotlin · Jetpack Compose · MVVM · Room · Coroutines/Flow · WorkManager · VpnService.
Minimum Android 10 (API 29), target/compile SDK 36. English, French and Arabic (full RTL).

**Wardrion does not request the `INTERNET` permission.** It cannot send anything off the device:
there are no analytics, no ads, no crash reporting, and the firewall VPN is a local black hole.

| Module | What it does |
|---|---|
| Dashboard | Device risk gauge, firewall status, 10 interactive stat cards, risk donut, permission-exposure bars, top risky apps |
| Applications | Every installed app with icon, package, version, install date, requested/granted/dangerous permissions, internet status, risk badge. Search, 8 filters, 4 sort orders |
| App privacy report | Identity, explained risk score, recommended actions, quick actions (settings, permissions, block network, uninstall, trust, exclude), permissions, special access, network & data usage, background activity, Device Owner controls |
| Permission Control Center | 13 groups (camera … sensors, clipboard) with the apps holding each, and a **Manage** button that opens the matching system screen |
| Firewall | Per-app Wi-Fi / mobile blocking via `VpnService`, DNS NXDOMAIN replies, blocked-attempt log, Always-on VPN shortcut |
| Privacy Scanner | Local audit: accessibility services, notification listeners, device admins, VPN apps, background location, camera+mic, broad file access, overlays; apps to review |
| Monitoring | Periodic WorkManager audit, permission-change detection, install/update/removal history, suspicious-change notifications, network & data-usage monitor |
| Settings | Theme (dark/light/system), language (system/EN/FR/AR), system apps, alerts, scan interval, logging & retention, usage access, Device Owner, JSON/CSV export, trusted/excluded lists, data deletion |

See [`docs/FEATURE_MATRIX.md`](docs/FEATURE_MATRIX.md) for which features are fully functional, need user
authorization, are limited by Android, or need Device Owner.

---

## Build

### Option A — Android Studio (recommended)

1. Install Android Studio (Narwhal 2025.1 or newer) with **Android SDK Platform 36** and JDK 17
   (Studio's bundled JDK is fine).
2. *File → Open…* and select this folder. Let Gradle sync (it downloads dependencies once).
   If Studio offers to upgrade AGP or library versions, accepting is safe.
3. Run on a device or emulator: select the `app` configuration and press ▶.

### Option B — command line

```bash
# Requires JDK 17 and ANDROID_HOME (or local.properties with sdk.dir=/path/to/Android/sdk)
./gradlew testDebugUnitTest          # JVM unit tests
./gradlew assembleDebug              # app/build/outputs/apk/debug/app-debug.apk
./gradlew assembleRelease            # app/build/outputs/apk/release/app-release.apk
./gradlew connectedDebugAndroidTest  # instrumented tests (device/emulator attached)
```

### Option C — GitHub Actions (no local SDK needed)

Push this folder to a GitHub repository. `.github/workflows/android.yml` runs unit tests and lint, then builds
debug and release APKs and attaches them to the run as the **wardrion-apks** artifact.

### Release signing

Without configuration, the release APK is minified with R8 and signed with the **debug key** so it installs for
testing. To sign for distribution:

```bash
keytool -genkeypair -v -keystore ~/privacy-guard.jks -alias privacyguard -keyalg RSA -keysize 4096 -validity 10000
```

Create `keystore.properties` in the project root (it is git-ignored):

```properties
storeFile=/home/you/privacy-guard.jks
storePassword=…
keyAlias=privacyguard
keyPassword=…
```

Then `./gradlew assembleRelease` produces a properly signed `app-release.apk`.

## Install

```bash
adb install -r app/build/outputs/apk/release/app-release.apk
```

Or copy the APK to the phone and open it (allow "Install unknown apps" for your file manager).

On first launch you'll see a consent screen describing exactly what the app reads. Optional authorizations
are only requested when you use the related feature:

| Authorization | Needed for | How it's granted |
|---|---|---|
| VPN | Firewall | System dialog when you turn the firewall on |
| Usage access | Data usage, background activity | Settings → Usage access → Wardrion |
| Notifications (Android 13+) | Alerts, firewall status | Settings screen → *Allow notifications* |
| Device Owner (advanced) | Policy-based permission denial | `adb` only, see below |

### Optional: Device Owner mode

On a device **with no accounts added** (typically a freshly reset phone or an emulator):

```bash
adb shell dpm set-device-owner com.wardrion.app/com.privacyguard.app.admin.PrivacyGuardAdminReceiver
```

The app's report screen then shows *Deny / Give back control* per runtime permission, applied through
`DevicePolicyManager.setPermissionGrantState` and verified by reading the state back. Leave the mode from
Settings → *Leave Device Owner mode*.

## Project layout

```
app/src/main/java/com/privacyguard/app/
├── PrivacyGuardApp.kt          Application + AppContainer (manual DI)
├── domain/                     Pure Kotlin: models, permission catalog, RiskEngine, ChangeDetector, DashboardStats
├── data/db/                    Room entities, DAOs, database
├── data/repo/                  AppRepository (PackageManager), Firewall/Monitor/Settings repos, UsageReader, SpecialAccessDetector
├── firewall/                   FirewallVpnService, NetworkTypeTracker, BlockedTrafficLogger
│   └── packet/                 IPv4/IPv6/TCP/UDP parser, DNS parser, NXDOMAIN responder, checksums
├── monitor/                    AuditRunner, MonitorWorker + scheduler, package/boot receivers, notifications
├── admin/                      Device Owner receiver and policy controller
├── export/                     JSON/CSV report export (Storage Access Framework)
└── ui/                         MainActivity, ViewModels, navigation, theme, components, screens
app/src/test/                   JVM unit tests (risk engine, packets/DNS, change detection, stats, CSV)
app/src/androidTest/            Instrumented tests (Room, real PackageManager scan, Compose UI)
tools/strings/                  Source of all translations; regenerates values*/strings.xml with parity checks
docs/                           Architecture, feature matrix, security review
```

## Translations

All 374 strings live in `tools/strings/strings_{en,fr,ar}.py`. After editing, run:

```bash
python3 tools/strings/gen_strings.py app/src/main/res
```

The script fails if a key used in code is missing, if languages have different keys, or if format arguments differ.
Layouts use Compose's automatic RTL mirroring; directional icons use `Icons.AutoMirrored`.

## Documentation

- Wardrion character: `ui/components/Wardrion.kt` (moods: calm, guarding, alert, scanning, cheer, sleeping). Alerts: `monitor/AlertCenter.kt`.
- [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md) — layers, data flow, firewall design, scoring model
- [`docs/FEATURE_MATRIX.md`](docs/FEATURE_MATRIX.md) — every feature classified by what Android allows
- [`docs/SECURITY_REVIEW.md`](docs/SECURITY_REVIEW.md) — threat model, permissions justification, data handling, test plan

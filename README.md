# Aegis — mobile security & control

A local-first Android security dashboard built for a single purpose: give you a clear, honest picture of how your phone is configured and which apps can reach sensitive data, plus practical tools to lock it down and find it again.

Everything runs on the phone. There is no account, no backend, no analytics, and no upload of your app list, PIN, scan results, or notification text. The only optional network request is the public-IP check, which you trigger yourself.

## Screenshots

These previews are rendered from the real Compose UI by Robolectric render tests, not mockups:

| Dashboard | Security scan | App lock |
|---|---|---|
| ![Dashboard](dist/preview-dashboard.png) | ![Security scan](dist/preview-scan.png) | ![App lock](dist/preview-lock.png) |

| Protection & automation | Internet firewall |
|---|---|
| ![Protection](dist/preview-protection.png) | ![Firewall](dist/preview-firewall.png) |

## What's in version 2.0

| Module | What it does |
|---|---|
| **Dashboard** | Weighted security score (0–100), grade, issue count, user-app count, high-exposure apps, free storage, module shortcuts |
| **Security scan** | 13 checks: screen lock, biometrics, storage encryption, root/tamper signs, security patch age, app verification, developer options, USB debugging, app installers, accessibility services, device admins, VPN, Wi-Fi encryption |
| **Score trend** | The last 90 scans are kept locally; a chart shows the last 14 scores, with date, grade and issue count |
| **App audit** | Every installed app with an exposure score built from sensitive permissions and observed behaviour (sideloaded, debuggable, old target SDK, accessibility, device admin, notification access); search and filters |
| **App detail** | Risk explanation, behaviour flags, sensitive permissions with plain-language descriptions, installer, target SDK, app settings and uninstall actions |
| **Network** | Connection type, Wi-Fi name and security, signal, link speed, IP, DNS, VPN status, optional public-IP lookup |
| **Storage & battery** | Internal/external space, Aegis app and cache size, cache clearing, battery level/health/temperature/technology, power-save and optimization status |
| **App lock** | 4-digit PIN (PBKDF2-HMAC-SHA256, 150 000 iterations), per-app protection, foreground watcher, full-screen lock activity, 5-attempt cooldown, device-credential PIN reset |
| **Fingerprint unlock** | Optional platform BiometricPrompt gate on the lock screen; the PIN always remains as fallback |
| **Scheduled scans** | WorkManager runs a daily scan, records the result and posts a notification when the score drops |
| **Remote SMS commands** | `AEGIS LOCK/RING/LOCATE/STATUS` + your PIN; replies by SMS with lock confirmation, location link or last score |
| **Notification link guard** | Notification listener that checks links against local phishing heuristics and raises a warning notification |
| **Per-app firewall** | Local VpnService that routes only selected apps into a black-hole tunnel, blocking their internet without touching other apps |
| **Encrypted backup** | AES-256-GCM export/restore of settings and history, keyed by a passphrase with PBKDF2; the PIN hash is never exported |
| **Device admin** | One-tap "lock device now" for a lost phone; force-lock policy only, no wipe capability |
| **Permission center** | Usage access, display over other apps, notifications, location, battery optimization |
| **Report** | Share a plain-text snapshot of the latest scan |
| **Adaptive layout** | Bottom navigation on phones, navigation rail on tablets and landscape (600 dp and wider) |

## Install

1. Copy `Aegis-2.0.0.apk` to the phone.
2. Open it. Android will ask you to allow installs from the app you opened it with (Files, Chrome, etc.). Allow it for that app only, then tap **Install**.
3. If Play Protect warns about an unknown developer, choose **Install anyway** — the APK is signed with the project's own key, not distributed through Play.
4. Open Aegis and let the first scan finish.

The release APK is signed with `keystore/aegis-release.jks`. Keep that file and `keystore.properties` if you want to build updates that install over the existing app. Losing the key means uninstalling before installing a new build.

### First-run checklist

1. **Screen lock** — set a PIN, pattern, or password in Android settings (required for the highest score and for PIN recovery).
2. **App lock** — open *Lock*, create a 4-digit PIN, then grant:
   - *Usage access* (lets Aegis see which app is in front),
   - *Display over other apps* (lets the PIN screen appear above the locked app),
   - *Notifications* (optional; shows the ongoing watcher notification),
   - *Battery optimization exemption* (recommended on Xiaomi, Samsung, Oppo, Vivo and similar).
3. Turn the **App lock** switch on and choose apps to protect. Enable **Fingerprint unlock** if your S23 has a fingerprint enrolled.
4. **Device admin** — optional; activate it to get an instant "Lock device" action from *More* and to let SMS `LOCK` work.
5. **Protection & automation** (More → Protection) — enable daily scans, SMS commands, the notification link guard, or the per-app firewall.
6. Run a scan, review the items marked **Fix**, and use *How to fix* to jump straight to the right Android settings page.

### SMS commands

Every command must start with `AEGIS`, name an action and include your 4-digit app-lock PIN. Wrong PINs are ignored and answered once.

```
AEGIS LOCK 1234      lock the screen (device admin required)
AEGIS RING 1234      ring at full alarm volume for 60 seconds
AEGIS LOCATE 1234    reply with a Google Maps link and accuracy
AEGIS STATUS 1234    reply with the last score, grade and issue count
```

SMS permissions (`RECEIVE_SMS`, `SEND_SMS`) are only present in the **personal** flavor.

### Encrypted backup

More → Protection → *Encrypted backup*. Choose a passphrase of at least 6 characters; the file contains your settings and scan history encrypted with AES-256-GCM. Restoring it does **not** restore the app-lock PIN — set a new PIN afterwards. Without the passphrase the backup cannot be opened.

## Security model and honest limits

- The PIN is never stored. Only a random salt and a PBKDF2 hash are kept in private app storage. Verification uses a constant-time comparison.
- The app list, scan results, PIN, SMS content and notification text never leave the device. The only network call is the optional public-IP check, which contacts `api.ipify.org` when you tap the button.
- `QUERY_ALL_PACKAGES` is required to list every installed app for the audit. It is a sensitive permission; on a personal sideloaded build this is expected, but it would need a Play policy declaration if you ever publish. The **play** flavor removes it (and SMS access), so the app inventory is limited to apps Android makes visible.
- Exposure scores are **heuristics**, not malware detection. A messaging app that reads SMS scores high because it legitimately needs that access. The score describes reach, not intent.
- Aegis cannot inspect the code inside other apps, cannot clear other apps' caches, and cannot block network traffic except through its own VPN.
- App lock is a deterrent, not an unbreakable vault. Someone with your unlocked phone and technical knowledge can revoke usage access or uninstall Aegis.
- Fingerprint unlock delegates trust to Android's biometric stack; it does not replace the PIN, which is always accepted.
- SMS commands are inherently spoofable if someone knows your PIN and sender number; Aegis cannot verify the sender. Use a strong PIN and keep device admin optional.
- The link guard reads notification text, which is sensitive. It only evaluates URLs locally and stores nothing except a short in-memory de-duplication window.
- The firewall uses Android's single VPN slot. It routes only the apps you select into a tunnel and drops their packets; other apps are not routed through Aegis. No traffic is forwarded, logged or inspected.
- Device admin can lock the screen but cannot wipe data in this version.
- Background scans and the lock watcher are subject to OEM battery management; exempt Aegis from optimization for reliable behaviour.

## Build from source

Requirements: JDK 17, Android SDK platform 35 and build-tools 35.

```bash
export JAVA_HOME=/path/to/jdk-17
export ANDROID_HOME=/path/to/android-sdk
./gradlew assemblePersonalRelease   # signed personal APK (full permissions)
./gradlew assemblePlayRelease       # Play-safe variant without SMS / QUERY_ALL_PACKAGES
./gradlew testPersonalDebugUnitTest # 41 tests: scoring, PIN, backup, link guard, SMS parser, UI renders
```

Signing is read from `keystore.properties` (not committed in a real repository):

```
storeFile=keystore/aegis-release.jks
storePassword=...
keyAlias=aegis
keyPassword=...
```

For this personal build the keystore password is `aegis-local-2026`. Change it if you ever distribute the app.

The Robolectric render tests need the Android runtime jars; set `ROBOLECTRIC_DEPS` to a directory containing `android-all-instrumented-*-i6.jar` and they run offline. They render the dashboard, scan, lock, protection and firewall screens to `app/build/outputs/screenshots/`.

## Project layout

```
app/src/main/java/com/taha/aegis/
├── data/            models, scanners, checks, PIN hashing, history, backup, notifications
├── applock/         foreground watcher service, lock activity, boot receiver
├── admin/           device-admin receiver and helper
├── guard/           notification listener and phishing-link heuristics
├── remote/          SMS command parser and receiver
├── net/             per-app VPN firewall service
├── work/            daily scan worker and scheduler
├── ui/              Compose theme, components, ViewModel, screens, adaptive navigation
└── util/            formatting, permission descriptions, settings-intent routing
```

## Roadmap

Version 2.0 ships the original phase 2 and phase 3 features (biometrics, SMS, history, scheduled scans, link guard, backup) and the phase 4 items (adaptive layout, foreground-service audit, Play-safe flavor). Ideas for later:

- Local malware-ish checks via manifest/behaviour combinations and a user-maintained watchlist
- Per-app firewall schedules (block only at night) and quick-settings tile
- Encrypted export of the app inventory for offline comparison between scans
- Wear OS companion for lock/ring triggers

## Troubleshooting

- **Lock screen does not appear** — check Usage access and Display over other apps; on MIUI/One UI also enable autostart and set battery usage to "Unrestricted".
- **Fingerprint button missing** — enroll a fingerprint in Android settings and enable *Fingerprint unlock* on the Lock screen.
- **SMS commands do nothing** — both SMS permissions must be granted, a PIN must exist, and the message must be exactly `AEGIS ACTION 1234`.
- **No location reply** — grant precise location and turn on location services; the receiver waits up to 8 seconds for a fix.
- **Firewall won't start** — choose at least one app, accept Android's VPN consent, and disconnect any other VPN first.
- **Link guard silent** — enable notification access for Aegis in Android settings; the toggle alone is not enough.
- **Lock service stops after a while** — exempt Aegis from battery optimization; some OEMs still kill background services.
- **No Wi-Fi name** — grant Location permission; Android hides SSIDs from apps without it.
- **Forgot the PIN** — tap *Forgot PIN?* on the lock screen and confirm your device screen lock, or use *Reset PIN with device lock* in the app.

Use Aegis on devices you own or are authorized to manage. Apps with usage access, notification access and device-admin reach can be abused; this one is built to keep all data local and to explain every permission it asks for.

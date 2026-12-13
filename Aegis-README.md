# Aegis 3.4.1 — all-in-one Android security dashboard + Power Pack

Built for Mohamed's Samsung Galaxy S23 Ultra (SM-S918B, Android 17 / SDK 37), and tested live on the device over USB adb.

## Files

| File | Description |
| --- | --- |
| `Aegis-3.4.1.apk` | Installable APK (personal flavor, release signed) |
| `Aegis-3.4.1.apk.sha256` | SHA-256 of the APK |
| `Aegis-3.4.1-source.zip` | Full Kotlin/Compose source, Gradle config and release keystore |

- Package: `com.taha.aegis`
- Version: 3.4.1 (versionCode 15) — adds the keyguard-aware Unlock screen option to Keep online
- APK size: 1,556,744 bytes
- SHA-256: `26491f14a634fe9dd62cf8bed9db5f4dae5d0d74d67f8123fcc0b276622e43da`
- CDN: https://files.manuscdn.com/user_upload_by_module/session_file/310519663501903626/SUvQvaYbBKXPaugZ.apk

## Install

```powershell
adb install -r Aegis-3.4.1.apk
```

Or copy the APK to the phone and open it (allow "Install unknown apps" for the file manager first).

## What it does

**Security dashboard (2.0 line)**

- **Dashboard** — security score with grade, user-app count, high-exposure apps, free storage, module shortcuts.
- **Scan** — 13 checks (screen lock, biometrics, encryption, developer options, ADB, unknown sources, patch level, Play Protect, accessibility abuse, notification access, overlay abuse, VPN, device admin), weighted score, per-check detail and fix actions, text report, history/trend.
- **Apps** — full app audit with risk scoring (permissions, install source, target SDK), filters for all/at-risk/system apps, per-app detail.
- **Lock** — PIN app lock (hashed with PBKDF2), foreground watcher with full-screen lock overlay, wrong-PIN feedback, fingerprint unlock option, boot persistence.
- **Device admin** — activate to allow instant screen lock; SMS `AEGIS LOCK <pin>`.
- **Protection & automation** — daily background scan (WorkManager), SMS commands (`AEGIS LOCK/RING/LOCATE/STATUS <pin>`), notification link guard, per-app VPN firewall, AES-256-GCM encrypted backup/restore with PBKDF2 passphrase.
- **Network / Storage & battery** — connection type, private IP and DNS, metered flag, VPN state, public IP lookup; storage usage, Aegis cache, battery health/temperature, battery-optimization shortcut.
- **Permissions center** — usage access, overlay, notifications, location, battery optimization, device admin, notification listener.

**Power Pack (3.0 line, new Tools tab)**

- **Screen recorder** — MediaProjection capture to MP4 (H.264) with optional microphone audio; files land in `Movies/Aegis/`. A foreground service with a persistent notification keeps the capture alive; stop from the notification or the in-app screen.
- **Screenshots** — one-tap full-screen capture to PNG in `Pictures/Aegis/`, regardless of the foreground app (except FLAG_SECURE windows).
- **Recents peek (3.1+, new in 3.2.0)** — one tap opens the app switcher through the accessibility service, waits for the animation to settle, then uses `AccessibilityService.takeScreenshot` (Android 11+) to capture the preview cards and saves a PNG in `Pictures/Aegis/` plus a text note in `Documents/Aegis/`. This is the community "screenshot the Recents card" trick implemented natively — it captures live, readable previews of normal apps, but FLAG_SECURE apps render as a black card (see Known limits).
- **Secure capture (text fallback for FLAG_SECURE apps)** — an accessibility service keeps a throttled text cache of the last non-Aegis window; the Secure capture screen (or the "Aegis capture" Quick Settings tile) saves that text as a timestamped `.txt` in `Documents/Aegis/`. This is how you "capture" banking/password screens that block pixels.
- **Call shield** — CallScreeningService with three rules: block hidden/withheld numbers, block everyone not in contacts, and a master shield switch. Rejected calls are logged with a call-log viewer; blocked-number list is stored locally.
- **VPN & Private DNS** — Private DNS presets (Off / Automatic / AdGuard / Cloudflare / Quad9) written through `WRITE_SECURE_SETTINGS`, plus a VPN status panel (state, underlying networks, always-on info).
- **Quick Settings tile** — "Aegis capture" tile that saves the last app's text with one tap from the shade.
| **Keep online** | Scheduled app opener: pick apps, set an interval (5 min to 24 h), wake the screen, see the next open |

## Fixes made during live testing

- **3.0.1** — accessibility service caches the last non-Aegis window instead of saving Aegis's own screen; Quick Settings tile added; wording updated to "Save text of the last app".
- **3.0.2** — recorder screen uses separate ActivityResult launchers for screenshots vs recordings (shared pending state caused wrong-flow results); recorder logging added.
- **3.0.3** — root cause of "screenshot/recording does nothing": `Activity.RESULT_OK` is `-1`, and the recorder treated `-1` as "consent missing". It now compares against `Activity.RESULT_OK`.
- **3.0.4** — CallShieldService was protected with the non-existent permission `BIND_CALL_SCREENING_SERVICE`, so the system refused to grant the call-screening role ("not qualified") and screening callbacks could never bind. Fixed to `android.permission.BIND_SCREENING_SERVICE`.
- **3.1.0** — Recents peek implemented: `android:canTakeScreenshot="true"` in the accessibility config, `performGlobalAction(RECENTS)`, a 700 ms settle, `takeScreenshot` with a black-frame check, PNG saved to `Pictures/Aegis/`.
- **3.1.1** — AegisPeek diagnostics added (connected capabilities, peek start, recents action result, screenshot callback code).
- **3.2.0** — peek fixes found in live testing: the settle was too short (the "Opening Recents…" animation was still running, so frames were captured mid-animation) and raised to 1500 ms; the black-frame threshold was raised from 12% to 60% because dark video content was misclassified as "blocked"; the PNG is now always kept and the text note is always saved alongside it.
- **3.2.1** — text-cache fixes found while testing Al Rayan Go: on a cold app launch the window-state event arrives before the new window is attached, so the snapshot was dropped and the previous text stayed cached — snapshots are now taken 300 ms after the event; the launcher (`com.sec.android.app.launcher`) is excluded so Recents text never overwrites the cache, which also means the peek's text note now carries the previous app's accessible text instead of the app-switcher labels.

- **3.4.1** — added the **Unlock screen** option to Keep online (see below), a keyguard-aware helper activity, a secure-lock explanation card, a Smart Lock shortcut and a "Stay awake while charging" quick toggle.
## Permissions used

`PACKAGE_USAGE_STATS`, `SYSTEM_ALERT_WINDOW`, `FOREGROUND_SERVICE` (+ specialUse, mediaProjection, microphone), `POST_NOTIFICATIONS`, `RECEIVE_BOOT_COMPLETED`, `RECEIVE_SMS`, `SEND_SMS`, `BIND_DEVICE_ADMIN`, `BIND_VPN_SERVICE`, `BIND_NOTIFICATION_LISTENER_SERVICE`, `BIND_ACCESSIBILITY_SERVICE`, `BIND_SCREENING_SERVICE`, `BIND_QUICK_SETTINGS_TILE`, `USE_BIOMETRIC`, `QUERY_ALL_PACKAGES`, `INTERNET`, `ACCESS_NETWORK_STATE`, `READ_CALL_LOG`, `READ_CONTACTS`, `RECORD_AUDIO`, `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`.

One-time adb grants used on the S23 Ultra:

```powershell
adb shell pm grant com.taha.aegis android.permission.WRITE_SECURE_SETTINGS
adb shell pm grant com.taha.aegis android.permission.READ_CALL_LOG
adb shell pm grant com.taha.aegis android.permission.READ_CONTACTS
adb shell pm grant com.taha.aegis android.permission.RECORD_AUDIO
adb shell cmd role add-role-holder android.app.role.CALL_SCREENING com.taha.aegis
adb shell cmd statusbar add-tile com.taha.aegis/.capture.SecureCaptureTileService
```

Accessibility must be enabled for `com.taha.aegis/com.taha.aegis.capture.AegisAccessibilityService` (Settings → Accessibility → Aegis, or `settings put secure enabled_accessibility_services ...`).

## Build

```bash
export JAVA_HOME=/usr/lib/jvm/java-17-openjdk-amd64
export ANDROID_HOME=/home/ubuntu/android-sdk ANDROID_SDK_ROOT=/home/ubuntu/android-sdk
export ROBOLECTRIC_DEPS=/home/ubuntu/robolectric-deps
cd aegis
/opt/gradle/gradle-8.9/bin/gradle --no-daemon assemblePersonalRelease testPersonalDebugUnitTest
```

55 unit/render tests pass. Release signing uses `keystore/aegis-release.jks` (alias `aegis`), configured in `keystore.properties`.

## Live verification (S23 Ultra, December 2026)

- **Scan** — 13 checks, 765 apps, score 86/100 (Grade A), trend across 3 scans.
- **App lock** — PIN keypad, wrong-PIN feedback and the full-screen overlay over 365Scores all work. Fingerprint unlock confirmed end-to-end. The lock screen sets `FLAG_SECURE`, so screenshots of it are black by design.
- **Text report** — More → Share report opens the Android share sheet with the full plain-text report in `EXTRA_TEXT`.
- **Screenshot** — verified file `Pictures/Aegis/shot-20261207-043828.png` (197,847 B), pulled and visually confirmed.
- **Screen recording (with mic)** — verified file `Movies/Aegis/rec-20261207-044019.mp4` (1,779,347 B, ~12 s); log shows "recording saved".
- **Secure capture** — Barwa (Dukhan Bank, FLAG_SECURE) was opened; Aegis saved `Documents/Aegis/secure-20261207-044128.txt` containing `Package: com.Barwa`, the window timestamp and the bank's on-screen text. The "Aegis capture" QS tile was added to the shade.
- **Private DNS** — tapping AdGuard DNS set `private_dns_mode=hostname` / `private_dns_specifier=dns.adguard-dns.com`; tapping Automatic restored `opportunistic`. Verified via `settings get global`.
- **Call shield** — after the 3.0.4 permission fix, `cmd role add-role-holder android.app.role.CALL_SCREENING com.taha.aegis` succeeds (`get-role-holders` → `com.taha.aegis`). The screen shows GRANTED, the rule toggles flip and persist, the call log loads real entries, and "Shield active" is ON. Actual call rejection was not exercised (needs a live incoming call); block rules ship OFF.
- **Firewall** — ON and ACTIVE; 0 apps blocked.
- **Device admin** — ACTIVE (`dumpsys device_policy` lists `com.taha.aegis/.admin.AegisAdminReceiver`).
- **SMS commands** — registered; a live delivery test was not run (needs a second phone; adb cannot inject SMS broadcasts).

### Developer mode (3.3)

Tools → Developer mode is a control panel for Android's development switches, all written through `WRITE_SECURE_SETTINGS` (the same one-time adb grant the DNS presets use):

- **Developer options** — the master switch (`development_settings_enabled`), with a confirmation dialog before turning it off because that also stops USB debugging.
- **USB debugging** (`adb_enabled`), **Wireless debugging** (`adb_wifi_enabled`), **Stay awake while charging** (`stay_on_while_plugged_in` = AC+USB+wireless) and **Verify apps over USB** (`verifier_verify_adb_installs`), each with live state read back from `Settings.Global`.
- **Set up for development** — one tap enables Developer options, USB debugging and stay-awake and disables ADB install verification.
- **Open system Developer options** — for settings Aegis cannot write (animation scales, mock-location app, and so on).
- The screen shows the current state of all five switches at the bottom.

### Keep online (3.4)

Tools → Keep online re-opens chosen apps on a timer, so apps that treat a recent launch as activity (Binance P2P presence, marketplace chats) keep showing you as online.

- **Any launchable app** can be added from a searchable picker; each entry has its own switch, so several apps can run on different timers at once.
- **Intervals:** 5, 10, 15, 30 min, 1 h, 3 h, 6 h, 24 h, or a custom 1–10080 minutes. Changing the interval re-anchors the next open one full interval out.
- **Live status:** each card shows last open time and a countdown; the shade notification shows the next open and has a Stop action. "Open now" fires a test open and marks it as manual.
- **Wake screen** (default on) turns the display on just before the launch so the app actually comes to the foreground when the phone is idle; with it off the app opens behind a locked screen.
- The timer runs as a specialUse foreground service with a partial wake lock, restarts after a reboot or app update (schedule reset so nothing launches during boot), and stops when the master switch is off.
- Background activity starts require **Display over other apps**; the screen blocks the switch and opens the grant page if it is missing. Notifications and unrestricted battery are offered as optional grants.
- **Unlock screen (3.4.1, default off)** — when the phone is locked at fire time, Aegis starts a transparent `UnlockHelperActivity` that turns the screen on, sets `showWhenLocked`/`turnScreenOn`, calls `KeyguardManager.requestDismissKeyguard`, and then launches the app. With no secure lock the swipe keyguard is dismissed automatically and the app opens in front. With a PIN/pattern/password Android refuses to dismiss the keyguard for any third-party app: the lock screen (bouncer) appears, the target is already loaded behind it, and it is re-launched and brought to the front as soon as the user authenticates (verified live, see below). The card shows the phone's secure-lock state, links to Smart Lock / lock screen settings, and offers a "Stay awake while charging" toggle (`stay_on_while_plugged_in`) so a charging phone never shows a keyguard at all.
- Aegis only brings the app to the front; it never taps or types inside it.

Live test (S23 Ultra, 10 Dec 2026): Binance (`com.binance.dev`) added from the picker, interval set to 1 minute, schedule on. "Open now" launched `com.binance.dev/com.eaas.launcher.activities.main.MainActivity` immediately; the timer then fired on schedule (`AegisKeepOnline: opened com.binance.dev ok=true` at 07:49:51) and the foreground switched from Aegis to Binance without any tap. The interval was then set to 10 minutes and the schedule left running.
Keyguard test (S23 Ultra, 10 Dec 2026, secure PIN lock): with Unlock screen on and Binance at 5 minutes, the phone was locked at 08:21. At 08:26:24 the timer fired (`opened com.binance.dev ok=true`), the helper logged `keyguard locked secure=true, requesting dismiss`, the screen woke and `mCurrentFocus=Bouncer` with `isKeyguardShowing=true`; Binance's task was already loaded behind the lock screen. After the phone was unlocked at 08:27:36 the helper logged `keyguard dismissed`, started `com.binance.dev/com.eaas.launcher.activities.main.MainActivity` (`startActivityAsUser:com.taha.aegis`) and Binance took input focus at 08:27:37. The option was then left off and the interval back at 10 minutes; "Stay awake while charging" is on.

### Recents peek (3.1–3.2, the Reddit trick)

The r/AndroidQuestions thread "Have we yet found a way to bypass screenshot blocking?" lists the app-switcher trick: tap square to show Recents, then screenshot the preview card. Aegis implements it natively through the accessibility service:

1. `performGlobalAction(GLOBAL_ACTION_RECENTS)` opens the app switcher.
2. After a 1.5 s settle, `takeScreenshot(Display.DEFAULT_DISPLAY, …)` grabs the frame (log: `AegisPeek: screenshot ok`).
3. The PNG lands in `Pictures/Aegis/peek-*.png`, a text note in `Documents/Aegis/secure-*.txt`, and the in-app card reports the result.

Tested results on this device:

- **Normal apps — works.** With TikTok as the previous app, `peek-20261207-051022.png` shows the full live TikTok card (video frame, captions, like counts) — a capture that MediaProjection would refuse only for FLAG_SECURE apps, and one that the Recents trick claims to deliver for blocked ones. With Manus behind, the chat card came through fully readable.
- **FLAG_SECURE apps — does not work.** With BM Online Business (`com.BanqueMisr.CorpMobileBanking`) as the previous app, `peek-20261207-051323.png` shows its card as a plain black rectangle with only the BM Online icon; the same frame renders the Manus and Aegis cards beside it in full. The system compositor blanks secure tasks before any capture API (screencap, MediaProjection, accessibility `takeScreenshot`) sees them, so the community trick cannot beat FLAG_SECURE on this build. The earlier manual test with Barwa showed the same black card plus the toast "Screen capture was not allowed".

The text fallback stays the reliable route for secure screens: open the app, pull the shade, tap "Aegis capture" (or use the Secure capture screen), and Aegis saves the accessible text of the window.

## Known limits

- Keep online opens apps; it cannot guarantee that a specific service marks you online — that depends on the app's own presence logic.
- **A secure keyguard cannot be dismissed by any third-party app.** Unlock screen can only ask the system to dismiss it: swipe-only locks are dismissed automatically, PIN/pattern/password locks show the lock screen and need the user's authentication (the app is already waiting behind it). For hands-free operation use Smart Lock (trusted place/device) or the stay-awake-while-charging toggle.
- **Call audio recording is impossible for third-party apps on Android 9+** — the platform only lets the default dialer / system apps tap the call audio stream. Aegis's call shield can block calls and log them, but it cannot record their audio; the three call-recorder helper apps on the phone use accessibility tricks, not real call audio.
- **FLAG_SECURE pixels cannot be captured** without root or a system-signed app. The Reddit "recents trick" was implemented and tested: the app-switcher card of a secure app is itself blacked out by the compositor (BM Online Business verified), so no capture route exists for third-party apps. Secure capture saves the accessible text of the screen instead; it cannot reconstruct images.
- Screenshot/recording use the system MediaProjection consent dialog once per session ("Share entire screen" must be chosen; the dialog defaults to one app).
- The Secure capture text cache is throttled and capped (700 nodes / 120k chars) to stay light; very fast screen changes may save slightly stale text.
- Fingerprint unlock requires an enrolled finger on the device; the toggle ships off.
- SMS commands need a second phone to send from.
- The `play` flavor (no SMS/QUERY_ALL_PACKAGES) is still available with `assemblePlayRelease`.

# Aegis 2.0 — final state

Version 2.0.0 (versionCode 2), package `com.taha.aegis`, minSdk 26, target/compile 35.
All original roadmap phases implemented:

- Phase 2: fingerprint unlock (platform BiometricPrompt, API 29+ manager), scan history + trend chart, daily WorkManager scan with notification, SMS commands (LOCK/RING/LOCATE/STATUS with PIN; receiver + parser).
- Phase 3: notification link guard (NotificationListenerService + LinkGuard heuristics), encrypted AES-256-GCM backup/restore with PBKDF2 passphrase (PIN excluded), per-app VPN firewall (VpnService, addAllowedApplication black-hole tunnel).
- Phase 4: adaptive navigation (bottom bar <600dp, NavigationRail >=600dp), FGS audit (AppLockService specialUse, VPN service declared), distribution flavors: `personal` (full permissions) and `play` (manifest removes QUERY_ALL_PACKAGES, RECEIVE_SMS, SEND_SMS, SmsCommandReceiver; UI hides SMS via BuildConfig.PERSONAL_BUILD).

Build commands (flavored):
```
export JAVA_HOME=/usr/lib/jvm/java-17-openjdk-amd64
export ANDROID_HOME=/home/ubuntu/android-sdk ANDROID_SDK_ROOT=/home/ubuntu/android-sdk
export ROBOLECTRIC_DEPS=/home/ubuntu/robolectric-deps
cd /home/ubuntu/aegis
/opt/gradle/gradle-8.9/bin/gradle --no-daemon assemblePersonalRelease testPersonalDebugUnitTest
/opt/gradle/gradle-8.9/bin/gradle --no-daemon assemblePlayRelease
```

Tests: 41 passing (BackupManager 5, DashboardRender 5, LinkGuard 6, PinHasher 5, RiskScorer 7, SecurityScoreCalculator 8, SmsCommandParser 5). Last full build: build7.log (personal) / build8.log (play).

Deliverables in dist:
- Aegis-2.0.0.apk (1.44 MB), SHA-256 07eec0797d3790dba769bfab00cd113e843d0bdc8527e049ceaa757f7af22073
- Aegis-2.0.0.apk.sha256
- Aegis-2.0.0-source.zip
- previews: dashboard, scan, lock, protection, firewall

Play APK verified: no QUERY_ALL_PACKAGES/SMS permissions, no SmsCommandReceiver.
Emulator still impossible (no KVM). Windows PC `device:959c571a-11e9-4e3b-b19e-166a295223bc` remains OFFLINE, so phone testing (wireless adb) not performed. User must wake PC/Manus and supply pairing IP:port + code + connect port.

## Live device testing (results, 2026-12-06)

Device: SM-S918B (Galaxy S23 Ultra), serial R5CW90QCDMP, Android 17 / SDK 37, 1080x2316. USB adb (wireless debugging pairing never worked; USB accepted by user).
Installed build: personal release, 1,438,956 bytes, SHA-256 07eec0797d3790dba769bfab00cd113e843d0bdc8527e049ceaa757f7af22073.

Verified live (screenshots in the PC workspace shots/ folder):
- Scan: 13 checks, 766 installed / 276 user apps, score 85-86, grade A; Scan tab 7 of 11 checks passed, trend with 3 scans.
- Apps tab: full app audit (765-766 apps, 47 high exposure, filters All/At risk/System).
- Lock tab: protection on, 4 requirements GRANTED, PIN keypad + wrong-PIN feedback ("Wrong PIN. Try again."), lock overlay raised over a protected app (365Scores) and "Aegis locked this app / Enter your 4-digit PIN" shown; watcher logs confirm detection + launch.
- Device admin: activated through the system dialog; dumpsys device_policy lists com.taha.aegis/.admin.AegisAdminReceiver; dashboard shows ACTIVE.
- Notification access: granted (Aegis toggle on in system Notification access list; NotificationGuardService bound).
- Protection & automation: daily scan on (WorkManager job scheduled), SMS commands on (RECEIVE_SMS/SEND_SMS granted), link guard, firewall ON with 1 blocked app, encrypted backup export + restore verified (415-byte .aegis file, magic AEGIS1).
- Network screen: mobile data / Wi-Fi detection, private IP + DNS, metered flag, VPN off, public-IP action.
- Storage & battery: 58.1 GB free of 222.1 GB, Aegis data 4.9 MB / cache 420 KB, battery health Good, 41.8 C, background app lock allowed.

Bugs found and fixed during live testing:
1. Scans returned 0 checks / 0 apps: BiometricManager.canAuthenticate threw SecurityException without USE_BIOMETRIC, aborting refresh. Fixed by adding the permission, wrapping each check in safeCheck() (INFO, weight 0 on failure) and guarding biometrics.
2. App-lock overlay missed launches right after a reinstall/update: the watcher was not restarted by the app process (only the Lock-tab toggle and BOOT_COMPLETED started it). Fixed in AegisApp.onCreate: start AppLockService when appLockEnabled && hasPin. Added AegisLock diagnostics logging and a try/catch around startActivity.
3. Device-admin activation screen closed instantly on Samsung: the intent was launched with FLAG_ACTIVITY_NEW_TASK ("Cannot start ADD_DEVICE_ADMIN as a new task"). Fixed startActivitySafely()/FixActions to add NEW_TASK only from non-Activity contexts.

Known limits: fingerprint unlock needs the user's enrolled finger; SMS commands need a second phone.

## Remaining-item checks (2026-12-07)

- Fingerprint unlock: toggle already ON (checked=true in the Lock tab). The overlay was raised over 365Scores and the Lock screen showed "Use fingerprint" ([300,2116][509,2161]); tapping it opened Samsung's BiometricPrompt ("Aegis / Unlock Aegis / Confirm your fingerprint to open this app"). The user touched the sensor and the protected app opened (focus moved to com.scores365/.dashboard.MainDashboardActivity, no re-lock). End-to-end PASS. LockActivity sets FLAG_SECURE, so screencaps of the lock screen are black (by design); verification used uiautomator dumps.
- Text report: More → Share report opened the system share sheet with "AEGIS SECURITY REPORT / Generated 06 Dec 2026, 23:44" and the plain-text report in EXTRA_TEXT (PC screenshot 43-share-chooser.png).
- Firewall / 4shared: the Internet firewall screen now reads "Firewall on — 0 apps blocked — ACTIVE"; the 4shared (com.forshared.files) rule is gone because the app is uninstalled. Firewall left ON.
- SMS commands: Remote SMS commands ON, RECEIVE_SMS/SEND_SMS granted, receiver registered. Live test skipped by the user; adb injection is impossible ("Permission Denial: not allowed to send broadcast android.provider.Telephony.SMS_RECEIVED from uid 2000"). A crafted-PDU helper exists at tools/sms_pdu.py (PC) but cannot be delivered without root.
- Device left on the Aegis dashboard; screen timeout restored to 30 s (was raised to 10 min during the fingerprint test).

## 3.0.4 (2026-12-07) — final
- Version 3.0.4 / versionCode 7, APK 1,507,240 B, sha256 50b5293bfb46d11ffb0af964b05ef871770500143d20b191c1b09845203d0a21.
- Fixed CallShieldService permission (BIND_CALL_SCREENING_SERVICE -> BIND_SCREENING_SERVICE); role grant now succeeds.
- Live-verified: screenshot, screen recording w/ mic, secure text capture (Barwa), private DNS AdGuard switch + revert, call shield GRANTED + toggles + call log, QS tile added.
- Phone left on Aegis dashboard; screen timeout restored to 30000 ms.

## 3.2.0 (2026-12-07) — Recents peek (Reddit trick), final
- Version 3.2.0 / versionCode 10, APK 1,523,648 B, sha256 f7869edd134fbd185227ec64b9d1726682f0a95589d4864a81f1112af53ce199.
- CDN: https://files.manuscdn.com/user_upload_by_module/session_file/310519663501903626/dYHOxWfYqqBcmNvt.apk
- Peek fixes: settle 700 -> 1500 ms (captures were taken mid "Opening Recents" animation); black threshold 12% -> 60% (dark video frames were misclassified); PNG always kept, text note always saved.
- Live test: with TikTok behind, peek-20261207-051022.png captured the full live TikTok card (readable). With BM Online Business (com.BanqueMisr.CorpMobileBanking) behind, peek-20261207-051323.png shows the BM card as a black rectangle with only the icon, while the Manus/Aegis cards beside it render fully -> the compositor blanks FLAG_SECURE tasks before any capture API, so the community trick cannot beat FLAG_SECURE without root/system app. Text fallback remains the working route for secure screens.
- README updated (dist/README.md); source zip rebuilt.

## 3.3.1 (2026-12-07)
- Cosmetic fix found in the 3.3.0 live test screenshot: the master card on the Developer mode screen showed the "Developer options" label twice (header row and toggle row). The toggle row now reads "Show the menu in Settings" with subtitle "Settings → System → Developer options becomes visible".
- versionCode 13, versionName 3.3.1. Build + unit tests green; installed over 3.3.0 and verified on the S23 Ultra: all five switches still read the real Settings.Global state (dev=1, adb=1, wifi=1, stay=0, verify=0).

## 3.4.0 (2026-12-10) — Keep online (scheduled app opener)
- Version 3.4.0 / versionCode 14, APK 1,540,184 B, sha256 03e0b283ba147510c6b8c6aaa411c6d7aa6779952ffdba5d5b08ed0c0690d99c.
- CDN: https://files.manuscdn.com/user_upload_by_module/session_file/310519663501903626/cAHYzEsPpBgmolzu.apk
- New automation package: ScheduledApp + AutomationStore (SharedPreferences JSON, revision counter), KeepOnlineService (specialUse FGS + partial wake lock + 1 s ticker; launches packageManager launch intents), AutomationBootReceiver (BOOT_COMPLETED / MY_PACKAGE_REPLACED, resets schedule).
- New UI: KeepOnlineScreen (master switch, permission rows, per-app cards with interval chips 5m..24h + custom 1..10080, Open now, delete, wake-screen toggle, countdown) and KeepOnlinePickerScreen (searchable launcher picker). Route keeponline + keeponline/picker; Tools tile under new Automation section.
- Manifest: WAKE_LOCK, .automation.KeepOnlineService (specialUse), .automation.AutomationBootReceiver.
- Unit tests: AutomationStoreTest (8 tests, Robolectric sdk 34) — 47 tests total green.
- Live test on S23 Ultra: Binance (com.binance.dev) added, 1 min interval, schedule on -> Open now launched Binance MainActivity; scheduled fire at 07:49:51 logged "opened com.binance.dev ok=true" and foreground switched Aegis -> Binance. Interval then set to 10 min, schedule left running, phone on Keep online screen, timeout 30000.
- Build note: sandbox Kotlin daemon crashes intermittently ("daemon terminated unexpectedly"); use -Pkotlin.compiler.execution.strategy=in-process.

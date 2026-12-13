package com.taha.aegis.data

import android.accessibilityservice.AccessibilityServiceInfo
import android.app.KeyguardManager
import android.app.admin.DevicePolicyManager
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import android.util.Log
import android.view.accessibility.AccessibilityManager
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

class SecurityRepository(private val context: Context) {

    fun runChecks(apps: List<AppRiskInfo>, network: NetworkStatus): List<SecurityCheck> = listOf(
        safeCheck("screen_lock", "Screen lock") { screenLockCheck() },
        safeCheck("biometric", "Biometric unlock") { biometricCheck() },
        safeCheck("encryption", "Storage encryption") { encryptionCheck() },
        safeCheck("root", "Root / tamper signs") { rootCheck() },
        safeCheck("patch", "Security patch") { patchCheck() },
        safeCheck("play_protect", "App verification") { playProtectCheck() },
        safeCheck("developer_options", "Developer options") { developerOptionsCheck() },
        safeCheck("usb_debugging", "USB debugging") { usbDebuggingCheck() },
        safeCheck("unknown_sources", "App installers") { unknownSourcesCheck(apps) },
        safeCheck("accessibility", "Accessibility access") { accessibilityCheck() },
        safeCheck("device_admin", "Device admin") { deviceAdminCheck() },
        safeCheck("vpn", "VPN") { vpnCheck(network) },
        safeCheck("wifi", "Wi-Fi security") { wifiCheck(network) }
    )

    /**
     * A single check must never take the whole scan down. If a vendor ROM changes
     * an API's permission requirements, report that check as informational and
     * keep the remaining results.
     */
    private fun safeCheck(id: String, title: String, block: () -> SecurityCheck): SecurityCheck =
        runCatching(block).getOrElse { error ->
            Log.w("Aegis", "Check '$id' failed", error)
            SecurityCheck(
                id = id,
                title = title,
                description = "This check could not run on this device.",
                detail = "Check unavailable: ${error.message ?: error.javaClass.simpleName}",
                status = CheckStatus.INFO,
                weight = 0,
                fix = FixAction.NONE
            )
        }

    private fun screenLockCheck(): SecurityCheck {
        val keyguard = context.getSystemService(KeyguardManager::class.java)
        val secure = keyguard?.isDeviceSecure == true
        return SecurityCheck(
            id = "screen_lock",
            title = "Screen lock",
            description = "A PIN, pattern or password stops someone holding your phone from opening it.",
            detail = if (secure) "A secure screen lock is configured." else "No secure screen lock is configured.",
            status = if (secure) CheckStatus.PASS else CheckStatus.FAIL,
            weight = 20,
            fix = if (secure) FixAction.NONE else FixAction.SCREEN_LOCK
        )
    }

    private fun biometricCheck(): SecurityCheck {
        val enrolled = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val manager = context.getSystemService(android.hardware.biometrics.BiometricManager::class.java)
                manager?.canAuthenticate(
                    android.hardware.biometrics.BiometricManager.Authenticators.BIOMETRIC_WEAK
                ) == android.hardware.biometrics.BiometricManager.BIOMETRIC_SUCCESS
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                @Suppress("DEPRECATION")
                val result = context.getSystemService(android.hardware.biometrics.BiometricManager::class.java)
                    ?.canAuthenticate()
                result == android.hardware.biometrics.BiometricManager.BIOMETRIC_SUCCESS
            } else {
                context.packageManager.hasSystemFeature(PackageManager.FEATURE_FINGERPRINT) &&
                    context.getSystemService(KeyguardManager::class.java).isDeviceSecure
            }
        }.getOrDefault(false)
        val hasHardware = context.packageManager.hasSystemFeature(PackageManager.FEATURE_FINGERPRINT)
        val detail = when {
            enrolled -> "Fingerprint or face unlock is enrolled."
            !hasHardware -> "This device has no biometric hardware."
            else -> "No fingerprint or face is enrolled."
        }
        return SecurityCheck(
            id = "biometric",
            title = "Biometric unlock",
            description = "Fingerprint or face unlock makes a strong screen lock convenient to use every time.",
            detail = detail,
            status = if (enrolled) CheckStatus.PASS else CheckStatus.WARN,
            weight = 4,
            fix = if (enrolled) FixAction.NONE else FixAction.SCREEN_LOCK
        )
    }

    private fun encryptionCheck(): SecurityCheck {
        val status = runCatching {
            context.getSystemService(DevicePolicyManager::class.java).storageEncryptionStatus
        }.getOrDefault(DevicePolicyManager.ENCRYPTION_STATUS_UNSUPPORTED)

        val encrypted = status == DevicePolicyManager.ENCRYPTION_STATUS_ACTIVE ||
            status == DevicePolicyManager.ENCRYPTION_STATUS_ACTIVE_PER_USER ||
            status == DevicePolicyManager.ENCRYPTION_STATUS_ACTIVE_DEFAULT_KEY

        val detail = when (status) {
            DevicePolicyManager.ENCRYPTION_STATUS_ACTIVE -> "Device storage is encrypted."
            DevicePolicyManager.ENCRYPTION_STATUS_ACTIVE_PER_USER -> "Storage is encrypted with your credentials."
            DevicePolicyManager.ENCRYPTION_STATUS_ACTIVE_DEFAULT_KEY -> "File-based encryption is active."
            DevicePolicyManager.ENCRYPTION_STATUS_INACTIVE -> "Storage is not encrypted."
            DevicePolicyManager.ENCRYPTION_STATUS_UNSUPPORTED -> "Encryption status unavailable on this device."
            else -> "Encryption is being configured."
        }
        return SecurityCheck(
            id = "encryption",
            title = "Storage encryption",
            description = "Encryption keeps your files unreadable if the phone is lost or its storage is removed.",
            detail = detail,
            status = when {
                encrypted -> CheckStatus.PASS
                status == DevicePolicyManager.ENCRYPTION_STATUS_INACTIVE -> CheckStatus.FAIL
                else -> CheckStatus.INFO
            },
            weight = 10,
            fix = FixAction.SECURITY_SETTINGS
        )
    }

    private fun rootCheck(): SecurityCheck {
        val indicators = rootIndicators()
        return SecurityCheck(
            id = "root",
            title = "Root / tamper signs",
            description = "A rooted phone can let apps bypass Android's app sandbox and security model.",
            detail = if (indicators.isEmpty()) {
                "No common root indicators were found."
            } else {
                "Possible root indicators: ${indicators.joinToString(", ")}."
            },
            status = if (indicators.isEmpty()) CheckStatus.PASS else CheckStatus.FAIL,
            weight = 15,
            fix = FixAction.NONE
        )
    }

    private fun rootIndicators(): List<String> {
        val paths = listOf(
            "/system/bin/su",
            "/system/xbin/su",
            "/sbin/su",
            "/data/local/su",
            "/data/local/bin/su",
            "/data/local/xbin/su",
            "/system/sd/xbin/su",
            "/system/bin/failsafe/su",
            "/system/app/Superuser.apk",
            "/system/app/SuperSU.apk"
        )
        val found = paths.filter { File(it).exists() }.toMutableList()
        if (Build.TAGS?.contains("test-keys") == true) found.add("test-keys build")
        runCatching {
            context.packageManager.getPackageInfo("com.topjohnwu.magisk", 0)
            found.add("Magisk")
        }
        return found
    }

    private fun patchCheck(): SecurityCheck {
        val patch = Build.VERSION.SECURITY_PATCH
        val date = runCatching {
            SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(patch)
        }.getOrNull()

        if (date == null) {
            return SecurityCheck(
                id = "patch",
                title = "Security patch",
                description = "Monthly Android patches close known vulnerabilities.",
                detail = "Patch date unavailable on this device.",
                status = CheckStatus.INFO,
                weight = 15,
                fix = FixAction.SYSTEM_UPDATE
            )
        }

        val ageDays = TimeUnit.MILLISECONDS.toDays(System.currentTimeMillis() - date.time)
        val status = when {
            ageDays <= 120 -> CheckStatus.PASS
            ageDays <= 365 -> CheckStatus.WARN
            else -> CheckStatus.FAIL
        }
        return SecurityCheck(
            id = "patch",
            title = "Security patch",
            description = "Monthly Android patches close known vulnerabilities.",
            detail = "Patch level $patch — $ageDays days old.",
            status = status,
            weight = 15,
            fix = FixAction.SYSTEM_UPDATE
        )
    }

    private fun playProtectCheck(): SecurityCheck {
        val enabled = runCatching {
            Settings.Secure.getInt(context.contentResolver, "package_verifier_enable", 1) == 1
        }.getOrDefault(true)
        return SecurityCheck(
            id = "play_protect",
            title = "App verification",
            description = "Google Play Protect or your device's equivalent checks apps for harmful behaviour.",
            detail = if (enabled) "App verification is enabled." else "App verification is disabled in system settings.",
            status = if (enabled) CheckStatus.PASS else CheckStatus.WARN,
            weight = 8,
            fix = FixAction.SECURITY_SETTINGS
        )
    }

    private fun developerOptionsCheck(): SecurityCheck {
        val enabled = runCatching {
            Settings.Global.getInt(
                context.contentResolver,
                Settings.Global.DEVELOPMENT_SETTINGS_ENABLED,
                0
            ) == 1
        }.getOrDefault(false)
        return SecurityCheck(
            id = "developer_options",
            title = "Developer options",
            description = "Developer options are a powerful tool; leaving them on widens the attack surface.",
            detail = if (enabled) "Developer options are enabled." else "Developer options are off.",
            status = if (enabled) CheckStatus.WARN else CheckStatus.PASS,
            weight = 4,
            fix = if (enabled) FixAction.DEVELOPER_SETTINGS else FixAction.NONE
        )
    }

    private fun usbDebuggingCheck(): SecurityCheck {
        val enabled = runCatching {
            Settings.Global.getInt(context.contentResolver, Settings.Global.ADB_ENABLED, 0) == 1
        }.getOrDefault(false)
        return SecurityCheck(
            id = "usb_debugging",
            title = "USB debugging",
            description = "USB debugging lets a connected computer control your phone. Turn it off when not developing.",
            detail = if (enabled) "USB debugging (ADB) is enabled." else "USB debugging is off.",
            status = if (enabled) CheckStatus.WARN else CheckStatus.PASS,
            weight = 10,
            fix = if (enabled) FixAction.DEVELOPER_SETTINGS else FixAction.NONE
        )
    }

    private fun unknownSourcesCheck(apps: List<AppRiskInfo>): SecurityCheck {
        val installers = apps.filter {
            !it.isSystem && it.permissions.contains(android.Manifest.permission.REQUEST_INSTALL_PACKAGES)
        }
        val names = installers.take(3).joinToString(", ") { it.label }
        val status = when {
            installers.isEmpty() -> CheckStatus.PASS
            installers.size < 5 -> CheckStatus.INFO
            else -> CheckStatus.WARN
        }
        val detail = when {
            installers.isEmpty() -> "No user-installed apps can install other apps."
            installers.size < 5 -> "${installers.size} app(s) can install other apps: $names."
            else -> "${installers.size} apps can install other apps: $names…"
        }
        return SecurityCheck(
            id = "unknown_sources",
            title = "App installers",
            description = "Apps allowed to install other apps can bypass the Play Store's review.",
            detail = detail,
            status = status,
            weight = 8,
            fix = FixAction.SECURITY_SETTINGS
        )
    }

    private fun accessibilityCheck(): SecurityCheck {
        val services = runCatching {
            context.getSystemService(AccessibilityManager::class.java)
                .getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
        }.getOrDefault(emptyList())

        val thirdParty = services.mapNotNull { info ->
            val serviceInfo = info.resolveInfo?.serviceInfo ?: return@mapNotNull null
            if (serviceInfo.packageName == context.packageName) return@mapNotNull null
            runCatching {
                val appInfo = context.packageManager.getApplicationInfo(serviceInfo.packageName, 0)
                if ((appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0) null
                else context.packageManager.getApplicationLabel(appInfo).toString()
            }.getOrNull()
        }

        return SecurityCheck(
            id = "accessibility",
            title = "Accessibility access",
            description = "Accessibility services can read screen content and tap for you. Only keep ones you trust.",
            detail = if (thirdParty.isEmpty()) {
                "No third-party accessibility services are active."
            } else {
                "${thirdParty.size} active: ${thirdParty.joinToString(", ")}."
            },
            status = if (thirdParty.isEmpty()) CheckStatus.PASS else CheckStatus.WARN,
            weight = 10,
            fix = if (thirdParty.isEmpty()) FixAction.NONE else FixAction.ACCESSIBILITY_SETTINGS
        )
    }

    private fun deviceAdminCheck(): SecurityCheck {
        val admins = runCatching {
            context.getSystemService(DevicePolicyManager::class.java).activeAdmins.orEmpty()
        }.getOrDefault(emptyList())
        val names = admins.mapNotNull { component ->
            runCatching {
                context.packageManager
                    .getApplicationLabel(context.packageManager.getApplicationInfo(component.packageName, 0))
                    .toString()
            }.getOrNull()
        }
        return SecurityCheck(
            id = "device_admin",
            title = "Device admin",
            description = "Device admin apps can lock or wipe your phone. Keep only apps you deliberately trust.",
            detail = if (names.isEmpty()) "No device admin apps are active." else "Active: ${names.joinToString(", ")}.",
            status = CheckStatus.INFO,
            weight = 0,
            fix = FixAction.DEVICE_ADMIN
        )
    }

    private fun vpnCheck(network: NetworkStatus): SecurityCheck = SecurityCheck(
        id = "vpn",
        title = "VPN",
        description = "A trusted VPN protects traffic on untrusted Wi-Fi. Avoid free VPNs that sell data.",
        detail = if (network.vpnActive) "A VPN connection is active." else "No VPN is active.",
        status = CheckStatus.INFO,
        weight = 0,
        fix = FixAction.NONE
    )

    private fun wifiCheck(network: NetworkStatus): SecurityCheck {
        if (network.transport != Transport.WIFI) {
            return SecurityCheck(
                id = "wifi",
                title = "Wi-Fi security",
                description = "Open Wi-Fi networks can be monitored or impersonated.",
                detail = "Not connected to Wi-Fi.",
                status = CheckStatus.INFO,
                weight = 10,
                fix = FixAction.NONE
            )
        }
        val security = network.wifiSecurity
        val status = when {
            security == null || security == "Unknown" -> CheckStatus.INFO
            security == "Open" -> CheckStatus.FAIL
            security == "Enhanced Open" -> CheckStatus.WARN
            security == "WEP" -> CheckStatus.WARN
            else -> CheckStatus.PASS
        }
        val networkName = network.wifiSsid ?: "this network"
        return SecurityCheck(
            id = "wifi",
            title = "Wi-Fi security",
            description = "Open Wi-Fi networks can be monitored or impersonated.",
            detail = when {
                security == null -> "Connected to $networkName; encryption could not be determined."
                security == "Open" -> "Connected to an open network ($networkName)."
                else -> "Connected to $networkName using $security."
            },
            status = status,
            weight = 10,
            fix = if (status == CheckStatus.FAIL) FixAction.WIFI_SETTINGS else FixAction.NONE
        )
    }
}

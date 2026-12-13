package com.taha.aegis.data

import android.accessibilityservice.AccessibilityServiceInfo
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class AppScanner(private val context: Context) {

    suspend fun scan(): List<AppRiskInfo> = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val admins = activeAdminPackages()
        val accessibilityPackages = enabledAccessibilityPackages()
        val notificationPackages = notificationListenerPackages()

        @Suppress("DEPRECATION")
        val packages = pm.getInstalledPackages(PackageManager.GET_PERMISSIONS)

        packages.mapNotNull { pkg ->
            val app = pkg.applicationInfo ?: return@mapNotNull null
            if (pkg.packageName == context.packageName) return@mapNotNull null

            val permissions = pkg.requestedPermissions?.toList().orEmpty()
            val isSystem = (app.flags and
                (ApplicationInfo.FLAG_SYSTEM or ApplicationInfo.FLAG_UPDATED_SYSTEM_APP)) != 0
            val installer = installerOf(pm, pkg.packageName)

            val flags = buildList {
                if (app.targetSdkVersion < 30) add(AppFlag.OUTDATED_TARGET)
                if (!isSystem && installer !in KNOWN_STORES) add(AppFlag.SIDELOADED)
                if ((app.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0) add(AppFlag.DEBUGGABLE)
                if (pkg.packageName in accessibilityPackages) add(AppFlag.ACCESSIBILITY)
                if (pkg.packageName in admins) add(AppFlag.DEVICE_ADMIN)
                if (permissions.contains(android.Manifest.permission.REQUEST_INSTALL_PACKAGES)) {
                    add(AppFlag.INSTALL_PACKAGES)
                }
                if (pkg.packageName in notificationPackages) add(AppFlag.NOTIFICATION_ACCESS)
            }

            val score = RiskScorer.score(permissions, flags)
            AppRiskInfo(
                packageName = pkg.packageName,
                label = runCatching { pm.getApplicationLabel(app).toString() }
                    .getOrDefault(pkg.packageName),
                isSystem = isSystem,
                versionName = pkg.versionName ?: "—",
                targetSdk = app.targetSdkVersion,
                minSdk = app.minSdkVersion,
                installer = installer,
                permissions = permissions,
                flags = flags,
                riskScore = score,
                riskLevel = RiskScorer.level(score)
            )
        }.sortedWith(compareByDescending<AppRiskInfo> { it.riskScore }.thenBy { it.label.lowercase() })
    }

    private fun installerOf(pm: PackageManager, packageName: String): String? = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            pm.getInstallSourceInfo(packageName).installingPackageName
        } else {
            @Suppress("DEPRECATION")
            pm.getInstallerPackageName(packageName)
        }
    }.getOrNull()

    private fun activeAdminPackages(): Set<String> = runCatching {
        context.getSystemService(DevicePolicyManager::class.java)
            .activeAdmins
            ?.map { it.packageName }
            ?.toSet()
            .orEmpty()
    }.getOrDefault(emptySet())

    private fun enabledAccessibilityPackages(): Set<String> = runCatching {
        context.getSystemService(AccessibilityManager::class.java)
            .getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
            .mapNotNull { it.resolveInfo?.serviceInfo?.packageName }
            .toSet()
    }.getOrDefault(emptySet())

    private fun notificationListenerPackages(): Set<String> = runCatching {
        Settings.Secure.getString(
            context.contentResolver,
            "enabled_notification_listeners"
        ).orEmpty()
            .split(":")
            .mapNotNull { ComponentName.unflattenFromString(it)?.packageName }
            .toSet()
    }.getOrDefault(emptySet())

    private companion object {
        val KNOWN_STORES = setOf(
            "com.android.vending",
            "com.google.android.packageinstaller",
            "com.android.packageinstaller",
            "com.sec.android.app.samsungapps",
            "com.huawei.appmarket",
            "com.xiaomi.mipicks",
            "com.amazon.venezia",
            "com.oppo.market",
            "com.heytap.market",
            "com.vivo.appstore"
        )
    }
}

package com.taha.aegis.data

/** Result state of a single device security check. */
enum class CheckStatus { PASS, WARN, FAIL, INFO }

/** Where the user should be sent to resolve an issue. */
enum class FixAction {
    NONE,
    SCREEN_LOCK,
    DEVELOPER_SETTINGS,
    SECURITY_SETTINGS,
    SYSTEM_UPDATE,
    WIFI_SETTINGS,
    ACCESSIBILITY_SETTINGS,
    DEVICE_ADMIN,
    USAGE_ACCESS,
    OVERLAY,
    BATTERY_OPTIMIZATION,
    LOCATION_PERMISSION,
    APP_SETTINGS
}

data class SecurityCheck(
    val id: String,
    val title: String,
    val description: String,
    val detail: String,
    val status: CheckStatus,
    val weight: Int,
    val fix: FixAction = FixAction.NONE
)

enum class RiskLevel { LOW, MEDIUM, HIGH }

/** Notable behaviours detected while auditing an installed app. */
enum class AppFlag(val label: String) {
    OUTDATED_TARGET("Old Android target"),
    SIDELOADED("Sideloaded"),
    DEBUGGABLE("Debuggable"),
    ACCESSIBILITY("Accessibility service"),
    DEVICE_ADMIN("Device admin"),
    INSTALL_PACKAGES("Can install apps"),
    NOTIFICATION_ACCESS("Reads notifications"),
    USAGE_ACCESS("Usage access")
}

data class AppRiskInfo(
    val packageName: String,
    val label: String,
    val isSystem: Boolean,
    val versionName: String,
    val targetSdk: Int,
    val minSdk: Int,
    val installer: String?,
    val permissions: List<String>,
    val flags: List<AppFlag>,
    val riskScore: Int,
    val riskLevel: RiskLevel
)

enum class Transport { WIFI, CELLULAR, ETHERNET, VPN, OTHER, NONE }

data class NetworkStatus(
    val connected: Boolean = false,
    val transport: Transport = Transport.NONE,
    val validated: Boolean = false,
    val metered: Boolean = false,
    val wifiSsid: String? = null,
    val wifiSecurity: String? = null,
    val wifiSignalLevel: Int? = null,
    val wifiLinkSpeedMbps: Int? = null,
    val ipAddress: String? = null,
    val dnsServers: List<String> = emptyList(),
    val vpnActive: Boolean = false
)

data class StorageInfo(
    val totalBytes: Long = 0L,
    val freeBytes: Long = 0L,
    val appBytes: Long = 0L,
    val cacheBytes: Long = 0L,
    val externalMounted: Boolean = false,
    val externalTotalBytes: Long = 0L,
    val externalFreeBytes: Long = 0L
) {
    val usedBytes: Long get() = (totalBytes - freeBytes).coerceAtLeast(0L)
    val usedFraction: Float
        get() = if (totalBytes > 0L) (usedBytes.toDouble() / totalBytes).toFloat() else 0f
}

data class BatteryInfo(
    val levelPercent: Int = 0,
    val charging: Boolean = false,
    val plugged: Boolean = false,
    val health: String = "Unknown",
    val temperatureC: Float = 0f,
    val technology: String = "Unknown",
    val powerSave: Boolean = false,
    val ignoringOptimizations: Boolean = false
)

package com.taha.aegis.data

/**
 * Computes an "exposure" score for an app from the permissions it requests and
 * the behaviours it was seen exhibiting. The score is a heuristic, not a
 * verdict: a messaging app legitimately reading SMS will score high.
 */
object RiskScorer {

    private val permissionWeights: Map<String, Int> = mapOf(
        "android.permission.READ_SMS" to 25,
        "android.permission.RECEIVE_SMS" to 20,
        "android.permission.SEND_SMS" to 20,
        "android.permission.READ_CALL_LOG" to 15,
        "android.permission.WRITE_CALL_LOG" to 15,
        "android.permission.CALL_PHONE" to 8,
        "android.permission.BIND_ACCESSIBILITY_SERVICE" to 30,
        "android.permission.SYSTEM_ALERT_WINDOW" to 12,
        "android.permission.REQUEST_INSTALL_PACKAGES" to 15,
        "android.permission.BIND_DEVICE_ADMIN" to 20,
        "android.permission.BIND_NOTIFICATION_LISTENER_SERVICE" to 15,
        "android.permission.PACKAGE_USAGE_STATS" to 8,
        "android.permission.MANAGE_EXTERNAL_STORAGE" to 15,
        "android.permission.RECORD_AUDIO" to 8,
        "android.permission.CAMERA" to 6,
        "android.permission.ACCESS_FINE_LOCATION" to 6,
        "android.permission.ACCESS_BACKGROUND_LOCATION" to 8,
        "android.permission.READ_CONTACTS" to 8,
        "android.permission.WRITE_CONTACTS" to 6,
        "android.permission.READ_PHONE_STATE" to 4,
        "android.permission.WRITE_SETTINGS" to 6,
        "android.permission.READ_EXTERNAL_STORAGE" to 2,
        "android.permission.WRITE_EXTERNAL_STORAGE" to 2,
        "android.permission.GET_ACCOUNTS" to 4,
        "android.permission.READ_CALENDAR" to 3,
        "android.permission.BODY_SENSORS" to 4
    )

    private val flagWeights: Map<AppFlag, Int> = mapOf(
        AppFlag.OUTDATED_TARGET to 10,
        AppFlag.SIDELOADED to 8,
        AppFlag.DEBUGGABLE to 15,
        AppFlag.ACCESSIBILITY to 25,
        AppFlag.DEVICE_ADMIN to 20,
        AppFlag.INSTALL_PACKAGES to 0,
        AppFlag.NOTIFICATION_ACCESS to 0,
        AppFlag.USAGE_ACCESS to 0
    )

    fun score(permissions: Collection<String>, flags: Collection<AppFlag>): Int {
        val permissionScore = permissions.distinct().sumOf { permissionWeights[it] ?: 0 }
        val flagScore = flags.distinct().sumOf { flagWeights[it] ?: 0 }
        return (permissionScore + flagScore).coerceIn(0, 100)
    }

    fun level(score: Int): RiskLevel = when {
        score >= 55 -> RiskLevel.HIGH
        score >= 25 -> RiskLevel.MEDIUM
        else -> RiskLevel.LOW
    }

    fun weightOf(permission: String): Int = permissionWeights[permission] ?: 0
}

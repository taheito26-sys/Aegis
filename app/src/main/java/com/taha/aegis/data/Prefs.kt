package com.taha.aegis.data

import android.content.Context

class Prefs(context: Context) {

    private val sp = context.applicationContext
        .getSharedPreferences("aegis_prefs", Context.MODE_PRIVATE)

    var appLockEnabled: Boolean
        get() = sp.getBoolean(KEY_APP_LOCK, false)
        set(value) = sp.edit().putBoolean(KEY_APP_LOCK, value).apply()

    var lockedApps: Set<String>
        get() = sp.getStringSet(KEY_LOCKED_APPS, emptySet())?.toSet().orEmpty()
        set(value) = sp.edit().putStringSet(KEY_LOCKED_APPS, value).apply()

    var lastScanAt: Long
        get() = sp.getLong(KEY_LAST_SCAN, 0L)
        set(value) = sp.edit().putLong(KEY_LAST_SCAN, value).apply()

    var lastScore: Int
        get() = sp.getInt(KEY_LAST_SCORE, 0)
        set(value) = sp.edit().putInt(KEY_LAST_SCORE, value).apply()

    var lastGrade: String
        get() = sp.getString(KEY_LAST_GRADE, "—").orEmpty()
        set(value) = sp.edit().putString(KEY_LAST_GRADE, value).apply()

    var lastIssues: Int
        get() = sp.getInt(KEY_LAST_ISSUES, 0)
        set(value) = sp.edit().putInt(KEY_LAST_ISSUES, value).apply()

    var biometricUnlock: Boolean
        get() = sp.getBoolean(KEY_BIOMETRIC, false)
        set(value) = sp.edit().putBoolean(KEY_BIOMETRIC, value).apply()

    var smsCommandsEnabled: Boolean
        get() = sp.getBoolean(KEY_SMS_COMMANDS, false)
        set(value) = sp.edit().putBoolean(KEY_SMS_COMMANDS, value).apply()

    var notificationGuard: Boolean
        get() = sp.getBoolean(KEY_NOTIFICATION_GUARD, false)
        set(value) = sp.edit().putBoolean(KEY_NOTIFICATION_GUARD, value).apply()

    var scheduledScans: Boolean
        get() = sp.getBoolean(KEY_SCHEDULED_SCANS, false)
        set(value) = sp.edit().putBoolean(KEY_SCHEDULED_SCANS, value).apply()

    var firewallEnabled: Boolean
        get() = sp.getBoolean(KEY_FIREWALL, false)
        set(value) = sp.edit().putBoolean(KEY_FIREWALL, value).apply()

    var firewallBlockedApps: Set<String>
        get() = sp.getStringSet(KEY_FIREWALL_APPS, emptySet())?.toSet().orEmpty()
        set(value) = sp.edit().putStringSet(KEY_FIREWALL_APPS, value).apply()

    var callShieldEnabled: Boolean
        get() = sp.getBoolean(KEY_CALL_SHIELD, false)
        set(value) = sp.edit().putBoolean(KEY_CALL_SHIELD, value).apply()

    var blockHiddenCalls: Boolean
        get() = sp.getBoolean(KEY_BLOCK_HIDDEN, true)
        set(value) = sp.edit().putBoolean(KEY_BLOCK_HIDDEN, value).apply()

    var blockNonContacts: Boolean
        get() = sp.getBoolean(KEY_BLOCK_NON_CONTACTS, false)
        set(value) = sp.edit().putBoolean(KEY_BLOCK_NON_CONTACTS, value).apply()

    var callBlacklist: Set<String>
        get() = sp.getStringSet(KEY_CALL_BLACKLIST, emptySet())?.toSet().orEmpty()
        set(value) = sp.edit().putStringSet(KEY_CALL_BLACKLIST, value).apply()

    var captureMic: Boolean
        get() = sp.getBoolean(KEY_CAPTURE_MIC, false)
        set(value) = sp.edit().putBoolean(KEY_CAPTURE_MIC, value).apply()

    var privateDnsPreset: String
        get() = sp.getString(KEY_PRIVATE_DNS, "off").orEmpty()
        set(value) = sp.edit().putString(KEY_PRIVATE_DNS, value).apply()

    /** "timestamp|number|reason" lines, newest first, capped at 50. */
    fun addBlockedCall(number: String?, reason: String) {
        val line = "${System.currentTimeMillis()}|${number.orEmpty()}|$reason"
        val lines = (sp.getString(KEY_BLOCKED_CALLS, "").orEmpty().lines() + line)
            .filter { it.isNotBlank() }
            .takeLast(50)
            .reversed()
        sp.edit().putString(KEY_BLOCKED_CALLS, lines.joinToString("\n")).apply()
    }

    fun blockedCalls(): List<String> =
        sp.getString(KEY_BLOCKED_CALLS, "").orEmpty().lines().filter { it.isNotBlank() }

    var scanHistoryJson: String?
        get() = sp.getString(KEY_SCAN_HISTORY, null)
        set(value) = sp.edit().putString(KEY_SCAN_HISTORY, value).apply()

    val hasPin: Boolean get() = sp.contains(KEY_PIN_SALT)

    val pinRecord: PinHasher.Record?
        get() {
            val salt = sp.getString(KEY_PIN_SALT, null) ?: return null
            val hash = sp.getString(KEY_PIN_HASH, null) ?: return null
            val iterations = sp.getInt(KEY_PIN_ITERATIONS, 0)
            return PinHasher.Record(salt, hash, iterations)
        }

    fun savePin(record: PinHasher.Record) {
        sp.edit()
            .putString(KEY_PIN_SALT, record.saltBase64)
            .putString(KEY_PIN_HASH, record.hashBase64)
            .putInt(KEY_PIN_ITERATIONS, record.iterations)
            .apply()
    }

    fun clearPin() {
        sp.edit()
            .remove(KEY_PIN_SALT)
            .remove(KEY_PIN_HASH)
            .remove(KEY_PIN_ITERATIONS)
            .putBoolean(KEY_APP_LOCK, false)
            .apply()
    }

    /** Settings that are safe to move between devices. The PIN hash is deliberately excluded. */
    fun exportableSnapshot(): Map<String, Any> = mapOf(
        "appLockEnabled" to appLockEnabled,
        "lockedApps" to lockedApps.toList(),
        "biometricUnlock" to biometricUnlock,
        "smsCommandsEnabled" to smsCommandsEnabled,
        "notificationGuard" to notificationGuard,
        "scheduledScans" to scheduledScans,
        "firewallEnabled" to firewallEnabled,
        "firewallBlockedApps" to firewallBlockedApps.toList()
    )

    @Suppress("UNCHECKED_CAST")
    fun restoreSnapshot(values: Map<String, Any?>) {
        appLockEnabled = values["appLockEnabled"] as? Boolean ?: false
        lockedApps = (values["lockedApps"] as? List<String>)?.toSet().orEmpty()
        biometricUnlock = values["biometricUnlock"] as? Boolean ?: false
        smsCommandsEnabled = values["smsCommandsEnabled"] as? Boolean ?: false
        notificationGuard = values["notificationGuard"] as? Boolean ?: false
        scheduledScans = values["scheduledScans"] as? Boolean ?: false
        firewallEnabled = values["firewallEnabled"] as? Boolean ?: false
        firewallBlockedApps = (values["firewallBlockedApps"] as? List<String>)?.toSet().orEmpty()
    }

    private companion object {
        const val KEY_APP_LOCK = "app_lock_enabled"
        const val KEY_LOCKED_APPS = "locked_apps"
        const val KEY_LAST_SCAN = "last_scan_at"
        const val KEY_LAST_SCORE = "last_score"
        const val KEY_LAST_GRADE = "last_grade"
        const val KEY_LAST_ISSUES = "last_issues"
        const val KEY_BIOMETRIC = "biometric_unlock"
        const val KEY_SMS_COMMANDS = "sms_commands"
        const val KEY_NOTIFICATION_GUARD = "notification_guard"
        const val KEY_SCHEDULED_SCANS = "scheduled_scans"
        const val KEY_FIREWALL = "firewall_enabled"
        const val KEY_FIREWALL_APPS = "firewall_apps"
        const val KEY_CALL_SHIELD = "call_shield"
        const val KEY_BLOCK_HIDDEN = "block_hidden"
        const val KEY_BLOCK_NON_CONTACTS = "block_non_contacts"
        const val KEY_CALL_BLACKLIST = "call_blacklist"
        const val KEY_BLOCKED_CALLS = "blocked_calls"
        const val KEY_CAPTURE_MIC = "capture_mic"
        const val KEY_PRIVATE_DNS = "private_dns_preset"
        const val KEY_SCAN_HISTORY = "scan_history"
        const val KEY_PIN_SALT = "pin_salt"
        const val KEY_PIN_HASH = "pin_hash"
        const val KEY_PIN_ITERATIONS = "pin_iterations"
    }
}

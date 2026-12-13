package com.taha.aegis.automation

import android.content.Context

class AutoTapStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("aegis_auto_tap", Context.MODE_PRIVATE)

    var running: Boolean
        get() = prefs.getBoolean(KEY_RUNNING, false)
        set(value) = prefs.edit().putBoolean(KEY_RUNNING, value).apply()

    var awaitingTap: Boolean
        get() = prefs.getBoolean(KEY_AWAITING_TAP, false)
        set(value) = prefs.edit().putBoolean(KEY_AWAITING_TAP, value).apply()

    /** Interval stored as half-second units: 1 = 0.5s, 2 = 1.0s, etc. */
    var intervalHalfSeconds: Int
        get() = prefs.getInt(KEY_INTERVAL_HALF_SECONDS, 4)
        set(value) = prefs.edit()
            .putInt(KEY_INTERVAL_HALF_SECONDS, value.coerceIn(1, 7200))
            .apply()

    var x: Int
        get() = prefs.getInt(KEY_X, 0)
        set(value) = prefs.edit().putInt(KEY_X, value.coerceAtLeast(0)).apply()

    var y: Int
        get() = prefs.getInt(KEY_Y, 0)
        set(value) = prefs.edit().putInt(KEY_Y, value.coerceAtLeast(0)).apply()

    var targetPackage: String
        get() = prefs.getString(KEY_PACKAGE, "") ?: ""
        set(value) = prefs.edit().putString(KEY_PACKAGE, value.trim()).apply()

    val configured: Boolean get() = x > 0 && y > 0 && targetPackage.isNotBlank()

    companion object {
        private const val KEY_RUNNING = "running"
        private const val KEY_AWAITING_TAP = "awaiting_tap"
        private const val KEY_INTERVAL_HALF_SECONDS = "interval_half_seconds"
        private const val KEY_X = "x"
        private const val KEY_Y = "y"
        private const val KEY_PACKAGE = "target_package"
    }
}

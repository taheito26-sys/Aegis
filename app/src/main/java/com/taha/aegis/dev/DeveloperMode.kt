package com.taha.aegis.dev

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import androidx.core.content.ContextCompat

/**
 * Controls Android's Developer options from inside Aegis.
 *
 * Every key below is a Settings.Global integer and can only be written with
 * WRITE_SECURE_SETTINGS, which is granted once over adb:
 *   adb shell pm grant com.taha.aegis android.permission.WRITE_SECURE_SETTINGS
 *
 * Keys used:
 *  - development_settings_enabled : master Developer options switch
 *  - adb_enabled                  : USB debugging
 *  - adb_wifi_enabled             : Wireless debugging (Android 11+)
 *  - stay_on_while_plugged_in     : 7 = keep awake on AC, USB and wireless chargers
 *  - verifier_verify_adb_installs : 1 = verify apps installed over ADB, 0 = skip
 */
object DeveloperMode {

    const val KEY_DEV = "development_settings_enabled"
    const val KEY_ADB = "adb_enabled"
    const val KEY_ADB_WIFI = "adb_wifi_enabled"
    const val KEY_STAY_AWAKE = "stay_on_while_plugged_in"
    const val KEY_VERIFY_ADB = "verifier_verify_adb_installs"

    /** Stay-awake bitmask for AC + USB + wireless charging. */
    private const val STAY_AWAKE_ALL = 7

    fun canWrite(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_SECURE_SETTINGS) ==
            PackageManager.PERMISSION_GRANTED

    fun isEnabled(context: Context): Boolean = readInt(context, KEY_DEV, 0) == 1

    fun isUsbDebugging(context: Context): Boolean = readInt(context, KEY_ADB, 0) == 1

    fun isWirelessDebugging(context: Context): Boolean =
        readInt(context, KEY_ADB_WIFI, 0) == 1

    fun isStayAwake(context: Context): Boolean = readInt(context, KEY_STAY_AWAKE, 0) != 0

    fun isVerifyAdbInstalls(context: Context): Boolean =
        readInt(context, KEY_VERIFY_ADB, 1) == 1

    fun readInt(context: Context, key: String, def: Int): Int = runCatching {
        Settings.Global.getInt(context.contentResolver, key, def)
    }.getOrDefault(def)

    fun setMaster(context: Context, on: Boolean): Boolean =
        writeInt(context, KEY_DEV, if (on) 1 else 0)

    fun setUsbDebugging(context: Context, on: Boolean): Boolean =
        writeInt(context, KEY_ADB, if (on) 1 else 0)

    fun setWirelessDebugging(context: Context, on: Boolean): Boolean =
        writeInt(context, KEY_ADB_WIFI, if (on) 1 else 0)

    fun setStayAwake(context: Context, on: Boolean): Boolean =
        writeInt(context, KEY_STAY_AWAKE, if (on) STAY_AWAKE_ALL else 0)

    fun setVerifyAdbInstalls(context: Context, on: Boolean): Boolean =
        writeInt(context, KEY_VERIFY_ADB, if (on) 1 else 0)

    /**
     * One-tap profile for app development: Developer options on, USB debugging
     * on, stay awake while charging, ADB install verification skipped.
     */
    fun setupForDevelopment(context: Context): Boolean {
        if (!canWrite(context)) return false
        var ok = setMaster(context, true)
        ok = setUsbDebugging(context, true) && ok
        ok = setStayAwake(context, true) && ok
        ok = setVerifyAdbInstalls(context, false) && ok
        return ok
    }

    private fun writeInt(context: Context, key: String, value: Int): Boolean {
        if (!canWrite(context)) return false
        return runCatching {
            Settings.Global.putInt(context.contentResolver, key, value)
        }.getOrDefault(false)
    }

    /** Opens the system Developer options screen for settings Aegis cannot write. */
    fun openDeveloperOptions(context: Context) {
        val candidates = listOf(
            Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS),
            Intent(Settings.ACTION_SETTINGS)
        )
        for (intent in candidates) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (runCatching { context.startActivity(intent) }.isSuccess) return
        }
    }
}

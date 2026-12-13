package com.taha.aegis.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import com.taha.aegis.admin.AdminManager
import com.taha.aegis.data.FixAction

fun Context.handleFix(action: FixAction) {
    if (action == FixAction.NONE) return
    val packageUri = Uri.parse("package:$packageName")
    val intent = when (action) {
        FixAction.SCREEN_LOCK, FixAction.SECURITY_SETTINGS ->
            Intent(Settings.ACTION_SECURITY_SETTINGS)
        FixAction.DEVELOPER_SETTINGS ->
            Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)
        FixAction.SYSTEM_UPDATE ->
            Intent("android.settings.SYSTEM_UPDATE_SETTINGS")
        FixAction.WIFI_SETTINGS ->
            Intent(Settings.ACTION_WIFI_SETTINGS)
        FixAction.ACCESSIBILITY_SETTINGS ->
            Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
        FixAction.DEVICE_ADMIN ->
            AdminManager.activationIntent(this)
        FixAction.USAGE_ACCESS ->
            Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)
        FixAction.OVERLAY ->
            Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, packageUri)
        FixAction.BATTERY_OPTIMIZATION ->
            Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, packageUri)
        FixAction.LOCATION_PERMISSION, FixAction.APP_SETTINGS ->
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, packageUri)
        FixAction.NONE -> null
    } ?: return

    val launch = if (this is android.app.Activity) {
        intent
    } else {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    try {
        startActivity(launch)
    } catch (_: Exception) {
        runCatching {
            startActivity(
                Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }
}

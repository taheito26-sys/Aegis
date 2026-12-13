package com.taha.aegis.applock

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Settings
import com.taha.aegis.data.Permissions
import com.taha.aegis.data.Prefs
import com.taha.aegis.net.FirewallVpnService

class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val prefs = Prefs(context)
        if (prefs.firewallEnabled && prefs.firewallBlockedApps.isNotEmpty()) {
            runCatching { FirewallVpnService.start(context) }
        }
        if (prefs.appLockEnabled && prefs.hasPin &&
            Permissions.hasUsageAccess(context) && Settings.canDrawOverlays(context)
        ) {
            runCatching { AppLockService.start(context) }
        }
    }
}

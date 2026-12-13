package com.taha.aegis.automation

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log

/**
 * Restarts the keep-online schedule after a reboot or an app update, provided
 * the user had it switched on. The schedule is reset so nothing launches
 * during the boot rush.
 */
class AutomationBootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED && action != Intent.ACTION_MY_PACKAGE_REPLACED) {
            return
        }
        val store = AutomationStore(context)
        if (!store.running) return
        if (store.load().none { it.enabled }) return
        store.resetSchedule()
        runCatching { KeepOnlineService.start(context) }
            .onFailure { Log.w("AegisKeepOnline", "boot restart failed", it) }
    }
}

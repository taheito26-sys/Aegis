package com.taha.aegis

import android.app.Application
import com.taha.aegis.applock.AppLockService
import com.taha.aegis.data.Notifications
import com.taha.aegis.data.Prefs
import com.taha.aegis.work.ScanScheduler

class AegisApp : Application() {

    override fun onCreate() {
        super.onCreate()
        instance = this
        AppLockService.ensureChannel(this)
        Notifications.ensureChannels(this)
        val prefs = Prefs(this)
        if (prefs.scheduledScans) {
            runCatching { ScanScheduler.schedule(this) }
        }
        // Restart the watcher after an update or force-stop, when the user has
        // already enabled app lock; otherwise protection silently lapses.
        if (prefs.appLockEnabled && prefs.hasPin) {
            runCatching { AppLockService.start(this) }
        }
    }

    companion object {
        lateinit var instance: AegisApp
            private set
    }
}

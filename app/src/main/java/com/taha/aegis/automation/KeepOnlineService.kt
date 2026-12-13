package com.taha.aegis.automation

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.IBinder
import android.os.PowerManager
import android.util.Log
import androidx.core.app.NotificationCompat
import com.taha.aegis.MainActivity
import com.taha.aegis.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Re-opens the scheduled apps every N minutes so apps that treat "recently
 * opened" as online (Binance P2P, marketplace chats) keep showing the user as
 * active.
 *
 * Reliability notes:
 *  - It is a specialUse foreground service, so it survives being backgrounded.
 *  - It holds a partial wake lock so the one-second tick still runs while the
 *    screen is off; without it, Doze would stall the timer.
 *  - Launching another app from the background needs the "display over other
 *    apps" permission (Android 10+ background activity start rules). The UI
 *    checks this before the schedule can be switched on.
 */
class KeepOnlineService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private lateinit var store: AutomationStore
    private var wakeLock: PowerManager.WakeLock? = null
    private var apps: List<ScheduledApp> = emptyList()
    private var lastRevision = -1
    private var lastNotificationText = ""

    override fun onCreate() {
        super.onCreate()
        store = AutomationStore(this)
        ensureChannel()
        runCatching {
            startForeground(NOTIFICATION_ID, buildNotification())
        }.onFailure {
            Log.w(TAG, "startForeground refused", it)
            stopSelf()
            return
        }
        val power = getSystemService(PowerManager::class.java)
        wakeLock = power.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Aegis:KeepOnline").apply {
            setReferenceCounted(false)
            acquire()
        }
        scope.launch { loop() }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            store.running = false
            stopSelf()
            return START_NOT_STICKY
        }
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        wakeLock?.let { if (it.isHeld) it.release() }
        scope.cancel()
        super.onDestroy()
    }

    private suspend fun loop() {
        while (currentCoroutineContext().isActive) {
            try {
                if (store.revision != lastRevision) {
                    lastRevision = store.revision
                    apps = store.load()
                }
                if (!store.running) {
                    stopSelf()
                    return
                }
                val now = System.currentTimeMillis()
                var changed = false
                for (app in apps) {
                    if (!app.enabled) continue
                    when {
                        app.nextAtEpoch <= 0L -> {
                            // First run after start: one interval away.
                            apps = apps.map {
                                if (it.packageName == app.packageName) {
                                    it.copy(nextAtEpoch = now + it.intervalMinutes * AutomationStore.MINUTE_MS)
                                } else it
                            }
                            changed = true
                        }
                        now >= app.nextAtEpoch -> {
                            val launched = launch(app.packageName)
                            apps = apps.map {
                                if (it.packageName == app.packageName) {
                                    it.copy(
                                        lastOpenedAt = now,
                                        lastResult = if (launched) "ok" else "missing",
                                        nextAtEpoch = now + it.intervalMinutes * AutomationStore.MINUTE_MS
                                    )
                                } else it
                            }
                            changed = true
                            Log.d(TAG, "opened ${app.packageName} ok=$launched")
                        }
                    }
                }
                if (changed) store.save(apps)
                updateNotification()
            } catch (t: Throwable) {
                Log.w(TAG, "scheduler tick failed", t)
            }
            delay(1_000)
        }
    }

    private fun launch(packageName: String): Boolean {
        if (store.wakeScreen) wakeScreenBriefly()
        val keyguard = getSystemService(android.app.KeyguardManager::class.java)
        if (store.unlockScreen && keyguard?.isKeyguardLocked == true) {
            // The helper wakes the screen, dismisses a swipe-only keyguard, or
            // shows the lock screen for a secure one, then opens the app.
            val helper = Intent(this, UnlockHelperActivity::class.java)
                .putExtra(UnlockHelperActivity.EXTRA_PACKAGE, packageName)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            return runCatching {
                startActivity(helper)
                true
            }.getOrDefault(false)
        }
        val intent = packageManager.getLaunchIntentForPackage(packageName) ?: return false
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        return runCatching {
            startActivity(intent)
            true
        }.getOrDefault(false)
    }

    @Suppress("DEPRECATION")
    private fun wakeScreenBriefly() {
        runCatching {
            val power = getSystemService(PowerManager::class.java)
            val screenLock = power.newWakeLock(
                PowerManager.FULL_WAKE_LOCK or
                    PowerManager.ACQUIRE_CAUSES_WAKEUP or
                    PowerManager.ON_AFTER_RELEASE,
                "Aegis:KeepOnline:Screen"
            )
            screenLock.acquire(10_000L)
        }
    }

    private fun updateNotification() {
        val enabled = apps.filter { it.enabled }
        if (enabled.isEmpty()) return
        val soonest = enabled.minOf { it.nextAtEpoch }
        val text = if (enabled.size == 1) {
            val app = enabled.first()
            "${app.label} · every ${formatInterval(app.intervalMinutes)} · ${formatCountdown(soonest)}"
        } else {
            "${enabled.size} apps · next ${formatCountdown(soonest)}"
        }
        if (text == lastNotificationText) return
        lastNotificationText = text
        runCatching {
            getSystemService(NotificationManager::class.java)
                .notify(NOTIFICATION_ID, buildNotification(text))
        }
    }

    private fun buildNotification(text: String? = null): Notification {
        val open = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stop = PendingIntent.getService(
            this,
            1,
            Intent(this, KeepOnlineService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val body = text ?: "Waiting for the first open…"
        return NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_aegis)
            .setContentTitle("Keep online")
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(open)
            .addAction(0, "Stop", stop)
            .build()
    }

    private fun ensureChannel() {
        val manager = getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL) == null) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL, "Keep online", NotificationManager.IMPORTANCE_LOW)
                    .apply { description = "Timer that re-opens chosen apps so they stay active." }
            )
        }
    }

    companion object {
        private const val TAG = "AegisKeepOnline"
        private const val CHANNEL = "aegis_keep_online"
        private const val NOTIFICATION_ID = 4102
        const val ACTION_STOP = "com.taha.aegis.automation.STOP"

        fun start(context: Context) {
            val intent = Intent(context, KeepOnlineService::class.java)
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, KeepOnlineService::class.java))
        }
    }
}

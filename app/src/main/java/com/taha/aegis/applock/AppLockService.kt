package com.taha.aegis.applock

import android.app.KeyguardManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.provider.Settings
import android.util.Log
import androidx.core.app.NotificationCompat
import com.taha.aegis.MainActivity
import com.taha.aegis.R
import com.taha.aegis.data.Prefs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Watches the foreground app via UsageStats and raises the lock screen when a
 * protected app is opened. Requires usage-access and overlay permission; both
 * are checked before the service is allowed to start.
 */
class AppLockService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private lateinit var prefs: Prefs
    private var lastLockedPackage: String? = null
    private var lastLockAt = 0L
    private var lastDiagnosticLog = 0L

    override fun onCreate() {
        super.onCreate()
        prefs = Prefs(this)
        ensureChannel(this)
        runCatching {
            startForeground(NOTIFICATION_ID, buildNotification())
        }.onFailure {
            stopSelf()
            return
        }
        scope.launch { monitor() }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private suspend fun monitor() {
        val usageStats = getSystemService(UsageStatsManager::class.java)
        val power = getSystemService(PowerManager::class.java)
        val keyguard = getSystemService(KeyguardManager::class.java)

        while (currentCoroutineContext().isActive) {
            try {
                if (!prefs.appLockEnabled || !prefs.hasPin) {
                    delay(1_500)
                    continue
                }
                if (!power.isInteractive) {
                    justUnlocked = null
                    delay(800)
                    continue
                }
                if (keyguard?.isKeyguardLocked == true) {
                    delay(800)
                    continue
                }

                val now = System.currentTimeMillis()
                val events = usageStats.queryEvents(now - 2_500, now)
                val event = UsageEvents.Event()
                var foreground: String? = null
                while (events.hasNextEvent()) {
                    events.getNextEvent(event)
                    @Suppress("DEPRECATION")
                    val resumed = event.eventType == UsageEvents.Event.ACTIVITY_RESUMED ||
                        (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q &&
                            event.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND)
                    if (resumed) foreground = event.packageName
                }

                if (now - lastDiagnosticLog > 5_000) {
                    lastDiagnosticLog = now
                    Log.d(
                        TAG,
                        "watcher alive enabled=${prefs.appLockEnabled} pin=${prefs.hasPin} " +
                            "locked=${prefs.lockedApps.size} foreground=$foreground " +
                            "interactive=${power.isInteractive} keyguard=${keyguard?.isKeyguardLocked}"
                    )
                }

                if (foreground == null || foreground == packageName) {
                    delay(600)
                    continue
                }

                if (justUnlocked != null && justUnlocked != foreground) {
                    justUnlocked = null
                }

                val locked = prefs.lockedApps.contains(foreground)
                if (locked) Log.d(TAG, "locked foreground detected: $foreground")
                if (locked && justUnlocked != foreground &&
                    (foreground != lastLockedPackage || now - lastLockAt > 2_000)
                ) {
                    if (Settings.canDrawOverlays(this)) {
                        Log.d(TAG, "raising lock screen for $foreground")
                        lastLockedPackage = foreground
                        lastLockAt = now
                        val intent = Intent(this, LockActivity::class.java)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                            .putExtra(LockActivity.EXTRA_PACKAGE, foreground)
                        try {
                            startActivity(intent)
                        } catch (error: Exception) {
                            Log.w(TAG, "lock screen launch failed", error)
                        }
                    } else {
                        Log.w(TAG, "overlay permission missing, cannot lock $foreground")
                    }
                }
            } catch (error: Exception) {
                Log.w(TAG, "watcher iteration failed", error)
                // A transient UsageStats failure should never kill the watcher.
            }
            delay(500)
        }
    }

    private fun buildNotification(): Notification {
        val contentIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(getString(R.string.lock_service_notification))
            .setContentText("Tap to review your locked apps")
            .setContentIntent(contentIntent)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .build()
    }

    companion object {
        private const val TAG = "AegisLock"
        const val CHANNEL_ID = "app_lock"
        const val NOTIFICATION_ID = 42
        const val ACTION_STOP = "com.taha.aegis.applock.STOP"

        @Volatile
        private var justUnlocked: String? = null

        fun ensureChannel(context: Context) {
            val manager = context.getSystemService(NotificationManager::class.java)
            if (manager.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "App lock",
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = "Keeps the app-lock watcher running."
                    setShowBadge(false)
                }
                manager.createNotificationChannel(channel)
            }
        }

        fun start(context: Context) {
            val intent = Intent(context, AppLockService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, AppLockService::class.java))
        }

        fun markUnlocked(packageName: String) {
            justUnlocked = packageName
        }
    }
}

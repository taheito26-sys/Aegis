package com.taha.aegis.automation

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

/**
 * One app on the keep-online schedule. [nextAtEpoch] is written by the service
 * (and by the UI when the interval changes) so the countdown survives restarts.
 */
data class ScheduledApp(
    val packageName: String,
    val label: String,
    val intervalMinutes: Int,
    val enabled: Boolean = true,
    val lastOpenedAt: Long = 0L,
    val lastResult: String = "",
    val nextAtEpoch: Long = 0L
)

/** A consistent view of the automation config for the UI and the service. */
data class AutomationSnapshot(
    val running: Boolean,
    val wakeScreen: Boolean,
    val unlockScreen: Boolean,
    val apps: List<ScheduledApp>
)

class AutomationStore(context: Context) {

    private val sp = context.applicationContext
        .getSharedPreferences("aegis_automation", Context.MODE_PRIVATE)

    var running: Boolean
        get() = sp.getBoolean(KEY_RUNNING, false)
        set(value) {
            sp.edit().putBoolean(KEY_RUNNING, value).apply()
            bump()
        }

    var wakeScreen: Boolean
        get() = sp.getBoolean(KEY_WAKE_SCREEN, true)
        set(value) {
            sp.edit().putBoolean(KEY_WAKE_SCREEN, value).apply()
            bump()
        }

    var unlockScreen: Boolean
        get() = sp.getBoolean(KEY_UNLOCK_SCREEN, false)
        set(value) {
            sp.edit().putBoolean(KEY_UNLOCK_SCREEN, value).apply()
            bump()
        }

    /** Incremented on every write so the service notices config changes. */
    val revision: Int get() = sp.getInt(KEY_REVISION, 0)

    private fun bump() = sp.edit().putInt(KEY_REVISION, revision + 1).apply()

    fun snapshot(): AutomationSnapshot = AutomationSnapshot(running, wakeScreen, unlockScreen, load())

    fun load(): List<ScheduledApp> {
        val raw = sp.getString(KEY_APPS, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            (0 until array.length()).mapNotNull { index ->
                val obj = array.optJSONObject(index) ?: return@mapNotNull null
                ScheduledApp(
                    packageName = obj.optString("package"),
                    label = obj.optString("label"),
                    intervalMinutes = obj.optInt("interval", DEFAULT_INTERVAL_MINUTES),
                    enabled = obj.optBoolean("enabled", true),
                    lastOpenedAt = obj.optLong("lastOpened", 0L),
                    lastResult = obj.optString("lastResult", ""),
                    nextAtEpoch = obj.optLong("nextAt", 0L)
                )
            }.filter { it.packageName.isNotBlank() }
        }.getOrDefault(emptyList())
    }

    fun save(apps: List<ScheduledApp>) {
        val array = JSONArray()
        apps.forEach { app ->
            array.put(
                JSONObject()
                    .put("package", app.packageName)
                    .put("label", app.label)
                    .put("interval", app.intervalMinutes)
                    .put("enabled", app.enabled)
                    .put("lastOpened", app.lastOpenedAt)
                    .put("lastResult", app.lastResult)
                    .put("nextAt", app.nextAtEpoch)
            )
        }
        sp.edit().putString(KEY_APPS, array.toString()).apply()
        bump()
    }

    fun add(packageName: String, label: String, intervalMinutes: Int = DEFAULT_INTERVAL_MINUTES) {
        val apps = load()
        if (apps.any { it.packageName == packageName }) return
        save(apps + ScheduledApp(packageName, label, intervalMinutes))
    }

    fun remove(packageName: String) {
        save(load().filterNot { it.packageName == packageName })
    }

    fun setInterval(packageName: String, minutes: Int) {
        val now = System.currentTimeMillis()
        save(
            load().map {
                if (it.packageName == packageName) {
                    it.copy(
                        intervalMinutes = minutes,
                        // Re-anchor so the next open is one full interval away.
                        nextAtEpoch = now + minutes * MINUTE_MS
                    )
                } else {
                    it
                }
            }
        )
    }

    fun setEnabled(packageName: String, enabled: Boolean) {
        val now = System.currentTimeMillis()
        save(
            load().map {
                if (it.packageName == packageName) {
                    it.copy(
                        enabled = enabled,
                        nextAtEpoch = if (enabled) now + it.intervalMinutes * MINUTE_MS else 0L
                    )
                } else {
                    it
                }
            }
        )
    }

    /** Marks a manual "Open now" so the card shows it; the schedule is untouched. */
    fun noteManualOpen(packageName: String) {
        val now = System.currentTimeMillis()
        save(
            load().map {
                if (it.packageName == packageName) {
                    it.copy(lastOpenedAt = now, lastResult = "manual")
                } else {
                    it
                }
            }
        )
    }

    /** After a reboot the first run should be one interval away, not instantly. */
    fun resetSchedule() {
        save(load().map { it.copy(nextAtEpoch = 0L) })
    }

    companion object {
        const val DEFAULT_INTERVAL_MINUTES = 10
        const val MINUTE_MS = 60_000L
        val PRESETS = listOf(5, 10, 15, 30, 60, 180, 360, 1440)
        private const val KEY_RUNNING = "running"
        private const val KEY_WAKE_SCREEN = "wake_screen"
        private const val KEY_UNLOCK_SCREEN = "unlock_screen"
        private const val KEY_APPS = "apps"
        private const val KEY_REVISION = "revision"
    }
}

/** "5 min", "1 h", "24 h". */
fun formatInterval(minutes: Int): String = when {
    minutes < 60 -> "$minutes min"
    minutes % 60 == 0 -> "${minutes / 60} h"
    else -> {
        val hours = minutes / 60
        val rest = minutes % 60
        "$hours h $rest min"
    }
}

/** "in 4 min", "in 1 h 12 min", "due now". */
fun formatCountdown(nextAtEpoch: Long, now: Long = System.currentTimeMillis()): String {
    if (nextAtEpoch <= 0L) return "not scheduled"
    val delta = nextAtEpoch - now
    if (delta <= 0L) return "due now"
    val totalSeconds = (delta + 999) / 1000
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return when {
        minutes < 1L -> "in ${seconds}s"
        minutes < 60L -> "in $minutes min"
        else -> {
            val hours = minutes / 60
            val rest = minutes % 60
            if (rest == 0L) "in $hours h" else "in $hours h $rest min"
        }
    }
}

fun formatClockTime(epochMs: Long): String {
    if (epochMs <= 0L) return "never"
    return java.text.SimpleDateFormat("HH:mm", Locale.getDefault()).format(java.util.Date(epochMs))
}

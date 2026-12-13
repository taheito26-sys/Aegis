package com.taha.aegis.data

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Environment
import android.os.Process
import android.os.StatFs
import android.os.storage.StorageManager
import android.app.usage.StorageStatsManager
import androidx.core.content.ContextCompat
import java.io.File

class StorageProvider(private val context: Context) {

    fun snapshot(): StorageInfo {
        val stat = StatFs(Environment.getDataDirectory().path)
        val total = stat.blockCountLong * stat.blockSizeLong
        val free = stat.availableBlocksLong * stat.blockSizeLong

        var appBytes = 0L
        var cacheBytes = cacheSize(context.cacheDir)
        runCatching {
            val statsManager = context.getSystemService(StorageStatsManager::class.java)
            val stats = statsManager.queryStatsForPackage(
                StorageManager.UUID_DEFAULT,
                context.packageName,
                Process.myUserHandle()
            )
            appBytes = stats.appBytes + stats.dataBytes
            cacheBytes = stats.cacheBytes
        }

        val external = context.getExternalFilesDir(null)
        val externalMounted = external != null && Environment.getExternalStorageState(external) == Environment.MEDIA_MOUNTED
        var externalTotal = 0L
        var externalFree = 0L
        if (externalMounted) {
            runCatching {
                val extStat = StatFs(external!!.path)
                externalTotal = extStat.blockCountLong * extStat.blockSizeLong
                externalFree = extStat.availableBlocksLong * extStat.blockSizeLong
            }
        }

        return StorageInfo(
            totalBytes = total,
            freeBytes = free,
            appBytes = appBytes,
            cacheBytes = cacheBytes,
            externalMounted = externalMounted,
            externalTotalBytes = externalTotal,
            externalFreeBytes = externalFree
        )
    }

    private fun cacheSize(dir: File?): Long {
        if (dir == null || !dir.exists()) return 0L
        return dir.walkTopDown()
            .filter { it.isFile }
            .sumOf { it.length() }
    }
}

class BatteryProvider(private val context: Context) {

    @Suppress("UnspecifiedRegisterReceiverFlag")
    fun snapshot(): BatteryInfo {
        val batteryManager = context.getSystemService(BatteryManager::class.java)
        val powerManager = context.getSystemService(android.os.PowerManager::class.java)
        val intent: Intent? = ContextCompat.registerReceiver(
            context,
            null,
            IntentFilter(Intent.ACTION_BATTERY_CHANGED),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )

        val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, 0) ?: 0
        val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val percent = if (scale > 0) level * 100 / scale else 0
        val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, BatteryManager.BATTERY_STATUS_UNKNOWN)
            ?: BatteryManager.BATTERY_STATUS_UNKNOWN
        val plugged = intent?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL ||
            plugged != 0

        val health = when (intent?.getIntExtra(BatteryManager.EXTRA_HEALTH, BatteryManager.BATTERY_HEALTH_UNKNOWN)) {
            BatteryManager.BATTERY_HEALTH_GOOD -> "Good"
            BatteryManager.BATTERY_HEALTH_OVERHEAT -> "Overheating"
            BatteryManager.BATTERY_HEALTH_DEAD -> "Replace battery"
            BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> "Over voltage"
            BatteryManager.BATTERY_HEALTH_COLD -> "Too cold"
            BatteryManager.BATTERY_HEALTH_UNSPECIFIED_FAILURE -> "Unspecified failure"
            else -> "Unknown"
        }

        val temperature = (intent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0) / 10f
        val technology = intent?.getStringExtra(BatteryManager.EXTRA_TECHNOLOGY) ?: "Unknown"

        return BatteryInfo(
            levelPercent = percent,
            charging = charging,
            plugged = plugged != 0,
            health = health,
            temperatureC = temperature,
            technology = technology,
            powerSave = powerManager.isPowerSaveMode,
            ignoringOptimizations = powerManager.isIgnoringBatteryOptimizations(context.packageName)
        )
    }
}

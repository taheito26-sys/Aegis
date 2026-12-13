package com.taha.aegis.data

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.taha.aegis.MainActivity
import com.taha.aegis.R

object Notifications {

    const val CHANNEL_ALERTS = "aegis_alerts"
    const val CHANNEL_GUARD = "aegis_guard"

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_ALERTS) == null) {
            manager.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ALERTS,
                    "Scan results",
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply { description = "Daily security scan summaries and score changes." }
            )
        }
        if (manager.getNotificationChannel(CHANNEL_GUARD) == null) {
            manager.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_GUARD,
                    "Link warnings",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply { description = "Warnings about suspicious links found in notifications." }
            )
        }
    }

    fun post(
        context: Context,
        channel: String,
        id: Int,
        title: String,
        text: String,
        bigText: String = text
    ) {
        ensureChannels(context)
        val intent = Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val pending = PendingIntent.getActivity(
            context,
            id,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_stat_aegis)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(bigText))
            .setContentIntent(pending)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()
        runCatching {
            NotificationManagerCompat.from(context).notify(id, notification)
        }
    }
}

package com.taha.aegis.util

import android.content.Context
import android.content.Intent
import android.provider.Settings

/**
 * Opens a settings screen, falling back to the main settings page when an OEM
 * has removed the specific activity.
 *
 * Samsung's device-admin screen refuses intents launched as a new task, so the
 * flag is only applied when the call comes from a non-activity context.
 */
fun Context.startActivitySafely(intent: Intent) {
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

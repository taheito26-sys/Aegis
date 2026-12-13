package com.taha.aegis.guard

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.taha.aegis.data.Notifications
import com.taha.aegis.data.Prefs

/**
 * Watches notifications for links and raises a local warning when the URL matches
 * phishing heuristics. Nothing is uploaded; the service only reads the text that
 * Android already shows on the lock screen and in the shade.
 */
class NotificationGuardService : NotificationListenerService() {

    private val recent = mutableMapOf<String, Long>()

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (sbn.packageName == packageName) return
        val prefs = Prefs(this)
        if (!prefs.notificationGuard) return

        val extras = sbn.notification.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val text = buildString {
            append(extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty())
            append(' ')
            append(extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString().orEmpty())
        }
        if (text.isBlank()) return

        val verdicts = LinkGuard.findLinks("$title $text")
            .map(LinkGuard::check)
            .filter { it.suspicious }
        if (verdicts.isEmpty()) return

        val now = System.currentTimeMillis()
        recent.entries.removeAll { now - it.value > DEDUPE_MS }
        val key = verdicts.joinToString("|") { it.url }
        if (recent.containsKey(key)) return
        recent[key] = now

        val appLabel = runCatching {
            val pm = packageManager
            pm.getApplicationLabel(pm.getApplicationInfo(sbn.packageName, 0)).toString()
        }.getOrDefault(sbn.packageName)

        val top = verdicts.first()
        Notifications.post(
            context = this,
            channel = Notifications.CHANNEL_GUARD,
            id = key.hashCode(),
            title = "Suspicious link in $appLabel",
            text = top.reasons.joinToString(" · "),
            bigText = buildString {
                appendLine(top.reasons.joinToString(" · "))
                appendLine()
                appendLine(top.url)
                if (verdicts.size > 1) appendLine("${verdicts.size - 1} more link(s) looked risky.")
                append("This is a local heuristic, not a verdict. Do not enter passwords.")
            }
        )
    }

    private companion object {
        const val DEDUPE_MS = 10 * 60 * 1000L
    }
}

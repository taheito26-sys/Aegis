package com.taha.aegis.remote

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.Handler
import android.os.Looper
import android.provider.Telephony
import android.telephony.SmsManager
import androidx.core.content.ContextCompat
import com.taha.aegis.admin.AdminManager
import com.taha.aegis.data.PinManager
import com.taha.aegis.data.Prefs
import com.taha.aegis.util.toReportDate

/**
 * Remote control over SMS. Every command must carry the app-lock PIN, which is
 * verified against the PBKDF2 hash. Replies go only to the sender's number.
 */
class SmsCommandReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return
        val prefs = Prefs(context)
        if (!prefs.smsCommandsEnabled || !prefs.hasPin) return

        val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent) ?: return
        if (messages.isEmpty()) return
        val body = messages.joinToString("") { it.displayMessageBody.orEmpty() }
        val command = SmsCommandParser.parse(body) ?: return
        val pinManager = PinManager(context)
        if (!pinManager.verifyPin(command.pin)) {
            reply(context, messages.first().originatingAddress, "Aegis: wrong PIN. Command ignored.")
            return
        }
        val sender = messages.first().originatingAddress ?: return

        when (command.action) {
            SmsCommand.Action.LOCK -> {
                val locked = AdminManager.lockNow(context)
                reply(
                    context,
                    sender,
                    if (locked) "Aegis: device locked." else "Aegis: device admin is not active, cannot lock."
                )
            }
            SmsCommand.Action.RING -> {
                ring(context)
                reply(context, sender, "Aegis: ringing for 60 seconds.")
            }
            SmsCommand.Action.LOCATE -> locate(context, sender)
            SmsCommand.Action.STATUS -> {
                val score = prefs.lastScore
                val grade = prefs.lastGrade
                val issues = prefs.lastIssues
                val whenText = prefs.lastScanAt.toReportDate()
                reply(
                    context,
                    sender,
                    "Aegis status: $score/100 (grade $grade), $issues issue(s). Last scan $whenText."
                )
            }
        }
    }

    private fun locate(context: Context, sender: String) {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION)
            != PackageManager.PERMISSION_GRANTED
        ) {
            reply(context, sender, "Aegis: location permission is not granted.")
            return
        }
        val manager = context.getSystemService(LocationManager::class.java)
        val provider = when {
            manager.isProviderEnabled(LocationManager.GPS_PROVIDER) -> LocationManager.GPS_PROVIDER
            manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER) -> LocationManager.NETWORK_PROVIDER
            else -> null
        }
        if (provider == null) {
            reply(context, sender, "Aegis: location services are off.")
            return
        }

        val pending = goAsync()
        val handler = Handler(Looper.getMainLooper())
        var finished = false
        val listener = object : LocationListener {
            override fun onLocationChanged(location: Location) {
                if (finished) return
                finished = true
                manager.removeUpdates(this)
                reply(context, sender, formatLocation(location))
                pending.finish()
            }

            @Deprecated("Required by the platform before API 30")
            override fun onStatusChanged(provider: String?, status: Int, extras: android.os.Bundle?) = Unit
            override fun onProviderEnabled(provider: String) = Unit
            override fun onProviderDisabled(provider: String) = Unit
        }

        runCatching {
            val last = manager.getLastKnownLocation(provider)
            if (last != null && System.currentTimeMillis() - last.time < 5 * 60_000) {
                finished = true
                reply(context, sender, formatLocation(last))
                pending.finish()
                return
            }
            manager.requestLocationUpdates(provider, 0L, 0f, listener, Looper.getMainLooper())
        }.onFailure {
            if (!finished) {
                finished = true
                reply(context, sender, "Aegis: could not read location.")
                pending.finish()
            }
            return
        }

        handler.postDelayed({
            if (!finished) {
                finished = true
                runCatching { manager.removeUpdates(listener) }
                val last = runCatching { manager.getLastKnownLocation(provider) }.getOrNull()
                reply(
                    context,
                    sender,
                    last?.let(::formatLocation) ?: "Aegis: no location fix yet. Try again in a minute."
                )
                pending.finish()
            }
        }, 8_000)
    }

    private fun formatLocation(location: Location): String {
        val age = (System.currentTimeMillis() - location.time) / 60_000
        return "Aegis location: https://maps.google.com/?q=${location.latitude},${location.longitude}" +
            " (±${location.accuracy.toInt()} m, ${age} min old)"
    }

    private fun ring(context: Context) {
        stopRinging()
        val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
        val player = runCatching { MediaPlayer().apply { setDataSource(context, uri) } }.getOrNull()
            ?: return
        val audio = context.getSystemService(AudioManager::class.java)
        runCatching {
            player.isLooping = true
            player.setAudioAttributes(
                android.media.AudioAttributes.Builder()
                    .setUsage(android.media.AudioAttributes.USAGE_ALARM)
                    .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            audio.setStreamVolume(
                AudioManager.STREAM_ALARM,
                audio.getStreamMaxVolume(AudioManager.STREAM_ALARM),
                0
            )
            player.prepare()
            player.start()
        }.onFailure {
            player.release()
            return
        }
        activePlayer = player
        Handler(Looper.getMainLooper()).postDelayed({ stopRinging() }, 60_000)
    }

    private fun stopRinging() {
        activePlayer?.let { player ->
            runCatching { player.stop() }
            runCatching { player.release() }
        }
        activePlayer = null
    }

    private fun reply(context: Context, address: String?, text: String) {
        if (address.isNullOrBlank()) return
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.SEND_SMS)
            != PackageManager.PERMISSION_GRANTED
        ) return
        runCatching {
            @Suppress("DEPRECATION")
            SmsManager.getDefault().sendTextMessage(address, null, text, null, null)
        }
    }

    private companion object {
        var activePlayer: MediaPlayer? = null
    }
}

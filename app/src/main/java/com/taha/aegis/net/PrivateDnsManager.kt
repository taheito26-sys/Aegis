package com.taha.aegis.net

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.Settings
import androidx.core.content.ContextCompat

/**
 * Reads and writes Android's system Private DNS (DNS-over-TLS) setting.
 * Writing requires WRITE_SECURE_SETTINGS, which is only grantable over adb:
 *   adb shell pm grant com.taha.aegis android.permission.WRITE_SECURE_SETTINGS
 */
object PrivateDnsManager {

    const val MODE_OFF = "off"
    const val MODE_AUTO = "opportunistic"
    const val MODE_HOST = "hostname"

    data class DnsState(val mode: String, val host: String) {
        val label: String
            get() = when {
                mode == MODE_HOST && host.isNotBlank() -> host
                mode == MODE_HOST -> "Private DNS"
                mode == MODE_AUTO -> "Automatic"
                else -> "Off"
            }

        val secure: Boolean get() = mode == MODE_HOST || mode == MODE_AUTO
    }

    data class Preset(
        val id: String,
        val label: String,
        val mode: String,
        val host: String,
        val detail: String
    )

    val presets = listOf(
        Preset("off", "Off", MODE_OFF, "", "Use whatever DNS the network hands out."),
        Preset("auto", "Automatic", MODE_AUTO, "", "Encrypted DNS when the network supports it."),
        Preset(
            "adguard", "AdGuard DNS", MODE_HOST, "dns.adguard-dns.com",
            "Encrypted DNS plus ad and tracker blocking."
        ),
        Preset(
            "cloudflare", "Cloudflare", MODE_HOST, "one.one.one.one",
            "Fast encrypted DNS from Cloudflare."
        ),
        Preset(
            "quad9", "Quad9", MODE_HOST, "dns.quad9.net",
            "Encrypted DNS with malware blocking."
        )
    )

    fun read(context: Context): DnsState {
        val resolver = context.contentResolver
        val mode = runCatching {
            Settings.Global.getString(resolver, "private_dns_mode")
        }.getOrNull().orEmpty().ifBlank { MODE_OFF }
        val host = runCatching {
            Settings.Global.getString(resolver, "private_dns_specifier")
        }.getOrNull().orEmpty()
        return DnsState(mode, host)
    }

    fun canWrite(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_SECURE_SETTINGS) ==
            PackageManager.PERMISSION_GRANTED

    fun apply(context: Context, preset: Preset): Boolean {
        if (!canWrite(context)) return false
        return runCatching {
            Settings.Global.putString(context.contentResolver, "private_dns_mode", preset.mode)
            Settings.Global.putString(
                context.contentResolver,
                "private_dns_specifier",
                if (preset.mode == MODE_HOST) preset.host else ""
            )
        }.isSuccess
    }

    fun currentPresetId(context: Context): String? {
        val state = read(context)
        return presets.firstOrNull {
            it.mode == state.mode && (it.mode != MODE_HOST || it.host.equals(state.host, true))
        }?.id
    }
}

package com.taha.aegis.net

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.provider.Settings
import android.net.VpnService

data class VpnSnapshot(
    val active: Boolean = false,
    val vpnApps: List<String> = emptyList(),
    val alwaysOnPackage: String? = null
)

object VpnStatus {

    fun read(context: Context): VpnSnapshot {
        val connectivity = context.getSystemService(ConnectivityManager::class.java)
        val active = runCatching {
            connectivity?.getNetworkCapabilities(connectivity.activeNetwork)
                ?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true
        }.getOrDefault(false)

        val apps = runCatching {
            context.packageManager
                .queryIntentServices(
                    Intent(VpnService.SERVICE_INTERFACE),
                    PackageManager.MATCH_ALL
                )
                .mapNotNull { it.serviceInfo?.packageName }
                .distinct()
        }.getOrDefault(emptyList())

        val alwaysOn = runCatching {
            Settings.Secure.getString(context.contentResolver, "always_on_vpn_app")
        }.getOrNull().orEmpty().ifBlank { null }

        return VpnSnapshot(active = active, vpnApps = apps, alwaysOnPackage = alwaysOn)
    }
}

package com.taha.aegis.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiInfo
import android.net.wifi.WifiManager
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.Inet4Address
import java.net.URL

class NetworkInfoProvider(private val context: Context) {

    fun snapshot(): NetworkStatus {
        val cm = context.getSystemService(ConnectivityManager::class.java)
        val active = cm.activeNetwork ?: return NetworkStatus()
        val capabilities = cm.getNetworkCapabilities(active) ?: return NetworkStatus()
        val linkProperties = cm.getLinkProperties(active)

        val vpn = capabilities.hasTransport(NetworkCapabilities.TRANSPORT_VPN)
        val transport = when {
            vpn -> Transport.VPN
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> Transport.WIFI
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> Transport.CELLULAR
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> Transport.ETHERNET
            else -> Transport.OTHER
        }

        var ssid: String? = null
        var security: String? = null
        var signalLevel: Int? = null
        var linkSpeed: Int? = null

        if (transport == Transport.WIFI) {
            runCatching {
                val wifiManager = context.applicationContext.getSystemService(WifiManager::class.java)
                val info: WifiInfo = wifiManager.connectionInfo
                ssid = info.ssid
                    ?.trim('"')
                    ?.takeIf { it.isNotBlank() && it != "<unknown ssid>" }
                signalLevel = WifiManager.calculateSignalLevel(info.rssi, 5)
                linkSpeed = info.linkSpeed
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    security = when (info.currentSecurityType) {
                        WifiInfo.SECURITY_TYPE_OPEN -> "Open"
                        WifiInfo.SECURITY_TYPE_WEP -> "WEP"
                        WifiInfo.SECURITY_TYPE_PSK -> "WPA2/WPA3"
                        WifiInfo.SECURITY_TYPE_EAP -> "WPA2/WPA3 Enterprise"
                        WifiInfo.SECURITY_TYPE_SAE -> "WPA3"
                        WifiInfo.SECURITY_TYPE_OWE -> "Enhanced Open"
                        else -> "Unknown"
                    }
                }
            }
        }

        val ip = linkProperties?.linkAddresses
            ?.firstOrNull { it.address is Inet4Address }
            ?.address
            ?.hostAddress
        val dns = linkProperties?.dnsServers
            ?.mapNotNull { it.hostAddress }
            .orEmpty()

        return NetworkStatus(
            connected = true,
            transport = transport,
            validated = capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED),
            metered = !capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED),
            wifiSsid = ssid,
            wifiSecurity = security,
            wifiSignalLevel = signalLevel,
            wifiLinkSpeedMbps = linkSpeed,
            ipAddress = ip,
            dnsServers = dns,
            vpnActive = vpn
        )
    }

    suspend fun fetchPublicIp(): String? = withContext(Dispatchers.IO) {
        runCatching {
            val connection = (URL("https://api.ipify.org").openConnection() as HttpURLConnection)
            connection.connectTimeout = 6_000
            connection.readTimeout = 6_000
            connection.requestMethod = "GET"
            connection.inputStream.bufferedReader().use { it.readText().trim() }
        }.getOrNull()?.takeIf { it.isNotBlank() }
    }
}

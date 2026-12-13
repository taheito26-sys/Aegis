package com.taha.aegis.net

import android.content.Context
import android.content.Intent
import android.net.VpnService
import android.os.ParcelFileDescriptor
import com.taha.aegis.data.Prefs
import java.io.FileInputStream

/**
 * A local VPN that routes only the selected apps into a tunnel and then drops every
 * packet. Apps outside the list keep using the normal network, so this behaves as a
 * per-app internet block without needing to parse traffic. No data is forwarded
 * anywhere and the tunnel never leaves the device.
 */
class FirewallVpnService : VpnService() {

    private var tun: ParcelFileDescriptor? = null
    private var reader: Thread? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        val prefs = Prefs(this)
        val blocked = prefs.firewallBlockedApps
            .filter { it != packageName }
            .filter { runCatching { packageManager.getApplicationInfo(it, 0) }.isSuccess }
        if (blocked.isEmpty()) {
            prefs.firewallEnabled = false
            stopSelf()
            return START_NOT_STICKY
        }
        if (tun == null) {
            startTunnel(blocked) ?: run {
                prefs.firewallEnabled = false
                return START_NOT_STICKY
            }
        }
        prefs.firewallEnabled = true
        return START_STICKY
    }

    private fun startTunnel(blocked: List<String>): Int? {
        val builder = Builder()
            .setSession("Aegis firewall")
            .setMtu(1500)
            .addAddress("10.111.0.1", 32)
            .addRoute("0.0.0.0", 0)
        runCatching {
            builder.addAddress("fd00:aeg1::1", 128)
            builder.addRoute("::", 0)
        }
        blocked.forEach { pkg ->
            runCatching { builder.addAllowedApplication(pkg) }
        }
        builder.setBlocking(true)
        val descriptor = runCatching { builder.establish() }.getOrNull() ?: return null
        tun = descriptor
        reader = Thread {
            val buffer = ByteArray(32 * 1024)
            runCatching {
                FileInputStream(descriptor.fileDescriptor).use { input ->
                    while (!Thread.currentThread().isInterrupted) {
                        if (input.read(buffer) < 0) break
                    }
                }
            }
        }.apply {
            name = "aegis-firewall"
            isDaemon = true
            start()
        }
        return START_STICKY
    }

    override fun onRevoke() {
        Prefs(this).firewallEnabled = false
        stopSelf()
        super.onRevoke()
    }

    override fun onDestroy() {
        reader?.interrupt()
        runCatching { tun?.close() }
        tun = null
        super.onDestroy()
    }

    companion object {
        const val ACTION_STOP = "com.taha.aegis.firewall.STOP"

        fun start(context: Context) {
            context.startService(Intent(context, FirewallVpnService::class.java))
        }

        fun stop(context: Context) {
            context.startService(
                Intent(context, FirewallVpnService::class.java).setAction(ACTION_STOP)
            )
        }
    }
}

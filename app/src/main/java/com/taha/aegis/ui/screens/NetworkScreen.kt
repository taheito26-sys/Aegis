package com.taha.aegis.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.VpnLock
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.taha.aegis.data.NetworkStatus
import com.taha.aegis.data.Transport
import com.taha.aegis.ui.AegisViewModel
import com.taha.aegis.ui.PublicIpState
import com.taha.aegis.ui.components.AegisBackground
import com.taha.aegis.ui.components.BackHeader
import com.taha.aegis.ui.components.GlassCard
import com.taha.aegis.ui.components.InfoRow
import com.taha.aegis.ui.components.StatusPill
import com.taha.aegis.ui.theme.Amber
import com.taha.aegis.ui.theme.Blue
import com.taha.aegis.ui.theme.Danger
import com.taha.aegis.ui.theme.Mint
import com.taha.aegis.ui.theme.TextPrimary
import com.taha.aegis.ui.theme.TextSecondary
import com.taha.aegis.ui.theme.Track

@Composable
fun NetworkScreen(
    viewModel: AegisViewModel,
    onBack: () -> Unit
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val publicIp by viewModel.publicIp.collectAsStateWithLifecycle()
    val network = state.network

    AegisBackground {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, top = 6.dp, end = 20.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item { BackHeader(title = "Network", onBack = onBack) }
            item { ConnectionHero(network) }
            item { NetworkDetails(network) }
            item { VpnCard(network) }
            item { PublicIpCard(publicIp, onCheck = viewModel::checkPublicIp) }
            item { NetworkTips() }
        }
    }
}

@Composable
private fun ConnectionHero(network: NetworkStatus) {
    val title = when {
        !network.connected -> "Not connected"
        network.transport == Transport.WIFI -> "Connected via Wi-Fi"
        network.transport == Transport.CELLULAR -> "Connected via mobile data"
        network.transport == Transport.ETHERNET -> "Connected via Ethernet"
        network.transport == Transport.VPN -> "Connected via VPN"
        else -> "Connected"
    }
    val statusText = when {
        !network.connected -> "Offline"
        network.wifiSecurity == "Open" -> "Open network"
        !network.validated -> "Limited"
        else -> "Protected"
    }
    val statusColor = when {
        !network.connected -> TextSecondary
        network.wifiSecurity == "Open" -> Danger
        !network.validated -> Amber
        else -> Mint
    }
    GlassCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(statusColor.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    if (network.transport == Transport.WIFI) Icons.Rounded.Wifi else Icons.Rounded.Public,
                    contentDescription = null,
                    tint = statusColor,
                    modifier = Modifier.size(26.dp)
                )
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary
                )
                Text(
                    text = network.wifiSsid ?: if (network.connected) "Private address in use" else "Turn on Wi-Fi or mobile data",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
            StatusPill(statusText, statusColor)
        }
    }
}

@Composable
private fun NetworkDetails(network: NetworkStatus) {
    GlassCard {
        Text(
            text = "Connection details",
            style = MaterialTheme.typography.titleMedium,
            color = TextPrimary
        )
        Spacer(Modifier.height(10.dp))
        if (network.transport == Transport.WIFI) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Signal",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    modifier = Modifier.weight(1f)
                )
                SignalBars(level = network.wifiSignalLevel ?: 0)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "${network.wifiSignalLevel ?: 0}/4",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextPrimary
                )
            }
            Spacer(Modifier.height(8.dp))
            InfoRow("Security", network.wifiSecurity ?: "Unknown")
            Spacer(Modifier.height(7.dp))
            InfoRow(
                "Link speed",
                network.wifiLinkSpeedMbps?.let { "$it Mbps" } ?: "Unknown"
            )
            Spacer(Modifier.height(7.dp))
        }
        InfoRow("IP address", network.ipAddress ?: "Unavailable")
        Spacer(Modifier.height(7.dp))
        InfoRow(
            "DNS",
            if (network.dnsServers.isEmpty()) "System default" else network.dnsServers.joinToString("\n")
        )
        Spacer(Modifier.height(7.dp))
        InfoRow("Metered", if (network.metered) "Yes — uses data" else "No")
    }
}

@Composable
private fun SignalBars(level: Int) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        repeat(4) { index ->
            Box(
                modifier = Modifier
                    .width(5.dp)
                    .height((7 + index * 4).dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(if (index < level) Mint else Track)
            )
        }
    }
}

@Composable
private fun VpnCard(network: NetworkStatus) {
    GlassCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                Icons.Rounded.VpnLock,
                contentDescription = null,
                tint = if (network.vpnActive) Mint else TextSecondary,
                modifier = Modifier.size(22.dp)
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "VPN",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary
                )
                Text(
                    text = if (network.vpnActive) {
                        "Traffic is routed through a VPN."
                    } else {
                        "No VPN active. Use one you trust on public Wi-Fi."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
            StatusPill(
                text = if (network.vpnActive) "On" else "Off",
                color = if (network.vpnActive) Mint else TextSecondary
            )
        }
    }
}

@Composable
private fun PublicIpCard(publicIp: PublicIpState, onCheck: () -> Unit) {
    GlassCard {
        Text(
            text = "Public IP address",
            style = MaterialTheme.typography.titleMedium,
            color = TextPrimary
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = "See what websites can learn about your connection. This makes one request to api.ipify.org.",
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary
        )
        Spacer(Modifier.height(10.dp))
        when {
            publicIp.loading -> Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = Mint
                )
                Spacer(Modifier.width(10.dp))
                Text("Checking…", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }
            publicIp.ip != null -> Text(
                text = publicIp.ip,
                style = MaterialTheme.typography.headlineMedium,
                color = Blue
            )
            publicIp.failed -> Text(
                text = "Could not reach the IP service. Check your connection.",
                style = MaterialTheme.typography.bodySmall,
                color = Amber
            )
        }
        Spacer(Modifier.height(10.dp))
        Button(
            onClick = onCheck,
            enabled = !publicIp.loading,
            shape = RoundedCornerShape(12.dp),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Mint,
                contentColor = Color(0xFF00251B)
            )
        ) {
            Text(if (publicIp.ip == null) "Reveal public IP" else "Check again")
        }
    }
}

@Composable
private fun NetworkTips() {
    GlassCard {
        Text(
            text = "Staying safe on networks",
            style = MaterialTheme.typography.titleMedium,
            color = TextPrimary
        )
        Spacer(Modifier.height(6.dp))
        listOf(
            "Avoid open Wi-Fi for banking or logins.",
            "Turn off auto-join for networks you do not recognise.",
            "Forget old public networks you no longer use.",
            "Keep your router on WPA2 or WPA3 with a strong password."
        ).forEach { tip ->
            Row(verticalAlignment = Alignment.Top) {
                Text("•", color = Mint, style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.width(8.dp))
                Text(tip, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }
            Spacer(Modifier.height(4.dp))
        }
    }
}

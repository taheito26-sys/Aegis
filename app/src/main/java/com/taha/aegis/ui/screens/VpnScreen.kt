package com.taha.aegis.ui.screens

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.VpnLock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.taha.aegis.data.Prefs
import com.taha.aegis.net.PrivateDnsManager
import com.taha.aegis.net.VpnStatus
import com.taha.aegis.ui.components.AegisBackground
import com.taha.aegis.ui.components.BackHeader
import com.taha.aegis.ui.components.GlassCard
import com.taha.aegis.ui.components.InfoRow
import com.taha.aegis.ui.components.SectionHeader
import com.taha.aegis.ui.components.StatusPill
import com.taha.aegis.ui.theme.Amber
import com.taha.aegis.ui.theme.Mint
import com.taha.aegis.ui.theme.SurfaceHigh
import com.taha.aegis.ui.theme.TextPrimary
import com.taha.aegis.ui.theme.TextSecondary

@Composable
fun VpnScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { Prefs(context) }
    var version by remember { mutableIntStateOf(0) }
    val dns = remember(version) { PrivateDnsManager.read(context) }
    val canWrite = remember(version) { PrivateDnsManager.canWrite(context) }
    val snapshot = remember(version) { VpnStatus.read(context) }
    val currentId = remember(version) { PrivateDnsManager.currentPresetId(context) }

    AegisBackground {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(top = 10.dp, bottom = 28.dp)
        ) {
            item { BackHeader(title = "VPN & Private DNS", onBack = onBack) }

            item {
                GlassCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (dns.secure) Mint.copy(alpha = 0.12f) else Amber.copy(alpha = 0.12f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Rounded.Dns,
                                contentDescription = null,
                                tint = if (dns.secure) Mint else Amber,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Private DNS", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Text(
                                text = "System-wide encrypted DNS: ${dns.label}",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                        StatusPill(
                            text = if (dns.secure) "Secure" else "Off",
                            color = if (dns.secure) Mint else TextSecondary
                        )
                    }
                    if (!canWrite) {
                        Spacer(Modifier.padding(top = 10.dp))
                        Text(
                            text = "To switch DNS from Aegis, grant the secure-settings permission once over USB:\n" +
                                "adb shell pm grant com.taha.aegis android.permission.WRITE_SECURE_SETTINGS",
                            style = MaterialTheme.typography.bodySmall,
                            color = Amber
                        )
                    }
                }
            }

            item { SectionHeader("DNS provider") }
            items(PrivateDnsManager.presets, key = { it.id }) { preset ->
                val selected = preset.id == currentId
                GlassCard(
                    onClick = {
                        if (!canWrite) {
                            Toast.makeText(context, "Grant WRITE_SECURE_SETTINGS over adb first.", Toast.LENGTH_LONG).show()
                            return@GlassCard
                        }
                        val ok = PrivateDnsManager.apply(context, preset)
                        if (ok) {
                            prefs.privateDnsPreset = preset.id
                            version++
                            Toast.makeText(context, "${preset.label} applied.", Toast.LENGTH_SHORT).show()
                        } else {
                            Toast.makeText(context, "Could not change Private DNS.", Toast.LENGTH_SHORT).show()
                        }
                    },
                    contentPadding = PaddingValues(14.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            if (selected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                            contentDescription = null,
                            tint = if (selected) Mint else TextSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(preset.label, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Text(preset.detail, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                            if (preset.mode == PrivateDnsManager.MODE_HOST) {
                                Text(
                                    text = preset.host,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary.copy(alpha = 0.7f)
                                )
                            }
                        }
                    }
                }
            }

            item { SectionHeader("VPN") }
            item {
                GlassCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(if (snapshot.active) Mint.copy(alpha = 0.12f) else SurfaceHigh),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Rounded.VpnLock,
                                contentDescription = null,
                                tint = if (snapshot.active) Mint else TextSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (snapshot.active) "A VPN tunnel is active" else "No VPN tunnel is active",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                            Text(
                                text = "${snapshot.vpnApps.size} app(s) on this phone can provide VPN service",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                        StatusPill(
                            text = if (snapshot.active) "On" else "Off",
                            color = if (snapshot.active) Mint else TextSecondary
                        )
                    }
                    Spacer(Modifier.padding(top = 8.dp))
                    InfoRow(
                        label = "Always-on VPN",
                        value = snapshot.alwaysOnPackage ?: "Not configured"
                    )
                    InfoRow(
                        label = "Aegis firewall",
                        value = if (prefs.firewallEnabled) "On (uses the VPN slot)" else "Off"
                    )
                    Spacer(Modifier.padding(top = 8.dp))
                    Button(
                        onClick = {
                            runCatching {
                                context.startActivity(
                                    Intent(Settings.ACTION_VPN_SETTINGS)
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                )
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SurfaceHigh,
                            contentColor = TextPrimary
                        )
                    ) {
                        Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Open VPN settings")
                    }
                }
            }

            item {
                GlassCard(contentPadding = PaddingValues(14.dp)) {
                    Row(verticalAlignment = Alignment.Top) {
                        Icon(Icons.Rounded.Lock, contentDescription = null, tint = Mint, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = "Android allows one VPN app at a time. Aegis's per-app firewall already owns that slot when it is on, so Private DNS is the way to get encrypted, ad-blocking DNS without a second tunnel. A full VPN client needs a server to connect to.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }
            }
        }
    }
}

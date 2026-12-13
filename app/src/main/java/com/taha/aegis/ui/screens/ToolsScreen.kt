package com.taha.aegis.ui.screens

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.TextSnippet
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.taha.aegis.capture.AegisAccessibilityService
import com.taha.aegis.calls.CallLogRepository
import com.taha.aegis.automation.AutomationStore
import com.taha.aegis.data.Prefs
import com.taha.aegis.dev.DeveloperMode
import com.taha.aegis.net.PrivateDnsManager
import com.taha.aegis.net.VpnStatus
import com.taha.aegis.ui.components.AegisBackground
import com.taha.aegis.ui.components.AegisHeader
import com.taha.aegis.ui.components.ModuleTile
import com.taha.aegis.ui.components.SectionHeader
import com.taha.aegis.ui.theme.Blue
import com.taha.aegis.ui.theme.Danger
import com.taha.aegis.ui.theme.Mint
import com.taha.aegis.ui.theme.TextSecondary
import com.taha.aegis.ui.theme.Amber
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun ToolsScreen(onNavigate: (String) -> Unit) {
    val context = LocalContext.current
    val prefs = Prefs(context)
    val dns by produceState(PrivateDnsManager.read(context)) {
        value = withContext(Dispatchers.IO) { PrivateDnsManager.read(context) }
    }
    val calls by produceState(0) {
        value = withContext(Dispatchers.IO) {
            CallLogRepository(context).recent(60).size
        }
    }
    val accessibility = AegisAccessibilityService.isEnabled(context)
    val shield = prefs.callShieldEnabled
    val devMode = DeveloperMode.isEnabled(context)
    val keepOnline = AutomationStore(context).snapshot()

    AegisBackground {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(top = 18.dp, bottom = 28.dp)
        ) {
            item {
                AegisHeader(
                    title = "Power tools",
                    subtitle = "Capture, shield and route"
                )
            }
            item {
                Text(
                    text = "Everything here works offline on this phone. Items marked with a lock need a one-time system grant.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
            item { SectionHeader("Capture") }
            item {
                ModuleTile(
                    icon = Icons.Rounded.Videocam,
                    title = "Screen recorder",
                    subtitle = "Video with optional microphone audio",
                    statusText = "Open",
                    statusColor = Mint,
                    onClick = { onNavigate("recorder") }
                )
            }
            item {
                ModuleTile(
                    icon = Icons.Rounded.PhotoCamera,
                    title = "Screenshots",
                    subtitle = "One-tap PNG into Pictures/Aegis",
                    statusText = "Open",
                    statusColor = Blue,
                    onClick = { onNavigate("recorder") }
                )
            }
            item {
                ModuleTile(
                    icon = Icons.Rounded.TextSnippet,
                    title = "Secure capture",
                    subtitle = "Text snapshot of apps that block screenshots",
                    statusText = if (accessibility) "Ready" else "Setup",
                    statusColor = if (accessibility) Mint else Amber,
                    onClick = { onNavigate("secure") }
                )
            }
            item { SectionHeader("Calls & network") }
            item {
                ModuleTile(
                    icon = Icons.Rounded.Call,
                    title = "Call shield",
                    subtitle = "Block hidden and unknown callers, inspect the call log",
                    statusText = if (shield) "On" else "Off",
                    statusColor = if (shield) Mint else TextSecondary,
                    onClick = { onNavigate("calls") }
                )
            }
            item {
                ModuleTile(
                    icon = Icons.Rounded.Dns,
                    title = "VPN & Private DNS",
                    subtitle = "Encrypted DNS with ad blocking, VPN status",
                    statusText = dns.label,
                    statusColor = if (dns.secure) Mint else TextSecondary,
                    onClick = { onNavigate("vpn") }
                )
            }
            item { SectionHeader("Automation") }
            item {
                ModuleTile(
                    icon = Icons.Rounded.Schedule,
                    title = "Keep online",
                    subtitle = "Re-open apps on a timer (Binance P2P, chats)",
                    statusText = when {
                        keepOnline.running -> "On"
                        keepOnline.apps.isNotEmpty() -> "Off"
                        else -> "Set up"
                    },
                    statusColor = if (keepOnline.running) Mint else TextSecondary,
                    onClick = { onNavigate("keeponline") }
                )
            }
            item {
                ModuleTile(
                    icon = Icons.Rounded.TouchApp,
                    title = "Auto-tap",
                    subtitle = "Tap one chosen point in a selected app on a timer",
                    statusText = "Manual",
                    statusColor = Amber,
                    onClick = { onNavigate("autotap") }
                )
            }
            item { SectionHeader("Development") }
            item {
                ModuleTile(
                    icon = Icons.Rounded.Build,
                    title = "Developer mode",
                    subtitle = "Developer options, USB & wireless debugging, stay awake",
                    statusText = if (devMode) "On" else "Off",
                    statusColor = if (devMode) Mint else TextSecondary,
                    onClick = { onNavigate("developer") }
                )
            }
            item { SectionHeader("What this phone has") }
            item {
                val snapshot = VpnStatus.read(context)
                Column {
                    PowerFact("Recent calls in the log", calls.toString())
                    PowerFact("VPN apps installed", snapshot.vpnApps.size.toString())
                    PowerFact("Private DNS", dns.label)
                    PowerFact("Call shield", if (shield) "Active" else "Not active")
                }
            }
            item {
                Text(
                    text = "Call recording is not offered: Android 9+ blocks third-party apps from capturing call audio. Screen pixels of FLAG_SECURE apps (banking, DRM) are blocked too; Secure capture gives you their text instead.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    androidx.compose.material3.Icon(
                        Icons.Rounded.Bolt,
                        contentDescription = null,
                        tint = Mint,
                        modifier = Modifier.padding(top = 2.dp).height(16.dp)
                    )
                    Text(
                        text = "Captures are saved in Movies/Aegis, Pictures/Aegis and Documents/Aegis.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }
        }
    }
}

@Composable
private fun PowerFact(label: String, value: String) {
    Row(modifier = Modifier.padding(vertical = 3.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = Color(0xFFEAF2FF)
        )
    }
}

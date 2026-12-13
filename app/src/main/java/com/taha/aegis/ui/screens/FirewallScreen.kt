package com.taha.aegis.ui.screens

import android.app.Activity
import android.net.VpnService
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.VpnKey
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.taha.aegis.ui.AegisViewModel
import com.taha.aegis.ui.components.AegisBackground
import com.taha.aegis.ui.components.AppIcon
import com.taha.aegis.ui.components.BackHeader
import com.taha.aegis.ui.components.GlassCard
import com.taha.aegis.ui.components.StatusPill
import com.taha.aegis.ui.theme.Amber
import com.taha.aegis.ui.theme.Border
import com.taha.aegis.ui.theme.Danger
import com.taha.aegis.ui.theme.Mint
import com.taha.aegis.ui.theme.Surface
import com.taha.aegis.ui.theme.SurfaceHigh
import com.taha.aegis.ui.theme.TextPrimary
import com.taha.aegis.ui.theme.TextSecondary

@Composable
fun FirewallScreen(
    viewModel: AegisViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val state by viewModel.state.collectAsStateWithLifecycle()
    val tick by viewModel.systemVersion.collectAsStateWithLifecycle()
    var enabled by remember(tick) { mutableStateOf(viewModel.firewallEnabled()) }
    var blocked by remember(tick) { mutableStateOf(viewModel.firewallBlockedApps()) }

    val consentLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            if (blocked.isEmpty()) {
                Toast.makeText(context, "Choose at least one app first.", Toast.LENGTH_LONG).show()
            } else {
                viewModel.setFirewallEnabled(true)
                enabled = true
            }
        } else {
            enabled = false
            Toast.makeText(context, "VPN permission is required for the firewall.", Toast.LENGTH_LONG).show()
        }
    }

    fun setEnabled(on: Boolean) {
        if (!on) {
            viewModel.setFirewallEnabled(false)
            enabled = false
            return
        }
        if (blocked.isEmpty()) {
            Toast.makeText(context, "Choose at least one app to block.", Toast.LENGTH_LONG).show()
            return
        }
        val consent = VpnService.prepare(context)
        if (consent != null) {
            consentLauncher.launch(consent)
        } else {
            viewModel.setFirewallEnabled(true)
            enabled = true
        }
    }

    val apps = remember(state.apps) {
        state.apps.filter { !it.isSystem }.sortedBy { it.label.lowercase() }
    }

    AegisBackground {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, top = 14.dp, end = 20.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item { BackHeader(title = "Internet firewall", onBack = onBack) }

            item {
                GlassCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background((if (enabled) Mint else TextSecondary).copy(alpha = 0.12f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Rounded.VpnKey,
                                contentDescription = null,
                                tint = if (enabled) Mint else TextSecondary,
                                modifier = Modifier.size(23.dp)
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (enabled) "Firewall on" else "Firewall off",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                            Text(
                                text = "${blocked.size} app${if (blocked.size == 1) "" else "s"} blocked",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                        StatusPill(
                            text = if (enabled) "Active" else "Idle",
                            color = if (enabled) Mint else TextSecondary
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "Block internet for selected apps",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(
                            checked = enabled,
                            onCheckedChange = { setEnabled(it) },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color(0xFF00251B),
                                checkedTrackColor = Mint,
                                uncheckedThumbColor = TextSecondary,
                                uncheckedTrackColor = SurfaceHigh
                            )
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Aegis creates a local VPN that only the selected apps use. Their packets are dropped, so they see no internet; every other app keeps its normal connection. No traffic is forwarded or inspected.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Android allows one VPN at a time. Stop any other VPN before enabling this.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Amber
                    )
                }
            }

            if (apps.isEmpty()) {
                item {
                    GlassCard {
                        Text(
                            "No user apps to choose yet. Run a scan first.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }
            } else {
                item {
                    Text(
                        text = "APPS",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }
                items(apps, key = { it.packageName }) { app ->
                    val isBlocked = blocked.contains(app.packageName)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(Surface.copy(alpha = 0.94f))
                            .border(1.dp, Border.copy(alpha = 0.8f), RoundedCornerShape(16.dp))
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AppIcon(packageName = app.packageName, label = app.label, size = 38.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = app.label,
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary,
                                maxLines = 1
                            )
                            Text(
                                text = if (isBlocked) "No internet access" else "Normal access",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isBlocked) Danger else TextSecondary
                            )
                        }
                        Switch(
                            checked = isBlocked,
                            onCheckedChange = { checked ->
                                viewModel.toggleFirewallApp(app.packageName, checked)
                                blocked = viewModel.firewallBlockedApps()
                                enabled = viewModel.firewallEnabled()
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color(0xFF00251B),
                                checkedTrackColor = Danger,
                                uncheckedThumbColor = TextSecondary,
                                uncheckedTrackColor = SurfaceHigh
                            )
                        )
                    }
                }
            }

            item {
                GlassCard {
                    Text(
                        text = "If an app still has internet, check whether it uses another VPN or a system proxy. Some apps fall back to cellular data if Wi-Fi is blocked — the firewall covers all networks while active.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }
        }
    }
}

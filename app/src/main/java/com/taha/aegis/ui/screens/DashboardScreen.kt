package com.taha.aegis.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.taha.aegis.admin.AdminManager
import com.taha.aegis.data.CheckStatus
import com.taha.aegis.data.Transport
import com.taha.aegis.ui.AegisUiState
import com.taha.aegis.ui.AegisViewModel
import com.taha.aegis.ui.components.AegisBackground
import com.taha.aegis.ui.components.AegisHeader
import com.taha.aegis.ui.components.CheckRow
import com.taha.aegis.ui.components.GlassCard
import com.taha.aegis.ui.components.ModuleTile
import com.taha.aegis.ui.components.ScoreRing
import com.taha.aegis.ui.components.SectionHeader
import com.taha.aegis.ui.components.StatCard
import com.taha.aegis.ui.theme.Amber
import com.taha.aegis.ui.theme.Danger
import com.taha.aegis.ui.theme.Mint
import com.taha.aegis.ui.theme.SurfaceHigh
import com.taha.aegis.ui.theme.TextPrimary
import com.taha.aegis.ui.theme.TextSecondary
import com.taha.aegis.ui.theme.Track
import com.taha.aegis.util.handleFix
import com.taha.aegis.util.startActivitySafely
import com.taha.aegis.util.toReadableBytes
import com.taha.aegis.util.toRelativeTime

@Composable
fun DashboardScreen(
    viewModel: AegisViewModel,
    onNavigate: (String) -> Unit
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val lockedApps by viewModel.lockedApps.collectAsStateWithLifecycle()
    val lockEnabled by viewModel.appLockEnabled.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var adminActive by remember { mutableStateOf(AdminManager.isActive(context)) }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        adminActive = AdminManager.isActive(context)
        viewModel.refreshSystemState()
    }

    AegisBackground {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, top = 14.dp, end = 20.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(13.dp)
        ) {
            item {
                AegisHeader(
                    title = "Aegis",
                    subtitle = "Mobile security & control"
                ) {
                    IconButton(onClick = { onNavigate("more") }) {
                        Icon(Icons.Rounded.Settings, contentDescription = "Settings", tint = TextSecondary)
                    }
                }
            }

            item { DashboardHero(state = state, onScan = viewModel::refresh) }

            state.error?.let { message ->
                item {
                    GlassCard {
                        Column {
                            Text(
                                text = "Scan problem",
                                style = MaterialTheme.typography.titleMedium,
                                color = Danger
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = message,
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }
                }
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    StatCard(
                        value = state.userApps.toString(),
                        label = "User apps",
                        accent = TextPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    StatCard(
                        value = state.highRiskApps.toString(),
                        label = "High exposure",
                        accent = if (state.highRiskApps > 0) Danger else Mint,
                        modifier = Modifier.weight(1f)
                    )
                    StatCard(
                        value = state.storage.freeBytes.toReadableBytes(),
                        label = "Free storage",
                        accent = Mint,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            item { SectionHeader(title = "Modules") }

            item {
                ModuleTile(
                    icon = Icons.Rounded.Lock,
                    title = "App lock",
                    subtitle = if (lockEnabled) {
                        "${lockedApps.size} app${if (lockedApps.size == 1) "" else "s"} protected by PIN"
                    } else {
                        "Lock chosen apps behind a PIN"
                    },
                    statusText = if (lockEnabled) "On" else "Off",
                    statusColor = if (lockEnabled) Mint else TextSecondary,
                    onClick = { onNavigate("lock") }
                )
            }

            item {
                ModuleTile(
                    icon = Icons.Rounded.AdminPanelSettings,
                    title = "Device admin",
                    subtitle = if (adminActive) {
                        "Ready to lock this phone instantly"
                    } else {
                        "Activate to lock a lost phone"
                    },
                    statusText = if (adminActive) "Active" else "Off",
                    statusColor = if (adminActive) Mint else TextSecondary,
                    onClick = {
                        if (adminActive) {
                            onNavigate("more")
                        } else {
                            runCatching {
                                context.startActivitySafely(AdminManager.activationIntent(context))
                            }
                        }
                    }
                )
            }

            item {
                ModuleTile(
                    icon = Icons.Rounded.Wifi,
                    title = "Network",
                    subtitle = networkSubtitle(state),
                    statusText = transportLabel(state),
                    statusColor = if (state.network.transport == Transport.WIFI) Mint else com.taha.aegis.ui.theme.Blue,
                    onClick = { onNavigate("network") }
                )
            }

            item {
                val usedPercent = (state.storage.usedFraction * 100).toInt()
                ModuleTile(
                    icon = Icons.Rounded.Storage,
                    title = "Storage & battery",
                    subtitle = "${state.storage.freeBytes.toReadableBytes()} free of ${state.storage.totalBytes.toReadableBytes()}",
                    statusText = "$usedPercent%",
                    statusColor = if (usedPercent >= 85) Amber else Mint,
                    onClick = { onNavigate("storage") }
                )
            }

            item {
                SectionHeader(
                    title = "Needs attention",
                    actionLabel = "View all",
                    onAction = { onNavigate("security") }
                )
            }

            val issues = state.checks
                .filter { it.status == CheckStatus.FAIL || it.status == CheckStatus.WARN }
                .take(3)
            if (issues.isEmpty()) {
                item {
                    GlassCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = Mint,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "No issues found",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TextPrimary
                                )
                                Text(
                                    text = "Every check passed in the latest scan.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                        }
                    }
                }
            } else {
                items(issues, key = { it.id }) { check ->
                    CheckRow(check = check, onFix = { context.handleFix(it) })
                }
            }

            item {
                GlassCard {
                    Row(verticalAlignment = Alignment.Top) {
                        Icon(
                            Icons.Rounded.Security,
                            contentDescription = null,
                            tint = Mint,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Private by design",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "Every scan runs on this phone. Aegis has no accounts, no analytics and uploads nothing. Last scan ${state.lastScanAt.toRelativeTime()}.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun networkSubtitle(state: AegisUiState): String = when {
    !state.network.connected -> "Offline"
    state.network.transport == Transport.WIFI -> listOfNotNull(
        "Wi-Fi",
        state.network.wifiSsid
    ).joinToString(" · ")
    state.network.transport == Transport.CELLULAR -> "Mobile data"
    state.network.transport == Transport.ETHERNET -> "Ethernet"
    state.network.transport == Transport.VPN -> "VPN connection"
    else -> "Connected"
}

private fun transportLabel(state: AegisUiState): String = when {
    !state.network.connected -> "Offline"
    state.network.vpnActive -> "VPN"
    state.network.transport == Transport.WIFI -> "Wi-Fi"
    state.network.transport == Transport.CELLULAR -> "LTE/5G"
    else -> "On"
}

@Composable
private fun DashboardHero(state: AegisUiState, onScan: () -> Unit) {
    val headline = when {
        state.loading -> "Scanning your phone"
        state.score >= 85 -> "Well protected"
        state.score >= 65 -> "Mostly protected"
        else -> "Needs attention"
    }
    GlassCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ScoreRing(score = state.score, grade = state.grade, diameter = 124.dp)
            Spacer(Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "SECURITY SCORE",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = headline,
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "${state.issueCount} to review · ${state.checks.size} checks",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = onScan,
                    enabled = !state.scanning,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Mint,
                        contentColor = Color(0xFF00251B),
                        disabledContainerColor = SurfaceHigh,
                        disabledContentColor = TextSecondary
                    )
                ) {
                    if (state.scanning) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(14.dp),
                            strokeWidth = 2.dp,
                            color = TextSecondary
                        )
                    } else {
                        Icon(
                            Icons.Rounded.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (state.scanning) "Scanning" else "Run scan",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }
    }
}

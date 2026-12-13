package com.taha.aegis.ui.screens

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.BatteryFull
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.taha.aegis.BuildConfig
import com.taha.aegis.admin.AdminManager
import com.taha.aegis.data.Permissions
import com.taha.aegis.ui.AegisViewModel
import com.taha.aegis.ui.components.AegisBackground
import com.taha.aegis.ui.components.AegisHeader
import com.taha.aegis.ui.components.GlassCard
import com.taha.aegis.ui.components.SectionHeader
import com.taha.aegis.ui.components.SettingsRow
import com.taha.aegis.ui.components.StatusPill
import com.taha.aegis.ui.theme.Border
import com.taha.aegis.ui.theme.Danger
import com.taha.aegis.ui.theme.Mint
import com.taha.aegis.ui.theme.SurfaceHigh
import com.taha.aegis.ui.theme.TextPrimary
import com.taha.aegis.ui.theme.TextSecondary
import com.taha.aegis.util.startActivitySafely

@Composable
fun MoreScreen(
    viewModel: AegisViewModel,
    onNavigate: (String) -> Unit
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val tick by viewModel.systemVersion.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var adminActive by remember { mutableStateOf(AdminManager.isActive(context)) }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        adminActive = AdminManager.isActive(context)
        viewModel.refreshSystemState()
    }

    val usageGranted = remember(tick) { Permissions.hasUsageAccess(context) }
    val overlayGranted = remember(tick) { Settings.canDrawOverlays(context) }
    val notificationsGranted = remember(tick) { Permissions.notificationsEnabled(context) }
    val locationGranted = remember(tick) { Permissions.hasLocationPermission(context) }
    val batteryGranted = remember(tick) { Permissions.ignoringBatteryOptimizations(context) }

    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }
    val locationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted) {
            Toast.makeText(
                context,
                "Location permission is only used to read the Wi-Fi network name.",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    AegisBackground {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, top = 14.dp, end = 20.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item { AegisHeader(title = "More", subtitle = "Permissions, admin & about") }

            item { SectionHeader(title = "Tools") }
            item {
                GlassCard(contentPadding = PaddingValues(0.dp)) {
                    SettingsRow(
                        icon = Icons.Rounded.Wifi,
                        title = "Network",
                        subtitle = "Wi-Fi, DNS, VPN and public IP",
                        onClick = { onNavigate("network") }
                    )
                    HorizontalDivider(color = Border.copy(alpha = 0.5f))
                    SettingsRow(
                        icon = Icons.Rounded.Storage,
                        title = "Storage & battery",
                        subtitle = "Space, health and optimization",
                        onClick = { onNavigate("storage") }
                    )
                    HorizontalDivider(color = Border.copy(alpha = 0.5f))
                    SettingsRow(
                        icon = Icons.Rounded.Security,
                        title = "Protection & automation",
                        subtitle = "Scheduled scans, SMS, link guard, firewall, backup",
                        onClick = { onNavigate("protection") }
                    )
                }
            }

            item { SectionHeader(title = "Permissions") }
            item {
                GlassCard(contentPadding = PaddingValues(0.dp)) {
                    SettingsRow(
                        icon = Icons.Rounded.Visibility,
                        title = "Usage access",
                        subtitle = "Lets Aegis see which app is open",
                        onClick = {
                            context.startActivitySafely(
                                Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        }
                    ) {
                        StatusPill(
                            text = if (usageGranted) "Granted" else "Grant",
                            color = if (usageGranted) Mint else TextSecondary
                        )
                    }
                    HorizontalDivider(color = Border.copy(alpha = 0.5f))
                    SettingsRow(
                        icon = Icons.Rounded.Layers,
                        title = "Display over other apps",
                        subtitle = "Lets the app-lock screen appear",
                        onClick = {
                            context.startActivitySafely(
                                Intent(
                                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                    Uri.parse("package:${context.packageName}")
                                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        }
                    ) {
                        StatusPill(
                            text = if (overlayGranted) "Granted" else "Grant",
                            color = if (overlayGranted) Mint else TextSecondary
                        )
                    }
                    HorizontalDivider(color = Border.copy(alpha = 0.5f))
                    SettingsRow(
                        icon = Icons.Rounded.Notifications,
                        title = "Notifications",
                        subtitle = "Ongoing app-lock status",
                        onClick = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                context.startActivitySafely(
                                    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                )
                            }
                        }
                    ) {
                        StatusPill(
                            text = if (notificationsGranted) "Granted" else "Grant",
                            color = if (notificationsGranted) Mint else TextSecondary
                        )
                    }
                    HorizontalDivider(color = Border.copy(alpha = 0.5f))
                    SettingsRow(
                        icon = Icons.Rounded.LocationOn,
                        title = "Location",
                        subtitle = "Only used to show the Wi-Fi name",
                        onClick = {
                            locationLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
                        }
                    ) {
                        StatusPill(
                            text = if (locationGranted) "Granted" else "Grant",
                            color = if (locationGranted) Mint else TextSecondary
                        )
                    }
                    HorizontalDivider(color = Border.copy(alpha = 0.5f))
                    SettingsRow(
                        icon = Icons.Rounded.BatteryFull,
                        title = "Battery optimization",
                        subtitle = "Keep the app-lock watcher running",
                        onClick = {
                            context.startActivitySafely(
                                Intent(
                                    Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                                    Uri.parse("package:${context.packageName}")
                                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        }
                    ) {
                        StatusPill(
                            text = if (batteryGranted) "Allowed" else "Optional",
                            color = if (batteryGranted) Mint else TextSecondary
                        )
                    }
                }
            }

            item { SectionHeader(title = "Device admin") }
            item {
                GlassCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background((if (adminActive) Mint else TextSecondary).copy(alpha = 0.12f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Rounded.AdminPanelSettings,
                                contentDescription = null,
                                tint = if (adminActive) Mint else TextSecondary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Aegis device admin",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                            Text(
                                text = if (adminActive) "Can lock this phone instantly" else "Not activated",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                        StatusPill(
                            text = if (adminActive) "Active" else "Off",
                            color = if (adminActive) Mint else TextSecondary
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "Device admin lets Aegis lock the screen immediately if the phone is lost. This version cannot wipe data.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    Spacer(Modifier.height(10.dp))
                    if (adminActive) {
                        OutlinedButton(
                            onClick = {
                                AdminManager.deactivate(context)
                                adminActive = false
                                viewModel.refreshSystemState()
                                Toast.makeText(context, "Device admin disabled.", Toast.LENGTH_SHORT).show()
                            },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Danger)
                        ) {
                            Text("Deactivate")
                        }
                    } else {
                        Button(
                            onClick = {
                                runCatching {
                                    context.startActivitySafely(AdminManager.activationIntent(context))
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Mint,
                                contentColor = Color(0xFF00251B)
                            )
                        ) {
                            Text("Activate device admin")
                        }
                    }
                }
            }

            item { SectionHeader(title = "Report") }
            item {
                GlassCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.Share,
                            contentDescription = null,
                            tint = Mint,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Share security report",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                            Text(
                                text = "A plain-text snapshot of your last scan.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = {
                            val share = Intent(Intent.ACTION_SEND)
                                .setType("text/plain")
                                .putExtra(Intent.EXTRA_SUBJECT, "Aegis security report")
                                .putExtra(Intent.EXTRA_TEXT, viewModel.buildReport())
                            runCatching {
                                context.startActivitySafely(
                                    Intent.createChooser(share, "Share security report")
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
                        Text("Share report")
                    }
                }
            }

            item { SectionHeader(title = "About") }
            item {
                GlassCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Mint.copy(alpha = 0.12f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Rounded.Security,
                                contentDescription = null,
                                tint = Mint,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Aegis ${BuildConfig.VERSION_NAME}",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                            Text(
                                text = "Built for Android 8.0 and newer",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "A local-first security dashboard. Scans, app analysis and the PIN never leave this device. The only optional network request is the public-IP check, which you trigger yourself.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }

            item {
                Text(
                    text = "Scans: ${state.checks.size} checks · ${state.apps.size} apps",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

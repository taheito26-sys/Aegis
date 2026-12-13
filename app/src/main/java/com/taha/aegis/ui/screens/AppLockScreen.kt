package com.taha.aegis.ui.screens

import android.Manifest
import android.app.Activity
import android.app.KeyguardManager
import android.content.Intent
import android.hardware.biometrics.BiometricManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.taha.aegis.data.AppRiskInfo
import com.taha.aegis.data.Permissions
import com.taha.aegis.ui.AegisViewModel
import com.taha.aegis.ui.components.AegisBackground
import com.taha.aegis.ui.components.AegisHeader
import com.taha.aegis.ui.components.AppIcon
import com.taha.aegis.ui.components.GlassCard
import com.taha.aegis.ui.components.PinDots
import com.taha.aegis.ui.components.SectionHeader
import com.taha.aegis.ui.components.StatusPill
import com.taha.aegis.ui.theme.Amber
import com.taha.aegis.ui.theme.Border
import com.taha.aegis.ui.theme.Danger
import com.taha.aegis.ui.theme.Mint
import com.taha.aegis.ui.theme.Surface
import com.taha.aegis.ui.theme.SurfaceHigh
import com.taha.aegis.ui.theme.TextPrimary
import com.taha.aegis.ui.theme.TextSecondary
import com.taha.aegis.util.startActivitySafely

@Composable
fun AppLockScreen(viewModel: AegisViewModel) {
    val hasPin by viewModel.hasPin.collectAsStateWithLifecycle()
    val enabled by viewModel.appLockEnabled.collectAsStateWithLifecycle()
    val lockedApps by viewModel.lockedApps.collectAsStateWithLifecycle()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val tick by viewModel.systemVersion.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var search by remember { mutableStateOf("") }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.refreshSystemState()
    }

    val usageGranted = remember(tick) { Permissions.hasUsageAccess(context) }
    val overlayGranted = remember(tick) { Settings.canDrawOverlays(context) }
    val notificationsGranted = remember(tick) { Permissions.notificationsEnabled(context) }
    val batteryGranted = remember(tick) { Permissions.ignoringBatteryOptimizations(context) }
    val biometricAvailable = remember(tick) {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
            context.getSystemService(BiometricManager::class.java)
                ?.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK) ==
            BiometricManager.BIOMETRIC_SUCCESS
    }
    val biometricEnabled = remember(tick) { viewModel.biometricUnlockEnabled() }

    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted) {
            Toast.makeText(
                context,
                "Notifications stay off. The app lock still works while the service runs.",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    val credentialLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            viewModel.clearPin()
            Toast.makeText(context, "App-lock PIN removed.", Toast.LENGTH_LONG).show()
        }
    }

    fun resetPin() {
        val keyguard = context.getSystemService(KeyguardManager::class.java)
        val intent = keyguard.createConfirmDeviceCredentialIntent(
            "Remove app lock",
            "Confirm your device screen lock to remove the Aegis PIN."
        )
        if (intent != null) {
            credentialLauncher.launch(intent)
        } else {
            Toast.makeText(
                context,
                "Set a device screen lock first, then try again.",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    val apps = remember(state.apps, search) {
        state.apps
            .filter { !it.isSystem }
            .filter {
                search.isBlank() ||
                    it.label.contains(search, ignoreCase = true) ||
                    it.packageName.contains(search, ignoreCase = true)
            }
            .sortedBy { it.label.lowercase() }
    }

    AegisBackground {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, top = 14.dp, end = 20.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                AegisHeader(
                    title = "App lock",
                    subtitle = if (hasPin) "PIN protection for chosen apps" else "Create a PIN to get started"
                )
            }

            if (!hasPin) {
                item {
                    PinSetupCard(
                        onSave = { pin ->
                            viewModel.setPin(pin)
                            Toast.makeText(context, "PIN saved. Turn on app lock below.", Toast.LENGTH_LONG).show()
                        }
                    )
                }
                item { HowItWorksCard() }
            } else {
                item {
                    LockStatusCard(
                        enabled = enabled,
                        lockedCount = lockedApps.size,
                        onToggle = { checked ->
                            val success = viewModel.setAppLockEnabled(checked)
                            if (checked && !success) {
                                Toast.makeText(
                                    context,
                                    "Grant usage access and display-over-other-apps first.",
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                        }
                    )
                }

                item {
                    RequirementsCard(
                        usageGranted = usageGranted,
                        overlayGranted = overlayGranted,
                        notificationsGranted = notificationsGranted,
                        batteryGranted = batteryGranted,
                        onUsage = {
                            context.startActivitySafely(
                                Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        },
                        onOverlay = {
                            context.startActivitySafely(
                                Intent(
                                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                    Uri.parse("package:${context.packageName}")
                                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        },
                        onNotifications = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                context.startActivitySafely(
                                    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                )
                            }
                        },
                        onBattery = {
                            context.startActivitySafely(
                                Intent(
                                    Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                                    Uri.parse("package:${context.packageName}")
                                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        }
                    )
                }

                item {
                    GlassCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background((if (biometricEnabled) Mint else TextSecondary).copy(alpha = 0.12f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Rounded.Fingerprint,
                                    contentDescription = null,
                                    tint = if (biometricEnabled) Mint else TextSecondary,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Fingerprint unlock",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TextPrimary
                                )
                                Text(
                                    text = if (biometricAvailable) {
                                        "Open protected apps with your enrolled fingerprint."
                                    } else {
                                        "No fingerprint enrolled on this phone."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                            Switch(
                                checked = biometricEnabled,
                                enabled = biometricAvailable,
                                onCheckedChange = { checked ->
                                    viewModel.setBiometricUnlock(checked)
                                    if (checked) {
                                        Toast.makeText(
                                            context,
                                            "Fingerprint unlock enabled. Your PIN still works.",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color(0xFF00251B),
                                    checkedTrackColor = Mint,
                                    uncheckedThumbColor = TextSecondary,
                                    uncheckedTrackColor = SurfaceHigh
                                )
                            )
                        }
                    }
                }

                item {
                    SectionHeader(
                        title = "Protected apps",
                        actionLabel = "${lockedApps.size} selected"
                    )
                }

                item {
                    OutlinedTextField(
                        value = search,
                        onValueChange = { search = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        placeholder = { Text("Search apps to protect", color = TextSecondary) },
                        leadingIcon = {
                            Icon(Icons.Rounded.Search, contentDescription = null, tint = TextSecondary)
                        },
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = Surface,
                            unfocusedContainerColor = Surface,
                            focusedBorderColor = Mint.copy(alpha = 0.6f),
                            unfocusedBorderColor = Border,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                            cursorColor = Mint
                        )
                    )
                }

                if (apps.isEmpty()) {
                    item {
                        GlassCard {
                            Text(
                                text = "No apps match this search.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }
                } else {
                    items(apps, key = { it.packageName }) { app ->
                        AppLockRow(
                            app = app,
                            checked = lockedApps.contains(app.packageName),
                            onCheckedChange = { viewModel.toggleAppLocked(app.packageName, it) }
                        )
                    }
                }

                item {
                    GlassCard {
                        Text(
                            text = "Change or remove PIN",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Confirm your device screen lock to remove the current PIN. You can then create a new one.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                        Spacer(Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = { resetPin() },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Danger)
                        ) {
                            Text("Reset PIN with device lock")
                        }
                    }
                }

                item { HowItWorksCard() }
            }
        }
    }
}

@Composable
private fun LockStatusCard(
    enabled: Boolean,
    lockedCount: Int,
    onToggle: (Boolean) -> Unit
) {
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
                    Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = if (enabled) Mint else TextSecondary,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Protection ${if (enabled) "on" else "off"}",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary
                )
                Text(
                    text = if (enabled) {
                        "Watching $lockedCount app${if (lockedCount == 1) "" else "s"}."
                    } else {
                        "Turn on to start guarding your apps."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
            Switch(
                checked = enabled,
                onCheckedChange = onToggle,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color(0xFF00251B),
                    checkedTrackColor = Mint,
                    uncheckedThumbColor = TextSecondary,
                    uncheckedTrackColor = SurfaceHigh
                )
            )
        }
    }
}

@Composable
private fun RequirementsCard(
    usageGranted: Boolean,
    overlayGranted: Boolean,
    notificationsGranted: Boolean,
    batteryGranted: Boolean,
    onUsage: () -> Unit,
    onOverlay: () -> Unit,
    onNotifications: () -> Unit,
    onBattery: () -> Unit
) {
    GlassCard(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)) {
        Text(
            text = "Requirements",
            style = MaterialTheme.typography.titleMedium,
            color = TextPrimary,
            modifier = Modifier.padding(top = 8.dp, bottom = 2.dp)
        )
        RequirementRow(
            title = "Usage access",
            description = "Lets Aegis see which app is in front.",
            granted = usageGranted,
            onGrant = onUsage
        )
        RequirementRow(
            title = "Display over other apps",
            description = "Lets the PIN screen appear above a locked app.",
            granted = overlayGranted,
            onGrant = onOverlay
        )
        RequirementRow(
            title = "Notifications",
            description = "Shows the ongoing app-lock notification.",
            granted = notificationsGranted,
            onGrant = onNotifications
        )
        RequirementRow(
            title = "Ignore battery optimization",
            description = "Helps the watcher survive in the background.",
            granted = batteryGranted,
            onGrant = onBattery
        )
    }
}

@Composable
private fun RequirementRow(
    title: String,
    description: String,
    granted: Boolean,
    onGrant: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = !granted, onClick = onGrant)
            .padding(vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(if (granted) Mint else Amber)
        )
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            Text(text = description, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        }
        StatusPill(
            text = if (granted) "Granted" else "Grant",
            color = if (granted) Mint else Amber
        )
    }
}

@Composable
private fun AppLockRow(
    app: AppRiskInfo,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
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
                text = "Exposure ${app.riskScore}/100",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color(0xFF00251B),
                checkedTrackColor = Mint,
                uncheckedThumbColor = TextSecondary,
                uncheckedTrackColor = SurfaceHigh
            )
        )
    }
}

@Composable
private fun PinSetupCard(onSave: (String) -> Unit) {
    var stage by remember { mutableIntStateOf(0) }
    var firstPin by remember { mutableStateOf("") }
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    GlassCard {
        Text(
            text = if (stage == 0) "Create a 4-digit PIN" else "Confirm your PIN",
            style = MaterialTheme.typography.titleLarge,
            color = TextPrimary
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = "You will enter it every time you open a protected app.",
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary
        )
        Spacer(Modifier.height(18.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
            PinDots(count = pin.length, error = error != null)
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = error ?: " ",
            style = MaterialTheme.typography.bodySmall,
            color = Danger,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(6.dp))
        LockKeypad(
            onDigit = {
                if (pin.length < 4) {
                    pin += it
                    error = null
                }
            },
            onBackspace = { pin = pin.dropLast(1) }
        )
        Spacer(Modifier.height(14.dp))
        Button(
            onClick = {
                if (pin.length != 4) {
                    error = "Enter all 4 digits."
                } else if (stage == 0) {
                    firstPin = pin
                    pin = ""
                    stage = 1
                    error = null
                } else if (pin == firstPin) {
                    onSave(pin)
                    pin = ""
                    firstPin = ""
                    stage = 0
                } else {
                    error = "PINs did not match. Start again."
                    pin = ""
                    firstPin = ""
                    stage = 0
                }
            },
            modifier = Modifier.fillMaxWidth(),
            enabled = pin.length == 4,
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Mint,
                contentColor = Color(0xFF00251B)
            )
        ) {
            Text(if (stage == 0) "Continue" else "Save PIN")
        }
    }
}

@Composable
private fun LockKeypad(
    onDigit: (String) -> Unit,
    onBackspace: () -> Unit
) {
    val rows = listOf(
        listOf("1", "2", "3"),
        listOf("4", "5", "6"),
        listOf("7", "8", "9"),
        listOf("", "0", "⌫")
    )
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        rows.forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                row.forEach { key ->
                    Box(
                        modifier = Modifier
                            .size(62.dp)
                            .clip(CircleShape)
                            .background(if (key.isEmpty()) Color.Transparent else SurfaceHigh)
                            .clickable(enabled = key.isNotEmpty()) {
                                if (key == "⌫") onBackspace() else onDigit(key)
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = key,
                            fontSize = if (key == "⌫") 19.sp else 22.sp,
                            fontWeight = FontWeight.Medium,
                            color = TextPrimary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HowItWorksCard() {
    GlassCard {
        Text(
            text = "How app lock works",
            style = MaterialTheme.typography.titleMedium,
            color = TextPrimary
        )
        Spacer(Modifier.height(8.dp))
        listOf(
            "Android usage access tells Aegis which app just opened.",
            "A PIN screen appears on top when a protected app launches.",
            "Your PIN is stored as a salted PBKDF2 hash, never in plain text.",
            "If you forget it, your device screen lock can reset it.",
            "No app list or PIN ever leaves this phone."
        ).forEach { line ->
            Row(verticalAlignment = Alignment.Top) {
                Text("•", color = Mint, style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.width(8.dp))
                Text(line, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }
            Spacer(Modifier.height(4.dp))
        }
    }
}

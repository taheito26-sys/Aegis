package com.taha.aegis.ui.screens

import android.Manifest
import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BatteryAlert
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.taha.aegis.automation.AutomationStore
import com.taha.aegis.automation.KeepOnlineService
import com.taha.aegis.automation.ScheduledApp
import com.taha.aegis.automation.formatClockTime
import com.taha.aegis.automation.formatCountdown
import com.taha.aegis.automation.formatInterval
import com.taha.aegis.data.Permissions
import com.taha.aegis.dev.DeveloperMode
import com.taha.aegis.ui.AegisViewModel
import com.taha.aegis.ui.components.AegisBackground
import com.taha.aegis.ui.components.AppIcon
import com.taha.aegis.ui.components.BackHeader
import com.taha.aegis.ui.components.GlassCard
import com.taha.aegis.ui.components.SectionHeader
import com.taha.aegis.ui.components.StatusPill
import com.taha.aegis.ui.theme.Amber
import com.taha.aegis.ui.theme.Blue
import com.taha.aegis.ui.theme.Danger
import com.taha.aegis.ui.theme.Mint
import com.taha.aegis.ui.theme.TextPrimary
import com.taha.aegis.ui.theme.TextSecondary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

@Composable
fun KeepOnlineScreen(
    viewModel: AegisViewModel,
    onBack: () -> Unit,
    onAddApp: () -> Unit
) {
    val context = LocalContext.current
    val tick by viewModel.systemVersion.collectAsStateWithLifecycle()
    val store = remember { AutomationStore(context) }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.refreshSystemState()
    }

    val overlayGranted = remember(tick) { Settings.canDrawOverlays(context) }
    val notificationsGranted = remember(tick) { Permissions.notificationsEnabled(context) }
    val batteryGranted = remember(tick) { Permissions.ignoringBatteryOptimizations(context) }
    val keyguard = remember { context.getSystemService(KeyguardManager::class.java) }
    val deviceSecure = remember(tick) { keyguard?.isDeviceSecure == true }
    val canWriteSettings = remember(tick) { DeveloperMode.canWrite(context) }
    var stayAwake by remember(tick) { mutableStateOf(DeveloperMode.isStayAwake(context)) }

    var version by remember { mutableIntStateOf(0) }
    val snapshot by produceState(store.snapshot(), version) {
        while (true) {
            value = store.snapshot()
            delay(1_000)
        }
    }
    val now by produceState(System.currentTimeMillis()) {
        while (true) {
            value = System.currentTimeMillis()
            delay(1_000)
        }
    }

    var customFor by remember { mutableStateOf<ScheduledApp?>(null) }
    var removeFor by remember { mutableStateOf<ScheduledApp?>(null) }

    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted) {
            Toast.makeText(
                context,
                "Without notifications the timer still runs, but its status is hidden.",
                Toast.LENGTH_LONG
            ).show()
        }
        viewModel.refreshSystemState()
    }

    fun openSettings(intent: Intent) {
        runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            .onFailure {
                Toast.makeText(context, "This screen is not available on this phone.", Toast.LENGTH_LONG).show()
            }
    }

    fun toggleRunning(on: Boolean) {
        if (on) {
            if (snapshot.apps.isEmpty()) {
                Toast.makeText(context, "Add an app first.", Toast.LENGTH_SHORT).show()
                return
            }
            if (!Settings.canDrawOverlays(context)) {
                Toast.makeText(
                    context,
                    "Allow display over other apps first — Android blocks background launches without it.",
                    Toast.LENGTH_LONG
                ).show()
                openSettings(
                    Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:${context.packageName}")
                    )
                )
                return
            }
            store.running = true
            runCatching { KeepOnlineService.start(context) }
                .onFailure {
                    store.running = false
                    Toast.makeText(context, "The system refused to start the service.", Toast.LENGTH_LONG).show()
                }
        } else {
            store.running = false
            KeepOnlineService.stop(context)
        }
        version++
    }

    fun openNow(app: ScheduledApp) {
        val intent = context.packageManager.getLaunchIntentForPackage(app.packageName)
        if (intent == null) {
            Toast.makeText(context, "${app.label} is not installed or is disabled.", Toast.LENGTH_LONG).show()
            return
        }
        runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            .onSuccess { store.noteManualOpen(app.packageName) }
        version++
    }

    AegisBackground {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(top = 10.dp, bottom = 28.dp)
        ) {
            item { BackHeader(title = "Keep online", onBack = onBack) }

            item {
                Text(
                    text = "Aegis re-opens chosen apps on a timer, so apps that treat a recent launch as activity (Binance P2P, marketplace chats) keep showing you as online.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }

            item {
                GlassCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (snapshot.running) Mint.copy(alpha = 0.12f) else Amber.copy(alpha = 0.12f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Rounded.Schedule,
                                contentDescription = null,
                                tint = if (snapshot.running) Mint else Amber,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Schedule", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Text(
                                text = if (snapshot.running) {
                                    val enabled = snapshot.apps.filter { it.enabled }
                                    val soonest = enabled.minOfOrNull { it.nextAtEpoch } ?: 0L
                                    "Running · ${formatCountdown(soonest, now)}"
                                } else {
                                    "Off — nothing is opened"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (snapshot.running) Mint else TextSecondary
                            )
                        }
                        Switch(
                            checked = snapshot.running,
                            onCheckedChange = { toggleRunning(it) },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color(0xFF00251B),
                                checkedTrackColor = Mint,
                                uncheckedThumbColor = TextSecondary,
                                uncheckedTrackColor = MaterialTheme.colorScheme.surfaceVariant
                            )
                        )
                    }
                }
            }

            if (!overlayGranted || !notificationsGranted || !batteryGranted) {
                item {
                    GlassCard {
                        Text(
                            "One-time grants",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                        if (!overlayGranted) {
                            Spacer(Modifier.padding(top = 6.dp))
                            PermissionRow(
                                icon = Icons.Rounded.Layers,
                                title = "Display over other apps",
                                subtitle = "Required to bring an app to the front from the background.",
                                action = "Grant"
                            ) {
                                openSettings(
                                    Intent(
                                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                        Uri.parse("package:${context.packageName}")
                                    )
                                )
                            }
                        }
                        if (!notificationsGranted) {
                            Spacer(Modifier.padding(top = 6.dp))
                            PermissionRow(
                                icon = Icons.Rounded.Notifications,
                                title = "Notifications",
                                subtitle = "Shows the live timer status in the shade.",
                                action = "Grant"
                            ) {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    openSettings(
                                        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                    )
                                }
                            }
                        }
                        if (!batteryGranted) {
                            Spacer(Modifier.padding(top = 6.dp))
                            PermissionRow(
                                icon = Icons.Rounded.BatteryAlert,
                                title = "Unrestricted battery",
                                subtitle = "Keeps the timer on time while the phone sleeps.",
                                action = "Allow"
                            ) {
                                openSettings(
                                    Intent(
                                        Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                                        Uri.parse("package:${context.packageName}")
                                    )
                                )
                            }
                        }
                    }
                }
            }

            item { SectionHeader("Scheduled apps", actionLabel = "Add", onAction = onAddApp) }

            if (snapshot.apps.isEmpty()) {
                item {
                    GlassCard {
                        Text(
                            "No apps yet. Add Binance and choose how often Aegis should open it.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                        Spacer(Modifier.padding(top = 10.dp))
                        Button(
                            onClick = onAddApp,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Mint,
                                contentColor = Color(0xFF00251B)
                            )
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Add app")
                        }
                    }
                }
            }

            items(snapshot.apps, key = { it.packageName }) { app ->
                ScheduledAppCard(
                    app = app,
                    now = now,
                    onToggle = {
                        store.setEnabled(app.packageName, it)
                        version++
                    },
                    onInterval = { minutes ->
                        store.setInterval(app.packageName, minutes)
                        version++
                    },
                    onCustom = { customFor = app },
                    onOpenNow = { openNow(app) },
                    onRemove = { removeFor = app }
                )
            }

            item {
                GlassCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Blue.copy(alpha = 0.10f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Rounded.LightMode,
                                contentDescription = null,
                                tint = Blue,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Wake screen", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Text(
                                text = "Turn the display on right before each open. Needed when the phone sits locked.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                        Switch(
                            checked = snapshot.wakeScreen,
                            onCheckedChange = {
                                store.wakeScreen = it
                                version++
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color(0xFF00251B),
                                checkedTrackColor = Mint,
                                uncheckedThumbColor = TextSecondary,
                                uncheckedTrackColor = MaterialTheme.colorScheme.surfaceVariant
                            )
                        )
                    }
                }
            }

            item {
                GlassCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Mint.copy(alpha = 0.10f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Rounded.LockOpen,
                                contentDescription = null,
                                tint = Mint,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Unlock screen", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Text(
                                text = "Wake the phone and ask Android to dismiss the keyguard before each open.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                        Switch(
                            checked = snapshot.unlockScreen,
                            onCheckedChange = {
                                store.unlockScreen = it
                                version++
                                if (it && deviceSecure) {
                                    Toast.makeText(
                                        context,
                                        "This phone has a secure lock. Each scheduled open will show the lock screen.",
                                        Toast.LENGTH_LONG
                                    ).show()
                                }
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color(0xFF00251B),
                                checkedTrackColor = Mint,
                                uncheckedThumbColor = TextSecondary,
                                uncheckedTrackColor = MaterialTheme.colorScheme.surfaceVariant
                            )
                        )
                    }
                    Spacer(Modifier.padding(top = 8.dp))
                    Text(
                        text = if (deviceSecure) {
                            "A PIN, pattern or password protects this phone, and Android does not let any app dismiss it. With this on, every scheduled open brings up the lock screen; unlock once and the app is already waiting in front. For a hands-free result, add Smart Lock (trusted place, device or on-body detection) so the phone unlocks itself, or keep it charging with Stay awake."
                        } else {
                            "No secure lock is set, so Aegis can dismiss the swipe keyguard and open the app directly."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (deviceSecure) Amber else Mint
                    )
                    Spacer(Modifier.padding(top = 6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(
                            onClick = { openSettings(Intent(Settings.ACTION_SECURITY_SETTINGS)) }
                        ) {
                            Text("Smart Lock / lock screen", color = Mint)
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.BatteryChargingFull,
                            contentDescription = null,
                            tint = Blue,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "Stay awake while charging",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextPrimary
                            )
                            Text(
                                text = if (canWriteSettings) {
                                    "Keeps the screen on whenever the charger is connected, so no keyguard appears."
                                } else {
                                    "Needs the secure-settings grant (Developer mode screen)."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                        Switch(
                            checked = stayAwake,
                            enabled = canWriteSettings,
                            onCheckedChange = { on ->
                                if (DeveloperMode.setStayAwake(context, on)) {
                                    stayAwake = on
                                } else {
                                    Toast.makeText(context, "Android refused the change.", Toast.LENGTH_SHORT).show()
                                }
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color(0xFF00251B),
                                checkedTrackColor = Mint,
                                uncheckedThumbColor = TextSecondary,
                                uncheckedTrackColor = MaterialTheme.colorScheme.surfaceVariant
                            )
                        )
                    }
                }
            }

            item {
                Text(
                    text = "The timer holds a partial wake lock while it runs, so expect a small battery cost. Aegis never types or taps inside other apps — it only brings them to the front.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Amber
                )
            }
        }
    }

    customFor?.let { app ->
        CustomIntervalDialog(
            app = app,
            onDismiss = { customFor = null },
            onConfirm = { minutes ->
                store.setInterval(app.packageName, minutes)
                version++
                customFor = null
            }
        )
    }

    removeFor?.let { app ->
        AlertDialog(
            onDismissRequest = { removeFor = null },
            title = { Text("Remove ${app.label}?") },
            text = { Text("It stays installed; Aegis just stops opening it.") },
            confirmButton = {
                TextButton(onClick = {
                    store.remove(app.packageName)
                    version++
                    removeFor = null
                }) {
                    Text("Remove", color = Danger)
                }
            },
            dismissButton = {
                TextButton(onClick = { removeFor = null }) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        )
    }
}

@Composable
private fun PermissionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    action: String,
    onAction: () -> Unit
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = Amber, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        }
        TextButton(onClick = onAction) {
            Text(action, color = Mint)
        }
    }
}

@Composable
private fun ScheduledAppCard(
    app: ScheduledApp,
    now: Long,
    onToggle: (Boolean) -> Unit,
    onInterval: (Int) -> Unit,
    onCustom: () -> Unit,
    onOpenNow: () -> Unit,
    onRemove: () -> Unit
) {
    val isPreset = app.intervalMinutes in AutomationStore.PRESETS
    GlassCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AppIcon(packageName = app.packageName, label = app.label, size = 44.dp)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = app.label,
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (app.enabled) "Every ${formatInterval(app.intervalMinutes)}" else "Paused",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (app.enabled) TextSecondary else Amber
                )
            }
            StatusPill(
                text = if (app.lastResult == "missing") "Missing" else if (app.enabled) "On" else "Off",
                color = when {
                    app.lastResult == "missing" -> Danger
                    app.enabled -> Mint
                    else -> TextSecondary
                }
            )
            Spacer(Modifier.width(4.dp))
            Switch(
                checked = app.enabled,
                onCheckedChange = onToggle,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color(0xFF00251B),
                    checkedTrackColor = Mint,
                    uncheckedThumbColor = TextSecondary,
                    uncheckedTrackColor = MaterialTheme.colorScheme.surfaceVariant
                )
            )
        }

        Row(
            modifier = Modifier
                .padding(top = 10.dp)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            AutomationStore.PRESETS.forEach { preset ->
                FilterChip(
                    selected = app.intervalMinutes == preset,
                    onClick = { onInterval(preset) },
                    label = { Text(formatInterval(preset), style = MaterialTheme.typography.labelSmall) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = Mint.copy(alpha = 0.18f),
                        selectedLabelColor = Mint,
                        labelColor = TextSecondary
                    )
                )
            }
            FilterChip(
                selected = !isPreset,
                onClick = onCustom,
                label = {
                    Text(
                        text = if (isPreset) "Custom…" else formatInterval(app.intervalMinutes),
                        style = MaterialTheme.typography.labelSmall
                    )
                },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = Mint.copy(alpha = 0.18f),
                    selectedLabelColor = Mint,
                    labelColor = TextSecondary
                )
            )
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = buildString {
                    append("Last opened ")
                    append(formatClockTime(app.lastOpenedAt))
                    if (app.enabled) {
                        append(" · ")
                        append(formatCountdown(app.nextAtEpoch, now))
                    }
                },
                style = MaterialTheme.typography.bodySmall,
                color = if (app.lastResult == "missing") Danger else TextSecondary,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = onOpenNow) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Open now", color = Mint, style = MaterialTheme.typography.bodySmall)
            }
            IconButton(onClick = onRemove) {
                Icon(
                    Icons.Rounded.DeleteOutline,
                    contentDescription = "Remove",
                    tint = TextSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun CustomIntervalDialog(
    app: ScheduledApp,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit
) {
    var text by remember { mutableStateOf(app.intervalMinutes.toString()) }
    val minutes = text.toIntOrNull()
    val valid = minutes != null && minutes in 1..10080
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Custom interval") },
        text = {
            Column {
                Text(
                    "How often should Aegis open ${app.label}?",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                Spacer(Modifier.padding(top = 8.dp))
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it.filter(Char::isDigit).take(5) },
                    label = { Text("Minutes") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    isError = text.isNotEmpty() && !valid
                )
                Text(
                    text = "1 to 10080 minutes (one week).",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { if (valid) onConfirm(minutes!!) },
                enabled = valid
            ) {
                Text("Set", color = if (valid) Mint else TextSecondary)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = TextSecondary)
            }
        }
    )
}

@Composable
fun KeepOnlinePickerScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val store = remember { AutomationStore(context) }
    var search by remember { mutableStateOf("") }

    val apps by produceState(emptyList<LaunchableApp>()) {
        value = withContext(Dispatchers.IO) { loadLaunchableApps(context) }
    }
    val scheduled = store.load().map { it.packageName }.toSet()
    val filtered = remember(apps, search, scheduled) {
        apps.filter {
            search.isBlank() ||
                it.label.contains(search, ignoreCase = true) ||
                it.packageName.contains(search, ignoreCase = true)
        }
    }

    AegisBackground {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(top = 10.dp, bottom = 28.dp)
        ) {
            item { BackHeader(title = "Add app", onBack = onBack) }
            item {
                Text(
                    text = "Pick any app with a launcher icon. It joins the schedule with a 10-minute timer; you can change it on the Keep online screen.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
            item {
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("Search apps", color = TextSecondary) },
                    leadingIcon = {
                        Icon(Icons.Rounded.Search, contentDescription = null, tint = TextSecondary)
                    },
                    singleLine = true
                )
            }
            items(filtered, key = { it.packageName }) { app ->
                val added = app.packageName in scheduled
                GlassCard(
                    onClick = {
                        if (added) {
                            Toast.makeText(context, "${app.label} is already scheduled.", Toast.LENGTH_SHORT).show()
                        } else {
                            store.add(app.packageName, app.label)
                            Toast.makeText(
                                context,
                                "${app.label} added · every 10 min",
                                Toast.LENGTH_SHORT
                            ).show()
                            onBack()
                        }
                    },
                    contentPadding = PaddingValues(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        AppIcon(packageName = app.packageName, label = app.label, size = 40.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = app.label,
                                style = MaterialTheme.typography.bodyLarge,
                                color = TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = app.packageName,
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (added) {
                            StatusPill("Added", Mint)
                        } else {
                            Icon(
                                Icons.Rounded.Add,
                                contentDescription = "Add",
                                tint = Mint,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

private data class LaunchableApp(val packageName: String, val label: String)

private fun loadLaunchableApps(context: Context): List<LaunchableApp> {
    val pm = context.packageManager
    val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    @Suppress("DEPRECATION")
    val resolved = pm.queryIntentActivities(launcher, 0)
    return resolved.asSequence()
        .map { it.activityInfo.applicationInfo }
        .filter { it.packageName != context.packageName }
        .distinctBy { it.packageName }
        .map {
            LaunchableApp(
                packageName = it.packageName,
                label = runCatching { pm.getApplicationLabel(it).toString() }
                    .getOrDefault(it.packageName)
            )
        }
        .sortedBy { it.label.lowercase() }
        .toList()
}

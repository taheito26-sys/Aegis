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
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.VpnKey
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.taha.aegis.BuildConfig
import com.taha.aegis.data.BackupManager
import com.taha.aegis.data.Permissions
import com.taha.aegis.data.Prefs
import com.taha.aegis.data.ScanHistoryStore
import com.taha.aegis.ui.AegisViewModel
import com.taha.aegis.ui.components.AegisBackground
import com.taha.aegis.ui.components.BackHeader
import com.taha.aegis.ui.components.GlassCard
import com.taha.aegis.ui.components.StatusPill
import com.taha.aegis.ui.theme.Border
import com.taha.aegis.ui.theme.Danger
import com.taha.aegis.ui.theme.Mint
import com.taha.aegis.ui.theme.SurfaceHigh
import com.taha.aegis.ui.theme.TextPrimary
import com.taha.aegis.ui.theme.TextSecondary
import com.taha.aegis.util.startActivitySafely
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ProtectionScreen(
    viewModel: AegisViewModel,
    onBack: () -> Unit,
    onNavigate: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val tick by viewModel.systemVersion.collectAsStateWithLifecycle()
    val prefs = remember { Prefs(context) }

    var scheduled by remember(tick) { mutableStateOf(viewModel.scheduledScansEnabled()) }
    var smsEnabled by remember(tick) { mutableStateOf(viewModel.smsCommandsEnabled()) }
    var guardEnabled by remember(tick) { mutableStateOf(viewModel.notificationGuardEnabled()) }
    var firewallEnabled by remember(tick) { mutableStateOf(viewModel.firewallEnabled()) }
    var historyCount by remember(tick) { mutableStateOf(ScanHistoryStore(context).load().size) }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        guardEnabled = viewModel.notificationGuardEnabled()
        viewModel.refreshSystemState()
    }

    val notificationGranted = remember(tick) { Permissions.notificationsEnabled(context) }
    val smsGranted = remember(tick) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECEIVE_SMS) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.SEND_SMS) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED
    }
    val notificationAccess = remember(tick) { hasNotificationAccess(context) }

    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    val smsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        val allGranted = result.values.all { it }
        if (allGranted) {
            viewModel.setSmsCommandsEnabled(true)
            smsEnabled = true
            Toast.makeText(context, "SMS commands enabled.", Toast.LENGTH_SHORT).show()
        } else {
            viewModel.setSmsCommandsEnabled(false)
            smsEnabled = false
            Toast.makeText(
                context,
                "Both SMS permissions are required for remote commands.",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    var passphraseMode by remember { mutableStateOf<String?>(null) }
    var pendingUri by remember { mutableStateOf<Uri?>(null) }
    var passphrase by remember { mutableStateOf("") }

    val createBackup = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        if (uri != null) {
            pendingUri = uri
            passphrase = ""
            passphraseMode = "export"
        }
    }
    val openBackup = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            pendingUri = uri
            passphrase = ""
            passphraseMode = "import"
        }
    }

    AegisBackground {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, top = 14.dp, end = 20.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                BackHeader(title = "Protection & automation", onBack = onBack)
            }

            item {
                ToggleCard(
                    icon = Icons.Rounded.Schedule,
                    title = "Daily background scan",
                    subtitle = "Checks your score once a day and notifies you when it drops.",
                    checked = scheduled,
                    onCheckedChange = { checked ->
                        scheduled = checked
                        viewModel.setScheduledScans(checked)
                        if (checked && !notificationGranted && Build.VERSION.SDK_INT >= 33) {
                            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    }
                )
            }

            if (BuildConfig.PERSONAL_BUILD) {
                item {
                    ToggleCard(
                        icon = Icons.Rounded.Sms,
                        title = "Remote SMS commands",
                        subtitle = if (smsGranted) {
                            "AEGIS LOCK / RING / LOCATE / STATUS followed by your PIN."
                        } else {
                            "Grant SMS permissions to control a lost phone by text."
                        },
                        checked = smsEnabled,
                        onCheckedChange = { checked ->
                            if (checked) {
                                smsLauncher.launch(
                                    arrayOf(Manifest.permission.RECEIVE_SMS, Manifest.permission.SEND_SMS)
                                )
                            } else {
                                viewModel.setSmsCommandsEnabled(false)
                                smsEnabled = false
                            }
                        }
                    )
                }
                if (smsEnabled) {
                    item { SmsHelpCard() }
                }
            }

            item {
                ToggleCard(
                    icon = Icons.Rounded.NotificationsActive,
                    title = "Notification link guard",
                    subtitle = if (notificationAccess) {
                        "Warns you when a notification contains a suspicious link."
                    } else {
                        "Needs notification access to read link text."
                    },
                    checked = guardEnabled,
                    onCheckedChange = { checked ->
                        guardEnabled = checked
                        viewModel.setNotificationGuard(checked)
                        if (checked && !notificationAccess) {
                            context.startActivitySafely(
                                Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        }
                    }
                )
            }
            if (!notificationAccess) {
                item {
                    TextButton(
                        onClick = {
                            context.startActivitySafely(
                                Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        }
                    ) {
                        Text("Open notification access settings", color = Mint)
                    }
                }
            }

            item {
                GlassCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.VpnKey, contentDescription = null, tint = Mint, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Per-app internet firewall", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Text(
                                "Cut network access for chosen apps using a local VPN.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                        StatusPill(
                            text = if (firewallEnabled) "On" else "Off",
                            color = if (firewallEnabled) Mint else TextSecondary
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = { onNavigate("firewall") },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = SurfaceHigh, contentColor = TextPrimary)
                    ) {
                        Text("Choose blocked apps")
                    }
                }
            }

            item {
                GlassCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Backup, contentDescription = null, tint = Mint, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Encrypted backup", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Text(
                                "Settings and history, sealed with your passphrase. The PIN is never exported.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = {
                                val stamp = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date())
                                createBackup.launch("aegis-backup-$stamp.aegis")
                            },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Mint, contentColor = Color(0xFF00251B))
                        ) {
                            Text("Export")
                        }
                        OutlinedButton(
                            onClick = { openBackup.launch(arrayOf("*/*")) },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Mint)
                        ) {
                            Text("Restore")
                        }
                    }
                }
            }

            item {
                GlassCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Scan history", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Text(
                                "$historyCount local scan record(s).",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                        TextButton(
                            onClick = {
                                ScanHistoryStore(context).clear()
                                historyCount = 0
                                viewModel.refreshSystemState()
                                Toast.makeText(context, "History cleared.", Toast.LENGTH_SHORT).show()
                            }
                        ) {
                            Text("Clear", color = Danger)
                        }
                    }
                }
            }

            item {
                GlassCard {
                    Text(
                        text = "These tools are powerful. SMS commands can be spoofed by someone who knows your PIN; the link guard is a heuristic, not a malware scanner; the firewall drops packets for the apps you choose and uses Android's single VPN slot.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }
        }
    }

    val mode = passphraseMode
    if (mode != null) {
        val exporting = mode == "export"
        AlertDialog(
            onDismissRequest = { passphraseMode = null },
            title = { Text(if (exporting) "Encrypt backup" else "Unlock backup") },
            text = {
                Column {
                    Text(
                        if (exporting) {
                            "Choose a passphrase of at least 6 characters. Without it the backup cannot be opened."
                        } else {
                            "Enter the passphrase used when this backup was created."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = passphrase,
                        onValueChange = { passphrase = it },
                        singleLine = true,
                        label = { Text("Passphrase") },
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Mint,
                            unfocusedBorderColor = Border,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                            cursorColor = Mint
                        )
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = passphrase.length >= 6 && pendingUri != null,
                    onClick = {
                        val uri = pendingUri ?: return@TextButton
                        val phrase = passphrase
                        passphraseMode = null
                        scope.launch {
                            val result = withContext(Dispatchers.IO) {
                                runCatching {
                                    if (exporting) {
                                        BackupManager.export(context, uri, phrase)
                                        "Backup written."
                                    } else {
                                        val records = BackupManager.import(context, uri, phrase)
                                        "Backup restored ($records scan records)."
                                    }
                                }
                            }
                            result.onSuccess { message ->
                                Toast.makeText(context, message, Toast.LENGTH_LONG).show()
                                viewModel.refreshSystemState()
                                historyCount = ScanHistoryStore(context).load().size
                                scheduled = viewModel.scheduledScansEnabled()
                                smsEnabled = viewModel.smsCommandsEnabled()
                                guardEnabled = viewModel.notificationGuardEnabled()
                            }.onFailure { error ->
                                Toast.makeText(
                                    context,
                                    "Could not ${if (exporting) "write" else "open"} backup: ${error.message}",
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                        }
                    }
                ) {
                    Text(if (exporting) "Export" else "Restore", color = Mint)
                }
            },
            dismissButton = {
                TextButton(onClick = { passphraseMode = null }) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        )
    }
}

private fun hasNotificationAccess(context: android.content.Context): Boolean {
    val enabled = Settings.Secure.getString(
        context.contentResolver,
        "enabled_notification_listeners"
    ).orEmpty()
    return enabled.split(':').any { it.contains(context.packageName) }
}

@Composable
private fun ToggleCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    GlassCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background((if (checked) Mint else TextSecondary).copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    icon,
                    contentDescription = null,
                    tint = if (checked) Mint else TextSecondary,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(text = title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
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
}

@Composable
private fun SmsHelpCard() {
    GlassCard {
        Text("Commands", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
        Spacer(Modifier.height(6.dp))
        listOf(
            "AEGIS LOCK 1234 — lock the screen now (device admin required).",
            "AEGIS RING 1234 — ring at full volume for 60 seconds.",
            "AEGIS LOCATE 1234 — reply with a Google Maps link.",
            "AEGIS STATUS 1234 — reply with the last score and issue count."
        ).forEach { line ->
            Row(verticalAlignment = Alignment.Top) {
                Text("•", color = Mint, style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.width(8.dp))
                Text(line, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }
            Spacer(Modifier.height(4.dp))
        }
        Spacer(Modifier.height(6.dp))
        Text(
            "Replace 1234 with your app-lock PIN. Wrong PINs are ignored and answered once.",
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary
        )
    }
}

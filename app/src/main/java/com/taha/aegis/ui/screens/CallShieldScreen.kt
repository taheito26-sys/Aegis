package com.taha.aegis.ui.screens

import android.Manifest
import android.app.role.RoleManager
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.CallLog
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CallMissed
import androidx.compose.material.icons.rounded.PhoneCallback
import androidx.compose.material.icons.rounded.PhoneForwarded
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.taha.aegis.calls.CallEntry
import com.taha.aegis.calls.CallLogRepository
import com.taha.aegis.data.Prefs
import com.taha.aegis.ui.components.AegisBackground
import com.taha.aegis.ui.components.BackHeader
import com.taha.aegis.ui.components.GlassCard
import com.taha.aegis.ui.components.SectionHeader
import com.taha.aegis.ui.components.StatusPill
import com.taha.aegis.ui.theme.Amber
import com.taha.aegis.ui.theme.Blue
import com.taha.aegis.ui.theme.Danger
import com.taha.aegis.ui.theme.Mint
import com.taha.aegis.ui.theme.SurfaceHigh
import com.taha.aegis.ui.theme.TextPrimary
import com.taha.aegis.ui.theme.TextSecondary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun CallShieldScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { Prefs(context) }
    val roleManager = remember { context.getSystemService(RoleManager::class.java) }
    var hasRole by remember {
        mutableStateOf(roleManager?.isRoleHeld(RoleManager.ROLE_CALL_SCREENING) == true)
    }
    var shield by remember { mutableStateOf(prefs.callShieldEnabled) }
    var blockHidden by remember { mutableStateOf(prefs.blockHiddenCalls) }
    var blockNonContacts by remember { mutableStateOf(prefs.blockNonContacts) }
    var blacklist by remember { mutableStateOf(prefs.callBlacklist) }
    var newNumber by remember { mutableStateOf("") }
    var calls by remember { mutableStateOf<List<CallEntry>>(emptyList()) }
    var refresh by remember { mutableIntStateOf(0) }
    var hasCallLog by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALL_LOG) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val roleLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        hasRole = roleManager?.isRoleHeld(RoleManager.ROLE_CALL_SCREENING) == true
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        hasCallLog = result[Manifest.permission.READ_CALL_LOG] == true || hasCallLog
        refresh++
    }

    LaunchedEffect(refresh) {
        calls = withContext(Dispatchers.IO) { CallLogRepository(context).recent(40) }
    }

    AegisBackground {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(top = 10.dp, bottom = 28.dp)
        ) {
            item { BackHeader(title = "Call shield", onBack = onBack) }

            item {
                GlassCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (shield) Mint.copy(alpha = 0.12f) else SurfaceHigh),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Shield, contentDescription = null, tint = if (shield) Mint else TextSecondary, modifier = Modifier.size(24.dp))
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Call screening", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Text(
                                text = if (hasRole) "Aegis can reject calls for you." else "Needs the Call screening role.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                        StatusPill(
                            text = if (hasRole) "Granted" else "Grant",
                            color = if (hasRole) Mint else Amber
                        )
                    }
                    if (!hasRole) {
                        Spacer(Modifier.padding(top = 8.dp))
                        Button(
                            onClick = {
                                val intent = roleManager?.createRequestRoleIntent(RoleManager.ROLE_CALL_SCREENING)
                                if (intent != null) runCatching { roleLauncher.launch(intent) }
                            },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Amber, contentColor = Color(0xFF2B1B00))
                        ) {
                            Text("Grant Call screening role")
                        }
                    }
                }
            }

            item {
                ToggleCard(
                    title = "Block hidden numbers",
                    subtitle = "Callers who withhold their number are rejected.",
                    checked = blockHidden
                ) {
                    blockHidden = it
                    prefs.blockHiddenCalls = it
                }
            }
            item {
                ToggleCard(
                    title = "Block everyone not in contacts",
                    subtitle = "Aggressive: only saved contacts get through.",
                    checked = blockNonContacts
                ) {
                    blockNonContacts = it
                    prefs.blockNonContacts = it
                }
            }
            item {
                ToggleCard(
                    title = "Shield active",
                    subtitle = "The rules above are applied to incoming calls.",
                    checked = shield
                ) {
                    shield = it
                    prefs.callShieldEnabled = it
                }
            }

            item { SectionHeader("Blocked numbers") }
            item {
                GlassCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = newNumber,
                            onValueChange = { newNumber = it },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            placeholder = { Text("+974 …") },
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = Mint,
                                unfocusedBorderColor = SurfaceHigh,
                                focusedTextColor = TextPrimary,
                                unfocusedTextColor = TextPrimary
                            )
                        )
                        Spacer(Modifier.width(8.dp))
                        IconButton(
                            onClick = {
                                val value = newNumber.trim()
                                if (value.length >= 3) {
                                    blacklist = blacklist + value
                                    prefs.callBlacklist = blacklist
                                    newNumber = ""
                                }
                            }
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = "Add", tint = Mint)
                        }
                    }
                    if (blacklist.isEmpty()) {
                        Text(
                            text = "No blocked numbers yet.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    } else {
                        Spacer(Modifier.padding(top = 6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            blacklist.take(6).forEach { number ->
                                AssistChip(
                                    onClick = {
                                        blacklist = blacklist - number
                                        prefs.callBlacklist = blacklist
                                    },
                                    label = { Text(number) },
                                    leadingIcon = {
                                        Icon(Icons.Rounded.Block, contentDescription = null, modifier = Modifier.size(14.dp))
                                    }
                                )
                            }
                        }
                        if (blacklist.size > 6) {
                            Text(
                                text = "+${blacklist.size - 6} more",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }
                }
            }

            item { SectionHeader("Call log", actionLabel = "Refresh", onAction = { refresh++ }) }
            if (!hasCallLog) {
                item {
                    GlassCard {
                        Text(
                            text = "Aegis needs READ_CALL_LOG to show your history.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                        Spacer(Modifier.padding(top = 8.dp))
                        Button(
                            onClick = {
                                permissionLauncher.launch(
                                    arrayOf(Manifest.permission.READ_CALL_LOG, Manifest.permission.READ_CONTACTS)
                                )
                            },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Mint, contentColor = Color(0xFF00251B))
                        ) {
                            Text("Allow call log access")
                        }
                    }
                }
            } else if (calls.isEmpty()) {
                item {
                    Text("No calls in the log.", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                }
            } else {
                items(calls, key = { "${it.number}-${it.date}" }) { entry ->
                    CallRow(entry)
                }
            }

            val blocked = prefs.blockedCalls()
            if (blocked.isNotEmpty()) {
                item { SectionHeader("Rejected by Aegis") }
                items(blocked.take(10)) { line ->
                    val parts = line.split("|")
                    val stamp = parts.getOrNull(0)?.toLongOrNull() ?: 0L
                    val number = parts.getOrNull(1).orEmpty()
                    val reason = parts.getOrNull(2).orEmpty()
                    GlassCard(contentPadding = PaddingValues(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Block, contentDescription = null, tint = Danger, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(number.ifBlank { "Hidden number" }, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                Text(
                                    text = SimpleDateFormat("dd MMM, HH:mm", Locale.US).format(Date(stamp)),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                            StatusPill(text = reason, color = Danger)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ToggleCard(
    title: String,
    subtitle: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit
) {
    GlassCard(contentPadding = PaddingValues(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }
            Switch(
                checked = checked,
                onCheckedChange = onChange,
                colors = SwitchDefaults.colors(checkedTrackColor = Mint)
            )
        }
    }
}

@Composable
private fun CallRow(entry: CallEntry) {
    val (icon, color) = when (entry.type) {
        CallLog.Calls.MISSED_TYPE -> Icons.Rounded.CallMissed to Danger
        CallLog.Calls.INCOMING_TYPE -> Icons.Rounded.PhoneCallback to Mint
        CallLog.Calls.OUTGOING_TYPE -> Icons.Rounded.PhoneForwarded to Blue
        else -> Icons.Rounded.Call to TextSecondary
    }
    GlassCard(contentPadding = PaddingValues(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(color.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(17.dp))
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = entry.label,
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = SimpleDateFormat("dd MMM, HH:mm", Locale.US).format(Date(entry.date)) +
                        if (entry.durationSec > 0) " · ${entry.durationSec / 60}m ${entry.durationSec % 60}s" else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
        }
    }
}

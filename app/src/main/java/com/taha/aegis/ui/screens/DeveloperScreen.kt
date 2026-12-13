package com.taha.aegis.ui.screens

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.taha.aegis.dev.DeveloperMode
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
fun DeveloperScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    var version by remember { mutableIntStateOf(0) }
    val canWrite = remember(version) { DeveloperMode.canWrite(context) }
    val master = remember(version) { DeveloperMode.isEnabled(context) }
    val usb = remember(version) { DeveloperMode.isUsbDebugging(context) }
    val wifi = remember(version) { DeveloperMode.isWirelessDebugging(context) }
    val stay = remember(version) { DeveloperMode.isStayAwake(context) }
    val verify = remember(version) { DeveloperMode.isVerifyAdbInstalls(context) }

    // "master" or "usb" when a disable action awaits confirmation.
    var confirmOff by remember { mutableStateOf<String?>(null) }

    fun apply(write: () -> Boolean, okMessage: String) {
        if (!canWrite) {
            Toast.makeText(context, "Grant WRITE_SECURE_SETTINGS over adb first.", Toast.LENGTH_LONG).show()
            return
        }
        if (write()) {
            version++
            Toast.makeText(context, okMessage, Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(context, "The system refused the change.", Toast.LENGTH_SHORT).show()
        }
    }

    AegisBackground {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(top = 10.dp, bottom = 28.dp)
        ) {
            item { BackHeader(title = "Developer mode", onBack = onBack) }

            item {
                GlassCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (master) Mint.copy(alpha = 0.12f) else Amber.copy(alpha = 0.12f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Rounded.Build,
                                contentDescription = null,
                                tint = if (master) Mint else Amber,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Developer options", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Text(
                                text = "Master switch for Android's development settings.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                        StatusPill(
                            text = if (master) "On" else "Off",
                            color = if (master) Mint else TextSecondary
                        )
                    }
                    Spacer(Modifier.padding(top = 10.dp))
                    DevToggle(
                        icon = Icons.Rounded.Build,
                        title = "Show the menu in Settings",
                        subtitle = "Settings → System → Developer options becomes visible",
                        checked = master,
                        enabled = canWrite,
                        onCheckedChange = { on ->
                            if (!on) confirmOff = "master"
                            else apply({ DeveloperMode.setMaster(context, true) }, "Developer options enabled.")
                        }
                    )
                }
            }

            if (!canWrite) {
                item {
                    GlassCard {
                        Text(
                            text = "Switching these needs the secure-settings permission once over USB:\n" +
                                "adb shell pm grant com.taha.aegis android.permission.WRITE_SECURE_SETTINGS",
                            style = MaterialTheme.typography.bodySmall,
                            color = Amber
                        )
                    }
                }
            }

            item { SectionHeader("Development essentials") }
            item {
                GlassCard {
                    DevToggle(
                        icon = Icons.Rounded.Usb,
                        title = "USB debugging",
                        subtitle = "adb access for installing and debugging the app",
                        checked = usb,
                        enabled = canWrite && master,
                        onCheckedChange = { on ->
                            if (!on) confirmOff = "usb"
                            else apply({ DeveloperMode.setUsbDebugging(context, true) }, "USB debugging enabled.")
                        }
                    )
                }
            }
            item {
                GlassCard {
                    DevToggle(
                        icon = Icons.Rounded.Wifi,
                        title = "Wireless debugging",
                        subtitle = "adb over Wi-Fi; pairing still happens in the system dialog",
                        checked = wifi,
                        enabled = canWrite && master,
                        onCheckedChange = { on ->
                            apply({ DeveloperMode.setWirelessDebugging(context, on) },
                                if (on) "Wireless debugging enabled." else "Wireless debugging disabled.")
                        }
                    )
                }
            }
            item {
                GlassCard {
                    DevToggle(
                        icon = Icons.Rounded.BatteryChargingFull,
                        title = "Stay awake while charging",
                        subtitle = "Keeps the screen on during long test runs",
                        checked = stay,
                        enabled = canWrite && master,
                        onCheckedChange = { on ->
                            apply({ DeveloperMode.setStayAwake(context, on) },
                                if (on) "Screen stays on while charging." else "Screen timeout back to normal.")
                        }
                    )
                }
            }
            item {
                GlassCard {
                    DevToggle(
                        icon = Icons.Rounded.Verified,
                        title = "Verify apps over USB",
                        subtitle = "Turn off to install debug builds without the Play Protect prompt",
                        checked = verify,
                        enabled = canWrite && master,
                        onCheckedChange = { on ->
                            apply({ DeveloperMode.setVerifyAdbInstalls(context, on) },
                                if (on) "ADB installs are verified." else "ADB installs skip verification.")
                        }
                    )
                }
            }

            item { SectionHeader("One tap") }
            item {
                GlassCard {
                    Text(
                        text = "Enable Developer options, USB debugging, stay-awake and skip ADB install verification in one go.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    Spacer(Modifier.padding(top = 10.dp))
                    Button(
                        onClick = {
                            if (!canWrite) {
                                Toast.makeText(context, "Grant WRITE_SECURE_SETTINGS over adb first.", Toast.LENGTH_LONG).show()
                                return@Button
                            }
                            if (DeveloperMode.setupForDevelopment(context)) {
                                version++
                                Toast.makeText(context, "Ready for development.", Toast.LENGTH_SHORT).show()
                            } else {
                                Toast.makeText(context, "The system refused one of the changes.", Toast.LENGTH_SHORT).show()
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Mint,
                            contentColor = Color(0xFF00251B)
                        )
                    ) {
                        Text("Set up for development")
                    }
                }
            }

            item {
                GlassCard(onClick = { DeveloperMode.openDeveloperOptions(context) }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.Settings,
                            contentDescription = null,
                            tint = Mint,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Open system Developer options", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Text(
                                text = "Animation scales, mock location app and the rest",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }
                }
            }

            item { SectionHeader("Current state") }
            item {
                GlassCard {
                    InfoRow("Developer options", if (master) "Enabled" else "Disabled")
                    InfoRow("USB debugging", if (usb) "Enabled" else "Disabled")
                    InfoRow("Wireless debugging", if (wifi) "Enabled" else "Disabled")
                    InfoRow("Stay awake while charging", if (stay) "Enabled" else "Disabled")
                    InfoRow("Verify apps over USB", if (verify) "Enabled" else "Disabled")
                }
            }

            item {
                Text(
                    text = "Warning: turning Developer options or USB debugging off also ends adb access from the PC until you turn it back on here. Aegis keeps working either way.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Amber
                )
            }
        }
    }

    if (confirmOff != null) {
        val isMaster = confirmOff == "master"
        AlertDialog(
            onDismissRequest = { confirmOff = null },
            title = {
                Text(if (isMaster) "Turn off Developer options?" else "Turn off USB debugging?")
            },
            text = {
                Text(
                    if (isMaster)
                        "This hides the Developer options menu and stops USB and wireless debugging. The PC will lose adb access until you turn it back on."
                    else
                        "The PC will lose adb access until USB debugging is turned back on."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val write = if (isMaster) {
                        { DeveloperMode.setMaster(context, false) }
                    } else {
                        { DeveloperMode.setUsbDebugging(context, false) }
                    }
                    apply(write, if (isMaster) "Developer options disabled." else "USB debugging disabled.")
                    confirmOff = null
                }) {
                    Text("Turn off", color = Amber)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmOff = null }) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        )
    }
}

@Composable
private fun DevToggle(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background((if (checked && enabled) Mint else TextSecondary).copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = if (checked && enabled) Mint else TextSecondary,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.titleMedium, color = if (enabled) TextPrimary else TextSecondary)
            Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color(0xFF00251B),
                checkedTrackColor = Mint,
                uncheckedThumbColor = TextSecondary,
                uncheckedTrackColor = SurfaceHigh
            )
        )
    }
}

package com.taha.aegis.ui.screens

import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.provider.Settings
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.taha.aegis.automation.AutoTapStore
import com.taha.aegis.capture.AegisAccessibilityService
import com.taha.aegis.ui.components.AegisBackground
import com.taha.aegis.ui.components.BackHeader
import com.taha.aegis.ui.components.GlassCard
import com.taha.aegis.ui.components.ModuleTile
import com.taha.aegis.ui.theme.Amber
import com.taha.aegis.ui.theme.Danger
import com.taha.aegis.ui.theme.Mint
import com.taha.aegis.ui.theme.TextPrimary
import com.taha.aegis.ui.theme.TextSecondary
import kotlinx.coroutines.delay

private fun formatInterval(halfSeconds: Int): String =
    if (halfSeconds % 2 == 0) "${halfSeconds / 2}" else "${halfSeconds / 2}.5"

@Composable
fun AutoTapScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val packageManager = context.packageManager
    val store = remember { AutoTapStore(context) }
    var intervalHalfSeconds by remember { mutableStateOf(store.intervalHalfSeconds) }
    var search by remember { mutableStateOf("") }
    var appliedSearch by remember { mutableStateOf("") }
    var dropdownExpanded by remember { mutableStateOf(false) }

    LaunchedEffect(search) {
        delay(1800L)
        appliedSearch = search
        dropdownExpanded = true
    }

    val apps = remember {
        packageManager.getInstalledApplications(PackageManager.GET_META_DATA)
            .filter {
                it.packageName != context.packageName &&
                    packageManager.getLaunchIntentForPackage(it.packageName) != null
            }
            .sortedBy { it.loadLabel(packageManager).toString().lowercase() }
    }
    val enabled = AegisAccessibilityService.isEnabled(context)
    val selectedApp = apps.firstOrNull { it.packageName == store.targetPackage }
    val selectedLabel = selectedApp?.loadLabel(packageManager)?.toString()
    val filteredApps = apps.filter {
        appliedSearch.isBlank() ||
            it.loadLabel(packageManager).toString().contains(appliedSearch, ignoreCase = true) ||
            it.packageName.contains(appliedSearch, ignoreCase = true)
    }
    val canStart = enabled && selectedApp != null

    AegisBackground {
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(top = 10.dp, bottom = 28.dp)
        ) {
            item { BackHeader(title = "Auto-tap", onBack = onBack) }
            item {
                ModuleTile(
                    icon = Icons.Rounded.TouchApp,
                    title = when {
                        !enabled -> "Accessibility permission needed"
                        store.awaitingTap -> "Waiting for your first tap"
                        store.running -> "Auto-tap is running"
                        else -> "Ready to start"
                    },
                    subtitle = "Choose an app, press Start, then tap the target once",
                    statusText = when {
                        !enabled -> "Setup"
                        store.awaitingTap -> "Armed"
                        store.running -> "On"
                        else -> "Off"
                    },
                    statusColor = when {
                        !enabled -> Amber
                        store.awaitingTap || store.running -> Mint
                        else -> TextSecondary
                    },
                    onClick = {}
                )
            }
            item {
                GlassCard {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Step 1 — Choose the app", color = TextPrimary)
                        Box {
                            OutlinedTextField(
                                value = search,
                                onValueChange = {
                                    search = it
                                    dropdownExpanded = false
                                },
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text("Search apps") },
                                placeholder = { Text("Type an app name or package") },
                                singleLine = true,
                                trailingIcon = { Text(if (dropdownExpanded) "▲" else "▼", color = TextSecondary) }
                            )
                            DropdownMenu(
                                expanded = dropdownExpanded,
                                onDismissRequest = { dropdownExpanded = false },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                if (filteredApps.isEmpty()) {
                                    DropdownMenuItem(
                                        text = { Text("No matching apps") },
                                        onClick = { dropdownExpanded = false }
                                    )
                                } else {
                                    filteredApps.forEach { app ->
                                        DropdownMenuItem(
                                            text = {
                                                Column {
                                                    Text(app.loadLabel(packageManager).toString())
                                                    Text(app.packageName, color = TextSecondary)
                                                }
                                            },
                                            onClick = {
                                                store.targetPackage = app.packageName
                                                store.x = 0
                                                store.y = 0
                                                store.running = false
                                                store.awaitingTap = false
                                                search = app.loadLabel(packageManager).toString()
                                                appliedSearch = search
                                                dropdownExpanded = false
                                                AegisAccessibilityService.notifyAutoTapChanged(context)
                                            }
                                        )
                                    }
                                }
                            }
                        }
                        if (selectedLabel != null) {
                            Text("Selected: $selectedLabel", color = Mint)
                            Text(store.targetPackage, color = TextSecondary)
                        } else {
                            Text("Search and select one app to continue.", color = TextSecondary)
                        }
                        Button(
                            onClick = {
                                search = ""
                                appliedSearch = ""
                                dropdownExpanded = false
                                store.running = false
                                store.awaitingTap = false
                                store.targetPackage = ""
                                store.x = 0
                                store.y = 0
                                AegisAccessibilityService.notifyAutoTapChanged(context)
                            },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = TextSecondary.copy(alpha = 0.14f),
                                contentColor = TextPrimary
                            )
                        ) { Text("RESET APP SELECTION") }
                    }
                }
            }
            item {
                GlassCard {
                    Column {
                        Text("Step 2 — Set the interval", color = TextPrimary)
                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = { intervalHalfSeconds = (intervalHalfSeconds - 1).coerceAtLeast(1) },
                                enabled = intervalHalfSeconds > 1,
                                modifier = Modifier.height(56.dp).weight(1f)
                            ) { Text("▼") }
                            Box(
                                modifier = Modifier.height(56.dp).weight(2f),
                                contentAlignment = Alignment.Center
                            ) {
                                Column {
                                    Text(formatInterval(intervalHalfSeconds), color = TextPrimary)
                                    Text("seconds", color = TextSecondary)
                                }
                            }
                            Button(
                                onClick = { intervalHalfSeconds = (intervalHalfSeconds + 1).coerceAtMost(7200) },
                                enabled = intervalHalfSeconds < 7200,
                                modifier = Modifier.height(56.dp).weight(1f)
                            ) { Text("▲") }
                        }
                        Spacer(Modifier.height(6.dp))
                        Text("Use ▼ / ▲ to change by 0.5 seconds. Range: 0.5–3600 seconds.", color = TextSecondary)
                    }
                }
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Step 3 — Open the app", color = TextPrimary)
                    Button(
                        onClick = {
                            val target = selectedApp ?: return@Button
                            store.intervalHalfSeconds = intervalHalfSeconds
                            store.x = 0
                            store.y = 0
                            store.running = false
                            store.awaitingTap = false
                            AegisAccessibilityService.notifyAutoTapChanged(context)
                            packageManager.getLaunchIntentForPackage(target.packageName)?.let {
                                context.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                            }
                        },
                        enabled = canStart,
                        modifier = Modifier.fillMaxWidth().height(58.dp)
                    ) { Text("OPEN SELECTED APP") }
                    Button(
                        onClick = {
                            store.running = false
                            store.awaitingTap = false
                            AegisAccessibilityService.notifyAutoTapChanged(context)
                        },
                        enabled = store.awaitingTap || store.running,
                        modifier = Modifier.fillMaxWidth().height(58.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Danger,
                            contentColor = Color.White,
                            disabledContainerColor = Danger.copy(alpha = 0.18f),
                            disabledContentColor = Danger.copy(alpha = 0.55f)
                        )
                    ) { Text("STOP AUTO-TAP") }
                    if (!enabled) {
                        Button(
                            onClick = { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) },
                            modifier = Modifier.fillMaxWidth().height(52.dp)
                        ) { Text("ENABLE ACCESSIBILITY") }
                    }
                }
            }
            item {
                Text(
                    "After opening the app, navigate to the desired screen. Press the floating START AUTO-TAP button, then tap the target control once. Repeated tapping begins automatically and the same floating control changes to STOP.",
                    color = TextSecondary
                )
            }
        }
    }
}

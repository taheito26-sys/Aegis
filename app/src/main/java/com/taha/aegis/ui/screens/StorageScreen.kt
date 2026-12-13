package com.taha.aegis.ui.screens

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.taha.aegis.data.BatteryInfo
import com.taha.aegis.data.StorageInfo
import com.taha.aegis.ui.AegisViewModel
import com.taha.aegis.ui.components.AegisBackground
import com.taha.aegis.ui.components.BackHeader
import com.taha.aegis.ui.components.GlassCard
import com.taha.aegis.ui.components.InfoRow
import com.taha.aegis.ui.components.StatusPill
import com.taha.aegis.ui.theme.Amber
import com.taha.aegis.ui.theme.Danger
import com.taha.aegis.ui.theme.Mint
import com.taha.aegis.ui.theme.TextPrimary
import com.taha.aegis.ui.theme.TextSecondary
import com.taha.aegis.ui.theme.Track
import com.taha.aegis.util.toReadableBytes

@Composable
fun StorageScreen(
    viewModel: AegisViewModel,
    onBack: () -> Unit
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current

    AegisBackground {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, top = 6.dp, end = 20.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item { BackHeader(title = "Storage & battery", onBack = onBack) }
            item { StorageCard(state.storage) }
            item {
                Button(
                    onClick = {
                        runCatching {
                            context.startActivity(
                                Intent(Settings.ACTION_INTERNAL_STORAGE_SETTINGS)
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        }.onFailure {
                            runCatching {
                                context.startActivity(
                                    Intent(Settings.ACTION_SETTINGS)
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                )
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Mint,
                        contentColor = Color(0xFF00251B)
                    )
                ) {
                    Text("Open system storage settings")
                }
            }
            item { BatteryCard(state.battery) }
            item {
                OutlinedButton(
                    onClick = {
                        val uri = Uri.parse("package:${context.packageName}")
                        runCatching {
                            context.startActivity(
                                Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, uri)
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, Mint.copy(alpha = 0.4f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Mint)
                ) {
                    Text("Allow background app lock")
                }
            }
            item {
                GlassCard {
                    Text(
                        text = "About storage",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Android does not let one app clear another app's cache. Aegis can clear its own cache here; use the system storage screen for everything else.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }
        }
    }
}

@Composable
private fun StorageCard(storage: StorageInfo) {
    val context = LocalContext.current
    val usedPercent = (storage.usedFraction * 100).toInt()
    GlassCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                Icons.Rounded.Storage,
                contentDescription = null,
                tint = Mint,
                modifier = Modifier.size(22.dp)
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Internal storage",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary
                )
                Text(
                    text = "$usedPercent% used",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
            StatusPill(
                text = if (usedPercent >= 85) "Almost full" else "Healthy",
                color = if (usedPercent >= 85) Amber else Mint
            )
        }
        Spacer(Modifier.height(14.dp))
        Text(
            text = storage.freeBytes.toReadableBytes(),
            style = MaterialTheme.typography.headlineMedium,
            color = TextPrimary
        )
        Text(
            text = "free of ${storage.totalBytes.toReadableBytes()}",
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary
        )
        Spacer(Modifier.height(10.dp))
        LinearProgressIndicator(
            progress = { storage.usedFraction },
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
                .clip(RoundedCornerShape(50)),
            color = if (usedPercent >= 85) Amber else Mint,
            trackColor = Track
        )
        Spacer(Modifier.height(14.dp))
        InfoRow("Used", storage.usedBytes.toReadableBytes())
        Spacer(Modifier.height(7.dp))
        InfoRow("Aegis data", storage.appBytes.toReadableBytes())
        Spacer(Modifier.height(7.dp))
        InfoRow("Aegis cache", storage.cacheBytes.toReadableBytes())
        Spacer(Modifier.height(10.dp))
        OutlinedButton(
            onClick = {
                val cleared = context.cacheDir.deleteRecursively()
                Toast.makeText(
                    context,
                    if (cleared) "Aegis cache cleared." else "Cache already empty.",
                    Toast.LENGTH_SHORT
                ).show()
            },
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, Mint.copy(alpha = 0.35f)),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = Mint),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
        ) {
            Icon(Icons.Rounded.CleaningServices, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("Clear Aegis cache", style = MaterialTheme.typography.bodySmall)
        }
        if (storage.externalMounted) {
            Spacer(Modifier.height(14.dp))
            InfoRow(
                "External storage free",
                storage.externalFreeBytes.toReadableBytes() +
                    " of " + storage.externalTotalBytes.toReadableBytes()
            )
        }
    }
}

@Composable
private fun BatteryCard(battery: BatteryInfo) {
    GlassCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                Icons.Rounded.BatteryChargingFull,
                contentDescription = null,
                tint = if (battery.charging) Mint else TextSecondary,
                modifier = Modifier.size(22.dp)
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Battery",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary
                )
                Text(
                    text = if (battery.charging) "Charging" else "On battery",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
            StatusPill(
                text = "${battery.levelPercent}%",
                color = if (battery.levelPercent <= 15) Danger else Mint
            )
        }
        Spacer(Modifier.height(12.dp))
        LinearProgressIndicator(
            progress = { battery.levelPercent / 100f },
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
                .clip(RoundedCornerShape(50)),
            color = if (battery.levelPercent <= 15) Danger else Mint,
            trackColor = Track
        )
        Spacer(Modifier.height(14.dp))
        InfoRow("Health", battery.health)
        Spacer(Modifier.height(7.dp))
        InfoRow("Temperature", "${battery.temperatureC}°C")
        Spacer(Modifier.height(7.dp))
        InfoRow("Technology", battery.technology)
        Spacer(Modifier.height(7.dp))
        InfoRow("Power saving", if (battery.powerSave) "On" else "Off")
        Spacer(Modifier.height(7.dp))
        InfoRow(
            "Background app lock",
            if (battery.ignoringOptimizations) "Allowed" else "May be restricted"
        )
    }
}

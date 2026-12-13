package com.taha.aegis.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.taha.aegis.data.AppRiskInfo
import com.taha.aegis.data.RiskLevel
import com.taha.aegis.ui.AegisViewModel
import com.taha.aegis.ui.components.AegisBackground
import com.taha.aegis.ui.components.AppIcon
import com.taha.aegis.ui.components.BackHeader
import com.taha.aegis.ui.components.GlassCard
import com.taha.aegis.ui.components.InfoRow
import com.taha.aegis.ui.components.RiskPill
import com.taha.aegis.ui.components.StatusPill
import com.taha.aegis.ui.theme.Amber
import com.taha.aegis.ui.theme.Danger
import com.taha.aegis.ui.theme.Mint
import com.taha.aegis.ui.theme.TextPrimary
import com.taha.aegis.ui.theme.TextSecondary
import com.taha.aegis.ui.theme.Track
import com.taha.aegis.util.notablePermissionsFor
import com.taha.aegis.util.permissionInfoOf

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AppDetailScreen(
    viewModel: AegisViewModel,
    packageName: String,
    onBack: () -> Unit
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val app = state.apps.firstOrNull { it.packageName == packageName }

    AegisBackground {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, top = 6.dp, end = 20.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                BackHeader(title = "App details", onBack = onBack)
            }

            if (app == null) {
                item {
                    GlassCard {
                        Text(
                            text = "This app is not in the latest scan. Return to the app list and rescan.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }
                }
            } else {
                item { AppHeader(app) }
                item { RiskCard(app) }

                item {
                    GlassCard {
                        Text(
                            text = "Behaviours",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                        Spacer(Modifier.height(10.dp))
                        if (app.flags.isEmpty()) {
                            Text(
                                text = "No notable behaviours detected.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        } else {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                app.flags.forEach { flag ->
                                    StatusPill(text = flag.label, color = Amber)
                                }
                            }
                        }
                    }
                }

                item {
                    val notable = remember(app.permissions) {
                        notablePermissionsFor(app.permissions)
                    }
                    GlassCard {
                        Text(
                            text = "Sensitive permissions",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                        Text(
                            text = "${notable.size} notable of ${app.permissions.size} requested",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                        Spacer(Modifier.height(8.dp))
                        if (notable.isEmpty()) {
                            Text(
                                text = "No sensitive permissions among those requested.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        } else {
                            notable.forEachIndexed { index, info ->
                                if (index > 0) Spacer(Modifier.height(12.dp))
                                Row(verticalAlignment = Alignment.Top) {
                                    Box(
                                        modifier = Modifier
                                            .padding(top = 5.dp)
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(
                                                when {
                                                    info.severity >= 3 -> Danger
                                                    info.severity == 2 -> Amber
                                                    else -> TextSecondary
                                                }
                                            )
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Column {
                                        Text(
                                            text = info.title,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = TextPrimary
                                        )
                                        Text(
                                            text = info.description,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextSecondary
                                        )
                                        Text(
                                            text = info.permission,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextSecondary.copy(alpha = 0.6f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    GlassCard {
                        Text(
                            text = "App information",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                        Spacer(Modifier.height(10.dp))
                        InfoRow("Package", app.packageName)
                        Spacer(Modifier.height(7.dp))
                        InfoRow("Version", app.versionName)
                        Spacer(Modifier.height(7.dp))
                        InfoRow("Target SDK", "Android ${app.targetSdk}")
                        Spacer(Modifier.height(7.dp))
                        InfoRow("Minimum SDK", "Android ${app.minSdk}")
                        Spacer(Modifier.height(7.dp))
                        InfoRow("Installer", app.installer ?: "Unknown (sideload)")
                        Spacer(Modifier.height(7.dp))
                        InfoRow("Type", if (app.isSystem) "System app" else "User app")
                    }
                }

                item {
                    Button(
                        onClick = {
                            val intent = Intent(
                                android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                Uri.parse("package:${app.packageName}")
                            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            runCatching { context.startActivity(intent) }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Mint,
                            contentColor = Color(0xFF00251B)
                        )
                    ) {
                        Text("Open app settings")
                    }
                }

                if (!app.isSystem) {
                    item {
                        OutlinedButton(
                            onClick = {
                                val intent = Intent(
                                    Intent.ACTION_DELETE,
                                    Uri.parse("package:${app.packageName}")
                                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                runCatching { context.startActivity(intent) }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, Danger.copy(alpha = 0.5f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Danger)
                        ) {
                            Text("Uninstall")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AppHeader(app: AppRiskInfo) {
    GlassCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AppIcon(packageName = app.packageName, label = app.label, size = 62.dp)
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = app.label,
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary,
                    maxLines = 2
                )
                Text(
                    text = "v${app.versionName} · ${if (app.isSystem) "System" else "User"} app",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                Text(
                    text = app.packageName,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary.copy(alpha = 0.7f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            RiskPill(level = app.riskLevel)
        }
    }
}

@Composable
private fun RiskCard(app: AppRiskInfo) {
    val color = when (app.riskLevel) {
        RiskLevel.HIGH -> Danger
        RiskLevel.MEDIUM -> Amber
        RiskLevel.LOW -> Mint
    }
    GlassCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "EXPOSURE SCORE",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
                Text(
                    text = "${app.riskScore}/100",
                    style = MaterialTheme.typography.headlineMedium,
                    color = color
                )
            }
            RiskPill(level = app.riskLevel)
        }
        Spacer(Modifier.height(10.dp))
        LinearProgressIndicator(
            progress = { app.riskScore / 100f },
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(50)),
            color = color,
            trackColor = Track
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = when (app.riskLevel) {
                RiskLevel.HIGH -> "This app requests several capabilities that could expose your messages, location or device control. Only keep it if you trust the developer and the source."
                RiskLevel.MEDIUM -> "This app has access to some sensitive data or device features. Check that each permission makes sense for what it does."
                RiskLevel.LOW -> "Little sensitive access detected. That does not guarantee the app is safe, but its reach is limited."
            },
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary
        )
    }
}

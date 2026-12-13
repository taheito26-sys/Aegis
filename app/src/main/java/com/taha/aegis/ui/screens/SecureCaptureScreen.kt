package com.taha.aegis.ui.screens

import android.content.Intent
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Accessibility
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.TextSnippet
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import com.taha.aegis.capture.AegisAccessibilityService
import com.taha.aegis.ui.components.AegisBackground
import com.taha.aegis.ui.components.BackHeader
import com.taha.aegis.ui.components.GlassCard
import com.taha.aegis.ui.components.SectionHeader
import com.taha.aegis.ui.components.StatusPill
import com.taha.aegis.ui.theme.Amber
import com.taha.aegis.ui.theme.Danger
import com.taha.aegis.ui.theme.Mint
import com.taha.aegis.ui.theme.SurfaceHigh
import com.taha.aegis.ui.theme.TextPrimary
import com.taha.aegis.ui.theme.TextSecondary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SecureCaptureScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val enabled = AegisAccessibilityService.isEnabled(context)
    val connected = AegisAccessibilityService.isConnected()
    val capture by AegisAccessibilityService.lastCapture.collectAsStateWithLifecycle()
    val peek by AegisAccessibilityService.lastPeek.collectAsStateWithLifecycle()

    AegisBackground {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(top = 10.dp, bottom = 28.dp)
        ) {
            item { BackHeader(title = "Secure capture", onBack = onBack) }

            item {
                GlassCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (enabled) Mint.copy(alpha = 0.12f) else Amber.copy(alpha = 0.12f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Rounded.Accessibility,
                                contentDescription = null,
                                tint = if (enabled) Mint else Amber,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Accessibility bridge", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Text(
                                text = if (enabled) {
                                    if (connected) "Connected — text capture is live." else "Enabled — waiting for the system to connect."
                                } else {
                                    "Off — enable Aegis in Accessibility settings."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                        StatusPill(
                            text = if (connected) "Ready" else if (enabled) "Waiting" else "Off",
                            color = if (connected) Mint else if (enabled) Amber else TextSecondary
                        )
                    }
                    Spacer(Modifier.padding(top = 10.dp))
                    Button(
                        onClick = {
                            if (!enabled) {
                                runCatching {
                                    context.startActivity(
                                        Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    )
                                }
                            } else if (!connected) {
                                Toast.makeText(context, "Wait a moment, then try again.", Toast.LENGTH_SHORT).show()
                            } else {
                                AegisAccessibilityService.requestCapture(context)
                                Toast.makeText(context, "Saving the last app's text…", Toast.LENGTH_SHORT).show()
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (enabled) Mint else SurfaceHigh,
                            contentColor = if (enabled) Color(0xFF00251B) else TextPrimary
                        )
                    ) {
                        Text(if (enabled) "Save text of the last app" else "Open Accessibility settings")
                    }
                }
            }

            item {
                GlassCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Mint.copy(alpha = 0.12f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Rounded.PhotoCamera,
                                contentDescription = null,
                                tint = Mint,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Recents peek", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Text(
                                text = "Opens the app switcher, screenshots the preview card and saves it — the community workaround for screenshot-blocked apps.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }
                    Spacer(Modifier.padding(top = 10.dp))
                    Button(
                        onClick = {
                            if (!connected) {
                                Toast.makeText(context, "Enable the accessibility bridge first.", Toast.LENGTH_SHORT).show()
                            } else {
                                val started = AegisAccessibilityService.peekNow()
                                Toast.makeText(
                                    context,
                                    if (started) "Opening Recents…" else "Not available on this device.",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SurfaceHigh,
                            contentColor = TextPrimary
                        )
                    ) {
                        Text("Peek at the app switcher")
                    }
                    peek?.let { result ->
                        Spacer(Modifier.padding(top = 8.dp))
                        Text(
                            text = when {
                                result.blackRatio < 0f ->
                                    "Peek failed — the system refused the screenshot."
                                result.blocked ->
                                    "The card came out black (${(result.blackRatio * 100).toInt()}% of the frame) — this app blanks its preview too. PNG and text note saved."
                                else ->
                                    "Saved to Pictures/Aegis (${(result.blackRatio * 100).toInt()}% black), plus a text note."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (result.blocked || result.blackRatio < 0f) Amber else Mint
                        )
                    }
                }
            }

            item {
                Text(
                    text = "Apps that block screenshots (banking, DRM, some messengers) set FLAG_SECURE, and Android gives every normal app black pixels for those windows. Aegis tries the community \"recents peek\" trick — screenshotting the app-switcher card — but on this S23 Ultra (Android 17) the card is blacked out too, so Aegis detects the black frame and saves the accessible text instead. The text route always works: open the app you want, pull down the shade and tap the Aegis capture tile, or come back here and press the button.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }

            item { SectionHeader("Last capture") }

            val current = capture
            if (current == null) {
                item {
                    Text(
                        text = "No capture yet. Open the app you want to inspect (or use the Aegis capture tile in the shade), then tap the button.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            } else {
                item {
                    GlassCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(Mint.copy(alpha = 0.12f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Rounded.TextSnippet,
                                    contentDescription = null,
                                    tint = Mint,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = current.packageName.ifBlank { "Unknown app" },
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TextPrimary
                                )
                                Text(
                                    text = SimpleDateFormat("dd MMM, HH:mm:ss", Locale.US)
                                        .format(Date(current.at)),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                        }
                        Spacer(Modifier.padding(top = 8.dp))
                        SelectionContainer {
                            Text(
                                text = current.text.take(4000),
                                style = MaterialTheme.typography.bodySmall,
                                color = TextPrimary,
                                modifier = Modifier
                                    .heightIn(max = 320.dp)
                            )
                        }
                        Spacer(Modifier.padding(top = 8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    val share = Intent(Intent.ACTION_SEND)
                                        .setType("text/plain")
                                        .putExtra(Intent.EXTRA_SUBJECT, "Aegis secure capture")
                                        .putExtra(Intent.EXTRA_TEXT, current.text)
                                    runCatching {
                                        context.startActivity(
                                            Intent.createChooser(share, "Share capture")
                                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        )
                                    }
                                },
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = SurfaceHigh,
                                    contentColor = TextPrimary
                                )
                            ) {
                                Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Share text")
                            }
                            current.uri?.let { uri ->
                                Button(
                                    onClick = {
                                        runCatching {
                                            context.startActivity(
                                                Intent(Intent.ACTION_VIEW)
                                                    .setDataAndType(uri, "text/plain")
                                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                            )
                                        }
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = SurfaceHigh,
                                        contentColor = TextPrimary
                                    )
                                ) {
                                    Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Open file")
                                }
                            }
                        }
                    }
                }
            }

            item {
                GlassCard(contentPadding = PaddingValues(14.dp)) {
                    Text(
                        text = "Files are written to Documents/Aegis as plain .txt. Password fields are masked with dots by Android before they reach the accessibility tree.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Danger
                    )
                }
            }
        }
    }
}

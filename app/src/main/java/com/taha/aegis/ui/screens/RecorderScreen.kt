package com.taha.aegis.ui.screens

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.util.Log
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.taha.aegis.capture.CaptureItem
import com.taha.aegis.capture.CaptureStore
import com.taha.aegis.capture.RecorderService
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

private const val TAG = "AegisRecorder"

@Composable
fun RecorderScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { Prefs(context) }
    var mic by remember { mutableStateOf(prefs.captureMic) }
    val recording by RecorderService.recording.collectAsStateWithLifecycle()
    val lastSaved by RecorderService.lastSaved.collectAsStateWithLifecycle()
    val lastError by RecorderService.lastError.collectAsStateWithLifecycle()
    var pendingMic by remember { mutableStateOf(false) }
    var captures by remember { mutableStateOf<List<CaptureItem>>(emptyList()) }
    var refresh by remember { mutableIntStateOf(0) }

    val projectionManager = remember {
        context.getSystemService(MediaProjectionManager::class.java)
    }

    // Two dedicated launchers: the action is fixed in each callback, so a
    // recomposition while the system dialog is open can never lose it.
    val shotLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val data = result.data
        Log.d(TAG, "shot consent result=${result.resultCode} hasData=${data != null}")
        if (result.resultCode == Activity.RESULT_OK && data != null) {
            RecorderService.takeScreenshot(context, result.resultCode, data)
        } else {
            Toast.makeText(context, "Screen capture was not allowed.", Toast.LENGTH_SHORT).show()
        }
    }

    val recordLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val data = result.data
        Log.d(TAG, "record consent result=${result.resultCode} hasData=${data != null} mic=$pendingMic")
        if (result.resultCode == Activity.RESULT_OK && data != null) {
            RecorderService.startRecording(context, result.resultCode, data, pendingMic)
        } else {
            Toast.makeText(context, "Screen capture was not allowed.", Toast.LENGTH_SHORT).show()
        }
    }

    val audioLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted) {
            mic = false
            prefs.captureMic = false
            Toast.makeText(context, "Microphone denied — recording without audio.", Toast.LENGTH_SHORT).show()
        }
        pendingMic = granted
        Log.d(TAG, "launching projection consent for RECORD")
        recordLauncher.launch(projectionManager.createScreenCaptureIntent())
    }

    fun startRecording() {
        pendingMic = mic
        val needsAudio = mic && ContextCompat.checkSelfPermission(
            context, Manifest.permission.RECORD_AUDIO
        ) != PackageManager.PERMISSION_GRANTED
        if (needsAudio) {
            audioLauncher.launch(Manifest.permission.RECORD_AUDIO)
        } else {
            Log.d(TAG, "launching projection consent for RECORD")
            recordLauncher.launch(projectionManager.createScreenCaptureIntent())
        }
    }

    fun takeScreenshot() {
        Log.d(TAG, "launching projection consent for SHOT")
        shotLauncher.launch(projectionManager.createScreenCaptureIntent())
    }

    LaunchedEffect(refresh, recording, lastSaved) {
        captures = withContext(Dispatchers.IO) { CaptureStore.recent(context) }
    }

    AegisBackground {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(top = 10.dp, bottom = 28.dp)
        ) {
            item { BackHeader(title = "Screen capture", onBack = onBack) }

            item {
                GlassCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (recording) Danger.copy(alpha = 0.15f) else Mint.copy(alpha = 0.12f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                if (recording) Icons.Rounded.Videocam else Icons.Rounded.PhotoCamera,
                                contentDescription = null,
                                tint = if (recording) Danger else Mint,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (recording) "Recording in progress" else "Ready to capture",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                            Text(
                                text = if (recording) "Tap stop to save the video." else "Android asks for consent every time.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                        StatusPill(
                            text = if (recording) "REC" else "Idle",
                            color = if (recording) Danger else Mint
                        )
                    }
                }
            }

            item {
                GlassCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Mic, contentDescription = null, tint = Blue, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Microphone audio", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Text(
                                "Adds your voice and the room to recordings.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                        Switch(
                            checked = mic,
                            onCheckedChange = {
                                mic = it
                                prefs.captureMic = it
                            },
                            colors = SwitchDefaults.colors(checkedTrackColor = Mint)
                        )
                    }
                }
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = {
                            if (recording) RecorderService.stop(context) else startRecording()
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (recording) Danger.copy(alpha = 0.2f) else Mint,
                            contentColor = if (recording) Danger else Color(0xFF00251B)
                        )
                    ) {
                        Icon(
                            if (recording) Icons.Rounded.StopCircle else Icons.Rounded.Videocam,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(if (recording) "Stop" else "Record")
                    }
                    Button(
                        onClick = { takeScreenshot() },
                        enabled = !recording,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SurfaceHigh,
                            contentColor = TextPrimary
                        )
                    ) {
                        Icon(Icons.Rounded.PhotoCamera, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Screenshot")
                    }
                }
            }

            lastSaved?.let { message ->
                item {
                    GlassCard(contentPadding = PaddingValues(14.dp)) {
                        Text(message, style = MaterialTheme.typography.bodySmall, color = Mint)
                    }
                }
            }
            lastError?.let { message ->
                item {
                    GlassCard(contentPadding = PaddingValues(14.dp)) {
                        Text(message, style = MaterialTheme.typography.bodySmall, color = Danger)
                    }
                }
            }

            item {
                Text(
                    text = "Banking and DRM apps set FLAG_SECURE: Android hands every capture tool black frames for them. Use Secure capture to save their text instead.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Amber
                )
            }

            item {
                SectionHeader(
                    title = "Recent captures",
                    actionLabel = "Refresh",
                    onAction = { refresh++ }
                )
            }

            if (captures.isEmpty()) {
                item {
                    Text(
                        text = "Nothing captured yet.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            } else {
                items(captures, key = { it.uri.toString() }) { item ->
                    CaptureRow(item) {
                        val intent = Intent(Intent.ACTION_VIEW)
                            .setDataAndType(item.uri, if (item.kind == "video") "video/mp4" else "image/png")
                            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                        runCatching { context.startActivity(intent) }
                    }
                }
            }
        }
    }
}

@Composable
private fun CaptureRow(item: CaptureItem, onOpen: () -> Unit) {
    val stamp = remember(item.date) {
        SimpleDateFormat("dd MMM, HH:mm", Locale.US).format(Date(item.date))
    }
    GlassCard(onClick = onOpen, contentPadding = PaddingValues(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(if (item.kind == "video") Blue.copy(alpha = 0.12f) else Mint.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    if (item.kind == "video") Icons.Rounded.Videocam else Icons.Rounded.PhotoCamera,
                    contentDescription = null,
                    tint = if (item.kind == "video") Blue else Mint,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(text = stamp, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }
            StatusPill(
                text = if (item.kind == "video") "Video" else "Image",
                color = if (item.kind == "video") Blue else Mint
            )
        }
    }
}

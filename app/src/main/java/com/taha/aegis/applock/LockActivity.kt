package com.taha.aegis.applock

import android.app.KeyguardManager
import android.content.Intent
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.Bundle
import android.os.CancellationSignal
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.taha.aegis.data.PinManager
import com.taha.aegis.data.Prefs
import com.taha.aegis.ui.components.AppIcon
import com.taha.aegis.ui.theme.AegisBg
import com.taha.aegis.ui.theme.AegisTheme
import com.taha.aegis.ui.theme.Danger
import com.taha.aegis.ui.theme.Mint
import com.taha.aegis.ui.theme.SurfaceHigh
import com.taha.aegis.ui.theme.TextSecondary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.max

class LockActivity : ComponentActivity() {

    private lateinit var pinManager: PinManager
    private lateinit var prefs: Prefs
    private var packageName: String = ""

    private val credentialLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            pinManager.clearPin()
            AppLockService.stop(this)
            Toast.makeText(this, "PIN removed. Set a new one in Aegis.", Toast.LENGTH_LONG).show()
            finish()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        pinManager = PinManager(this)
        prefs = Prefs(this)
        packageName = intent.getStringExtra(EXTRA_PACKAGE).orEmpty()
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)

        if (packageName.isEmpty() || !pinManager.hasPin()) {
            finish()
            return
        }

        setContent {
            AegisTheme {
                LockScreen(
                    packageName = packageName,
                    pinManager = pinManager,
                    biometricAvailable = canUseBiometrics(),
                    onUnlocked = {
                        AppLockService.markUnlocked(packageName)
                        finishAndRemoveTask()
                    },
                    onBiometric = { promptBiometrics() },
                    onForgotPin = { confirmDeviceCredential() }
                )
            }
        }
    }

    private fun confirmDeviceCredential() {
        val keyguard = getSystemService(KeyguardManager::class.java)
        val intent = keyguard.createConfirmDeviceCredentialIntent(
            "Reset Aegis PIN",
            "Confirm your device screen lock to remove the app-lock PIN."
        )
        if (intent != null) {
            runCatching { credentialLauncher.launch(intent) }.onFailure {
                Toast.makeText(this, "Could not open device confirmation.", Toast.LENGTH_LONG).show()
            }
        } else {
            Toast.makeText(
                this,
                "No device screen lock is set. Set one in Android settings first.",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    private fun canUseBiometrics(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return false
        if (!prefs.biometricUnlock) return false
        val manager = getSystemService(BiometricManager::class.java) ?: return false
        return manager.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK) ==
            BiometricManager.BIOMETRIC_SUCCESS
    }

    private fun promptBiometrics() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return
        val executor = ContextCompat.getMainExecutor(this)
        val prompt = BiometricPrompt.Builder(this)
            .setTitle("Unlock Aegis")
            .setSubtitle("Confirm your fingerprint to open this app")
            .setNegativeButton("Use PIN", executor) { _, _ -> }
            .build()
        prompt.authenticate(
            CancellationSignal(),
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    AppLockService.markUnlocked(packageName)
                    finishAndRemoveTask()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    if (errorCode != BiometricPrompt.BIOMETRIC_ERROR_USER_CANCELED &&
                        errorCode != BiometricPrompt.BIOMETRIC_ERROR_CANCELED
                    ) {
                        Toast.makeText(
                            this@LockActivity,
                            errString.ifBlank { "Fingerprint not recognised." },
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            }
        )
    }

    companion object {
        const val EXTRA_PACKAGE = "locked_package"
    }
}

@Composable
private fun LockScreen(
    packageName: String,
    pinManager: PinManager,
    biometricAvailable: Boolean,
    onUnlocked: () -> Unit,
    onBiometric: () -> Unit,
    onForgotPin: () -> Unit
) {
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf(false) }
    var checking by remember { mutableStateOf(false) }
    var attempts by remember { mutableIntStateOf(0) }
    var cooldownUntil by remember { mutableLongStateOf(0L) }
    var remaining by remember { mutableIntStateOf(0) }

    val label = remember(packageName) {
        runCatching {
            val pm = com.taha.aegis.AegisApp.instance.packageManager
            pm.getApplicationLabel(pm.getApplicationInfo(packageName, 0)).toString()
        }.getOrDefault(packageName)
    }

    BackHandler(enabled = true) { /* Lock screen cannot be dismissed with back. */ }

    LaunchedEffect(cooldownUntil) {
        while (true) {
            val left = ((cooldownUntil - System.currentTimeMillis()) / 1000L).toInt()
            remaining = max(0, left)
            if (left <= 0) break
            delay(400)
        }
    }

    LaunchedEffect(pin) {
        if (pin.length == 4 && cooldownUntil <= System.currentTimeMillis()) {
            checking = true
            val valid = withContext(Dispatchers.Default) { pinManager.verifyPin(pin) }
            checking = false
            if (valid) {
                onUnlocked()
            } else {
                error = true
                attempts += 1
                pin = ""
                if (attempts >= 5) {
                    cooldownUntil = System.currentTimeMillis() + 30_000
                    attempts = 0
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF0A1420), AegisBg)))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 28.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.weight(1f))

            AppIcon(packageName = packageName, label = label, size = 76.dp)
            Spacer(Modifier.height(20.dp))
            Text(
                text = "Aegis locked this app",
                style = MaterialTheme.typography.labelSmall,
                color = Mint
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.headlineMedium,
                color = Color.White,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(28.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                repeat(4) { index ->
                    val filled = index < pin.length
                    Box(
                        modifier = Modifier
                            .size(15.dp)
                            .clip(CircleShape)
                            .background(if (filled) (if (error) Danger else Mint) else Color.Transparent)
                            .border(
                                width = 1.5.dp,
                                color = if (error) Danger else TextSecondary.copy(alpha = 0.6f),
                                shape = CircleShape
                            )
                    )
                }
            }

            Spacer(Modifier.height(14.dp))
            Text(
                text = when {
                    remaining > 0 -> "Too many attempts. Try again in ${remaining}s."
                    checking -> "Checking…"
                    error -> "Wrong PIN. Try again."
                    else -> "Enter your 4-digit PIN"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = if (error || remaining > 0) Danger else TextSecondary
            )

            Spacer(Modifier.height(24.dp))

            Keypad(
                enabled = remaining == 0 && !checking,
                onDigit = {
                    error = false
                    if (pin.length < 4) pin += it
                },
                onBackspace = { pin = pin.dropLast(1) }
            )

            Spacer(Modifier.weight(1f))

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (biometricAvailable) {
                    TextButton(onClick = onBiometric) {
                        Text("Use fingerprint", color = Mint)
                    }
                }
                TextButton(onClick = onForgotPin) {
                    Text("Forgot PIN?", color = TextSecondary)
                }
            }
        }
    }
}

@Composable
private fun Keypad(
    enabled: Boolean,
    onDigit: (String) -> Unit,
    onBackspace: () -> Unit
) {
    val rows = listOf(
        listOf("1", "2", "3"),
        listOf("4", "5", "6"),
        listOf("7", "8", "9"),
        listOf("", "0", "⌫")
    )
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        rows.forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(22.dp)) {
                row.forEach { key ->
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(CircleShape)
                            .background(if (key.isEmpty()) Color.Transparent else SurfaceHigh.copy(alpha = 0.9f))
                            .clickable(enabled = enabled && key.isNotEmpty()) {
                                when (key) {
                                    "⌫" -> onBackspace()
                                    else -> onDigit(key)
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = key,
                            fontSize = if (key == "⌫") 22.sp else 26.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color.White
                        )
                    }
                }
            }
        }
    }
}

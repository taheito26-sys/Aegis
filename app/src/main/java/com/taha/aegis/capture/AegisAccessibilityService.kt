package com.taha.aegis.capture

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.content.BroadcastReceiver
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.graphics.Rect
import android.graphics.drawable.Icon
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.util.Log
import android.provider.Settings
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.view.Display
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Button
import android.widget.Toast
import androidx.core.content.ContextCompat
import com.taha.aegis.automation.AutoTapStore
import kotlinx.coroutines.flow.MutableStateFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class SecureCapture(
    val packageName: String,
    val uri: Uri?,
    val text: String,
    val at: Long
)

data class PeekResult(
    val pngUri: Uri?,
    val textUri: Uri?,
    val blocked: Boolean,
    val blackRatio: Float,
    val at: Long
)

/**
 * Accessibility service used for "secure capture": Android refuses to give any
 * app the pixels of FLAG_SECURE windows, but the accessibility tree still
 * exposes their text. This service keeps a rolling snapshot of the last window
 * that belongs to another app, then saves it to Documents/Aegis when the user
 * taps the capture button or the Quick Settings tile.
 *
 * "Recents peek" additionally implements the community trick of screenshotting
 * the app-switcher card: open Recents via accessibility, grab the display with
 * AccessibilityService.takeScreenshot (no MediaProjection consent needed) and
 * save it. On devices where the system does not blank the card, this yields a
 * real image; when the card is blacked out the frame is mostly pure black and
 * the service saves the accessible text instead.
 */
class AegisAccessibilityService : AccessibilityService() {

    companion object {
        const val ACTION_CAPTURE = "com.taha.aegis.capture.SECURE_TEXT"
        const val ACTION_AUTOTAP_CHANGED = "com.taha.aegis.capture.AUTO_TAP_CHANGED"
        const val EXTRA_SHOW_AUTOTAP_START = "show_autotap_start"
        const val EXTRA_USE_CACHE = "use_cache"
        private const val SYSTEM_UI = "com.android.systemui"
        private const val LAUNCHER = "com.sec.android.app.launcher"
        private const val SNAPSHOT_DELAY_MS = 300L
        private const val MAX_NODES = 700
        private const val MAX_TEXT = 120_000
        private const val THROTTLE_MS = 600L
        private const val PEEK_SETTLE_MS = 1500L
        private const val PEEK_BLACK_LIMIT = 0.6f

        @Volatile private var instance: AegisAccessibilityService? = null
        val lastCapture = MutableStateFlow<SecureCapture?>(null)
        val lastPeek = MutableStateFlow<PeekResult?>(null)

        @Volatile private var lastForeignPackage: String? = null
        @Volatile private var lastForeignText: String? = null
        @Volatile private var lastForeignAt: Long = 0L
        @Volatile private var lastSnapshotAt: Long = 0L

        fun isConnected(): Boolean = instance != null

        /** Package name of the app whose text is currently cached, if any. */
        fun cachedPackage(): String? = lastForeignPackage

        fun cachedAt(): Long = lastForeignAt

        /**
         * Opens the app switcher, screenshots it and saves the result.
         * Returns false when the service is not connected or the platform
         * predates AccessibilityService.takeScreenshot (API 30).
         */
        fun peekNow(): Boolean {
            val svc = instance ?: return false
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return false
            return svc.captureRecentsPeek()
        }

        fun requestCapture(context: Context, useCache: Boolean = false) {
            context.sendBroadcast(
                Intent(ACTION_CAPTURE)
                    .setPackage(context.packageName)
                    .putExtra(EXTRA_USE_CACHE, useCache)
            )
        }

        fun notifyAutoTapChanged(context: Context) {
            context.sendBroadcast(Intent(ACTION_AUTOTAP_CHANGED).setPackage(context.packageName))
        }

        fun requestAutoTapStart(context: Context) {
            context.sendBroadcast(
                Intent(ACTION_AUTOTAP_CHANGED)
                    .setPackage(context.packageName)
                    .putExtra(EXTRA_SHOW_AUTOTAP_START, true)
            )
        }

        fun isEnabled(context: Context): Boolean {
            val expected = "${context.packageName}/${AegisAccessibilityService::class.java.name}"
            val enabled = runCatching {
                Settings.Secure.getString(
                    context.contentResolver,
                    Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
                )
            }.getOrNull().orEmpty()
            return enabled.split(':').any { it.equals(expected, ignoreCase = true) }
        }
    }

    private var receiver: BroadcastReceiver? = null
    private val autoTapHandler = Handler(Looper.getMainLooper())
    private val autoTapStore by lazy { AutoTapStore(this) }
    private var stopOverlay: View? = null
    private var startOverlayRequested = false
    private val autoTapRunnable = object : Runnable {
        override fun run() = performAutoTap()
    }
    private var nodesThisPass = 0

    /** True while the Recents-peek flow is running. */
    @Volatile private var peekRunning = false

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        Log.i("AegisPeek", "connected, capabilities=${serviceInfo?.capabilities}")
        if (receiver == null) {
            val captureReceiver = object : BroadcastReceiver() {
                override fun onReceive(context: Context?, intent: Intent?) {
                    if (intent?.action == ACTION_CAPTURE) {
                        captureNow(intent.getBooleanExtra(EXTRA_USE_CACHE, false))
                    } else if (intent?.action == ACTION_AUTOTAP_CHANGED) {
                        startOverlayRequested = intent.getBooleanExtra(EXTRA_SHOW_AUTOTAP_START, false)
                        scheduleAutoTap()
                    }
                }
            }
            receiver = captureReceiver
            ContextCompat.registerReceiver(
                this,
                captureReceiver,
                IntentFilter().apply {
                    addAction(ACTION_CAPTURE)
                    addAction(ACTION_AUTOTAP_CHANGED)
                },
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
        }
        scheduleAutoTap()
    }

    override fun onDestroy() {
        autoTapHandler.removeCallbacks(autoTapRunnable)
        removeStopOverlay()
        receiver?.let { runCatching { unregisterReceiver(it) } }
        receiver = null
        instance = null
        super.onDestroy()
    }

    /**
     * Keeps the last foreign window's text in memory. Aegis and SystemUI are
     * ignored so the cache always points at the app the user is inspecting.
     * The snapshot is delayed slightly: on a cold launch the window-state
     * event arrives before the new window is attached, and an immediate
     * rootInActiveWindow would still return the previous app (dropping the
     * event). The launcher is ignored so Recents text never pollutes the
     * cache.
     */
    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val pkg = event?.packageName?.toString().orEmpty()
        if (pkg.isBlank() || pkg == packageName || pkg == SYSTEM_UI || pkg == LAUNCHER) return
        val type = event?.eventType ?: return
        if (type == AccessibilityEvent.TYPE_VIEW_CLICKED &&
            autoTapStore.awaitingTap && pkg == autoTapStore.targetPackage
        ) {
            captureAutoTapTarget(event)
            return
        }
        if (type == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED &&
            pkg == autoTapStore.targetPackage &&
            startOverlayRequested &&
            !autoTapStore.awaitingTap && !autoTapStore.running
        ) {
            showStartOverlay()
        }
        if (type != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED &&
            type != AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED
        ) return
        snapshotHandler.removeCallbacks(snapshotRunnable)
        snapshotHandler.postDelayed(snapshotRunnable, SNAPSHOT_DELAY_MS)
    }

    private fun captureAutoTapTarget(event: AccessibilityEvent) {
        val source = event.source ?: return
        val bounds = Rect()
        source.getBoundsInScreen(bounds)
        source.recycle()
        if (bounds.width() <= 0 || bounds.height() <= 0) return
        autoTapStore.x = bounds.centerX()
        autoTapStore.y = bounds.centerY()
        autoTapStore.awaitingTap = false
        autoTapStore.running = true
        scheduleAutoTap()
        Log.i("AegisAutoTap", "captured target=${autoTapStore.x},${autoTapStore.y} package=${autoTapStore.targetPackage}")
    }

    private val snapshotHandler = Handler(Looper.getMainLooper())
    private val snapshotRunnable = Runnable { takeSnapshot() }

    private fun takeSnapshot() {
        val now = System.currentTimeMillis()
        if (now - lastSnapshotAt < THROTTLE_MS) return
        val root = rootInActiveWindow ?: return
        val rootPkg = root.packageName?.toString().orEmpty()
        if (rootPkg.isBlank() || rootPkg == packageName || rootPkg == SYSTEM_UI ||
            rootPkg == LAUNCHER
        ) return
        lastSnapshotAt = now
        val builder = StringBuilder()
        nodesThisPass = 0
        walk(root, 0, builder)
        if (builder.isNotBlank()) {
            lastForeignPackage = rootPkg
            lastForeignText = builder.toString().take(MAX_TEXT)
            lastForeignAt = now
        }
    }

    override fun onInterrupt() = Unit

    private fun scheduleAutoTap() {
        autoTapHandler.removeCallbacks(autoTapRunnable)
        if (autoTapStore.running && autoTapStore.configured) {
            showStopOverlay()
            autoTapHandler.postDelayed(autoTapRunnable, autoTapStore.intervalHalfSeconds * 500L)
        } else {
            removeStopOverlay()
        }
    }

    private fun showStartOverlay() {
        if (stopOverlay != null) return
        val button = Button(this).apply {
            text = "START AUTO-TAP"
            setTextColor(android.graphics.Color.WHITE)
            setPadding(18, 0, 18, 0)
            setBackgroundColor(android.graphics.Color.rgb(31, 125, 91))
            setOnClickListener {
                startOverlayRequested = false
                autoTapStore.awaitingTap = true
                scheduleAutoTap()
            }
        }
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            android.graphics.PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 24
            y = 180
        }
        runCatching {
            getSystemService(WindowManager::class.java).addView(button, params)
            stopOverlay = button
        }.onFailure { Log.w("AegisAutoTap", "start overlay unavailable", it) }
    }

    private fun showStopOverlay() {
        if (stopOverlay != null) return
        val button = Button(this).apply {
            text = "STOP"
            setTextColor(android.graphics.Color.WHITE)
            setPadding(18, 0, 18, 0)
            setBackgroundColor(android.graphics.Color.rgb(190, 46, 64))
            setOnClickListener {
                autoTapStore.running = false
                autoTapStore.awaitingTap = false
                scheduleAutoTap()
            }
        }
        val metrics = resources.displayMetrics
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            android.graphics.PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = (autoTapStore.x + 48).coerceAtMost(metrics.widthPixels - 160)
            y = (autoTapStore.y - 80).coerceAtLeast(40)
        }
        runCatching {
            getSystemService(WindowManager::class.java).addView(button, params)
            stopOverlay = button
        }.onFailure { Log.w("AegisAutoTap", "stop overlay unavailable", it) }
    }

    private fun removeStopOverlay() {
        val view = stopOverlay ?: return
        stopOverlay = null
        runCatching { getSystemService(WindowManager::class.java).removeView(view) }
    }

    private fun performAutoTap() {
        if (!autoTapStore.running || !autoTapStore.configured) return
        val foregroundPackage = rootInActiveWindow?.packageName?.toString().orEmpty()
        if (foregroundPackage == autoTapStore.targetPackage) {
            val path = Path().apply { moveTo(autoTapStore.x.toFloat(), autoTapStore.y.toFloat()) }
            val gesture = GestureDescription.Builder()
                .addStroke(GestureDescription.StrokeDescription(path, 0L, 40L))
                .build()
            dispatchGesture(gesture, null, null)
        }
        autoTapHandler.postDelayed(autoTapRunnable, autoTapStore.intervalHalfSeconds * 500L)
    }

    /**
     * Community "recents trick": FLAG_SECURE blocks direct capture, but some
     * builds render the app-switcher card without the secure flag, so a
     * screenshot of Recents can contain the protected app's pixels.
     */
    private fun captureRecentsPeek(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return false
        if (peekRunning) return true
        peekRunning = true
        val caps = serviceInfo?.capabilities ?: 0
        Log.i("AegisPeek", "peek start, capabilities=$caps")
        if ((caps and AccessibilityServiceInfo.CAPABILITY_CAN_TAKE_SCREENSHOT) == 0) {
            Log.w("AegisPeek", "CAPABILITY_CAN_TAKE_SCREENSHOT missing (caps=$caps)")
        }
        val opened = performGlobalAction(GLOBAL_ACTION_RECENTS)
        Log.i("AegisPeek", "recents opened=$opened")
        if (!opened) {
            peekRunning = false
            return false
        }
        Handler(Looper.getMainLooper()).postDelayed({ grabPeekScreenshot() }, PEEK_SETTLE_MS)
        return true
    }

    private fun grabPeekScreenshot() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            peekRunning = false
            return
        }
        try {
        takeScreenshot(Display.DEFAULT_DISPLAY, mainExecutor,
            object : AccessibilityService.TakeScreenshotCallback {
                override fun onSuccess(result: AccessibilityService.ScreenshotResult) {
                    Log.i("AegisPeek", "screenshot ok")
                    val buffer = result.hardwareBuffer
                    val bitmap = try {
                        Bitmap.wrapHardwareBuffer(buffer, result.colorSpace)
                            ?.copy(Bitmap.Config.ARGB_8888, false)
                    } finally {
                        runCatching { buffer.close() }
                    }
                    Handler(Looper.getMainLooper()).postDelayed(
                        { performGlobalAction(GLOBAL_ACTION_BACK) }, 150
                    )
                    if (bitmap == null) {
                        lastPeek.value = PeekResult(null, null, false, 0f, System.currentTimeMillis())
                        peekRunning = false
                        return
                    }
                    val ratio = blackRatio(bitmap)
                    val pngUri = SecureCaptureStore.savePng(this@AegisAccessibilityService, bitmap)
                    // A card that is truly blanked is mostly black; dark video
                    // frames sit well under this. Always keep the PNG anyway.
                    val blocked = ratio > PEEK_BLACK_LIMIT
                    val textUri = saveTextFallback()
                    Log.i("AegisPeek", "saved png=$pngUri text=$textUri black=${(ratio * 100).toInt()}%")
                    lastPeek.value = PeekResult(
                        pngUri, textUri, blocked, ratio, System.currentTimeMillis()
                    )
                    peekRunning = false
                }

                override fun onFailure(errorCode: Int) {
                    Log.e("AegisPeek", "screenshot failed, code=$errorCode")
                    Handler(Looper.getMainLooper()).postDelayed(
                        { performGlobalAction(GLOBAL_ACTION_BACK) }, 150
                    )
                    lastPeek.value = PeekResult(null, null, false, -1f, System.currentTimeMillis())
                    peekRunning = false
                }
            })
        } catch (t: Throwable) {
            Log.e("AegisPeek", "takeScreenshot threw", t)
            runCatching { performGlobalAction(GLOBAL_ACTION_BACK) }
            lastPeek.value = PeekResult(null, null, false, -1f, System.currentTimeMillis())
            peekRunning = false
        }
    }

    /** Share of sampled pixels that are exactly black (secure layers). */
    private fun blackRatio(bitmap: Bitmap): Float {
        var total = 0
        var black = 0
        var y = 0
        while (y < bitmap.height) {
            var x = 0
            while (x < bitmap.width) {
                total++
                if ((bitmap.getPixel(x, y) and 0x00FFFFFF) == 0) black++
                x += 6
            }
            y += 6
        }
        return if (total == 0) 0f else black.toFloat() / total
    }

    private fun saveTextFallback(): Uri? = captureNow(useCache = true)

    private fun captureNow(useCache: Boolean): Uri? {
        val liveRoot = rootInActiveWindow
        val livePkg = liveRoot?.packageName?.toString().orEmpty()
        val liveIsForeign = !useCache && liveRoot != null &&
            livePkg.isNotBlank() && livePkg != packageName && livePkg != SYSTEM_UI &&
            livePkg != LAUNCHER

        val packageName: String
        val text: String
        val seenAt: Long
        if (liveIsForeign) {
            val builder = StringBuilder()
            nodesThisPass = 0
            walk(liveRoot, 0, builder)
            packageName = livePkg
            text = builder.toString().take(MAX_TEXT)
            seenAt = System.currentTimeMillis()
            lastForeignPackage = packageName
            lastForeignText = text
            lastForeignAt = seenAt
        } else {
            packageName = lastForeignPackage ?: ""
            text = lastForeignText ?: ""
            seenAt = lastForeignAt
        }

        val stamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
        val builder = StringBuilder()
        builder.appendLine("# Aegis secure capture")
        builder.appendLine("Package: ${packageName.ifBlank { "none yet" }}")
        builder.appendLine("Captured: $stamp")
        if (seenAt > 0) {
            builder.appendLine(
                "Window seen: " + SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date(seenAt))
            )
        }
        builder.appendLine("Note: FLAG_SECURE blocks pixels; this snapshot contains the accessible text.")
        builder.appendLine("---")
        if (text.isBlank()) {
            builder.appendLine("No other app window has been seen yet. Open the app you want, then tap the button or the Aegis capture tile.")
        } else {
            builder.append(text)
        }
        val body = builder.toString()
        val uri = SecureCaptureStore.saveText(this, body)
        lastCapture.value = SecureCapture(packageName, uri, body, System.currentTimeMillis())
        return uri
    }

    private fun walk(node: AccessibilityNodeInfo?, depth: Int, builder: StringBuilder) {
        if (node == null || nodesThisPass >= MAX_NODES || builder.length >= MAX_TEXT) return
        nodesThisPass++
        val label = when {
            node.isPassword -> "\u2022\u2022\u2022\u2022\u2022\u2022"
            !node.text.isNullOrBlank() -> node.text.toString()
            !node.contentDescription.isNullOrBlank() -> node.contentDescription.toString()
            else -> null
        }
        if (!label.isNullOrBlank()) {
            builder.appendLine("  ".repeat(depth.coerceAtMost(8)) + label)
        }
        for (index in 0 until node.childCount) {
            walk(node.getChild(index), depth + 1, builder)
        }
    }
}

/**
 * Quick Settings tile: pull down the shade while the target app is open and
 * tap "Aegis capture" to save that app's text without switching back.
 */
class SecureCaptureTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        val tile = qsTile ?: return
        tile.state = if (AegisAccessibilityService.isConnected()) Tile.STATE_ACTIVE else Tile.STATE_UNAVAILABLE
        tile.label = "Aegis capture"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = AegisAccessibilityService.cachedPackage()?.let { "Last: $it" } ?: "Open a protected app first"
        }
        tile.updateTile()
    }

    override fun onClick() {
        super.onClick()
        if (!AegisAccessibilityService.isConnected()) {
            Toast.makeText(this, "Enable Aegis secure capture in Accessibility first.", Toast.LENGTH_LONG).show()
            return
        }
        AegisAccessibilityService.requestCapture(this, useCache = true)
        Toast.makeText(this, "Aegis: text snapshot saved to Documents/Aegis", Toast.LENGTH_SHORT).show()
    }
}

object SecureCaptureStore {

    fun savePng(context: Context, bitmap: Bitmap): Uri? {
        val name = "peek-" + SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date()) + ".png"
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(MediaStore.MediaColumns.MIME_TYPE, "image/png")
            put(MediaStore.MediaColumns.RELATIVE_PATH, "Pictures/Aegis")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
        }
        return runCatching {
            val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            } else {
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI
            }
            val uri = context.contentResolver.insert(collection, values) ?: return null
            context.contentResolver.openOutputStream(uri)?.use {
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                context.contentResolver.update(
                    uri,
                    ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) },
                    null,
                    null
                )
            }
            uri
        }.getOrNull()
    }

    fun saveText(context: Context, text: String): Uri? {
        val name = "secure-" + SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date()) + ".txt"
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(MediaStore.MediaColumns.MIME_TYPE, "text/plain")
            put(MediaStore.MediaColumns.RELATIVE_PATH, "Documents/Aegis")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
        }
        return runCatching {
            val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            } else {
                MediaStore.Files.getContentUri("external")
            }
            val uri = context.contentResolver.insert(collection, values) ?: return null
            context.contentResolver.openOutputStream(uri)?.use { it.write(text.toByteArray()) }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                context.contentResolver.update(
                    uri,
                    ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) },
                    null,
                    null
                )
            }
            uri
        }.getOrNull()
    }
}

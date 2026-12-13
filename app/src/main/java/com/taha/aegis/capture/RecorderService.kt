package com.taha.aegis.capture

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.app.Activity
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.MediaRecorder
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import android.util.DisplayMetrics
import android.util.Log
import android.view.WindowManager
import androidx.core.app.NotificationCompat
import com.taha.aegis.MainActivity
import kotlinx.coroutines.flow.MutableStateFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Foreground service that owns the MediaProjection session for screen recording
 * and one-shot screenshots. Android 14+ requires the foreground service to be
 * running (type mediaProjection) before getMediaProjection is called.
 */
class RecorderService : Service() {

    companion object {
        private const val TAG = "AegisRecorder"
        const val ACTION_START = "com.taha.aegis.capture.START"
        const val ACTION_STOP = "com.taha.aegis.capture.STOP"
        const val ACTION_SHOT = "com.taha.aegis.capture.SHOT"
        const val EXTRA_CODE = "code"
        const val EXTRA_DATA = "data"
        const val EXTRA_MIC = "mic"
        private const val CHANNEL = "aegis_capture"
        private const val NOTIF_ID = 41

        val recording = MutableStateFlow(false)
        val lastSaved = MutableStateFlow<String?>(null)
        val lastError = MutableStateFlow<String?>(null)

        fun startRecording(context: Context, code: Int, data: Intent, mic: Boolean) {
            val intent = Intent(context, RecorderService::class.java)
                .setAction(ACTION_START)
                .putExtra(EXTRA_CODE, code)
                .putExtra(EXTRA_DATA, data)
                .putExtra(EXTRA_MIC, mic)
            context.startForegroundService(intent)
        }

        fun takeScreenshot(context: Context, code: Int, data: Intent) {
            val intent = Intent(context, RecorderService::class.java)
                .setAction(ACTION_SHOT)
                .putExtra(EXTRA_CODE, code)
                .putExtra(EXTRA_DATA, data)
            context.startForegroundService(intent)
        }

        fun stop(context: Context) {
            context.startService(
                Intent(context, RecorderService::class.java).setAction(ACTION_STOP)
            )
        }
    }

    private var projection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var recorder: MediaRecorder? = null
    private var outputUri: Uri? = null
    private var outputFile: ParcelFileDescriptor? = null
    private var stopping = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        Log.d(
            TAG,
            "onStartCommand action=${intent?.action} code=${intent?.getIntExtra(EXTRA_CODE, -1)} " +
                "hasData=${intent?.hasExtra(EXTRA_DATA)}"
        )
        when (intent?.action) {
            ACTION_START -> {
                startForegroundCompat("Recording your screen")
                beginRecording(intent)
            }
            ACTION_SHOT -> {
                startForegroundCompat("Capturing the screen")
                beginScreenshot(intent)
            }
            ACTION_STOP -> {
                finishRecording()
                stopSelf()
            }
            else -> stopSelf()
        }
        return START_NOT_STICKY
    }

    private fun startForegroundCompat(text: String) {
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL, "Screen capture", NotificationManager.IMPORTANCE_LOW)
        )
        val open = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )
        val stop = PendingIntent.getService(
            this, 1,
            Intent(this, RecorderService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.presence_video_online)
            .setContentTitle("Aegis screen capture")
            .setContentText(text)
            .setOngoing(true)
            .addAction(0, "Stop", stop)
            .setContentIntent(open)
            .build()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIF_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION)
        } else {
            startForeground(NOTIF_ID, notification)
        }
        Log.d(TAG, "foreground started")
    }

    @Suppress("DEPRECATION")
    private fun resultData(intent: Intent): Intent? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(EXTRA_DATA, Intent::class.java)
        } else {
            intent.getParcelableExtra(EXTRA_DATA)
        }

    private fun displayMetrics(): DisplayMetrics {
        val metrics = DisplayMetrics()
        val windowManager = getSystemService(WindowManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bounds = windowManager.maximumWindowMetrics.bounds
            metrics.widthPixels = bounds.width()
            metrics.heightPixels = bounds.height()
        } else {
            windowManager.defaultDisplay.getRealMetrics(metrics)
        }
        metrics.densityDpi = resources.displayMetrics.densityDpi
        metrics.widthPixels = metrics.widthPixels / 2 * 2
        metrics.heightPixels = metrics.heightPixels / 2 * 2
        return metrics
    }

    private fun acquireProjection(intent: Intent): MediaProjection? {
        // Activity.RESULT_OK is -1, so never compare against -1 to mean "missing".
        val code = intent.getIntExtra(EXTRA_CODE, Activity.RESULT_CANCELED)
        val data = resultData(intent)
        if (code != Activity.RESULT_OK) {
            lastError.value = "Screen capture consent was not granted (result=$code)."
            Log.e(TAG, "consent not granted, result=$code")
            return null
        }
        if (data == null) {
            lastError.value = "Screen capture consent data missing."
            Log.e(TAG, "missing consent data")
            return null
        }
        val manager = getSystemService(MediaProjectionManager::class.java)
        val acquired = try {
            manager.getMediaProjection(code, data)
        } catch (error: Exception) {
            lastError.value = "getMediaProjection failed: ${error.javaClass.simpleName}: ${error.message}"
            Log.e(TAG, "getMediaProjection failed", error)
            null
        } ?: return null
        acquired.registerCallback(object : MediaProjection.Callback() {
            override fun onStop() {
                Log.d(TAG, "projection stopped by system")
                if (recording.value) finishRecording()
            }
        }, Handler(mainLooper))
        projection = acquired
        Log.d(TAG, "projection acquired")
        return acquired
    }

    private fun beginRecording(intent: Intent) {
        val activeProjection = acquireProjection(intent)
        if (activeProjection == null) {
            if (lastError.value == null) lastError.value = "Screen capture permission was not granted."
            stopSelf()
            return
        }
        val mic = intent.getBooleanExtra(EXTRA_MIC, false)
        val metrics = displayMetrics()
        val name = "rec-" + SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date()) + ".mp4"
        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, name)
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/Aegis")
            put(MediaStore.Video.Media.IS_PENDING, 1)
        }
        val uri = contentResolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
        if (uri == null) {
            lastError.value = "Could not create the recording file."
            stopSelf()
            return
        }
        outputUri = uri
        outputFile = contentResolver.openFileDescriptor(uri, "w")
        if (outputFile == null) {
            lastError.value = "Could not open the recording file."
            stopSelf()
            return
        }
        runCatching {
            recorder = (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(this)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }).apply {
                setVideoSource(MediaRecorder.VideoSource.SURFACE)
                if (mic) setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setVideoEncoder(MediaRecorder.VideoEncoder.H264)
                if (mic) setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setVideoSize(metrics.widthPixels, metrics.heightPixels)
                setVideoFrameRate(30)
                setVideoEncodingBitRate(8_000_000)
                setOutputFile(outputFile!!.fileDescriptor)
                prepare()
            }
            virtualDisplay = activeProjection.createVirtualDisplay(
                "aegis-recording",
                metrics.widthPixels,
                metrics.heightPixels,
                metrics.densityDpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                recorder?.surface,
                null,
                null
            )
            recorder?.start()
            recording.value = true
            Log.d(TAG, "recording started")
        }.onFailure {
            lastError.value = "Recorder failed: ${it.message}"
            Log.e(TAG, "recorder failed", it)
            finishRecording()
            stopSelf()
        }
    }

    private fun beginScreenshot(intent: Intent) {
        val activeProjection = acquireProjection(intent)
        if (activeProjection == null) {
            if (lastError.value == null) lastError.value = "Screen capture permission was not granted."
            stopSelf()
            return
        }
        val metrics = displayMetrics()
        val reader = ImageReader.newInstance(
            metrics.widthPixels,
            metrics.heightPixels,
            PixelFormat.RGBA_8888,
            2
        )
        val thread = HandlerThread("aegis-screenshot").apply { start() }
        reader.setOnImageAvailableListener({ source ->
            val image = runCatching { source.acquireLatestImage() }.getOrNull()
            if (image == null) return@setOnImageAvailableListener
            Log.d(TAG, "screenshot frame received")
            try {
                val plane = image.planes[0]
                val rowStride = plane.rowStride
                val pixelStride = plane.pixelStride
                val rowPadding = rowStride - pixelStride * metrics.widthPixels
                val padded = Bitmap.createBitmap(
                    metrics.widthPixels + rowPadding / pixelStride,
                    metrics.heightPixels,
                    Bitmap.Config.ARGB_8888
                )
                padded.copyPixelsFromBuffer(plane.buffer)
                val cropped = Bitmap.createBitmap(padded, 0, 0, metrics.widthPixels, metrics.heightPixels)
                saveScreenshot(cropped)
                cropped.recycle()
                padded.recycle()
            } finally {
                image.close()
                source.close()
                thread.quitSafely()
                virtualDisplay?.release()
                virtualDisplay = null
                projection?.stop()
                projection = null
                stopSelf()
            }
        }, Handler(thread.looper))
        Log.d(TAG, "screenshot virtual display ${metrics.widthPixels}x${metrics.heightPixels}")
        virtualDisplay = activeProjection.createVirtualDisplay(
            "aegis-screenshot",
            metrics.widthPixels,
            metrics.heightPixels,
            metrics.densityDpi,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
            reader.surface,
            null,
            null
        )
        Log.d(TAG, "screenshot display created: ${virtualDisplay != null}")
    }

    private fun saveScreenshot(bitmap: Bitmap) {
        val name = "shot-" + SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date()) + ".png"
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, name)
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/Aegis")
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
        runCatching {
            val uri = contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: return
            contentResolver.openOutputStream(uri)?.use { stream ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
            }
            contentResolver.update(
                uri,
                ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) },
                null,
                null
            )
            lastSaved.value = "Screenshot saved to Pictures/Aegis"
            Log.d(TAG, "screenshot saved: $uri")
        }.onFailure {
            lastError.value = "Screenshot failed: ${it.message}"
            Log.e(TAG, "screenshot save failed", it)
        }
    }

    private fun finishRecording() {
        if (stopping) return
        stopping = true
        runCatching { recorder?.stop() }
        runCatching { recorder?.release() }
        recorder = null
        virtualDisplay?.release()
        virtualDisplay = null
        runCatching { outputFile?.close() }
        outputFile = null
        runCatching { projection?.stop() }
        projection = null
        outputUri?.let { uri ->
            runCatching {
                contentResolver.update(
                    uri,
                    ContentValues().apply { put(MediaStore.Video.Media.IS_PENDING, 0) },
                    null,
                    null
                )
            }
            lastSaved.value = "Recording saved to Movies/Aegis"
            Log.d(TAG, "recording saved: $uri")
        }
        outputUri = null
        recording.value = false
        stopping = false
    }
}

package com.mindtrace.app.service

import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.IBinder
import android.util.DisplayMetrics
import android.util.Log
import android.view.WindowManager
import androidx.core.app.NotificationCompat
import com.mindtrace.app.R
import com.mindtrace.app.core.time.TimeProvider
import com.mindtrace.app.data.local.entity.ScreenRecord
import com.mindtrace.app.data.repository.ScreenRecordRepository
import com.mindtrace.app.data.repository.SettingsRepository
import com.mindtrace.app.data.repository.monitor.MonitoringRepository
import com.mindtrace.app.ocr.OcrProcessor
import com.mindtrace.app.ocr.PrivacyFilter
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * 后台截屏服务 - ForegroundService (mediaProjection)
 * 定时截屏 → OCR 提取文字 → 隐私清洗 → 存入 Room → 回收 Bitmap
 */
@AndroidEntryPoint
class ScreenCaptureService : Service() {

    companion object {
        private const val TAG = "ScreenCaptureService"
        private const val CHANNEL_ID = "mindtrace_capture_channel"
        private const val NOTIFICATION_ID = 1001
        private const val DEFAULT_CAPTURE_INTERVAL_MS = 15_000L

        const val EXTRA_RESULT_CODE = "result_code"
        const val EXTRA_RESULT_DATA = "result_data"

        fun createIntent(context: Context, resultCode: Int, data: Intent): Intent {
            return Intent(context, ScreenCaptureService::class.java).apply {
                putExtra(EXTRA_RESULT_CODE, resultCode)
                putExtra(EXTRA_RESULT_DATA, data)
            }
        }
    }

    @Inject lateinit var ocrProcessor: OcrProcessor
    @Inject lateinit var repository: ScreenRecordRepository
    @Inject lateinit var settingsRepository: SettingsRepository
    @Inject lateinit var monitoringRepository: MonitoringRepository
    @Inject lateinit var timeProvider: TimeProvider

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private var mediaProjection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var imageReader: ImageReader? = null
    private var captureLoopStarted = false

    // 用于去重：缓存上次文本内容
    private var lastTextRaw: String = ""

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // ForegroundService 必须尽快进入前台，否则会触发 RemoteServiceException
        startForeground(NOTIFICATION_ID, buildNotification())

        val resultCode = intent?.getIntExtra(EXTRA_RESULT_CODE, Activity.RESULT_CANCELED)
        val resultData = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent?.getParcelableExtra(EXTRA_RESULT_DATA, Intent::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent?.getParcelableExtra(EXTRA_RESULT_DATA)
        }

        if (resultCode != Activity.RESULT_OK || resultData == null) {
            Log.e(TAG, "Invalid result code or data")
            serviceScope.launch {
                val now = timeProvider.now()
                monitoringRepository.markError(now, "Invalid result code or data")
                monitoringRepository.appendLog(now, TAG, "Service start failed: invalid projection data")
                monitoringRepository.setServiceRunning(now, running = false)
            }
            stopSelf()
            return START_NOT_STICKY
        }

        // 初始化 MediaProjection
        val projectionManager = getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        mediaProjection = projectionManager.getMediaProjection(resultCode, resultData)

        // 初始化 OCR 引擎
        ocrProcessor.initialize()
        serviceScope.launch {
            val now = timeProvider.now()
            monitoringRepository.setServiceRunning(now, running = true)
            monitoringRepository.appendLog(now, TAG, "Service started")
        }

        // 开始定时截屏循环
        if (!captureLoopStarted) {
            startCaptureLoop()
            captureLoopStarted = true
        }

        // MediaProjection 授权不可自动恢复，避免系统重启服务后进入无效状态
        return START_NOT_STICKY
    }

    /**
     * 定时截屏主循环
     */
    private fun startCaptureLoop() {
        serviceScope.launch {
            while (true) {
                try {
                    val now = timeProvider.now()
                    monitoringRepository.heartbeat(now)
                    
                    // Cleanup old records
                    val retentionDays = runCatching { settingsRepository.retentionDaysFlow.first() }.getOrDefault(3)
                    repository.cleanupOldRecords(now, retentionDays)
                    
                    captureAndProcess()
                } catch (e: Exception) {
                    Log.e(TAG, "Capture cycle error", e)
                    val now = timeProvider.now()
                    monitoringRepository.markError(now, e.message ?: "Capture cycle error")
                    monitoringRepository.appendLog(now, TAG, "Capture cycle error: ${e.message}")
                }
                val intervalMs = runCatching {
                    settingsRepository.captureIntervalSecondsFlow.first().coerceAtLeast(5) * 1000L
                }.getOrDefault(DEFAULT_CAPTURE_INTERVAL_MS)
                delay(intervalMs)
            }
        }
    }

    private var lastImagePath: String? = null

    /**
     * 执行一次截屏并处理
     */
    private suspend fun captureAndProcess() {
        val bitmap = captureScreen() ?: return

        try {
            // OCR 识别
            val rawText = ocrProcessor.recognize(bitmap)
            if (rawText.isBlank()) {
                Log.d(TAG, "OCR returned empty text, skipping")
                val now = timeProvider.now()
                monitoringRepository.appendLog(now, TAG, "OCR returned empty text")
                return
            }

            val isSimilar = isSimilar(rawText)
            val now = timeProvider.now()
            
            val imagePath: String?
            val isReused: Boolean

            if (isSimilar && lastImagePath != null) {
                Log.d(TAG, "Content similar to last capture, reusing image")
                imagePath = lastImagePath
                isReused = true
            } else {
                // 保存图片
                val traceDir = java.io.File(filesDir, "traces").apply { mkdirs() }
                val imageFile = java.io.File(traceDir, "trace_${System.currentTimeMillis()}.jpg")
                java.io.FileOutputStream(imageFile).use { out ->
                    bitmap.compress(Bitmap.CompressFormat.JPEG, 60, out)
                }
                imagePath = imageFile.absolutePath
                lastImagePath = imagePath
                isReused = false
            }

            lastTextRaw = rawText

            // 隐私清洗
            val cleanedText = PrivacyFilter.filter(rawText)

            // 存入数据库
            val record = ScreenRecord(
                timestamp = now,
                rawText = cleanedText,
                imagePath = imagePath,
                isReused = isReused
            )
            repository.insert(record)
            monitoringRepository.markCaptureSuccess(now)

            Log.d(TAG, "Record saved: ${cleanedText.take(50)}... -> $imagePath (reused: $isReused)")
            monitoringRepository.appendLog(now, TAG, "Captured ${if (isReused) "reused " else ""}screen content")
        } finally {
            // 立即回收 Bitmap
            bitmap.recycle()
        }
    }

    /**
     * 截屏 - 使用 MediaProjection + VirtualDisplay
     */
    private fun captureScreen(): Bitmap? {
        val projection = mediaProjection ?: return null

        val windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        val display = windowManager.defaultDisplay
        val metrics = DisplayMetrics()
        @Suppress("DEPRECATION")
        display.getRealMetrics(metrics)

        val width = metrics.widthPixels
        val height = metrics.heightPixels
        val density = metrics.densityDpi

        val reader = ImageReader.newInstance(width, height, PixelFormat.RGBA_8888, 2)

        val vd = projection.createVirtualDisplay(
            "MindTrace",
            width, height, density,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
            reader.surface,
            null, null
        )

        // 等待截屏完成
        Thread.sleep(300)

        val image = reader.acquireLatestImage()
        val bitmap = if (image != null) {
            val planes = image.planes
            val buffer = planes[0].buffer
            val pixelStride = planes[0].pixelStride
            val rowStride = planes[0].rowStride
            val rowPadding = rowStride - pixelStride * width

            val bmp = Bitmap.createBitmap(
                width + rowPadding / pixelStride,
                height,
                Bitmap.Config.ARGB_8888
            )
            bmp.copyPixelsFromBuffer(buffer)
            image.close()

            // 裁剪多余的 padding
            if (rowPadding > 0) {
                val cropped = Bitmap.createBitmap(bmp, 0, 0, width, height)
                bmp.recycle()
                cropped
            } else {
                bmp
            }
        } else {
            null
        }

        vd.release()
        reader.close()

        return bitmap
    }

    /**
     * 相似度判断 - 基于 2-gram Jaccard 的文本相似度比较
     * 忽略数字、空白符和常见连接符，增强抗噪能力
     */
    private fun isSimilar(currentText: String): Boolean {
        if (lastTextRaw.isEmpty()) return false

        val normalize = { s: String -> s.replace(Regex("[\\d\\s:./-]"), "").lowercase() }
        val normOld = normalize(lastTextRaw)
        val normNew = normalize(currentText)

        if (normOld.isEmpty() && normNew.isEmpty()) return true
        if (normOld.isEmpty() || normNew.isEmpty()) return false

        val set1 = normOld.windowed(2).toSet()
        val set2 = normNew.windowed(2).toSet()
        if (set1.isEmpty() && set2.isEmpty()) return true
        if (set1.isEmpty() || set2.isEmpty()) return false

        val intersection = set1.intersect(set2).size
        val union = set1.union(set2).size
        val similarity = intersection.toDouble() / union

        return similarity > 0.90
    }

    // ==================== Notification ====================

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "手机记录仪",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "手机记录仪后台屏幕记录服务"
        }
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(channel)
    }

    private fun buildNotification(): Notification {
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("手机记录仪记录中")
            .setContentText("正在后台记录屏幕内容...")
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setOngoing(true)
            .build()
    }

    // ==================== Lifecycle ====================

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.launch {
            val now = timeProvider.now()
            monitoringRepository.setServiceRunning(now, running = false)
            monitoringRepository.appendLog(now, TAG, "Service destroyed")
        }
        serviceScope.cancel()
        virtualDisplay?.release()
        imageReader?.close()
        mediaProjection?.stop()
        Log.d(TAG, "ScreenCaptureService destroyed")
    }
}

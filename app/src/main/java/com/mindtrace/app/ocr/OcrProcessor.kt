package com.mindtrace.app.ocr

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * OCR 处理器 - 封装 RapidOCR 调用
 * 输入 Bitmap，输出提取的文本字符串
 */
@Singleton
class OcrProcessor @Inject constructor(
    @ApplicationContext private val context: Context
) {
    companion object {
        private const val TAG = "OcrProcessor"
    }

    private var ocrEngine: com.benjaminwan.ocrlibrary.OcrEngine? = null
    private var isInitialized = false

    /**
     * 初始化 OCR 引擎 (懒加载)
     */
    @Synchronized
    fun initialize() {
        if (isInitialized) return
        try {
            ocrEngine = com.benjaminwan.ocrlibrary.OcrEngine(context)
            isInitialized = true
            Log.d(TAG, "RapidOCR engine initialized successfully")
        } catch (e: Exception) {
            Log.e(TAG, "Failed to initialize RapidOCR engine", e)
        }
    }

    /**
     * 对 Bitmap 执行 OCR 文字识别
     * @param bitmap 待识别的屏幕截图
     * @return 提取的文本，失败则返回空字符串
     */
    fun recognize(bitmap: Bitmap): String {
        if (!isInitialized) {
            initialize()
        }
        return try {
            val engine = ocrEngine ?: run {
                Log.e(TAG, "OCR engine is null after initialization")
                return ""
            }
            val boxBitmap = Bitmap.createBitmap(bitmap.width, bitmap.height, Bitmap.Config.ARGB_8888)
            val result = engine.detect(bitmap, boxBitmap, 0)
            result.strRes.ifBlank { "" }
        } catch (e: Exception) {
            Log.e(TAG, "OCR recognition failed", e)
            ""
        }
    }
}

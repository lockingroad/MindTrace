package com.mindtrace.app

import android.app.Activity
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.lifecycleScope
import androidx.navigation.compose.rememberNavController
import com.mindtrace.app.core.time.TimeProvider
import com.mindtrace.app.data.repository.monitor.MonitoringRepository
import com.mindtrace.app.service.ScreenCaptureService
import com.mindtrace.app.ui.navigation.NavGraph
import com.mindtrace.app.ui.theme.MobileRecorderTheme
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * 主 Activity - Hilt 入口点
 * 处理 MediaProjection 权限请求和服务控制
 */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject lateinit var monitoringRepository: MonitoringRepository
    @Inject lateinit var timeProvider: TimeProvider

    // MediaProjection 权限请求启动器
    private val mediaProjectionLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK && result.data != null) {
            startCaptureService(result.resultCode, result.data!!)
        } else {
            Toast.makeText(this, "截屏权限被拒绝", Toast.LENGTH_SHORT).show()
            lifecycleScope.launch {
                val now = timeProvider.now()
                monitoringRepository.markError(now, "用户拒绝截屏权限")
                monitoringRepository.appendLog(now, "MainActivity", "MediaProjection permission denied")
            }
        }
    }

    // 通知权限请求 (Android 13+)
    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (!isGranted) {
            Toast.makeText(this, "需要通知权限才能运行后台服务", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // 请求通知权限 (Android 13+)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        }

        setContent {
            MobileRecorderTheme {
                val navController = rememberNavController()
                NavGraph(
                    navController = navController,
                    onToggleService = { enabled ->
                        if (enabled) {
                            requestMediaProjection()
                        } else {
                            stopCaptureService()
                        }
                    },
                    onRequestStartListening = {
                        requestMediaProjection()
                    }
                )
            }
        }
    }

    /**
     * 请求 MediaProjection 权限
     */
    private fun requestMediaProjection() {
        val projectionManager = getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        mediaProjectionLauncher.launch(projectionManager.createScreenCaptureIntent())
    }

    /**
     * 启动截屏服务
     */
    private fun startCaptureService(resultCode: Int, data: Intent) {
        val serviceIntent = ScreenCaptureService.createIntent(this, resultCode, data)
        startForegroundService(serviceIntent)
        Toast.makeText(this, "后台记录已开启", Toast.LENGTH_SHORT).show()
        lifecycleScope.launch {
            val now = timeProvider.now()
            monitoringRepository.appendLog(now, "MainActivity", "Requested service start")
        }
    }

    /**
     * 停止截屏服务
     */
    private fun stopCaptureService() {
        val serviceIntent = Intent(this, ScreenCaptureService::class.java)
        stopService(serviceIntent)
        Toast.makeText(this, "后台记录已关闭", Toast.LENGTH_SHORT).show()
        lifecycleScope.launch {
            val now = timeProvider.now()
            monitoringRepository.setServiceRunning(now, running = false)
            monitoringRepository.appendLog(now, "MainActivity", "Requested service stop")
        }
    }
}

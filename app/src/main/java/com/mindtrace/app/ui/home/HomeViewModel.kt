package com.mindtrace.app.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mindtrace.app.core.time.TimeProvider
import com.mindtrace.app.data.local.entity.DailyArchive
import com.mindtrace.app.data.local.entity.RuntimeStatus
import com.mindtrace.app.data.local.entity.ScreenRecord
import com.mindtrace.app.data.local.entity.StatusLog
import com.mindtrace.app.data.repository.AiRepository
import com.mindtrace.app.data.repository.ScreenRecordRepository
import com.mindtrace.app.data.repository.SettingsRepository
import com.mindtrace.app.data.repository.monitor.MonitoringRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

private const val LIVE_WINDOW_MS = 15 * 60 * 1000L

/**
 * 主页 ViewModel - 管理实时流、每日归档和 AI 分析状态
 */
@HiltViewModel
class HomeViewModel @Inject constructor(
    private val recordRepository: ScreenRecordRepository,
    private val aiRepository: AiRepository,
    private val settingsRepository: SettingsRepository,
    private val monitoringRepository: MonitoringRepository,
    private val timeProvider: TimeProvider
) : ViewModel() {
    init {
        viewModelScope.launch {
            recordRepository.refreshDailyArchiveForTimestamp(timeProvider.now())
        }
    }

    private val _feedMode = MutableStateFlow(FeedMode.LIVE)
    val feedMode: StateFlow<FeedMode> = _feedMode.asStateFlow()

    private val _selectedArchiveDay = MutableStateFlow<Long?>(null)
    val selectedArchiveDay: StateFlow<Long?> = _selectedArchiveDay.asStateFlow()

    val liveRecords: StateFlow<List<ScreenRecord>> = recordRepository
        .getLiveRecordsFlow(nowProvider = { timeProvider.now() }, windowMs = LIVE_WINDOW_MS)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val todayRecords: StateFlow<List<ScreenRecord>> = recordRepository
        .getTodayRecordsFlow(nowProvider = { timeProvider.now() })
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val dailyArchives: StateFlow<List<DailyArchive>> = recordRepository
        .getDailyArchivesFlow()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val runtimeStatus: StateFlow<RuntimeStatus> = monitoringRepository
        .getRuntimeStatusFlow()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), RuntimeStatus())

    val statusLogs: StateFlow<List<StatusLog>> = monitoringRepository
        .getRecentLogsFlow()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val totalRecordCount: StateFlow<Int> = monitoringRepository
        .getRecordCountFlow()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val totalStatusLogCount: StateFlow<Int> = monitoringRepository
        .getLogCountFlow()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    private val _analysisState = MutableStateFlow<AnalysisState>(AnalysisState.Idle)
    val analysisState: StateFlow<AnalysisState> = _analysisState.asStateFlow()

    fun setFeedMode(mode: FeedMode) {
        _feedMode.value = mode
    }

    fun selectArchive(dayStart: Long) {
        _selectedArchiveDay.value = dayStart
    }

    /**
     * 按当前模式触发 AI 分析
     */
    fun generateReport() {
        viewModelScope.launch {
            _analysisState.value = AnalysisState.Loading

            try {
                val apiKey = settingsRepository.apiKeyFlow.first()
                if (apiKey.isBlank()) {
                    _analysisState.value = AnalysisState.Error("请先在设置中填写 API Key")
                    return@launch
                }

                val now = timeProvider.now()
                val mode = _feedMode.value
                val records = when (mode) {
                    FeedMode.LIVE -> recordRepository.getRecentRecords(now, LIVE_WINDOW_MS)
                    FeedMode.TODAY -> recordRepository.getTodayRecords(now)
                    FeedMode.ARCHIVE -> {
                        val selectedDay = _selectedArchiveDay.value
                            ?: dailyArchives.value.firstOrNull()?.dayStart
                        if (selectedDay == null) {
                            _analysisState.value = AnalysisState.Error("暂无归档记录")
                            return@launch
                        }
                        recordRepository.getRecordsByDayStart(selectedDay)
                    }
                    FeedMode.LOGS -> {
                        _analysisState.value = AnalysisState.Error("日志模式不支持 AI 分析，请切换到实时/今日/归档")
                        return@launch
                    }
                }

                if (records.isEmpty()) {
                    _analysisState.value = AnalysisState.Error(
                        when (mode) {
                            FeedMode.LIVE -> "实时窗口暂无记录，服务正在监听中"
                            FeedMode.TODAY -> "今日暂无记录"
                            FeedMode.ARCHIVE -> "该日归档暂无可分析内容"
                            FeedMode.LOGS -> "日志模式不支持分析"
                        }
                    )
                    return@launch
                }

                val combinedText = records.joinToString("\n\n---\n\n") { record ->
                    "[${formatTimestamp(record.timestamp)}]\n${record.rawText}"
                }

                val result = aiRepository.analyzeLogs(apiKey, combinedText)
                result.fold(
                    onSuccess = { content ->
                        _analysisState.value = AnalysisState.Success(content)
                        val dayStart = when (mode) {
                            FeedMode.LIVE, FeedMode.TODAY -> recordRepository.dayStart(now)
                            FeedMode.ARCHIVE -> _selectedArchiveDay.value
                                ?: dailyArchives.value.firstOrNull()?.dayStart
                                ?: recordRepository.dayStart(now)
                            FeedMode.LOGS -> recordRepository.dayStart(now)
                        }
                        recordRepository.saveDailySummary(dayStart, content, now)
                    },
                    onFailure = { error ->
                        _analysisState.value = AnalysisState.Error(
                            error.message ?: "分析失败，请稍后重试"
                        )
                    }
                )
            } catch (e: Exception) {
                _analysisState.value = AnalysisState.Error(e.message ?: "未知错误")
            }
        }
    }

    fun dismissAnalysis() {
        _analysisState.value = AnalysisState.Idle
    }

    private fun formatTimestamp(timestamp: Long): String {
        val sdf = java.text.SimpleDateFormat("MM-dd HH:mm", java.util.Locale.getDefault())
        return sdf.format(java.util.Date(timestamp))
    }
}

enum class FeedMode {
    LIVE,
    TODAY,
    ARCHIVE,
    LOGS
}

sealed class AnalysisState {
    data object Idle : AnalysisState()
    data object Loading : AnalysisState()
    data class Success(val content: String) : AnalysisState()
    data class Error(val message: String) : AnalysisState()
}

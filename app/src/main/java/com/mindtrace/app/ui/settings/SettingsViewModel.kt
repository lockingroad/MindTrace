package com.mindtrace.app.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mindtrace.app.data.repository.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * 设置页 ViewModel
 */
@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    /**
     * API Key 状态
     */
    val apiKey: StateFlow<String> = settingsRepository.apiKeyFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "")

    /**
     * 服务开关状态
     */
    val serviceEnabled: StateFlow<Boolean> = settingsRepository.serviceEnabledFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val captureIntervalSeconds: StateFlow<Int> = settingsRepository.captureIntervalSecondsFlow
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            SettingsRepository.DEFAULT_CAPTURE_INTERVAL_SECONDS
        )

    val retentionDays: StateFlow<Int> = settingsRepository.retentionDaysFlow
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            SettingsRepository.DEFAULT_RETENTION_DAYS
        )

    /**
     * 保存提示信息
     */
    private val _saveMessage = MutableStateFlow<String?>(null)
    val saveMessage: StateFlow<String?> = _saveMessage.asStateFlow()

    /**
     * 保存 API Key
     */
    fun saveApiKey(key: String) {
        viewModelScope.launch {
            settingsRepository.saveApiKey(key)
            _saveMessage.value = "API Key 已保存"
        }
    }

    /**
     * 切换后台服务开关
     */
    fun toggleService(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setServiceEnabled(enabled)
        }
    }

    fun updateCaptureInterval(seconds: Int) {
        viewModelScope.launch {
            settingsRepository.setCaptureIntervalSeconds(seconds)
        }
    }

    fun updateRetentionDays(days: Int) {
        viewModelScope.launch {
            settingsRepository.setRetentionDays(days)
        }
    }

    /**
     * 清除提示信息
     */
    fun clearMessage() {
        _saveMessage.value = null
    }
}

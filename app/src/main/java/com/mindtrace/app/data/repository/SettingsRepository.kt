package com.mindtrace.app.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import android.util.Base64
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 设置仓库 - 使用 DataStore 存储配置
 * API Key 使用 Base64 编码存储 (简单混淆)
 */
@Singleton
class SettingsRepository @Inject constructor(
    @ApplicationContext private val context: Context
) {
    companion object {
        private val API_KEY = stringPreferencesKey("deepseek_api_key")
        private val SERVICE_ENABLED = booleanPreferencesKey("service_enabled")
        private val CAPTURE_INTERVAL_SECONDS = androidx.datastore.preferences.core.intPreferencesKey("capture_interval_seconds")
        private val RETENTION_DAYS = androidx.datastore.preferences.core.intPreferencesKey("retention_days")

        const val DEFAULT_CAPTURE_INTERVAL_SECONDS = 15
        const val DEFAULT_RETENTION_DAYS = 3
    }

    private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

    // ==================== API Key ====================

    /**
     * 获取 API Key (Flow)
     */
    val apiKeyFlow: Flow<String> = context.dataStore.data.map { prefs ->
        val encoded = prefs[API_KEY] ?: ""
        if (encoded.isBlank()) "" else decode(encoded)
    }

    /**
     * 保存 API Key (Base64 编码)
     */
    suspend fun saveApiKey(key: String) {
        context.dataStore.edit { prefs ->
            prefs[API_KEY] = if (key.isBlank()) "" else encode(key)
        }
    }

    // ==================== Service Switch ====================

    /**
     * 获取服务开关状态 (Flow)
     */
    val serviceEnabledFlow: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[SERVICE_ENABLED] ?: false
    }

    /**
     * 保存服务开关状态
     */
    suspend fun setServiceEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[SERVICE_ENABLED] = enabled
        }
    }

    // ==================== Capture Interval ====================

    val captureIntervalSecondsFlow: Flow<Int> = context.dataStore.data.map { prefs ->
        prefs[CAPTURE_INTERVAL_SECONDS] ?: DEFAULT_CAPTURE_INTERVAL_SECONDS
    }

    suspend fun setCaptureIntervalSeconds(seconds: Int) {
        context.dataStore.edit { prefs ->
            prefs[CAPTURE_INTERVAL_SECONDS] = seconds
        }
    }

    // ==================== Retention Days ====================

    val retentionDaysFlow: Flow<Int> = context.dataStore.data.map { prefs ->
        prefs[RETENTION_DAYS] ?: DEFAULT_RETENTION_DAYS
    }

    suspend fun setRetentionDays(days: Int) {
        context.dataStore.edit { prefs ->
            prefs[RETENTION_DAYS] = days
        }
    }

    // ==================== Encoding ====================

    private fun encode(value: String): String =
        Base64.encodeToString(value.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)

    private fun decode(encoded: String): String =
        String(Base64.decode(encoded, Base64.NO_WRAP), Charsets.UTF_8)
}

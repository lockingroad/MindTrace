package com.mindtrace.app.data.repository.monitor

import com.mindtrace.app.data.local.dao.RuntimeStatusDao
import com.mindtrace.app.data.local.dao.ScreenRecordDao
import com.mindtrace.app.data.local.dao.StatusLogDao
import com.mindtrace.app.data.local.entity.RuntimeStatus
import com.mindtrace.app.data.local.entity.StatusLog
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private const val MAX_LOG_ENTRIES = 500

@Singleton
class MonitoringRepository @Inject constructor(
    private val runtimeStatusDao: RuntimeStatusDao,
    private val statusLogDao: StatusLogDao,
    private val screenRecordDao: ScreenRecordDao
) {

    fun getRuntimeStatusFlow(): Flow<RuntimeStatus> {
        return runtimeStatusDao.getStatusFlow().map { it ?: RuntimeStatus() }
    }

    fun getRecentLogsFlow(limit: Int = 200): Flow<List<StatusLog>> {
        return statusLogDao.getRecentLogsFlow(limit)
    }

    fun getLogCountFlow(): Flow<Int> {
        return statusLogDao.getLogCountFlow()
    }

    fun getRecordCountFlow(): Flow<Int> {
        return screenRecordDao.getRecordCountFlow()
    }

    suspend fun setServiceRunning(now: Long, running: Boolean) {
        val current = runtimeStatusDao.getStatus() ?: RuntimeStatus()
        runtimeStatusDao.upsert(
            current.copy(
                isServiceRunning = running,
                lastHeartbeatAt = now,
                lastError = if (running) null else current.lastError
            )
        )
    }

    suspend fun heartbeat(now: Long) {
        val current = runtimeStatusDao.getStatus() ?: RuntimeStatus()
        runtimeStatusDao.upsert(current.copy(lastHeartbeatAt = now))
    }

    suspend fun markCaptureSuccess(now: Long) {
        val current = runtimeStatusDao.getStatus() ?: RuntimeStatus()
        runtimeStatusDao.upsert(
            current.copy(
                isServiceRunning = true,
                lastHeartbeatAt = now,
                lastCaptureAt = now,
                lastError = null
            )
        )
    }

    suspend fun markError(now: Long, error: String) {
        val current = runtimeStatusDao.getStatus() ?: RuntimeStatus()
        runtimeStatusDao.upsert(
            current.copy(
                isServiceRunning = false,
                lastHeartbeatAt = now,
                lastError = error.take(200)
            )
        )
    }

    suspend fun appendLog(now: Long, tag: String, message: String) {
        statusLogDao.insert(
            StatusLog(
                timestamp = now,
                tag = tag.take(40),
                message = message.take(500)
            )
        )
        statusLogDao.trimTo(MAX_LOG_ENTRIES)
    }
}

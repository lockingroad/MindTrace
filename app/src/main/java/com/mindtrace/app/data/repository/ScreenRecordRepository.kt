package com.mindtrace.app.data.repository

import com.mindtrace.app.data.local.dao.DailyArchiveDao
import com.mindtrace.app.data.local.dao.ScreenRecordDao
import com.mindtrace.app.data.local.entity.DailyArchive
import com.mindtrace.app.data.local.entity.ScreenRecord
import com.mindtrace.app.data.local.util.DayRangeProvider
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 屏幕记录仓库 - 统一封装实时流、按日归档与查询窗口逻辑
 */
@Singleton
class ScreenRecordRepository @Inject constructor(
    private val recordDao: ScreenRecordDao,
    private val dailyArchiveDao: DailyArchiveDao,
    private val dayRangeProvider: DayRangeProvider
) {
    fun getAllRecordsFlow(): Flow<List<ScreenRecord>> = recordDao.getAllRecordsFlow()

    fun getDailyArchivesFlow(): Flow<List<DailyArchive>> = dailyArchiveDao.getAllArchivesFlow()

    fun getLiveRecordsFlow(nowProvider: () -> Long, windowMs: Long): Flow<List<ScreenRecord>> {
        return recordDao.getAllRecordsFlow().map { records ->
            val since = (nowProvider() - windowMs).coerceAtLeast(0L)
            records.filter { it.timestamp >= since }
        }
    }

    fun getTodayRecordsFlow(nowProvider: () -> Long): Flow<List<ScreenRecord>> {
        return recordDao.getAllRecordsFlow().map { records ->
            val dayStart = dayRangeProvider.dayStart(nowProvider())
            records.filter { it.timestamp >= dayStart }
        }
    }

    suspend fun insert(record: ScreenRecord) {
        recordDao.insert(record)
        refreshDailyArchiveForTimestamp(record.timestamp)
    }

    suspend fun getRecordsSince(since: Long): List<ScreenRecord> = recordDao.getRecordsSince(since)

    suspend fun getRecentRecords(now: Long, windowMs: Long): List<ScreenRecord> {
        val range = dayRangeProvider.recentRange(now = now, windowMs = windowMs)
        return recordDao.getRecordsInRange(range.first, range.last + 1)
    }

    suspend fun getTodayRecords(now: Long): List<ScreenRecord> {
        val range = dayRangeProvider.todayRange(now)
        return recordDao.getRecordsInRange(range.first, range.last + 1)
    }

    suspend fun getRecordsByDayStart(dayStart: Long): List<ScreenRecord> {
        val dayEnd = dayRangeProvider.dayEndExclusive(dayStart)
        return recordDao.getRecordsInRange(dayStart, dayEnd)
    }

    suspend fun getRecordById(id: Long): ScreenRecord? = recordDao.getRecordById(id)

    suspend fun markAsAnalyzed(since: Long) = recordDao.markAsAnalyzed(since)

    suspend fun getRecordCount(): Int = recordDao.getRecordCount()

    suspend fun deleteAll() {
        val all = recordDao.getRecordsSince(0)
        all.forEach { record ->
            record.imagePath?.let { path ->
                try {
                    java.io.File(path).delete()
                } catch (e: Exception) {}
            }
        }
        recordDao.deleteAll()
    }

    suspend fun cleanupOldRecords(now: Long, retentionDays: Int) {
        if (retentionDays <= 0) return
        val cutoffTimestamp = now - retentionDays * 24L * 60 * 60 * 1000L
        val oldRecords = recordDao.getOldRecords(cutoffTimestamp)
        
        oldRecords.forEach { record ->
            record.imagePath?.let { path ->
                try {
                    val file = java.io.File(path)
                    if (file.exists()) {
                        file.delete()
                    }
                } catch (e: Exception) {
                    // Ignore
                }
            }
        }
        
        if (oldRecords.isNotEmpty()) {
            recordDao.deleteOldRecords(cutoffTimestamp)
        }
    }

    suspend fun saveDailySummary(dayStart: Long, summary: String, now: Long) {
        val archive = dailyArchiveDao.getArchive(dayStart)
        if (archive != null) {
            dailyArchiveDao.updateAiSummary(dayStart, summary, now)
            return
        }

        val dayEnd = dayRangeProvider.dayEndExclusive(dayStart)
        val count = recordDao.getCountInRange(dayStart, dayEnd)
        dailyArchiveDao.upsert(
            DailyArchive(
                dayStart = dayStart,
                dayEnd = dayEnd,
                recordCount = count,
                lastUpdated = now,
                aiSummary = summary
            )
        )
    }

    suspend fun refreshDailyArchiveForTimestamp(timestamp: Long) {
        val dayStart = dayRangeProvider.dayStart(timestamp)
        val dayEnd = dayRangeProvider.dayEndExclusive(timestamp)
        val count = recordDao.getCountInRange(dayStart, dayEnd)
        val previous = dailyArchiveDao.getArchive(dayStart)

        dailyArchiveDao.upsert(
            DailyArchive(
                dayStart = dayStart,
                dayEnd = dayEnd,
                recordCount = count,
                lastUpdated = timestamp,
                aiSummary = previous?.aiSummary
            )
        )
    }

    fun dayStart(timestamp: Long): Long = dayRangeProvider.dayStart(timestamp)
}

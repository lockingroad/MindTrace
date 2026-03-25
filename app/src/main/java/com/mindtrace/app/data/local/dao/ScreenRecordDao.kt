package com.mindtrace.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.mindtrace.app.data.local.entity.ScreenRecord
import kotlinx.coroutines.flow.Flow

/**
 * 屏幕记录数据访问对象
 */
@Dao
interface ScreenRecordDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(record: ScreenRecord)

    /**
     * 按时间倒序获取所有记录 (Flow 实时更新)
     */
    @Query("SELECT * FROM screen_records ORDER BY timestamp DESC")
    fun getAllRecordsFlow(): Flow<List<ScreenRecord>>

    /**
     * 获取指定时间之后的所有记录 (用于 AI 总结)
     */
    @Query("SELECT * FROM screen_records WHERE timestamp >= :since ORDER BY timestamp ASC")
    suspend fun getRecordsSince(since: Long): List<ScreenRecord>

    /**
     * 获取指定时间窗口内记录（升序）
     */
    @Query("SELECT * FROM screen_records WHERE timestamp >= :start AND timestamp < :endExclusive ORDER BY timestamp ASC")
    suspend fun getRecordsInRange(start: Long, endExclusive: Long): List<ScreenRecord>

    /**
     * 获取指定时间窗口内记录（倒序，实时 Flow）
     */
    @Query("SELECT * FROM screen_records WHERE timestamp >= :start AND timestamp < :endExclusive ORDER BY timestamp DESC")
    fun getRecordsInRangeFlow(start: Long, endExclusive: Long): Flow<List<ScreenRecord>>

    /**
     * 获取指定时间窗口记录数
     */
    @Query("SELECT COUNT(*) FROM screen_records WHERE timestamp >= :start AND timestamp < :endExclusive")
    suspend fun getCountInRange(start: Long, endExclusive: Long): Int

    /**
     * 将记录标记为已分析
     */
    @Query("UPDATE screen_records SET is_analyzed = 1 WHERE timestamp >= :since")
    suspend fun markAsAnalyzed(since: Long)

    /**
     * 获取记录总数
     */
    @Query("SELECT COUNT(*) FROM screen_records")
    suspend fun getRecordCount(): Int

    @Query("SELECT COUNT(*) FROM screen_records")
    fun getRecordCountFlow(): Flow<Int>

    /**
     * 获取指定 ID 的记录
     */
    @Query("SELECT * FROM screen_records WHERE id = :id")
    suspend fun getRecordById(id: Long): ScreenRecord?

    /**
     * 获取指定时间之前的记录（用于清理）
     */
    @Query("SELECT * FROM screen_records WHERE timestamp < :before")
    suspend fun getOldRecords(before: Long): List<ScreenRecord>

    /**
     * 删除指定时间之前的记录
     */
    @Query("DELETE FROM screen_records WHERE timestamp < :before")
    suspend fun deleteOldRecords(before: Long)

    /**
     * 清空所有记录
     */
    @Query("DELETE FROM screen_records")
    suspend fun deleteAll()
}

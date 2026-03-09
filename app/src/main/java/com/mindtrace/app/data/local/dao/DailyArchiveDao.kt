package com.mindtrace.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.mindtrace.app.data.local.entity.DailyArchive
import kotlinx.coroutines.flow.Flow

/**
 * 每日归档数据访问对象
 */
@Dao
interface DailyArchiveDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(archive: DailyArchive)

    @Query("SELECT * FROM daily_archives ORDER BY day_start DESC")
    fun getAllArchivesFlow(): Flow<List<DailyArchive>>

    @Query("SELECT * FROM daily_archives WHERE day_start = :dayStart LIMIT 1")
    suspend fun getArchive(dayStart: Long): DailyArchive?

    @Query("UPDATE daily_archives SET ai_summary = :summary, last_updated = :updatedAt WHERE day_start = :dayStart")
    suspend fun updateAiSummary(dayStart: Long, summary: String, updatedAt: Long)
}

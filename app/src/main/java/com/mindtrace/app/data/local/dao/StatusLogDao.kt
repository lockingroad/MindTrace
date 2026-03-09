package com.mindtrace.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.mindtrace.app.data.local.entity.StatusLog
import kotlinx.coroutines.flow.Flow

@Dao
interface StatusLogDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(log: StatusLog)

    @Query("SELECT * FROM status_logs ORDER BY timestamp DESC LIMIT :limit")
    fun getRecentLogsFlow(limit: Int): Flow<List<StatusLog>>

    @Query("SELECT COUNT(*) FROM status_logs")
    fun getLogCountFlow(): Flow<Int>

    @Query("DELETE FROM status_logs WHERE id NOT IN (SELECT id FROM status_logs ORDER BY timestamp DESC LIMIT :keep)")
    suspend fun trimTo(keep: Int)
}

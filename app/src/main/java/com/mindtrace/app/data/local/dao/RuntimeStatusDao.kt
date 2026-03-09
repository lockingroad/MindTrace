package com.mindtrace.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.mindtrace.app.data.local.entity.RuntimeStatus
import kotlinx.coroutines.flow.Flow

@Dao
interface RuntimeStatusDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(status: RuntimeStatus)

    @Query("SELECT * FROM runtime_status WHERE id = 1")
    fun getStatusFlow(): Flow<RuntimeStatus?>

    @Query("SELECT * FROM runtime_status WHERE id = 1")
    suspend fun getStatus(): RuntimeStatus?
}

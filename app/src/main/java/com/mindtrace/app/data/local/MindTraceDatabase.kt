package com.mindtrace.app.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import com.mindtrace.app.data.local.dao.DailyArchiveDao
import com.mindtrace.app.data.local.dao.RuntimeStatusDao
import com.mindtrace.app.data.local.dao.ScreenRecordDao
import com.mindtrace.app.data.local.dao.StatusLogDao
import com.mindtrace.app.data.local.entity.DailyArchive
import com.mindtrace.app.data.local.entity.RuntimeStatus
import com.mindtrace.app.data.local.entity.ScreenRecord
import com.mindtrace.app.data.local.entity.StatusLog

/**
 * MindTrace Room 数据库
 */
@Database(
    entities = [ScreenRecord::class, DailyArchive::class, RuntimeStatus::class, StatusLog::class],
    version = 4,
    exportSchema = false
)
abstract class MindTraceDatabase : RoomDatabase() {
    abstract fun screenRecordDao(): ScreenRecordDao
    abstract fun dailyArchiveDao(): DailyArchiveDao
    abstract fun runtimeStatusDao(): RuntimeStatusDao
    abstract fun statusLogDao(): StatusLogDao
}

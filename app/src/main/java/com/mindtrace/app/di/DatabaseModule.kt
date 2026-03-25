package com.mindtrace.app.di

import android.content.Context
import androidx.room.Room
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.mindtrace.app.data.local.MindTraceDatabase
import com.mindtrace.app.data.local.dao.DailyArchiveDao
import com.mindtrace.app.data.local.dao.RuntimeStatusDao
import com.mindtrace.app.data.local.dao.ScreenRecordDao
import com.mindtrace.app.data.local.dao.StatusLogDao
import com.mindtrace.app.data.local.util.DayRangeProvider
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/**
 * 数据库 DI 模块
 */
@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    private val MIGRATION_1_2 = object : Migration(1, 2) {
        override fun migrate(database: SupportSQLiteDatabase) {
            database.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `daily_archives` (
                    `day_start` INTEGER NOT NULL,
                    `day_end` INTEGER NOT NULL,
                    `record_count` INTEGER NOT NULL,
                    `last_updated` INTEGER NOT NULL,
                    `ai_summary` TEXT,
                    PRIMARY KEY(`day_start`)
                )
                """.trimIndent()
            )
        }
    }

    private val MIGRATION_2_3 = object : Migration(2, 3) {
        override fun migrate(database: SupportSQLiteDatabase) {
            database.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `runtime_status` (
                    `id` INTEGER NOT NULL,
                    `is_service_running` INTEGER NOT NULL,
                    `last_heartbeat_at` INTEGER NOT NULL,
                    `last_capture_at` INTEGER,
                    `last_error` TEXT,
                    PRIMARY KEY(`id`)
                )
                """.trimIndent()
            )
            database.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `status_logs` (
                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    `timestamp` INTEGER NOT NULL,
                    `tag` TEXT NOT NULL,
                    `message` TEXT NOT NULL
                )
                """.trimIndent()
            )
        }
    }

    private val MIGRATION_3_4 = object : Migration(3, 4) {
        override fun migrate(database: SupportSQLiteDatabase) {
            database.execSQL("ALTER TABLE screen_records ADD COLUMN image_path TEXT DEFAULT NULL")
        }
    }

    private val MIGRATION_4_5 = object : Migration(4, 5) {
        override fun migrate(database: SupportSQLiteDatabase) {
            database.execSQL("ALTER TABLE screen_records ADD COLUMN is_reused INTEGER NOT NULL DEFAULT 0")
        }
    }

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): MindTraceDatabase {
        return Room.databaseBuilder(
            context,
            MindTraceDatabase::class.java,
            "mindtrace.db"
        )
            .addMigrations(MIGRATION_1_2)
            .addMigrations(MIGRATION_2_3)
            .addMigrations(MIGRATION_3_4)
            .addMigrations(MIGRATION_4_5)
            .build()
    }

    @Provides
    @Singleton
    fun provideScreenRecordDao(database: MindTraceDatabase): ScreenRecordDao {
        return database.screenRecordDao()
    }

    @Provides
    @Singleton
    fun provideDailyArchiveDao(database: MindTraceDatabase): DailyArchiveDao {
        return database.dailyArchiveDao()
    }

    @Provides
    @Singleton
    fun provideRuntimeStatusDao(database: MindTraceDatabase): RuntimeStatusDao {
        return database.runtimeStatusDao()
    }

    @Provides
    @Singleton
    fun provideStatusLogDao(database: MindTraceDatabase): StatusLogDao {
        return database.statusLogDao()
    }

    @Provides
    @Singleton
    fun provideDayRangeProvider(): DayRangeProvider {
        return DayRangeProvider()
    }
}

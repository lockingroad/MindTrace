package com.mindtrace.app.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * 每日归档实体 - 每天一条汇总记录
 */
@Entity(tableName = "daily_archives")
data class DailyArchive(
    @PrimaryKey
    @ColumnInfo(name = "day_start")
    val dayStart: Long,

    @ColumnInfo(name = "day_end")
    val dayEnd: Long,

    @ColumnInfo(name = "record_count")
    val recordCount: Int,

    @ColumnInfo(name = "last_updated")
    val lastUpdated: Long,

    @ColumnInfo(name = "ai_summary")
    val aiSummary: String? = null
)

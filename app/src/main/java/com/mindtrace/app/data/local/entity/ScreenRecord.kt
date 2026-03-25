package com.mindtrace.app.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * 屏幕记录实体 - 存储 OCR 提取的文字
 * 注意: 不存储图片，只存储提取后的文本
 */
@Entity(tableName = "screen_records")
data class ScreenRecord(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    @ColumnInfo(name = "timestamp")
    val timestamp: Long,

    @ColumnInfo(name = "raw_text")
    val rawText: String,

    @ColumnInfo(name = "is_analyzed")
    val isAnalyzed: Boolean = false,

    @ColumnInfo(name = "image_path")
    val imagePath: String? = null,

    @ColumnInfo(name = "is_reused")
    val isReused: Boolean = false
)

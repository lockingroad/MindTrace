package com.mindtrace.app.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * 运行时状态 - 单行表，记录服务运行健康度
 */
@Entity(tableName = "runtime_status")
data class RuntimeStatus(
    @PrimaryKey
    val id: Int = 1,

    @ColumnInfo(name = "is_service_running")
    val isServiceRunning: Boolean = false,

    @ColumnInfo(name = "last_heartbeat_at")
    val lastHeartbeatAt: Long = 0,

    @ColumnInfo(name = "last_capture_at")
    val lastCaptureAt: Long? = null,

    @ColumnInfo(name = "last_error")
    val lastError: String? = null
)

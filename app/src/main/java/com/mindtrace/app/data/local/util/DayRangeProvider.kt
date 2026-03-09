package com.mindtrace.app.data.local.util

import java.time.Instant
import java.time.ZoneId

/**
 * 统一管理时间窗口计算，避免散落在各层。
 */
class DayRangeProvider(
    private val zoneId: ZoneId = ZoneId.systemDefault()
) {

    fun dayStart(timestamp: Long): Long {
        val date = Instant.ofEpochMilli(timestamp).atZone(zoneId).toLocalDate()
        return date.atStartOfDay(zoneId).toInstant().toEpochMilli()
    }

    fun dayEndExclusive(timestamp: Long): Long {
        val date = Instant.ofEpochMilli(timestamp).atZone(zoneId).toLocalDate().plusDays(1)
        return date.atStartOfDay(zoneId).toInstant().toEpochMilli()
    }

    fun todayRange(now: Long): LongRange {
        val start = dayStart(now)
        val endExclusive = dayEndExclusive(now)
        return start until endExclusive
    }

    fun recentRange(now: Long, windowMs: Long): LongRange {
        val start = (now - windowMs).coerceAtLeast(0L)
        return start..now
    }
}

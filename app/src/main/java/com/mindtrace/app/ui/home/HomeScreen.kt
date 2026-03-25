package com.mindtrace.app.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.mindtrace.app.data.local.entity.DailyArchive
import com.mindtrace.app.data.local.entity.RuntimeStatus
import com.mindtrace.app.data.local.entity.ScreenRecord
import com.mindtrace.app.data.local.entity.StatusLog
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onNavigateToSettings: () -> Unit,
    onNavigateToRecordDetail: (Long) -> Unit,
    onToggleService: (Boolean) -> Unit,
    onRequestStartListening: () -> Unit,
    viewModel: HomeViewModel = hiltViewModel()
) {
    val mode by viewModel.feedMode.collectAsState()
    val liveRecords by viewModel.liveRecords.collectAsState()
    val todayRecords by viewModel.todayRecords.collectAsState()
    val archives by viewModel.dailyArchives.collectAsState()
    val selectedArchiveDay by viewModel.selectedArchiveDay.collectAsState()
    val runtimeStatus by viewModel.runtimeStatus.collectAsState()
    val statusLogs by viewModel.statusLogs.collectAsState()
    val totalRecordCount by viewModel.totalRecordCount.collectAsState()
    val totalStatusLogCount by viewModel.totalStatusLogCount.collectAsState()
    val analysisState by viewModel.analysisState.collectAsState()

    val activeRecords = when (mode) {
        FeedMode.LIVE -> liveRecords
        FeedMode.TODAY -> todayRecords
        FeedMode.ARCHIVE, FeedMode.LOGS -> emptyList()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(text = "手机记录仪", fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.size(12.dp))
                        ServiceStatusIndicator(isRunning = runtimeStatus.isServiceRunning)
                    }
                },
                actions = {
                    IconButton(onClick = onNavigateToSettings) {
                        Icon(imageVector = Icons.Default.Settings, contentDescription = "设置")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { viewModel.generateReport() },
                containerColor = MaterialTheme.colorScheme.primary
            ) {
                Icon(
                    imageVector = Icons.Default.AutoAwesome,
                    contentDescription = "AI 分析",
                    tint = MaterialTheme.colorScheme.onPrimary
                )
            }
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            ModeSwitcher(mode = mode, onModeChange = viewModel::setFeedMode)

            when (mode) {
                FeedMode.ARCHIVE -> ArchiveList(
                    archives = archives,
                    selectedArchiveDay = selectedArchiveDay,
                    onSelectArchive = viewModel::selectArchive
                )
                FeedMode.LOGS -> LogsTab(
                    runtimeStatus = runtimeStatus,
                    totalStatusLogCount = totalStatusLogCount,
                    totalRecordCount = totalRecordCount,
                    logs = statusLogs,
                    onToggleService = onToggleService,
                    onRequestStartListening = onRequestStartListening,
                    onNavigateToSettings = onNavigateToSettings
                )
                FeedMode.LIVE, FeedMode.TODAY -> {
                    if (activeRecords.isEmpty()) {
                        EmptyState(mode = mode)
                    } else {
                        RecordList(records = activeRecords, onRecordClick = onNavigateToRecordDetail)
                    }
                }
            }
        }
    }

    when (val state = analysisState) {
        is AnalysisState.Loading -> LoadingDialog()
        is AnalysisState.Success -> AnalysisResultDialog(
            content = state.content,
            onDismiss = { viewModel.dismissAnalysis() }
        )
        is AnalysisState.Error -> ErrorDialog(
            message = state.message,
            onDismiss = { viewModel.dismissAnalysis() }
        )
        is AnalysisState.Idle -> Unit
    }
}

@Composable
private fun ServiceStatusIndicator(isRunning: Boolean) {
    Surface(
        color = if (isRunning) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(16.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .background(
                        color = if (isRunning) androidx.compose.ui.graphics.Color(0xFF4CAF50) else MaterialTheme.colorScheme.outline,
                        shape = androidx.compose.foundation.shape.CircleShape
                    )
            )
            Text(
                text = if (isRunning) "运行中" else "已停止",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
private fun ModeSwitcher(mode: FeedMode, onModeChange: (FeedMode) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        FilterChip(
            selected = mode == FeedMode.LIVE,
            onClick = { onModeChange(FeedMode.LIVE) },
            label = { Text("实时") }
        )
        FilterChip(
            selected = mode == FeedMode.TODAY,
            onClick = { onModeChange(FeedMode.TODAY) },
            label = { Text("今日") }
        )
        FilterChip(
            selected = mode == FeedMode.ARCHIVE,
            onClick = { onModeChange(FeedMode.ARCHIVE) },
            label = { Text("归档") }
        )
        FilterChip(
            selected = mode == FeedMode.LOGS,
            onClick = { onModeChange(FeedMode.LOGS) },
            label = { Text("日志") }
        )
    }
}

@Composable
private fun LogsTab(
    runtimeStatus: RuntimeStatus,
    totalStatusLogCount: Int,
    totalRecordCount: Int,
    logs: List<StatusLog>,
    onToggleService: (Boolean) -> Unit,
    onRequestStartListening: () -> Unit,
    onNavigateToSettings: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
    ) {
        item {
            StatusSummaryCard(
                runtimeStatus = runtimeStatus,
                totalStatusLogCount = totalStatusLogCount,
                totalRecordCount = totalRecordCount
            )
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                val isRunning = runtimeStatus.isServiceRunning
                Button(
                    onClick = {
                        if (isRunning) {
                            onToggleService(false)
                        } else {
                            onRequestStartListening()
                        }
                    },
                    modifier = Modifier.weight(1f),
                    colors = if (isRunning) {
                        ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                    } else {
                        ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                    },
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(if (isRunning) "停止监听" else "立即启动监听")
                }

                OutlinedButton(
                    onClick = onNavigateToSettings,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text("检查权限")
                }
            }
        }
        if (logs.isEmpty()) {
            item {
                Text(
                    text = "暂无状态日志",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.outline
                )
            }
        } else {
            items(logs, key = { it.id }) { log ->
                StatusLogItem(log)
            }
        }
    }
}

@Composable
private fun StatusSummaryCard(
    runtimeStatus: RuntimeStatus,
    totalStatusLogCount: Int,
    totalRecordCount: Int
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            val health = evaluateServiceHealth(runtimeStatus)
            Text(
                text = "服务状态：${health.label}",
                style = MaterialTheme.typography.titleMedium,
                color = health.color
            )
            Text(text = "状态日志条数：$totalStatusLogCount", style = MaterialTheme.typography.bodyMedium)
            Text(text = "OCR 记录条数：$totalRecordCount", style = MaterialTheme.typography.bodyMedium)
            Text(
                text = "最近心跳：${formatDateTime(runtimeStatus.lastHeartbeatAt)}",
                style = MaterialTheme.typography.bodySmall
            )
            Text(
                text = "最近入库：${runtimeStatus.lastCaptureAt?.let(::formatDateTime) ?: "无"}",
                style = MaterialTheme.typography.bodySmall
            )
            if (!runtimeStatus.lastError.isNullOrBlank()) {
                Text(
                    text = "最近错误：${runtimeStatus.lastError}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

private data class ServiceHealthView(val label: String, val color: androidx.compose.ui.graphics.Color)

@Composable
private fun evaluateServiceHealth(runtimeStatus: RuntimeStatus): ServiceHealthView {
    val now = System.currentTimeMillis()
    val staleThresholdMs = 90_000L
    val isStale = runtimeStatus.lastHeartbeatAt > 0 && now - runtimeStatus.lastHeartbeatAt > staleThresholdMs
    return when {
        runtimeStatus.isServiceRunning && !isStale -> {
            ServiceHealthView("运行中", MaterialTheme.colorScheme.primary)
        }
        runtimeStatus.isServiceRunning && isStale -> {
            ServiceHealthView("异常（心跳超时）", MaterialTheme.colorScheme.error)
        }
        else -> {
            ServiceHealthView("未运行", MaterialTheme.colorScheme.outline)
        }
    }
}

@Composable
private fun StatusLogItem(log: StatusLog) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = "${formatDateTime(log.timestamp)}  [${log.tag}]",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
            Text(text = log.message, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun RecordList(records: List<ScreenRecord>, onRecordClick: (Long) -> Unit) {
    val grouped = remember(records) { records.groupBy { formatDay(it.timestamp) } }

    LazyVerticalGrid(
        columns = GridCells.Fixed(3),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        for ((dayString, dayRecords) in grouped) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Text(
                    text = dayString,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            }
            items(dayRecords, key = { it.id }) { record ->
                RecordImageItem(record = record, onClick = { onRecordClick(record.id) })
            }
        }
    }
}

@Composable
private fun ArchiveList(
    archives: List<DailyArchive>,
    selectedArchiveDay: Long?,
    onSelectArchive: (Long) -> Unit
) {
    if (archives.isEmpty()) {
        EmptyArchiveState()
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
    ) {
        items(archives, key = { it.dayStart }) { archive ->
            ArchiveItem(
                archive = archive,
                selected = selectedArchiveDay == archive.dayStart,
                onClick = { onSelectArchive(archive.dayStart) }
            )
        }
    }
}

@Composable
private fun ArchiveItem(
    archive: DailyArchive,
    selected: Boolean,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer
            else MaterialTheme.colorScheme.surfaceVariant
        ),
        onClick = onClick
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = formatDay(archive.dayStart),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "记录 ${archive.recordCount} 条",
                style = MaterialTheme.typography.bodyMedium
            )
            if (!archive.aiSummary.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = archive.aiSummary,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun RecordImageItem(record: ScreenRecord, onClick: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(0.46f), // 约手机屏幕比例
        shape = RoundedCornerShape(8.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        onClick = onClick
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (record.imagePath != null) {
                AsyncImage(
                    model = java.io.File(record.imagePath),
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
            } else {
                Text(
                    text = record.rawText,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(8.dp),
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (record.isReused) {
                Surface(
                    color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.8f),
                    shape = RoundedCornerShape(bottomEnd = 6.dp),
                    modifier = Modifier.align(Alignment.TopStart)
                ) {
                    Text(
                        text = "复用",
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                        color = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                }
            }

            Text(
                text = formatTime(record.timestamp),
                style = MaterialTheme.typography.labelSmall.copy(color = androidx.compose.ui.graphics.Color.White),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .background(
                        androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.6f),
                        RoundedCornerShape(topStart = 6.dp)
                    )
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }
    }
}

@Composable
private fun EmptyState(mode: FeedMode) {
    val title = when (mode) {
        FeedMode.LIVE -> "实时窗口暂无记录"
        FeedMode.TODAY -> "今日暂无记录"
        FeedMode.ARCHIVE -> "暂无归档"
        FeedMode.LOGS -> "暂无日志"
    }
    val desc = when (mode) {
        FeedMode.LIVE -> "服务正在监听中，稍后会自动刷新"
        FeedMode.TODAY -> "开启后台服务后会看到当天记录"
        FeedMode.ARCHIVE -> ""
        FeedMode.LOGS -> ""
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = Icons.Default.AutoAwesome,
                contentDescription = null,
                modifier = Modifier.size(64.dp),
                tint = MaterialTheme.colorScheme.outline
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(text = title, style = MaterialTheme.typography.titleMedium)
            if (desc.isNotBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(text = desc, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
private fun EmptyArchiveState() {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(
            text = "暂无每日归档",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.outline
        )
    }
}

@Composable
private fun LoadingDialog() {
    AlertDialog(
        onDismissRequest = { },
        confirmButton = { },
        title = { Text("AI 分析中...") },
        text = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                CircularProgressIndicator(modifier = Modifier.size(24.dp))
                Text("正在分析当前窗口内容...")
            }
        }
    )
}

@Composable
private fun AnalysisResultDialog(content: String, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("关闭") }
        },
        title = { Text(text = "AI 结果", fontWeight = FontWeight.Bold) },
        text = {
            LazyColumn {
                item {
                    Text(text = content, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    )
}

@Composable
private fun ErrorDialog(message: String, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onDismiss) { Text("确定") } },
        title = { Text("分析失败") },
        text = { Text(text = message) }
    )
}

private fun formatTime(timestamp: Long): String {
    val sdf = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
    return sdf.format(Date(timestamp))
}

private fun formatDay(timestamp: Long): String {
    val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
    return sdf.format(Date(timestamp))
}

private fun formatDateTime(timestamp: Long): String {
    if (timestamp <= 0L) return "无"
    val sdf = SimpleDateFormat("MM-dd HH:mm:ss", Locale.getDefault())
    return sdf.format(Date(timestamp))
}

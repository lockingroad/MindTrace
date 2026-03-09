# MindTrace

MindTrace 是一个 Android 端屏幕活动记录应用：后台定时截屏，离线 OCR 提取文字，本地存储，并支持 AI 分析。

## 当前能力

- 实时记录：后台服务按可配置频率（15/30/60 秒）采集 OCR 文本。
- 实时观看：主页支持 `实时` 视图（最近 15 分钟窗口，持续刷新）。
- 今日视图：主页支持 `今日` 视图（自然日 00:00 到当前）。
- 每日归档：自动维护 `daily_archives`，按天汇总记录条数和 AI 摘要。
- 归档回看：主页支持 `归档` 视图，按天浏览并选择某日进行 AI 分析。
- 运行日志：主页支持 `日志` 视图，实时显示服务状态、最近心跳、最近入库、错误信息和服务事件流。

## 架构设计（SOLID 导向）

### 分层

- `service`：`ScreenCaptureService` 只负责采集生命周期和调度。
- `ocr`：`OcrProcessor` 负责 OCR 引擎封装，`PrivacyFilter` 负责敏感信息清洗。
- `data/local`：Room 实体与 DAO，仅负责持久化。
- `data/repository`：`ScreenRecordRepository` 统一封装“实时窗口/今日窗口/归档”业务查询。
- `ui/*ViewModel`：只编排状态与用例，不直接操作底层实现细节。

### SOLID 对应点

- `S` 单一职责：采集、OCR、存储、时间窗口计算、UI 状态分离。
- `O` 开闭原则：新增分析窗口/归档策略主要在 Repository 与 ViewModel 扩展。
- `L` 里氏替换：`TimeProvider` 可被测试实现替换。
- `I` 接口隔离：UI 通过仓库方法消费“窗口数据”，不关心 SQL 细节。
- `D` 依赖倒置：上层依赖 `TimeProvider` 抽象而非系统时钟。

## 关键数据模型

### `screen_records`

- `id: Long`
- `timestamp: Long`
- `raw_text: String`
- `is_analyzed: Boolean`

### `daily_archives`

- `day_start: Long`（主键）
- `day_end: Long`
- `record_count: Int`
- `last_updated: Long`
- `ai_summary: String?`

### `runtime_status`

- `id: Int`（固定 1）
- `is_service_running: Boolean`
- `last_heartbeat_at: Long`
- `last_capture_at: Long?`
- `last_error: String?`

### `status_logs`

- `id: Long`
- `timestamp: Long`
- `tag: String`
- `message: String`

## 主要交互

1. 设置页开启后台服务并授予截屏权限。
2. 在设置页选择采集频率（测试建议 15 秒）。
3. 回到主页查看：
   - `实时`：最近 15 分钟
   - `今日`：今天全部
   - `归档`：历史每日归档
   - `日志`：服务健康状态与运行日志
4. 点击 FAB 触发当前模式的 AI 分析。

## 开发环境

- Android Studio（推荐最新稳定版）
- JDK 17
- Android SDK：minSdk 26, compileSdk 35

## OCR 依赖说明

本项目使用本地 AAR：

- `app/libs/OcrLibrary-1.3.0-release.aar`

来源：RapidAI 官方 Release 的 `OcrLibrary-1.3.0-release.aar`。

## 运行方式

### Android Studio

1. 使用 JDK 17 打开工程。
2. Sync Gradle。
3. 连接设备/模拟器，运行 `app`。

### 命令行

```bash
export JAVA_HOME=$(/usr/libexec/java_home -v 17)
export PATH="$JAVA_HOME/bin:$PATH"
./gradlew :app:assembleDebug
```

安装到设备：

```bash
./gradlew :app:installDebug
```

## 数据库迁移

- 当前 Room 版本：`3`
- 已包含 `1 -> 2` 迁移：新增 `daily_archives` 表。
- 已包含 `2 -> 3` 迁移：新增 `runtime_status`、`status_logs` 表。

## 常见问题

### 提示“实时窗口暂无记录”

- 确认后台服务已开启。
- 确认已授予截屏权限。
- 将采集频率调成 15 秒后再观察 1-2 分钟。

### OCR 无结果

- 确认 `app/libs/OcrLibrary-1.3.0-release.aar` 存在。
- 重新安装 App，观察 `logcat` 中 `OcrProcessor` 日志。

### AI 分析失败

- 检查 API Key。
- 检查网络与接口可用性。

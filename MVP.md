
# 项目开发文档 (PRD) - MVP 版本

## 1. 项目概况

* **项目名称 (Project Name):** **MindTrace**
* **应用包名 (Package Name):** `com.mindtrace.app` (示例)
* **核心功能:** 一个运行在 Android 端的“第二大脑”记录器。它在后台定期对屏幕进行静默截图，在**本地离线**完成 OCR 文字提取并存入数据库，最后通过 DeepSeek API 对用户的屏幕活动进行总结。
* **平台:** Android (Min SDK 26, Target SDK 34)
* **开发语言:** Kotlin
* **UI 框架:** Jetpack Compose (Material 3)

## 2. 核心技术限制与架构 (Constraints)

1. **去 Google 化:** 严禁使用 Firebase, Google ML Kit, GMS 等服务。
2. **纯客户端 (No Backend):** 没有自建后端服务器。所有数据存储在本地 Room 数据库。
3. **离线优先 (Offline First):** OCR 必须在本地运行，断网也能记录。
4. **AI 接口:** 仅支持 DeepSeek API (兼容 OpenAI 格式)。

## 3. 技术栈选型 (Tech Stack)

* **架构模式:** MVVM + Clean Architecture
* **依赖注入:** Hilt
* **数据库:** Room (SQLite)
* **网络请求:** Retrofit + OkHttp (用于调用 DeepSeek)
* **异步处理:** Coroutines + Flow
* **OCR 引擎 (核心):** **RapidOCR-Android (OnnxRuntime)**
* *选型理由:* 这是一个基于 PaddleOCR 的 Android 移植版，支持中英文高精度离线识别，体积小，且不需要联网。


* **图片处理:** Coil (仅用于调试时显示，生产环境不依赖)

---

## 4. 详细功能模块 (Feature Specifications)

### 模块 A: 数据库设计 (Local Database)

你需要创建一个 Room Entity，表名为 `screen_records`。

| 字段名 (Column) | 类型 (Type) | 描述 (Description) |
| --- | --- | --- |
| `id` | `Long` | 主键，自增 |
| `timestamp` | `Long` | 截图发生的时间戳 (Unix Milliseconds) |
| `raw_text` | `String` | OCR 提取出的原始文本 |
| `is_analyzed` | `Boolean` | 标记该条记录是否已经被 AI 总结过 (默认 False) |

**注意:** 我们**不存储图片**。流程是：截图 -> 提取文字 -> 存文字 -> 立即销毁 Bitmap。

### 模块 B: 后台截屏服务 (Background Service)

这是一个 `ForegroundService` (前台服务)，类型为 `mediaProjection`。

* **触发机制:** 使用 `kotlinx.coroutines.delay` 实现定时循环。
* **频率:** 默认每 **60秒** 执行一次。
* **去重逻辑 (Optimization):**
* 在内存中缓存上一次截图的文本长度或简单的哈希值。
* 如果当前截图提取的文字与上一次相似度 > 90%（例如屏幕没动），则**丢弃**该次记录，不写入数据库，避免数据冗余。



### 模块 C: 离线 OCR 处理器 (Local OCR)

* 集成 `RapidOCR` 库。
* 输入: `Bitmap` 对象。
* 输出: `String` (包含换行符的纯文本)。
* **隐私清洗 (Privacy):** 在存入数据库前，使用正则表达式自动将连续的 11 位数字 (手机号) 和 18 位数字 (身份证) 替换为 `[隐私数据]`。

### 模块 D: AI 总结功能 (AI Integration)

* **API:** DeepSeek API (`https://api.deepseek.com/v1/chat/completions`)
* **交互逻辑:**
1. 用户点击“生成日报”按钮。
2. App 查询数据库中过去 24 小时的记录。
3. 将所有 `raw_text` 拼接成一段长文本。
4. 发送给 API。
5. 将返回的 Markdown 结果展示在 UI 上。



---

## 5. UI 设计 (Jetpack Compose)

### 1. 主页 (HomeScreen)

* **顶部栏:** 标题 "MindTrace"，右侧有一个“设置”图标。
* **主要内容:** 一个 `LazyColumn` (列表)，按时间倒序展示日志。
* **列表项:** 左侧显示时间 (HH:mm)，右侧显示提取的文本摘要 (限制显示 3 行)。


* **悬浮按钮 (FAB):** 一个魔法棒图标 ✨。点击后弹出“AI 分析中...”的加载框，随后展示分析结果。

### 2. 设置页 (SettingsScreen)

* **API Key 设置:** 一个输入框，用于填写 DeepSeek API Key (需加密存储在 DataStore 中)。
* **服务开关:** 一个 Switch 开关，用于“开启/关闭后台记录”。
* **权限状态:** 显示“截屏权限”和“电池优化白名单”的获取状态。

---

## 6. AI 提示词工程 (System Prompt)

请在代码中硬编码以下 Prompt 作为发送给 DeepSeek 的 `system` 消息：

> "你是一个极简风格的个人数据分析师。我将提供我过去几个小时手机屏幕上显示的文字内容 OCR 记录。
> 请帮我完成以下任务：
> 1. **过滤噪点**：忽略无意义的 UI 文本（如“返回”、“设置”、“电量”）。
> 2. **行为总结**：用简练的语言总结我这段时间主要在做什么（例如：'在浏览关于 Flutter 的技术文章'，'在淘宝对比运动鞋'）。
> 3. **关键提取**：如果内容中包含具体的待办事项、会议时间或有趣的知识点，请单独列出。
> 4. **输出格式**：请使用 Markdown 格式，分点陈述。不要废话，直接给结果。"
>
>

---

## 7. 能够直接发给 AI Coding 工具的指令

> **Role:** You are an expert Android Developer using Kotlin and Jetpack Compose.
> **Task:** Initialize a new Android project called "MindTrace" based on the documentation below.
> **Project Specs:**
> 1. **Architecture:** MVVM + Clean Architecture. Use Hilt for Dependency Injection.
> 2. **Database:** Use Room Database. Create an entity `ScreenRecord(id, timestamp, text)`.
> 3. **OCR:** Integrate the `io.github.RapidAI:RapidOcrAndroidOnnx` library for offline Chinese text extraction.
> 4. **Background Service:** Create a Foreground Service utilizing `MediaProjection` to capture the screen every 60 seconds.
> * *Crucial:* Convert the captured Bitmap to Text using OCR immediately, save the Text to Room, and then recycle/discard the Bitmap. Do NOT save images to storage.
>
>
> 5. **Network:** Use Retrofit to create a client for DeepSeek API (`https://api.deepseek.com`). Support sending the accumulated text logs to this API.
> 6. **UI:** Create a Main Screen with a list of logs and a "Summarize" button. Create a Settings Screen to input the API Key.
>
>
> **Step-by-Step Implementation Plan:**
> 1. **Setup:** Configure `build.gradle` (add Hilt, Room, Retrofit, Navigation Compose, RapidOCR).
> 2. **Data Layer:** Implement the Room Database and DAO.
> 3. **OCR Module:** Create a utility class that takes a Bitmap and returns a String using RapidOCR.
> 4. **Service Layer:** Implement the Screenshot Service. Handle the permission request logic for MediaProjection.
> 5. **UI Layer:** Build the Jetpack Compose UI.
>
>
> Please start by setting up the project dependencies and the Data Layer (Room).
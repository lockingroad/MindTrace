package com.mindtrace.app.data.repository

import com.mindtrace.app.data.remote.DeepSeekApiService
import com.mindtrace.app.data.remote.model.ChatMessage
import com.mindtrace.app.data.remote.model.ChatRequest
import javax.inject.Inject
import javax.inject.Singleton

/**
 * AI 仓库 - 封装 DeepSeek API 调用
 */
@Singleton
class AiRepository @Inject constructor(
    private val apiService: DeepSeekApiService
) {
    companion object {
        /**
         * 系统提示词 - 硬编码
         */
        private const val SYSTEM_PROMPT = """你是一个极简风格的个人数据分析师。我将提供我过去几个小时手机屏幕上显示的文字内容 OCR 记录。
请帮我完成以下任务：
1. **过滤噪点**：忽略无意义的 UI 文本（如"返回"、"设置"、"电量"）。
2. **行为总结**：用简练的语言总结我这段时间主要在做什么（例如：'在浏览关于 Flutter 的技术文章'，'在淘宝对比运动鞋'）。
3. **关键提取**：如果内容中包含具体的待办事项、会议时间或有趣的知识点，请单独列出。
4. **输出格式**：请使用 Markdown 格式，分点陈述。不要废话，直接给结果。"""
    }

    /**
     * 发送 OCR 文本到 DeepSeek，获取 AI 分析结果
     * @param apiKey DeepSeek API Key
     * @param ocrTexts 拼接后的 OCR 文本
     * @return Result 包装的分析结果
     */
    suspend fun analyzeLogs(apiKey: String, ocrTexts: String): Result<String> {
        return try {
            val request = ChatRequest(
                messages = listOf(
                    ChatMessage(role = "system", content = SYSTEM_PROMPT),
                    ChatMessage(role = "user", content = ocrTexts)
                )
            )
            val response = apiService.chatCompletions(
                authorization = "Bearer $apiKey",
                request = request
            )

            // 检查是否有错误
            response.error?.let { error ->
                return Result.failure(Exception("API Error: ${error.message ?: error.type}"))
            }

            val content = response.choices?.firstOrNull()?.message?.content
            if (content.isNullOrBlank()) {
                Result.failure(Exception("AI 返回了空结果"))
            } else {
                Result.success(content)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}

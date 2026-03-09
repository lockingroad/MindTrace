package com.mindtrace.app.data.remote.model

import com.google.gson.annotations.SerializedName

/**
 * DeepSeek API 数据模型 (兼容 OpenAI 格式)
 */

// ==================== Request ====================

data class ChatRequest(
    val model: String = "deepseek-chat",
    val messages: List<ChatMessage>,
    val temperature: Double = 0.7,
    @SerializedName("max_tokens")
    val maxTokens: Int = 2048
)

data class ChatMessage(
    val role: String,   // "system" | "user" | "assistant"
    val content: String
)

// ==================== Response ====================

data class ChatResponse(
    val id: String?,
    val choices: List<ChatChoice>?,
    val error: ChatError?
)

data class ChatChoice(
    val index: Int,
    val message: ChatMessage?,
    @SerializedName("finish_reason")
    val finishReason: String?
)

data class ChatError(
    val message: String?,
    val type: String?,
    val code: String?
)

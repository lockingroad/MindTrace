package com.mindtrace.app.data.remote

import com.mindtrace.app.data.remote.model.ChatRequest
import com.mindtrace.app.data.remote.model.ChatResponse
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.POST

/**
 * DeepSeek API Retrofit 接口
 */
interface DeepSeekApiService {

    @POST("v1/chat/completions")
    suspend fun chatCompletions(
        @Header("Authorization") authorization: String,
        @Body request: ChatRequest
    ): ChatResponse
}

package com.atlasfinance.app.data.remote

import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.POST

data class ChatMessageDto(
    val role: String,
    val content: String
)

data class ChatRequest(
    val model: String,
    val messages: List<ChatMessageDto>,
    val temperature: Double = 0.7,
    val max_tokens: Int = 1024
)

data class ChatChoice(
    val message: ChatMessageDto
)

data class ChatResponse(
    val choices: List<ChatChoice>
)

/**
 * API compatível com OpenAI. A base URL já inclui o caminho da versão,
 * ex.: Groq https://api.groq.com/openai/v1/ , OpenAI
 * https://api.openai.com/v1/ , OpenRouter https://openrouter.ai/api/v1/ ,
 * Gemini https://generativelanguage.googleapis.com/v1beta/openai/
 */
interface AiApi {
    @POST("chat/completions")
    suspend fun chatCompletion(
        @Header("Authorization") authorization: String,
        @Body request: ChatRequest
    ): ChatResponse
}

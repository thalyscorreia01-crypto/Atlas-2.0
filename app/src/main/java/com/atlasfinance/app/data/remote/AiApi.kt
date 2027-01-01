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
/** Partes de conteúdo para modelos com visão (imagem + texto). */
data class ContentPart(
    val type: String,
    val text: String? = null,
    val image_url: ImageUrl? = null
)

data class ImageUrl(val url: String)

data class VisionMessageDto(
    val role: String,
    val content: List<ContentPart>
)

data class VisionChatRequest(
    val model: String,
    val messages: List<VisionMessageDto>,
    val temperature: Double = 0.6,
    val max_tokens: Int = 1024
)

interface AiApi {
    @POST("chat/completions")
    suspend fun chatCompletion(
        @Header("Authorization") authorization: String,
        @Body request: ChatRequest
    ): ChatResponse
    @POST("chat/completions")
    suspend fun chatCompletionVision(
        @Header("Authorization") authorization: String,
        @Body request: VisionChatRequest
    ): ChatResponse
}

package com.example.appforge.data.models

import com.google.gson.annotations.SerializedName

data class AnthropicRequest(
    val model: String = "claude-sonnet-4-6",
    @SerializedName("max_tokens") val maxTokens: Int = 4096,
    val system: String,
    val messages: List<AnthropicMessage>
)

data class AnthropicMessage(
    val role: String,
    val content: String
)

data class AnthropicResponse(
    val id: String?,
    val type: String?,
    val content: List<ContentBlock>?
)

data class ContentBlock(
    val type: String,
    val text: String?
)

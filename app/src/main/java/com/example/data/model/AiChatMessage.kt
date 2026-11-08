package com.example.data.model

import java.time.Instant
import java.util.UUID

enum class MessageSender {
    USER,
    COACH
}

data class AiChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val sender: MessageSender,
    val text: String,
    val timestamp: Instant = Instant.now(),
    val suggestedPrompts: List<String> = emptyList(),
    val isStreaming: Boolean = false
)

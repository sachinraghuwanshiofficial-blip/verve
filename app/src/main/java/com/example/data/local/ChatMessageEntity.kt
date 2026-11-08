package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.data.model.AiChatMessage
import com.example.data.model.MessageSender
import java.time.Instant

@Entity(tableName = "chat_messages")
data class ChatMessageEntity(
    @PrimaryKey
    val id: String,
    val sender: MessageSender,
    val text: String,
    val timestamp: Instant
) {
    fun toDomain(): AiChatMessage = AiChatMessage(
        id = id,
        sender = sender,
        text = text,
        timestamp = timestamp
    )

    companion object {
        fun fromDomain(domain: AiChatMessage): ChatMessageEntity = ChatMessageEntity(
            id = domain.id,
            sender = domain.sender,
            text = domain.text,
            timestamp = domain.timestamp
        )
    }
}

package com.vnteam.talktoai.domain.models

import com.vnteam.talktoai.domain.enums.MessageStatus
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

@Serializable
data class Message(
    var id: Long? = null,
    var chatId: Long? = null,
    var author: String? = null,
    var content: List<MessageContent> = emptyList(),
    var updatedAt: Long? = null,
    var status: MessageStatus? = null,
    var errorMessage: String? = "",
    var truncated: Boolean = false,
    var isComplete: Boolean = true,
    var inputTokens: Int? = null,
    var outputTokens: Int? = null,
    var cacheReadTokens: Int? = null,
    var cacheWriteTokens: Int? = null,
    var thumbnailBase64: String? = null,
) {
    @Transient
    val message: String =
        content.filterIsInstance<MessageContent.Text>().joinToString("") { it.text }
}

fun List<Message>.imageStorageKeys(): List<String> =
    flatMap { it.content.filterIsInstance<MessageContent.Image>() }.mapNotNull { it.storageKey }

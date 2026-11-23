package com.vnteam.talktoai.data.repositoryimpl

import com.vnteam.talktoai.data.database.SharedDatabase
import com.vnteam.talktoai.domain.mappers.ChatDBMapper
import com.vnteam.talktoai.domain.mappers.MessageDBMapper
import com.vnteam.talktoai.domain.models.Chat
import com.vnteam.talktoai.domain.models.Message
import com.vnteam.talktoai.domain.repositories.LocalSyncRepository

class LocalSyncRepositoryImpl(
    private val database: SharedDatabase,
    private val chatDBMapper: ChatDBMapper,
    private val messageDBMapper: MessageDBMapper,
) : LocalSyncRepository {

    override suspend fun upsertAll(chats: List<Chat>, messages: List<Message>) {
        val chatDBs = chatDBMapper.mapToImplModelList(chats)
        val messageDBs = messages.map { messageDBMapper.mapToImplModel(it) }
        database { db ->
            db.appDatabaseQueries.transaction {
                chatDBs.forEach { chat ->
                    db.appDatabaseQueries.insertChats(
                        id = chat.id,
                        name = chat.name,
                        updated = chat.updated,
                        listOrder = chat.listOrder,
                        aiTier = chat.aiTier,
                        temperature = chat.temperature,
                        context = chat.context,
                        aiProvider = chat.aiProvider
                    )
                }
                messageDBs.forEach { message ->
                    db.appDatabaseQueries.insertMessage(
                        message.id,
                        message.chatId,
                        message.author,
                        message.message,
                        message.updatedAt,
                        message.status,
                        message.errorMessage,
                        message.truncated,
                        message.contentJson,
                        message.isComplete,
                        message.inputTokens,
                        message.outputTokens,
                        message.cacheReadTokens,
                        message.cacheWriteTokens,
                        message.thumbnailBase64,
                    )
                }
            }
        }
    }
}

package com.vnteam.talktoai.domain.repositories

import com.vnteam.talktoai.domain.models.Chat
import com.vnteam.talktoai.domain.models.Message

interface LocalSyncRepository {

    suspend fun upsertAll(chats: List<Chat>, messages: List<Message>)
}

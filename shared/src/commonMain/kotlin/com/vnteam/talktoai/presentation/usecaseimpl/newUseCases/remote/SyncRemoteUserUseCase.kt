package com.vnteam.talktoai.presentation.usecaseimpl.newUseCases.remote

import com.vnteam.talktoai.data.network.Result
import com.vnteam.talktoai.domain.models.Chat
import com.vnteam.talktoai.domain.models.Message
import com.vnteam.talktoai.domain.models.RemoteUser
import com.vnteam.talktoai.domain.repositories.ChatRepository
import com.vnteam.talktoai.domain.repositories.LocalSyncRepository
import com.vnteam.talktoai.domain.repositories.MessageRepository
import com.vnteam.talktoai.domain.repositories.RemoteStoreRepository
import kotlinx.coroutines.flow.firstOrNull

class SyncRemoteUserUseCase(
    private val remoteStoreRepository: RemoteStoreRepository,
    private val chatRepository: ChatRepository,
    private val messageRepository: MessageRepository,
    private val localSyncRepository: LocalSyncRepository,
    private val syncRemoteSettingsUseCase: SyncRemoteSettingsUseCase,
) {

    suspend fun execute(): Result<RemoteUser> {
        return when (val result = remoteStoreRepository.getRemoteUser().firstOrNull()) {
            is Result.Success -> {
                val remoteUser = result.data ?: RemoteUser()
                val localChats = chatRepository.getChats().firstOrNull().orEmpty()
                val localMessages = messageRepository.getMessages().firstOrNull().orEmpty()

                val remoteChatsById = remoteUser.chats.associateBy { it.id }
                val remoteMessagesById = remoteUser.messages.associateBy { it.id }
                val localChatsById = localChats.associateBy { it.id }
                val localMessagesById = localMessages.associateBy { it.id }

                val chatsToStore = remoteUser.chats.filter { remote ->
                    val local = localChatsById[remote.id]
                    local == null || remote.version() > local.version()
                }
                val messagesToStore = remoteUser.messages.filter { remote ->
                    val local = localMessagesById[remote.id]
                    local == null || remote.version() > local.version()
                }
                localSyncRepository.upsertAll(chatsToStore, messagesToStore)

                val chatsToPush = localChats.filter { local ->
                    val remote = remoteChatsById[local.id]
                    remote == null || local.version() > remote.version()
                }
                val messagesToPush = localMessages.filter { local ->
                    val remote = remoteMessagesById[local.id]
                    remote == null || local.version() > remote.version()
                }
                if (chatsToPush.isNotEmpty() || messagesToPush.isNotEmpty()) {
                    remoteStoreRepository.updateRemoteUser(
                        RemoteUser(
                            chats = ArrayList(chatsToPush),
                            messages = ArrayList(messagesToPush)
                        )
                    ).firstOrNull()
                }

                syncRemoteSettingsUseCase.execute()
                Result.Success(remoteUser)
            }

            is Result.Failure -> result
            else -> Result.Failure("Remote sync failed")
        }
    }

    private fun Chat.version(): Long = updated ?: 0L

    private fun Message.version(): Long = updatedAt ?: 0L
}

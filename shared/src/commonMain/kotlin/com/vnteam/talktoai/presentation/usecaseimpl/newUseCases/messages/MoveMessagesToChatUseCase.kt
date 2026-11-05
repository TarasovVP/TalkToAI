package com.vnteam.talktoai.presentation.usecaseimpl.newUseCases.messages

import com.vnteam.talktoai.CommonExtensions.getUserAuth
import com.vnteam.talktoai.Constants
import com.vnteam.talktoai.data.network.Result
import com.vnteam.talktoai.domain.enums.isAuthorisedUser
import com.vnteam.talktoai.domain.repositories.ChatRepository
import com.vnteam.talktoai.domain.repositories.MessageRepository
import com.vnteam.talktoai.domain.repositories.PreferencesRepository
import com.vnteam.talktoai.domain.repositories.RemoteStoreRepository
import com.vnteam.talktoai.domain.usecase.UseCase
import kotlinx.coroutines.flow.firstOrNull
import kotlin.time.Clock

data class MoveMessagesParams(
    val messageIds: List<Long>,
    val targetChatId: Long,
)

class MoveMessagesToChatUseCase(
    private val preferencesRepository: PreferencesRepository,
    private val messageRepository: MessageRepository,
    private val chatRepository: ChatRepository,
    private val remoteStoreRepository: RemoteStoreRepository,
    private val isNetworkAvailable: () -> Boolean,
    private val now: () -> Long = { Clock.System.now().toEpochMilliseconds() },
) : UseCase<MoveMessagesParams, Result<Unit>> {

    override suspend fun execute(params: MoveMessagesParams): Result<Unit> {
        val targetChatId = params.targetChatId
        val messagesToMove = messageRepository.getMessagesByIds(params.messageIds)
            .filter { it.chatId != targetChatId }
            .sortedBy { it.updatedAt }
        if (messagesToMove.isEmpty()) return Result.Success(Unit)

        val targetChat = chatRepository.getChatById(targetChatId.toString()).firstOrNull()
            ?: return Result.Failure(ERROR_TARGET_CHAT_NOT_FOUND)

        val lastTargetTimestamp = messageRepository.getMessagesFromChat(targetChatId)
            .firstOrNull().orEmpty()
            .maxOfOrNull { it.updatedAt ?: 0L } ?: 0L
        val firstTimestamp = maxOf(now(), lastTargetTimestamp + 1)

        val movedMessages = messagesToMove.mapIndexed { index, message ->
            message.copy(chatId = targetChatId, updatedAt = firstTimestamp + index)
        }
        val updatedTargetChat = targetChat.copy(updated = firstTimestamp + movedMessages.size)

        val userAuth = preferencesRepository.getUserEmail().firstOrNull()
        if (userAuth.getUserAuth().isAuthorisedUser()) {
            if (!isNetworkAvailable()) {
                return Result.Failure(Constants.APP_NETWORK_UNAVAILABLE_REPEAT)
            }
            movedMessages.forEach { message ->
                val result = remoteStoreRepository.insertMessage(message).firstOrNull()
                if (result !is Result.Success) {
                    return result as? Result.Failure ?: Result.Failure(ERROR_REMOTE_MOVE_FAILED)
                }
            }
            val chatResult = remoteStoreRepository.updateChat(updatedTargetChat).firstOrNull()
            if (chatResult !is Result.Success) {
                return chatResult as? Result.Failure ?: Result.Failure(ERROR_REMOTE_MOVE_FAILED)
            }
        }

        messageRepository.updateMessages(movedMessages)
        chatRepository.updateChat(updatedTargetChat)
        return Result.Success(Unit)
    }

    companion object {
        const val ERROR_TARGET_CHAT_NOT_FOUND = "move_messages_target_chat_not_found"
        const val ERROR_REMOTE_MOVE_FAILED = "move_messages_remote_failed"
    }
}

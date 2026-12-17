package com.vnteam.talktoai.presentation.usecaseimpl.newUseCases.chats

import com.vnteam.talktoai.CommonExtensions.getUserAuth
import com.vnteam.talktoai.Constants
import com.vnteam.talktoai.data.network.Result
import com.vnteam.talktoai.domain.enums.isAuthorisedUser
import com.vnteam.talktoai.domain.models.Chat
import com.vnteam.talktoai.domain.repositories.ChatRepository
import com.vnteam.talktoai.domain.repositories.PreferencesRepository
import com.vnteam.talktoai.domain.repositories.RemoteStoreRepository
import com.vnteam.talktoai.domain.usecase.UseCase
import com.vnteam.talktoai.utils.NetworkState
import com.vnteam.talktoai.dateToMilliseconds
import com.vnteam.talktoai.domain.models.touched
import kotlinx.coroutines.flow.firstOrNull
import kotlin.time.Clock

class UpdateChatUseCase(
    private val networkState: NetworkState,
    private val preferencesRepository: PreferencesRepository,
    private val chatRepository: ChatRepository,
    private val remoteStoreRepository: RemoteStoreRepository,
    private val nowSeconds: () -> Long = { Clock.System.now().dateToMilliseconds() },
) : UseCase<Chat, Result<Unit>> {

    override suspend fun execute(params: Chat): Result<Unit> {
        val chat = params.touched(nowSeconds())
        val userAuth = preferencesRepository.getUserEmail().firstOrNull()
        if (userAuth.getUserAuth().isAuthorisedUser()) {
            if (!networkState.isNetworkAvailable()) {
                return Result.Failure(Constants.APP_NETWORK_UNAVAILABLE_REPEAT)
            }
            remoteStoreRepository.updateChat(chat).firstOrNull()
        }
        chatRepository.updateChat(chat)
        return Result.Success(Unit)
    }
}

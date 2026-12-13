package com.vnteam.talktoai.data.network

import com.vnteam.talktoai.data.network.ai.AiAuthTokenProvider
import com.vnteam.talktoai.presentation.usecaseimpl.newUseCases.authorisation.TokenRefreshManager
import com.vnteam.talktoai.presentation.usecaseimpl.newUseCases.settings.IdTokenUseCase
import kotlinx.coroutines.flow.firstOrNull

class AiAuthTokenProviderImpl(
    private val idTokenUseCase: IdTokenUseCase,
    private val tokenRefreshManager: TokenRefreshManager,
) : AiAuthTokenProvider {

    override suspend fun currentToken(): String? =
        (idTokenUseCase.get().firstOrNull() as? Result.Success)?.data?.takeIf { it.isNotEmpty() }

    override suspend fun refreshToken(staleToken: String?): String? =
        tokenRefreshManager.tryRefreshToken(staleToken)
}

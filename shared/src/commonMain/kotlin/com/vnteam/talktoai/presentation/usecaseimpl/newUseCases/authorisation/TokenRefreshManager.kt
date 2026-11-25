package com.vnteam.talktoai.presentation.usecaseimpl.newUseCases.authorisation

import com.vnteam.talktoai.data.network.Result
import com.vnteam.talktoai.presentation.usecaseimpl.newUseCases.settings.IdTokenUseCase
import com.vnteam.talktoai.presentation.usecaseimpl.newUseCases.settings.RefreshTokenUseCase
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class TokenRefreshManager(
    private val refreshTokenUseCase: RefreshTokenUseCase,
    private val idTokenUseCase: IdTokenUseCase,
    private val exchangeAndStoreTokenUseCase: ExchangeAndStoreTokenUseCase,
) {
    private val mutex = Mutex()

    suspend fun tryRefreshToken(staleIdToken: String? = null): String? = mutex.withLock {
        val current = (idTokenUseCase.get().firstOrNull() as? Result.Success)?.data
        if (!staleIdToken.isNullOrEmpty() && !current.isNullOrEmpty() && current != staleIdToken) {
            return@withLock current
        }
        val stored = (refreshTokenUseCase.get().firstOrNull() as? Result.Success)?.data
        if (stored.isNullOrEmpty()) return@withLock null
        val fresh = exchangeAndStoreTokenUseCase.execute(stored)
        if (!fresh.isNullOrEmpty()) idTokenUseCase.set(fresh)
        fresh
    }
}

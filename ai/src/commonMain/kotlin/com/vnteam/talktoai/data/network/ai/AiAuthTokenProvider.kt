package com.vnteam.talktoai.data.network.ai

interface AiAuthTokenProvider {
    suspend fun currentToken(): String?
    suspend fun refreshToken(staleToken: String?): String?
}

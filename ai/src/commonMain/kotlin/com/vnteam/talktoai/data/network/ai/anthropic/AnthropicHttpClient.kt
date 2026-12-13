package com.vnteam.talktoai.data.network.ai.anthropic

import com.vnteam.talktoai.data.network.NetworkConstants
import com.vnteam.talktoai.data.network.ai.AiAuthTokenProvider
import com.vnteam.talktoai.data.network.ai.aiProxyUrl
import com.vnteam.talktoai.data.network.ai.installAiProxyAuth
import com.vnteam.talktoai.data.network.ai.isDebug
import com.vnteam.talktoai.data.network.ai.platformLogger
import io.ktor.client.HttpClient
import io.ktor.client.plugins.DefaultRequest
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.logging.LogLevel
import io.ktor.client.plugins.logging.Logging
import io.ktor.client.request.header
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.contentType
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json

class AnthropicHttpClient(json: Json, tokenProvider: AiAuthTokenProvider) {
    internal val httpClient = HttpClient {
        install(ContentNegotiation) {
            json(json)
        }
        install(DefaultRequest) {
            url(aiProxyUrl(PROXY_PATH))
            contentType(ContentType.Application.Json)
            header(NetworkConstants.ANTHROPIC_VERSION_HEADER, NetworkConstants.ANTHROPIC_VERSION)
        }
        install(Logging) {
            logger = platformLogger()
            level = if (isDebug) LogLevel.ALL else LogLevel.NONE
            sanitizeHeader { header -> header == HttpHeaders.Authorization }
        }
    }.also { it.installAiProxyAuth(tokenProvider) }

    private companion object {
        const val PROXY_PATH = "anthropic"
    }
}

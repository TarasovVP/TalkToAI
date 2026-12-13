package com.vnteam.talktoai.data.network.ai

import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpSend
import io.ktor.client.plugins.plugin
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.header
import io.ktor.client.request.takeFrom
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.CancellationException
import secrets.Secrets

private const val BEARER_PREFIX = "Bearer "

internal fun aiProxyUrl(providerPath: String): String =
    "${Secrets.AI_PROXY_BASE_URL.trimEnd('/')}/$providerPath/"

internal fun HttpClient.installAiProxyAuth(tokenProvider: AiAuthTokenProvider) {
    plugin(HttpSend).intercept { request ->
        val token = tokenProvider.currentToken()
        if (!token.isNullOrEmpty()) request.withBearer(token)
        val call = execute(request)
        if (call.response.status != HttpStatusCode.Unauthorized || token.isNullOrEmpty()) {
            return@intercept call
        }
        val fresh = try {
            tokenProvider.refreshToken(token)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        }
        if (fresh.isNullOrEmpty()) return@intercept call
        val retry = HttpRequestBuilder().takeFrom(request)
        retry.withBearer(fresh)
        execute(retry)
    }
}

private fun HttpRequestBuilder.withBearer(token: String) {
    headers.remove(HttpHeaders.Authorization)
    header(HttpHeaders.Authorization, "$BEARER_PREFIX$token")
}

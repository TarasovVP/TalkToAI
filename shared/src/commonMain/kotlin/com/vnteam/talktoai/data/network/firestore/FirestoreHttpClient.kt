package com.vnteam.talktoai.data.network.firestore

import io.ktor.client.HttpClient
import io.ktor.client.plugins.DefaultRequest
import io.ktor.client.plugins.HttpSend
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.plugin
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.header
import io.ktor.client.request.takeFrom
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.Json
import secrets.Secrets

class FirestoreHttpClient(
    json: Json,
    private val refreshIdToken: suspend (staleIdToken: String?) -> String? = { null },
) {
    val httpClient = HttpClient {
        install(ContentNegotiation) {
            json(json)
        }
        install(DefaultRequest) {
            url(Secrets.FIRESTORE_BASE_URL)
            contentType(ContentType.Application.Json)
        }
    }.also { client ->
        client.plugin(HttpSend).intercept { request ->
            val call = execute(request)
            val staleToken = request.headers[HttpHeaders.Authorization]
                ?.removePrefix(BEARER_PREFIX)
            if (call.response.status != HttpStatusCode.Unauthorized || staleToken.isNullOrEmpty()) {
                return@intercept call
            }
            val freshToken = try {
                refreshIdToken(staleToken)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                null
            }
            if (freshToken.isNullOrEmpty()) return@intercept call
            val retry = HttpRequestBuilder().takeFrom(request)
            retry.headers.remove(HttpHeaders.Authorization)
            retry.header(HttpHeaders.Authorization, "$BEARER_PREFIX$freshToken")
            execute(retry)
        }
    }

    private companion object {
        const val BEARER_PREFIX = "Bearer "
    }
}

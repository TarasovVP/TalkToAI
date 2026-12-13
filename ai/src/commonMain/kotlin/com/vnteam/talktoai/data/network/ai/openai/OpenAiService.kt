package com.vnteam.talktoai.data.network.ai.openai

import com.vnteam.talktoai.data.network.ai.openai.request.ApiRequest
import io.ktor.client.request.preparePost
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse

class OpenAiService(
    private val openAiHttpClient: OpenAiHttpClient,
) {
    suspend fun <T> sendRequest(
        apiRequest: ApiRequest,
        block: suspend (HttpResponse) -> T,
    ): T {
        return openAiHttpClient.httpClient.preparePost(CHAT_COMPLETION) {
            setBody(apiRequest)
        }.execute(block)
    }
}

private const val CHAT_COMPLETION = "v1/chat/completions"

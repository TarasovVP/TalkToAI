package com.vnteam.talktoai.presentation.usecaseimpl.newUseCases.authorisation

import kotlinx.coroutines.CancellationException

class UnauthorizedSessionHandler(
    private val refreshToken: suspend () -> String?,
    private val resyncSession: suspend () -> Unit,
    private val endSession: suspend () -> Unit,
    private val now: () -> Long,
    private val repeatWindowMillis: Long = REPEAT_WINDOW_MILLIS,
) {
    enum class Outcome { RECOVERED, TRANSIENT_FAILURE, SESSION_ENDED }

    private var lastRecoveryAt: Long? = null

    suspend fun handle(): Outcome {
        val currentTime = now()
        val lastRecovery = lastRecoveryAt
        if (lastRecovery != null && currentTime - lastRecovery < repeatWindowMillis) {
            lastRecoveryAt = null
            endSession()
            return Outcome.SESSION_ENDED
        }
        val token = try {
            refreshToken()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            return Outcome.TRANSIENT_FAILURE
        }
        if (token.isNullOrEmpty()) {
            lastRecoveryAt = null
            endSession()
            return Outcome.SESSION_ENDED
        }
        lastRecoveryAt = currentTime
        try {
            resyncSession()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
        }
        return Outcome.RECOVERED
    }

    private companion object {
        const val REPEAT_WINDOW_MILLIS = 30_000L
    }
}

package com.vnteam.talktoai

import com.vnteam.talktoai.presentation.usecaseimpl.newUseCases.authorisation.TokenRefreshNetworkException
import com.vnteam.talktoai.presentation.usecaseimpl.newUseCases.authorisation.UnauthorizedSessionHandler
import com.vnteam.talktoai.presentation.usecaseimpl.newUseCases.authorisation.UnauthorizedSessionHandler.Outcome
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class UnauthorizedSessionHandlerTest {

    private class Harness(
        var token: String? = "fresh",
        var refreshError: Exception? = null,
        var syncError: Exception? = null,
    ) {
        var time = 0L
        var refreshes = 0
        var syncs = 0
        var ended = 0

        val handler = UnauthorizedSessionHandler(
            refreshToken = {
                refreshes++
                refreshError?.let { throw it }
                token
            },
            resyncSession = {
                syncs++
                syncError?.let { throw it }
            },
            endSession = { ended++ },
            now = { time },
            repeatWindowMillis = 30_000L
        )
    }

    @Test
    fun refreshesAndResyncsOnFirstEvent() = runTest {
        val h = Harness()
        assertEquals(Outcome.RECOVERED, h.handler.handle())
        assertEquals(1, h.refreshes)
        assertEquals(1, h.syncs)
        assertEquals(0, h.ended)
    }

    @Test
    fun repeatedEventWithinWindowEndsSessionWithoutResyncing() = runTest {
        val h = Harness()
        h.handler.handle()
        h.time = 5_000L
        assertEquals(Outcome.SESSION_ENDED, h.handler.handle())
        assertEquals(1, h.refreshes)
        assertEquals(1, h.syncs)
        assertEquals(1, h.ended)
    }

    @Test
    fun eventAfterWindowIsHandledAsNewRecovery() = runTest {
        val h = Harness()
        h.handler.handle()
        h.time = 31_000L
        assertEquals(Outcome.RECOVERED, h.handler.handle())
        assertEquals(2, h.refreshes)
        assertEquals(2, h.syncs)
        assertEquals(0, h.ended)
    }

    @Test
    fun missingTokenEndsSession() = runTest {
        val h = Harness(token = null)
        assertEquals(Outcome.SESSION_ENDED, h.handler.handle())
        assertEquals(0, h.syncs)
        assertEquals(1, h.ended)
    }

    @Test
    fun emptyTokenEndsSession() = runTest {
        val h = Harness(token = "")
        assertEquals(Outcome.SESSION_ENDED, h.handler.handle())
        assertEquals(1, h.ended)
    }

    @Test
    fun networkErrorDuringRefreshKeepsSession() = runTest {
        val h = Harness(refreshError = TokenRefreshNetworkException("offline"))
        assertEquals(Outcome.TRANSIENT_FAILURE, h.handler.handle())
        assertEquals(0, h.syncs)
        assertEquals(0, h.ended)
    }

    @Test
    fun failedRefreshDoesNotStartRepeatWindow() = runTest {
        val h = Harness(refreshError = TokenRefreshNetworkException("offline"))
        h.handler.handle()
        h.refreshError = null
        h.time = 1_000L
        assertEquals(Outcome.RECOVERED, h.handler.handle())
    }

    @Test
    fun syncFailureStillCountsAsRecovered() = runTest {
        val h = Harness(syncError = IllegalStateException("boom"))
        assertEquals(Outcome.RECOVERED, h.handler.handle())
        assertEquals(0, h.ended)
    }

    @Test
    fun sessionEndResetsWindow() = runTest {
        val h = Harness()
        h.handler.handle()
        h.time = 1_000L
        h.handler.handle()
        h.time = 2_000L
        assertEquals(Outcome.RECOVERED, h.handler.handle())
    }
}

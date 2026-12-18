package com.vnteam.talktoai

import com.vnteam.talktoai.presentation.usecaseimpl.newUseCases.authorisation.AccountSwitchGuard
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AccountSwitchGuardTest {

    private var clears = 0

    private fun guard(storedUid: String?) = AccountSwitchGuard(
        readStoredUid = { storedUid },
        clearLocalData = { clears++ }
    )

    @Test
    fun clearsLocalDataWhenDifferentAccountSignsIn() = runTest {
        assertTrue(guard("uid-a").prepareFor("uid-b"))
        assertEquals(1, clears)
    }

    @Test
    fun keepsLocalDataWhenSameAccountSignsInAgain() = runTest {
        assertFalse(guard("uid-a").prepareFor("uid-a"))
        assertEquals(0, clears)
    }

    @Test
    fun keepsLocalDataWhenNoAccountWasStored() = runTest {
        assertFalse(guard("").prepareFor("uid-b"))
        assertFalse(guard(null).prepareFor("uid-b"))
        assertEquals(0, clears)
    }

    @Test
    fun clearsWhenNewUidIsUnknown() = runTest {
        assertTrue(guard("uid-a").prepareFor(null))
        assertEquals(1, clears)
    }
}

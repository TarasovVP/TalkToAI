package com.vnteam.talktoai.presentation.usecaseimpl.newUseCases.authorisation

class AccountSwitchGuard(
    private val readStoredUid: suspend () -> String?,
    private val clearLocalData: suspend () -> Unit,
) {
    suspend fun prepareFor(newUid: String?): Boolean {
        val storedUid = readStoredUid()
        if (storedUid.isNullOrEmpty() || storedUid == newUid) return false
        clearLocalData()
        return true
    }
}

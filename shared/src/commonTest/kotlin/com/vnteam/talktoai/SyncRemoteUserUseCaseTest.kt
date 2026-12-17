package com.vnteam.talktoai

import com.vnteam.talktoai.data.network.Result
import com.vnteam.talktoai.domain.aimodels.RawAiModelsConfig
import com.vnteam.talktoai.domain.enums.MessageStatus
import com.vnteam.talktoai.domain.models.Chat
import com.vnteam.talktoai.domain.models.touched
import com.vnteam.talktoai.domain.models.Message
import com.vnteam.talktoai.domain.models.MessageContent
import com.vnteam.talktoai.domain.models.RemoteUser
import com.vnteam.talktoai.domain.repositories.ChatRepository
import com.vnteam.talktoai.domain.repositories.LocalSyncRepository
import com.vnteam.talktoai.domain.repositories.MessageRepository
import com.vnteam.talktoai.domain.repositories.PreferencesRepository
import com.vnteam.talktoai.domain.repositories.RemoteStoreRepository
import com.vnteam.talktoai.presentation.usecaseimpl.newUseCases.remote.SyncRemoteSettingsUseCase
import com.vnteam.talktoai.presentation.usecaseimpl.newUseCases.remote.SyncRemoteUserUseCase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull

private class FakeMessageRepo(private var messages: List<Message>) : MessageRepository {
    var cleared = false
    override suspend fun insertMessages(messages: List<Message>) = TODO()

    override suspend fun insertMessage(message: Message) = TODO()
    override suspend fun getMessages(): Flow<List<Message>> = flowOf(messages)
    override suspend fun getMessagesFromChat(chatId: Long) = TODO()
    override suspend fun getMessagesByIds(ids: List<Long>) = TODO()
    override suspend fun deleteMessage(id: Long) = TODO()
    override suspend fun deleteMessages(messageIds: List<Long>) = TODO()
    override suspend fun deleteMessagesFromChat(chatId: Long) = TODO()
    override suspend fun updateMessages(messages: List<Message>) = TODO()
    override suspend fun clearMessages() {
        cleared = true
    }
}

private class FakeChatRepo(private val chats: List<Chat> = emptyList()) : ChatRepository {
    var cleared = false
    override suspend fun clearChats() {
        cleared = true
    }
    override suspend fun getChatById(chatId: String) = TODO()
    override suspend fun insertChats(chats: List<Chat>) {}
    override suspend fun insertChat(chat: Chat) = TODO()
    override suspend fun getChats(): Flow<List<Chat>> = flowOf(chats)
    override suspend fun getLastUpdatedChat() = TODO()
    override suspend fun updateChat(chat: Chat) = TODO()
    override suspend fun deleteChat(chat: Chat) = TODO()
    override suspend fun updateChats(chats: List<Chat>) = TODO()
}

private class FakeRemoteStore(private val remoteUser: RemoteUser) : RemoteStoreRepository {
    override fun getRemoteUser(): Flow<Result<RemoteUser>> = flowOf(Result.Success(remoteUser))
    override fun getRemoteSettings(): Flow<Result<Map<String, String?>>> =
        flowOf(Result.Success(emptyMap()))

    override fun insertRemoteUser(remoteUser: RemoteUser) = TODO()
    var pushed: RemoteUser? = null
    override fun updateRemoteUser(remoteUser: RemoteUser): Flow<Unit> {
        pushed = remoteUser
        return flowOf(Unit)
    }
    override fun deleteRemoteUser() = TODO()
    override fun updateRemoteChats(chats: List<Chat>) = TODO()
    override fun addRemoteChatListener() = TODO()
    override fun addRemoteMessageListener() = TODO()
    override fun removeRemoteChatListener() = TODO()
    override fun removeRemoteMessageListener() = TODO()
    override fun insertChat(chat: Chat) = TODO()
    override fun updateChat(chat: Chat) = TODO()
    override fun deleteChat(chat: Chat) = TODO()
    override fun insertMessage(message: Message) = TODO()
    override fun deleteMessages(messageIds: List<String>) = TODO()
    override fun deleteMessagesByChatId(chatId: Long) = TODO()
    override fun setReviewVoted() = TODO()
    override fun getPrivacyPolicy(appLang: String) = TODO()
    override fun getAiModelsConfig(): Flow<Result<RawAiModelsConfig>> = TODO()
    override fun setRemoteSettings(settings: Map<String, String?>) = TODO()
}

private class FakeLocalSync : LocalSyncRepository {
    var chats: List<Chat>? = null
    var messages: List<Message>? = null
    override suspend fun upsertAll(chats: List<Chat>, messages: List<Message>) {
        this.chats = chats
        this.messages = messages
    }
}

private class FakeSyncPreferences : PreferencesRepository {
    override fun getIsDarkTheme() = TODO()
    override suspend fun setIsDarkTheme(isDarkTheme: Boolean) = TODO()
    override fun getLanguage() = TODO()
    override suspend fun setLanguage(language: String) = TODO()
    override fun getIsBoardingSeen() = TODO()
    override suspend fun setOnBoardingSeen(isOnBoardingSeen: Boolean) = TODO()
    override fun getUserEmail() = TODO()
    override suspend fun setUserEmail(userEmail: String) = TODO()
    override fun getIdToken() = TODO()
    override suspend fun setIdToken(idToken: String) = TODO()
    override fun getIsReviewVoted() = TODO()
    override suspend fun setReviewVoted(isReviewVoted: Boolean) = TODO()
    override fun getAiTier() = TODO()
    override suspend fun setAiTier(tier: String) = TODO()
    override fun getAiProvider() = TODO()
    override suspend fun setAiProvider(provider: String) = TODO()
    override fun getAiModelsCache() = TODO()
    override suspend fun setAiModelsCache(json: String) = TODO()
    override fun getAiModelsFetchedAt() = TODO()
    override suspend fun setAiModelsFetchedAt(timestamp: String) = TODO()
    override fun getGlobalSystemContext() = TODO()
    override suspend fun setGlobalSystemContext(context: String) = TODO()
    override fun getUid() = TODO()
    override suspend fun setUid(uid: String) = TODO()
    override fun getRefreshToken() = TODO()
    override suspend fun setRefreshToken(refreshToken: String) = TODO()
}

class SyncRemoteUserUseCaseTest {

    private fun build(
        remote: RemoteUser,
        localChats: List<Chat> = emptyList(),
        localMessages: List<Message> = emptyList(),
    ): Fixture {
        val remoteStore = FakeRemoteStore(remote)
        val chatRepo = FakeChatRepo(localChats)
        val messageRepo = FakeMessageRepo(localMessages)
        val localSync = FakeLocalSync()
        val useCase = SyncRemoteUserUseCase(
            remoteStoreRepository = remoteStore,
            chatRepository = chatRepo,
            messageRepository = messageRepo,
            localSyncRepository = localSync,
            syncRemoteSettingsUseCase = SyncRemoteSettingsUseCase(
                FakeRemoteStore(RemoteUser()),
                FakeSyncPreferences(),
            ),
        )
        return Fixture(useCase, remoteStore, chatRepo, messageRepo, localSync)
    }

    private class Fixture(
        val useCase: SyncRemoteUserUseCase,
        val remoteStore: FakeRemoteStore,
        val chatRepo: FakeChatRepo,
        val messageRepo: FakeMessageRepo,
        val localSync: FakeLocalSync,
    )

    private fun text(id: Long, updatedAt: Long?, body: String = "t") =
        Message(id = id, chatId = 10L, updatedAt = updatedAt, content = listOf(MessageContent.Text(body)))

    @Test
    fun syncNeverClearsLocalData() = runTest {
        val f = build(RemoteUser(messages = arrayListOf(text(1L, 5L))), localMessages = listOf(text(2L, 1L)))

        f.useCase.execute()

        assertFalse(f.messageRepo.cleared)
        assertFalse(f.chatRepo.cleared)
    }

    @Test
    fun newerRemoteMessageIsStoredAndOlderRemoteIsSkipped() = runTest {
        val newerRemote = text(1L, 20L, "remote")
        val olderRemote = text(2L, 5L, "remote")
        val f = build(
            RemoteUser(messages = arrayListOf(newerRemote, olderRemote)),
            localMessages = listOf(text(1L, 10L, "local"), text(2L, 10L, "local")),
        )

        val result = f.useCase.execute()

        assertIs<Result.Success<RemoteUser>>(result)
        assertEquals(listOf(newerRemote), f.localSync.messages)
    }

    @Test
    fun tiedTimestampKeepsLocalMessage() = runTest {
        val f = build(
            RemoteUser(messages = arrayListOf(text(1L, 10L, "remote"))),
            localMessages = listOf(text(1L, 10L, "local")),
        )

        f.useCase.execute()

        assertEquals(emptyList<Message>(), f.localSync.messages)
        assertNull(f.remoteStore.pushed)
    }

    @Test
    fun localOnlyAndLocallyNewerItemsArePushedToRemote() = runTest {
        val localOnly = text(3L, 1L)
        val localNewer = text(1L, 30L, "local")
        val f = build(
            RemoteUser(messages = arrayListOf(text(1L, 10L, "remote"))),
            localMessages = listOf(localNewer, localOnly),
        )

        f.useCase.execute()

        assertEquals(listOf(localNewer, localOnly), f.remoteStore.pushed?.messages?.toList())
    }

    @Test
    fun chatsAreMergedByUpdatedTimestamp() = runTest {
        val remoteNewer = Chat(id = 1L, name = "remote", updated = 50L)
        val localNewer = Chat(id = 2L, name = "local", updated = 50L)
        val f = build(
            RemoteUser(
                chats = arrayListOf(remoteNewer, Chat(id = 2L, name = "remote", updated = 10L))
            ),
            localChats = listOf(Chat(id = 1L, name = "local", updated = 10L), localNewer),
        )

        f.useCase.execute()

        assertEquals(listOf(remoteNewer), f.localSync.chats)
        assertEquals(listOf(localNewer), f.remoteStore.pushed?.chats?.toList())
    }

    private fun withStatus(id: Long, updatedAt: Long, status: MessageStatus, body: String) =
        Message(
            id = id,
            chatId = 10L,
            updatedAt = updatedAt,
            status = status,
            content = listOf(MessageContent.Text(body))
        )

    @Test
    fun completedLocalMessageReplacesStaleRequestingRemoteAtSameTimestamp() = runTest {
        val local = withStatus(1L, 10L, MessageStatus.SUCCESS, "answer")
        val f = build(
            RemoteUser(messages = arrayListOf(withStatus(1L, 10L, MessageStatus.REQUESTING, ""))),
            localMessages = listOf(local),
        )

        f.useCase.execute()

        assertEquals(emptyList<Message>(), f.localSync.messages)
        assertEquals(listOf(local), f.remoteStore.pushed?.messages?.toList())
    }

    @Test
    fun completedRemoteMessageReplacesLocalRequestingAtSameTimestamp() = runTest {
        val remote = withStatus(1L, 10L, MessageStatus.SUCCESS, "answer")
        val f = build(
            RemoteUser(messages = arrayListOf(remote)),
            localMessages = listOf(withStatus(1L, 10L, MessageStatus.REQUESTING, "")),
        )

        f.useCase.execute()

        assertEquals(listOf(remote), f.localSync.messages)
        assertNull(f.remoteStore.pushed)
    }

    @Test
    fun touchedChatAlwaysAdvancesVersion() {
        val chat = Chat(id = 1L, updated = 100L)
        assertEquals(200L, chat.touched(200L).updated)
        assertEquals(101L, chat.touched(100L).updated)
        assertEquals(101L, chat.touched(50L).updated)
        assertEquals(5L, Chat(id = 1L).touched(5L).updated)
    }

    @Test
    fun chatEditedOnOtherDeviceWinsMerge() = runTest {
        val local = Chat(id = 1L, name = "old", updated = 100L)
        val remote = Chat(id = 1L, name = "new", updated = 100L).touched(100L)
        val f = build(RemoteUser(chats = arrayListOf(remote)), localChats = listOf(local))

        f.useCase.execute()

        assertEquals(listOf(remote), f.localSync.chats)
    }
}

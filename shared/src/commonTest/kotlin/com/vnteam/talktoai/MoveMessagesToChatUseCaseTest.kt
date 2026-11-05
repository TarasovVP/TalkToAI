package com.vnteam.talktoai

import com.vnteam.talktoai.data.network.Result
import com.vnteam.talktoai.domain.models.Chat
import com.vnteam.talktoai.domain.models.Message
import com.vnteam.talktoai.domain.models.RemoteUser
import com.vnteam.talktoai.domain.repositories.ChatRepository
import com.vnteam.talktoai.domain.repositories.MessageRepository
import com.vnteam.talktoai.domain.repositories.PreferencesRepository
import com.vnteam.talktoai.domain.repositories.RemoteStoreRepository
import com.vnteam.talktoai.presentation.usecaseimpl.newUseCases.messages.MoveMessagesParams
import com.vnteam.talktoai.presentation.usecaseimpl.newUseCases.messages.MoveMessagesToChatUseCase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

private class MoveFakeMessages(initial: List<Message>) : MessageRepository {
    val messages = initial.toMutableList()

    override suspend fun getMessagesByIds(ids: List<Long>) = messages.filter { it.id in ids }
    override suspend fun getMessagesFromChat(chatId: Long): Flow<List<Message>> =
        flowOf(messages.filter { it.chatId == chatId }.sortedBy { it.updatedAt })

    override suspend fun updateMessages(messages: List<Message>) {
        val ids = messages.map { it.id }
        this.messages.removeAll { it.id in ids }
        this.messages.addAll(messages)
    }

    override suspend fun insertMessages(messages: List<Message>) = TODO()
    override suspend fun insertMessage(message: Message) = TODO()
    override suspend fun getMessages() = TODO()
    override suspend fun deleteMessage(id: Long) = TODO()
    override suspend fun deleteMessages(messageIds: List<Long>) = TODO()
    override suspend fun deleteMessagesFromChat(chatId: Long) = TODO()
    override suspend fun clearMessages() = TODO()
}

private class MoveFakeChats(initial: List<Chat>) : ChatRepository {
    val chats = initial.toMutableList()

    override suspend fun getChatById(chatId: String): Flow<Chat?> =
        flowOf(chats.firstOrNull { it.id.toString() == chatId })

    override suspend fun updateChat(chat: Chat) {
        val index = chats.indexOfFirst { it.id == chat.id }
        if (index >= 0) chats[index] = chat
    }

    override suspend fun clearChats() = TODO()
    override suspend fun insertChats(chats: List<Chat>) = TODO()
    override suspend fun insertChat(chat: Chat) = TODO()
    override suspend fun getChats() = TODO()
    override suspend fun getLastUpdatedChat() = TODO()
    override suspend fun deleteChat(chat: Chat) = TODO()
    override suspend fun updateChats(chats: List<Chat>) = TODO()
}

private class MoveFakePrefs(private val email: String?) : PreferencesRepository {
    override fun getUserEmail(): Flow<String?> = flowOf(email)

    override fun getIsDarkTheme() = TODO()
    override suspend fun setIsDarkTheme(isDarkTheme: Boolean) = TODO()
    override fun getLanguage() = TODO()
    override suspend fun setLanguage(language: String) = TODO()
    override fun getIsBoardingSeen() = TODO()
    override suspend fun setOnBoardingSeen(isOnBoardingSeen: Boolean) = TODO()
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

private class MoveFakeRemote(
    private val messageResult: Result<Unit> = Result.Success(Unit),
    private val chatResult: Result<Unit> = Result.Success(Unit),
) : RemoteStoreRepository {
    val insertedMessages = mutableListOf<Message>()
    val updatedChats = mutableListOf<Chat>()

    override fun insertMessage(message: Message): Flow<Result<Unit>> {
        insertedMessages += message
        return flowOf(messageResult)
    }

    override fun updateChat(chat: Chat): Flow<Result<Unit>> {
        updatedChats += chat
        return flowOf(chatResult)
    }

    override fun insertRemoteUser(remoteUser: RemoteUser) = TODO()
    override fun updateRemoteUser(remoteUser: RemoteUser) = TODO()
    override fun getRemoteUser() = TODO()
    override fun deleteRemoteUser() = TODO()
    override fun updateRemoteChats(chats: List<Chat>) = TODO()
    override fun addRemoteChatListener() = TODO()
    override fun addRemoteMessageListener() = TODO()
    override fun removeRemoteChatListener() = TODO()
    override fun removeRemoteMessageListener() = TODO()
    override fun insertChat(chat: Chat) = TODO()
    override fun deleteChat(chat: Chat) = TODO()
    override fun deleteMessages(messageIds: List<String>) = TODO()
    override fun deleteMessagesByChatId(chatId: Long) = TODO()
    override fun setReviewVoted() = TODO()
    override fun getPrivacyPolicy(appLang: String) = TODO()
    override fun getAiModelsConfig() = TODO()
    override fun getRemoteSettings() = TODO()
    override fun setRemoteSettings(settings: Map<String, String?>) = TODO()
}

class MoveMessagesToChatUseCaseTest {

    private val sourceChatId = 10L
    private val targetChatId = 20L

    private fun message(id: Long, chatId: Long, updatedAt: Long) =
        Message(id = id, chatId = chatId, updatedAt = updatedAt)

    private fun chats() = listOf(
        Chat(id = sourceChatId, name = "Currency", updated = 100),
        Chat(id = targetChatId, name = "English", updated = 50),
    )

    private class Setup(
        val messages: MoveFakeMessages,
        val chats: MoveFakeChats,
        val remote: MoveFakeRemote,
        val useCase: MoveMessagesToChatUseCase,
    )

    private fun setup(
        initialMessages: List<Message>,
        email: String? = null,
        networkAvailable: Boolean = true,
        now: Long = 1_000,
        remote: MoveFakeRemote = MoveFakeRemote(),
        initialChats: List<Chat> = chats(),
    ): Setup {
        val messageRepo = MoveFakeMessages(initialMessages)
        val chatRepo = MoveFakeChats(initialChats)
        return Setup(
            messageRepo,
            chatRepo,
            remote,
            MoveMessagesToChatUseCase(
                MoveFakePrefs(email),
                messageRepo,
                chatRepo,
                remote,
                isNetworkAvailable = { networkAvailable },
                now = { now }
            )
        )
    }

    private fun Setup.chatOf(id: Long) = messages.messages.filter { it.chatId == id }
        .sortedBy { it.updatedAt }

    @Test
    fun movedMessagesAreAppendedAfterTheLastMessageOfTheTargetChat() = runTest {
        val s = setup(
            listOf(
                message(1, sourceChatId, 100),
                message(2, sourceChatId, 200),
                message(3, targetChatId, 5_000),
            )
        )

        val result = s.useCase.execute(MoveMessagesParams(listOf(1, 2), targetChatId))

        assertIs<Result.Success<Unit>>(result)
        assertEquals(listOf(3L, 1L, 2L), s.chatOf(targetChatId).map { it.id })
        assertEquals(listOf(5_000L, 5_001L, 5_002L), s.chatOf(targetChatId).map { it.updatedAt })
        assertTrue(s.chatOf(sourceChatId).isEmpty())
    }

    @Test
    fun movedMessagesKeepTheirRelativeOrderRegardlessOfSelectionOrder() = runTest {
        val s = setup(
            listOf(
                message(1, sourceChatId, 100),
                message(2, sourceChatId, 200),
            )
        )

        s.useCase.execute(MoveMessagesParams(listOf(2, 1), targetChatId))

        assertEquals(listOf(1L, 2L), s.chatOf(targetChatId).map { it.id })
    }

    @Test
    fun currentTimeIsUsedWhenItIsLaterThanTheLastTargetMessage() = runTest {
        val s = setup(
            listOf(
                message(1, sourceChatId, 100),
                message(3, targetChatId, 500),
            ),
            now = 9_000
        )

        s.useCase.execute(MoveMessagesParams(listOf(1), targetChatId))

        assertEquals(9_000L, s.messages.messages.first { it.id == 1L }.updatedAt)
    }

    @Test
    fun messagesThatWereNotSelectedStayInTheSourceChat() = runTest {
        val s = setup(
            listOf(
                message(1, sourceChatId, 100),
                message(2, sourceChatId, 200),
            )
        )

        s.useCase.execute(MoveMessagesParams(listOf(1), targetChatId))

        assertEquals(listOf(2L), s.chatOf(sourceChatId).map { it.id })
        assertEquals(200L, s.messages.messages.first { it.id == 2L }.updatedAt)
    }

    @Test
    fun targetChatUpdatedTimestampIsRefreshedAndSourceChatIsUntouched() = runTest {
        val s = setup(listOf(message(1, sourceChatId, 100)), now = 1_000)

        s.useCase.execute(MoveMessagesParams(listOf(1), targetChatId))

        assertEquals(1_001L, s.chats.chats.first { it.id == targetChatId }.updated)
        assertEquals(100L, s.chats.chats.first { it.id == sourceChatId }.updated)
    }

    @Test
    fun messagesAlreadyInTheTargetChatAreIgnored() = runTest {
        val s = setup(listOf(message(3, targetChatId, 500)))

        val result = s.useCase.execute(MoveMessagesParams(listOf(3), targetChatId))

        assertIs<Result.Success<Unit>>(result)
        assertEquals(500L, s.messages.messages.single().updatedAt)
        assertEquals(50L, s.chats.chats.first { it.id == targetChatId }.updated)
    }

    @Test
    fun emptySelectionDoesNothing() = runTest {
        val s = setup(listOf(message(1, sourceChatId, 100)), email = "user@mail.com")

        val result = s.useCase.execute(MoveMessagesParams(emptyList(), targetChatId))

        assertIs<Result.Success<Unit>>(result)
        assertTrue(s.remote.insertedMessages.isEmpty())
        assertEquals(sourceChatId, s.messages.messages.single().chatId)
    }

    @Test
    fun missingTargetChatFailsWithoutChangingMessages() = runTest {
        val s = setup(
            listOf(message(1, sourceChatId, 100)),
            initialChats = listOf(Chat(id = sourceChatId, name = "Currency", updated = 100))
        )

        val result = s.useCase.execute(MoveMessagesParams(listOf(1), targetChatId))

        val failure = assertIs<Result.Failure>(result)
        assertEquals(MoveMessagesToChatUseCase.ERROR_TARGET_CHAT_NOT_FOUND, failure.errorMessage)
        assertEquals(sourceChatId, s.messages.messages.single().chatId)
    }

    @Test
    fun unauthorisedUserDoesNotTouchTheCloud() = runTest {
        val s = setup(listOf(message(1, sourceChatId, 100)), email = null)

        val result = s.useCase.execute(MoveMessagesParams(listOf(1), targetChatId))

        assertIs<Result.Success<Unit>>(result)
        assertTrue(s.remote.insertedMessages.isEmpty())
        assertTrue(s.remote.updatedChats.isEmpty())
        assertEquals(targetChatId, s.messages.messages.single().chatId)
    }

    @Test
    fun authorisedUserSyncsMovedMessagesAndTargetChatToTheCloud() = runTest {
        val s = setup(
            listOf(
                message(1, sourceChatId, 100),
                message(2, sourceChatId, 200),
            ),
            email = "user@mail.com"
        )

        val result = s.useCase.execute(MoveMessagesParams(listOf(1, 2), targetChatId))

        assertIs<Result.Success<Unit>>(result)
        assertEquals(listOf(1L, 2L), s.remote.insertedMessages.map { it.id })
        assertTrue(s.remote.insertedMessages.all { it.chatId == targetChatId })
        assertEquals(targetChatId, s.remote.updatedChats.single().id)
        assertEquals(targetChatId, s.messages.messages.first { it.id == 1L }.chatId)
    }

    @Test
    fun authorisedUserOfflineFailsWithoutChangingAnything() = runTest {
        val s = setup(
            listOf(message(1, sourceChatId, 100)),
            email = "user@mail.com",
            networkAvailable = false
        )

        val result = s.useCase.execute(MoveMessagesParams(listOf(1), targetChatId))

        val failure = assertIs<Result.Failure>(result)
        assertEquals(Constants.APP_NETWORK_UNAVAILABLE_REPEAT, failure.errorMessage)
        assertTrue(s.remote.insertedMessages.isEmpty())
        assertEquals(sourceChatId, s.messages.messages.single().chatId)
    }

    @Test
    fun cloudFailureLeavesLocalMessagesInTheSourceChat() = runTest {
        val s = setup(
            listOf(message(1, sourceChatId, 100)),
            email = "user@mail.com",
            remote = MoveFakeRemote(messageResult = Result.Failure("write failed"))
        )

        val result = s.useCase.execute(MoveMessagesParams(listOf(1), targetChatId))

        assertEquals("write failed", assertIs<Result.Failure>(result).errorMessage)
        assertEquals(sourceChatId, s.messages.messages.single().chatId)
        assertEquals(50L, s.chats.chats.first { it.id == targetChatId }.updated)
    }
}

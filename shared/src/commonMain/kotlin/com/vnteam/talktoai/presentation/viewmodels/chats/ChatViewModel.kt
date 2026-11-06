package com.vnteam.talktoai.presentation.viewmodels.chats

import androidx.lifecycle.viewModelScope
import com.vnteam.talktoai.Constants
import com.vnteam.talktoai.Res
import com.vnteam.talktoai.data.filestorage.ImageCompressor
import com.vnteam.talktoai.data.filestorage.ImageStorage
import com.vnteam.talktoai.data.network.Result
import com.vnteam.talktoai.data.network.UNKNOWN_ERROR
import com.vnteam.talktoai.data.network.ai.TokenUsage
import com.vnteam.talktoai.data.network.onSuccess
import com.vnteam.talktoai.dateToMilliseconds
import com.vnteam.talktoai.domain.enums.AiProviderType
import com.vnteam.talktoai.domain.enums.MessageStatus
import com.vnteam.talktoai.domain.enums.ModelTier
import com.vnteam.talktoai.domain.mappers.ChatUIMapper
import com.vnteam.talktoai.domain.mappers.MessageUIMapper
import com.vnteam.talktoai.domain.models.AiModels
import com.vnteam.talktoai.domain.models.Chat
import com.vnteam.talktoai.domain.models.MessageContent
import com.vnteam.talktoai.domain.models.parseTier
import com.vnteam.talktoai.domain.models.resolveEffectiveProvider
import com.vnteam.talktoai.presentation.uimodels.ChatUI
import com.vnteam.talktoai.presentation.uimodels.MessageUI
import com.vnteam.talktoai.presentation.usecaseimpl.newUseCases.ai.SendRequestUseCase
import com.vnteam.talktoai.presentation.usecaseimpl.newUseCases.chats.GetChatWithIdUseCase
import com.vnteam.talktoai.presentation.usecaseimpl.newUseCases.chats.InsertChatUseCase
import com.vnteam.talktoai.presentation.usecaseimpl.newUseCases.chats.UpdateChatUseCase
import com.vnteam.talktoai.presentation.usecaseimpl.newUseCases.messages.DeleteMessagesUseCase
import com.vnteam.talktoai.presentation.usecaseimpl.newUseCases.messages.GetMessagesFromChatUseCase
import com.vnteam.talktoai.presentation.usecaseimpl.newUseCases.messages.InsertMessageUseCase
import com.vnteam.talktoai.presentation.usecaseimpl.newUseCases.messages.MoveMessagesParams
import com.vnteam.talktoai.presentation.usecaseimpl.newUseCases.messages.MoveMessagesToChatUseCase
import com.vnteam.talktoai.presentation.usecaseimpl.newUseCases.settings.AiProviderUseCase
import com.vnteam.talktoai.presentation.usecaseimpl.newUseCases.settings.AiTierUseCase
import com.vnteam.talktoai.presentation.usecaseimpl.newUseCases.settings.GlobalContextUseCase
import com.vnteam.talktoai.presentation.viewmodels.BaseViewModel
import com.vnteam.talktoai.utils.AnimationUtils
import com.vnteam.talktoai.utils.ShareUtils
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.stateIn
import kotlin.time.Clock
import com.vnteam.talktoai.data.network.ai.request.Message as AiMessage

class ChatViewModel(
    private val messageUIMapper: MessageUIMapper,
    private val chatUIMapper: ChatUIMapper,
    private val shareUtils: ShareUtils,
    val animationUtils: AnimationUtils,
    private val insertChatUseCase: InsertChatUseCase,
    private val getChatWithIdUseCase: GetChatWithIdUseCase,
    private val deleteMessagesUseCase: DeleteMessagesUseCase,
    private val moveMessagesToChatUseCase: MoveMessagesToChatUseCase,
    private val getMessagesFromChatUseCase: GetMessagesFromChatUseCase,
    private val insertMessageUseCase: InsertMessageUseCase,
    private val sendRequestUseCase: SendRequestUseCase,
    private val updateChatUseCase: UpdateChatUseCase,
    private val aiTierUseCase: AiTierUseCase,
    private val aiProviderUseCase: AiProviderUseCase,
    private val globalContextUseCase: GlobalContextUseCase,
    private val imageStorage: ImageStorage,
    private val imageCompressor: ImageCompressor,
) : BaseViewModel() {

    private val _currentChatLiveData = MutableStateFlow<ChatUI?>(null)
    val currentChatLiveData = _currentChatLiveData.asStateFlow()
    private val _welcomeChat = MutableStateFlow<Chat?>(null)
    val welcomeChat = _welcomeChat.asStateFlow()
    private val _messagesLiveData = MutableStateFlow<List<MessageUI>?>(null)
    val messagesLiveData = _messagesLiveData.asStateFlow()
    private val _animationResource = MutableStateFlow("")
    val animationResource = _animationResource.asStateFlow()
    private val _aiTier = MutableStateFlow(ModelTier.BALANCED)
    private val _globalProvider = MutableStateFlow(AiProviderType.OPENAI)
    private val _globalContext = MutableStateFlow<String?>(null)

    val supportsVision: StateFlow<Boolean> = combine(
        _currentChatLiveData,
        _globalProvider,
        _aiTier,
        AiModels.current,
    ) { chat, provider, tier, _ ->
        val effectiveProvider = resolveEffectiveProvider(chat?.aiProvider, provider)
        val effectiveTier = chat?.aiTier?.let { parseTier(it) } ?: tier
        AiModels.resolve(effectiveProvider, effectiveTier)?.supportsVision ?: false
    }.stateIn(
        viewModelScope,
        SharingStarted.Eagerly,
        AiModels.resolve(_globalProvider.value, _aiTier.value)?.supportsVision ?: false,
    )

    private val _modelFallback = MutableSharedFlow<Pair<String, String>>(extraBufferCapacity = 1)
    val modelFallback = _modelFallback.asSharedFlow()

    private val _messagesMoved = MutableSharedFlow<Long>(extraBufferCapacity = 1)
    val messagesMoved = _messagesMoved.asSharedFlow()

    init {
        launchWithErrorHandling {
            aiTierUseCase.get().firstOrNull()?.let { result ->
                if (result is Result.Success && !result.data.isNullOrEmpty()) {
                    _aiTier.value = parseTier(result.data)
                }
            }
        }
        launchWithErrorHandling {
            aiProviderUseCase.get().collect { result ->
                if (result is Result.Success && !result.data.isNullOrEmpty()) {
                    _globalProvider.value =
                        runCatching { AiProviderType.valueOf(result.data!!) }.getOrDefault(
                            AiProviderType.OPENAI
                        )
                }
            }
        }
        launchWithErrorHandling {
            globalContextUseCase.get().collect { result ->
                if (result is Result.Success) {
                    _globalContext.value = result.data
                }
            }
        }
    }

    fun insertChat(chat: Chat) {
        launchWithResult {
            insertChatUseCase.execute(chat).onSuccess { insertedChat ->
                if (insertedChat == null) return@onSuccess
                _currentChatLiveData.value = chatUIMapper.mapToImplModel(insertedChat)
            }
        }
    }

    fun createWelcomeChat(chatName: String, welcomeMessage: String) {
        launchWithErrorHandling {
            val firstResult = getChatWithIdUseCase.execute(Constants.DEFAULT_CHAT_ID).firstOrNull()
            val existingChat = (firstResult as? Result.Success)?.data
            if (existingChat?.id != null) {
                _currentChatLiveData.value = chatUIMapper.mapToImplModel(existingChat)
                _welcomeChat.value = existingChat
                return@launchWithErrorHandling
            }
            val chatId = Clock.System.now().dateToMilliseconds()
            val chat = Chat(id = chatId, name = chatName, updated = chatId, listOrder = 1)
            val insertedChat = when (val result = insertChatUseCase.execute(chat)) {
                is Result.Success -> result.data
                else -> null
            } ?: return@launchWithErrorHandling
            insertMessageUseCase.execute(
                messageUIMapper.mapFromImplModel(
                    MessageUI(
                        id = chatId + 1,
                        chatId = chatId,
                        author = Constants.MESSAGE_ROLE_CHAT_GPT,
                        message = welcomeMessage,
                        updatedAt = chatId,
                        status = MessageStatus.SUCCESS
                    )
                )
            )
            _messagesLiveData.value = null
            _currentChatLiveData.value = chatUIMapper.mapToImplModel(insertedChat)
            _welcomeChat.value = insertedChat
        }
    }

    fun getCurrentChat(chatId: Long) {
        launchWithResultHandling {
            getChatWithIdUseCase.execute(chatId).onSuccess { chat ->
                _currentChatLiveData.value = chat?.let { chatUIMapper.mapToImplModel(it) }
            }
        }
    }

    fun getMessagesFromChat(chatId: Long) {
        _messagesLiveData.value = null
        launchWithResultHandling {
            getMessagesFromChatUseCase.execute(chatId).onSuccess { result ->
                val checkedIds = _messagesLiveData.value
                    .orEmpty()
                    .filter { it.isCheckedToDelete.value }
                    .map { it.id }
                    .toSet()
                val newMessages = messageUIMapper.mapToImplModelList(result.orEmpty())
                if (checkedIds.isNotEmpty()) {
                    newMessages.forEach {
                        if (it.id in checkedIds) it.isCheckedToDelete.value = true
                    }
                }
                _messagesLiveData.value = newMessages
            }
        }
    }

    fun sendMessage(
        chatId: Long,
        messageText: String,
        attachedImage: MessageContent.Image? = null,
    ) {
        if (messageText.isBlank() && attachedImage == null) return
        val now = Clock.System.now()
        val userMsgId = now.toEpochMilliseconds()
        val userMsg = MessageUI(
            id = userMsgId,
            chatId = chatId,
            author = Constants.MESSAGE_ROLE_ME,
            message = messageText,
            updatedAt = now.dateToMilliseconds(),
            status = MessageStatus.SUCCESS,
            attachedImage = attachedImage,
        )
        val tempMsg = MessageUI(
            id = userMsgId + 1,
            chatId = chatId,
            author = Constants.MESSAGE_ROLE_CHAT_GPT,
            message = "",
            updatedAt = now.dateToMilliseconds() + 1,
            status = MessageStatus.REQUESTING
        )
        val currentChat = _currentChatLiveData.value
        val history = _messagesLiveData.value.orEmpty()
        launchWithErrorHandling {
            val savedImage = attachedImage?.let { img ->
                val key = imageStorage.save(img.base64Data.orEmpty(), img.mimeType)
                img.copy(storageKey = key)
            }
            val thumbnailBase64 = attachedImage?.let { img ->
                imageCompressor.makeThumbnail(img.base64Data.orEmpty(), img.mimeType)
                    .also { result ->
                        if (result == null) {
                            println("ChatViewModel: thumbnail generation failed, sending without synced thumbnail")
                        }
                    }
            }
            val effectiveImage = savedImage ?: attachedImage
            insertMessage(
                userMsg.copy(
                    attachedImage = effectiveImage,
                    thumbnailBase64 = thumbnailBase64
                )
            )
            insertMessage(tempMsg)
            val combinedContext = listOfNotNull(
                _globalContext.value?.takeIf { it.isNotBlank() },
                currentChat?.context?.takeIf { it.isNotBlank() }
            ).joinToString("\n").takeIf { it.isNotBlank() }
            sendRequest(
                temporaryMessage = tempMsg,
                messageText = messageText,
                attachedImage = effectiveImage,
                systemContext = combinedContext,
                chatAiTier = currentChat?.aiTier,
                chatTemperature = currentChat?.temperature,
                history = history,
            )
        }
    }

    private fun sendRequest(
        temporaryMessage: MessageUI,
        messageText: String,
        attachedImage: MessageContent.Image?,
        systemContext: String?,
        chatAiTier: String?,
        chatTemperature: Float?,
        history: List<MessageUI>,
    ) {
        val providerType =
            resolveEffectiveProvider(_currentChatLiveData.value?.aiProvider, _globalProvider.value)
        val tier = chatAiTier?.let { parseTier(it) } ?: _aiTier.value
        val selectedModel = AiModels.resolve(providerType, tier)
        if (selectedModel == null) {
            insertMessage(
                temporaryMessage.copy(
                    status = MessageStatus.ERROR,
                    errorMessage = "No AI model is available for $providerType right now.",
                )
            )
            return
        }
        val model = selectedModel.id
        val maxOutputTokens = selectedModel.maxOutputTokens
        val contextWindow = selectedModel.contextWindow.takeIf { it > 0 } ?: FALLBACK_CONTEXT_WINDOW
        val historyBudget =
            ((contextWindow * CONTEXT_WINDOW_FILL_RATIO).toInt() - maxOutputTokens).coerceAtLeast(0)
        var remainingTokens = historyBudget -
                estimateTokens(systemContext.orEmpty()) -
                estimateTokens(messageText)
        val trimmedHistory = history
            .filter { it.status == MessageStatus.SUCCESS && it.message.isNotEmpty() }
            .reversed()
            .takeWhile { msg ->
                val tokens = estimateTokens(msg.message)
                (tokens <= remainingTokens).also { fits -> if (fits) remainingTokens -= tokens }
            }
            .reversed()
        val messages = buildList {
            if (!systemContext.isNullOrBlank()) {
                add(
                    AiMessage(
                        role = Constants.MESSAGE_ROLE_SYSTEM,
                        content = listOf(MessageContent.Text(systemContext))
                    )
                )
            }
            trimmedHistory.forEach { msg ->
                add(
                    AiMessage(
                        role = if (msg.author == Constants.MESSAGE_ROLE_ME) Constants.MESSAGE_ROLE_USER else Constants.MESSAGE_ROLE_ASSISTANT,
                        content = listOf(MessageContent.Text(msg.message.removeSuffix("\n[Image]")))
                    )
                )
            }
            val userContent = buildList {
                if (messageText.isNotBlank()) add(MessageContent.Text(messageText))
                if (attachedImage != null) add(attachedImage)
            }
            add(AiMessage(role = Constants.MESSAGE_ROLE_USER, content = userContent))
        }
        val supportsTemperature = selectedModel.supportsTemperature
        val temperature = if (supportsTemperature) chatTemperature else null
        launchWithErrorHandling {
            if (attachedImage != null && !selectedModel.supportsVision) {
                insertMessage(
                    temporaryMessage.copy(
                        status = MessageStatus.ERROR,
                        errorMessage = "Model $model does not support image attachments."
                    )
                )
                return@launchWithErrorHandling
            }
            var fallbackHandled = false
            var lastContent = ""
            var lastModel = model
            var terminalHandled = false
            var lastUsage: TokenUsage? = null
            try {
                sendRequestUseCase.execute(
                    model,
                    messages,
                    null,
                    providerType,
                    temperature,
                    maxOutputTokens
                ).collect { result ->
                    when (result) {
                        is Result.Success -> {
                            val aiResponse = result.data ?: return@collect
                            lastContent = aiResponse.content
                            lastModel = aiResponse.model
                            aiResponse.usage?.let { lastUsage = it }
                            val fallbackFrom = aiResponse.fallbackFrom
                            if (fallbackFrom != null && !fallbackHandled) {
                                fallbackHandled = true
                                val currentChat = _currentChatLiveData.value
                                val chatDomain =
                                    currentChat?.let { chatUIMapper.mapFromImplModel(it) }
                                if (chatDomain != null) {
                                    val updated = chatDomain.copy(aiTier = ModelTier.BALANCED.name)
                                    updateChatUseCase.execute(updated)
                                    _currentChatLiveData.value =
                                        chatUIMapper.mapToImplModel(updated)
                                }
                                _modelFallback.emit(Pair(fallbackFrom, aiResponse.model))
                            }
                            updateMessageUiOnly(
                                temporaryMessage.copy(
                                    author = lastModel,
                                    message = lastContent,
                                    status = streamingStatusFor(lastContent),
                                    isComplete = false,
                                )
                            )
                        }

                        is Result.Failure -> {
                            terminalHandled = true
                            if (lastContent.isNotEmpty()) {
                                insertMessage(
                                    temporaryMessage.copy(
                                        author = lastModel,
                                        message = lastContent,
                                        status = MessageStatus.SUCCESS,
                                        errorMessage = result.errorMessage.orEmpty(),
                                        isComplete = false,
                                        inputTokens = lastUsage?.inputTokens,
                                        outputTokens = lastUsage?.outputTokens,
                                        cacheReadTokens = lastUsage?.cacheReadTokens,
                                        cacheWriteTokens = lastUsage?.cacheWriteTokens,
                                    )
                                )
                            } else {
                                insertMessage(
                                    temporaryMessage.copy(
                                        author = lastModel,
                                        status = MessageStatus.ERROR,
                                        errorMessage = result.errorMessage.orEmpty(),
                                        isComplete = true,
                                    )
                                )
                            }
                        }

                        else -> Unit
                    }
                }
                if (!terminalHandled) {
                    insertMessage(
                        temporaryMessage.copy(
                            author = lastModel,
                            message = lastContent,
                            status = MessageStatus.SUCCESS,
                            isComplete = true,
                            inputTokens = lastUsage?.inputTokens,
                            outputTokens = lastUsage?.outputTokens,
                            cacheReadTokens = lastUsage?.cacheReadTokens,
                            cacheWriteTokens = lastUsage?.cacheWriteTokens,
                        )
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                insertMessage(
                    temporaryMessage.copy(
                        author = lastModel,
                        status = MessageStatus.ERROR,
                        errorMessage = t.message ?: UNKNOWN_ERROR,
                        isComplete = true,
                    )
                )
            }
        }
    }

    private fun updateMessageUiOnly(message: MessageUI) {
        val current = _messagesLiveData.value.orEmpty().toMutableList()
        val idx = current.indexOfFirst { it.id == message.id }
        if (idx >= 0) current[idx] = message else current.add(message)
        _messagesLiveData.value = current
    }

    fun insertMessage(message: MessageUI) {
        updateMessageUiOnly(message)
        launchWithErrorHandling {
            insertMessageUseCase.execute(messageUIMapper.mapFromImplModel(message))
        }
    }

    fun deleteMessages(messageIds: List<Long>) {
        launchWithResult {
            deleteMessagesUseCase.execute(messageIds)
        }
    }

    fun moveMessages(messageIds: List<Long>, targetChatId: Long) {
        launchWithResult {
            moveMessagesToChatUseCase.execute(MoveMessagesParams(messageIds, targetChatId)).also {
                if (it is Result.Success) _messagesMoved.tryEmit(targetChatId)
            }
        }
    }

    fun shareLink(text: String) {
        shareUtils.shareLink(text)
    }

    fun getAnimationResource() {
        launchWithErrorHandling {
            val resource = Res.readBytes("files/message_typing.json").decodeToString()
            _animationResource.value = resource
        }
    }

    companion object {
        private const val FALLBACK_CONTEXT_WINDOW = 200_000
        private const val CONTEXT_WINDOW_FILL_RATIO = 0.75
        private fun estimateTokens(text: String): Int = (text.length / 4).coerceAtLeast(1)
    }
}

internal fun streamingStatusFor(content: String): MessageStatus =
    if (content.isNotEmpty()) MessageStatus.STREAMING else MessageStatus.REQUESTING

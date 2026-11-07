package com.vnteam.talktoai.presentation.screens.chat

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import com.vnteam.talktoai.CommonExtensions.EMPTY
import com.vnteam.talktoai.CommonExtensions.isTrue
import com.vnteam.talktoai.Constants
import com.vnteam.talktoai.Constants.DEFAULT_CHAT_ID
import com.vnteam.talktoai.Res
import com.vnteam.talktoai.avatar_ai
import com.vnteam.talktoai.clearCheckToAction
import com.vnteam.talktoai.data.filepicker.FilePicker
import com.vnteam.talktoai.data.filestorage.ImageStorage
import com.vnteam.talktoai.dateToMilliseconds
import com.vnteam.talktoai.domain.aimodels.formatTokenCount
import com.vnteam.talktoai.domain.enums.MessageStatus
import com.vnteam.talktoai.domain.models.AiModels
import com.vnteam.talktoai.domain.models.Chat
import com.vnteam.talktoai.domain.models.ImageValidationResult
import com.vnteam.talktoai.domain.models.MessageContent
import com.vnteam.talktoai.domain.models.PickedImage
import com.vnteam.talktoai.domain.models.validate
import com.vnteam.talktoai.domain.sealed_classes.MessageAction
import com.vnteam.talktoai.ic_chat_add
import com.vnteam.talktoai.ic_chat_add_light
import com.vnteam.talktoai.ic_checked_check_box
import com.vnteam.talktoai.ic_copy
import com.vnteam.talktoai.ic_delete
import com.vnteam.talktoai.ic_empty_check_box
import com.vnteam.talktoai.ic_share
import com.vnteam.talktoai.ic_transfer
import com.vnteam.talktoai.isDefineSecondsLater
import com.vnteam.talktoai.millsSecondsToDateTime
import com.vnteam.talktoai.presentation.LocalScreenState
import com.vnteam.talktoai.presentation.ui.components.ConfirmationDialog
import com.vnteam.talktoai.presentation.ui.components.SelectChatDialog
import com.vnteam.talktoai.presentation.ui.components.CreateChatDialog
import com.vnteam.talktoai.presentation.ui.components.EmptyState
import com.vnteam.talktoai.presentation.ui.components.TextFieldWithButton
import com.vnteam.talktoai.presentation.ui.components.TextIconButton
import com.vnteam.talktoai.presentation.ui.components.TruncatableText
import com.vnteam.talktoai.presentation.ui.components.draggable.UpdateViewConfiguration
import com.vnteam.talktoai.presentation.ui.components.textLinesCount
import com.vnteam.talktoai.presentation.ui.resources.LocalDefaultTextSize
import com.vnteam.talktoai.presentation.ui.resources.LocalLargePadding
import com.vnteam.talktoai.presentation.ui.resources.LocalMediumAvatarSize
import com.vnteam.talktoai.presentation.ui.resources.LocalSmallPadding
import com.vnteam.talktoai.presentation.ui.resources.LocalStringResources
import com.vnteam.talktoai.presentation.ui.resources.StringResources
import com.vnteam.talktoai.presentation.ui.theme.Neutral400
import com.vnteam.talktoai.presentation.ui.theme.Neutral50
import com.vnteam.talktoai.presentation.ui.theme.Primary500
import com.vnteam.talktoai.presentation.ui.theme.Primary600
import com.vnteam.talktoai.presentation.ui.theme.Primary900
import com.vnteam.talktoai.presentation.uimodels.MessageUI
import com.vnteam.talktoai.presentation.uimodels.screen.AppMessage
import com.vnteam.talktoai.presentation.viewmodels.chats.ChatListViewModel
import com.vnteam.talktoai.presentation.viewmodels.chats.ChatViewModel
import com.vnteam.talktoai.textToAction
import com.vnteam.talktoai.utils.screenWidth
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.painterResource
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import kotlin.time.Clock

@Composable
fun ChatContent(chatId: Long) {
    val viewModel = koinViewModel<ChatViewModel>()
    val chatListViewModel = koinViewModel<ChatListViewModel>()
    val isMessageActionModeState: MutableState<Boolean?> =
        rememberSaveable { mutableStateOf(false) }
    val currentChatState = viewModel.currentChatLiveData.collectAsState()
    val messagesState = viewModel.messagesLiveData.collectAsState()
    val showCreateChatDialogue: MutableState<Boolean> = rememberSaveable { mutableStateOf(false) }
    val messageActionState: MutableState<String> =
        rememberSaveable { mutableStateOf(MessageAction.Cancel().value) }
    val showMessageActionDialog: MutableState<Boolean> = rememberSaveable { mutableStateOf(false) }
    val showSelectChatDialog: MutableState<Boolean> = rememberSaveable { mutableStateOf(false) }
    val chatsState = chatListViewModel.chatsList.collectAsState()

    val screenState = LocalScreenState.current
    val stringRes = LocalStringResources.current
    val welcomeChat = viewModel.welcomeChat.collectAsState()
    val supportsVision = viewModel.supportsVision.collectAsState()
    val isWelcomeChatPending = rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.getAnimationResource()
        chatListViewModel.getChats()
    }

    LaunchedEffect(chatId) {
        viewModel.getCurrentChat(chatId)
    }

    LaunchedEffect(currentChatState.value?.id) {
        currentChatState.value?.let { chat ->
            viewModel.getMessagesFromChat(chat.id)
        }
    }

    LaunchedEffect(currentChatState.value) {
        currentChatState.value?.let { chat ->
            if (chat.id != DEFAULT_CHAT_ID) {
                screenState.value = screenState.value.copy(
                    currentChat = Chat(
                        id = chat.id,
                        name = chat.name,
                        updated = chat.updated,
                        listOrder = chat.listOrder,
                        aiTier = chat.aiTier,
                        temperature = chat.temperature,
                        context = chat.context,
                        aiProvider = chat.aiProvider,
                    )
                )
            }
        }
    }

    LaunchedEffect(currentChatState.value?.id) {
        if (chatId == DEFAULT_CHAT_ID && currentChatState.value?.id == null) {
            isWelcomeChatPending.value = true
            viewModel.createWelcomeChat(stringRes.WELCOME_CHAT_NAME, stringRes.WELCOME_MESSAGE)
        }
    }

    LaunchedEffect(welcomeChat.value) {
        welcomeChat.value?.let { chat ->
            isWelcomeChatPending.value = false
            chatListViewModel.notifyChatInserted(chat)
            screenState.value = screenState.value.copy(currentChat = chat)
        }
    }
    LaunchedEffect(isMessageActionModeState.value.isTrue() && messagesState.value?.none { it.isCheckedToDelete.value } == true) {
        isMessageActionModeState.value = false
    }

    val clipboardManager = LocalClipboardManager.current
    val messageSent = LocalStringResources.current.MESSAGE_ACTION_SEND
    val messageShare = LocalStringResources.current.MESSAGE_ACTION_SHARE

    LaunchedEffect(messageActionState.value) {
        when (messageActionState.value) {
            MessageAction.Delete().value -> {
                showMessageActionDialog.value = true
            }

            MessageAction.Copy().value -> {
                clipboardManager.setText(AnnotatedString(messagesState.value.textToAction()))
                resetMessageActionState(
                    messagesState,
                    messageActionState,
                    isMessageActionModeState,
                    showMessageActionDialog
                )
                screenState.value = screenState.value.copy(
                    appMessage = AppMessage(message = stringRes.MESSAGE_ACTION_COPY)
                )
            }

            MessageAction.Share().value -> {
                viewModel.shareLink(messagesState.value.textToAction())
                resetMessageActionState(
                    messagesState,
                    messageActionState,
                    isMessageActionModeState,
                    showMessageActionDialog
                )
            }

            MessageAction.Transfer().value -> showSelectChatDialog.value = true
            MESSAGE_ACTION_IDLE -> Unit
            else -> {
                resetMessageActionState(
                    messagesState,
                    messageActionState,
                    isMessageActionModeState,
                    showMessageActionDialog
                )
            }
        }
    }

    Column(
        modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.Top
    ) {
        Box(modifier = Modifier.weight(1f)) {
            if (currentChatState.value != null && currentChatState.value?.id != DEFAULT_CHAT_ID) {
                when {
                    messagesState.value == null || isWelcomeChatPending.value -> Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = Primary500)
                    }

                    else -> MessagesList(
                        messagesState.value!!,
                        isMessageActionModeState,
                        modifier = Modifier.padding(horizontal = 16.dp),
                        stringRes = stringRes
                    ) { message ->
                        viewModel.insertMessage(message)
                    }
                }
            }
        }
        Box(
            modifier = Modifier.fillMaxWidth().background(Primary900)
        ) {
            when {
                isMessageActionModeState.value.isTrue() -> {
                    MessageActionField(messageActionState, stringRes)
                }

                else -> {
                    ChatInputArea(
                        isEnabled = currentChatState.value?.id != null && currentChatState.value?.id != DEFAULT_CHAT_ID,
                        supportsVision = supportsVision.value,
                        stringRes = stringRes,
                        onSend = { messageText, image ->
                            viewModel.sendMessage(
                                currentChatState.value?.id ?: 0,
                                messageText,
                                image
                            )
                        },
                        onValidationError = { msg ->
                            screenState.value = screenState.value.copy(
                                appMessage = AppMessage(message = msg)
                            )
                        }
                    )
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        viewModel.messagesMoved.collect {
            resetMessageActionState(
                messagesState,
                messageActionState,
                isMessageActionModeState,
                showMessageActionDialog
            )
            showSelectChatDialog.value = false
            screenState.value = screenState.value.copy(
                appMessage = AppMessage(message = stringRes.MESSAGE_ACTION_TRANSFER)
            )
        }
    }

    SelectChatDialog(
        title = stringRes.MESSAGE_TRANSFER_TITLE,
        emptyText = stringRes.MESSAGE_TRANSFER_NO_CHATS,
        chats = chatsState.value.orEmpty().filter { it.id != currentChatState.value?.id },
        showDialog = showSelectChatDialog,
        onDismiss = {
            showSelectChatDialog.value = false
            messageActionState.value = MESSAGE_ACTION_IDLE
        },
    ) { targetChat ->
        val targetChatId = targetChat.id ?: return@SelectChatDialog
        showSelectChatDialog.value = false
        messageActionState.value = MESSAGE_ACTION_IDLE
        viewModel.moveMessages(
            messagesState.value?.filter { it.isCheckedToDelete.value }.orEmpty().map { it.id },
            targetChatId
        )
    }

    ConfirmationDialog(
        title = when (messageActionState.value) {
            MessageAction.Delete().value -> stringRes.MESSAGE_DELETE_CONFIRMATION
            MessageAction.Transfer().value -> stringRes.MESSAGE_TRANSFER_CONFIRMATION
            else -> String.EMPTY
        },
        showDialog = showMessageActionDialog
    ) {
        when (messageActionState.value) {
            MessageAction.Delete().value -> {
                viewModel.deleteMessages(messagesState.value?.filter { it.isCheckedToDelete.value }
                    .orEmpty().map { it.id })
                resetMessageActionState(
                    messagesState,
                    messageActionState,
                    isMessageActionModeState,
                    showMessageActionDialog
                )
                screenState.value = screenState.value.copy(
                    appMessage = AppMessage(message = stringRes.MESSAGE_ACTION_DELETE)
                )
            }

            MessageAction.Transfer().value -> {
                //TODO
                resetMessageActionState(
                    messagesState,
                    messageActionState,
                    isMessageActionModeState,
                    showMessageActionDialog
                )
                screenState.value = screenState.value.copy(
                    appMessage = AppMessage(message = stringRes.MESSAGE_ACTION_TRANSFER)
                )
            }

            else -> {
                resetMessageActionState(
                    messagesState,
                    messageActionState,
                    isMessageActionModeState,
                    showMessageActionDialog
                )
            }
        }
    }

    CreateChatDialog(
        currentChatState.value?.name.orEmpty(),
        showCreateChatDialogue
    ) {
        val newChat = Chat(
            id = Clock.System.now().dateToMilliseconds(),
            name = it,
            updated = Clock.System.now().dateToMilliseconds(),
            listOrder = 1
        )
        viewModel.insertChat(newChat)
        chatListViewModel.notifyChatInserted(newChat)
    }
}

private fun resetMessageActionState(
    messagesState: State<List<MessageUI>?>,
    messageActionState: MutableState<String>,
    isMessageActionModeState: MutableState<Boolean?>,
    showMessageActionDialog: MutableState<Boolean>,
) {
    messagesState.value.clearCheckToAction()
    messageActionState.value = String.EMPTY
    isMessageActionModeState.value = false
    showMessageActionDialog.value = false
}

private const val MESSAGE_ACTION_IDLE = "idle"

private data class FullScreenImage(val model: String, val isPreviewOnly: Boolean)

@Composable
fun MessagesList(
    messages: List<MessageUI>,
    isMessageActionModeState: MutableState<Boolean?>,
    modifier: Modifier = Modifier,
    stringRes: StringResources,
    onMessageChange: (MessageUI) -> Unit = {},
) {
    if (messages.isEmpty()) {
        EmptyState(
            text = stringRes.MESSAGE_EMPTY_STATE,
            modifier = Modifier.fillMaxSize().padding(45.dp)
        )
    } else {
        val scrollState = rememberLazyListState(initialFirstVisibleItemIndex = messages.lastIndex)
        val fullScreenImage = remember { mutableStateOf<FullScreenImage?>(null) }

        LaunchedEffect(messages.size) {
            scrollState.animateScrollToItem(index = messages.size - 1)
        }

        UpdateViewConfiguration(
            longPressTimeoutMillis = 300L
        ) {
            Box(modifier = modifier) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(), state = scrollState
                ) {
                    items(messages) { message ->
                        Message(
                            isUserAuthor = message.author == Constants.MESSAGE_ROLE_ME,
                            message = message,
                            isMessageDeleteModeState = isMessageActionModeState,
                            stringRes = stringRes,
                            onMessageChange = onMessageChange,
                            onImageTap = { fsImage -> fullScreenImage.value = fsImage },
                        )
                    }
                }
                fullScreenImage.value?.let { fsImage ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.9f))
                            .pointerInput(Unit) {
                                detectTapGestures(onTap = { fullScreenImage.value = null })
                            }
                            .pointerInput(Unit) {
                                detectVerticalDragGestures { _, dragAmount ->
                                    if (dragAmount > 40) fullScreenImage.value = null
                                }
                            }
                    ) {
                        AsyncImage(
                            model = fsImage.model,
                            contentDescription = null,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.align(Alignment.Center).fillMaxWidth()
                        )
                        if (fsImage.isPreviewOnly) {
                            Text(
                                text = stringRes.MESSAGE_IMAGE_PREVIEW_ONLY,
                                color = Color.White,
                                fontSize = 12.sp,
                                modifier = Modifier.align(Alignment.BottomCenter).padding(24.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Message(
    isUserAuthor: Boolean,
    message: MessageUI,
    isMessageDeleteModeState: MutableState<Boolean?>,
    stringRes: StringResources,
    onMessageChange: (MessageUI) -> Unit = {},
    onImageTap: (FullScreenImage) -> Unit = {},
) {
    val isTruncatedState = rememberSaveable { mutableStateOf(message.isTruncated) }
    LaunchedEffect(isTruncatedState.value) {
        if (isTruncatedState.value != message.isTruncated) {
            onMessageChange(message.copy(isTruncated = isTruncatedState.value))
        }
    }

    val paddings =
        LocalLargePadding.current.size.value + (if (isUserAuthor) LocalLargePadding.current.size else LocalSmallPadding.current.size).value + (LocalDefaultTextSize.current.textSize * 2).value + (LocalDefaultTextSize.current.textSize * 2).value + if (isUserAuthor) 0f else (LocalMediumAvatarSize.current.size * 2).value
    val linesCount = textLinesCount(
        message.message, paddings, LocalDefaultTextSize.current.textSize.value
    )
    Row(
        verticalAlignment = Alignment.Top,
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
            .pointerInput(isMessageDeleteModeState.value) {
                if (isMessageDeleteModeState.value.isTrue()) {
                    detectTapGestures(onTap = {
                        message.isCheckedToDelete.value = message.isCheckedToDelete.value.not()
                    })
                } else {
                    detectTapGestures(onLongPress = {
                        isMessageDeleteModeState.value = true
                        message.isCheckedToDelete.value = message.isCheckedToDelete.value.not()
                    })
                }
            }) {

        Column(
            modifier = Modifier.fillMaxHeight().width(32.dp).padding(top = 6.dp),
            verticalArrangement = Arrangement.Top
        ) {
            if (isMessageDeleteModeState.value.isTrue()) {
                Image(
                    painter = painterResource(if (message.isCheckedToDelete.value) Res.drawable.ic_checked_check_box else Res.drawable.ic_empty_check_box),
                    contentDescription = stringRes.MESSAGE_DELETE_CONFIRMATION,
                    modifier = Modifier
                        .padding(2.dp)
                )
            } else if (isUserAuthor.not()) {
                Image(
                    painter = painterResource(Res.drawable.avatar_ai),
                    contentDescription = stringRes.AI_AVATAR
                )
            }
        }
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                horizontalArrangement = if (isUserAuthor) Arrangement.End else Arrangement.Start,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Spacer(modifier = Modifier.width(4.dp))
                Box(
                    modifier = Modifier.wrapContentSize().fillMaxWidth(0.8f)
                        .widthIn(40.dp, (screenWidth().value * 0.8).dp)
                        .background(
                            color = if (isUserAuthor) Primary500 else Primary600,
                            shape = RoundedCornerShape(
                                topStart = 16.dp,
                                topEnd = LocalLargePadding.current.size,
                                bottomStart = if (isUserAuthor) LocalLargePadding.current.size else LocalSmallPadding.current.size,
                                bottomEnd = if (isUserAuthor) 2.dp else 16.dp
                            )
                        )
                ) {
                    when {
                        message.status == MessageStatus.ERROR -> Text(
                            text = message.errorMessage,
                            fontSize = 16.sp,
                            color = Color.Red,
                            modifier = Modifier.padding(8.dp).wrapContentSize()
                        )

                        message.status == MessageStatus.REQUESTING && Clock.System.now()
                            .isDefineSecondsLater(
                                20, message.updatedAt
                            ) -> Text(
                            text = stringRes.UNKNOWN_ERROR,
                            fontSize = 16.sp,
                            color = Color.Red,
                            modifier = Modifier.padding(8.dp).wrapContentSize()
                        )

                        message.status == MessageStatus.REQUESTING -> MessageTypingAnimation()
                        else -> {
                            val textPart = message.message
                            val image = message.attachedImage
                            val thumbnail = message.thumbnailBase64
                            Column {
                                if (image != null || thumbnail != null) {
                                    val imageStorage = koinInject<ImageStorage>()
                                    val path = image?.storageKey?.let { imageStorage.pathFor(it) }
                                    when {
                                        path != null -> AsyncImage(
                                            model = ImageRequest.Builder(LocalPlatformContext.current)
                                                .data(path)
                                                .size(400)
                                                .build(),
                                            contentDescription = null,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .padding(4.dp)
                                                .size(160.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .clickable {
                                                    onImageTap(
                                                        FullScreenImage(
                                                            path,
                                                            isPreviewOnly = false
                                                        )
                                                    )
                                                }
                                        )

                                        thumbnail != null -> AsyncImage(
                                            model = ImageRequest.Builder(LocalPlatformContext.current)
                                                .data("data:image/jpeg;base64,$thumbnail")
                                                .size(400)
                                                .build(),
                                            contentDescription = null,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .padding(4.dp)
                                                .size(160.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .clickable {
                                                    onImageTap(
                                                        FullScreenImage(
                                                            "data:image/jpeg;base64,$thumbnail",
                                                            isPreviewOnly = true
                                                        )
                                                    )
                                                }
                                        )

                                        else -> Text(
                                            text = stringRes.MESSAGE_IMAGE_UNAVAILABLE,
                                            fontSize = 11.sp,
                                            color = Color.White.copy(alpha = 0.7f),
                                            modifier = Modifier
                                                .padding(horizontal = 8.dp, vertical = 6.dp)
                                                .background(
                                                    color = Color.Black.copy(alpha = 0.25f),
                                                    shape = RoundedCornerShape(4.dp)
                                                )
                                                .padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                                if (textPart.isNotBlank()) {
                                    TruncatableText(
                                        message = textPart,
                                        isTruncated = isTruncatedState,
                                        linesCount = linesCount
                                    )
                                } else if (image == null && thumbnail == null) {
                                    TruncatableText(
                                        message = message.message,
                                        isTruncated = isTruncatedState,
                                        linesCount = linesCount
                                    )
                                }
                            }
                        }
                    }
                }
            }
            if (message.status != MessageStatus.REQUESTING && message.status != MessageStatus.STREAMING) {
                Text(
                    text = if (isUserAuthor) {
                        (message.updatedAt * 1000).millsSecondsToDateTime()
                    } else {
                        val tokens = message.inputTokens?.let {
                            "  ·  ↑${formatTokenCount(it)} ↓${
                                message.outputTokens?.let { out ->
                                    formatTokenCount(
                                        out
                                    )
                                } ?: "?"
                            }"
                        }.orEmpty()
                        "${AiModels.displayNameFor(message.author)}  ·  ${(message.updatedAt * 1000).millsSecondsToDateTime()}$tokens"
                    },
                    fontSize = 11.sp,
                    color = Neutral400,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                    textAlign = if (isUserAuthor) TextAlign.End else TextAlign.Start
                )
            }
            if (!message.isComplete && message.status == MessageStatus.SUCCESS) {
                Text(
                    text = stringRes.MESSAGE_INTERRUPTED,
                    fontSize = 11.sp,
                    color = Color.Red,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                    textAlign = if (isUserAuthor) TextAlign.End else TextAlign.Start
                )
            }
        }
    }
}

@Composable
fun MessageTypingAnimation() {
    val viewModel = koinViewModel<ChatViewModel>()
    viewModel.animationResource.collectAsState().value.let {
        viewModel.animationUtils.MessageTypingAnimation(
            it
        )
    }
}

@Composable
fun ChatInputArea(
    isEnabled: Boolean,
    supportsVision: Boolean,
    stringRes: StringResources,
    onSend: (String, MessageContent.Image?) -> Unit,
    onValidationError: (String) -> Unit,
) {
    val filePicker = koinInject<FilePicker>()
    val scope = rememberCoroutineScope()
    val attachedImage = remember { mutableStateOf<MessageContent.Image?>(null) }

    LaunchedEffect(supportsVision) {
        if (!supportsVision) attachedImage.value = null
    }

    Column {
        attachedImage.value?.let { image ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .background(
                        color = Color.Black.copy(alpha = 0.3f),
                        shape = RoundedCornerShape(8.dp)
                    )
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AsyncImage(
                    model = ImageRequest.Builder(LocalPlatformContext.current)
                        .data("data:${image.mimeType};base64,${image.base64Data}")
                        .build(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(40.dp).clip(RoundedCornerShape(4.dp))
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = image.mimeType,
                    color = Color.White,
                    fontSize = 12.sp,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = { attachedImage.value = null },
                    modifier = Modifier.size(24.dp)
                ) {
                    Text(text = "✕", color = Color.White)
                }
            }
        }
        TextFieldWithButton(
            isEnabled = isEnabled,
            hasAttachment = attachedImage.value != null,
            onSendClick = { messageText ->
                onSend(messageText, attachedImage.value)
                attachedImage.value = null
            },
            onAttachClick = if (supportsVision) {
                {
                    scope.launch {
                        val picked: PickedImage? = filePicker.pickImage()
                        if (picked == null) return@launch
                        when (val result = picked.validate()) {
                            is ImageValidationResult.Ok -> {
                                attachedImage.value = MessageContent.Image(
                                    base64Data = picked.base64Data,
                                    mimeType = picked.mimeType,
                                )
                            }

                            is ImageValidationResult.TooLarge -> onValidationError(stringRes.MESSAGE_IMAGE_TOO_LARGE)
                            is ImageValidationResult.UnsupportedType -> onValidationError(stringRes.MESSAGE_IMAGE_UNSUPPORTED_TYPE)
                        }
                    }
                }
            } else null
        )
    }
}

@Composable
fun CreateChatScreen(onClick: () -> Unit) {
    val isDarkTheme = LocalScreenState.current.value.isDarkTheme.isTrue()
    Row(
        Modifier.padding(16.dp).height(TextFieldDefaults.MinHeight)
    ) {
        TextIconButton(
            LocalStringResources.current.NEW_CHAT,
            if (isDarkTheme) Res.drawable.ic_chat_add else Res.drawable.ic_chat_add_light,
            Modifier,
            onClick = onClick
        )
    }
}

@Composable
fun MessageActionField(
    messageActionState: MutableState<String>,
    stringRes: StringResources,
) {
    Row(
        Modifier.padding(16.dp).height(TextFieldDefaults.MinHeight)
    ) {
        TextButton(onClick = { messageActionState.value = MessageAction.Cancel().value }) {
            Text(text = stringRes.BUTTON_CANCEL, color = Neutral50)
        }
        Spacer(modifier = Modifier.weight(1f))
        IconButton(onClick = { messageActionState.value = MessageAction.Copy().value }) {
            Image(
                painter = painterResource(Res.drawable.ic_copy),
                contentDescription = stringRes.MESSAGE_COPY_BUTTON
            )
        }
        IconButton(onClick = { messageActionState.value = MessageAction.Transfer().value }) {
            Image(
                painter = painterResource(Res.drawable.ic_transfer),
                contentDescription = stringRes.MESSAGE_TRANSFER_BUTTON
            )
        }
        IconButton(onClick = { messageActionState.value = MessageAction.Delete().value }) {
            Image(
                painter = painterResource(Res.drawable.ic_delete),
                contentDescription = stringRes.MESSAGE_DELETE_BUTTON
            )
        }
        IconButton(onClick = { messageActionState.value = MessageAction.Share().value }) {
            Image(
                painter = painterResource(Res.drawable.ic_share),
                contentDescription = stringRes.MESSAGE_SHARE_BUTTON
            )
        }
    }
}

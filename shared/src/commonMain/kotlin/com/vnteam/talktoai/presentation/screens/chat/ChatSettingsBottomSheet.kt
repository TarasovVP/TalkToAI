package com.vnteam.talktoai.presentation.screens.chat

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vnteam.talktoai.domain.aimodels.formatContextUsage
import com.vnteam.talktoai.domain.enums.AiProviderType
import com.vnteam.talktoai.domain.enums.ModelTier
import com.vnteam.talktoai.domain.models.AiModels
import com.vnteam.talktoai.domain.models.Chat
import com.vnteam.talktoai.domain.models.parseTier
import com.vnteam.talktoai.presentation.ui.components.ChatSheetWrapper
import com.vnteam.talktoai.presentation.ui.components.PrimaryButton
import com.vnteam.talktoai.presentation.ui.resources.LocalStringResources
import com.vnteam.talktoai.presentation.ui.resources.labelFor
import com.vnteam.talktoai.presentation.viewmodels.chats.ChatSettingsViewModel
import org.koin.compose.viewmodel.koinViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatSettingsBottomSheet(
    chat: Chat,
    onDismiss: () -> Unit,
    onChatUpdated: (Chat) -> Unit,
) {
    val viewModel: ChatSettingsViewModel = koinViewModel()
    val stringRes = LocalStringResources.current
    val globalAiTier = viewModel.globalAiTier.collectAsState()
    val globalProvider = viewModel.globalProvider.collectAsState()
    AiModels.current.collectAsState()
    val contextTokens = viewModel.contextTokens.collectAsState()
    LaunchedEffect(chat.id) { viewModel.loadContextTokens(chat.id ?: 0L) }

    val chatName = remember(chat.id) { mutableStateOf(chat.name.orEmpty()) }
    val chatContext = remember(chat.id) { mutableStateOf(chat.context.orEmpty()) }
    val chatTemperature = remember(chat.id) { mutableStateOf(chat.temperature ?: 1.0f) }
    val initialProvider = chat.aiProvider
        ?.let { runCatching { AiProviderType.valueOf(it) }.getOrNull() }
        ?: globalProvider.value
    val providerKey = if (chat.aiProvider == null) globalProvider.value else null
    val chatProvider = remember(chat.id, providerKey) { mutableStateOf(initialProvider) }
    val chatTier =
        remember(chat.id, providerKey) { mutableStateOf(chat.aiTier?.let { parseTier(it) }) }
    val providerDropdownExpanded = remember { mutableStateOf(false) }
    val dropdownExpanded = remember { mutableStateOf(false) }

    val sameProviderAsGlobal = chatProvider.value == globalProvider.value
    val effectiveTier =
        chatTier.value ?: if (sameProviderAsGlobal) globalAiTier.value else ModelTier.BALANCED
    val resolvedModel = AiModels.resolve(chatProvider.value, effectiveTier)
    val hasOverride =
        !sameProviderAsGlobal || (chatTier.value != null && chatTier.value != globalAiTier.value)
    val currentModelSupportsTemperature = resolvedModel?.supportsTemperature == true

    val hasChanges = chatName.value != chat.name.orEmpty() ||
            chatContext.value != chat.context.orEmpty() ||
            chatTier.value?.name != chat.aiTier ||
            chatProvider.value != initialProvider ||
            (currentModelSupportsTemperature && chatTemperature.value != (chat.temperature ?: 1.0f))

    LaunchedEffect(Unit) {
        viewModel.chatSaved.collect {
            onDismiss()
        }
    }

    ChatSheetWrapper(onDismiss = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, bottom = 32.dp)
        ) {
            Text(
                text = stringRes.SETTINGS_CHAT,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                modifier = Modifier.padding(bottom = 16.dp)
            )

            OutlinedTextField(
                value = chatName.value,
                onValueChange = { chatName.value = it },
                label = { Text(stringRes.CHAT_NAME) },
                modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
                singleLine = true
            )

            OutlinedTextField(
                value = chatContext.value,
                onValueChange = { chatContext.value = it },
                label = { Text(stringRes.CHAT_CONTEXT) },
                modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
                minLines = 3,
                maxLines = 6,
            )

            Text(
                text = stringRes.SETTINGS_CHAT_PROVIDER_TITLE,
                modifier = Modifier.padding(bottom = 8.dp)
            )

            ExposedDropdownMenuBox(
                expanded = providerDropdownExpanded.value,
                onExpandedChange = { providerDropdownExpanded.value = it },
                modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp)
            ) {
                val fieldContainerColor = MaterialTheme.colorScheme.tertiaryContainer
                val fieldContentColor = MaterialTheme.colorScheme.onTertiaryContainer
                OutlinedTextField(
                    value = chatProvider.value.name,
                    onValueChange = {},
                    readOnly = true,
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = providerDropdownExpanded.value) },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = fieldContainerColor,
                        unfocusedContainerColor = fieldContainerColor,
                    ),
                    textStyle = TextStyle(color = fieldContentColor),
                    modifier = Modifier.fillMaxWidth().menuAnchor()
                )
                ExposedDropdownMenu(
                    expanded = providerDropdownExpanded.value,
                    onDismissRequest = { providerDropdownExpanded.value = false }
                ) {
                    AiProviderType.entries.forEach { provider ->
                        val isGlobalProvider = provider == globalProvider.value
                        val providerLabel =
                            if (isGlobalProvider) "${provider.name} (${stringRes.CHAT_SETTINGS_GLOBAL_LABEL})" else provider.name
                        DropdownMenuItem(
                            text = { Text(text = providerLabel, color = fieldContentColor) },
                            onClick = {
                                chatProvider.value = provider
                                providerDropdownExpanded.value = false
                            }
                        )
                    }
                }
            }

            Text(
                text = stringRes.SETTINGS_CHAT_MODEL_TITLE,
                modifier = Modifier.padding(bottom = 8.dp)
            )

            ExposedDropdownMenuBox(
                expanded = dropdownExpanded.value,
                onExpandedChange = { dropdownExpanded.value = it },
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
            ) {
                val fieldContainerColor = MaterialTheme.colorScheme.tertiaryContainer
                val fieldContentColor = MaterialTheme.colorScheme.onTertiaryContainer
                val displayTier = if (chatTier.value == null) {
                    "${stringRes.labelFor(effectiveTier)} (${stringRes.CHAT_SETTINGS_GLOBAL_LABEL})"
                } else {
                    stringRes.labelFor(effectiveTier)
                }
                OutlinedTextField(
                    value = displayTier,
                    onValueChange = {},
                    readOnly = true,
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = dropdownExpanded.value) },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = fieldContainerColor,
                        unfocusedContainerColor = fieldContainerColor,
                    ),
                    textStyle = TextStyle(color = fieldContentColor),
                    modifier = Modifier.fillMaxWidth().menuAnchor()
                )
                ExposedDropdownMenu(
                    expanded = dropdownExpanded.value,
                    onDismissRequest = { dropdownExpanded.value = false }
                ) {
                    ModelTier.entries.forEach { tier ->
                        val isGlobalTier = sameProviderAsGlobal && tier == globalAiTier.value
                        val label =
                            if (isGlobalTier) "${stringRes.labelFor(tier)} (${stringRes.CHAT_SETTINGS_GLOBAL_LABEL})" else stringRes.labelFor(
                                tier
                            )
                        DropdownMenuItem(
                            text = { Text(text = label, color = fieldContentColor) },
                            onClick = {
                                chatTier.value = tier
                                dropdownExpanded.value = false
                            }
                        )
                    }
                }
            }

            Text(
                text = "${stringRes.CHAT_SETTINGS_RESOLVED_MODEL_LABEL}: ${resolvedModel?.displayName ?: stringRes.CHAT_SETTINGS_NO_MODEL_AVAILABLE}",
                fontSize = 12.sp,
                modifier = Modifier.padding(bottom = 16.dp)
            )

            contextTokens.value?.let { used ->
                val window = resolvedModel?.contextWindow ?: 0
                Text(
                    text = "${stringRes.CHAT_SETTINGS_CONTEXT_LABEL}: ${
                        formatContextUsage(
                            used,
                            window
                        )
                    }",
                    fontSize = 12.sp,
                    modifier = Modifier.padding(bottom = 16.dp)
                )
            }

            if (hasOverride) {
                TextButton(
                    onClick = {
                        chatProvider.value = globalProvider.value
                        chatTier.value = null
                    },
                    modifier = Modifier.padding(bottom = 8.dp)
                ) {
                    Text(text = stringRes.CHAT_SETTINGS_USE_GLOBAL)
                }
            } else {
                Spacer(modifier = Modifier.height(8.dp))
            }

            if (currentModelSupportsTemperature) {
                val displayTemp = (kotlin.math.round(chatTemperature.value * 10) / 10.0f).toString()
                Text(
                    text = "${stringRes.CHAT_SETTINGS_TEMPERATURE_LABEL}: $displayTemp",
                    modifier = Modifier.padding(bottom = 4.dp)
                )
                Slider(
                    value = chatTemperature.value,
                    onValueChange = { chatTemperature.value = it },
                    valueRange = 0f..1f,
                    modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp)
                )
            }

            PrimaryButton(
                text = stringRes.SETTINGS_CHAT_SAVE,
                isEnabled = hasChanges,
                modifier = Modifier.padding(top = 8.dp)
            ) {
                val updatedChat = chat.copy(
                    name = chatName.value.takeIf { it.isNotBlank() } ?: chat.name,
                    context = chatContext.value.takeIf { it.isNotBlank() },
                    aiTier = chatTier.value?.name,
                    aiProvider = chatProvider.value.name,
                    temperature = if (currentModelSupportsTemperature) chatTemperature.value else null,
                )
                viewModel.saveChat(updatedChat)
                onChatUpdated(updatedChat)
            }
        }
    }
}

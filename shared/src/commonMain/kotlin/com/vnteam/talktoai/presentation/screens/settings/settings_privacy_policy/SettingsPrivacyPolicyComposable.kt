package com.vnteam.talktoai.presentation.screens.settings.settings_privacy_policy

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.vnteam.talktoai.Constants.PRIVACY_POLICY
import com.vnteam.talktoai.presentation.ui.resources.LocalStringResources
import com.vnteam.talktoai.presentation.updateScreenState
import com.vnteam.talktoai.presentation.viewmodels.settings.SettingsPrivacyPolicyViewModel
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun SettingsPrivacyPolicyContent() {
    val viewModel: SettingsPrivacyPolicyViewModel = koinViewModel()
    updateScreenState(viewModel.progressVisibilityState.collectAsState().value)

    LaunchedEffect(Unit) {
        viewModel.getAppLanguage()
    }
    val appLanguageState = viewModel.appLanguageLiveData.collectAsState()
    LaunchedEffect(appLanguageState.value) {
        viewModel.getPrivacyPolicy(appLanguageState.value)
    }

    val privacyPolicyState = viewModel.privacyPolicyLiveData.collectAsState()
    val stringRes = LocalStringResources.current

    val contentToShow = when {
        privacyPolicyState.value == PRIVACY_POLICY -> stringRes.PRIVACY_POLICY
        privacyPolicyState.value.isNotEmpty() -> privacyPolicyState.value
        else -> null
    }

    contentToShow?.let { content -> PrivacyPolicyTextContent(content) }
}

@Composable
fun PrivacyPolicyTextContent(htmlContent: String) {
    val linkColor = MaterialTheme.colorScheme.primary
    val blocks = remember(htmlContent, linkColor) {
        parseHtmlBlocks(
            htmlContent,
            TextLinkStyles(SpanStyle(color = linkColor, textDecoration = TextDecoration.Underline))
        )
    }
    val typography = MaterialTheme.typography
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(blocks) { block ->
            when (block) {
                is HtmlBlock.Heading -> Text(
                    text = block.text,
                    style = typography.titleMedium,
                    modifier = Modifier.padding(top = 8.dp)
                )

                is HtmlBlock.Paragraph -> Text(text = block.text, style = typography.bodyMedium)
                is HtmlBlock.ListItem -> Row(modifier = Modifier.padding(start = 8.dp)) {
                    Text(
                        text = block.marker,
                        style = typography.bodyMedium,
                        modifier = Modifier.width(24.dp)
                    )
                    Text(
                        text = block.text,
                        style = typography.bodyMedium,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

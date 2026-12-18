package com.vnteam.talktoai.di

import com.vnteam.talktoai.data.database.SharedDatabase
import com.vnteam.talktoai.data.database.dao.ChatDao
import com.vnteam.talktoai.data.database.dao.ChatDaoImpl
import com.vnteam.talktoai.data.database.dao.MessageDao
import com.vnteam.talktoai.data.database.dao.MessageDaoImpl
import com.vnteam.talktoai.data.mapperimpls.ChatDBMapperImpl
import com.vnteam.talktoai.data.mapperimpls.MessageDBMapperImpl
import com.vnteam.talktoai.data.network.firestore.FirestoreHttpClient
import com.vnteam.talktoai.data.network.firestore.FirestoreService
import com.vnteam.talktoai.data.repositoryimpl.ChatRepositoryImpl
import com.vnteam.talktoai.data.network.AiAuthTokenProviderImpl
import com.vnteam.talktoai.data.network.ai.AiAuthTokenProvider
import com.vnteam.talktoai.data.repositoryimpl.LocalSyncRepositoryImpl
import com.vnteam.talktoai.data.repositoryimpl.MessageRepositoryImpl
import com.vnteam.talktoai.data.repositoryimpl.RemoteStoreRepositoryImpl
import com.vnteam.talktoai.domain.mappers.ChatDBMapper
import com.vnteam.talktoai.domain.mappers.ChatUIMapper
import com.vnteam.talktoai.domain.mappers.MessageDBMapper
import com.vnteam.talktoai.domain.mappers.MessageUIMapper
import com.vnteam.talktoai.domain.repositories.ChatRepository
import com.vnteam.talktoai.domain.repositories.LocalSyncRepository
import com.vnteam.talktoai.domain.repositories.MessageRepository
import com.vnteam.talktoai.domain.repositories.RemoteStoreRepository
import com.vnteam.talktoai.presentation.mapperimpls.ChatUIMapperImpl
import com.vnteam.talktoai.presentation.mapperimpls.MessageUIMapperImpl
import com.vnteam.talktoai.presentation.usecaseimpl.newUseCases.ai.SendRequestUseCase
import com.vnteam.talktoai.presentation.usecaseimpl.newUseCases.authorisation.ExchangeAndStoreTokenUseCase
import com.vnteam.talktoai.presentation.usecaseimpl.newUseCases.authorisation.TokenRefreshManager
import kotlinx.coroutines.flow.firstOrNull
import com.vnteam.talktoai.data.network.Result
import com.vnteam.talktoai.presentation.usecaseimpl.newUseCases.settings.UidUseCase
import com.vnteam.talktoai.presentation.usecaseimpl.newUseCases.authorisation.AccountSwitchGuard
import kotlin.time.Clock
import com.vnteam.talktoai.presentation.usecaseimpl.newUseCases.settings.RefreshTokenUseCase
import com.vnteam.talktoai.presentation.usecaseimpl.newUseCases.settings.UserEmailUseCase
import com.vnteam.talktoai.presentation.usecaseimpl.newUseCases.settings.IdTokenUseCase
import com.vnteam.talktoai.presentation.usecaseimpl.newUseCases.authorisation.UnauthorizedSessionHandler
import com.vnteam.talktoai.CommonExtensions.EMPTY
import com.vnteam.talktoai.presentation.usecaseimpl.newUseCases.chats.ClearLocalDataUseCase
import com.vnteam.talktoai.presentation.usecaseimpl.newUseCases.chats.DeleteChatUseCase
import com.vnteam.talktoai.presentation.usecaseimpl.newUseCases.chats.GetChatWithIdUseCase
import com.vnteam.talktoai.presentation.usecaseimpl.newUseCases.chats.GetChatsUseCase
import com.vnteam.talktoai.presentation.usecaseimpl.newUseCases.chats.InsertChatUseCase
import com.vnteam.talktoai.presentation.usecaseimpl.newUseCases.chats.InsertChatsUseCase
import com.vnteam.talktoai.presentation.usecaseimpl.newUseCases.chats.UpdateChatUseCase
import com.vnteam.talktoai.presentation.usecaseimpl.newUseCases.chats.UpdateChatsUseCase
import com.vnteam.talktoai.presentation.usecaseimpl.newUseCases.messages.DeleteMessagesUseCase
import com.vnteam.talktoai.presentation.usecaseimpl.newUseCases.messages.GetMessagesFromChatUseCase
import com.vnteam.talktoai.presentation.usecaseimpl.newUseCases.messages.GetMessagesUseCase
import com.vnteam.talktoai.presentation.usecaseimpl.newUseCases.messages.InsertMessageUseCase
import com.vnteam.talktoai.presentation.usecaseimpl.newUseCases.messages.InsertMessagesUseCase
import com.vnteam.talktoai.presentation.usecaseimpl.newUseCases.messages.MoveMessagesToChatUseCase
import com.vnteam.talktoai.presentation.usecaseimpl.newUseCases.remote.InsertRemoteUserUseCase
import com.vnteam.talktoai.presentation.usecaseimpl.newUseCases.remote.SyncAiModelsConfigUseCase
import com.vnteam.talktoai.presentation.usecaseimpl.newUseCases.remote.SyncRemoteSettingsUseCase
import com.vnteam.talktoai.presentation.usecaseimpl.newUseCases.remote.SyncRemoteUserUseCase
import com.vnteam.talktoai.presentation.usecaseimpl.newUseCases.remote.UpdateRemoteUserUseCase
import com.vnteam.talktoai.presentation.usecaseimpl.newUseCases.settings.GetPrivacyPolicyUseCase
import com.vnteam.talktoai.presentation.viewmodels.authorisation.LoginViewModel
import com.vnteam.talktoai.presentation.viewmodels.authorisation.OnBoardingViewModel
import com.vnteam.talktoai.presentation.viewmodels.authorisation.SignUpViewModel
import com.vnteam.talktoai.presentation.viewmodels.chats.ChatListViewModel
import com.vnteam.talktoai.presentation.viewmodels.chats.ChatSettingsViewModel
import com.vnteam.talktoai.presentation.viewmodels.chats.ChatViewModel
import com.vnteam.talktoai.presentation.viewmodels.settings.AppViewModel
import com.vnteam.talktoai.presentation.viewmodels.settings.SettingsAccountViewModel
import com.vnteam.talktoai.presentation.viewmodels.settings.SettingsChatViewModel
import com.vnteam.talktoai.presentation.viewmodels.settings.SettingsLanguageViewModel
import com.vnteam.talktoai.presentation.viewmodels.settings.SettingsLoginViewModel
import com.vnteam.talktoai.presentation.viewmodels.settings.SettingsPrivacyPolicyViewModel
import com.vnteam.talktoai.presentation.viewmodels.settings.SettingsSignUpViewModel
import com.vnteam.talktoai.presentation.viewmodels.settings.SettingsThemeViewModel
import com.vnteam.talktoai.utils.NetworkState
import org.koin.core.module.dsl.viewModel
import org.koin.core.qualifier.named
import org.koin.dsl.module

val appModule = module {

    single {
        SharedDatabase(get())
    }

    single<ChatDao> {
        ChatDaoImpl(get())
    }

    single<MessageDao> {
        MessageDaoImpl(get())
    }

    single<ChatDBMapper> { ChatDBMapperImpl() }

    single<MessageDBMapper> { MessageDBMapperImpl() }

    // Firestore
    single {
        FirestoreHttpClient(get(named("authJson"))) { staleIdToken ->
            get<TokenRefreshManager>().tryRefreshToken(staleIdToken)
        }
    }
    single { FirestoreService(get()) }

    // Repositories
    single<RemoteStoreRepository> { RemoteStoreRepositoryImpl(get(), get()) }

    single<ChatRepository> { ChatRepositoryImpl(get(), get()) }

    single<MessageRepository> { MessageRepositoryImpl(get(), get()) }

    single<LocalSyncRepository> { LocalSyncRepositoryImpl(get(), get(), get()) }

    single<ChatUIMapper> { ChatUIMapperImpl() }

    single<MessageUIMapper> { MessageUIMapperImpl() }

    // UseCases
    // preferences
    single { GetPrivacyPolicyUseCase(get()) }

    // ai
    single { SendRequestUseCase(get()) }

    // chats
    single { DeleteChatUseCase(get(), get(), get(), get(), get(), get()) }

    single { ClearLocalDataUseCase(get(), get()) }

    single { GetChatsUseCase(get()) }

    single { GetChatWithIdUseCase(get()) }

    single { InsertChatsUseCase(get()) }

    single { InsertChatUseCase(get(), get(), get(), get(), get()) }

    single { UpdateChatsUseCase(get(), get(), get(), get()) }

    single { UpdateChatUseCase(get(), get(), get(), get()) }

    // messages
    single { DeleteMessagesUseCase(get(), get(), get(), get(), get()) }

    single {
        val networkState = get<NetworkState>()
        MoveMessagesToChatUseCase(
            get(),
            get(),
            get(),
            get(),
            isNetworkAvailable = { networkState.isNetworkAvailable() }
        )
    }

    single { GetMessagesFromChatUseCase(get()) }

    single { GetMessagesUseCase(get()) }

    single { InsertMessagesUseCase(get()) }

    single { InsertMessageUseCase(get(), get(), get(), get()) }

    // auth
    single { ExchangeAndStoreTokenUseCase(get(), get()) }
    single { TokenRefreshManager(get(), get(), get()) }
    single {
        val uidUseCase = get<UidUseCase>()
        val clearLocalDataUseCase = get<ClearLocalDataUseCase>()
        AccountSwitchGuard(
            readStoredUid = { (uidUseCase.get().firstOrNull() as? Result.Success)?.data },
            clearLocalData = { clearLocalDataUseCase.execute() }
        )
    }
    single {
        val tokenRefreshManager = get<TokenRefreshManager>()
        val idTokenUseCase = get<IdTokenUseCase>()
        val userEmailUseCase = get<UserEmailUseCase>()
        val refreshTokenUseCase = get<RefreshTokenUseCase>()
        val syncRemoteSettingsUseCase = get<SyncRemoteSettingsUseCase>()
        val syncRemoteUserUseCase = get<SyncRemoteUserUseCase>()
        UnauthorizedSessionHandler(
            refreshToken = { tokenRefreshManager.tryRefreshToken() },
            resyncSession = {
                syncRemoteSettingsUseCase.execute()
                syncRemoteUserUseCase.execute()
            },
            endSession = {
                idTokenUseCase.set(String.EMPTY)
                userEmailUseCase.set(String.EMPTY)
                refreshTokenUseCase.set(String.EMPTY)
            },
            now = { Clock.System.now().toEpochMilliseconds() }
        )
    }
    single<AiAuthTokenProvider> { AiAuthTokenProviderImpl(get(), get()) }

    // remote
    single { InsertRemoteUserUseCase(get()) }

    single { UpdateRemoteUserUseCase(get()) }

    single { SyncRemoteSettingsUseCase(get(), get()) }
    single { SyncAiModelsConfigUseCase(get(), get()) }

    single { SyncRemoteUserUseCase(get(), get(), get(), get(), get()) }

    // ViewModels
    viewModel {
        AppViewModel(
            get(),
            get(),
            get(),
            get(),
            get(),
            get(),
            get(),
            get(),
            get(),
            get(),
            get()
        )
    }
    viewModel {
        OnBoardingViewModel(get())
    }
    viewModel {
        LoginViewModel(get(), get(), get(), get(), get(), get(), get(), get(), get())
    }
    viewModel {
        SignUpViewModel(
            get(),
            get(),
            get(),
            get(),
            get(),
            get(),
            get(),
            get(),
            get(),
            get(),
            get(),
            get()
        )
    }
    viewModel {
        ChatListViewModel(get(), get(), get(), get(), get())
    }
    viewModel {
        ChatSettingsViewModel(get(), get(), get(), get())
    }
    viewModel {
        ChatViewModel(
            get(),
            get(),
            get(),
            get(),
            get(),
            get(),
            get(),
            get(),
            get(),
            get(),
            get(),
            get(),
            get(),
            get(),
            get(),
            get(),
            get()
        )
    }
    viewModel {
        SettingsAccountViewModel(
            get(),
            get(),
            get(),
            get(),
            get(),
            get(),
            get(),
            get(),
            get(),
            get()
        )
    }
    viewModel {
        SettingsChatViewModel(get(), get(), get(), get(), get(), get(), get())
    }
    viewModel {
        SettingsLanguageViewModel(get())
    }
    viewModel {
        SettingsPrivacyPolicyViewModel(get(), get())
    }
    viewModel {
        SettingsSignUpViewModel(
            get(),
            get(),
            get(),
            get(),
            get(),
            get(),
            get(),
            get(),
            get(),
            get(),
            get(),
            get(),
            get()
        )
    }
    viewModel {
        SettingsLoginViewModel(
            get(),
            get(),
            get(),
            get(),
            get(),
            get(),
            get(),
            get(),
            get(),
            get(),
            get(),
        )
    }
    viewModel {
        SettingsThemeViewModel(get())
    }
}

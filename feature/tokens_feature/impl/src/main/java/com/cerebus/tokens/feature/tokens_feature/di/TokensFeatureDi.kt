package com.cerebus.tokens.feature.tokens_feature.di

import com.cerebus.tokens.data.reinforcement.ReinforcementRepository
import com.cerebus.tokens.feature.tokens_feature.TokensMediatorImpl
import com.cerebus.tokens.feature.tokens_feature.api.TokensMediator
import com.cerebus.tokens.logger.api.LoggerFactory
import data.effects.DataStoreWinEffectsRepository
import data.persistence.effectsStore
import data.persistence.tokensStore
import data.tokens.DataStoreTokenBoardRepository
import di.settingsModule
import domain.repository.TokenBoardRepository
import domain.repository.WinEffectsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module
import org.koin.dsl.onClose
import presentation.settings_screen.SelectColorViewModel
import presentation.settings_screen.asSettingsSource
import presentation.state.SettingsSnapshotSource
import presentation.tokens_screen.SelectTokensNumberViewModel
import presentation.tokens_screen.TokensNavigator
import presentation.tokens_screen.TokensViewModel
import presentation.tokens_screen.WinSoundOutput
import presentation.tokens_screen.WinSoundPlayer

val tokensFeatureModule = module {
    includes(settingsModule())

    factory<WinSoundOutput> { WinSoundPlayer(get(), get<LoggerFactory>().createLogger("WinSoundPlayer")) }
    single<TokensMediator> { TokensMediatorImpl() }
    single<TokenBoardRepository> { DataStoreTokenBoardRepository(tokensStore(get<android.content.Context>())) }
    single<WinEffectsRepository> { DataStoreWinEffectsRepository(effectsStore(get<android.content.Context>())) }
    single {
        SettingsSnapshotSource(get(), get(), get(), CoroutineScope(SupervisorJob() + Dispatchers.Default))
    } onClose { it?.close() }
    factory { TokensNavigator() }
    viewModel { TokensViewModel(get(), get(), get()) }
    single { get<SettingsSnapshotSource>().asSettingsSource() }
    single<domain.repository.ReinforcementRepository> { get<ReinforcementRepository>() }
    viewModel { SelectTokensNumberViewModel(get(), get()) }
    viewModel { SelectColorViewModel(get(), get()) }
}

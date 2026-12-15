package com.cerebus.tokens.feature.tokens_feature.di

import com.cerebus.tokens.feature.tokens_feature.AndroidTokensRoutes
import com.cerebus.tokens.reinforcement_photo.api.ReinforcementPhotoMediator
import navigation.TokensRoutes
import com.cerebus.tokens.data.reinforcement.ReinforcementRepository
import com.cerebus.tokens.feature.tokens_feature.TokensMediatorImpl
import com.cerebus.tokens.feature.tokens_feature.api.TokensMediator
import com.cerebus.tokens.logger.api.LoggerFactory
import data.effects.DataStoreWinEffectsRepository
import data.persistence.effectsStore
import data.persistence.tokensStore
import data.tokens.DataStoreTokenBoardRepository
import di.colorDialogModule
import di.countDialogModule
import di.settingsModule
import di.tokensModule
import domain.repository.TokenBoardRepository
import domain.repository.WinEffectsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.koin.core.qualifier.named
import org.koin.dsl.module
import org.koin.dsl.onClose
import presentation.state.TokensObservationSource
import presentation.tokens_screen.WinSoundOutput
import presentation.tokens_screen.WinSoundPlayer

private val observationScope = named("tokens-observation")

val tokensFeatureModule = module {
    includes(settingsModule(), countDialogModule(), colorDialogModule(), tokensModule())
    single<TokensRoutes> { AndroidTokensRoutes(lazy { get<ReinforcementPhotoMediator>() }) }

    factory<WinSoundOutput> { WinSoundPlayer(get(), get<LoggerFactory>().createLogger("WinSoundPlayer")) }
    single<TokensMediator> { TokensMediatorImpl() }
    single<TokenBoardRepository> { DataStoreTokenBoardRepository(tokensStore(get<android.content.Context>())) }
    single<WinEffectsRepository> { DataStoreWinEffectsRepository(effectsStore(get<android.content.Context>())) }
    single(observationScope) { CoroutineScope(SupervisorJob() + Dispatchers.Default) } onClose { it?.cancel() }
    single {
        TokensObservationSource(get(), get(), get(), get(observationScope))
    } onClose { it?.close() }
    single { get<TokensObservationSource>().tokensSource }
    single { get<TokensObservationSource>().settingsSource }
    single<domain.repository.ReinforcementRepository> { get<ReinforcementRepository>() }
}

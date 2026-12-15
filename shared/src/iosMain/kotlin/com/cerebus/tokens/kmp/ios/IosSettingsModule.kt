package com.cerebus.tokens.kmp.ios

import navigation.TokensRoutes
import data.persistence.IosRepositories
import di.colorDialogModule
import di.countDialogModule
import di.photoDialogModule
import di.settingsModule
import di.tokensModule
import domain.repository.ReinforcementRepository
import domain.repository.TokenBoardRepository
import domain.repository.WinEffectsRepository
import org.koin.dsl.module
import presentation.photo.PhotoFileAdapter
import presentation.state.TokensObservationSource

internal fun iosPhotoModule(repositories: IosRepositories) = module {
    includes(photoDialogModule())
    factory<PhotoFileAdapter> { IosPhotoFiles(repositories.reinforcement, IosPhotoPicker.cameraAvailable) }
}

internal fun iosSettingsModule(source: TokensObservationSource, repositories: IosRepositories) = module {
    includes(settingsModule(), countDialogModule(), colorDialogModule(), tokensModule())
    single<TokensRoutes> { IosTokensRoutes }
    single { source.tokensSource }
    single<TokenBoardRepository> { repositories.tokens }
    single<WinEffectsRepository> { repositories.effects }
    single<ReinforcementRepository> { repositories.reinforcement }
    single { source.settingsSource }
}

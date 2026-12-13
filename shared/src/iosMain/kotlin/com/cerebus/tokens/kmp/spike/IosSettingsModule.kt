package com.cerebus.tokens.kmp.spike

import data.persistence.IosRepositories
import di.colorDialogModule
import di.countDialogModule
import di.photoDialogModule
import di.settingsModule
import di.tokensModule
import domain.repository.ReinforcementRepository
import domain.repository.TokenBoardRepository
import domain.repository.WinEffectsRepository
import kotlinx.coroutines.flow.map
import org.koin.dsl.module
import presentation.photo.PhotoFileAdapter
import presentation.settings_screen.SettingsObservation
import presentation.settings_screen.SettingsSnapshot
import presentation.settings_screen.SettingsSource
import presentation.settings_screen.TokenSettingsState
import presentation.tokens_screen.TokensObservation
import presentation.tokens_screen.TokensSource

internal fun iosPhotoModule(repositories: IosRepositories) = module {
    includes(photoDialogModule())
    factory<PhotoFileAdapter> { IosPhotoFiles(repositories.reinforcement, IosPhotoPicker.cameraAvailable) }
}

internal fun iosSettingsModule(source: IosTokensSource, repositories: IosRepositories) = module {
    includes(settingsModule(), countDialogModule(), colorDialogModule(), tokensModule())
    single { TokensSource({ source.state.value }, source.state, source::retry) }
    single<TokenBoardRepository> { repositories.tokens }
    single<WinEffectsRepository> { repositories.effects }
    single<ReinforcementRepository> { repositories.reinforcement }
    single {
        SettingsSource(
            current = { source.state.value.toSettingsObservation() },
            observations = source.state.map { it.toSettingsObservation() },
            retry = source::retry,
        )
    }
}

private fun TokensObservation.toSettingsObservation() = SettingsObservation(
    snapshot = snapshot?.let {
        SettingsSnapshot(
            tokens = TokenSettingsState(it.board.count, it.board.color),
            effects = it.effects,
            reinforcement = it.reinforcement,
        )
    },
    loading = loading,
    readFailure = readFailure,
)

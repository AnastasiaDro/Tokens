package com.cerebus.tokens.kmp.spike

import data.persistence.IosReinforcementRepository
import domain.repository.WinEffectsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import presentation.settings_screen.SettingsController
import presentation.settings_screen.SettingsAction
import presentation.settings_screen.SettingsNavigator
import presentation.settings_screen.SettingsObservation
import presentation.settings_screen.SettingsReducer
import presentation.settings_screen.SettingsReducer.observed
import presentation.settings_screen.SettingsReducer.writeFailed
import presentation.settings_screen.SettingsReducer.writeStarted
import presentation.settings_screen.SettingsReducer.writeSucceeded
import presentation.settings_screen.SettingsSnapshot
import presentation.settings_screen.SettingsUiState
import presentation.settings_screen.TokenSettingsState
import presentation.tokens_screen.TokensObservation

internal class IosSettingsViewModel(
    private val source: IosTokensSource,
    private val effects: WinEffectsRepository,
    private val reinforcement: IosReinforcementRepository,
    val navigator: SettingsNavigator,
    private val scope: CoroutineScope,
) {
    private val mutableState = MutableStateFlow(with(SettingsReducer) {
        SettingsUiState().observed(source.state.value.toSettingsObservation())
    })
    val state = mutableState.asStateFlow()
    private val controller = SettingsController(
        state = state,
        observations = source.state.map { it.toSettingsObservation() },
        applyObservation = { observation -> updateState { with(SettingsReducer) { observed(observation) } } },
        tryStartWrite = ::tryStartWrite,
        onWriteSucceeded = { updateState { with(SettingsReducer) { writeSucceeded() } } },
        onWriteFailed = { updateState { with(SettingsReducer) { writeFailed() } } },
        retryRead = { source.retry(); source.state.value.toSettingsObservation() },
        effects = effects,
        setReinforcementEnabled = reinforcement::setEnabled,
        scope = scope,
    )
    fun onAction(action: SettingsAction) {
        when (action) {
            SettingsAction.BackClicked -> if (!state.value.saving) navigator.back()
            SettingsAction.SelectCountClicked -> if (state.value.editable) {
                state.value.count?.let(navigator::selectCount)
            }
            SettingsAction.SelectColorClicked -> if (state.value.editable) navigator.selectColor()
            SettingsAction.YoutubeClicked -> navigator.youtube()
            SettingsAction.OtherAppsClicked -> navigator.otherApps()
            is SettingsAction.AnimationChanged -> controller.setAnimation(action.enabled)
            is SettingsAction.SoundChanged -> controller.setSound(action.enabled)
            is SettingsAction.ReinforcementChanged -> controller.setReinforcement(action.enabled)
            SettingsAction.RetryClicked -> controller.retry()
        }
    }

    private fun tryStartWrite(): Boolean {
        val current = mutableState.value
        return current.editable && mutableState.compareAndSet(current, with(SettingsReducer) {
            current.writeStarted()
        })
    }

    private fun updateState(reduce: SettingsUiState.() -> SettingsUiState) {
        mutableState.update { it.reduce() }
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

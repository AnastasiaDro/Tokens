package com.cerebus.tokens.kmp.spike

import data.persistence.IosReinforcementRepository
import domain.repository.WinEffectsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import presentation.settings_screen.SettingsController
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

internal sealed interface IosSettingsAction {
    data object BackClicked : IosSettingsAction
    data object SelectCountClicked : IosSettingsAction
    data object SelectColorClicked : IosSettingsAction
    data object YoutubeClicked : IosSettingsAction
    data object OtherAppsClicked : IosSettingsAction
    data class AnimationChanged(val enabled: Boolean) : IosSettingsAction
    data class SoundChanged(val enabled: Boolean) : IosSettingsAction
    data class ReinforcementChanged(val enabled: Boolean) : IosSettingsAction
    data object RetryClicked : IosSettingsAction
}

/** Bound only while the settings route is on screen. */
internal class IosSettingsNavigator {
    private var binding: Binding? = null

    sealed interface Destination {
        data object Back : Destination
        data class SelectCount(val count: Int) : Destination
        data object SelectColor : Destination
        data object Youtube : Destination
        data object OtherApps : Destination
    }

    fun back() { binding?.navigate?.invoke(Destination.Back) }
    fun selectCount(count: Int) { binding?.navigate?.invoke(Destination.SelectCount(count)) }
    fun selectColor() { binding?.navigate?.invoke(Destination.SelectColor) }
    fun youtube() { binding?.navigate?.invoke(Destination.Youtube) }
    fun otherApps() { binding?.navigate?.invoke(Destination.OtherApps) }

    fun bind(onNavigate: (Destination) -> Unit): Binding {
        val current = Binding(onNavigate) { if (binding === it) binding = null }
        binding = current
        return current
    }

    class Binding internal constructor(
        internal val navigate: (Destination) -> Unit,
        private val unbind: (Binding) -> Unit,
    ) {
        fun close() = unbind(this)
    }
}

internal class IosSettingsViewModel(
    private val source: IosTokensSource,
    private val effects: WinEffectsRepository,
    private val reinforcement: IosReinforcementRepository,
    val navigator: IosSettingsNavigator,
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
    fun onAction(action: IosSettingsAction) {
        when (action) {
            IosSettingsAction.BackClicked -> if (!state.value.saving) navigator.back()
            IosSettingsAction.SelectCountClicked -> if (state.value.editable) {
                state.value.count?.let(navigator::selectCount)
            }
            IosSettingsAction.SelectColorClicked -> if (state.value.editable) navigator.selectColor()
            IosSettingsAction.YoutubeClicked -> navigator.youtube()
            IosSettingsAction.OtherAppsClicked -> navigator.otherApps()
            is IosSettingsAction.AnimationChanged -> controller.setAnimation(action.enabled)
            is IosSettingsAction.SoundChanged -> controller.setSound(action.enabled)
            is IosSettingsAction.ReinforcementChanged -> controller.setReinforcement(action.enabled)
            IosSettingsAction.RetryClicked -> controller.retry()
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

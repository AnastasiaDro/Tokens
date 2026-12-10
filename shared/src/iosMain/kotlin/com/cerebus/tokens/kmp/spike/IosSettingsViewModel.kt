package com.cerebus.tokens.kmp.spike

import data.persistence.IosReinforcementRepository
import domain.repository.EffectsSettings
import domain.repository.WinEffectsRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import presentation.state.StorageFailure
import presentation.tokens_screen.TokensObservation
import presentation.tokens_screen.ReinforcementUiState

internal data class IosSettingsUiState(
    val count: Int? = null,
    val color: Int? = null,
    val effects: EffectsSettings? = null,
    val reinforcement: ReinforcementUiState? = null,
    val loading: Boolean = true,
    val saving: Boolean = false,
    val readFailure: Boolean = false,
    val writeFailure: Boolean = false,
) {
    val editable: Boolean get() = !loading && !saving && count != null && effects != null &&
        reinforcement != null && !readFailure
    val error: StorageFailure?
        get() = when {
            readFailure -> StorageFailure.READ
            writeFailure -> StorageFailure.WRITE
            else -> null
        }
}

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
    data class Observed(val observation: TokensObservation) : IosSettingsAction
    data object WriteStarted : IosSettingsAction
    data object WriteSucceeded : IosSettingsAction
    data object WriteFailed : IosSettingsAction
}

internal object IosSettingsReducer {
    fun IosSettingsUiState.observed(observation: TokensObservation): IosSettingsUiState = copy(
        count = observation.snapshot?.board?.count ?: count,
        color = observation.snapshot?.board?.color ?: color,
        effects = observation.snapshot?.effects ?: effects,
        reinforcement = observation.snapshot?.reinforcement ?: reinforcement,
        loading = observation.loading,
        readFailure = observation.readFailure,
    )

    fun IosSettingsUiState.writeStarted(): IosSettingsUiState = copy(saving = true, writeFailure = false)
    fun IosSettingsUiState.writeSucceeded(): IosSettingsUiState = copy(saving = false)
    fun IosSettingsUiState.writeFailed(): IosSettingsUiState = copy(saving = false, writeFailure = true)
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
    private val mutableState = MutableStateFlow(with(IosSettingsReducer) {
        IosSettingsUiState().observed(source.state.value)
    })
    val state = mutableState.asStateFlow()
    private val writes = Mutex()
    private var retryWrite: (() -> Unit)? = null

    init { scope.launch { source.state.collect { onAction(IosSettingsAction.Observed(it)) } } }

    fun onAction(action: IosSettingsAction) {
        when (action) {
            IosSettingsAction.BackClicked -> if (!state.value.saving) navigator.back()
            IosSettingsAction.SelectCountClicked -> if (state.value.editable) {
                state.value.count?.let(navigator::selectCount)
            }
            IosSettingsAction.SelectColorClicked -> if (state.value.editable) navigator.selectColor()
            IosSettingsAction.YoutubeClicked -> navigator.youtube()
            IosSettingsAction.OtherAppsClicked -> navigator.otherApps()
            is IosSettingsAction.AnimationChanged -> save(
                { onAction(IosSettingsAction.AnimationChanged(action.enabled)) },
            ) { effects.setAnimation(action.enabled) }
            is IosSettingsAction.SoundChanged -> save(
                { onAction(IosSettingsAction.SoundChanged(action.enabled)) },
            ) { effects.setSound(action.enabled) }
            is IosSettingsAction.ReinforcementChanged -> save(
                { onAction(IosSettingsAction.ReinforcementChanged(action.enabled)) },
            ) { reinforcement.setEnabled(action.enabled) }
            IosSettingsAction.RetryClicked -> when (state.value.error) {
                StorageFailure.READ -> source.retry()
                StorageFailure.WRITE -> retryWrite?.invoke()
                null -> Unit
            }
            is IosSettingsAction.Observed -> updateState { with(IosSettingsReducer) { observed(action.observation) } }
            IosSettingsAction.WriteStarted -> updateState { with(IosSettingsReducer) { writeStarted() } }
            IosSettingsAction.WriteSucceeded -> updateState { with(IosSettingsReducer) { writeSucceeded() } }
            IosSettingsAction.WriteFailed -> updateState { with(IosSettingsReducer) { writeFailed() } }
        }
    }

    private fun save(retry: () -> Unit, write: suspend () -> Unit) {
        if (!state.value.editable) return
        onAction(IosSettingsAction.WriteStarted)
        scope.launch {
            writes.withLock {
                retryWrite = null
                try {
                    write()
                    onAction(IosSettingsAction.WriteSucceeded)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    retryWrite = retry
                    onAction(IosSettingsAction.WriteFailed)
                }
            }
        }
    }

    private fun updateState(reduce: IosSettingsUiState.() -> IosSettingsUiState) {
        mutableState.update { it.reduce() }
    }
}

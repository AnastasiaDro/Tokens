package presentation.settings_screen

import presentation.tokens_screen.CountDialogDelegate
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import presentation.settings_screen.SettingsReducer.observed
import presentation.settings_screen.SettingsReducer.writeFailed
import presentation.settings_screen.SettingsReducer.writeStarted
import presentation.settings_screen.SettingsReducer.writeSucceeded

class SettingsSource(
    val current: () -> SettingsObservation,
    val observations: Flow<SettingsObservation>,
    val retry: () -> Unit,
)

class SettingsViewModel(
    private val source: SettingsSource,
    private val writes: SettingsWriteDelegate,
    val navigator: SettingsNavigator,
    private val countDialogDelegate: CountDialogDelegate,
) : ViewModel() {
    private val mutableState = MutableStateFlow(SettingsUiState().observed(source.current()))
    val state = mutableState.asStateFlow()
    val countDialog = countDialogDelegate.state
    private var retryWriteAfterRead = false

    init {
        viewModelScope.launch { source.observations.collect(::observe) }
        viewModelScope.launch { countDialog.collect { if (it == null) resumePendingRetry() } }
    }

    fun onAction(action: SettingsAction) {
        if (countDialog.value != null && action !is SettingsAction.CountDialog) return
        when (action) {
            is SettingsAction.CountDialog -> countDialogDelegate.onAction(viewModelScope, action.action)
            SettingsAction.BackClicked -> if (!state.value.saving) navigator.back()
            SettingsAction.SelectCountClicked -> if (state.value.editable) {
                state.value.count?.let(countDialogDelegate::open)
            }
            SettingsAction.SelectColorClicked -> if (state.value.editable) navigator.selectColor()
            is SettingsAction.AnimationChanged -> write { setAnimation(action.enabled) }
            is SettingsAction.KeepBoardScreenOnChanged -> write { setKeepBoardScreenOn(action.enabled) }
            is SettingsAction.SoundChanged -> write { setSound(action.enabled) }
            is SettingsAction.ReinforcementChanged -> write { setReinforcement(action.enabled) }
            SettingsAction.RetryClicked -> retry()
            SettingsAction.YoutubeClicked -> navigator.youtube()
            SettingsAction.OtherAppsClicked -> navigator.otherApps()
        }
    }

    private fun observe(observation: SettingsObservation) {
        updateState { observed(observation) }
        if (observation.snapshot != null) resumePendingRetry()
    }

    private fun resumePendingRetry() {
        if (retryWriteAfterRead && state.value.editable && countDialog.value == null) {
            retryWriteAfterRead = false
            retryFailedWrite()
        }
    }

    private fun retry() {
        val current = state.value
        if (current.loading) return
        when {
            current.readFailure -> {
                retryWriteAfterRead = current.writeFailure && writes.canRetry
                source.retry()
                observe(source.current())
            }
            current.writeFailure -> retryFailedWrite()
        }
    }

    private fun retryFailedWrite() {
        if (writes.canRetry) write { retry() }
    }

    private fun write(operation: suspend SettingsWriteDelegate.() -> Boolean) {
        val current = state.value
        // Claim the write before launching so even two clicks in the same frame are serialized.
        if (!current.editable || !mutableState.compareAndSet(current, current.writeStarted())) return
        viewModelScope.launch {
            val succeeded = writes.operation()
            updateState { if (succeeded) writeSucceeded() else writeFailed() }
        }
    }

    private fun updateState(reduce: SettingsUiState.() -> SettingsUiState) {
        mutableState.update { it.reduce() }
    }
}

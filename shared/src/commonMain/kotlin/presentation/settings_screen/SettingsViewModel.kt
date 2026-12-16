package presentation.settings_screen

import presentation.tokens_screen.CountDialogDelegate
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import presentation.settings_screen.SettingsReducer.keepScreenOnDialogClosed
import presentation.settings_screen.SettingsReducer.keepScreenOnDialogOpened
import presentation.settings_screen.SettingsReducer.keepScreenOnSaveFinished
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
    private val colorDialogDelegate: ColorDialogDelegate,
    private val savedStateHandle: SavedStateHandle = SavedStateHandle(),
) : ViewModel() {
    private val mutableState = MutableStateFlow(
        SettingsUiState(keepScreenOnDialogOpen = savedStateHandle.get<Boolean>(KEEP_SCREEN_DIALOG) == true)
            .observed(source.current()),
    )
    val state = mutableState.asStateFlow()
    val countDialog = countDialogDelegate.state
    val colorDialog = colorDialogDelegate.state
    private var retryWriteAfterRead = false

    init {
        viewModelScope.launch { source.observations.collect(::observe) }
        colorDialogDelegate.restore(viewModelScope)
        viewModelScope.launch {
            combine(countDialog, colorDialog) { count, color -> count == null && color == null }
                .collect { if (it) resumePendingRetry() }
        }
    }

    fun onAction(action: SettingsAction) {
        if (countDialog.value != null && action !is SettingsAction.CountDialog) return
        if (colorDialog.value != null && action !is SettingsAction.ColorDialog) return
        if (state.value.keepScreenOnDialogOpen &&
            action != SettingsAction.ConfirmKeepScreenOn && action != SettingsAction.DismissKeepScreenOnDialog
        ) return
        when (action) {
            is SettingsAction.ColorDialog -> colorDialogDelegate.onAction(viewModelScope, action.action)
            is SettingsAction.CountDialog -> countDialogDelegate.onAction(viewModelScope, action.action)
            SettingsAction.BackClicked -> if (!state.value.saving) navigator.back()
            SettingsAction.SelectCountClicked -> if (state.value.editable) {
                state.value.count?.let(countDialogDelegate::open)
            }
            SettingsAction.SelectColorClicked -> if (state.value.editable) colorDialogDelegate.open(viewModelScope)
            is SettingsAction.AnimationChanged -> write { setAnimation(action.enabled) }
            is SettingsAction.KeepBoardScreenOnChanged -> {
                if (action.enabled) {
                    if (state.value.editable && state.value.effects?.keepBoardScreenOn == false) {
                        savedStateHandle[KEEP_SCREEN_DIALOG] = true
                        updateState { keepScreenOnDialogOpened() }
                    }
                } else write { setKeepBoardScreenOn(false) }
            }
            SettingsAction.ConfirmKeepScreenOn -> confirmKeepScreenOn()
            SettingsAction.DismissKeepScreenOnDialog -> if (!state.value.saving) closeKeepScreenOnDialog()
            is SettingsAction.SoundChanged -> write { setSound(action.enabled) }
            is SettingsAction.ReinforcementChanged -> write { setReinforcement(action.enabled) }
            SettingsAction.RetryClicked -> retry()
            SettingsAction.YoutubeClicked -> navigator.youtube()
            SettingsAction.OtherAppsClicked -> navigator.otherApps()
        }
    }

    private fun observe(observation: SettingsObservation) {
        updateState { observed(observation) }
        if (observation.snapshot?.effects?.keepBoardScreenOn == true &&
            state.value.keepScreenOnDialogOpen && !state.value.saving
        ) closeKeepScreenOnDialog()
        if (observation.snapshot != null) resumePendingRetry()
    }

    private fun resumePendingRetry() {
        if (retryWriteAfterRead && state.value.editable && !state.value.keepScreenOnDialogOpen &&
            countDialog.value == null && colorDialog.value == null) {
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

    private fun closeKeepScreenOnDialog() {
        savedStateHandle[KEEP_SCREEN_DIALOG] = false
        updateState { keepScreenOnDialogClosed() }
        resumePendingRetry()
    }

    private fun confirmKeepScreenOn() {
        val current = state.value
        if (!current.keepScreenOnDialogOpen || !current.editable ||
            !mutableState.compareAndSet(current, current.writeStarted())
        ) return
        viewModelScope.launch {
            val succeeded = writes.confirmKeepBoardScreenOn()
            if (succeeded) savedStateHandle[KEEP_SCREEN_DIALOG] = false
            updateState { keepScreenOnSaveFinished(succeeded) }
        }
    }

    private companion object {
        const val KEEP_SCREEN_DIALOG = "keepScreenOnDialog"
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

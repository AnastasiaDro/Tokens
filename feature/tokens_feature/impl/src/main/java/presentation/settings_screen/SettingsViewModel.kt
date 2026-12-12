package presentation.settings_screen

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cerebus.tokens.data.reinforcement.ReinforcementRepository
import domain.repository.WinEffectsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import presentation.state.SettingsSnapshotSource
import presentation.settings_screen.SettingsReducer.observed
import presentation.settings_screen.SettingsReducer.writeFailed
import presentation.settings_screen.SettingsReducer.writeStarted
import presentation.settings_screen.SettingsReducer.writeSucceeded

class SettingsViewModel(
    private val source: SettingsSnapshotSource,
    private val effects: WinEffectsRepository,
    private val reinforcement: ReinforcementRepository,
    internal val navigator: SettingsNavigator,
) : ViewModel() {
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
        scope = viewModelScope,
    )
    fun onAction(action: SettingsAction) {
        when (action) {
            SettingsAction.BackClicked -> if (!state.value.saving) navigator.back()
            SettingsAction.SelectCountClicked -> if (state.value.editable) {
                state.value.tokens?.let { navigator.selectCount(it.count) }
            }
            SettingsAction.SelectColorClicked -> if (state.value.editable) navigator.selectColor()
            is SettingsAction.AnimationChanged -> controller.setAnimation(action.enabled)
            is SettingsAction.SoundChanged -> controller.setSound(action.enabled)
            is SettingsAction.ReinforcementChanged -> controller.setReinforcement(action.enabled)
            SettingsAction.RetryClicked -> controller.retry()
            SettingsAction.YoutubeClicked -> navigator.youtube()
            SettingsAction.OtherAppsClicked -> navigator.otherApps()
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

package presentation.settings_screen

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import domain.repository.TokenBoardRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import presentation.settings_screen.ColorReducer.loaded
import presentation.settings_screen.ColorReducer.readFailed
import presentation.settings_screen.ColorReducer.readStarted
import presentation.settings_screen.ColorReducer.selected
import presentation.settings_screen.ColorReducer.writeFailed
import presentation.settings_screen.ColorReducer.writeStarted
import presentation.settings_screen.ColorReducer.writeSucceeded
import presentation.state.SaveState

class SelectColorViewModel(
    private val tokens: TokenBoardRepository,
    private val savedState: SavedStateHandle,
    internal val navigator: ColorDialogNavigator,
) : ViewModel() {
    private val mutableState = MutableStateFlow(ColorUiState(
        color = savedState[DRAFT_COLOR],
        save = if (savedState.get<Boolean>(SAVE_COMPLETED) == true) SaveState.SAVED else SaveState.IDLE,
    ))
    val state = mutableState.asStateFlow()
    private var observation: Job? = null

    init {
        if (state.value.save != SaveState.SAVED) observeColors()
    }

    fun onAction(action: ColorAction) {
        when (action) {
            is ColorAction.Select -> selectColor(action.color)
            ColorAction.Confirm -> save()
            ColorAction.Cancel -> if (state.value.cancellable) navigator.cancel()
            ColorAction.RetryRead -> if (state.value.readError && state.value.cancellable) observeColors()
        }
    }

    private fun observeColors() {
        val previous = observation
        updateState { readStarted() }
        observation = viewModelScope.launch {
            previous?.join()
            try {
                tokens.colorSettings.collect { settings ->
                    if (state.value.color == null) savedState[DRAFT_COLOR] = settings.color
                    updateState { loaded(settings) }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                updateState { readFailed() }
            }
        }
    }

    private fun selectColor(color: Int) {
        if (!state.value.editable) return
        savedState[DRAFT_COLOR] = color
        updateState { selected(color) }
    }

    private fun save() {
        val current = state.value
        val color = current.color ?: return
        if (!current.editable || !mutableState.compareAndSet(current, current.writeStarted())) return
        viewModelScope.launch {
            try {
                tokens.setColor(color)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                updateState { writeFailed() }
                return@launch
            }
            savedState[SAVE_COMPLETED] = true
            updateState { writeSucceeded() }
        }
    }

    private fun updateState(reduce: ColorUiState.() -> ColorUiState) {
        mutableState.update { it.reduce() }
    }

    private companion object {
        const val DRAFT_COLOR = "token_color_draft"
        const val SAVE_COMPLETED = "token_color_saved"
    }
}

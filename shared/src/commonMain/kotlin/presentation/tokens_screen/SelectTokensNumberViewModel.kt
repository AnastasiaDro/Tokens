package presentation.tokens_screen

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import domain.repository.TokenBoardRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import presentation.state.SaveState
import presentation.SelectTokensNumberAlertData
import presentation.tokens_screen.SelectTokensNumberReducer.initialized
import presentation.tokens_screen.SelectTokensNumberReducer.selected
import presentation.tokens_screen.SelectTokensNumberReducer.writeFailed
import presentation.tokens_screen.SelectTokensNumberReducer.writeStarted
import presentation.tokens_screen.SelectTokensNumberReducer.writeSucceeded

class SelectTokensNumberViewModel(
    private val tokens: TokenBoardRepository,
    private val savedState: SavedStateHandle,
    internal val navigator: SelectTokensNumberNavigator,
) : ViewModel() {
    private val mutableState = MutableStateFlow(SelectTokensNumberUiState(
        save = if (savedState.get<Boolean>(SAVE_COMPLETED) == true) SaveState.SAVED else SaveState.IDLE,
    ))
    val state = mutableState.asStateFlow()

    fun initialize(data: SelectTokensNumberAlertData) {
        val current = state.value
        if (current.count != null) return
        val restored = current.copy(count = savedState[DRAFT_COUNT]).initialized(data)
        savedState[DRAFT_COUNT] = restored.count
        updateState { restored }
    }

    fun onAction(action: SelectTokensNumberAction) {
        when (action) {
            is SelectTokensNumberAction.Select -> selectCount(action.count)
            SelectTokensNumberAction.Confirm -> save()
            SelectTokensNumberAction.Cancel -> if (state.value.editable) navigator.cancel()
        }
    }

    private fun selectCount(count: Int) {
        val current = state.value
        if (!current.editable || count !in current.minimum..current.maximum) return
        savedState[DRAFT_COUNT] = count
        updateState { selected(count) }
    }

    private fun save() {
        val current = state.value
        val count = current.count ?: return
        if (!current.editable || !mutableState.compareAndSet(current, current.writeStarted())) return
        viewModelScope.launch {
            try {
                tokens.resize(count)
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

    private fun updateState(reduce: SelectTokensNumberUiState.() -> SelectTokensNumberUiState) {
        mutableState.update { it.reduce() }
    }

    private companion object {
        const val DRAFT_COUNT = "tokens_count_draft"
        const val SAVE_COMPLETED = "tokens_count_saved"
    }
}

package presentation.tokens_screen

import androidx.lifecycle.SavedStateHandle
import domain.repository.MAX_TOKEN_COUNT
import domain.repository.MIN_TOKEN_COUNT
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import presentation.tokens_screen.SelectTokensNumberReducer.selected
import presentation.tokens_screen.SelectTokensNumberReducer.writeFailed
import presentation.tokens_screen.SelectTokensNumberReducer.writeStarted

/** Owned by one screen ViewModel. Actions and saved state are confined to the main thread. */
class CountDialogDelegate(
    private val savedState: SavedStateHandle,
    private val resize: suspend (Int) -> Unit,
) {
    private val mutableState = MutableStateFlow(
        savedState.get<Int>(DRAFT_COUNT)?.let(::draft),
    )
    val state = mutableState.asStateFlow()

    fun open(count: Int) {
        if (state.value != null) return
        val initial = draft(count)
        savedState[DRAFT_COUNT] = initial.count
        mutableState.value = initial
    }

    fun onAction(
        scope: CoroutineScope,
        action: SelectTokensNumberAction,
        serializeWrite: suspend (suspend () -> Unit) -> Unit = { it() },
    ) {
        val current = state.value ?: return
        if (!current.editable) return
        when (action) {
            is SelectTokensNumberAction.Select -> {
                if (action.count !in current.minimum..current.maximum) return
                savedState[DRAFT_COUNT] = action.count
                mutableState.value = current.selected(action.count)
            }
            SelectTokensNumberAction.Cancel -> close()
            SelectTokensNumberAction.Confirm -> {
                val count = current.count ?: return
                mutableState.value = current.writeStarted()
                scope.launch {
                    try {
                        serializeWrite { resize(count) }
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        mutableState.value = current.writeFailed()
                        return@launch
                    }
                    close()
                }
            }
        }
    }

    private fun close() {
        savedState.remove<Int>(DRAFT_COUNT)
        mutableState.value = null
    }

    private fun draft(count: Int) =
        SelectTokensNumberUiState(count = count.coerceIn(MIN_TOKEN_COUNT, MAX_TOKEN_COUNT))

    private companion object {
        const val DRAFT_COUNT = "screen_token_count_draft"
    }
}

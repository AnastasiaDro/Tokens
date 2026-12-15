package presentation.settings_screen

import androidx.lifecycle.SavedStateHandle
import domain.repository.TokenBoardRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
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

/** Owned by one settings entry. All calls and observation callbacks run on its UI scope. */
class ColorDialogDelegate(
    private val tokens: TokenBoardRepository,
    private val savedState: SavedStateHandle,
) {
    private val mutableState = MutableStateFlow(
        if (savedState.get<Boolean>(OPEN) == true) ColorUiState(color = savedState[DRAFT_COLOR]) else null,
    )
    val state = mutableState.asStateFlow()
    private var opening: Any? = if (state.value != null) Any() else null
    private var observation: Job? = null

    fun restore(scope: CoroutineScope) {
        if (opening != null && observation == null) observeColors(scope)
    }

    fun open(scope: CoroutineScope) {
        if (opening != null) return
        opening = Any()
        savedState[OPEN] = true
        mutableState.value = ColorUiState()
        observeColors(scope)
    }

    fun onAction(scope: CoroutineScope, action: ColorAction) {
        val current = state.value ?: return
        when (action) {
            is ColorAction.Select -> if (current.editable) {
                savedState[DRAFT_COLOR] = action.color
                mutableState.value = current.selected(action.color)
            }
            ColorAction.Confirm -> save(scope, current)
            ColorAction.Cancel -> if (current.cancellable) close()
            ColorAction.RetryRead -> if (current.readError && current.cancellable) observeColors(scope)
        }
    }

    private fun observeColors(scope: CoroutineScope) {
        val opening = opening ?: return
        val previous = observation
        previous?.cancel()
        mutableState.update { it?.readStarted() }
        observation = scope.launch {
            previous?.join()
            try {
                tokens.colorSettings.collect { settings ->
                    if (this@ColorDialogDelegate.opening !== opening) return@collect
                    val current = state.value ?: return@collect
                    if (current.color == null) savedState[DRAFT_COLOR] = settings.color
                    mutableState.value = current.loaded(settings)
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                if (this@ColorDialogDelegate.opening === opening) mutableState.update { it?.readFailed() }
            }
        }
    }

    private fun save(scope: CoroutineScope, current: ColorUiState) {
        val color = current.color ?: return
        if (!current.editable) return
        mutableState.value = current.writeStarted()
        scope.launch {
            try {
                tokens.setColor(color)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                mutableState.update { it?.writeFailed() }
                return@launch
            }
            close()
        }
    }

    private fun close() {
        opening = null
        observation?.cancel()
        observation = null
        savedState.remove<Int>(DRAFT_COLOR)
        savedState.remove<Boolean>(OPEN)
        mutableState.value = null
    }

    private companion object {
        const val OPEN = "settings_color_open"
        const val DRAFT_COLOR = "settings_color_draft"
    }
}

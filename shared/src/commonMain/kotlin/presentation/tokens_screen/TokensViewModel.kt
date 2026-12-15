package presentation.tokens_screen

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import domain.repository.TokenBoardRepository
import domain.repository.WIN_EFFECTS_DURATION_MS
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import presentation.tokens_screen.TokensReducer.effectsChanged
import presentation.tokens_screen.TokensReducer.observed
import presentation.tokens_screen.TokensReducer.writeFailed
import presentation.tokens_screen.TokensReducer.writeStarted
import presentation.tokens_screen.TokensReducer.writeSucceeded

class TokensViewModel(
    private val tokens: TokenBoardRepository,
    private val source: TokensSource,
    internal val navigator: TokensNavigator,
    private val countDialogDelegate: CountDialogDelegate,
) : ViewModel() {
    private val initialObservation = source.current()
    private val mutableState = MutableStateFlow(TokensUiState().observed(initialObservation))
    val state = mutableState.asStateFlow()
    val countDialog = countDialogDelegate.state
    private var retryWriteAfterRead = false
    private var timer: Job? = null
    private var foreground = false
    private var visit = INITIAL_GENERATION
    private var celebrationId = WinEffectsState.NO_CELEBRATION_ID
    private var celebrationRevision: Long? = null
    private var snapshot: TokensSnapshot? = initialObservation.snapshot
    private val writes = Mutex()
    private var retryWrite: (() -> Unit)? = null

    init { viewModelScope.launch { source.observations.collect(::onSnapshot) } }

    fun onAction(action: TokensAction) {
        if (countDialog.value != null && action !is TokensAction.CountDialog) return
        when (action) {
            is TokensAction.CountDialog -> countDialogDelegate.onAction(viewModelScope, action.action,
                serializeWrite = { operation -> writes.withLock { operation() } })
            is TokensAction.TokenClicked -> if (canUseBoard() && state.value.board?.tokens?.any { it.id == action.id } == true) toggleToken(action.id)
            TokensAction.ClearClicked -> if (canUseBoard()) clearTokens()
            TokensAction.RetryClicked -> if (state.value.error != null && !state.value.saving) retry()
            TokensAction.SelectCountClicked -> if (canUseBoard()) state.value.board?.let { countDialogDelegate.open(it.count) }
            TokensAction.SettingsClicked -> {
                onStop()
                navigator.settings()
            }
            TokensAction.PhotoClicked -> if (state.value.reinforcement?.enabled == true) navigator.photo()
        }
    }

    private fun updateState(reduce: TokensUiState.() -> TokensUiState) {
        mutableState.update { it.reduce() }
    }

    private fun canUseBoard(): Boolean = state.value.let { !it.loading && it.board != null && !it.readFailure }

    private fun onSnapshot(observed: TokensObservation) {
        if (observed.readFailure ||
            (celebrationRevision != null && celebrationRevision != observed.snapshot?.board?.revision)) stopWinEffects()
        snapshot = observed.snapshot
        updateState { observed(observed) }
        if (observed.ready && retryWriteAfterRead) {
            retryWriteAfterRead = false
            retryFailedWrite()
        }
    }

    private fun retry() {
        val current = state.value
        when {
            current.readFailure -> {
                retryWriteAfterRead = retryWriteAfterRead || (current.writeFailure && retryWrite != null)
                source.retry()
                onSnapshot(source.current())
            }
            current.writeFailure -> retryFailedWrite()
            else -> source.retry()
        }
    }

    private fun retryFailedWrite() {
        val action = retryWrite ?: return
        retryWrite = null
        action()
    }

    fun onStart() { foreground = true }
    fun onStop() {
        if (!foreground) return
        foreground = false
        visit += GENERATION_STEP
        stopWinEffects()
    }

    private fun toggleToken(id: String) {
        val clickVisit = visit.takeIf { foreground }
        mutate({ onAction(TokensAction.TokenClicked(id)) }) {
            val result = tokens.toggle(id)
            if (result.changed && !result.board.completed) stopWinEffects()
            val currentRevision = if (result.completedByUser) {
                try { tokens.board.first().revision }
                catch (cancelled: CancellationException) { throw cancelled }
                catch (_: Exception) { return@mutate }
            } else null
            if (result.completedByUser && foreground && clickVisit == visit &&
                currentRevision == result.board.revision && !state.value.readFailure) {
                val flags = snapshot?.effects ?: return@mutate
                timer?.cancel()
                celebrationRevision = result.board.revision
                celebrationId += GENERATION_STEP
                updateState { effectsChanged(WinEffectsState(flags.animation, flags.sound, celebrationId)) }
                timer = viewModelScope.launch {
                    delay(WIN_EFFECTS_DURATION_MS)
                    stopWinEffects()
                }
            }
        }
    }

    private fun clearTokens() {
        visit += GENERATION_STEP
        stopWinEffects()
        mutate({ onAction(TokensAction.ClearClicked) }) { tokens.clear() }
    }

    private fun mutate(retry: () -> Unit, action: suspend () -> Unit) {
        viewModelScope.launch {
            writes.withLock {
                retryWrite = null
                updateState { writeStarted() }
                try {
                    action()
                    updateState { writeSucceeded() }
                } catch (cancelled: CancellationException) { throw cancelled }
                catch (_: Exception) {
                    retryWrite = retry
                    updateState { writeFailed() }
                }
            }
        }
    }

    private fun stopWinEffects() {
        timer?.cancel()
        timer = null
        celebrationRevision = null
        updateState { effectsChanged(WinEffectsState(false, false)) }
    }

    private companion object {
        const val INITIAL_GENERATION = 0L
        const val GENERATION_STEP = 1L
    }
}

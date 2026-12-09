package presentation.tokens_screen

import domain.repository.EffectsSettings
import domain.repository.TokenBoard
import domain.repository.TokenBoardRepository
import domain.repository.WIN_EFFECTS_DURATION_MS
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import presentation.state.toState
import presentation.tokens_screen.TokensReducer.boardLoaded
import presentation.tokens_screen.TokensReducer.boardObserved
import presentation.tokens_screen.TokensReducer.effectsChanged
import presentation.tokens_screen.TokensReducer.loadingStarted
import presentation.tokens_screen.TokensReducer.readFailed
import presentation.tokens_screen.TokensReducer.writeFailed
import presentation.tokens_screen.TokensReducer.writeStarted
import presentation.tokens_screen.TokensReducer.writeSucceeded

/** Platform-independent input from persistence and optional photo settings. */
data class TokensSnapshot(
    val board: TokenBoard,
    val effects: EffectsSettings,
    val reinforcement: ReinforcementUiState,
)

data class TokensObservation(
    val snapshot: TokensSnapshot? = null,
    val loading: Boolean = true,
    val readFailure: Boolean = false,
) {
    val ready: Boolean get() = snapshot != null && !loading && !readFailure
}

sealed interface TokensCommand {
    data class TokenClicked(val id: String) : TokensCommand
    data object ClearClicked : TokensCommand
    data object RetryClicked : TokensCommand
    data object SelectCountClicked : TokensCommand
    data object SettingsClicked : TokensCommand
    data object PhotoClicked : TokensCommand
    data class Observed(val source: TokensObservation) : TokensCommand
    data object Loading : TokensCommand
    data class Loaded(val snapshot: TokensSnapshot) : TokensCommand
    data object ReadFailed : TokensCommand
    data object WriteStarted : TokensCommand
    data object WriteSucceeded : TokensCommand
    data object WriteFailed : TokensCommand
    data class Effects(val effects: WinEffectsState) : TokensCommand
}

sealed interface TokensDestination {
    data class SelectCount(val count: Int) : TokensDestination
    data object Settings : TokensDestination
    data object Photo : TokensDestination
}

/** The supplied scope belongs to the platform ViewModel or screen owner. */
class TokensController(
    private val tokens: TokenBoardRepository,
    observations: Flow<TokensObservation>,
    initialObservation: TokensObservation,
    private val currentObservation: () -> TokensObservation,
    private val retryObservation: () -> Unit,
    private val navigate: (TokensDestination) -> Unit,
    private val scope: CoroutineScope,
) {
    private val mutableState = MutableStateFlow(TokensUiState().observed(initialObservation))
    val state = mutableState.asStateFlow()
    private var retryWriteAfterRead = false
    private var timer: Job? = null
    private var foreground = false
    private var visit = INITIAL_GENERATION
    private var celebrationId = WinEffectsState.NO_CELEBRATION_ID
    private var celebrationRevision: Long? = null
    private var snapshot: TokensSnapshot? = initialObservation.snapshot
    private val writes = Mutex()
    private var retryWrite: (() -> Unit)? = null

    init { scope.launch { observations.collect(::onSnapshot) } }

    fun onAction(action: TokensCommand) {
        when (action) {
            is TokensCommand.TokenClicked -> if (canUseBoard() && state.value.board?.tokens?.any { it.id == action.id } == true) toggleToken(action.id)
            TokensCommand.ClearClicked -> if (canUseBoard()) clearTokens()
            TokensCommand.RetryClicked -> if (state.value.error != null && !state.value.saving) retry()
            TokensCommand.SelectCountClicked -> if (canUseBoard()) state.value.board?.let { navigate(TokensDestination.SelectCount(it.count)) }
            TokensCommand.SettingsClicked -> { onStop(); navigate(TokensDestination.Settings) }
            TokensCommand.PhotoClicked -> if (state.value.reinforcement?.enabled == true) navigate(TokensDestination.Photo)
            is TokensCommand.Observed -> updateState { observed(action.source) }
            TokensCommand.Loading -> updateState { loadingStarted() }
            is TokensCommand.Loaded -> updateState { boardLoaded(action.snapshot.board.toState(), action.snapshot.reinforcement) }
            TokensCommand.ReadFailed -> updateState { readFailed() }
            TokensCommand.WriteStarted -> updateState { writeStarted() }
            TokensCommand.WriteSucceeded -> updateState { writeSucceeded() }
            TokensCommand.WriteFailed -> updateState { writeFailed() }
            is TokensCommand.Effects -> updateState { effectsChanged(action.effects) }
        }
    }

    private fun TokensUiState.observed(source: TokensObservation): TokensUiState =
        boardObserved(source.snapshot?.board?.toState(), source.snapshot?.reinforcement, source.loading, source.readFailure)

    private fun updateState(reduce: TokensUiState.() -> TokensUiState) {
        mutableState.update { it.reduce() }
    }

    private fun canUseBoard(): Boolean = state.value.let { !it.loading && it.board != null && !it.readFailure }

    private fun onSnapshot(observed: TokensObservation) {
        if (observed.readFailure ||
            (celebrationRevision != null && celebrationRevision != observed.snapshot?.board?.revision)) stopWinEffects()
        snapshot = observed.snapshot
        onAction(TokensCommand.Observed(observed))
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
                retryObservation()
                onSnapshot(currentObservation())
            }
            current.writeFailure -> retryFailedWrite()
            else -> retryObservation()
        }
    }

    private fun retryFailedWrite() {
        val action = retryWrite ?: return
        retryWrite = null
        action()
    }

    fun onStart() { foreground = true }
    fun onStop() { foreground = false; visit += GENERATION_STEP; stopWinEffects() }

    private fun toggleToken(id: String) {
        val clickVisit = visit
        mutate({ onAction(TokensCommand.TokenClicked(id)) }) {
            val result = tokens.toggle(id)
            if (result.changed && !result.board.completed) stopWinEffects()
            val currentRevision = if (result.completedByUser) {
                try { tokens.board.first().revision }
                catch (cancelled: CancellationException) { throw cancelled }
                catch (_: Exception) { return@mutate }
            } else null
            if (result.completedByUser && foreground && clickVisit == visit &&
                currentRevision == result.board.revision) {
                val flags = snapshot?.effects ?: return@mutate
                timer?.cancel()
                celebrationRevision = result.board.revision
                celebrationId += GENERATION_STEP
                onAction(TokensCommand.Effects(WinEffectsState(flags.animation, flags.sound, celebrationId)))
                timer = scope.launch {
                    delay(WIN_EFFECTS_DURATION_MS)
                    stopWinEffects()
                }
            }
        }
    }

    private fun clearTokens() {
        visit += GENERATION_STEP
        stopWinEffects()
        mutate({ onAction(TokensCommand.ClearClicked) }) { tokens.clear() }
    }

    private fun mutate(retry: () -> Unit, action: suspend () -> Unit) {
        scope.launch {
            writes.withLock {
                retryWrite = null
                onAction(TokensCommand.WriteStarted)
                try {
                    action()
                    onAction(TokensCommand.WriteSucceeded)
                } catch (cancelled: CancellationException) { throw cancelled }
                catch (_: Exception) {
                    retryWrite = retry
                    onAction(TokensCommand.WriteFailed)
                }
            }
        }
    }

    fun stopWinEffects() {
        timer?.cancel()
        timer = null
        celebrationRevision = null
        onAction(TokensCommand.Effects(WinEffectsState(false, false)))
    }

    private companion object {
        const val INITIAL_GENERATION = 0L
        const val GENERATION_STEP = 1L
    }
}

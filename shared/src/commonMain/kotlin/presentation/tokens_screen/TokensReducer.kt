package presentation.tokens_screen

import presentation.state.BoardState
import presentation.state.toState

/** Pure state transformations; actions and side effects are handled by the ViewModel. */
object TokensReducer {
    internal fun TokensUiState.observed(source: TokensObservation): TokensUiState =
        boardObserved(source.snapshot?.board?.toState(), source.snapshot?.reinforcement, source.loading, source.readFailure)

    fun TokensUiState.boardObserved(
        board: BoardState?,
        reinforcement: ReinforcementUiState?,
        loading: Boolean,
        readFailure: Boolean,
    ): TokensUiState {
        val loaded = if (board != null && reinforcement != null) boardLoaded(board, reinforcement) else this
        return loaded.copy(loading = loading, readFailure = readFailure)
    }

    fun TokensUiState.boardLoaded(board: BoardState, reinforcement: ReinforcementUiState): TokensUiState =
        copy(board = board, reinforcement = reinforcement, loading = false, readFailure = false)

    fun TokensUiState.loadingStarted(): TokensUiState = copy(loading = true)

    fun TokensUiState.readFailed(): TokensUiState = copy(loading = false, readFailure = true)

    fun TokensUiState.writeStarted(): TokensUiState = copy(saving = true, writeFailure = false)

    fun TokensUiState.writeSucceeded(): TokensUiState = copy(saving = false, writeFailure = false)

    fun TokensUiState.writeFailed(): TokensUiState = copy(saving = false, writeFailure = true)

    fun TokensUiState.effectsChanged(effects: WinEffectsState): TokensUiState = copy(effects = effects)
}

package presentation.tokens_screen

import presentation.state.BoardState
import presentation.state.toState

/** Pure state transformations; actions and side effects are handled by the ViewModel. */
object TokensReducer {
    fun TokensUiState.screenRetentionChanged(active: Boolean): TokensUiState = copy(shouldKeepScreenOn = active)

    internal fun TokensUiState.observed(source: TokensObservation): TokensUiState {
        val snapshot = source.snapshot
        return boardObserved(snapshot?.board?.toState(), snapshot?.reinforcement, source.loading, source.readFailure)
            .copy(keepBoardScreenOn = snapshot?.effects?.keepBoardScreenOn ?: keepBoardScreenOn)
    }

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

    fun TokensUiState.writeStarted(): TokensUiState = copy(saving = true, writeFailure = false)

    fun TokensUiState.writeSucceeded(): TokensUiState = copy(saving = false, writeFailure = false)

    fun TokensUiState.writeFailed(): TokensUiState = copy(saving = false, writeFailure = true)

    fun TokensUiState.effectsChanged(effects: WinEffectsState): TokensUiState = copy(effects = effects)
}

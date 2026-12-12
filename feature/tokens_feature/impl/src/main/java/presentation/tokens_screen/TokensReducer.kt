package presentation.tokens_screen

import presentation.state.SettingsSnapshot
import presentation.state.SettingsSnapshotState
import presentation.state.toState
import presentation.tokens_screen.TokensReducer.boardLoaded
import presentation.tokens_screen.TokensReducer.boardObserved

fun TokensUiState.snapshotObserved(source: SettingsSnapshotState): TokensUiState =
    boardObserved(
        board = source.snapshot?.board?.toState(),
        reinforcement = source.snapshot?.reinforcement,
        loading = source.loading,
        readFailure = source.readFailure,
    )

fun TokensUiState.snapshotLoaded(snapshot: SettingsSnapshot): TokensUiState =
    boardLoaded(snapshot.board.toState(), snapshot.reinforcement)

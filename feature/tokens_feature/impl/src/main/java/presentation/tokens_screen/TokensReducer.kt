package presentation.tokens_screen

import kotlinx.coroutines.flow.map
import presentation.state.SettingsSnapshot
import presentation.state.SettingsSnapshotSource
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

internal fun SettingsSnapshotSource.asTokensSource() = TokensSource(
    current = { state.value.toTokensObservation() },
    observations = state.map { it.toTokensObservation() },
    retry = ::retry,
)

private fun SettingsSnapshotState.toTokensObservation() = TokensObservation(
    snapshot?.let { TokensSnapshot(it.board, it.effects, it.reinforcement) },
    loading,
    readFailure,
)

package presentation.settings_screen

import presentation.state.SettingsSnapshotState
import presentation.tokens_screen.ReinforcementUiState

/** Adapts the Android snapshot source to the shared settings reducer. */
internal fun SettingsSnapshotState.toSettingsObservation() = SettingsObservation(
    snapshot = snapshot?.let {
        SettingsSnapshot(
            tokens = TokenSettingsState(it.board.count, it.board.color),
            effects = it.effects,
            reinforcement = ReinforcementUiState(it.reinforcement.enabled, it.reinforcement.photoUri),
        )
    },
    loading = loading,
    readFailure = readFailure,
)

package presentation.settings_screen

import presentation.state.SettingsSnapshotState

/** Adapts the Android snapshot source to the shared settings reducer. */
internal fun SettingsSnapshotState.toSettingsObservation() = SettingsObservation(
    snapshot = snapshot?.let {
        SettingsSnapshot(
            tokens = TokenSettingsState(it.board.count, it.board.color),
            effects = it.effects,
            reinforcement = it.reinforcement,
        )
    },
    loading = loading,
    readFailure = readFailure,
)

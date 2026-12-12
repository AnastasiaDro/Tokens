package presentation.settings_screen

import kotlinx.coroutines.flow.map
import presentation.state.SettingsSnapshotSource
import presentation.state.SettingsSnapshotState

internal fun SettingsSnapshotSource.asSettingsSource() = SettingsSource(
    current = { state.value.toSettingsObservation() },
    observations = state.map { it.toSettingsObservation() },
    retry = ::retry,
)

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

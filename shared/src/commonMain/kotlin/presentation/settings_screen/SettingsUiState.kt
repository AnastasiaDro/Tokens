package presentation.settings_screen

import domain.repository.EffectsSettings
import presentation.state.StorageFailure
import presentation.tokens_screen.ReinforcementUiState

data class TokenSettingsState(val count: Int, val color: Int)

data class SettingsSnapshot(
    val tokens: TokenSettingsState,
    val effects: EffectsSettings,
    val reinforcement: ReinforcementUiState,
)

data class SettingsObservation(
    val snapshot: SettingsSnapshot? = null,
    val loading: Boolean = true,
    val readFailure: Boolean = false,
)

data class SettingsUiState(
    val tokens: TokenSettingsState? = null,
    val effects: EffectsSettings? = null,
    val reinforcement: ReinforcementUiState? = null,
    val loading: Boolean = true,
    val saving: Boolean = false,
    val readFailure: Boolean = false,
    val writeFailure: Boolean = false,
    val keepScreenOnDialogOpen: Boolean = false,
    val keepScreenOnSaveFailed: Boolean = false,
) {
    val count: Int? get() = tokens?.count
    val color: Int? get() = tokens?.color
    val editable: Boolean
        get() = !loading && !saving && tokens != null && effects != null &&
            reinforcement != null && !readFailure
    val error: StorageFailure?
        get() = when {
            readFailure -> StorageFailure.READ
            writeFailure -> StorageFailure.WRITE
            else -> null
        }
}

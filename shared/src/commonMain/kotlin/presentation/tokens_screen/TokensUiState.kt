package presentation.tokens_screen

import domain.repository.ReinforcementSettings
import presentation.state.BoardState
import presentation.state.StorageFailure

typealias ReinforcementUiState = ReinforcementSettings

data class TokensUiState(
    val board: BoardState? = null,
    val reinforcement: ReinforcementUiState? = null,
    val effects: WinEffectsState = WinEffectsState(false, false),
    val loading: Boolean = true,
    val saving: Boolean = false,
    val readFailure: Boolean = false,
    val writeFailure: Boolean = false,
    val keepBoardScreenOn: Boolean = false,
    val shouldKeepScreenOn: Boolean = false,
) {
    val error: StorageFailure?
        get() = when {
            readFailure -> StorageFailure.READ
            writeFailure -> StorageFailure.WRITE
            else -> null
        }
}

package presentation.tokens_screen

import presentation.state.BoardState
import presentation.state.StorageFailure

data class ReinforcementUiState(val enabled: Boolean, val photoUri: String?)

data class TokensUiState(
    val board: BoardState? = null,
    val reinforcement: ReinforcementUiState? = null,
    val effects: WinEffectsState = WinEffectsState(false, false),
    val loading: Boolean = true,
    val saving: Boolean = false,
    val readFailure: Boolean = false,
    val writeFailure: Boolean = false,
) {
    val error: StorageFailure?
        get() = when {
            readFailure -> StorageFailure.READ
            writeFailure -> StorageFailure.WRITE
            else -> null
        }
}

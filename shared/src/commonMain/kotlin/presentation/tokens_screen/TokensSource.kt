package presentation.tokens_screen

import domain.repository.EffectsSettings
import domain.repository.TokenBoard
import kotlinx.coroutines.flow.Flow

/** Platform-independent input from persistence and optional photo settings. */
data class TokensSnapshot(
    val board: TokenBoard,
    val effects: EffectsSettings,
    val reinforcement: ReinforcementUiState,
)

data class TokensObservation(
    val snapshot: TokensSnapshot? = null,
    val loading: Boolean = true,
    val readFailure: Boolean = false,
) {
    val ready: Boolean get() = snapshot != null && !loading && !readFailure
}

class TokensSource(
    val current: () -> TokensObservation,
    val observations: Flow<TokensObservation>,
    val retry: () -> Unit,
)

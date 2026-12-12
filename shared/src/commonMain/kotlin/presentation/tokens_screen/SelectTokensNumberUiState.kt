package presentation.tokens_screen

import domain.repository.MAX_TOKEN_COUNT
import domain.repository.MIN_TOKEN_COUNT
import presentation.state.SaveState

data class SelectTokensNumberUiState(
    val count: Int? = null,
    val minimum: Int = MIN_TOKEN_COUNT,
    val maximum: Int = MAX_TOKEN_COUNT,
    val save: SaveState = SaveState.IDLE,
    val reserveErrorSpace: Boolean = false,
) {
    val editable: Boolean get() = count != null && save != SaveState.SAVING && save != SaveState.SAVED
}

sealed interface SelectTokensNumberAction {
    data class Select(val count: Int) : SelectTokensNumberAction
    data object Confirm : SelectTokensNumberAction
    data object Cancel : SelectTokensNumberAction
}

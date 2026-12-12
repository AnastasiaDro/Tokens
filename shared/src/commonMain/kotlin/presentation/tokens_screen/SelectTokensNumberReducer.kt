package presentation.tokens_screen

import domain.repository.MAX_TOKEN_COUNT
import domain.repository.MIN_TOKEN_COUNT
import presentation.SelectTokensNumberAlertData
import presentation.state.SaveState

internal object SelectTokensNumberReducer {
    fun SelectTokensNumberUiState.initialized(data: SelectTokensNumberAlertData): SelectTokensNumberUiState {
        val minimum = data.minTokensNum.coerceIn(MIN_TOKEN_COUNT, MAX_TOKEN_COUNT)
        val maximum = data.maxTokensNum.coerceIn(minimum, MAX_TOKEN_COUNT)
        return copy(minimum = minimum, maximum = maximum, count = (count ?: data.currentTokensNum).coerceIn(minimum, maximum))
    }

    fun SelectTokensNumberUiState.selected(count: Int) =
        copy(count = count, save = SaveState.IDLE, reserveErrorSpace = false)

    fun SelectTokensNumberUiState.writeStarted() =
        copy(save = SaveState.SAVING, reserveErrorSpace = save == SaveState.ERROR)

    fun SelectTokensNumberUiState.writeSucceeded() = copy(save = SaveState.SAVED, reserveErrorSpace = false)
    fun SelectTokensNumberUiState.writeFailed() = copy(save = SaveState.ERROR, reserveErrorSpace = false)
}

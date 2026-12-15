package presentation.tokens_screen

import presentation.state.SaveState

internal object SelectTokensNumberReducer {
    fun SelectTokensNumberUiState.selected(count: Int) =
        copy(count = count, save = SaveState.IDLE, reserveErrorSpace = false)

    fun SelectTokensNumberUiState.writeStarted() =
        copy(save = SaveState.SAVING, reserveErrorSpace = save == SaveState.ERROR)

    fun SelectTokensNumberUiState.writeFailed() = copy(save = SaveState.ERROR, reserveErrorSpace = false)
}
